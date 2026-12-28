package ec.edu.uce.hospitaldia.scheduling.infrastructure.web;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import ec.edu.uce.hospitaldia.scheduling.application.AppointmentHistoryPage;
import ec.edu.uce.hospitaldia.scheduling.application.AppointmentSummary;
import ec.edu.uce.hospitaldia.scheduling.application.AppointmentViewer;
import ec.edu.uce.hospitaldia.scheduling.application.GetAppointmentDetail;
import ec.edu.uce.hospitaldia.scheduling.application.InvalidPageRequestException;
import ec.edu.uce.hospitaldia.scheduling.application.ListPersonalAppointments;
import ec.edu.uce.hospitaldia.scheduling.domain.AppointmentStatus;
import ec.edu.uce.hospitaldia.scheduling.domain.BillingMode;
import ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException;
import ec.edu.uce.hospitaldia.shared.security.Role;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Checks the HTTP contract of the appointment read endpoints. The use cases are mocked: their rules
 * are covered by their own tests, and here only status codes, access rules and JSON are verified.
 */
@SpringBootTest(classes = BackendApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AppointmentQueryControllerTests {

    private static final String PATH = "/api/v1/appointments";
    private static final String SUBJECT = "kc-reader-subject-1";
    private static final UUID APPOINTMENT_ID = UUID.randomUUID();
    private static final Instant START = Instant.parse("2027-03-01T14:00:00Z");
    private static final AppointmentSummary APPOINTMENT = new AppointmentSummary(
            APPOINTMENT_ID, UUID.randomUUID(), UUID.randomUUID(), START, START.plusSeconds(900),
            AppointmentStatus.CONFIRMED, BillingMode.FREE_STUDENT, null);

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ListPersonalAppointments listPersonalAppointments;

    @MockitoBean
    private GetAppointmentDetail getAppointmentDetail;

    @Test
    void historyReturnsThePageOfTheTokenPatientWithIsoTimes() throws Exception {
        given(listPersonalAppointments.historyOf(SUBJECT, 0, 10))
                .willReturn(new AppointmentHistoryPage(List.of(APPOINTMENT), 0, 10, 1));

        mockMvc.perform(get(PATH + "/me").with(token(Role.PATIENT)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].appointmentId").value(APPOINTMENT_ID.toString()))
                .andExpect(jsonPath("$.items[0].start").value("2027-03-01T14:00:00Z"))
                .andExpect(jsonPath("$.items[0].status").value("CONFIRMED"))
                .andExpect(jsonPath("$.items[0].cancellationReason").doesNotExist())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(10))
                .andExpect(jsonPath("$.totalItems").value(1));
    }

    @Test
    void historyPassesTheRequestedPageAndSize() throws Exception {
        given(listPersonalAppointments.historyOf(SUBJECT, 2, 5))
                .willReturn(new AppointmentHistoryPage(List.of(), 2, 5, 0));

        mockMvc.perform(get(PATH + "/me").param("page", "2").param("size", "5").with(token(Role.PATIENT)))
                .andExpect(status().isOk());
        verify(listPersonalAppointments).historyOf(SUBJECT, 2, 5);
    }

    @Test
    void historyAnswersAnInvalidPageWithTheCommonError() throws Exception {
        given(listPersonalAppointments.historyOf(SUBJECT, -1, 10))
                .willThrow(new InvalidPageRequestException("page must be 0 or greater"));

        mockMvc.perform(get(PATH + "/me").param("page", "-1").with(token(Role.PATIENT)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"))
                .andExpect(jsonPath("$.path").value(PATH + "/me"));
    }

    @Test
    void historyRejectsAPageThatIsNotANumber() throws Exception {
        mockMvc.perform(get(PATH + "/me").param("page", "abc").with(token(Role.PATIENT)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
        verifyNoInteractions(listPersonalAppointments);
    }

    @Test
    void historyRequiresAToken() throws Exception {
        mockMvc.perform(get(PATH + "/me")).andExpect(status().isUnauthorized());
        verifyNoInteractions(listPersonalAppointments);
    }

    @Test
    void historyRequiresThePatientRole() throws Exception {
        mockMvc.perform(get(PATH + "/me").with(token(Role.PROFESSIONAL)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        verifyNoInteractions(listPersonalAppointments);
    }

    @Test
    void detailReturnsTheAppointmentToANonAdministrator() throws Exception {
        given(getAppointmentDetail.detailOf(APPOINTMENT_ID, new AppointmentViewer(SUBJECT, false)))
                .willReturn(APPOINTMENT);

        mockMvc.perform(get(PATH + "/" + APPOINTMENT_ID).with(token(Role.PATIENT)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.appointmentId").value(APPOINTMENT_ID.toString()))
                .andExpect(jsonPath("$.end").value("2027-03-01T14:15:00Z"));
    }

    @Test
    void detailTellsTheUseCaseWhenTheViewerIsAnAdministrator() throws Exception {
        given(getAppointmentDetail.detailOf(APPOINTMENT_ID, new AppointmentViewer(SUBJECT, true)))
                .willReturn(APPOINTMENT);

        mockMvc.perform(get(PATH + "/" + APPOINTMENT_ID).with(token(Role.ADMIN)))
                .andExpect(status().isOk());
        verify(getAppointmentDetail).detailOf(APPOINTMENT_ID, new AppointmentViewer(SUBJECT, true));
    }

    @Test
    void detailAnswersAnUnavailableAppointmentWithNotFound() throws Exception {
        given(getAppointmentDetail.detailOf(APPOINTMENT_ID, new AppointmentViewer(SUBJECT, false)))
                .willThrow(new ResourceNotFoundException("Appointment " + APPOINTMENT_ID + " not found"));

        mockMvc.perform(get(PATH + "/" + APPOINTMENT_ID).with(token(Role.PROFESSIONAL)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void detailRejectsAnIdThatIsNotAUuid() throws Exception {
        mockMvc.perform(get(PATH + "/not-a-uuid").with(token(Role.PATIENT)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
        verifyNoInteractions(getAppointmentDetail);
    }

    @Test
    void detailRequiresARole() throws Exception {
        mockMvc.perform(get(PATH + "/" + APPOINTMENT_ID).with(jwt().jwt(token -> token.subject(SUBJECT))))
                .andExpect(status().isForbidden());
        verifyNoInteractions(getAppointmentDetail);
    }

    private static JwtRequestPostProcessor token(Role role) {
        return jwt().jwt(token -> token.subject(SUBJECT)).authorities(new SimpleGrantedAuthority(role.authority()));
    }
}
