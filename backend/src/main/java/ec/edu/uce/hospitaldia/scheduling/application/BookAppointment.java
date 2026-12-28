package ec.edu.uce.hospitaldia.scheduling.application;

import ec.edu.uce.hospitaldia.scheduling.domain.Appointment;
import ec.edu.uce.hospitaldia.scheduling.domain.AvailabilityCalculator;
import ec.edu.uce.hospitaldia.scheduling.domain.TimeSlot;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionOperations;

/**
 * Books an appointment slot for the authenticated patient (DP-142).
 *
 * <p>The booking window and the care unit are checked first, so a wrong request gets its own error
 * instead of a billing one. Billing is then resolved outside the transaction, so a paid booking
 * without a tariff is rejected before any lock is taken (BR-34). Then a single transaction locks the
 * patient, checks the quota (BR-04), locks the day against closure changes (BR-14), validates the
 * slot again against the source of truth and saves the appointment with its payment hold. Any
 * failure leaves nothing saved.
 *
 * <p>The transaction is opened in code instead of with {@code @Transactional} because it must not
 * include the billing step.
 */
@Service
public class BookAppointment {

    private final BillingResolver billingResolver;
    private final PatientQuotaLock patientQuotaLock;
    private final ClosedDayLock closedDayLock;
    private final ProfessionalAssignmentQuery professionalAssignments;
    private final ListAvailableSlots availableSlots;
    private final PaidHoldExpiration paidHoldExpiration;
    private final BookingPersistence bookingPersistence;
    private final TransactionOperations transaction;
    private final Clock clock;

    public BookAppointment(
            BillingResolver billingResolver,
            PatientQuotaLock patientQuotaLock,
            ClosedDayLock closedDayLock,
            ProfessionalAssignmentQuery professionalAssignments,
            ListAvailableSlots availableSlots,
            PaidHoldExpiration paidHoldExpiration,
            BookingPersistence bookingPersistence,
            TransactionOperations transaction,
            Clock clock) {
        this.billingResolver = billingResolver;
        this.patientQuotaLock = patientQuotaLock;
        this.closedDayLock = closedDayLock;
        this.professionalAssignments = professionalAssignments;
        this.availableSlots = availableSlots;
        this.paidHoldExpiration = paidHoldExpiration;
        this.bookingPersistence = bookingPersistence;
        this.transaction = transaction;
        this.clock = clock;
    }

    /**
     * Books the slot: CONFIRMED for a verified active student, PENDING with a payment hold for
     * everyone else (BR-08).
     *
     * @throws ec.edu.uce.hospitaldia.scheduling.domain.SlotOffGridException when the start is not on the
     *     15-minute grid
     * @throws SlotOutsideBookingWindowException when the slot starts too soon or too late (BR-05)
     * @throws MissingServiceTariffException when the patient must pay and the service has no tariff
     * @throws ec.edu.uce.hospitaldia.scheduling.domain.PatientQuotaExceededException when the patient
     *     has no room for another appointment
     * @throws ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException when the care unit does not
     *     exist or is inactive
     * @throws ProfessionalNotInCareUnitException when the professional is not active in the care unit
     * @throws SlotUnavailableException when the slot cannot be booked or another booking took it
     */
    public Appointment book(BookAppointmentCommand command) {
        Objects.requireNonNull(command, "command must not be null");
        TimeSlot slot = TimeSlot.startingAt(command.slotStart());
        if (!AvailabilityCalculator.isWithinBookingWindow(clock.instant(), slot.start())) {
            throw new SlotOutsideBookingWindowException();
        }
        requireProfessionalInCareUnit(command);
        BillingDecision billing = billingResolver.resolve(command.careUnitId(), command.patientEmail());
        return transaction.execute(status -> bookInTransaction(command, slot, billing));
    }

    private Appointment bookInTransaction(BookAppointmentCommand command, TimeSlot slot, BillingDecision billing) {
        LocalDate localDay = LocalDate.ofInstant(slot.start(), AvailabilityCalculator.INSTITUTION_ZONE);
        patientQuotaLock
                .lockAndRead(command.patientId(), command.careUnitId(), localDay, null)
                .requireRoomForOneMore();
        closedDayLock.lockForBooking(localDay); // after the patient lock, before reading the closed days

        requireProfessionalInCareUnit(command); // again, because it may have changed since the first check
        if (!availableSlots.forProfessional(command.professionalId()).contains(slot)) {
            throw new SlotUnavailableException("The slot at " + slot.start() + " is not available");
        }

        Appointment appointment = newAppointment(command, slot, billing);
        bookingPersistence.save(appointment);
        return appointment;
    }

    private void requireProfessionalInCareUnit(BookAppointmentCommand command) {
        if (!professionalAssignments.isActiveIn(command.professionalId(), command.careUnitId())) {
            throw new ProfessionalNotInCareUnitException(command.professionalId(), command.careUnitId());
        }
    }

    private Appointment newAppointment(BookAppointmentCommand command, TimeSlot slot, BillingDecision billing) {
        UUID id = UUID.randomUUID();
        return switch (billing.mode()) {
            case FREE_STUDENT -> Appointment.bookFree(
                    id, command.patientId(), command.professionalId(), command.careUnitId(), slot);
            case SANDBOX_PAYMENT_REQUIRED -> {
                var price = billing.price().orElseThrow();
                yield Appointment.bookPaid(
                        id,
                        command.patientId(),
                        command.professionalId(),
                        command.careUnitId(),
                        slot,
                        price.amountMinor(),
                        price.currency(),
                        paidHoldExpiration.expiresAt());
            }
        };
    }
}
