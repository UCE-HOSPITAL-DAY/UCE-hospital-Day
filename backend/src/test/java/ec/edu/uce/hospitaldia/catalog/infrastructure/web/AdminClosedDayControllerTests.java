package ec.edu.uce.hospitaldia.catalog.infrastructure.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import ec.edu.uce.hospitaldia.catalog.application.CatalogRepository;
import ec.edu.uce.hospitaldia.catalog.application.ClosedDayAlreadyExistsException;
import ec.edu.uce.hospitaldia.catalog.application.ClosureLock;
import ec.edu.uce.hospitaldia.catalog.domain.ClosedDay;
import ec.edu.uce.hospitaldia.shared.security.Role;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Checks the HTTP contract of the closed-day administration with the real use case and domain rules,
 * on a fixed clock. Only the repository, the day lock and the transactions are mocked.
 */
@SpringBootTest(classes = BackendApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(AdminClosedDayControllerTests.FixedClock.class)
class AdminClosedDayControllerTests {

    /** Monday 1 March 2027, 07:00 in Guayaquil. */
    private static final Instant NOW = Instant.parse("2027-03-01T12:00:00Z");
    private static final String PATH = "/api/v1/admin/closed-days";
    private static final ClosedDay WEDNESDAY =
            new ClosedDay(UUID.randomUUID(), LocalDate.of(2027, 3, 10), "Feriado local");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CatalogRepository repository;

    @MockitoBean
    private ClosureLock closureLock;

    @MockitoBean
    private PlatformTransactionManager transactionManager;

    @Test
    void listsTheClosedDaysWithTheirDates() throws Exception {
        given(repository.findAllClosedDays()).willReturn(List.of(WEDNESDAY));

        perform(get(PATH))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        [{"id": "%s", "date": "2027-03-10", "description": "Feriado local"}]
                        """.formatted(WEDNESDAY.id()), true));
    }

    @Test
    void registersAWeekdayInTimeAndLocksItsDay() throws Exception {
        perform(post(PATH).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"date\": \"2027-03-10\", \"description\": \"Feriado local\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.date").value("2027-03-10"))
                .andExpect(jsonPath("$.description").value("Feriado local"));

        verify(closureLock).lockDay(LocalDate.of(2027, 3, 10));
        verify(repository).insertClosedDay(any());
    }

    @Test
    void aDateTooCloseIsRejectedWith422AndNothingIsSaved() throws Exception {
        assertError(perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content("{\"date\": \"2027-03-02\"}")),
                422, "CLOSED_DAY_NOT_ALLOWED");

        verifyNoInteractions(closureLock);
        verify(repository, never()).insertClosedDay(any());
    }

    @Test
    void aDateAlreadyClosedIsAConflict() throws Exception {
        willThrow(new ClosedDayAlreadyExistsException(LocalDate.of(2027, 3, 10), null))
                .given(repository).insertClosedDay(any());

        assertError(perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content("{\"date\": \"2027-03-10\"}")),
                409, "CLOSED_DAY_ALREADY_EXISTS");
    }

    @Test
    void aMissingDateIsAMalformedRequest() throws Exception {
        assertError(perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content("{}")),
                400, "MALFORMED_REQUEST");
    }

    @Test
    void removesAClosedDayThatHasNotStarted() throws Exception {
        given(repository.findClosedDay(WEDNESDAY.id())).willReturn(Optional.of(WEDNESDAY));

        perform(delete(PATH + "/" + WEDNESDAY.id())).andExpect(status().isNoContent());

        verify(closureLock).lockDay(WEDNESDAY.date());
        verify(repository).deleteClosedDay(WEDNESDAY.id());
    }

    @Test
    void aClosedDayThatHasStartedIsKept() throws Exception {
        ClosedDay today = new ClosedDay(UUID.randomUUID(), LocalDate.of(2027, 3, 1), "");
        given(repository.findClosedDay(today.id())).willReturn(Optional.of(today));

        assertError(perform(delete(PATH + "/" + today.id())), 422, "CLOSED_DAY_NOT_ALLOWED");

        verify(repository, never()).deleteClosedDay(any());
    }

    @Test
    void removingAnUnknownClosedDayIsNotFound() throws Exception {
        UUID unknown = UUID.randomUUID();
        given(repository.findClosedDay(unknown)).willReturn(Optional.empty());

        assertError(perform(delete(PATH + "/" + unknown)), 404, "NOT_FOUND");
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"PATIENT", "PROFESSIONAL"})
    void otherRolesAreForbidden(Role role) throws Exception {
        mockMvc.perform(get(PATH).with(jwt().authorities(new SimpleGrantedAuthority(role.authority()))))
                .andExpect(status().isForbidden());

        verifyNoInteractions(repository, closureLock);
    }

    @Test
    void withoutTokenReturns401() throws Exception {
        mockMvc.perform(get(PATH)).andExpect(status().isUnauthorized());
    }

    private ResultActions perform(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.with(jwt().authorities(new SimpleGrantedAuthority(Role.ADMIN.authority()))));
    }

    private static void assertError(ResultActions result, int status, String code) throws Exception {
        result.andExpect(status().is(status))
                .andExpect(jsonPath("$.status").value(status))
                .andExpect(jsonPath("$.code").value(code))
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @TestConfiguration
    static class FixedClock {

        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }
    }
}
