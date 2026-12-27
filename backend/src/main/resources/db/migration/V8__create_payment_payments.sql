-- DP-141: payment of a paid appointment, opened as PENDING when the appointment is booked.
-- appointment_id belongs to the scheduling context, so it has an index but no foreign key.
-- checkout_session_id stays empty until the Stripe checkout is created.
CREATE TABLE payment.payments (
    id                  UUID         NOT NULL,
    appointment_id      UUID         NOT NULL,
    checkout_session_id VARCHAR(255),
    amount_minor        BIGINT       NOT NULL,
    currency            CHAR(3)      NOT NULL,
    status              VARCHAR(20)  NOT NULL,
    expires_at          TIMESTAMPTZ  NOT NULL,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT pk_payments PRIMARY KEY (id),
    CONSTRAINT uk_payments_checkout_session_id UNIQUE (checkout_session_id),
    CONSTRAINT ck_payments_amount_minor CHECK (amount_minor >= 0),
    CONSTRAINT ck_payments_status CHECK (status IN ('PENDING', 'SUCCEEDED', 'FAILED', 'EXPIRED'))
);

CREATE INDEX ix_payments_appointment_id ON payment.payments (appointment_id);
