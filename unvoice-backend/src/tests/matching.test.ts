import test from "node:test";
import assert from "node:assert/strict";
import { InMemoryMatchEngine, type QueueEntry } from "../modules/matching/queueEngine.js";
import { hashPassword, hashToken, signAdminToken, verifyAdminToken, verifyPassword } from "../utils/crypto.js";

function entry(id: string, lang = "Any Language", interests: string[] = []): QueueEntry {
  return {
    sessionId: id,
    sessionRef: `uv_${id}`,
    displayAlias: `Echo ${id}`,
    socketId: `sock_${id}`,
    language: lang,
    interests,
    matchingMode: "language",
    joinedAt: Date.now()
  };
}

test("matches two eligible users atomically and excludes blocked pairs", () => {
  const engine = new InMemoryMatchEngine();
  engine.enqueue(entry("u1", "Bengali", ["Music"]));
  engine.enqueue(entry("u2", "English", ["Travel"]));

  // Blocked against u1 should skip u1 and match u2
  const room = engine.tryMatch(entry("u3", "Bengali", ["Music"]), (a, b) => (a === "u3" && b === "u1"));
  assert.ok(room);
  assert.equal(room.b.sessionId, "u2");
  assert.equal(engine.activeCallCount(), 1);
  assert.equal(engine.size(), 1);

  engine.closeRoom(room.roomId);
  assert.equal(engine.activeCallCount(), 0);
});

test("hashes passwords and verifies signed admin tokens", () => {
  const hash = hashPassword("StrongPass!2026");
  assert.equal(verifyPassword("StrongPass!2026", hash), true);
  assert.equal(verifyPassword("WrongPass", hash), false);
  assert.notEqual(hashToken("secret-token"), "secret-token");

  const secret = "test-signing-secret-please-replace-in-prod";
  const token = signAdminToken({ sub: "1", email: "mod@unvoice.example", role: "super_admin", exp: Date.now() + 60_000 }, secret);
  const payload = verifyAdminToken(token, secret);
  assert.equal(payload?.role, "super_admin");
  assert.equal(verifyAdminToken(token, "wrong-secret"), null);
});
