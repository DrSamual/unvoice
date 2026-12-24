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
import { attachSignaling, kickSessionSocket, matchEngine } from "./sockets/signaling.js";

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

// Public Broadcast Bar notice controlled from Admin Vault
app.get("/api/v1/notice", async (_req, res) => {
  if (!pool) {
    res.json({ active: false, message: "" });
    return;
  }
  const { rows } = await pool
    .query(`SELECT broadcast_active, broadcast_message FROM system_settings WHERE id = 1`)
    .catch(() => ({ rows: [] }));
  const row = rows[0];
  res.json({
    active: Boolean(row?.broadcast_active && String(row?.broadcast_message || "").trim()),
    message: String(row?.broadcast_message || "").trim()
  });
});

function classifyUpdateLink(rawUrl: string): "telegram" | "drive" | "direct" {
  try {
    const host = new URL(rawUrl).hostname.toLowerCase();
    if (host === "t.me" || host.endsWith(".t.me") || host === "telegram.me" || host === "telegram.dog") {
      return "telegram";
    }
    if (host === "drive.google.com" || host === "docs.google.com") {
      return "drive";
    }
  } catch {
    // Fallback below
  }
  return "direct";
}

function isSafeHttpsUrl(value: string): boolean {
  if (!value.trim()) return true;
  try {
    const u = new URL(value.trim());
    return u.protocol === "https:" && u.hostname.length > 0;
  } catch {
    return false;
  }
}

const DEFAULT_TELEGRAM_CHANNEL_URL = "https://t.me/unvoicechat";

// Public in-app update configuration (supports Google Drive, Telegram, or direct HTTPS links)
app.get("/api/v1/app/update", async (_req, res) => {
  if (!pool) {
    res.json({
      enabled: false,
      latestVersionCode: 1,
      latestVersionName: "1.0",
      minSupportedVersionCode: 1,
      updateUrl: DEFAULT_TELEGRAM_CHANNEL_URL,
      updateNotes: "",
      telegramChannelUrl: DEFAULT_TELEGRAM_CHANNEL_URL,
      linkType: "telegram"
    });
    return;
  }
  const { rows } = await pool
    .query(
      `SELECT update_enabled,
              latest_version_code,
              latest_version_name,
              min_supported_version_code,
              update_url,
              update_notes,
              telegram_channel_url
       FROM system_settings WHERE id = 1`
    )
    .catch(() => ({ rows: [] }));
  const row = rows[0];
  const rawUpdateUrl = String(row?.update_url || DEFAULT_TELEGRAM_CHANNEL_URL).trim();
  const safeUpdateUrl = isSafeHttpsUrl(rawUpdateUrl) && rawUpdateUrl ? rawUpdateUrl : DEFAULT_TELEGRAM_CHANNEL_URL;
  const rawChannelUrl = String(row?.telegram_channel_url || DEFAULT_TELEGRAM_CHANNEL_URL).trim();
  const safeChannelUrl = isSafeHttpsUrl(rawChannelUrl) && rawChannelUrl ? rawChannelUrl : DEFAULT_TELEGRAM_CHANNEL_URL;
  res.json({
    enabled: row?.update_enabled !== false,
    latestVersionCode: Math.max(1, Number(row?.latest_version_code ?? 1)),
    latestVersionName: String(row?.latest_version_name || "1.0").trim().slice(0, 32),
    minSupportedVersionCode: Math.max(1, Number(row?.min_supported_version_code ?? 1)),
    updateUrl: safeUpdateUrl,
    updateNotes: String(row?.update_notes || "").trim().slice(0, 600),
    telegramChannelUrl: safeChannelUrl,
    linkType: classifyUpdateLink(safeUpdateUrl)
  });
});

