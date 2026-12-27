package ec.edu.uce.hospitaldia.payment.infrastructure;

import ec.edu.uce.hospitaldia.payment.application.PaidReservationHolds;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** PostgreSQL adapter for {@link PaidReservationHolds}, backed by {@code payment.payments}. */
@Repository
class JdbcPaidReservationHolds implements PaidReservationHolds {

    private static final String INSERT_PENDING = """
            INSERT INTO payment.payments
                (id, appointment_id, amount_minor, currency, status, expires_at)
            VALUES
                (:id, :appointmentId, :amountMinor, :currency, 'PENDING', :expiresAt)
            """;

    private final JdbcClient jdbcClient;

    JdbcPaidReservationHolds(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public void open(UUID appointmentId, long amountMinor, String currency, Instant expiresAt) {
        jdbcClient.sql(INSERT_PENDING)
                .param("id", UUID.randomUUID())
                .param("appointmentId", appointmentId)
                .param("amountMinor", amountMinor)
                .param("currency", currency)
                .param("expiresAt", expiresAt.atOffset(ZoneOffset.UTC))
                .update();
    }
}
