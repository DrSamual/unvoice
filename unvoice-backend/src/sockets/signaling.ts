import type { Server, Socket } from "socket.io";
import { pool } from "../database/pool.js";
import { hashToken } from "../utils/crypto.js";
import { InMemoryMatchEngine, type QueueEntry } from "../modules/matching/queueEngine.js";

export const matchEngine = new InMemoryMatchEngine();
const lastPartnerMap = new Map<string, string>();

async function loadBlockedSet(sessionId: string): Promise<Set<string>> {
  const blocked = new Set<string>();
  if (!pool) return blocked;
  const { rows } = await pool.query(
    `SELECT blocker_id, blocked_id FROM user_blocks WHERE blocker_id = $1 OR blocked_id = $1`,
    [sessionId]
  );
  for (const r of rows) {
    if (r.blocker_id === sessionId) blocked.add(r.blocked_id);
    if (r.blocked_id === sessionId) blocked.add(r.blocker_id);
  }
  return blocked;
}

export function attachSignaling(io: Server): void {
  io.use(async (socket, next) => {
    const rawToken = socket.handshake.auth?.token;
    if (typeof rawToken !== "string" || rawToken.length < 16) {
      return next(new Error("Missing or invalid session token"));
    }
    if (!pool) {
      return next(new Error("Database is not configured on backend"));
    }
    try {
      const tokenHash = hashToken(rawToken);
      const { rows } = await pool.query(
        `SELECT id, session_ref, display_alias, status, expires_at
         FROM anonymous_sessions WHERE token_hash = $1 LIMIT 1`,
        [tokenHash]
      );
      const session = rows[0];
      if (!session || session.status !== "active" || new Date(session.expires_at) < new Date()) {
        return next(new Error("Session expired or suspended"));
      }
      socket.data.session = session;
      return next();
    } catch {
      return next(new Error("Session validation failed"));
    }
  });

  const emitPresence = () => {
    io.emit("presence:update", { activeUsers: io.sockets.sockets.size });
  };

  io.on("connection", (socket: Socket) => {
    const session = socket.data.session as { id: string; session_ref: string; display_alias: string };
    emitPresence();

    socket.on("queue:join", async (payload: { language?: string; interests?: string[]; matchingMode?: string }) => {
      try {
        if (pool) {
          const { rows } = await pool.query(`SELECT matching_enabled, maintenance_mode FROM system_settings WHERE id = 1`);
          const s = rows[0];
          if (s && (!s.matching_enabled || s.maintenance_mode)) {
            socket.emit("unvoice:error", { message: "Matching is temporarily paused for maintenance." });
            return;
          }
        }

        const blocked = await loadBlockedSet(session.id);
        const entry: QueueEntry = {
          sessionId: session.id,
          sessionRef: session.session_ref,
          displayAlias: session.display_alias,
          socketId: socket.id,
          language: typeof payload?.language === "string" ? payload.language.slice(0, 40) : "Any Language",
          interests: Array.isArray(payload?.interests) ? payload.interests.slice(0, 10).map(String) : [],
          matchingMode:
            payload?.matchingMode === "language" || payload?.matchingMode === "interests"
              ? payload.matchingMode
              : "worldwide",
          joinedAt: Date.now(),
          lastPartnerId: lastPartnerMap.get(session.id)
        };

        const room = matchEngine.tryMatch(entry, (a, b) => blocked.has(a) || blocked.has(b));
        if (!room) {
          matchEngine.enqueue(entry);
          socket.emit("queue:joined", { message: "Connected to worldwide queue. Waiting for a partner…" });
          return;
        }

        lastPartnerMap.set(room.a.sessionId, room.b.sessionId);
        lastPartnerMap.set(room.b.sessionId, room.a.sessionId);

        const socketA = io.sockets.sockets.get(room.a.socketId);
        const socketB = io.sockets.sockets.get(room.b.socketId);
        socketA?.join(room.roomId);
        socketB?.join(room.roomId);

        if (pool) {
          await pool.query(
            `INSERT INTO call_sessions (room_id, session_a_id, session_b_id, status) VALUES ($1, $2, $3, 'active')`,
            [room.roomId, room.a.sessionId, room.b.sessionId]
          );
        }

        socketA?.emit("match:found", {
          roomId: room.roomId,
          partnerAlias: room.b.displayAlias,
          isInitiator: true
        });
        socketB?.emit("match:found", {
          roomId: room.roomId,
          partnerAlias: room.a.displayAlias,
          isInitiator: false
        });
      } catch {
        socket.emit("unvoice:error", { message: "Matching failed safely. Please retry." });
      }
    });

    socket.on("queue:leave", () => {
      matchEngine.remove(session.id);
    });

    const relayEvent = (event: "webrtc:offer" | "webrtc:answer" | "webrtc:ice", data: Record<string, unknown>) => {
      const roomId = typeof data?.roomId === "string" ? data.roomId : "";
      const room = matchEngine.getRoom(roomId);
      if (!room) return;
      if (room.a.sessionId !== session.id && room.b.sessionId !== session.id) return;
      socket.to(roomId).emit(event, data);
    };

    socket.on("webrtc:offer", (d) => relayEvent("webrtc:offer", d));
    socket.on("webrtc:answer", (d) => relayEvent("webrtc:answer", d));
    socket.on("webrtc:ice", (d) => relayEvent("webrtc:ice", d));

    // Transient Echo Reactions (never persisted to database)
    const allowedReactions = new Set(["👍", "😂", "❤️", "👋"]);
    socket.on("call:reaction", (data: { roomId?: string; emoji?: string }) => {
      const roomId = typeof data?.roomId === "string" ? data.roomId : "";
      const emoji = typeof data?.emoji === "string" ? data.emoji : "";
      if (!allowedReactions.has(emoji)) return;
      const room = matchEngine.getRoom(roomId);
      if (!room) return;
      if (room.a.sessionId !== session.id && room.b.sessionId !== session.id) return;
      socket.to(roomId).emit("call:reaction", { roomId, emoji });
    });

    const handleLeave = async (roomId?: string, reason = "partner_left") => {
      const active = roomId ? matchEngine.getRoom(roomId) : matchEngine.getRoomForSession(session.id);
      if (!active) return;
      matchEngine.closeRoom(active.roomId);
      socket.to(active.roomId).emit("call:partner_left", { roomId: active.roomId });
      io.in(active.roomId).socketsLeave(active.roomId);
      if (pool) {
        await pool
          .query(
            `UPDATE call_sessions SET status = 'ended', end_reason = $2, ended_at = NOW() WHERE room_id = $1`,
            [active.roomId, reason]
          )
          .catch(() => undefined);
      }
    };

    socket.on("call:leave", (data: { roomId?: string }) => {
      void handleLeave(data?.roomId, "user_left");
    });

    socket.on("disconnect", () => {
      matchEngine.remove(session.id);
      void handleLeave(undefined, "disconnected");
      emitPresence();
    });
  });
}

export function kickSessionSocket(io: Server, sessionId: string, message = "Your session has been suspended."): void {
  matchEngine.remove(sessionId);
  for (const [, sock] of io.sockets.sockets) {
    if (sock.data.session?.id === sessionId) {
      sock.emit("unvoice:error", { message });
      sock.disconnect(true);
    }
  }
}
