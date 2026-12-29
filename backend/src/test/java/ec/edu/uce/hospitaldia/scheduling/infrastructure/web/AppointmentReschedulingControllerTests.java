package ec.edu.uce.hospitaldia.scheduling.infrastructure.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import ec.edu.uce.hospitaldia.scheduling.application.PatientIdentityQuery;
import ec.edu.uce.hospitaldia.scheduling.application.ProfessionalNotInCareUnitException;
import ec.edu.uce.hospitaldia.scheduling.application.RescheduleAppointment;
import ec.edu.uce.hospitaldia.scheduling.application.SlotUnavailableException;
import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentNotConfirmedException;
import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentNotOwnedException;
import ec.edu.uce.hospitaldia.scheduling.domain.PatientQuotaExceededException;
import ec.edu.uce.hospitaldia.scheduling.domain.ReplacementOutsideBookingWindowException;
import ec.edu.uce.hospitaldia.scheduling.domain.RescheduleDeadlinePassedException;
import ec.edu.uce.hospitaldia.scheduling.domain.SlotOffGridException;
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
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Checks the HTTP contract of the reschedule endpoint. The use case is mocked: its rules are covered by
 * its own tests, and here only status codes, access rules, error codes and JSON are verified.
 */
@SpringBootTest(classes = BackendApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AppointmentReschedulingControllerTests {

    private static final String SUBJECT = "kc-reschedule-subject-1";
    private static final UUID PATIENT = UUID.randomUUID();
    private static final UUID APPOINTMENT = UUID.randomUUID();
    private static final Instant NEW_START = Instant.parse("2027-03-01T15:00:00Z");
    private static final String PATH = "/api/v1/appointments/" + APPOINTMENT + "/reschedule";
    private static final String BODY = "{\"slotStart\": \"2027-03-01T15:00:00Z\"}";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RescheduleAppointment rescheduleAppointment;

    @MockitoBean
    private PatientIdentityQuery patientIdentity;

    @BeforeEach
    void aPatientWithAProfile() {
        given(patientIdentity.patientIdOf(SUBJECT)).willReturn(Optional.of(PATIENT));
    }

    @Test
    void thePatientReschedulesTheirAppointmentWithoutAResponseBody() throws Exception {
        rescheduleAs(Role.PATIENT, BODY)
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(rescheduleAppointment).reschedule(APPOINTMENT, PATIENT, NEW_START);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "",
        "{}",
        "{not json",
        "{\"slotStart\": null}",
        "{\"slotStart\": \"tomorrow\"}"
    })
    void anIncompleteOrMalformedBodyReturns400(String body) throws Exception {
        assertError(rescheduleAs(Role.PATIENT, body), 400, "MALFORMED_REQUEST");

        verifyNoInteractions(rescheduleAppointment);
    }

    @Test
    void withoutTokenReturns401() throws Exception {
        mockMvc.perform(patch(PATH).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(rescheduleAppointment);
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"PROFESSIONAL", "ADMIN"})
    void otherRolesAreForbidden(Role role) throws Exception {
        assertError(rescheduleAs(role, BODY), 403, "FORBIDDEN");

        verifyNoInteractions(rescheduleAppointment);
    }

    @Test
    void anAppointmentOfAnotherPatientLooksTheSameAsOneThatDoesNotExist() throws Exception {
        willThrow(new AppointmentNotOwnedException("The appointment does not belong to this patient"))
                .given(rescheduleAppointment).reschedule(any(), any(), any());
        assertError(rescheduleAs(Role.PATIENT, BODY), 404, "NOT_FOUND")
                .andExpect(jsonPath("$.message").value("Appointment not found"));

        willThrow(new ResourceNotFoundException("Appointment " + APPOINTMENT + " not found"))
                .given(rescheduleAppointment).reschedule(any(), any(), any());
        assertError(rescheduleAs(Role.PATIENT, BODY), 404, "NOT_FOUND")
                .andExpect(jsonPath("$.message").value("Appointment not found"));
    }

    @ParameterizedTest
    @MethodSource("ruleErrors")
    void eachReschedulingRuleErrorHasItsStatusAndCode(RuntimeException error, int status, String code)
            throws Exception {
        willThrow(error).given(rescheduleAppointment).reschedule(any(), any(), any());

        assertError(rescheduleAs(Role.PATIENT, BODY), status, code);
    }

    static Stream<Arguments> ruleErrors() {
        return Stream.of(
                arguments(new AppointmentNotConfirmedException("A PENDING appointment cannot be rescheduled"),
                        409, "APPOINTMENT_NOT_CONFIRMED"),
                arguments(new SlotUnavailableException("The slot is not available"), 409, "SLOT_UNAVAILABLE"),
                arguments(new RescheduleDeadlinePassedException("Too late"), 422, "RESCHEDULE_DEADLINE_PASSED"),
                arguments(new SlotOffGridException("Off grid"), 422, "SLOT_OFF_GRID"),
                arguments(new ReplacementOutsideBookingWindowException("Too soon or too late"),
                        422, "SLOT_OUTSIDE_BOOKING_WINDOW"),
                arguments(new PatientQuotaExceededException("No room left"), 422, "PATIENT_QUOTA_EXCEEDED"),
                arguments(new ProfessionalNotInCareUnitException(UUID.randomUUID(), UUID.randomUUID()),
                        422, "PROFESSIONAL_NOT_IN_CARE_UNIT"));
    }

    @Test
    void aDatabaseLockConflictIsAnsweredAsATakenSlotWithoutLeakingSql() throws Exception {
        willThrow(new CannotAcquireLockException("secret-sql: could not obtain lock"))
                .given(rescheduleAppointment).reschedule(any(), any(), any());

        assertError(rescheduleAs(Role.PATIENT, BODY), 409, "SLOT_UNAVAILABLE")
                .andExpect(content().string(not(containsString("secret-sql"))));
    }

    @Test
    void aPatientWithoutAProfileCannotReschedule() throws Exception {
        given(patientIdentity.patientIdOf(SUBJECT)).willReturn(Optional.empty());

        assertError(rescheduleAs(Role.PATIENT, BODY), 422, "PATIENT_PROFILE_REQUIRED");

        verifyNoInteractions(rescheduleAppointment);
    }

    private ResultActions rescheduleAs(Role role, String body) throws Exception {
        return mockMvc.perform(patch(PATH)
                .with(jwt()
                        .jwt(token -> token.subject(SUBJECT))
                        .authorities(new SimpleGrantedAuthority(role.authority())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private static ResultActions assertError(ResultActions result, int status, String code) throws Exception {
        return result
                .andExpect(status().is(status))
                .andExpect(jsonPath("$.status").value(status))
                .andExpect(jsonPath("$.code").value(code))
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.path").value(PATH));
    }
}
