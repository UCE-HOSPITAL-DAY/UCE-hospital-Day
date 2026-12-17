-- DP-98: synthetic student roster from docs/demo-scenarios.md (DP-67), section 4.
-- All data is fictional and uses the reserved .test domain. Loaded only with the "dev" or "demo"
-- profile, never by the versioned migrations. ON CONFLICT DO UPDATE makes the load idempotent and lets
-- the protected reset (DP-194) restore it.
-- Mateo Empleado is not listed on purpose: he is the employee without the student exemption.

INSERT INTO identity.student_roster (email, active) VALUES
    ('sofia.student@uce-demo.test', TRUE),
    ('lucia.student.employee@uce-demo.test', TRUE)
ON CONFLICT (email) DO UPDATE SET active = EXCLUDED.active;