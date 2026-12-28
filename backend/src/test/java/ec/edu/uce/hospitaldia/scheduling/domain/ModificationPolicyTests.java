package ec.edu.uce.hospitaldia.scheduling.domain;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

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
}
