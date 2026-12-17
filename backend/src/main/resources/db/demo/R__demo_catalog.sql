-- DP-193: synthetic demo catalog from docs/demo-scenarios.md (DP-67), sections 2 and 3.
-- DP-313: fictional professional names without the "Demo" suffix; no real people.
-- All data is fictional. Loaded only with the "dev" or "demo" profile, never by the versioned migrations.
-- Fixed identifiers make the load idempotent. ON CONFLICT DO UPDATE restores every demo row to these
-- values, so the protected reset (DP-194) also reactivates units or professionals changed during a demo.
-- Student roster and tariffs are not loaded yet: their tables do not exist (see section 1 of the document).

INSERT INTO catalog.care_units (id, name, description, type, active) VALUES
    ('00000000-0000-4000-8000-000000000101', 'Medicina General', 'Consulta de medicina general', 'MEDICAL', TRUE),
    ('00000000-0000-4000-8000-000000000102', 'Odontología', 'Consulta odontológica', 'DENTAL', TRUE),
    ('00000000-0000-4000-8000-000000000103', 'Psicología', 'Consulta psicológica', 'PSYCHOLOGY', TRUE),
    ('00000000-0000-4000-8000-000000000104', 'Nutrición', 'Consulta nutricional', 'NUTRITION', FALSE)
ON CONFLICT (id) DO UPDATE SET name = EXCLUDED.name, description = EXCLUDED.description,
    type = EXCLUDED.type, active = EXCLUDED.active;

-- user_id values are fixed placeholders until professional accounts are linked to Keycloak (open point in DP-67).
INSERT INTO catalog.professionals (id, user_id, care_unit_id, display_name, active) VALUES
    ('00000000-0000-4000-8000-000000000201', '00000000-0000-4000-8000-000000000301',
     '00000000-0000-4000-8000-000000000101', 'Dra. Andrea Salazar', TRUE),
    ('00000000-0000-4000-8000-000000000202', '00000000-0000-4000-8000-000000000302',
     '00000000-0000-4000-8000-000000000101', 'Dr. Bruno Paredes', TRUE),
    ('00000000-0000-4000-8000-000000000203', '00000000-0000-4000-8000-000000000303',
     '00000000-0000-4000-8000-000000000102', 'Dra. Carla Mendoza', TRUE),
    ('00000000-0000-4000-8000-000000000204', '00000000-0000-4000-8000-000000000304',
     '00000000-0000-4000-8000-000000000102', 'Dr. Diego Vásquez', FALSE),
    ('00000000-0000-4000-8000-000000000205', '00000000-0000-4000-8000-000000000305',
     '00000000-0000-4000-8000-000000000103', 'Ps. Elena Torres', TRUE),
    ('00000000-0000-4000-8000-000000000206', '00000000-0000-4000-8000-000000000306',
     '00000000-0000-4000-8000-000000000104', 'Lic. Fabián Ríos', TRUE)
ON CONFLICT (id) DO UPDATE SET user_id = EXCLUDED.user_id, care_unit_id = EXCLUDED.care_unit_id,
    display_name = EXCLUDED.display_name, active = EXCLUDED.active;