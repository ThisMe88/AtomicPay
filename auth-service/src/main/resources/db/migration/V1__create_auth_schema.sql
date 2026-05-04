-- Auth schema: users and merchants

CREATE SCHEMA IF NOT EXISTS auth;

CREATE TABLE IF NOT EXISTS auth.users
(
    id            TEXT        NOT NULL,
    email         TEXT        NOT NULL,
    password_hash TEXT        NOT NULL,
    role          TEXT        NOT NULL DEFAULT 'MERCHANT',
    is_active     BOOLEAN     NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT chk_users_role CHECK (role IN ('MERCHANT', 'ADMIN'))
);

CREATE INDEX IF NOT EXISTS idx_users_email ON auth.users (email);

CREATE TABLE IF NOT EXISTS auth.merchants
(
    id              TEXT        NOT NULL,
    user_id         TEXT        NOT NULL,
    business_name   TEXT        NOT NULL,
    api_key_hash    TEXT        NOT NULL,
    api_key_prefix  TEXT        NOT NULL,
    status          TEXT        NOT NULL DEFAULT 'ACTIVE',
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT pk_merchants PRIMARY KEY (id),
    CONSTRAINT uq_merchants_user_id UNIQUE (user_id),
    CONSTRAINT uq_merchants_api_key_hash UNIQUE (api_key_hash),
    CONSTRAINT fk_merchants_user FOREIGN KEY (user_id) REFERENCES auth.users (id) ON DELETE CASCADE,
    CONSTRAINT chk_merchants_status CHECK (status IN ('ACTIVE', 'SUSPENDED'))
);

CREATE INDEX IF NOT EXISTS idx_merchants_user_id       ON auth.merchants (user_id);
CREATE INDEX IF NOT EXISTS idx_merchants_api_key_prefix ON auth.merchants (api_key_prefix);
