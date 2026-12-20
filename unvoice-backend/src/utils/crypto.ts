import crypto from "node:crypto";

const ALIAS_PREFIXES = [
  "Echo", "Aurora", "Nova", "Cobalt", "Lyric", "Drift", "Zen", "Orbit", "Pulse", "Mist"
];

export function generateSessionToken(): string {
  return crypto.randomBytes(32).toString("base64url");
}

export function hashToken(raw: string): string {
  return crypto.createHash("sha256").update(raw).digest("hex");
}

export function generateSessionRef(): string {
  return `uv_${crypto.randomBytes(6).toString("hex")}`;
}

export function generateDisplayAlias(): string {
  const prefix = ALIAS_PREFIXES[crypto.randomInt(ALIAS_PREFIXES.length)];
  const num = crypto.randomInt(100, 999);
  return `${prefix} ${num}`;
}

export function generateRoomId(): string {
  return `room_${crypto.randomBytes(12).toString("hex")}`;
}

export function hashPassword(password: string): string {
  const salt = crypto.randomBytes(16).toString("hex");
  const hash = crypto.scryptSync(password, salt, 64).toString("hex");
  return `${salt}:${hash}`;
}

export function verifyPassword(password: string, stored: string): boolean {
  const [salt, expectedHex] = stored.split(":");
  if (!salt || !expectedHex) return false;
  const derived = crypto.scryptSync(password, salt, 64);
  const expected = Buffer.from(expectedHex, "hex");
  if (derived.length !== expected.length) return false;
  return crypto.timingSafeEqual(derived, expected);
}

export function signAdminToken(payload: { sub: string; email: string; role: string; exp: number }, secret: string): string {
  const body = Buffer.from(JSON.stringify(payload)).toString("base64url");
  const sig = crypto.createHmac("sha256", secret).update(body).digest("base64url");
  return `${body}.${sig}`;
}

export function verifyAdminToken(
  token: string,
  secret: string
): { sub: string; email: string; role: string; exp: number } | null {
  if (!secret) return null;
  const [body, sig] = token.split(".");
  if (!body || !sig) return null;
  const expected = crypto.createHmac("sha256", secret).update(body).digest("base64url");
  const a = Buffer.from(sig);
  const b = Buffer.from(expected);
  if (a.length !== b.length || !crypto.timingSafeEqual(a, b)) return null;
  try {
    const parsed = JSON.parse(Buffer.from(body, "base64url").toString("utf8"));
    if (typeof parsed.exp !== "number" || Date.now() > parsed.exp) return null;
    return parsed;
  } catch {
    return null;
  }
}
