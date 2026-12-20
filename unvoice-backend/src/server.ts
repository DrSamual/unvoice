import http from "node:http";
import express from "express";
import cors from "cors";
import helmet from "helmet";
import rateLimit from "express-rate-limit";
import { Server } from "socket.io";
import { z } from "zod";
import { allowedOrigins, env } from "./config/env.js";
import { checkDatabaseHealth, pool } from "./database/pool.js";
import {
  generateDisplayAlias,
  generateSessionRef,
  generateSessionToken,
  hashPassword,
  hashToken,
  signAdminToken,
  verifyAdminToken,
  verifyPassword
} from "./utils/crypto.js";
import { generateTurnCredentials, isTurnConfigured } from "./modules/turn/turnService.js";
import { attachSignaling, matchEngine } from "./sockets/signaling.js";

const app = express();
app.disable("x-powered-by");
app.use(helmet());
app.use(
  cors({
    origin: allowedOrigins.length > 0 ? allowedOrigins : false,
    credentials: true
  })
);
app.use(express.json({ limit: "32kb" }));

const generalLimiter = rateLimit({ windowMs: 60_000, max: 120, standardHeaders: true, legacyHeaders: false });
const authLimiter = rateLimit({ windowMs: 15 * 60_000, max: 20, standardHeaders: true, legacyHeaders: false });
app.use(generalLimiter);

app.get("/", (_req, res) => {
  res.json({
    service: "Unvoice Backend",
    status: "live",
    health: "/health"
  });
});

async function computeActiveUsers(): Promise<number> {
  const socketCount = io ? io.sockets.sockets.size : 0;
  let dbRecentCount = 0;
  if (pool) {
    const { rows } = await pool
      .query(
        `SELECT COUNT(*)::int AS active
         FROM anonymous_sessions
         WHERE status = 'active'
           AND expires_at > NOW()
           AND last_active_at > NOW() - INTERVAL '5 minutes'`
      )
      .catch(() => ({ rows: [] }));
    if (rows[0] && typeof rows[0].active === "number") {
      dbRecentCount = rows[0].active;
    }
  }
  return Math.max(socketCount, dbRecentCount);
}

// Health check (Render probes this endpoint)
app.get("/health", async (_req, res) => {
  const dbStatus = await checkDatabaseHealth();
  let matchingEnabled = true;
  let maintenanceMode = false;
  let activeUsers = 0;
  if (pool && dbStatus === "connected") {
    const { rows } = await pool.query(`SELECT matching_enabled, maintenance_mode FROM system_settings WHERE id = 1`).catch(() => ({ rows: [] }));
    if (rows[0]) {
      matchingEnabled = rows[0].matching_enabled;
      maintenanceMode = rows[0].maintenance_mode;
    }
    activeUsers = await computeActiveUsers();
  }
  res.json({
    status: "ok",
    database: dbStatus,
    turnConfigured: isTurnConfigured(),
    matchingEnabled,
    maintenanceMode,
    activeUsers,
    timestamp: new Date().toISOString()
  });
});

// Lightweight aggregate presence endpoint for the User App (no PII or session details)
app.get("/api/v1/presence", async (req, res) => {
  if (pool) {
    const auth = req.headers.authorization || "";
    const raw = auth.startsWith("Bearer ") ? auth.slice(7) : "";
    if (raw.length >= 16) {
      await pool
        .query(
          `UPDATE anonymous_sessions SET last_active_at = NOW() WHERE token_hash = $1 AND status = 'active'`,
          [hashToken(raw)]
        )
        .catch(() => undefined);
    }
  }
  const activeUsers = await computeActiveUsers();
  res.json({ activeUsers });
});

// Middleware: anonymous session auth
async function requireSession(req: express.Request, res: express.Response, next: express.NextFunction) {
  const auth = req.headers.authorization || "";
  const raw = auth.startsWith("Bearer ") ? auth.slice(7) : "";
  if (!raw || !pool) {
    res.status(401).json({ error: "Unauthorized or DB unavailable" });
    return;
  }
  try {
    const { rows } = await pool.query(
      `SELECT id, session_ref, display_alias, status, expires_at FROM anonymous_sessions WHERE token_hash = $1 LIMIT 1`,
      [hashToken(raw)]
    );
    const s = rows[0];
    if (!s || s.status !== "active" || new Date(s.expires_at) < new Date()) {
      res.status(401).json({ error: "Session expired or suspended" });
      return;
    }
    (req as express.Request & { session: typeof s }).session = s;
    next();
  } catch {
    res.status(500).json({ error: "Session validation error" });
  }
}

