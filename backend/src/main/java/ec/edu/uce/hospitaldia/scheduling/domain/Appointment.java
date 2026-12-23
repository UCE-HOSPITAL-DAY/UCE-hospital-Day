package ec.edu.uce.hospitaldia.scheduling.domain;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Aggregate root of a booked appointment (DP-139).
 *
 * <p>A new appointment can only be created through {@link #bookFree} or {@link #bookPaid}, which
 * allow just the two valid initial states (BR-33, BR-34):
 *
 * <ul>
 *   <li>{@link BillingMode#FREE_STUDENT}: {@link AppointmentStatus#CONFIRMED}, with no price and no
 *       hold.
 *   <li>{@link BillingMode#SANDBOX_PAYMENT_REQUIRED}: {@link AppointmentStatus#PENDING}, with the
 *       price snapshot and the time the hold expires.
 * </ul>
 *
 * <p>Every new appointment starts at schedule revision 0. Patients, professionals and care units
 * belong to other contexts and are referenced only by id. The billing mode and the price are
 * decided by the caller (DP-140); this class only checks that they form a valid initial state.
 */
public final class Appointment {

    private final UUID id;
    private final UUID patientId;
    private final UUID professionalId;
    private final UUID careUnitId;
    private final TimeSlot timeSlot;
    private final AppointmentStatus status;
    private final BillingMode billingMode;
    private final ScheduleRevision scheduleRevision;
    private final PriceSnapshot price;
    private final Instant holdExpiresAt;

    private Appointment(
            UUID id,
            UUID patientId,
            UUID professionalId,
            UUID careUnitId,
            TimeSlot timeSlot,
            AppointmentStatus status,
            BillingMode billingMode,
            ScheduleRevision scheduleRevision,
            PriceSnapshot price,
            Instant holdExpiresAt) {
        this.id = id;
        this.patientId = patientId;
        this.professionalId = professionalId;
        this.careUnitId = careUnitId;
        this.timeSlot = timeSlot;
        this.status = status;
        this.billingMode = billingMode;
        this.scheduleRevision = scheduleRevision;
        this.price = price;
        this.holdExpiresAt = holdExpiresAt;
    }

    /**
     * Books a free appointment for a verified active student: confirmed at once, with no payment.
     *
     * @throws InvalidAppointmentException when a required value is missing
     */
    public static Appointment bookFree(
            UUID id, UUID patientId, UUID professionalId, UUID careUnitId, TimeSlot timeSlot) {
        return newAppointment(
                id,
                patientId,
                professionalId,
                careUnitId,
                timeSlot,
                AppointmentStatus.CONFIRMED,
                BillingMode.FREE_STUDENT,
                null,
                null);
    }

    /**
     * Books an appointment that needs a sandbox payment: pending until the payment is verified
     * before {@code holdExpiresAt}.
     *
     * @param amountMinor non-negative amount to pay in minor units (cents for USD), calculated by the
     *     server
     * @param currency ISO 4217 currency code, for example {@code USD}
     * @param holdExpiresAt time when the slot is released if the payment has not been verified
     * @throws InvalidAppointmentException when a required value is missing or the price is invalid
     */
    public static Appointment bookPaid(
            UUID id,
            UUID patientId,
            UUID professionalId,
            UUID careUnitId,
            TimeSlot timeSlot,
            long amountMinor,
            String currency,
            Instant holdExpiresAt) {
        return newAppointment(
                id,
                patientId,
                professionalId,
                careUnitId,
                timeSlot,
                AppointmentStatus.PENDING,
                BillingMode.SANDBOX_PAYMENT_REQUIRED,
                new PriceSnapshot(amountMinor, currency),
                holdExpiresAt);
    }

    /**
     * Creates a new appointment after checking that the status, billing mode, price and hold form a
     * valid initial state. {@link #bookFree} and {@link #bookPaid} are the entry points; this method
     * holds the rules so every combination is checked in one place.
     *
     * @throws InvalidAppointmentException when a required value is missing or the combination is not
     *     a valid initial state
     */
    static Appointment newAppointment(
            UUID id,
            UUID patientId,
            UUID professionalId,
            UUID careUnitId,
            TimeSlot timeSlot,
            AppointmentStatus status,
            BillingMode billingMode,
            PriceSnapshot price,
            Instant holdExpiresAt) {
        require(id, "id");
        require(patientId, "patientId");
        require(professionalId, "professionalId");
        require(careUnitId, "careUnitId");
        require(timeSlot, "timeSlot");
        require(status, "status");
        require(billingMode, "billingMode");

        switch (billingMode) {
            case FREE_STUDENT -> {
                if (status != AppointmentStatus.CONFIRMED) {
                    throw new InvalidAppointmentException(
                            "A FREE_STUDENT appointment must start as CONFIRMED, not " + status);
                }
                if (price != null) {
                    throw new InvalidAppointmentException("A FREE_STUDENT appointment must not have a price");
                }
                if (holdExpiresAt != null) {
                    throw new InvalidAppointmentException("A FREE_STUDENT appointment must not have a payment hold");
                }
            }
            case SANDBOX_PAYMENT_REQUIRED -> {
                if (status != AppointmentStatus.PENDING) {
                    throw new InvalidAppointmentException(
                            "A SANDBOX_PAYMENT_REQUIRED appointment must start as PENDING, not " + status);
                }
                if (price == null) {
                    throw new InvalidAppointmentException(
                            "A SANDBOX_PAYMENT_REQUIRED appointment needs an amount and a currency");
                }
                if (holdExpiresAt == null) {
                    throw new InvalidAppointmentException(
                            "A SANDBOX_PAYMENT_REQUIRED appointment needs holdExpiresAt");
                }
            }
        }

        return new Appointment(
                id,
                patientId,
                professionalId,
                careUnitId,
                timeSlot,
                status,
                billingMode,
                ScheduleRevision.initial(),
                price,
                holdExpiresAt);
    }

    private static void require(Object value, String field) {
        if (value == null) {
            throw new InvalidAppointmentException(field + " is required");
        }
    }

    public UUID id() {
        return id;
    }

    public UUID patientId() {
        return patientId;
    }

    public UUID professionalId() {
        return professionalId;
    }

    public UUID careUnitId() {
        return careUnitId;
    }

    public TimeSlot timeSlot() {
        return timeSlot;
    }

    public AppointmentStatus status() {
        return status;
    }

    public BillingMode billingMode() {
        return billingMode;
    }

    public ScheduleRevision scheduleRevision() {
        return scheduleRevision;
    }

    /** Amount and currency to pay; empty for {@link BillingMode#FREE_STUDENT}. */
    public Optional<PriceSnapshot> price() {
        return Optional.ofNullable(price);
    }

    /** Time when the payment hold ends; empty for {@link BillingMode#FREE_STUDENT}. */
    public Optional<Instant> holdExpiresAt() {
        return Optional.ofNullable(holdExpiresAt);
    }

    /** Two appointments are the same when they have the same id. */
    @Override
    public boolean equals(Object other) {
        return other instanceof Appointment that && id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }
}
