-- DP-152: appointment events, written in the same transaction as the change they describe (ADR-07),
-- so an event exists only if its change was committed. Notifications and Audit will read the rows
-- whose processed_at is empty; nothing reads them yet. No foreign key, so the appointments table can
-- still be truncated on its own.
CREATE TABLE scheduling.appointment_events (
    id             UUID        NOT NULL,
    appointment_id UUID        NOT NULL,
    event_type     VARCHAR(50) NOT NULL,
    actor_id       UUID        NOT NULL,
    reason         VARCHAR(50),
    occurred_at    TIMESTAMPTZ NOT NULL,
    processed_at   TIMESTAMPTZ,
    CONSTRAINT pk_appointment_events PRIMARY KEY (id)
);
