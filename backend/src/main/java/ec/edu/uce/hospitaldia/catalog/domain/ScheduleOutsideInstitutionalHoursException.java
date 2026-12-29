package ec.edu.uce.hospitaldia.catalog.domain;

/**
 * Thrown when a block of a weekly schedule falls outside the institutional hours (BR-01, BR-13). It is a
 * rule violation, not a malformed value.
 */
public class ScheduleOutsideInstitutionalHoursException extends RuntimeException {

    public ScheduleOutsideInstitutionalHoursException(String message) {
        super(message);
    }
}
