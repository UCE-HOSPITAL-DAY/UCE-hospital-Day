package ec.edu.uce.hospitaldia.scheduling.application;

import java.util.UUID;

/** Thrown when a patient must pay for a service that has no configured tariff (BR-34). */
public class MissingServiceTariffException extends RuntimeException {

    public MissingServiceTariffException(UUID careUnitId) {
        super("Care unit " + careUnitId + " has no configured service tariff");
    }
}
