package ec.edu.uce.hospitaldia.scheduling.application;

import java.util.UUID;

/** Thrown when the requested professional is not an active professional of the care unit. */
public class ProfessionalNotInCareUnitException extends RuntimeException {

    public ProfessionalNotInCareUnitException(UUID professionalId, UUID careUnitId) {
        super("Professional " + professionalId + " is not active in care unit " + careUnitId);
    }
}
