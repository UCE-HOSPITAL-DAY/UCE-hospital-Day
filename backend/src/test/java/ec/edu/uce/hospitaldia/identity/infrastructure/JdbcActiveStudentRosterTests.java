package ec.edu.uce.hospitaldia.identity.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import ec.edu.uce.hospitaldia.identity.domain.VerifiedEmail;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Integration tests for {@link JdbcActiveStudentRoster} against PostgreSQL 15 in a container.
 * Flyway also loads the synthetic demo roster from {@code db/demo}, which the last tests check.
 */
@JdbcTest(properties = {
        "spring.flyway.enabled=true",
        "spring.flyway.locations=classpath:db/migration,classpath:db/demo"})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ContextConfiguration(classes = BackendApplication.class)
@Import(JdbcActiveStudentRoster.class)
@ActiveProfiles("test")
@Testcontainers
class JdbcActiveStudentRosterTests {

    private static final String DEMO_SCRIPT = "db/demo/R__demo_student_roster.sql";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:15-alpine");

    @Autowired
    private JdbcActiveStudentRoster roster;

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private DataSource dataSource;

    @Test
    void activeEntryIsRecognised() {
        insert("ana@uce-demo.test", true);

        assertThat(roster.hasActiveStudent(verified("ana@uce-demo.test"))).isTrue();
    }

    @Test
    void inactiveEntryIsNotRecognised() {
        insert("ana@uce-demo.test", false);

        assertThat(roster.hasActiveStudent(verified("ana@uce-demo.test"))).isFalse();
    }

    @Test
    void emailThatIsNotInTheRosterIsNotRecognised() {
        assertThat(roster.hasActiveStudent(verified("nadie@uce-demo.test"))).isFalse();
    }

    @Test
    void matchingDoesNotDependOnHowTheUserTypedTheEmail() {
        insert("ana@uce-demo.test", true);

        assertThat(roster.hasActiveStudent(verified("  Ana@UCE-Demo.test "))).isTrue();
    }

    @Test
    void rosterRejectsEmailsThatAreNotLowerCase() {
        assertThatThrownBy(() -> insert("Ana@Uce-Demo.test", true))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_student_roster_email_lowercase");
    }

    @Test
    void demoRosterListsTheActiveStudentsOfTheScenarios() {
        assertThat(roster.hasActiveStudent(verified("sofia.student@uce-demo.test"))).isTrue();
        assertThat(roster.hasActiveStudent(verified("lucia.student.employee@uce-demo.test"))).isTrue();
        assertThat(roster.hasActiveStudent(verified("mateo.employee@uce-demo.test"))).isFalse();
    }

    @Test
    void loadingTheDemoRosterAgainChangesNothing() {
        new ResourceDatabasePopulator(new ClassPathResource(DEMO_SCRIPT)).execute(dataSource);

        assertThat(jdbc.sql("SELECT count(*) FROM identity.student_roster").query(Long.class).single())
                .isEqualTo(2L);
    }

    private void insert(String email, boolean active) {
        jdbc.sql("INSERT INTO identity.student_roster (email, active) VALUES (:email, :active)")
                .param("email", email).param("active", active).update();
    }

    private static VerifiedEmail verified(String email) {
        return VerifiedEmail.from(email, true).orElseThrow();
    }
}
