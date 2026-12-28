-- DP-136: institutional closed days (BR-14), as defined in Confluence "Data Architecture & Persistence".
-- closed_date is an America/Guayaquil local date; one row per closed date.
-- Creating and removing closed days is DP-222; it takes the closed-day lock of Scheduling (DP-136).
CREATE TABLE catalog.closed_days (
    id          UUID         NOT NULL,
    closed_date DATE         NOT NULL,
    description VARCHAR(500) NOT NULL DEFAULT '',
    CONSTRAINT pk_closed_days PRIMARY KEY (id),
    CONSTRAINT uk_closed_days_closed_date UNIQUE (closed_date)
);
