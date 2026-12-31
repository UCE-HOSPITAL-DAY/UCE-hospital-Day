-- DP-356: a paid appointment cancelled by the hospital is refunded in Stripe Sandbox.
-- REFUND_PENDING is set in the cancellation transaction; REFUNDED once Stripe accepts the refund.
ALTER TABLE payment.payments DROP CONSTRAINT ck_payments_status;
ALTER TABLE payment.payments ADD CONSTRAINT ck_payments_status
    CHECK (status IN ('PENDING', 'SUCCEEDED', 'FAILED', 'EXPIRED', 'REFUND_PENDING', 'REFUNDED'));
