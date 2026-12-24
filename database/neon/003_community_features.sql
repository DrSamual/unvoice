-- Unvoice — Neon PostgreSQL Migration 003 (Community, Broadcast, Auto-Guard, Vibe Check)
-- These upgrades also run idempotently on backend startup.

ALTER TABLE system_settings
  ADD COLUMN IF NOT EXISTS auto_ban_unique_reports INT NOT NULL DEFAULT 4,
  ADD COLUMN IF NOT EXISTS auto_ban_hours INT NOT NULL DEFAULT 24,
  ADD COLUMN IF NOT EXISTS broadcast_message TEXT NOT NULL DEFAULT '',
  ADD COLUMN IF NOT EXISTS broadcast_active BOOLEAN NOT NULL DEFAULT FALSE,
  ADD COLUMN IF NOT EXISTS broadcast_updated_at TIMESTAMPTZ;

CREATE TABLE IF NOT EXISTS call_feedback (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  room_id VARCHAR(64) NOT NULL,
  session_id UUID NOT NULL REFERENCES anonymous_sessions(id) ON DELETE CASCADE,
  rating SMALLINT NOT NULL CHECK (rating IN (-1, 1)),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  UNIQUE (room_id, session_id)
);
CREATE INDEX IF NOT EXISTS idx_feedback_created ON call_feedback (created_at DESC);

-- Prevent the same user from submitting duplicate reports against the same target/room
CREATE UNIQUE INDEX IF NOT EXISTS idx_reports_unique_room_reporter
  ON abuse_reports (room_id, reporter_id)
  WHERE room_id IS NOT NULL;