// Middleware: admin auth
function requireAdmin(req: express.Request, res: express.Response, next: express.NextFunction) {
  const auth = req.headers.authorization || "";
  const raw = auth.startsWith("Bearer ") ? auth.slice(7) : "";
  const payload = verifyAdminToken(raw, env.ADMIN_AUTH_SECRET);
  if (!payload) {
    res.status(401).json({ error: "Invalid or expired admin token" });
    return;
  }
  (req as express.Request & { admin: typeof payload }).admin = payload;
  next();
}

// --- User API ---
app.post("/api/v1/session/create", authLimiter, async (req, res) => {
  if (!pool) {
    res.status(503).json({ error: "Neon DATABASE_URL is not configured." });
    return;
  }
  const parsed = z.object({
    policyVersion: z.string().max(16).default("1.0"),
    safetyAcknowledged: z.literal(true),
    clientPlatform: z.string().max(16).default("android"),
    appVersion: z.string().max(16).default("1.0.0")
  }).safeParse(req.body);
  if (!parsed.success) {
    res.status(400).json({ error: "Safety acknowledgement is required." });
    return;
  }

  const rawToken = generateSessionToken();
  const sessionRef = generateSessionRef();
  const alias = generateDisplayAlias();
  const expiresAt = new Date(Date.now() + 30 * 24 * 60 * 60 * 1000).toISOString();

  const { rows } = await pool.query(
    `INSERT INTO anonymous_sessions (session_ref, token_hash, display_alias, client_platform, app_version, expires_at)
     VALUES ($1, $2, $3, $4, $5, $6) RETURNING id`,
    [sessionRef, hashToken(rawToken), alias, parsed.data.clientPlatform, parsed.data.appVersion, expiresAt]
  );
  await pool.query(
    `INSERT INTO safety_acknowledgements (session_id, policy_version) VALUES ($1, $2)`,
    [rows[0].id, parsed.data.policyVersion]
  );

  res.status(201).json({ sessionRef, sessionToken: rawToken, expiresAt, displayAlias: alias });
});

app.post("/api/v1/session/refresh", requireSession, async (req, res) => {
  const s = (req as express.Request & { session: { id: string } }).session;
  const newToken = generateSessionToken();
  const expiresAt = new Date(Date.now() + 30 * 24 * 60 * 60 * 1000).toISOString();
  await pool!.query(
    `UPDATE anonymous_sessions SET token_hash = $1, expires_at = $2, last_active_at = NOW(), updated_at = NOW() WHERE id = $3`,
    [hashToken(newToken), expiresAt, s.id]
  );
  res.json({ sessionToken: newToken, expiresAt });
});

app.delete("/api/v1/session", requireSession, async (req, res) => {
  const s = (req as express.Request & { session: { id: string } }).session;
  await pool!.query(`UPDATE anonymous_sessions SET status = 'revoked', updated_at = NOW() WHERE id = $1`, [s.id]);
  res.json({ ok: true, message: "Session revoked." });
});

app.put("/api/v1/preferences", requireSession, async (req, res) => {
  const s = (req as express.Request & { session: { id: string } }).session;
  const parsed = z.object({
    language: z.string().max(40).default("Any Language"),
    interests: z.array(z.string().max(40)).max(12).default([]),
    matchingMode: z.enum(["worldwide", "language", "interests"]).default("worldwide")
  }).safeParse(req.body);
  if (!parsed.success) {
    res.status(400).json({ error: "Invalid preferences payload" });
    return;
  }
  await pool!.query(
    `INSERT INTO user_preferences (session_id, language, interests, matching_mode, updated_at)
     VALUES ($1, $2, $3, $4, NOW())
     ON CONFLICT (session_id) DO UPDATE
       SET language = EXCLUDED.language, interests = EXCLUDED.interests,
           matching_mode = EXCLUDED.matching_mode, updated_at = NOW()`,
    [s.id, parsed.data.language, parsed.data.interests, parsed.data.matchingMode]
  );
  res.json({ ok: true, message: "Preferences saved." });
});

