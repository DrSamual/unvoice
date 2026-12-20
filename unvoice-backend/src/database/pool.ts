import pg from "pg";
import { env } from "../config/env.js";

const { Pool } = pg;

export const dbConfigured = Boolean(env.DATABASE_URL);

export const pool = dbConfigured
  ? new Pool({
      connectionString: env.DATABASE_URL,
      max: 15,
      idleTimeoutMillis: 30000,
      connectionTimeoutMillis: 5000
    })
  : null;

if (pool) {
  pool.on("error", (err) => {
    console.error("[neon-db] Unexpected idle client error:", err.message);
  });
}

export async function checkDatabaseHealth(): Promise<"connected" | "unconfigured" | "unreachable"> {
  if (!pool) return "unconfigured";
  try {
    await pool.query("SELECT 1");
    return "connected";
  } catch {
    return "unreachable";
  }
}
