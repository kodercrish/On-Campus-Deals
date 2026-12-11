-- auth_db, v1 schema (see docs/software design/auth-service/README.md)
-- No passwords and no refresh tokens: sign-in is Microsoft only, session = one JWT cookie.

CREATE TABLE users (
    user_id        UUID         PRIMARY KEY,
    name           VARCHAR(200) NOT NULL,
    email          VARCHAR(320) NOT NULL UNIQUE,
    role           VARCHAR(20)  NOT NULL DEFAULT 'student',
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    last_login_at  TIMESTAMPTZ
);

-- One row per external account linked to a user (v1: provider = 'microsoft', external_id = Entra oid).
CREATE TABLE auth_identities (
    id           UUID         PRIMARY KEY,
    provider     VARCHAR(40)  NOT NULL,
    external_id  VARCHAR(200) NOT NULL,
    user_id      UUID         NOT NULL REFERENCES users (user_id),
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_identity_provider_external UNIQUE (provider, external_id)
);

CREATE INDEX idx_auth_identities_user ON auth_identities (user_id);
