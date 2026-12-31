package ec.edu.uce.hospitaldia.scheduling.application;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Output port: name and email of patients, owned by Identity, so the administrator can contact them
 * (BR-14). Only for administrative use.
 */
public interface PatientContactQuery {

    /** Returns the contacts keyed by patient id; unknown ids are left out. */
    Map<UUID, PatientContact> contactsOf(Set<UUID> patientIds);
}
