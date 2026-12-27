package ec.edu.uce.hospitaldia.scheduling.domain;

/**
 * @param activeTotal active appointments of the patient
 * @param activeSameUnitAndDay active appointments in the same care unit on the same local day
 */
public record PatientQuota(int activeTotal, int activeSameUnitAndDay) {

    public static final int MAX_ACTIVE = 2;
    public static final int MAX_ACTIVE_PER_UNIT_AND_DAY = 1;

    /** Throws {@link PatientQuotaExceededException} when one more active appointment would break a limit. */
    public void requireRoomForOneMore() {
        if (activeTotal >= MAX_ACTIVE) {
            throw new PatientQuotaExceededException(
                    "The patient already has " + MAX_ACTIVE + " active appointments");
        }
        if (activeSameUnitAndDay >= MAX_ACTIVE_PER_UNIT_AND_DAY) {
            throw new PatientQuotaExceededException(
                    "The patient already has an active appointment in this care unit on that day");
        }
    }
}
