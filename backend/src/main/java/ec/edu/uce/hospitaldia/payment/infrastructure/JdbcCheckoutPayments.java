package ec.edu.uce.hospitaldia.payment.infrastructure;

import ec.edu.uce.hospitaldia.payment.application.CheckoutPayment;
import ec.edu.uce.hospitaldia.payment.application.CheckoutPayments;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** PostgreSQL adapter for {@link CheckoutPayments}, backed by {@code payment.payments}. */
@Repository
class JdbcCheckoutPayments implements CheckoutPayments {

    private static final String FIND = """
            SELECT appointment_id, checkout_session_id, amount_minor, currency, status
            FROM payment.payments
            WHERE id = :id
            """;

    private static final String MARK_SUCCEEDED = """
            UPDATE payment.payments
            SET status = 'SUCCEEDED'
            WHERE id = :id AND status = 'PENDING' AND expires_at > :now
            """;

    private final JdbcClient jdbcClient;

    JdbcCheckoutPayments(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public Optional<CheckoutPayment> find(UUID paymentId) {
        return jdbcClient.sql(FIND)
                .param("id", paymentId)
                .query((rs, rowNum) -> new CheckoutPayment(
                        rs.getObject("appointment_id", UUID.class),
                        rs.getString("checkout_session_id"),
                        rs.getLong("amount_minor"),
                        rs.getString("currency"),
                        "SUCCEEDED".equals(rs.getString("status"))))
                .optional();
    }

    @Override
    public boolean markSucceeded(UUID paymentId, Instant now) {
        return jdbcClient.sql(MARK_SUCCEEDED)
                .param("id", paymentId)
                .param("now", now.atOffset(ZoneOffset.UTC))
                .update() > 0;
    }
}
