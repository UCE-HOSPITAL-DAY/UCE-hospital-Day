package ec.edu.uce.hospitaldia.scheduling.infrastructure.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import ec.edu.uce.hospitaldia.scheduling.application.BookAppointment;
import ec.edu.uce.hospitaldia.scheduling.application.BookAppointmentCommand;
import ec.edu.uce.hospitaldia.scheduling.application.MissingServiceTariffException;
import ec.edu.uce.hospitaldia.scheduling.application.PatientEmail;
import ec.edu.uce.hospitaldia.scheduling.application.PatientIdentityQuery;
import ec.edu.uce.hospitaldia.scheduling.application.ProfessionalNotInCareUnitException;
import ec.edu.uce.hospitaldia.scheduling.application.SlotOutsideBookingWindowException;
import ec.edu.uce.hospitaldia.scheduling.application.SlotUnavailableException;
import ec.edu.uce.hospitaldia.scheduling.domain.Appointment;
import ec.edu.uce.hospitaldia.scheduling.domain.PatientQuotaExceededException;
import ec.edu.uce.hospitaldia.scheduling.domain.SlotOffGridException;
import ec.edu.uce.hospitaldia.scheduling.domain.TimeSlot;
import ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException;
import ec.edu.uce.hospitaldia.shared.security.Role;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Checks the HTTP contract of the booking endpoint. The use case is mocked: its rules are covered by
 * its own tests, and here only status codes, access rules and JSON are verified.
 */
