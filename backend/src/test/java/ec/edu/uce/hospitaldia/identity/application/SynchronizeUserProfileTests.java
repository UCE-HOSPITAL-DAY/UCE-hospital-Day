package ec.edu.uce.hospitaldia.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.edu.uce.hospitaldia.identity.domain.UserProfile;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SynchronizeUserProfileTests {

    private static final Instant NOW = Instant.parse("2026-01-15T10:00:00Z");

    private InMemoryUserProfileRepository repository;
    private SynchronizeUserProfile synchronizeUserProfile;

    @BeforeEach
    void setUp() {
        repository = new InMemoryUserProfileRepository();
        synchronizeUserProfile =
                new SynchronizeUserProfile(repository, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void newSubjectCreatesActiveProfileWithClockTime() {
        UserProfile profile = synchronizeUserProfile.synchronize(command("ana@uce.edu.ec"));

        assertThat(profile.id()).isNotNull();
        assertThat(profile.keycloakSubject()).isEqualTo("kc-subject-1");
        assertThat(profile.firstName()).isEqualTo("Ana");
        assertThat(profile.lastName()).isEqualTo("Perez");
        assertThat(profile.email()).isEqualTo("ana@uce.edu.ec");
        assertThat(profile.active()).isTrue();
        assertThat(profile.createdAt()).isEqualTo(NOW);
        assertThat(repository.profiles()).containsExactly(profile);
    }

    @Test
    void sameSubjectTwiceReusesTheExistingProfile() {
        UserProfile first = synchronizeUserProfile.synchronize(command("ana@uce.edu.ec"));
        UserProfile second = synchronizeUserProfile.synchronize(command("ana@uce.edu.ec"));

        assertThat(second.id()).isEqualTo(first.id());
        assertThat(repository.profiles()).hasSize(1);
    }

    @Test
    void changedEmailOrNameIsUpdatedKeepingIdAndCreatedAt() {
        UserProfile first = synchronizeUserProfile.synchronize(command("ana@uce.edu.ec"));

        UserProfile second = synchronizeUserProfile.synchronize(
                new SynchronizeUserProfileCommand("kc-subject-1", "Ana Maria", "Perez", "ana.maria@uce.edu.ec"));

        assertThat(second.id()).isEqualTo(first.id());
        assertThat(second.createdAt()).isEqualTo(first.createdAt());
        assertThat(second.firstName()).isEqualTo("Ana Maria");
        assertThat(second.email()).isEqualTo("ana.maria@uce.edu.ec");
        assertThat(repository.profiles()).containsExactly(second);
        assertThat(repository.saveCount()).isEqualTo(2);
    }

    @Test
    void unchangedProfileIsNotSavedAgain() {
        synchronizeUserProfile.synchronize(command("ana@uce.edu.ec"));

        synchronizeUserProfile.synchronize(command("ana@uce.edu.ec"));

        assertThat(repository.saveCount()).isEqualTo(1);
    }

    @Test
    void blankSubjectIsRejected() {
        assertThatThrownBy(() -> synchronizeUserProfile.synchronize(
                        new SynchronizeUserProfileCommand("  ", "Ana", "Perez", "ana@uce.edu.ec")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("keycloakSubject");
        assertThat(repository.saveCount()).isZero();
    }

    private static SynchronizeUserProfileCommand command(String email) {
        return new SynchronizeUserProfileCommand("kc-subject-1", "Ana", "Perez", email);
    }
}
