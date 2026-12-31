package ec.edu.uce.hospitaldia.identity.application;

import static org.assertj.core.api.Assertions.assertThat;

import ec.edu.uce.hospitaldia.identity.domain.UserProfile;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class UserProfileQueriesTests {

    private final InMemoryUserProfileRepository repository = new InMemoryUserProfileRepository();
    private final UserProfileQueries queries = new UserProfileQueries(repository);

    @Test
    void contactsAreTheFullNameAndEmailKeyedByUserId() {
        UserProfile ana = new UserProfile(
                UUID.randomUUID(), "kc-1", "Ana", "Torres", "ana@uce.edu.ec", true, Instant.EPOCH);
        repository.save(ana);
        UUID unknown = UUID.randomUUID();

        assertThat(queries.contactsOf(List.of(ana.id(), unknown)))
                .isEqualTo(Map.of(ana.id(), new UserContact("Ana Torres", "ana@uce.edu.ec")));
    }

    @Test
    void noIdsGiveNoContacts() {
        assertThat(queries.contactsOf(List.of())).isEmpty();
    }
}
