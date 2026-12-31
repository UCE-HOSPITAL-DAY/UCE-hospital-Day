package ec.edu.uce.hospitaldia.payment.infrastructure;

import ec.edu.uce.hospitaldia.payment.application.RefundablePayment;
import ec.edu.uce.hospitaldia.payment.application.RefundablePayments;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** PostgreSQL adapter for {@link RefundablePayments}, backed by {@code payment.payments}. */
@Repository
class JdbcRefundablePayments implements RefundablePayments {

    private static final String MARK_REFUND_PENDING = """
            UPDATE payment.payments
            SET status = 'REFUND_PENDING'
            WHERE appointment_id = :appointmentId AND status = 'SUCCEEDED'
            """;

    private static final String REFUND_PENDING = """
            SELECT id, appointment_id, checkout_session_id
            FROM payment.payments
            WHERE status = 'REFUND_PENDING'
            ORDER BY created_at
            LIMIT :limit
            """;

    private static final String MARK_REFUNDED = """
            UPDATE payment.payments
            SET status = 'REFUNDED'
            WHERE id = :id AND status = 'REFUND_PENDING'
            """;

    private final JdbcClient jdbcClient;

    JdbcRefundablePayments(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public void markRefundPending(UUID appointmentId) {
        jdbcClient.sql(MARK_REFUND_PENDING).param("appointmentId", appointmentId).update();
    }

    @Override
    public List<RefundablePayment> refundPending(int limit) {
        return jdbcClient.sql(REFUND_PENDING)
                .param("limit", limit)
                .query((rs, rowNum) -> new RefundablePayment(
                        rs.getObject("id", UUID.class),
                        rs.getObject("appointment_id", UUID.class),
                        rs.getString("checkout_session_id")))
                .list();
    }

    @Override
    public void markRefunded(UUID paymentId) {
        jdbcClient.sql(MARK_REFUNDED).param("id", paymentId).update();
    }
}
