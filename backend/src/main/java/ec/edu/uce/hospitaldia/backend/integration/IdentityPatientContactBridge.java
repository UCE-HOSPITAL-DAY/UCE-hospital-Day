package ec.edu.uce.hospitaldia.backend.integration;

import ec.edu.uce.hospitaldia.identity.application.UserProfileQueries;
import ec.edu.uce.hospitaldia.scheduling.application.PatientContact;
import ec.edu.uce.hospitaldia.scheduling.application.PatientContactQuery;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Gives Scheduling the name and email of patients from Identity for the administrator's appointment
 * list (DP-223), without either bounded context depending on the other. The patient id is the user id.
 */
@Component
class IdentityPatientContactBridge implements PatientContactQuery {

    private final UserProfileQueries userProfiles;

    IdentityPatientContactBridge(UserProfileQueries userProfiles) {
        this.userProfiles = userProfiles;
    }

    @Override
    public Map<UUID, PatientContact> contactsOf(Set<UUID> patientIds) {
        return userProfiles.contactsOf(patientIds).entrySet().stream().collect(Collectors.toMap(
                Map.Entry::getKey,
                entry -> new PatientContact(entry.getValue().fullName(), entry.getValue().email())));
    }
}
