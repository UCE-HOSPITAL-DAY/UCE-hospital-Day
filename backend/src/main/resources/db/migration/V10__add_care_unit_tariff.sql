-- DP-163: uniform synthetic tariff of each care unit (BR-34), as defined in Confluence "Data Architecture & Persistence".
-- demo_tariff_minor is in minor units (cents), like payment.payments.amount_minor. Only USD is accepted for now.
-- Both columns empty means "no tariff configured", which is the state of every existing row.
ALTER TABLE catalog.care_units
    ADD COLUMN demo_tariff_minor    BIGINT,
    ADD COLUMN demo_tariff_currency CHAR(3),
    ADD CONSTRAINT ck_care_units_demo_tariff_minor CHECK (demo_tariff_minor > 0),
    ADD CONSTRAINT ck_care_units_demo_tariff_currency CHECK (demo_tariff_currency = 'USD'),
    ADD CONSTRAINT ck_care_units_demo_tariff_complete
        CHECK ((demo_tariff_minor IS NULL) = (demo_tariff_currency IS NULL));
