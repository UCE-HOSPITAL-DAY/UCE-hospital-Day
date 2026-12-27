package ec.edu.uce.hospitaldia.backend.integration;

import ec.edu.uce.hospitaldia.identity.application.UserProfileQueries;
import ec.edu.uce.hospitaldia.scheduling.application.PatientIdentityQuery;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Connects Scheduling to the public Identity profile queries (DP-143) without either bounded context
 * depending on the other, as HexagonalArchitectureTest requires. The patient id is the user id.
 */
@Component
class IdentityPatientBridge implements PatientIdentityQuery {

    private final UserProfileQueries userProfiles;

    IdentityPatientBridge(UserProfileQueries userProfiles) {
        this.userProfiles = userProfiles;
    }

    @Override
    public Optional<UUID> patientIdOf(String subject) {
        return userProfiles.userIdOf(subject);
    }
}
