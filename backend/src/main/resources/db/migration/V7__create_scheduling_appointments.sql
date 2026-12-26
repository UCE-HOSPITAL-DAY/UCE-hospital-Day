CREATE SCHEMA IF NOT EXISTS scheduling;

CREATE TABLE scheduling.appointments (
    id                  UUID        NOT NULL,
    patient_id          UUID        NOT NULL,
    professional_id     UUID        NOT NULL,
    care_unit_id        UUID        NOT NULL,
    start_time          TIMESTAMPTZ NOT NULL,
    end_time            TIMESTAMPTZ NOT NULL,
    status              VARCHAR(20) NOT NULL,
    cancellation_reason VARCHAR(50),
    billing_mode        VARCHAR(30) NOT NULL,
    schedule_revision   BIGINT      NOT NULL DEFAULT 0,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT pk_appointments PRIMARY KEY (id),
    CONSTRAINT ck_appointments_duration CHECK (end_time = start_time + INTERVAL '15 minutes'),
    CONSTRAINT ck_appointments_grid CHECK (EXTRACT(EPOCH FROM start_time) % 900 = 0),
    CONSTRAINT ck_appointments_status
        CHECK (status IN ('PENDING', 'CONFIRMED', 'ATTENDED', 'NO_SHOW', 'CANCELLED')),
    CONSTRAINT ck_appointments_billing_mode
        CHECK (billing_mode IN ('FREE_STUDENT', 'SANDBOX_PAYMENT_REQUIRED')),
    CONSTRAINT ck_appointments_schedule_revision CHECK (schedule_revision >= 0)
);

CREATE UNIQUE INDEX uk_appointments_professional_active_start
    ON scheduling.appointments (professional_id, start_time)
    WHERE status IN ('PENDING', 'CONFIRMED');

CREATE UNIQUE INDEX uk_appointments_patient_active_start
    ON scheduling.appointments (patient_id, start_time)
    WHERE status IN ('PENDING', 'CONFIRMED');