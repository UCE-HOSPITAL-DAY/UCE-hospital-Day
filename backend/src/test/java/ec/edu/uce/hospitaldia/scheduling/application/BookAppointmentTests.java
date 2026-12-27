package ec.edu.uce.hospitaldia.scheduling.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import ec.edu.uce.hospitaldia.scheduling.domain.Appointment;
import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentStatus;
import ec.edu.uce.hospitaldia.scheduling.domain.BillingMode;
import ec.edu.uce.hospitaldia.scheduling.domain.PatientQuota;
import ec.edu.uce.hospitaldia.scheduling.domain.PatientQuotaExceededException;
import ec.edu.uce.hospitaldia.scheduling.domain.PriceSnapshot;
import ec.edu.uce.hospitaldia.scheduling.domain.TimeSlot;
import ec.edu.uce.hospitaldia.scheduling.domain.SlotOffGridException;
import ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.transaction.support.TransactionOperations;

class BookAppointmentTests {

    private static final UUID PATIENT = UUID.randomUUID();
    private static final UUID PROFESSIONAL = UUID.randomUUID();
    private static final UUID UNIT = UUID.randomUUID();
    private static final PatientEmail EMAIL = new PatientEmail("patient@uce-demo.test", true);
    private static final Instant NOW = Instant.parse("2026-12-28T11:00:00Z");
    private static final Instant START = Instant.parse("2026-12-28T13:00:00Z");
    private static final LocalDate LOCAL_DAY = LocalDate.of(2026, 12, 28);
    private static final Instant HOLD_EXPIRES_AT = Instant.parse("2026-12-28T11:30:00Z");
    private static final PriceSnapshot TARIFF = new PriceSnapshot(1500, "USD");

    private final BillingResolver billingResolver = mock(BillingResolver.class);
    private final PatientQuotaLock quotaLock = mock(PatientQuotaLock.class);
    private final ClosedDayLock closedDayLock = mock(ClosedDayLock.class);
    private final ProfessionalAssignmentQuery assignments = mock(ProfessionalAssignmentQuery.class);
    private final ListAvailableSlots availableSlots = mock(ListAvailableSlots.class);
    private final PaidHoldExpiration paidHoldExpiration = mock(PaidHoldExpiration.class);
    private final BookingPersistence persistence = mock(BookingPersistence.class);
    private final TransactionOperations transaction = spy(TransactionOperations.withoutTransaction());

    private final BookAppointment bookAppointment = new BookAppointment(
            billingResolver, quotaLock, closedDayLock, assignments, availableSlots, paidHoldExpiration, persistence,
            transaction, Clock.fixed(NOW, ZoneOffset.UTC));

    @BeforeEach
    void aSlotThatCanBeBooked() {
        when(billingResolver.resolve(UNIT, EMAIL)).thenReturn(BillingDecision.freeStudent());
        when(quotaLock.lockAndRead(PATIENT, UNIT, LOCAL_DAY, null)).thenReturn(new PatientQuota(0, 0));
        when(assignments.isActiveIn(PROFESSIONAL, UNIT)).thenReturn(true);
        when(availableSlots.forProfessional(PROFESSIONAL)).thenReturn(List.of(TimeSlot.startingAt(START)));
        when(paidHoldExpiration.expiresAt()).thenReturn(HOLD_EXPIRES_AT);
    }

    @Test
    void aStudentGetsAConfirmedAppointmentWithoutPayment() {
        Appointment appointment = bookAppointment.book(commandAt(START));

        assertThat(appointment.patientId()).isEqualTo(PATIENT);
        assertThat(appointment.professionalId()).isEqualTo(PROFESSIONAL);
        assertThat(appointment.careUnitId()).isEqualTo(UNIT);
        assertThat(appointment.timeSlot()).isEqualTo(TimeSlot.startingAt(START));
        assertThat(appointment.status()).isEqualTo(AppointmentStatus.CONFIRMED);
        assertThat(appointment.billingMode()).isEqualTo(BillingMode.FREE_STUDENT);
        assertThat(appointment.price()).isEmpty();
        assertThat(appointment.holdExpiresAt()).isEmpty();
        verify(persistence).save(appointment);
    }

