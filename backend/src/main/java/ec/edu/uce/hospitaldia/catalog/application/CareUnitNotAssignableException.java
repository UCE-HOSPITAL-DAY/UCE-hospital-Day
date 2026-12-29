package ec.edu.uce.hospitaldia.catalog.application;

import java.util.UUID;

/**
 * Thrown when a professional would be placed in a care unit that does not exist or is inactive, where
 * no appointment could be booked. It is a rule violation, not a missing resource.
 */
public class CareUnitNotAssignableException extends RuntimeException {

    public CareUnitNotAssignableException(UUID careUnitId) {
        super("Care unit " + careUnitId + " does not exist or is inactive");
    }
}
