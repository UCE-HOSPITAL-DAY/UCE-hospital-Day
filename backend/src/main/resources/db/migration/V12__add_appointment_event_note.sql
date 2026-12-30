-- DP-224: free-text note of an administrative cancellation, kept with its event as the audit record.
-- The reason column keeps the code (ADMIN_CANCELLED); the note says why, in the administrator's words.
ALTER TABLE scheduling.appointment_events ADD COLUMN note VARCHAR(500);
