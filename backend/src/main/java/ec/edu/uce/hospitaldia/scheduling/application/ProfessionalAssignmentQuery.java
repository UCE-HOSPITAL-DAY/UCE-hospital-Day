package ec.edu.uce.hospitaldia.scheduling.application;

import java.util.UUID;

/** Output port: which care unit a professional works in, decided by the Catalog context. */
public interface ProfessionalAssignmentQuery {

    /**
     * Returns true only when the professional is active and belongs to the care unit.
     *
     * @throws ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException when the care unit does not
     *     exist or is inactive
     */
    boolean isActiveIn(UUID professionalId, UUID careUnitId);
}
