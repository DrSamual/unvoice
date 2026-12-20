import { generateRoomId } from "../../utils/crypto.js";

export interface QueueEntry {
  sessionId: string;
  sessionRef: string;
  displayAlias: string;
  socketId: string;
  language: string;
  interests: string[];
  matchingMode: "worldwide" | "language" | "interests";
  joinedAt: number;
  lastPartnerId?: string;
}

export interface ActiveRoom {
  roomId: string;
  a: QueueEntry;
  b: QueueEntry;
  createdAt: number;
}

export interface MatchQueueAdapter {
  enqueue(entry: QueueEntry): void;
  remove(sessionId: string): void;
  size(): number;
}

/**
 * Single-instance in-memory matching queue with atomic synchronous reservation.
 * NOTE: Designed strictly for single-instance Render Free MVP.
 * Replace with a Redis-backed MatchQueueAdapter before scaling horizontally.
 */
export class InMemoryMatchEngine implements MatchQueueAdapter {
  private queue: QueueEntry[] = [];
  private activeRooms = new Map<string, ActiveRoom>();
  private sessionToRoom = new Map<string, string>();
  private reservedSessions = new Set<string>();

  enqueue(entry: QueueEntry): void {
    this.remove(entry.sessionId);
    if (this.sessionToRoom.has(entry.sessionId)) return;
    this.queue.push(entry);
  }

  remove(sessionId: string): void {
    this.queue = this.queue.filter((item) => item.sessionId !== sessionId);
  }

  size(): number {
    return this.queue.length;
  }

  activeCallCount(): number {
    return this.activeRooms.size;
  }

  getRoom(roomId: string): ActiveRoom | undefined {
    return this.activeRooms.get(roomId);
  }

  getRoomForSession(sessionId: string): ActiveRoom | undefined {
    const id = this.sessionToRoom.get(sessionId);
    return id ? this.activeRooms.get(id) : undefined;
  }

  tryMatch(
    candidate: QueueEntry,
    isBlockedPair: (a: string, b: string) => boolean
  ): ActiveRoom | null {
    if (this.reservedSessions.has(candidate.sessionId)) return null;
    if (this.sessionToRoom.has(candidate.sessionId)) return null;

    let bestIndex = -1;
    let bestScore = -1;

    for (let i = 0; i < this.queue.length; i++) {
      const other = this.queue[i];
      if (other.sessionId === candidate.sessionId) continue;
      if (this.reservedSessions.has(other.sessionId)) continue;
      if (this.sessionToRoom.has(other.sessionId)) continue;
      if (isBlockedPair(candidate.sessionId, other.sessionId)) continue;

      let score = 1;
      if (candidate.lastPartnerId && other.sessionId === candidate.lastPartnerId) {
        score -= 5; // avoid immediate repeat when possible
      }
      if (
        candidate.language !== "Any Language" &&
        candidate.language === other.language
      ) {
        score += candidate.matchingMode === "language" ? 10 : 3;
      }
      const sharedInterests = candidate.interests.filter((t) => other.interests.includes(t)).length;
      if (sharedInterests > 0) {
        score += candidate.matchingMode === "interests" ? sharedInterests * 5 : sharedInterests;
      }

      if (score > bestScore) {
        bestScore = score;
        bestIndex = i;
      }
    }

    if (bestIndex === -1) return null;

    const partner = this.queue.splice(bestIndex, 1)[0];
    this.remove(candidate.sessionId);

    // Atomic reservation
    this.reservedSessions.add(candidate.sessionId);
    this.reservedSessions.add(partner.sessionId);

    const room: ActiveRoom = {
      roomId: generateRoomId(),
      a: candidate,
      b: partner,
      createdAt: Date.now()
    };

    this.activeRooms.set(room.roomId, room);
    this.sessionToRoom.set(candidate.sessionId, room.roomId);
    this.sessionToRoom.set(partner.sessionId, room.roomId);
    this.reservedSessions.delete(candidate.sessionId);
    this.reservedSessions.delete(partner.sessionId);
    return room;
  }

  closeRoom(roomId: string): ActiveRoom | undefined {
    const room = this.activeRooms.get(roomId);
    if (!room) return undefined;
    this.activeRooms.delete(roomId);
    this.sessionToRoom.delete(room.a.sessionId);
    this.sessionToRoom.delete(room.b.sessionId);
    return room;
  }
}
