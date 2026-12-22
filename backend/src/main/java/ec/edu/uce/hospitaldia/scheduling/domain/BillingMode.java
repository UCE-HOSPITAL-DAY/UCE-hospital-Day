package ec.edu.uce.hospitaldia.scheduling.domain;

/**
 * Billing decision taken when the appointment is booked, stored apart from {@link AppointmentStatus}.
 *
 * <p>Both modes can reach CONFIRMED, so the status alone does not tell whether a payment was needed.
 */
public enum BillingMode {
    /** Verified active UCE student: no payment, the booking is confirmed at once. */
    FREE_STUDENT,
    /** Uniform service tariff: a verified sandbox payment is required before confirmation. */
    SANDBOX_PAYMENT_REQUIRED
}