// Vibe Check — optional post-call 👍 / 👎 aggregate rating (no text or audio stored)
app.post("/api/v1/call/feedback", requireSession, async (req, res) => {
  const s = (req as express.Request & { session: { id: string } }).session;
  const parsed = z.object({
    roomId: z.string().min(4).max(64),
    rating: z.union([z.literal(1), z.literal(-1)])
  }).safeParse(req.body);
  if (!parsed.success) {
    res.status(400).json({ error: "Invalid feedback payload" });
    return;
  }
  await pool!.query(
    `INSERT INTO call_feedback (room_id, session_id, rating)
     VALUES ($1, $2, $3)
     ON CONFLICT (room_id, session_id) DO UPDATE SET rating = EXCLUDED.rating`,
    [parsed.data.roomId, s.id, parsed.data.rating]
  ).catch(() => undefined);
  res.json({ ok: true, message: "Thanks for your Vibe Check!" });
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

  // Prevent the same user from reporting the same person or room repeatedly
  if (reportedId) {
    const dup = await pool!.query(
      `SELECT 1 FROM abuse_reports
       WHERE reporter_id = $1
         AND reported_id = $2
         AND ((room_id IS NOT NULL AND room_id = $3) OR created_at > NOW() - INTERVAL '7 days')
       LIMIT 1`,
      [s.id, reportedId, parsed.data.roomId ?? null]
    );
    if (dup.rows.length > 0) {
      res.status(409).json({ ok: false, message: "You already reported this user. Each person can only report once." });
      return;
    }
  } else if (parsed.data.roomId) {
    const dupRoom = await pool!.query(
      `SELECT 1 FROM abuse_reports WHERE reporter_id = $1 AND room_id = $2 LIMIT 1`,
      [s.id, parsed.data.roomId]
    );
    if (dupRoom.rows.length > 0) {
      res.status(409).json({ ok: false, message: "You already reported this conversation." });
      return;
    }
  }

  const priority = parsed.data.category === "child_safety" ? "urgent" : "normal";
  await pool!.query(
    `INSERT INTO abuse_reports (room_id, reporter_id, reported_id, category, details, priority)
     VALUES ($1, $2, $3, $4, $5, $6)`,
    [parsed.data.roomId ?? null, s.id, reportedId, parsed.data.category, parsed.data.details, priority]
  );

  // Auto-Guard: automatically suspend only when N UNIQUE reporters report the same user
  let autoSuspended = false;
  if (reportedId) {
    const settingsRes = await pool!.query(
      `SELECT auto_ban_unique_reports, auto_ban_hours FROM system_settings WHERE id = 1`
    ).catch(() => ({ rows: [] }));
    const threshold = Math.max(2, Number(settingsRes.rows[0]?.auto_ban_unique_reports ?? 4));
    const banHours = Math.max(1, Number(settingsRes.rows[0]?.auto_ban_hours ?? 24));

    const uniqRes = await pool!.query(
      `SELECT COUNT(DISTINCT reporter_id)::int AS unique_count
       FROM abuse_reports
       WHERE reported_id = $1
         AND status <> 'dismissed'
         AND created_at > NOW() - INTERVAL '7 days'`,
      [reportedId]
    );
    const uniqueCount = Number(uniqRes.rows[0]?.unique_count ?? 0);
    if (uniqueCount >= threshold) {
      const targetRes = await pool!.query(
        `SELECT session_ref, status FROM anonymous_sessions WHERE id = $1 LIMIT 1`,
        [reportedId]
      );
      const target = targetRes.rows[0];
      if (target && target.status === "active") {
        const exp = new Date(Date.now() + banHours * 3600_000).toISOString();
        await pool!.query(`UPDATE anonymous_sessions SET status = 'suspended', updated_at = NOW() WHERE id = $1`, [reportedId]);
        await pool!.query(
          `INSERT INTO user_restrictions (session_id, restriction_type, reason, expires_at)
           VALUES ($1, 'temp_suspend', $2, $3)`,
          [reportedId, `Auto-Guard: ${uniqueCount} unique reporters`, exp]
        );
        await pool!.query(
          `INSERT INTO admin_audit_logs (admin_email, action, target_ref, summary)
           VALUES ('auto-guard@system', 'AUTO_GUARD_BAN', $1, $2)`,
          [target.session_ref, `Auto-suspended for ${banHours}h after ${uniqueCount} unique reports`]
        );
        kickSessionSocket(io, reportedId, "Your voice session was temporarily suspended due to community safety reports.");
        autoSuspended = true;
      }
    }
  }

  res.status(201).json({
    ok: true,
    message: autoSuspended
      ? "Report submitted. Auto-Guard temporarily restricted this account."
      : priority === "urgent"
        ? "Urgent safety report escalated to top review priority."
        : "Report submitted safely for review."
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
    kickSessionSocket(io, sessionId, "Your voice session has been restricted by moderation.");
  } else if (parsed.data.action === "terminate") {
    kickSessionSocket(io, sessionId, "Your active voice session was ended by moderation.");
  }
  await pool!.query(
    `INSERT INTO admin_audit_logs (admin_id, admin_email, action, target_ref, summary) VALUES ($1, $2, $3, $4, $5)`,
    [admin.sub, admin.email, parsed.data.action.toUpperCase(), req.params.ref, parsed.data.reason]
  );
  res.json({ ok: true, message: "Moderation action applied." });
});

app.get("/api/v1/admin/settings", requireAdmin, async (_req, res) => {
  const { rows } = await pool!.query(
    `SELECT matching_enabled AS "matchingEnabled",
            maintenance_mode AS "maintenanceMode",
            skip_cooldown_seconds AS "skipCooldownSeconds",
            max_reports_per_hour AS "maxReportsPerHour",
            turn_ttl_seconds AS "turnTtlSeconds",
            auto_ban_unique_reports AS "autoBanUniqueReports",
            auto_ban_hours AS "autoBanHours",
            broadcast_message AS "broadcastMessage",
            broadcast_active AS "broadcastActive",
            update_enabled AS "updateEnabled",
            latest_version_code AS "latestVersionCode",
            latest_version_name AS "latestVersionName",
            min_supported_version_code AS "minSupportedVersionCode",
            update_url AS "updateUrl",
            update_notes AS "updateNotes",
            telegram_channel_url AS "telegramChannelUrl"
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
    turnTtlSeconds: z.number().int().min(60).max(3600),
    autoBanUniqueReports: z.number().int().min(2).max(20).default(4),
    autoBanHours: z.number().int().min(1).max(720).default(24),
    broadcastMessage: z.string().max(240).default(""),
    broadcastActive: z.boolean().default(false),
    updateEnabled: z.boolean().default(true),
    latestVersionCode: z.number().int().min(1).max(999999).default(1),
    latestVersionName: z.string().min(1).max(32).default("1.0"),
    minSupportedVersionCode: z.number().int().min(1).max(999999).default(1),
    updateUrl: z.string().max(500).refine(isSafeHttpsUrl, "Update URL must use https://").default(DEFAULT_TELEGRAM_CHANNEL_URL),
    updateNotes: z.string().max(600).default(""),
    telegramChannelUrl: z.string().max(500).refine(isSafeHttpsUrl, "Telegram URL must use https://").default(DEFAULT_TELEGRAM_CHANNEL_URL)
  }).safeParse(req.body);
  if (!parsed.success) {
    res.status(400).json({ error: parsed.error.issues[0]?.message || "Invalid settings" });
    return;
  }
  const cleanUpdateUrl = parsed.data.updateUrl.trim() || DEFAULT_TELEGRAM_CHANNEL_URL;
  const cleanChannelUrl = parsed.data.telegramChannelUrl.trim() || DEFAULT_TELEGRAM_CHANNEL_URL;
  await pool!.query(
    `UPDATE system_settings
       SET matching_enabled = $1,
           maintenance_mode = $2,
           skip_cooldown_seconds = $3,
           max_reports_per_hour = $4,
           turn_ttl_seconds = $5,
           auto_ban_unique_reports = $6,
           auto_ban_hours = $7,
           broadcast_message = $8,
           broadcast_active = $9,
           broadcast_updated_at = NOW(),
           update_enabled = $10,
           latest_version_code = $11,
           latest_version_name = $12,
           min_supported_version_code = $13,
           update_url = $14,
           update_notes = $15,
           telegram_channel_url = $16,
           updated_at = NOW()
     WHERE id = 1`,
    [
      parsed.data.matchingEnabled,
      parsed.data.maintenanceMode,
      parsed.data.skipCooldownSeconds,
      parsed.data.maxReportsPerHour,
      parsed.data.turnTtlSeconds,
      parsed.data.autoBanUniqueReports,
      parsed.data.autoBanHours,
      parsed.data.broadcastMessage.trim(),
      parsed.data.broadcastActive,
      parsed.data.updateEnabled,
      parsed.data.latestVersionCode,
      parsed.data.latestVersionName.trim(),
      parsed.data.minSupportedVersionCode,
      cleanUpdateUrl,
      parsed.data.updateNotes.trim(),
      cleanChannelUrl
    ]
  );
  await pool!.query(
    `INSERT INTO admin_audit_logs (admin_id, admin_email, action, summary) VALUES ($1, $2, 'UPDATE_SETTINGS', $3)`,
    [
      admin.sub,
      admin.email,
      `matching=${parsed.data.matchingEnabled}, autoGuard=${parsed.data.autoBanUniqueReports}u/${parsed.data.autoBanHours}h, update=v${parsed.data.latestVersionName}(#${parsed.data.latestVersionCode})`
    ]
  );
  res.json({ ok: true, message: "System settings saved." });
});

// TrendWave — real 7-day call & session activity plus Vibe Check ratio
app.get("/api/v1/admin/analytics", requireAdmin, async (_req, res) => {
  const [daysRes, feedbackRes, urgentRes] = await Promise.all([
    pool!.query(`
      WITH d AS (
        SELECT generate_series(CURRENT_DATE - INTERVAL '6 days', CURRENT_DATE, '1 day')::date AS day
      )
      SELECT TO_CHAR(d.day, 'Dy') AS label,
             COALESCE((SELECT COUNT(*)::int FROM call_sessions c WHERE c.started_at::date = d.day), 0) AS calls,
             COALESCE((SELECT COUNT(*)::int FROM anonymous_sessions s WHERE s.created_at::date = d.day), 0) AS sessions
      FROM d
      ORDER BY d.day ASC`),
    pool!.query(`
      SELECT
        COUNT(*) FILTER (WHERE rating = 1)::int AS likes,
        COUNT(*) FILTER (WHERE rating = -1)::int AS dislikes
      FROM call_feedback`),
    pool!.query(`SELECT COUNT(*)::int AS urgent FROM abuse_reports WHERE status = 'pending' AND priority = 'urgent'`)
  ]);
  res.json({
    days: daysRes.rows,
    likes: Number(feedbackRes.rows[0]?.likes ?? 0),
    dislikes: Number(feedbackRes.rows[0]?.dislikes ?? 0),
    urgentPending: Number(urgentRes.rows[0]?.urgent ?? 0)
  });
});

// Team Keys — change current admin password
app.post("/api/v1/admin/team/change-password", requireAdmin, async (req, res) => {
  const admin = (req as express.Request & { admin: { sub: string; email: string } }).admin;
  const parsed = z.object({
    currentPassword: z.string().min(8),
    newPassword: z.string().min(8).max(128)
  }).safeParse(req.body);
  if (!parsed.success) {
    res.status(400).json({ error: "New password must be at least 8 characters." });
    return;
  }
  const { rows } = await pool!.query(`SELECT password_hash FROM admin_accounts WHERE id = $1 LIMIT 1`, [admin.sub]);
  if (!rows[0] || !verifyPassword(parsed.data.currentPassword, rows[0].password_hash)) {
    res.status(401).json({ error: "Current password is incorrect." });
    return;
  }
  await pool!.query(`UPDATE admin_accounts SET password_hash = $1 WHERE id = $2`, [
    hashPassword(parsed.data.newPassword),
    admin.sub
  ]);
  await pool!.query(
    `INSERT INTO admin_audit_logs (admin_id, admin_email, action, summary) VALUES ($1, $2, 'CHANGE_PASSWORD', 'Admin updated password')`,
    [admin.sub, admin.email]
  );
  res.json({ ok: true, message: "Password updated securely." });
});

// Team Keys — add a new moderator (super_admin only)
app.post("/api/v1/admin/team/moderators", requireAdmin, async (req, res) => {
  const admin = (req as express.Request & { admin: { sub: string; email: string; role: string } }).admin;
  if (admin.role !== "super_admin") {
    res.status(403).json({ error: "Only super_admin can add team members." });
    return;
  }
  const parsed = z.object({
    email: z.string().email(),
    password: z.string().min(8).max(128),
    role: z.enum(["moderator", "analyst"]).default("moderator")
  }).safeParse(req.body);
  if (!parsed.success) {
    res.status(400).json({ error: "Valid email and 8+ char password required." });
    return;
  }
  const email = parsed.data.email.toLowerCase();
  const exists = await pool!.query(`SELECT 1 FROM admin_accounts WHERE email = $1 LIMIT 1`, [email]);
  if (exists.rows.length > 0) {
    res.status(409).json({ error: "An account with that email already exists." });
    return;
  }
  await pool!.query(
    `INSERT INTO admin_accounts (email, password_hash, role, active) VALUES ($1, $2, $3, TRUE)`,
    [email, hashPassword(parsed.data.password), parsed.data.role]
  );
  await pool!.query(
    `INSERT INTO admin_audit_logs (admin_id, admin_email, action, target_ref, summary) VALUES ($1, $2, 'ADD_TEAM_MEMBER', $3, $4)`,
    [admin.sub, admin.email, email, `Added ${parsed.data.role}`]
  );
  res.status(201).json({ ok: true, message: `${parsed.data.role} account created.` });
});

// Purge Vault — safe one-tap cleanup for Neon free-tier storage
app.post("/api/v1/admin/cleanup", requireAdmin, async (req, res) => {
  const admin = (req as express.Request & { admin: { sub: string; email: string } }).admin;
  const sessDel = await pool!.query(
    `DELETE FROM anonymous_sessions WHERE (status IN ('revoked', 'expired') OR expires_at < NOW()) AND updated_at < NOW() - INTERVAL '7 days'`
  );
  const callDel = await pool!.query(
    `DELETE FROM call_sessions WHERE status <> 'active' AND started_at < NOW() - INTERVAL '30 days'`
  );
  const logDel = await pool!.query(
    `DELETE FROM admin_audit_logs WHERE created_at < NOW() - INTERVAL '90 days'`
  );
  const removed = (sessDel.rowCount ?? 0) + (callDel.rowCount ?? 0) + (logDel.rowCount ?? 0);
  await pool!.query(
    `INSERT INTO admin_audit_logs (admin_id, admin_email, action, summary) VALUES ($1, $2, 'PURGE_VAULT', $3)`,
    [admin.sub, admin.email, `Cleaned ${removed} old records`]
  );
  res.json({ ok: true, message: `Cleaned ${removed} old records.` });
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

async function ensureSchemaUpgrades(): Promise<void> {
  if (!pool) return;
  try {
    await pool.query(`
      ALTER TABLE system_settings
        ADD COLUMN IF NOT EXISTS auto_ban_unique_reports INT NOT NULL DEFAULT 4,
        ADD COLUMN IF NOT EXISTS auto_ban_hours INT NOT NULL DEFAULT 24,
        ADD COLUMN IF NOT EXISTS broadcast_message TEXT NOT NULL DEFAULT '',
        ADD COLUMN IF NOT EXISTS broadcast_active BOOLEAN NOT NULL DEFAULT FALSE,
        ADD COLUMN IF NOT EXISTS broadcast_updated_at TIMESTAMPTZ,
        ADD COLUMN IF NOT EXISTS update_enabled BOOLEAN NOT NULL DEFAULT TRUE,
        ADD COLUMN IF NOT EXISTS latest_version_code INT NOT NULL DEFAULT 1,
        ADD COLUMN IF NOT EXISTS latest_version_name VARCHAR(32) NOT NULL DEFAULT '1.0',
        ADD COLUMN IF NOT EXISTS min_supported_version_code INT NOT NULL DEFAULT 1,
        ADD COLUMN IF NOT EXISTS update_url TEXT NOT NULL DEFAULT 'https://t.me/unvoicechat',
        ADD COLUMN IF NOT EXISTS update_notes TEXT NOT NULL DEFAULT '',
        ADD COLUMN IF NOT EXISTS telegram_channel_url TEXT NOT NULL DEFAULT 'https://t.me/unvoicechat';
    `);
    await pool.query(`
      CREATE TABLE IF NOT EXISTS call_feedback (
        id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
        room_id VARCHAR(64) NOT NULL,
        session_id UUID NOT NULL REFERENCES anonymous_sessions(id) ON DELETE CASCADE,
        rating SMALLINT NOT NULL CHECK (rating IN (-1, 1)),
        created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
        UNIQUE (room_id, session_id)
      );
    `);
    await pool.query(`
      CREATE UNIQUE INDEX IF NOT EXISTS idx_reports_unique_room_reporter
        ON abuse_reports (room_id, reporter_id)
        WHERE room_id IS NOT NULL;
    `);
    console.log("[unvoice-backend] schema upgrades ensured");
  } catch (err) {
    console.error("[unvoice-backend] schema upgrade skipped:", (err as Error).message);
  }
}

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
  void ensureSchemaUpgrades().then(() => bootstrapAdminFromEnv());
});