app.get("/api/v1/turn/credentials", requireSession, async (req, res) => {
  const s = (req as express.Request & { session: { session_ref: string } }).session;
  try {
    const creds = await generateTurnCredentials(s.session_ref);
    res.json(creds);
  } catch (err) {
    res.status(503).json({ error: err instanceof Error ? err.message : "TURN unavailable" });
  }
});

app.post("/api/v1/call/end", requireSession, async (req, res) => {
  const parsed = z.object({ roomId: z.string().max(64), reason: z.string().max(40).default("user_ended") }).safeParse(req.body);
  if (!parsed.success) {
    res.status(400).json({ error: "Invalid call end payload" });
    return;
  }
  matchEngine.closeRoom(parsed.data.roomId);
  await pool!.query(
    `UPDATE call_sessions SET status = 'ended', end_reason = $2, ended_at = NOW() WHERE room_id = $1`,
    [parsed.data.roomId, parsed.data.reason]
  );
  res.json({ ok: true, message: "Call ended." });
});

app.post("/api/v1/reports", requireSession, async (req, res) => {
  const s = (req as express.Request & { session: { id: string } }).session;
  const parsed = z.object({
    roomId: z.string().max(64).nullable().optional(),
    category: z.enum([
      "harassment", "hate_speech", "inappropriate_content",
      "threats", "spam", "impersonation", "child_safety", "other"
    ]),
    details: z.string().max(500).default("")
  }).safeParse(req.body);
  if (!parsed.success) {
    res.status(400).json({ error: "Invalid report payload" });
    return;
  }

  let reportedId: string | null = null;
  if (parsed.data.roomId) {
    const { rows } = await pool!.query(
      `SELECT session_a_id, session_b_id FROM call_sessions WHERE room_id = $1 LIMIT 1`,
      [parsed.data.roomId]
    );
    if (rows[0]) {
      reportedId = rows[0].session_a_id === s.id ? rows[0].session_b_id : rows[0].session_a_id;
    }
  }
  const priority = parsed.data.category === "child_safety" ? "urgent" : "normal";
  await pool!.query(
    `INSERT INTO abuse_reports (room_id, reporter_id, reported_id, category, details, priority)
     VALUES ($1, $2, $3, $4, $5, $6)`,
    [parsed.data.roomId ?? null, s.id, reportedId, parsed.data.category, parsed.data.details, priority]
  );
  res.status(201).json({
    ok: true,
    message: priority === "urgent" ? "Urgent safety report escalated to top review priority." : "Report submitted for review."
  });
});

app.post("/api/v1/blocks", requireSession, async (req, res) => {
  const s = (req as express.Request & { session: { id: string } }).session;
  const parsed = z.object({ roomId: z.string().max(64).nullable().optional(), reason: z.string().max(64).default("user_blocked") }).safeParse(req.body);
  if (!parsed.success || !parsed.data.roomId) {
    res.status(400).json({ error: "roomId required" });
    return;
  }
  const { rows } = await pool!.query(`SELECT session_a_id, session_b_id FROM call_sessions WHERE room_id = $1 LIMIT 1`, [parsed.data.roomId]);
  if (!rows[0]) {
    res.status(404).json({ error: "Room not found" });
    return;
  }
  const blockedId = rows[0].session_a_id === s.id ? rows[0].session_b_id : rows[0].session_a_id;
  await pool!.query(
    `INSERT INTO user_blocks (blocker_id, blocked_id, reason) VALUES ($1, $2, $3) ON CONFLICT DO NOTHING`,
    [s.id, blockedId, parsed.data.reason]
  );
  res.json({ ok: true, message: "User blocked. Future matches prevented." });
});

