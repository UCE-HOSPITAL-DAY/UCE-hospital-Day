-- DP-193: synthetic demo catalog from docs/demo-scenarios.md (DP-67), sections 2 and 3.
-- All data is fictional. Loaded only with the "dev" or "demo" profile, never by the versioned migrations.
-- Fixed identifiers and ON CONFLICT DO NOTHING make the load idempotent: running it again changes nothing.
-- Student roster and tariffs are not loaded yet: their tables do not exist (see section 1 of the document).

INSERT INTO catalog.care_units (id, name, description, type, active) VALUES
    ('00000000-0000-4000-8000-000000000101', 'Medicina General', 'Consulta de medicina general', 'MEDICAL', TRUE),
    ('00000000-0000-4000-8000-000000000102', 'Odontología', 'Consulta odontológica', 'DENTAL', TRUE),
    ('00000000-0000-4000-8000-000000000103', 'Psicología', 'Consulta psicológica', 'PSYCHOLOGY', TRUE),
    ('00000000-0000-4000-8000-000000000104', 'Nutrición', 'Consulta nutricional', 'NUTRITION', FALSE)
ON CONFLICT DO NOTHING;

-- user_id values are fixed placeholders until professional accounts are linked to Keycloak (open point in DP-67).
INSERT INTO catalog.professionals (id, user_id, care_unit_id, display_name, active) VALUES
    ('00000000-0000-4000-8000-000000000201', '00000000-0000-4000-8000-000000000301',
     '00000000-0000-4000-8000-000000000101', 'Dr. Andrea Demo', TRUE),
    ('00000000-0000-4000-8000-000000000202', '00000000-0000-4000-8000-000000000302',
     '00000000-0000-4000-8000-000000000101', 'Dr. Bruno Demo', TRUE),
    ('00000000-0000-4000-8000-000000000203', '00000000-0000-4000-8000-000000000303',
     '00000000-0000-4000-8000-000000000102', 'Dr. Carla Demo', TRUE),
    ('00000000-0000-4000-8000-000000000204', '00000000-0000-4000-8000-000000000304',
     '00000000-0000-4000-8000-000000000102', 'Dr. Diego Demo', FALSE),
    ('00000000-0000-4000-8000-000000000205', '00000000-0000-4000-8000-000000000305',
     '00000000-0000-4000-8000-000000000103', 'Ps. Elena Demo', TRUE),
    ('00000000-0000-4000-8000-000000000206', '00000000-0000-4000-8000-000000000306',
     '00000000-0000-4000-8000-000000000104', 'Lic. Fabián Demo', TRUE)
ON CONFLICT DO NOTHING;
