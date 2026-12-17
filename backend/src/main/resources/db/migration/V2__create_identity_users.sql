-- DP-190: local user profile, keyed by the Keycloak subject.
-- Credentials are managed by Keycloak; no passwords are stored here.
CREATE SCHEMA IF NOT EXISTS identity;

CREATE TABLE identity.users (
    id               UUID         NOT NULL,
    keycloak_subject VARCHAR(255) NOT NULL,
    first_name       VARCHAR(100) NOT NULL,
    last_name        VARCHAR(100) NOT NULL,
    email            VARCHAR(254) NOT NULL,
    active           BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT uk_users_keycloak_subject UNIQUE (keycloak_subject)
);