// --- Admin API (strictly authenticated, audited in Neon DB) ---
app.post("/api/v1/admin/auth/login", authLimiter, async (req, res) => {
  if (!pool || !env.ADMIN_AUTH_SECRET) {
    res.status(503).json({ error: "Admin auth or database not configured." });
    return;
  }
  const parsed = z.object({
    email: z.string().email(),
    password: z.string().min(8),
    totpCode: z.string().optional().nullable()
  }).safeParse(req.body);
  if (!parsed.success) {
    res.status(400).json({ error: "Invalid credentials format" });
    return;
  }
  const { rows } = await pool.query(
    `SELECT id, email, password_hash, role, active FROM admin_accounts WHERE email = $1 LIMIT 1`,
    [parsed.data.email.toLowerCase()]
  );
  const admin = rows[0];
  if (!admin || !admin.active || !verifyPassword(parsed.data.password, admin.password_hash)) {
    res.status(401).json({ error: "Invalid email or password" });
    return;
  }
  const exp = Date.now() + 12 * 60 * 60 * 1000;
  const token = signAdminToken({ sub: admin.id, email: admin.email, role: admin.role, exp }, env.ADMIN_AUTH_SECRET);
  await pool.query(`UPDATE admin_accounts SET last_login_at = NOW() WHERE id = $1`, [admin.id]);
  await pool.query(
    `INSERT INTO admin_audit_logs (admin_id, admin_email, action, summary) VALUES ($1, $2, 'ADMIN_LOGIN', 'Signed into Admin APK')`,
    [admin.id, admin.email]
  );
  res.json({ token, adminEmail: admin.email, role: admin.role, expiresAt: new Date(exp).toISOString() });
});

app.post("/api/v1/admin/auth/logout", requireAdmin, (_req, res) => {
  res.json({ ok: true, message: "Signed out." });
});

app.get("/api/v1/admin/dashboard", requireAdmin, async (_req, res) => {
  const dbStatus = await checkDatabaseHealth();
  if (!pool || dbStatus !== "connected") {
    res.status(503).json({ error: "Neon database unavailable." });
    return;
  }
  const [sess, rep, set] = await Promise.all([
    pool.query(`
      SELECT
        COUNT(*)::int AS total,
        COUNT(*) FILTER (WHERE status = 'active' AND expires_at > NOW())::int AS active,
        COUNT(*) FILTER (WHERE status = 'suspended')::int AS suspended
      FROM anonymous_sessions`),
    pool.query(`SELECT COUNT(*)::int AS pending FROM abuse_reports WHERE status = 'pending'`),
    pool.query(`SELECT matching_enabled, maintenance_mode FROM system_settings WHERE id = 1`)
  ]);
  res.json({
    totalSessions: sess.rows[0].total,
    activeSessions: sess.rows[0].active,
    activeCalls: matchEngine.activeCallCount(),
    waitingQueue: matchEngine.size(),
    pendingReports: rep.rows[0].pending,
    suspendedSessions: sess.rows[0].suspended,
    turnProvider: env.TURN_PROVIDER,
    turnConfigured: isTurnConfigured(),
    backendStatus: "ok",
    databaseStatus: dbStatus,
    matchingEnabled: set.rows[0]?.matching_enabled ?? true,
    maintenanceMode: set.rows[0]?.maintenance_mode ?? false
  });
});

app.get("/api/v1/admin/reports", requireAdmin, async (req, res) => {
  const status = typeof req.query.status === "string" ? req.query.status : "pending";
  const { rows } = await pool!.query(
    `SELECT r.id, r.room_id AS "roomId", rep.session_ref AS "reporterRef", tgt.session_ref AS "reportedRef",
            r.category, r.details, r.status, r.priority, r.moderator_notes AS "moderatorNotes", r.created_at AS "createdAt"
     FROM abuse_reports r
     JOIN anonymous_sessions rep ON rep.id = r.reporter_id
     LEFT JOIN anonymous_sessions tgt ON tgt.id = r.reported_id
     WHERE r.status = $1
     ORDER BY (r.priority = 'urgent') DESC, r.created_at DESC
     LIMIT 100`,
    [status]
  );
  res.json(rows);
});

