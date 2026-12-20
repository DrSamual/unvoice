-- Data retention cleanup helper for Neon PostgreSQL.
-- Schedule via Render Cron Job or external secure scheduler.

-- Expire outdated anonymous sessions
UPDATE anonymous_sessions
SET status = 'expired', updated_at = NOW()
WHERE status = 'active' AND expires_at < NOW();

-- Purge ended call metadata older than 7 days (audio is never stored)
DELETE FROM call_sessions
WHERE ended_at IS NOT NULL AND ended_at < NOW() - INTERVAL '7 days';

-- Lift expired temporary restrictions
UPDATE user_restrictions
SET active = FALSE
WHERE active = TRUE AND restriction_type = 'temp_suspend' AND expires_at IS NOT NULL AND expires_at < NOW();

-- Purge expired un-reported anonymous sessions older than 30 days
DELETE FROM anonymous_sessions
WHERE status = 'expired'
  AND expires_at < NOW() - INTERVAL '30 days'
  AND id NOT IN (SELECT reporter_id FROM abuse_reports)
  AND id NOT IN (SELECT reported_id FROM abuse_reports WHERE reported_id IS NOT NULL);
