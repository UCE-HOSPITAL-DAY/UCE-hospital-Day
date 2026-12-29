package ec.edu.uce.hospitaldia.payment.infrastructure;

import ec.edu.uce.hospitaldia.payment.application.PendingPayment;
import ec.edu.uce.hospitaldia.payment.application.PendingPayments;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** PostgreSQL adapter for {@link PendingPayments}, backed by {@code payment.payments}. */
@Repository
class JdbcPendingPayments implements PendingPayments {

    private static final String FIND_PENDING = """
            SELECT id, appointment_id, amount_minor, currency, expires_at
            FROM payment.payments
            WHERE appointment_id = :appointmentId AND status = 'PENDING'
            """;

    private static final String SAVE_SESSION = """
            UPDATE payment.payments
            SET checkout_session_id = :sessionId
            WHERE id = :id AND status = 'PENDING'
              AND (checkout_session_id IS NULL OR checkout_session_id = :sessionId)
            """;

    private final JdbcClient jdbcClient;

    JdbcPendingPayments(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public Optional<PendingPayment> findByAppointment(UUID appointmentId) {
        return jdbcClient.sql(FIND_PENDING)
                .param("appointmentId", appointmentId)
                .query((rs, rowNum) -> new PendingPayment(
                        rs.getObject("id", UUID.class),
                        rs.getObject("appointment_id", UUID.class),
                        rs.getLong("amount_minor"),
                        rs.getString("currency"),
                        rs.getObject("expires_at", OffsetDateTime.class).toInstant()))
                .optional();
    }

    @Override
    public boolean saveCheckoutSession(UUID paymentId, String checkoutSessionId) {
        return jdbcClient.sql(SAVE_SESSION)
                .param("id", paymentId)
                .param("sessionId", checkoutSessionId)
                .update() > 0;
    }
}
