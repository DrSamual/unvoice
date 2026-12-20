import crypto from "node:crypto";
import { env } from "../../config/env.js";

export interface IceServer {
  urls: string[];
  username?: string;
  credential?: string;
}

export interface TurnCredentialsPayload {
  iceServers: IceServer[];
  ttlSeconds: number;
  relayOnlyRequired: boolean;
  provider: string;
}

export function isTurnConfigured(): boolean {
  if (env.TURN_PROVIDER === "cloudflare") {
    return Boolean(env.TURN_API_KEY && env.TURN_API_SECRET);
  }
  if (env.TURN_PROVIDER === "coturn_hmac") {
    return Boolean(env.TURN_STATIC_URLS && env.TURN_API_SECRET);
  }
  if (env.TURN_PROVIDER === "static") {
    return Boolean(env.TURN_STATIC_URLS && env.TURN_USERNAME && env.TURN_API_SECRET);
  }
  return false;
}

/**
 * Generates short-lived TURN relay credentials without ever returning permanent secrets.
 */
export async function generateTurnCredentials(sessionRef: string): Promise<TurnCredentialsPayload> {
  const ttl = env.TURN_TTL;

  if (env.TURN_PROVIDER === "static" && env.TURN_STATIC_URLS && env.TURN_USERNAME && env.TURN_API_SECRET) {
    const urls = env.TURN_STATIC_URLS.split(",").map((u) => u.trim()).filter(Boolean);
    return {
      iceServers: [{ urls, username: env.TURN_USERNAME, credential: env.TURN_API_SECRET }],
      ttlSeconds: ttl,
      relayOnlyRequired: true,
      provider: "static"
    };
  }

  if (env.TURN_PROVIDER === "coturn_hmac" && env.TURN_STATIC_URLS && env.TURN_API_SECRET) {
    const expiresUnix = Math.floor(Date.now() / 1000) + ttl;
    const username = `${expiresUnix}:${sessionRef}`;
    const credential = crypto
      .createHmac("sha1", env.TURN_API_SECRET)
      .update(username)
      .digest("base64");
    const urls = env.TURN_STATIC_URLS.split(",").map((u) => u.trim()).filter(Boolean);
    return {
      iceServers: [{ urls, username, credential }],
      ttlSeconds: ttl,
      relayOnlyRequired: true,
      provider: "coturn_hmac"
    };
  }

  if (env.TURN_PROVIDER === "cloudflare" && env.TURN_API_KEY && env.TURN_API_SECRET) {
    // Cloudflare Calls TURN API key ID + API token stored in env
    const endpoint = `https://rtc.live.cloudflare.com/v1/turn/keys/${encodeURIComponent(env.TURN_API_KEY)}/credentials/generate`;
    const response = await fetch(endpoint, {
      method: "POST",
      headers: {
        Authorization: `Bearer ${env.TURN_API_SECRET}`,
        "Content-Type": "application/json"
      },
      body: JSON.stringify({ ttl })
    });
    if (!response.ok) {
      throw new Error(`TURN provider error (${response.status})`);
    }
    const data = (await response.json()) as { iceServers?: { urls: string | string[]; username?: string; credential?: string } };
    if (!data.iceServers) {
      throw new Error("TURN provider returned empty iceServers.");
    }
    const rawUrls = Array.isArray(data.iceServers.urls) ? data.iceServers.urls : [data.iceServers.urls];
    return {
      iceServers: [
        {
          urls: rawUrls,
          username: data.iceServers.username,
          credential: data.iceServers.credential
        }
      ],
      ttlSeconds: ttl,
      relayOnlyRequired: true,
      provider: "cloudflare"
    };
  }

  throw new Error("TURN provider is not configured on this backend. Set TURN_PROVIDER and credentials in Render.");
}
