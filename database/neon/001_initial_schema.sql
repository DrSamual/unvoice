-- Unvoice — Neon PostgreSQL Schema Migration 001
-- Run against Neon using DIRECT_URL (not pooled URL).
-- Never expose DATABASE_URL inside Android APKs.

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- 1. Anonymous sessions (hashed tokens only — raw tokens are never stored)
CREATE TABLE IF NOT EXISTS anonymous_sessions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    session_ref VARCHAR(32) UNIQUE NOT NULL,
    token_hash TEXT UNIQUE NOT NULL,
    display_alias VARCHAR(40) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'active'
        CHECK (status IN ('active', 'suspended', 'revoked', 'expired')),
    client_platform VARCHAR(16) NOT NULL DEFAULT 'android',
    app_version VARCHAR(16) NOT NULL DEFAULT '1.0.0',
    last_active_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_sessions_status_exp ON anonymous_sessions (status, expires_at);
CREATE INDEX IF NOT EXISTS idx_sessions_ref ON anonymous_sessions (session_ref);

-- 2. Optional user matching preferences
CREATE TABLE IF NOT EXISTS user_preferences (
    session_id UUID PRIMARY KEY REFERENCES anonymous_sessions(id) ON DELETE CASCADE,
    language VARCHAR(40) NOT NULL DEFAULT 'Any Language',
    interests TEXT[] NOT NULL DEFAULT '{}',
    matching_mode VARCHAR(20) NOT NULL DEFAULT 'worldwide'
        CHECK (matching_mode IN ('worldwide', 'language', 'interests')),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 3. All-ages safety acknowledgement log (no identity documents collected)
CREATE TABLE IF NOT EXISTS safety_acknowledgements (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    session_id UUID NOT NULL REFERENCES anonymous_sessions(id) ON DELETE CASCADE,
    policy_version VARCHAR(16) NOT NULL,
    acknowledged_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_safety_ack_session ON safety_acknowledgements (session_id);

-- 4. Call metadata (NO voice audio is ever stored)
CREATE TABLE IF NOT EXISTS call_sessions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    room_id VARCHAR(64) UNIQUE NOT NULL,
    session_a_id UUID NOT NULL REFERENCES anonymous_sessions(id) ON DELETE CASCADE,
    session_b_id UUID NOT NULL REFERENCES anonymous_sessions(id) ON DELETE CASCADE,
    status VARCHAR(24) NOT NULL DEFAULT 'active'
        CHECK (status IN ('active', 'ended', 'terminated', 'failed')),
    end_reason VARCHAR(40),
    started_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    ended_at TIMESTAMPTZ
);
CREATE INDEX IF NOT EXISTS idx_calls_status ON call_sessions (status, started_at DESC);

-- 5. User block list
CREATE TABLE IF NOT EXISTS user_blocks (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    blocker_id UUID NOT NULL REFERENCES anonymous_sessions(id) ON DELETE CASCADE,
    blocked_id UUID NOT NULL REFERENCES anonymous_sessions(id) ON DELETE CASCADE,
    reason VARCHAR(64) NOT NULL DEFAULT 'user_blocked',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (blocker_id, blocked_id)
);
CREATE INDEX IF NOT EXISTS idx_blocks_pair ON user_blocks (blocker_id, blocked_id);

-- 6. Abuse & safety reports (child_safety flagged highest priority)
CREATE TABLE IF NOT EXISTS abuse_reports (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    room_id VARCHAR(64),
    reporter_id UUID NOT NULL REFERENCES anonymous_sessions(id) ON DELETE CASCADE,
    reported_id UUID REFERENCES anonymous_sessions(id) ON DELETE SET NULL,
    category VARCHAR(32) NOT NULL
        CHECK (category IN (
            'harassment', 'hate_speech', 'inappropriate_content',
            'threats', 'spam', 'impersonation', 'child_safety', 'other'
        )),
    details TEXT NOT NULL DEFAULT '',
    priority VARCHAR(16) NOT NULL DEFAULT 'normal'
        CHECK (priority IN ('normal', 'urgent')),
    status VARCHAR(20) NOT NULL DEFAULT 'pending'
        CHECK (status IN ('pending', 'reviewed', 'resolved', 'dismissed')),
    moderator_notes TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_reports_status_prio ON abuse_reports (status, priority DESC, created_at DESC);

-- 7. Moderation restrictions
CREATE TABLE IF NOT EXISTS user_restrictions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    session_id UUID NOT NULL REFERENCES anonymous_sessions(id) ON DELETE CASCADE,
    restriction_type VARCHAR(24) NOT NULL
        CHECK (restriction_type IN ('cooldown', 'temp_suspend', 'perm_suspend')),
    reason TEXT NOT NULL,
    expires_at TIMESTAMPTZ,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_restrictions_active ON user_restrictions (session_id, active);

-- 8. System settings (single config row id = 1)
CREATE TABLE IF NOT EXISTS system_settings (
    id INT PRIMARY KEY CHECK (id = 1),
    matching_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    maintenance_mode BOOLEAN NOT NULL DEFAULT FALSE,
    skip_cooldown_seconds INT NOT NULL DEFAULT 5,
    max_reports_per_hour INT NOT NULL DEFAULT 10,
    turn_ttl_seconds INT NOT NULL DEFAULT 600,
    supported_languages TEXT[] NOT NULL DEFAULT ARRAY[
        'Any Language','English','Bengali','Hindi','Arabic','Spanish','French','German','Japanese'
    ],
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

INSERT INTO system_settings (id) VALUES (1) ON CONFLICT (id) DO NOTHING;

-- 9. Admin accounts (NO hardcoded passwords — insert salted scrypt hash via CLI)
CREATE TABLE IF NOT EXISTS admin_accounts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email VARCHAR(160) UNIQUE NOT NULL,
    password_hash TEXT NOT NULL,
    role VARCHAR(24) NOT NULL DEFAULT 'moderator'
        CHECK (role IN ('super_admin', 'moderator', 'analyst')),
    totp_secret_enc TEXT,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    last_login_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 10. Immutable admin audit logs
CREATE TABLE IF NOT EXISTS admin_audit_logs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    admin_id UUID REFERENCES admin_accounts(id) ON DELETE SET NULL,
    admin_email VARCHAR(160) NOT NULL,
    action VARCHAR(64) NOT NULL,
    target_ref VARCHAR(64),
    summary TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_audit_created ON admin_audit_logs (created_at DESC);
