package ec.edu.uce.hospitaldia.scheduling.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class AppointmentTests {

    private static final UUID ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID PATIENT = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID PROFESSIONAL = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final UUID CARE_UNIT = UUID.fromString("00000000-0000-0000-0000-000000000004");
    private static final TimeSlot SLOT = TimeSlot.startingAt(Instant.parse("2026-12-16T14:00:00Z"));
    private static final BigDecimal AMOUNT = new BigDecimal("15.00");
    private static final Instant HOLD = Instant.parse("2026-12-16T12:15:00Z");
    private static final PriceSnapshot PRICE = new PriceSnapshot(AMOUNT, "USD");

    // Valid initial states

    @Test
    void freeStudentBookingIsConfirmedWithoutPriceOrHold() {
        Appointment appointment = Appointment.bookFree(ID, PATIENT, PROFESSIONAL, CARE_UNIT, SLOT);

        assertThat(appointment.id()).isEqualTo(ID);
        assertThat(appointment.patientId()).isEqualTo(PATIENT);
        assertThat(appointment.professionalId()).isEqualTo(PROFESSIONAL);
        assertThat(appointment.careUnitId()).isEqualTo(CARE_UNIT);
        assertThat(appointment.timeSlot()).isEqualTo(SLOT);
        assertThat(appointment.billingMode()).isEqualTo(BillingMode.FREE_STUDENT);
        assertThat(appointment.status()).isEqualTo(AppointmentStatus.CONFIRMED);
        assertThat(appointment.scheduleRevision()).isEqualTo(ScheduleRevision.initial());
        assertThat(appointment.price()).isEmpty();
        assertThat(appointment.holdExpiresAt()).isEmpty();
    }

    @Test
    void paidBookingIsPendingWithPriceAndHold() {
        Appointment appointment =
                Appointment.bookPaid(ID, PATIENT, PROFESSIONAL, CARE_UNIT, SLOT, AMOUNT, "USD", HOLD);

        assertThat(appointment.billingMode()).isEqualTo(BillingMode.SANDBOX_PAYMENT_REQUIRED);
        assertThat(appointment.status()).isEqualTo(AppointmentStatus.PENDING);
        assertThat(appointment.scheduleRevision().value()).isZero();
        assertThat(appointment.price()).contains(new PriceSnapshot(AMOUNT, "USD"));
        assertThat(appointment.holdExpiresAt()).contains(HOLD);
    }

    @Test
    void paidBookingAcceptsAZeroAmount() {
        Appointment appointment =
                Appointment.bookPaid(ID, PATIENT, PROFESSIONAL, CARE_UNIT, SLOT, BigDecimal.ZERO, "USD", HOLD);

        assertThat(appointment.price()).contains(new PriceSnapshot(BigDecimal.ZERO, "USD"));
    }

    @Test
    void appointmentsWithTheSameIdAreEqual() {
        Appointment free = Appointment.bookFree(ID, PATIENT, PROFESSIONAL, CARE_UNIT, SLOT);
        Appointment paid = Appointment.bookPaid(ID, PATIENT, PROFESSIONAL, CARE_UNIT, SLOT, AMOUNT, "USD", HOLD);

        assertThat(free).isEqualTo(paid).hasSameHashCodeAs(paid);
    }

    // Illegal combinations of billing mode and status

    @Test
    void rejectsFreeStudentAsPending() {
        assertInvalid(
                () -> Appointment.newAppointment(ID, PATIENT, PROFESSIONAL, CARE_UNIT, SLOT,
                        AppointmentStatus.PENDING, BillingMode.FREE_STUDENT, null, null),
                "A FREE_STUDENT appointment must start as CONFIRMED, not PENDING");
    }

    @Test
    void rejectsPaidAsConfirmed() {
        assertInvalid(
                () -> Appointment.newAppointment(ID, PATIENT, PROFESSIONAL, CARE_UNIT, SLOT,
                        AppointmentStatus.CONFIRMED, BillingMode.SANDBOX_PAYMENT_REQUIRED, PRICE, HOLD),
                "A SANDBOX_PAYMENT_REQUIRED appointment must start as PENDING, not CONFIRMED");
    }

    @ParameterizedTest
    @EnumSource(value = AppointmentStatus.class, names = {"ATTENDED", "NO_SHOW", "CANCELLED"})
    void rejectsAFinalStatusAsTheInitialStateOfAFreeBooking(AppointmentStatus status) {
        assertInvalid(
                () -> Appointment.newAppointment(ID, PATIENT, PROFESSIONAL, CARE_UNIT, SLOT,
                        status, BillingMode.FREE_STUDENT, null, null),
                "A FREE_STUDENT appointment must start as CONFIRMED, not " + status);
    }

    @ParameterizedTest
    @EnumSource(value = AppointmentStatus.class, names = {"ATTENDED", "NO_SHOW", "CANCELLED"})
    void rejectsAFinalStatusAsTheInitialStateOfAPaidBooking(AppointmentStatus status) {
        assertInvalid(
                () -> Appointment.newAppointment(ID, PATIENT, PROFESSIONAL, CARE_UNIT, SLOT,
                        status, BillingMode.SANDBOX_PAYMENT_REQUIRED, PRICE, HOLD),
                "A SANDBOX_PAYMENT_REQUIRED appointment must start as PENDING, not " + status);
    }

    // Price and hold rules

    @Test
    void rejectsFreeStudentWithAPrice() {
        assertInvalid(
                () -> Appointment.newAppointment(ID, PATIENT, PROFESSIONAL, CARE_UNIT, SLOT,
                        AppointmentStatus.CONFIRMED, BillingMode.FREE_STUDENT, PRICE, null),
                "A FREE_STUDENT appointment must not have a price");
    }

    @Test
    void rejectsFreeStudentWithAHold() {
        assertInvalid(
                () -> Appointment.newAppointment(ID, PATIENT, PROFESSIONAL, CARE_UNIT, SLOT,
                        AppointmentStatus.CONFIRMED, BillingMode.FREE_STUDENT, null, HOLD),
                "A FREE_STUDENT appointment must not have a payment hold");
    }

    @Test
    void rejectsPaidWithoutAPriceSnapshot() {
        assertInvalid(
                () -> Appointment.newAppointment(ID, PATIENT, PROFESSIONAL, CARE_UNIT, SLOT,
                        AppointmentStatus.PENDING, BillingMode.SANDBOX_PAYMENT_REQUIRED, null, HOLD),
                "A SANDBOX_PAYMENT_REQUIRED appointment needs an amount and a currency");
    }

    @Test
    void rejectsPaidWithoutAnAmount() {
        assertInvalid(
                () -> Appointment.bookPaid(ID, PATIENT, PROFESSIONAL, CARE_UNIT, SLOT, null, "USD", HOLD),
                "amount is required for a paid appointment");
    }

    @Test
    void rejectsPaidWithANegativeAmount() {
        assertInvalid(
                () -> Appointment.bookPaid(
                        ID, PATIENT, PROFESSIONAL, CARE_UNIT, SLOT, new BigDecimal("-0.01"), "USD", HOLD),
                "amount must not be negative");
    }

    @Test
    void rejectsPaidWithoutACurrency() {
        assertInvalid(
                () -> Appointment.bookPaid(ID, PATIENT, PROFESSIONAL, CARE_UNIT, SLOT, AMOUNT, null, HOLD),
                "currency is required for a paid appointment");
    }

    @ParameterizedTest
    @ValueSource(strings = {"usd", "US", "USDX", "XYZ", ""})
    void rejectsPaidWithACurrencyThatIsNotAnIsoCode(String currency) {
        assertInvalid(
                () -> Appointment.bookPaid(ID, PATIENT, PROFESSIONAL, CARE_UNIT, SLOT, AMOUNT, currency, HOLD),
                "currency must be an ISO 4217 code such as USD");
    }

    @Test
    void rejectsPaidWithoutAHold() {
        assertInvalid(
                () -> Appointment.bookPaid(ID, PATIENT, PROFESSIONAL, CARE_UNIT, SLOT, AMOUNT, "USD", null),
                "A SANDBOX_PAYMENT_REQUIRED appointment needs holdExpiresAt");
    }

    // Required fields

    @ParameterizedTest(name = "{0}")
    @MethodSource("freeBookingsWithAMissingField")
    void rejectsAFreeBookingWithAMissingField(String field, Executable booking) {
        assertInvalid(booking, field + " is required");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("paidBookingsWithAMissingField")
    void rejectsAPaidBookingWithAMissingField(String field, Executable booking) {
        assertInvalid(booking, field + " is required");
    }

    @Test
    void rejectsAMissingStatus() {
        assertInvalid(
                () -> Appointment.newAppointment(ID, PATIENT, PROFESSIONAL, CARE_UNIT, SLOT,
                        null, BillingMode.FREE_STUDENT, null, null),
                "status is required");
    }

    @Test
    void rejectsAMissingBillingMode() {
        assertInvalid(
                () -> Appointment.newAppointment(ID, PATIENT, PROFESSIONAL, CARE_UNIT, SLOT,
                        AppointmentStatus.CONFIRMED, null, null, null),
                "billingMode is required");
    }

    static Stream<Arguments> freeBookingsWithAMissingField() {
        return Stream.of(
                missing("id", () -> Appointment.bookFree(null, PATIENT, PROFESSIONAL, CARE_UNIT, SLOT)),
                missing("patientId", () -> Appointment.bookFree(ID, null, PROFESSIONAL, CARE_UNIT, SLOT)),
                missing("professionalId", () -> Appointment.bookFree(ID, PATIENT, null, CARE_UNIT, SLOT)),
                missing("careUnitId", () -> Appointment.bookFree(ID, PATIENT, PROFESSIONAL, null, SLOT)),
                missing("timeSlot", () -> Appointment.bookFree(ID, PATIENT, PROFESSIONAL, CARE_UNIT, null)));
    }

    static Stream<Arguments> paidBookingsWithAMissingField() {
        return Stream.of(
                missing("id", () -> Appointment.bookPaid(
                        null, PATIENT, PROFESSIONAL, CARE_UNIT, SLOT, AMOUNT, "USD", HOLD)),
                missing("patientId", () -> Appointment.bookPaid(
                        ID, null, PROFESSIONAL, CARE_UNIT, SLOT, AMOUNT, "USD", HOLD)),
                missing("professionalId", () -> Appointment.bookPaid(
                        ID, PATIENT, null, CARE_UNIT, SLOT, AMOUNT, "USD", HOLD)),
                missing("careUnitId", () -> Appointment.bookPaid(
                        ID, PATIENT, PROFESSIONAL, null, SLOT, AMOUNT, "USD", HOLD)),
                missing("timeSlot", () -> Appointment.bookPaid(
                        ID, PATIENT, PROFESSIONAL, CARE_UNIT, null, AMOUNT, "USD", HOLD)));
    }

    private static Arguments missing(String field, Executable booking) {
        return Arguments.of(field, booking);
    }

    private static void assertInvalid(Executable booking, String message) {
        assertThatThrownBy(booking::execute)
                .isInstanceOf(InvalidAppointmentException.class)
                .hasMessage(message);
    }
}