app.post("/api/v1/admin/reports/:id/resolve", requireAdmin, async (req, res) => {
  const admin = (req as express.Request & { admin: { sub: string; email: string } }).admin;
  const parsed = z.object({ status: z.enum(["reviewed", "resolved", "dismissed"]), moderatorNotes: z.string().max(500).default("") }).safeParse(req.body);
  if (!parsed.success) {
    res.status(400).json({ error: "Invalid resolve payload" });
    return;
  }
  await pool!.query(
    `UPDATE abuse_reports SET status = $2, moderator_notes = $3, updated_at = NOW() WHERE id = $1`,
    [req.params.id, parsed.data.status, parsed.data.moderatorNotes]
  );
  await pool!.query(
    `INSERT INTO admin_audit_logs (admin_id, admin_email, action, target_ref, summary) VALUES ($1, $2, 'RESOLVE_REPORT', $3, $4)`,
    [admin.sub, admin.email, req.params.id, `Status set to ${parsed.data.status}`]
  );
  res.json({ ok: true, message: "Report updated." });
});

app.get("/api/v1/admin/sessions", requireAdmin, async (req, res) => {
  const q = `%${typeof req.query.q === "string" ? req.query.q.slice(0, 40) : ""}%`;
  const { rows } = await pool!.query(
    `SELECT s.session_ref AS "sessionRef", s.display_alias AS "displayAlias", s.status,
            COUNT(r.id)::int AS "reportCount", s.created_at AS "createdAt", s.last_active_at AS "lastActiveAt"
     FROM anonymous_sessions s
     LEFT JOIN abuse_reports r ON r.reported_id = s.id
     WHERE s.session_ref ILIKE $1 OR s.display_alias ILIKE $1
     GROUP BY s.id
     ORDER BY s.created_at DESC
     LIMIT 50`,
    [q]
  );
  res.json(rows);
});

app.post("/api/v1/admin/sessions/:ref/restrict", requireAdmin, async (req, res) => {
  const admin = (req as express.Request & { admin: { sub: string; email: string } }).admin;
  const parsed = z.object({
    action: z.enum(["temp_suspend", "perm_suspend", "unban", "terminate"]),
    durationHours: z.number().int().min(1).max(8760).default(24),
    reason: z.string().max(240).default("Policy moderation")
  }).safeParse(req.body);
  if (!parsed.success) {
    res.status(400).json({ error: "Invalid restriction payload" });
    return;
  }
  const { rows } = await pool!.query(`SELECT id FROM anonymous_sessions WHERE session_ref = $1 LIMIT 1`, [req.params.ref]);
  if (!rows[0]) {
    res.status(404).json({ error: "Session not found" });
    return;
  }
  const sessionId = rows[0].id;
  if (parsed.data.action === "unban") {
    await pool!.query(`UPDATE anonymous_sessions SET status = 'active', updated_at = NOW() WHERE id = $1`, [sessionId]);
    await pool!.query(`UPDATE user_restrictions SET active = FALSE WHERE session_id = $1`, [sessionId]);
  } else if (parsed.data.action === "temp_suspend" || parsed.data.action === "perm_suspend") {
    const exp = parsed.data.action === "temp_suspend"
      ? new Date(Date.now() + parsed.data.durationHours * 3600_000).toISOString()
      : null;
    await pool!.query(`UPDATE anonymous_sessions SET status = 'suspended', updated_at = NOW() WHERE id = $1`, [sessionId]);
    await pool!.query(
      `INSERT INTO user_restrictions (session_id, restriction_type, reason, expires_at) VALUES ($1, $2, $3, $4)`,
      [sessionId, parsed.data.action, parsed.data.reason, exp]
    );
  }
  await pool!.query(
    `INSERT INTO admin_audit_logs (admin_id, admin_email, action, target_ref, summary) VALUES ($1, $2, $3, $4, $5)`,
    [admin.sub, admin.email, parsed.data.action.toUpperCase(), req.params.ref, parsed.data.reason]
  );
  res.json({ ok: true, message: "Moderation action applied." });
});

