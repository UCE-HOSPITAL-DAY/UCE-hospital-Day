package ec.edu.uce.hospitaldia.backend.demo;

import static org.mockito.BDDMockito.then;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import ec.edu.uce.hospitaldia.backend.BackendApplication;
import ec.edu.uce.hospitaldia.shared.security.Role;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Checks the HTTP contract of the demo reset endpoint. The reset itself is mocked. */
@SpringBootTest(classes = BackendApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DemoResetControllerTests {

    private static final String PATH = "/api/v1/admin/demo/reset";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DemoReset demoReset;

    @Test
    void adminCanResetTheDemoAndIsRecordedAsTheActor() throws Exception {
        mockMvc.perform(post(PATH).with(jwt()
                        .jwt(token -> token.subject("admin-subject"))
                        .authorities(new SimpleGrantedAuthority(Role.ADMIN.authority()))))
                .andExpect(status().isNoContent());

        then(demoReset).should().reset("admin-subject");
    }
    @Test
    void withoutTokenReturns401AndNothingRuns() throws Exception {
        mockMvc.perform(post(PATH)).andExpect(status().isUnauthorized());

        then(demoReset).shouldHaveNoInteractions();
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"PATIENT", "PROFESSIONAL"})
    void nonAdminRolesAreForbiddenAndNothingRuns(Role role) throws Exception {
        mockMvc.perform(post(PATH).with(jwt().authorities(new SimpleGrantedAuthority(role.authority()))))
                .andExpect(status().isForbidden());

        then(demoReset).shouldHaveNoInteractions();
    }}