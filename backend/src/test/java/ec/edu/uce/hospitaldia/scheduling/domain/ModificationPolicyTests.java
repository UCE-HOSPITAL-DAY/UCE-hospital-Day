package ec.edu.uce.hospitaldia.scheduling.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class ModificationPolicyTests {

    private static final UUID PATIENT = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID OTHER_PATIENT = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final Instant START = Instant.parse("2027-03-01T14:00:00Z");
    private static final Instant THIRTY_MINUTES_BEFORE = START.minus(Duration.ofMinutes(30));

    @ParameterizedTest
    @EnumSource(value = AppointmentStatus.class, names = {"PENDING", "CONFIRMED"})
    void theOwnerCanCancelAnActiveAppointmentBeforeTheDeadline(AppointmentStatus status) {
        assertThatCode(() -> ModificationPolicy.requirePatientCanCancel(
                PATIENT, PATIENT, status, START, START.minus(Duration.ofHours(2))))
                .doesNotThrowAnyException();
    }

    @Test
    void exactlyThirtyMinutesBeforeTheStartIsStillAllowed() {
        assertThatCode(() -> ModificationPolicy.requirePatientCanCancel(
                PATIENT, PATIENT, AppointmentStatus.CONFIRMED, START, THIRTY_MINUTES_BEFORE))
                .doesNotThrowAnyException();
    }

    @Test
    void oneSecondAfterTheDeadlineIsRejected() {
        assertThatThrownBy(() -> ModificationPolicy.requirePatientCanCancel(
                PATIENT, PATIENT, AppointmentStatus.CONFIRMED, START, THIRTY_MINUTES_BEFORE.plusSeconds(1)))
                .isInstanceOf(CancellationDeadlinePassedException.class);
    }

    @ParameterizedTest
    @EnumSource(value = AppointmentStatus.class, names = {"ATTENDED", "NO_SHOW", "CANCELLED"})
    void anAppointmentThatIsNoLongerActiveCannotBeCancelled(AppointmentStatus status) {
        assertThatThrownBy(() -> ModificationPolicy.requirePatientCanCancel(
                PATIENT, PATIENT, status, START, START.minus(Duration.ofHours(2))))
                .isInstanceOf(AppointmentNotActiveException.class);
    }

    @Test
    void anotherPatientCannotCancelAndLearnsNothingAboutTheAppointment() {
        // The appointment is cancelled and past the deadline, but ownership is checked first.
        assertThatThrownBy(() -> ModificationPolicy.requirePatientCanCancel(
                OTHER_PATIENT, PATIENT, AppointmentStatus.CANCELLED, START, START))
                .isInstanceOf(AppointmentNotOwnedException.class);
    }

    // Rescheduling (DP-156): the appointment starts at START, 14:00 UTC, and it is now 12:00 UTC.

    private static final Instant NOW = Instant.parse("2027-03-01T12:00:00Z");
    private static final Instant NEW_START = Instant.parse("2027-03-02T09:00:00Z");
    private static final PatientQuota ROOM_LEFT = new PatientQuota(1, 0);

    @Test
    void theOwnerCanMoveAConfirmedAppointmentToAFreeTimeInTheWindow() {
        TimeSlot newSlot = ModificationPolicy.requirePatientCanReschedule(
                PATIENT, PATIENT, AppointmentStatus.CONFIRMED, START, NEW_START, ROOM_LEFT, NOW);

        assertThat(newSlot).isEqualTo(TimeSlot.startingAt(NEW_START));
    }

    @Test
    void exactlyThirtyMinutesBeforeTheOriginalStartIsStillAllowed() {
        assertThatCode(() -> reschedule(AppointmentStatus.CONFIRMED, NEW_START, ROOM_LEFT, THIRTY_MINUTES_BEFORE))
                .doesNotThrowAnyException();
    }

    @Test
    void oneSecondAfterTheRescheduleDeadlineIsRejected() {
        assertThatThrownBy(() -> reschedule(
                AppointmentStatus.CONFIRMED, NEW_START, ROOM_LEFT, THIRTY_MINUTES_BEFORE.plusSeconds(1)))
                .isInstanceOf(RescheduleDeadlinePassedException.class);
    }

    @ParameterizedTest
    @EnumSource(value = AppointmentStatus.class, names = {"PENDING", "ATTENDED", "NO_SHOW", "CANCELLED"})
    void onlyAConfirmedAppointmentCanBeRescheduled(AppointmentStatus status) {
        assertThatThrownBy(() -> reschedule(status, NEW_START, ROOM_LEFT, NOW))
                .isInstanceOf(AppointmentNotConfirmedException.class);
    }

    @Test
    void anotherPatientCannotRescheduleAndLearnsNothingAboutTheAppointment() {
        assertThatThrownBy(() -> ModificationPolicy.requirePatientCanReschedule(
                OTHER_PATIENT, PATIENT, AppointmentStatus.CANCELLED, START, NEW_START, ROOM_LEFT, START))
                .isInstanceOf(AppointmentNotOwnedException.class);
    }

    @Test
    void theNewStartMustBeOnTheFifteenMinuteGrid() {
        assertThatThrownBy(() -> reschedule(
                AppointmentStatus.CONFIRMED, NEW_START.plusSeconds(7 * 60), ROOM_LEFT, NOW))
                .isInstanceOf(SlotOffGridException.class);
    }

    @ParameterizedTest
    @ValueSource(longs = {60, 24 * 60})
    void theWindowLimitsOfOneAndTwentyFourHoursAreIncluded(long minutesAhead) {
        assertThatCode(() -> reschedule(
                AppointmentStatus.CONFIRMED, NOW.plus(Duration.ofMinutes(minutesAhead)), ROOM_LEFT, NOW))
                .doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(longs = {45, 24 * 60 + 15})
    void aNewStartOutsideTheWindowIsRejected(long minutesAhead) {
        assertThatThrownBy(() -> reschedule(
                AppointmentStatus.CONFIRMED, NOW.plus(Duration.ofMinutes(minutesAhead)), ROOM_LEFT, NOW))
                .isInstanceOf(ReplacementOutsideBookingWindowException.class);
    }

    @Test
    void theNewTimeMustRespectThePatientLimitsWithoutCountingThisAppointment() {
        // The quota is read without this appointment: 1 other active appointment leaves room for it.
        assertThatCode(() -> reschedule(AppointmentStatus.CONFIRMED, NEW_START, new PatientQuota(1, 0), NOW))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> reschedule(AppointmentStatus.CONFIRMED, NEW_START, new PatientQuota(1, 1), NOW))
                .isInstanceOf(PatientQuotaExceededException.class);
    }

    private static TimeSlot reschedule(AppointmentStatus status, Instant newStart, PatientQuota quota, Instant now) {
        return ModificationPolicy.requirePatientCanReschedule(PATIENT, PATIENT, status, START, newStart, quota, now);
    }

    // Attendance (BR-17): the appointment of 14:00–14:15 UTC, assigned to one professional.
    private static final UUID ASSIGNED = UUID.fromString("00000000-0000-0000-0000-000000000201");
    private static final UUID UNASSIGNED = UUID.fromString("00000000-0000-0000-0000-000000000202");
    private static final TimeSlot SLOT = TimeSlot.startingAt(START);

    @ParameterizedTest
    @EnumSource(AttendanceOutcome.class)
    void theAssignedProfessionalRecordsAConfirmedAppointmentFromTheAllowedTime(AttendanceOutcome outcome) {
        Instant allowedFrom = outcome == AttendanceOutcome.ATTENDED ? SLOT.start() : SLOT.end();

        assertThatCode(() -> recordAttendance(ASSIGNED, AppointmentStatus.CONFIRMED, outcome, allowedFrom))
                .doesNotThrowAnyException();
    }

    @Test
    void attendedIsRejectedBeforeTheStart() {
        assertThatThrownBy(() -> recordAttendance(
                ASSIGNED, AppointmentStatus.CONFIRMED, AttendanceOutcome.ATTENDED, SLOT.start().minusSeconds(1)))
                .isInstanceOf(AttendanceTooEarlyException.class);
    }

    @Test
    void noShowIsRejectedBeforeTheEndEvenAfterTheStart() {
        assertThatThrownBy(() -> recordAttendance(
                ASSIGNED, AppointmentStatus.CONFIRMED, AttendanceOutcome.NO_SHOW, SLOT.end().minusSeconds(1)))
                .isInstanceOf(AttendanceTooEarlyException.class);
    }

    @ParameterizedTest
    @EnumSource(value = AppointmentStatus.class, names = {"PENDING", "ATTENDED", "NO_SHOW", "CANCELLED"})
    void onlyAConfirmedAppointmentGetsAnAttendanceResult(AppointmentStatus status) {
        assertThatThrownBy(() -> recordAttendance(ASSIGNED, status, AttendanceOutcome.ATTENDED, SLOT.end()))
                .isInstanceOf(AppointmentNotConfirmedException.class);
    }

    @ParameterizedTest
    @EnumSource(AttendanceOutcome.class)
    void anUnassignedProfessionalIsRejectedBeforeAnythingElseIsChecked(AttendanceOutcome outcome) {
        // Not CONFIRMED and too early as well: the requester is checked first, so nothing else is revealed.
        assertThatThrownBy(() -> recordAttendance(
                UNASSIGNED, AppointmentStatus.CANCELLED, outcome, SLOT.start().minus(Duration.ofHours(1))))
                .isInstanceOf(AttendanceNotAllowedException.class);
    }

    @Test
    void theStatusIsCheckedBeforeTheTime() {
        Instant anHourBeforeTheStart = SLOT.start().minus(Duration.ofHours(1));

        assertThatThrownBy(() -> recordAttendance(
                ASSIGNED, AppointmentStatus.PENDING, AttendanceOutcome.ATTENDED, anHourBeforeTheStart))
                .isInstanceOf(AppointmentNotConfirmedException.class);
    }

    private static void recordAttendance(
            UUID requester, AppointmentStatus status, AttendanceOutcome outcome, Instant now) {
        ModificationPolicy.requireAssignedProfessionalCanRecordAttendance(
                requester, ASSIGNED, status, SLOT, outcome, now);
    }

    // Administrative cancellation (DP-224): no time limit while active, and a reason is required.

    @ParameterizedTest
    @EnumSource(value = AppointmentStatus.class, names = {"PENDING", "CONFIRMED"})
    void anAdministratorCanCancelAnActiveAppointmentAndTheReasonIsStripped(AppointmentStatus status) {
        assertThat(ModificationPolicy.requireAdminCanCancel(status, "  La profesional no asistió  "))
                .isEqualTo("La profesional no asistió");
    }

    @ParameterizedTest
    @EnumSource(value = AppointmentStatus.class, names = {"ATTENDED", "NO_SHOW", "CANCELLED"})
    void anAdministratorCannotCancelAnAppointmentThatIsNoLongerActive(AppointmentStatus status) {
        assertThatThrownBy(() -> ModificationPolicy.requireAdminCanCancel(status, "Motivo"))
                .isInstanceOf(AppointmentNotActiveException.class);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void anAdministrativeCancellationNeedsAReason(String reason) {
        assertThatThrownBy(() -> ModificationPolicy.requireAdminCanCancel(AppointmentStatus.CONFIRMED, reason))
                .isInstanceOf(CancellationReasonRequiredException.class);
    }

    @Test
    void theReasonFitsInFiveHundredCharacters() {
        assertThatCode(() -> ModificationPolicy.requireAdminCanCancel(AppointmentStatus.CONFIRMED, "x".repeat(500)))
                .doesNotThrowAnyException();
        String tooLong = "x".repeat(501);

        assertThatThrownBy(() -> ModificationPolicy.requireAdminCanCancel(AppointmentStatus.CONFIRMED, tooLong))
                .isInstanceOf(CancellationReasonRequiredException.class);
    }
}

