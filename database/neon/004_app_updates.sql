-- 004_app_updates.sql
-- Adds remote in-app update configuration & official Telegram channel URL to system_settings.

ALTER TABLE system_settings
  ADD COLUMN IF NOT EXISTS update_enabled BOOLEAN NOT NULL DEFAULT TRUE,
  ADD COLUMN IF NOT EXISTS latest_version_code INT NOT NULL DEFAULT 1,
  ADD COLUMN IF NOT EXISTS latest_version_name VARCHAR(32) NOT NULL DEFAULT '1.0',
  ADD COLUMN IF NOT EXISTS min_supported_version_code INT NOT NULL DEFAULT 1,
  ADD COLUMN IF NOT EXISTS update_url TEXT NOT NULL DEFAULT 'https://t.me/unvoicechat',
  ADD COLUMN IF NOT EXISTS update_notes TEXT NOT NULL DEFAULT '',
  ADD COLUMN IF NOT EXISTS telegram_channel_url TEXT NOT NULL DEFAULT 'https://t.me/unvoicechat';

UPDATE system_settings
SET
  update_url = COALESCE(NULLIF(BTRIM(update_url), ''), 'https://t.me/unvoicechat'),
  telegram_channel_url = COALESCE(NULLIF(BTRIM(telegram_channel_url), ''), 'https://t.me/unvoicechat')
WHERE id = 1;
