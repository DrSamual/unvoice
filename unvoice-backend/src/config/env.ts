import { z } from "zod";

const envSchema = z.object({
  NODE_ENV: z.enum(["development", "production", "test"]).default("development"),
  PORT: z.coerce.number().default(3000),
  DATABASE_URL: z.string().optional().default(""),
  TURN_PROVIDER: z.enum(["cloudflare", "coturn_hmac", "static", "none"]).default("none"),
  TURN_API_KEY: z.string().optional().default(""),
  TURN_API_SECRET: z.string().optional().default(""),
  TURN_STATIC_URLS: z.string().optional().default(""),
  TURN_USERNAME: z.string().optional().default(""),
  TURN_TTL: z.coerce.number().min(60).max(3600).default(600),
  ADMIN_AUTH_SECRET: z.string().optional().default(""),
  BOOTSTRAP_ADMIN_EMAIL: z.string().optional().default(""),
  BOOTSTRAP_ADMIN_PASSWORD: z.string().optional().default(""),
  ALLOWED_ORIGINS: z.string().optional().default("")
});

export const env = envSchema.parse(process.env);

export const allowedOrigins = env.ALLOWED_ORIGINS
  .split(",")
  .map((s) => s.trim())
  .filter(Boolean);
