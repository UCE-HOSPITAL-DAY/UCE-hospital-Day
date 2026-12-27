package ec.edu.uce.hospitaldia.payment.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * DP-141: the V8 migration applies on a PostgreSQL 15 database that is already at V7, and its
 * constraints reject invalid payments.
 */
@Testcontainers
class PaymentSchemaTests {

    @Container
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:15-alpine");

    private static JdbcClient jdbc;
    private static int migrationsAppliedOnV7;

    @BeforeAll
    static void migrateToV7AndThenToV8() {
        DriverManagerDataSource dataSource = new DriverManagerDataSource(
                postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        jdbc = JdbcClient.create(dataSource);
        flyway(dataSource, "7").migrate();
        migrationsAppliedOnV7 = flyway(dataSource, "8").migrate().migrationsExecuted;
    }

    @Test
    void v8AppliesOnTopOfV7() {
        assertThat(migrationsAppliedOnV7).isEqualTo(1);
        assertThat(jdbc.sql("SELECT success FROM flyway_schema_history WHERE version = '8'")
                .query(Boolean.class).single()).isTrue();
    }

    @Test
    void severalPaymentsCanWaitForTheirCheckoutSession() {
        UUID appointment = UUID.randomUUID();

        insert(appointment, null, 1500, "PENDING");
        insert(appointment, null, 0, "EXPIRED");

        assertThat(jdbc.sql("SELECT count(*) FROM payment.payments WHERE appointment_id = :appointment")
                .param("appointment", appointment).query(Long.class).single()).isEqualTo(2);
    }

    @Test
    void aCheckoutSessionBelongsToOnePayment() {
        insert(UUID.randomUUID(), "cs_test_1", 1500, "SUCCEEDED");

        assertRejected("cs_test_1", 1500, "PENDING", "uk_payments_checkout_session_id");
    }

    @Test
    void aNegativeAmountIsRejected() {
        assertRejected(null, -1, "PENDING", "ck_payments_amount_minor");
    }

    @Test
    void anUnknownStatusIsRejected() {
        assertRejected(null, 1500, "PAID", "ck_payments_status");
    }

    private static void assertRejected(String checkoutSession, long amountMinor, String status, String constraint) {
        assertThatThrownBy(() -> insert(UUID.randomUUID(), checkoutSession, amountMinor, status))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining(constraint);
    }

    private static void insert(UUID appointment, String checkoutSession, long amountMinor, String status) {
        jdbc.sql("""
                INSERT INTO payment.payments
                    (id, appointment_id, checkout_session_id, amount_minor, currency, status, expires_at)
                VALUES (:id, :appointment, :checkoutSession, :amountMinor, 'USD', :status, now())
                """)
                .param("id", UUID.randomUUID())
                .param("appointment", appointment)
                .param("checkoutSession", checkoutSession)
                .param("amountMinor", amountMinor)
                .param("status", status)
                .update();
    }

    private static Flyway flyway(DriverManagerDataSource dataSource, String target) {
        return Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .target(target)
                .load();
    }
}
