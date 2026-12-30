-- DP-159: schedule revision of an APPOINTMENT_RESCHEDULED event, so Notifications can tell that a reminder
-- of an older revision is no longer valid. It is the new revision; the previous one is this value minus one.
-- Other event types leave it empty.
ALTER TABLE scheduling.appointment_events ADD COLUMN schedule_revision BIGINT;