    @Test
    void anyoneElseGetsAPendingAppointmentWithThePriceAndTheHold() {
        when(billingResolver.resolve(UNIT, EMAIL)).thenReturn(BillingDecision.paymentRequired(TARIFF));

        Appointment appointment = bookAppointment.book(commandAt(START));

        assertThat(appointment.status()).isEqualTo(AppointmentStatus.PENDING);
        assertThat(appointment.billingMode()).isEqualTo(BillingMode.SANDBOX_PAYMENT_REQUIRED);
        assertThat(appointment.price()).contains(TARIFF);
        assertThat(appointment.holdExpiresAt()).contains(HOLD_EXPIRES_AT);
        verify(persistence).save(appointment);
    }

    @Test
    void billingIsResolvedBeforeTheTransactionAndTheLockBeforeTheAvailability() {
        bookAppointment.book(commandAt(START));

        InOrder order = inOrder(
                billingResolver, transaction, quotaLock, closedDayLock, availableSlots, persistence);
        order.verify(billingResolver).resolve(UNIT, EMAIL);
        order.verify(transaction).execute(any());
        order.verify(quotaLock).lockAndRead(PATIENT, UNIT, LOCAL_DAY, null);
        order.verify(closedDayLock).lockForBooking(LOCAL_DAY);
        order.verify(availableSlots).forProfessional(PROFESSIONAL);
        order.verify(persistence).save(any());
    }

    @Test
    void aMissingTariffIsRejectedWithoutATransactionOrALock() {
        when(billingResolver.resolve(UNIT, EMAIL)).thenThrow(new MissingServiceTariffException(UNIT));

        assertThatThrownBy(() -> bookAppointment.book(commandAt(START)))
                .isInstanceOf(MissingServiceTariffException.class);

        verifyNoInteractions(transaction, quotaLock, persistence);
    }

    @Test
    void aPatientWithoutQuotaIsRejected() {
        when(quotaLock.lockAndRead(PATIENT, UNIT, LOCAL_DAY, null)).thenReturn(new PatientQuota(2, 0));

        assertThatThrownBy(() -> bookAppointment.book(commandAt(START)))
                .isInstanceOf(PatientQuotaExceededException.class);

        verifyNoInteractions(persistence);
    }

    @Test
    void aStartOffTheGridIsRejectedBeforeAnythingElse() {
        assertThatThrownBy(() -> bookAppointment.book(commandAt(START.plusSeconds(60))))
                .isInstanceOf(SlotOffGridException.class);

        verifyNoInteractions(billingResolver, transaction, quotaLock, persistence);
    }

    @Test
    void aSlotOutsideTheBookingWindowIsRejectedBeforeAnythingElse() {
        Instant tooSoon = NOW.plus(Duration.ofMinutes(45));
        Instant tooLate = NOW.plus(Duration.ofHours(24)).plus(TimeSlot.DURATION);

        assertThatThrownBy(() -> bookAppointment.book(commandAt(tooSoon)))
                .isInstanceOf(SlotOutsideBookingWindowException.class);
        assertThatThrownBy(() -> bookAppointment.book(commandAt(tooLate)))
                .isInstanceOf(SlotOutsideBookingWindowException.class);

        verifyNoInteractions(billingResolver, transaction, quotaLock, persistence);
    }

    @Test
    void anUnknownCareUnitIsReportedBeforeTheMissingTariff() {
        when(assignments.isActiveIn(PROFESSIONAL, UNIT)).thenThrow(new ResourceNotFoundException("Care unit"));

        assertThatThrownBy(() -> bookAppointment.book(commandAt(START)))
                .isInstanceOf(ResourceNotFoundException.class);

        verifyNoInteractions(billingResolver, transaction, quotaLock, persistence);
    }

    @Test
    void aSlotThatIsNotAvailableIsRejected() {
        assertThatThrownBy(() -> bookAppointment.book(commandAt(START.plus(TimeSlot.DURATION))))
                .isInstanceOf(SlotUnavailableException.class);

        verifyNoInteractions(persistence);
    }

    @Test
    void aProfessionalOfAnotherCareUnitIsRejected() {
        when(assignments.isActiveIn(PROFESSIONAL, UNIT)).thenReturn(false);

        assertThatThrownBy(() -> bookAppointment.book(commandAt(START)))
                .isInstanceOf(ProfessionalNotInCareUnitException.class);

        verifyNoInteractions(persistence);
    }

    private static BookAppointmentCommand commandAt(Instant start) {
        return new BookAppointmentCommand(PATIENT, EMAIL, PROFESSIONAL, UNIT, start);
    }
}
