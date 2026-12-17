-- DP-130: weekly working schedules of professionals, as defined in Confluence "Data Architecture & Persistence".
-- Times are America/Guayaquil local times; day_of_week follows ISO 8601 (1 = Monday ... 7 = Sunday).
-- Only active blocks are offered as availability.
CREATE TABLE catalog.working_schedules (
    id              UUID     NOT NULL,
    professional_id UUID     NOT NULL,
    day_of_week     SMALLINT NOT NULL,
    start_time      TIME     NOT NULL,
    end_time        TIME     NOT NULL,
    active          BOOLEAN  NOT NULL,
    CONSTRAINT pk_working_schedules PRIMARY KEY (id),
    CONSTRAINT fk_working_schedules_professional
        FOREIGN KEY (professional_id) REFERENCES catalog.professionals (id),
    CONSTRAINT ck_working_schedules_day CHECK (day_of_week BETWEEN 1 AND 7),
    CONSTRAINT ck_working_schedules_times CHECK (start_time < end_time)
);

CREATE INDEX ix_working_schedules_professional ON catalog.working_schedules (professional_id);