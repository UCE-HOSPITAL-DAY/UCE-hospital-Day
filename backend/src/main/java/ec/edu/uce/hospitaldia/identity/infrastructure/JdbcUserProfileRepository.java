package ec.edu.uce.hospitaldia.identity.infrastructure;

import ec.edu.uce.hospitaldia.identity.application.UserProfileRepository;
import ec.edu.uce.hospitaldia.identity.domain.UserProfile;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** PostgreSQL adapter for {@link UserProfileRepository}, backed by {@code identity.users}. */
@Repository
class JdbcUserProfileRepository implements UserProfileRepository {

    private static final String FIND_BY_SUBJECT = """
            SELECT id, keycloak_subject, first_name, last_name, email, active, created_at
            FROM identity.users
            WHERE keycloak_subject = :keycloakSubject
            """;

    private static final String FIND_BY_IDS = """
            SELECT id, keycloak_subject, first_name, last_name, email, active, created_at
            FROM identity.users
            WHERE id IN (:ids)
            """;

    private static final String UPSERT = """
            INSERT INTO identity.users
                (id, keycloak_subject, first_name, last_name, email, active, created_at)
            VALUES
                (:id, :keycloakSubject, :firstName, :lastName, :email, :active, :createdAt)
            ON CONFLICT (id) DO UPDATE SET
                first_name = EXCLUDED.first_name,
                last_name = EXCLUDED.last_name,
                email = EXCLUDED.email,
                active = EXCLUDED.active
            """;

    private final JdbcClient jdbcClient;

    JdbcUserProfileRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public Optional<UserProfile> findByKeycloakSubject(String keycloakSubject) {
        return jdbcClient.sql(FIND_BY_SUBJECT)
                .param("keycloakSubject", keycloakSubject)
                .query(JdbcUserProfileRepository::mapRow)
                .optional();
    }

    @Override
    public List<UserProfile> findByIds(Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return jdbcClient.sql(FIND_BY_IDS)
                .param("ids", List.copyOf(ids))
                .query(JdbcUserProfileRepository::mapRow)
                .list();
    }

    @Override
    public void save(UserProfile userProfile) {
        jdbcClient.sql(UPSERT)
                .param("id", userProfile.id())
                .param("keycloakSubject", userProfile.keycloakSubject())
                .param("firstName", userProfile.firstName())
                .param("lastName", userProfile.lastName())
                .param("email", userProfile.email())
                .param("active", userProfile.active())
                .param("createdAt", OffsetDateTime.ofInstant(userProfile.createdAt(), ZoneOffset.UTC))
                .update();
    }

    private static UserProfile mapRow(ResultSet rs, int rowNum) throws SQLException {
        return new UserProfile(
                rs.getObject("id", UUID.class),
                rs.getString("keycloak_subject"),
                rs.getString("first_name"),
                rs.getString("last_name"),
                rs.getString("email"),
                rs.getBoolean("active"),
                rs.getObject("created_at", OffsetDateTime.class).toInstant());
    }
}
