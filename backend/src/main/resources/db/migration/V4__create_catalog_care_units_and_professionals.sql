-- DP-102: minimal Catalog model. Tariffs, schedules and closed days belong to later stories.
-- Rows are deactivated logically (active = FALSE), never deleted, so historical records stay valid.
CREATE SCHEMA IF NOT EXISTS catalog;

CREATE TABLE catalog.care_units (
    id          UUID         NOT NULL,
    name        VARCHAR(150) NOT NULL,
    description VARCHAR(500) NOT NULL DEFAULT '',
    type        VARCHAR(50)  NOT NULL,
    active      BOOLEAN      NOT NULL DEFAULT TRUE,
    CONSTRAINT pk_care_units PRIMARY KEY (id),
    CONSTRAINT uk_care_units_name UNIQUE (name)
);

-- user_id points to identity.users by value only: bounded contexts do not share foreign keys.
CREATE TABLE catalog.professionals (
    id           UUID         NOT NULL,
    user_id      UUID         NOT NULL,
    care_unit_id UUID         NOT NULL,
    display_name VARCHAR(200) NOT NULL,
    active       BOOLEAN      NOT NULL DEFAULT TRUE,
    CONSTRAINT pk_professionals PRIMARY KEY (id),
    CONSTRAINT uk_professionals_user_id UNIQUE (user_id),
    CONSTRAINT fk_professionals_care_unit FOREIGN KEY (care_unit_id) REFERENCES catalog.care_units (id)
);

CREATE INDEX ix_professionals_care_unit_active ON catalog.professionals (care_unit_id) WHERE active;
