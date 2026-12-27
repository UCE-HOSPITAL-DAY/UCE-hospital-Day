package ec.edu.uce.hospitaldia.scheduling.application;

import java.util.Optional;
import java.util.UUID;

/** Output port: the patient id of an authenticated user, owned by the Identity context. */
public interface PatientIdentityQuery {

    /**
     * Returns the id that appointments store as patient, or empty when the user has no local profile.
     *
     * @param subject the {@code sub} claim of the validated access token
     */
    Optional<UUID> patientIdOf(String subject);
}
