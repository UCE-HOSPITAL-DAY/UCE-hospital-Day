package ec.edu.uce.hospitaldia.scheduling.domain;

/**
 * Version of the schedule of an appointment: a non-negative number that starts at 0.
 *
 * <p>Notifications use it to tell a reminder for the current schedule from one for a previous
 * schedule.
 */
public record ScheduleRevision(long value) {

    private static final ScheduleRevision INITIAL = new ScheduleRevision(0);

    public ScheduleRevision {
        if (value < 0) {
            throw new IllegalArgumentException("A schedule revision must not be negative");
        }
    }

    /** Returns revision 0, the revision of a new appointment. */
    public static ScheduleRevision initial() {
        return INITIAL;
    }
}
