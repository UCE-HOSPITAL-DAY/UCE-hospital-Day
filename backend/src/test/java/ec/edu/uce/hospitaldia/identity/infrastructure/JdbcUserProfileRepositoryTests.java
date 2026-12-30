package ec.edu.uce.hospitaldia.identity.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import ec.edu.uce.hospitaldia.identity.domain.UserProfile;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Integration tests for {@link JdbcUserProfileRepository} against PostgreSQL 15 in a container.
 * Flyway is enabled only here so the versioned migrations create {@code identity.users}.
 */
@JdbcTest(properties = "spring.flyway.enabled=true")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ContextConfiguration(classes = BackendApplication.class)
@Import(JdbcUserProfileRepository.class)
@ActiveProfiles("test")
@Testcontainers
class JdbcUserProfileRepositoryTests {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:15-alpine");

    @Autowired
    private JdbcUserProfileRepository repository;

    @Test
    void savesAndFindsProfileByKeycloakSubject() {
        UserProfile profile = profile("kc-subject-1");

        repository.save(profile);

        assertThat(repository.findByKeycloakSubject("kc-subject-1")).contains(profile);
    }

    @Test
    void unknownSubjectReturnsEmpty() {
        assertThat(repository.findByKeycloakSubject("unknown-subject")).isEmpty();
    }

    @Test
    void duplicateKeycloakSubjectIsRejected() {
        repository.save(profile("kc-subject-dup"));

        assertThatThrownBy(() -> repository.save(profile("kc-subject-dup")))
                .isInstanceOf(DuplicateKeyException.class)
                .hasMessageContaining("uk_users_keycloak_subject");
    }

    @Test
    void findsProfilesByIdAndSkipsUnknownIds() {
        UserProfile ana = profile("kc-subject-ids-1");
        UserProfile luis = profile("kc-subject-ids-2");
        repository.save(ana);
        repository.save(luis);

        assertThat(repository.findByIds(List.of(ana.id(), luis.id(), UUID.randomUUID())))
                .containsExactlyInAnyOrder(ana, luis);
        assertThat(repository.findByIds(List.of())).isEmpty();
    }

    private static UserProfile profile(String keycloakSubject) {
        // PostgreSQL stores microseconds, so the timestamp is truncated to compare it after a round trip.
        return new UserProfile(
                UUID.randomUUID(),
                keycloakSubject,
                "Ana",
                "Torres",
                keycloakSubject + "@uce.edu.ec",
                true,
                Instant.now().truncatedTo(ChronoUnit.MICROS));
    }
}