@SpringBootTest(classes = BackendApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AppointmentControllerTests {

    private static final String PATH = "/api/v1/appointments";
    private static final String SUBJECT = "kc-booking-subject-1";
    private static final String EMAIL = "sofia.student@uce-demo.test";
    private static final UUID PATIENT = UUID.randomUUID();
    private static final UUID APPOINTMENT = UUID.randomUUID();
    private static final UUID PROFESSIONAL = UUID.randomUUID();
    private static final UUID UNIT = UUID.randomUUID();
    private static final TimeSlot SLOT = TimeSlot.startingAt(Instant.parse("2027-03-01T14:00:00Z"));
    private static final BookAppointmentCommand COMMAND = new BookAppointmentCommand(
            PATIENT, new PatientEmail(EMAIL, true), PROFESSIONAL, UNIT, SLOT.start());
    private static final String BODY = """
            {"professionalId": "%s", "careUnitId": "%s", "slotStart": "2027-03-01T14:00:00Z"}
            """.formatted(PROFESSIONAL, UNIT);

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BookAppointment bookAppointment;

    @MockitoBean
    private PatientIdentityQuery patientIdentity;

    @BeforeEach
    void aPatientWithAProfile() {
        given(patientIdentity.patientIdOf(SUBJECT)).willReturn(Optional.of(PATIENT));
    }

    @Test
    void aStudentGetsAConfirmedAppointmentWithoutPaymentData() throws Exception {
        given(bookAppointment.book(COMMAND)).willReturn(freeAppointment());

        bookAs(Role.PATIENT, BODY)
                .andExpect(status().isCreated())
                .andExpect(content().json("""
                        {"appointmentId": "%s", "status": "CONFIRMED", "billingMode": "FREE_STUDENT",
                         "professionalId": "%s", "careUnitId": "%s",
                         "start": "2027-03-01T14:00:00Z", "end": "2027-03-01T14:15:00Z"}
                        """.formatted(APPOINTMENT, PROFESSIONAL, UNIT), true));
    }

    @Test
    void anyoneElseGetsAPendingAppointmentWithTheAmountAndTheHold() throws Exception {
        given(bookAppointment.book(COMMAND)).willReturn(paidAppointment());

        bookAs(Role.PATIENT, BODY)
                .andExpect(status().isCreated())
                .andExpect(content().json("""
                        {"appointmentId": "%s", "status": "PENDING", "billingMode": "SANDBOX_PAYMENT_REQUIRED",
                         "professionalId": "%s", "careUnitId": "%s",
                         "start": "2027-03-01T14:00:00Z", "end": "2027-03-01T14:15:00Z",
                         "amountMinor": 1500, "currency": "USD", "holdExpiresAt": "2027-03-01T12:30:00Z"}
                        """.formatted(APPOINTMENT, PROFESSIONAL, UNIT), true));
    }

    @Test
    void billingAndPatientDataSentByTheClientAreIgnored() throws Exception {
        given(bookAppointment.book(COMMAND)).willReturn(paidAppointment());

        bookAs(Role.PATIENT, """
                {"professionalId": "%s", "careUnitId": "%s", "slotStart": "2027-03-01T14:00:00Z",
                 "amountMinor": 1, "currency": "EUR", "status": "CONFIRMED", "billingMode": "FREE_STUDENT",
                 "exempt": true, "patientId": "%s"}
                """.formatted(PROFESSIONAL, UNIT, UUID.randomUUID()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.amountMinor").value(1500))
                .andExpect(jsonPath("$.currency").value("USD"));

        verify(bookAppointment).book(COMMAND);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "",
        "{}",
        "{not json",
        "{\"careUnitId\": \"00000000-0000-4000-8000-000000000101\", \"slotStart\": \"2027-03-01T14:00:00Z\"}",
        "{\"professionalId\": \"not-a-uuid\", \"careUnitId\": \"00000000-0000-4000-8000-000000000101\","
                + " \"slotStart\": \"2027-03-01T14:00:00Z\"}",
        "{\"professionalId\": \"00000000-0000-4000-8000-000000000201\","
                + " \"careUnitId\": \"00000000-0000-4000-8000-000000000101\", \"slotStart\": \"tomorrow\"}"
    })
    void anIncompleteOrMalformedBodyReturns400(String body) throws Exception {
        assertCommonError(bookAs(Role.PATIENT, body), 400, "MALFORMED_REQUEST");

        verifyNoInteractions(bookAppointment);
    }

    @Test
    void withoutTokenReturns401() throws Exception {
        mockMvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(bookAppointment);
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"PROFESSIONAL", "ADMIN"})
    void otherRolesAreForbidden(Role role) throws Exception {
        assertCommonError(bookAs(role, BODY), 403, "FORBIDDEN");

        verifyNoInteractions(bookAppointment);
    }

    @Test
    void aPatientWithoutAProfileCannotBook() throws Exception {
        given(patientIdentity.patientIdOf(SUBJECT)).willReturn(Optional.empty());

        assertCommonError(bookAs(Role.PATIENT, BODY), 422, "PATIENT_PROFILE_REQUIRED");

        verifyNoInteractions(bookAppointment);
    }

    static Stream<Arguments> bookingErrors() {
        return Stream.of(
                Arguments.of(new ResourceNotFoundException("Care unit not found"), 404, "NOT_FOUND"),
                Arguments.of(new SlotUnavailableException("The slot is no longer available",
                        new DuplicateKeyException("secret-sql")), 409, "SLOT_UNAVAILABLE"),
                Arguments.of(new CannotAcquireLockException("secret-sql: deadlock detected"), 409,
                        "SLOT_UNAVAILABLE"),
                Arguments.of(new PatientQuotaExceededException("Quota"), 422, "PATIENT_QUOTA_EXCEEDED"),
                Arguments.of(new SlotOffGridException("Grid"), 422, "SLOT_OFF_GRID"),
                Arguments.of(new SlotOutsideBookingWindowException(), 422, "SLOT_OUTSIDE_BOOKING_WINDOW"),
                Arguments.of(new ProfessionalNotInCareUnitException(PROFESSIONAL, UNIT), 422,
                        "PROFESSIONAL_NOT_IN_CARE_UNIT"),
                Arguments.of(new MissingServiceTariffException(UNIT), 422, "SERVICE_TARIFF_MISSING"));
    }

    @ParameterizedTest(name = "{2}")
    @MethodSource("bookingErrors")
    void bookingErrorsUseTheCommonBodyWithoutInternalDetails(RuntimeException error, int status, String code)
            throws Exception {
        given(bookAppointment.book(any())).willThrow(error);

        assertCommonError(bookAs(Role.PATIENT, BODY), status, code)
                .andExpect(content().string(not(containsString("secret-sql"))));
    }

    private ResultActions bookAs(Role role, String body) throws Exception {
        return mockMvc.perform(post(PATH)
                .with(jwt()
                        .jwt(token -> token.subject(SUBJECT).claim("email", EMAIL).claim("email_verified", true))
                        .authorities(new SimpleGrantedAuthority(role.authority())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private static ResultActions assertCommonError(ResultActions result, int status, String code) throws Exception {
        return result.andExpect(status().is(status))
                .andExpect(jsonPath("$.status").value(status))
                .andExpect(jsonPath("$.code").value(code))
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.path").value(PATH));
    }

    private static Appointment freeAppointment() {
        return Appointment.bookFree(APPOINTMENT, PATIENT, PROFESSIONAL, UNIT, SLOT);
    }

    private static Appointment paidAppointment() {
        return Appointment.bookPaid(APPOINTMENT, PATIENT, PROFESSIONAL, UNIT, SLOT, 1500, "USD",
                Instant.parse("2027-03-01T12:30:00Z"));
    }
}
