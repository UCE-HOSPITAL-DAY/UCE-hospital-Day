package ec.edu.uce.hospitaldia.identity.infrastructure;

import ec.edu.uce.hospitaldia.identity.application.ActiveStudentRoster;
import ec.edu.uce.hospitaldia.identity.domain.VerifiedEmail;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** PostgreSQL adapter for {@link ActiveStudentRoster}, backed by {@code identity.student_roster}. */
@Repository
class JdbcActiveStudentRoster implements ActiveStudentRoster {

    private static final String HAS_ACTIVE_STUDENT = """
            SELECT EXISTS (
                SELECT 1 FROM identity.student_roster WHERE email = :email AND active
            )
            """;

    private final JdbcClient jdbcClient;

    JdbcActiveStudentRoster(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public boolean hasActiveStudent(VerifiedEmail email) {
        return jdbcClient.sql(HAS_ACTIVE_STUDENT)
                .param("email", email.value())
                .query(Boolean.class)
                .single();
    }
}