app.get("/api/v1/admin/settings", requireAdmin, async (_req, res) => {
  const { rows } = await pool!.query(
    `SELECT matching_enabled AS "matchingEnabled", maintenance_mode AS "maintenanceMode",
            skip_cooldown_seconds AS "skipCooldownSeconds", max_reports_per_hour AS "maxReportsPerHour",
            turn_ttl_seconds AS "turnTtlSeconds"
     FROM system_settings WHERE id = 1`
  );
  res.json(rows[0] ?? {});
});

app.put("/api/v1/admin/settings", requireAdmin, async (req, res) => {
  const admin = (req as express.Request & { admin: { sub: string; email: string } }).admin;
  const parsed = z.object({
    matchingEnabled: z.boolean(),
    maintenanceMode: z.boolean(),
    skipCooldownSeconds: z.number().int().min(0).max(120),
    maxReportsPerHour: z.number().int().min(1).max(100),
    turnTtlSeconds: z.number().int().min(60).max(3600)
  }).safeParse(req.body);
  if (!parsed.success) {
    res.status(400).json({ error: "Invalid settings" });
    return;
  }
  await pool!.query(
    `UPDATE system_settings SET matching_enabled = $1, maintenance_mode = $2,
       skip_cooldown_seconds = $3, max_reports_per_hour = $4, turn_ttl_seconds = $5, updated_at = NOW()
     WHERE id = 1`,
    [
      parsed.data.matchingEnabled,
      parsed.data.maintenanceMode,
      parsed.data.skipCooldownSeconds,
      parsed.data.maxReportsPerHour,
      parsed.data.turnTtlSeconds
    ]
  );
  await pool!.query(
    `INSERT INTO admin_audit_logs (admin_id, admin_email, action, summary) VALUES ($1, $2, 'UPDATE_SETTINGS', $3)`,
    [admin.sub, admin.email, `matching=${parsed.data.matchingEnabled}, maintenance=${parsed.data.maintenanceMode}`]
  );
  res.json({ ok: true, message: "System settings saved." });
});

app.post("/api/v1/admin/emergency-shutdown", requireAdmin, async (req, res) => {
  const admin = (req as express.Request & { admin: { sub: string; email: string } }).admin;
  await pool!.query(`UPDATE system_settings SET matching_enabled = FALSE, maintenance_mode = TRUE, updated_at = NOW() WHERE id = 1`);
  await pool!.query(
    `INSERT INTO admin_audit_logs (admin_id, admin_email, action, summary) VALUES ($1, $2, 'EMERGENCY_SHUTDOWN', 'Matching disabled immediately')`,
    [admin.sub, admin.email]
  );
  res.json({ ok: true, message: "Emergency shutdown active." });
});

app.get("/api/v1/admin/audit-logs", requireAdmin, async (_req, res) => {
  const { rows } = await pool!.query(
    `SELECT id, admin_email AS "adminEmail", action, target_ref AS "targetRef", summary, created_at AS "createdAt"
     FROM admin_audit_logs ORDER BY created_at DESC LIMIT 50`
  );
  res.json(rows);
});

const server = http.createServer(app);
const io = new Server(server, {
  cors: {
    origin: allowedOrigins.length > 0 ? allowedOrigins : false,
    credentials: true
  },
  transports: ["websocket"]
});
attachSignaling(io);

async function bootstrapAdminFromEnv(): Promise<void> {
  const email = env.BOOTSTRAP_ADMIN_EMAIL.trim().toLowerCase();
  const password = env.BOOTSTRAP_ADMIN_PASSWORD;
  if (!pool || !email || password.length < 8) return;
  try {
    const hash = hashPassword(password);
    await pool.query(
      `INSERT INTO admin_accounts (email, password_hash, role, active)
       VALUES ($1, $2, 'super_admin', TRUE)
       ON CONFLICT (email) DO NOTHING`,
      [email, hash]
    );
    console.log("[unvoice-backend] bootstrap admin checked");
  } catch (err) {
    console.error("[unvoice-backend] bootstrap admin skipped:", (err as Error).message);
  }
}

server.listen(env.PORT, () => {
  console.log(`[unvoice-backend] listening on port ${env.PORT} (${env.NODE_ENV})`);
  void bootstrapAdminFromEnv();
});
