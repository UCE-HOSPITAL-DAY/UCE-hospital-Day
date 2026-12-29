package ec.edu.uce.hospitaldia.scheduling.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import ec.edu.uce.hospitaldia.scheduling.application.AppointmentSummary;
import ec.edu.uce.hospitaldia.scheduling.application.GetProfessionalAgenda;
import ec.edu.uce.hospitaldia.scheduling.application.RecordAttendance;
import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentNotConfirmedException;
import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentStatus;
import ec.edu.uce.hospitaldia.scheduling.domain.AttendanceNotAllowedException;
import ec.edu.uce.hospitaldia.scheduling.domain.AttendanceOutcome;
import ec.edu.uce.hospitaldia.scheduling.domain.AttendanceTooEarlyException;
import ec.edu.uce.hospitaldia.scheduling.domain.AvailabilityCalculator;
import ec.edu.uce.hospitaldia.scheduling.domain.BillingMode;
import ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException;
import ec.edu.uce.hospitaldia.shared.security.Role;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Checks the HTTP contract of the professional's agenda and attendance endpoints. The use cases are
 * mocked: their rules are covered by their own tests, and here only status codes, access rules and
 * JSON are verified.
 */
@SpringBootTest(classes = BackendApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ProfessionalAppointmentControllerTests {

    private static final String SUBJECT = "kc-professional-subject-1";
    private static final UUID APPOINTMENT = UUID.randomUUID();
    private static final String AGENDA = "/api/v1/professionals/me/appointments";
    private static final String STATUS = "/api/v1/appointments/" + APPOINTMENT + "/status";
    private static final LocalDate DAY = LocalDate.parse("2027-03-01");
    private static final Instant START = Instant.parse("2027-03-01T14:00:00Z");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GetProfessionalAgenda getProfessionalAgenda;

    @MockitoBean
    private RecordAttendance recordAttendance;

    @Test
    void theProfessionalReadsTheAgendaOfTheGivenDay() throws Exception {
        given(getProfessionalAgenda.agendaOf(SUBJECT, DAY))
                .willReturn(List.of(appointment(AppointmentStatus.CONFIRMED)));

        as(Role.PROFESSIONAL, get(AGENDA).param("date", "2027-03-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].appointmentId").value(APPOINTMENT.toString()))
                .andExpect(jsonPath("$[0].start").value("2027-03-01T14:00:00Z"))
                .andExpect(jsonPath("$[0].status").value("CONFIRMED"));
    }

    @Test
    void withoutADateTheAgendaIsTodayInGuayaquil() throws Exception {
        LocalDate before = LocalDate.ofInstant(Instant.now(), AvailabilityCalculator.INSTITUTION_ZONE);

        as(Role.PROFESSIONAL, get(AGENDA)).andExpect(status().isOk());

        ArgumentCaptor<LocalDate> day = ArgumentCaptor.forClass(LocalDate.class);
        verify(getProfessionalAgenda).agendaOf(eq(SUBJECT), day.capture());
        LocalDate after = LocalDate.ofInstant(Instant.now(), AvailabilityCalculator.INSTITUTION_ZONE);
        assertThat(day.getValue()).isBetween(before, after);
    }

    @Test
    void aDateThatIsNotIsoReturns400() throws Exception {
        assertError(as(Role.PROFESSIONAL, get(AGENDA).param("date", "01/03/2027")), 400, "MALFORMED_REQUEST", AGENDA);

        verifyNoInteractions(getProfessionalAgenda);
    }

    @Test
    void theProfessionalRecordsTheAttendanceAndGetsTheNewStatus() throws Exception {
        given(recordAttendance.record(APPOINTMENT, SUBJECT, AttendanceOutcome.ATTENDED))
                .willReturn(appointment(AppointmentStatus.ATTENDED));

        as(Role.PROFESSIONAL, statusRequest("{\"status\":\"ATTENDED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.appointmentId").value(APPOINTMENT.toString()))
                .andExpect(jsonPath("$.status").value("ATTENDED"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"status\":\"CANCELLED\"}", "{\"status\":\"PENDING\"}", "{}", ""})
    void onlyAttendedOrNoShowIsAccepted(String body) throws Exception {
        assertError(as(Role.PROFESSIONAL, statusRequest(body)), 400, "MALFORMED_REQUEST", STATUS);

        verifyNoInteractions(recordAttendance);
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"PATIENT", "ADMIN"})
    void otherRolesAreForbidden(Role role) throws Exception {
        assertError(as(role, get(AGENDA)), 403, "FORBIDDEN", AGENDA);
        assertError(as(role, statusRequest("{\"status\":\"ATTENDED\"}")), 403, "FORBIDDEN", STATUS);

        verifyNoInteractions(getProfessionalAgenda, recordAttendance);
    }

    @Test
    void withoutTokenReturns401() throws Exception {
        mockMvc.perform(get(AGENDA)).andExpect(status().isUnauthorized());
        mockMvc.perform(statusRequest("{\"status\":\"ATTENDED\"}")).andExpect(status().isUnauthorized());

        verifyNoInteractions(getProfessionalAgenda, recordAttendance);
    }

    @Test
    void anUnassignedProfessionalGetsTheSameForbiddenAnswerAsAMissingRole() throws Exception {
        willThrow(new AttendanceNotAllowedException("Only the assigned professional can record the attendance"))
                .given(recordAttendance).record(any(), any(), any());

        assertError(as(Role.PROFESSIONAL, statusRequest("{\"status\":\"ATTENDED\"}")), 403, "FORBIDDEN", STATUS)
                .andExpect(jsonPath("$.message").value("You do not have permission to access this resource."))
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer error=\"insufficient_scope\""));
    }

    @Test
    void anUnknownAppointmentReturns404() throws Exception {
        willThrow(new ResourceNotFoundException("Appointment " + APPOINTMENT + " not found"))
                .given(recordAttendance).record(any(), any(), any());

        assertError(as(Role.PROFESSIONAL, statusRequest("{\"status\":\"ATTENDED\"}")), 404, "NOT_FOUND", STATUS)
                .andExpect(jsonPath("$.message").value("Appointment not found"));
    }

    @Test
    void anAppointmentThatIsNotConfirmedReturns409() throws Exception {
        willThrow(new AppointmentNotConfirmedException("Not CONFIRMED"))
                .given(recordAttendance).record(any(), any(), any());

        assertError(as(Role.PROFESSIONAL, statusRequest("{\"status\":\"NO_SHOW\"}")), 409, "APPOINTMENT_NOT_CONFIRMED",
                STATUS);
    }

    @Test
    void aResultRecordedTooEarlyReturns422() throws Exception {
        willThrow(new AttendanceTooEarlyException("Too early"))
                .given(recordAttendance).record(any(), any(), any());

        assertError(as(Role.PROFESSIONAL, statusRequest("{\"status\":\"NO_SHOW\"}")), 422, "ATTENDANCE_TOO_EARLY",
                STATUS);
    }

    private static MockHttpServletRequestBuilder statusRequest(String body) {
        return patch(STATUS).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private ResultActions as(Role role, MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.with(jwt()
                .jwt(token -> token.subject(SUBJECT))
                .authorities(new SimpleGrantedAuthority(role.authority()))));
    }

    private static AppointmentSummary appointment(AppointmentStatus status) {
        return new AppointmentSummary(APPOINTMENT, UUID.randomUUID(), UUID.randomUUID(), START,
                START.plusSeconds(15 * 60), status, BillingMode.FREE_STUDENT, null);
    }

    private static ResultActions assertError(ResultActions result, int status, String code, String path)
            throws Exception {
        return result
                .andExpect(status().is(status))
                .andExpect(jsonPath("$.status").value(status))
                .andExpect(jsonPath("$.code").value(code))
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.path").value(path));
    }
}
