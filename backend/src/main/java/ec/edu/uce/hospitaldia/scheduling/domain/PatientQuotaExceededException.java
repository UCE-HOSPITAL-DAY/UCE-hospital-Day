package ec.edu.uce.hospitaldia.scheduling.domain;

/** Thrown when one more active appointment would break a patient booking limit (BR-04). */
public class PatientQuotaExceededException extends RuntimeException {

    public PatientQuotaExceededException(String message) {
        super(message);
    }
}
