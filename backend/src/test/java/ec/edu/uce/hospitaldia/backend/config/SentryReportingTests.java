package ec.edu.uce.hospitaldia.backend.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import io.sentry.Hint;
import io.sentry.ITransportFactory;
import io.sentry.Sentry;
import io.sentry.SentryEnvelope;
import io.sentry.SentryEnvelopeItem;
import io.sentry.transport.ITransport;
import io.sentry.transport.RateLimiter;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** DP-259: checks what the backend would send to Sentry. The transport is in memory; nothing leaves the test. */
@SpringBootTest(
        classes = BackendApplication.class,
        properties = {"sentry.dsn=http://public@localhost:1/1", "sentry.environment=sentry-test"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(SentryReportingTests.InMemoryTransportConfig.class)
@DirtiesContext
class SentryReportingTests {

    private static final List<String> SENT = new CopyOnWriteArrayList<>();

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @BeforeEach
    void clear() {
        SENT.clear();
    }

    /** The Sentry SDK is global: turn it off again for the other test classes. */
    @AfterAll
    static void turnSentryOff() {
        Sentry.close();
    }

    @Test
    void anUnexpectedErrorIsReportedOnceWithoutPersonalData() throws Exception {
        given(jwtDecoder.decode("header-token")).willReturn(
                Jwt.withTokenValue("header-token").header("alg", "none").subject("patient-subject").build());

        mockMvc.perform(get("/test/api-error/unexpected?email=ana@example.com")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer header-token")
                        .header("X-Forwarded-For", "203.0.113.7")
                        .cookie(new Cookie("session", "cookie-value")))
                .andExpect(status().isInternalServerError());

        assertThat(SENT).hasSize(1);
        assertThat(SENT.getFirst())
                .contains("IllegalStateException", "ApiErrorTestController", "/test/api-error/unexpected", "sentry-test")
                .doesNotContain("secret-value", "ana@example.com", "patient-subject", "header-token",
                        "203.0.113.7", "cookie-value");
    }

    @Test
    void anExpectedErrorIsNotReported() throws Exception {
        mockMvc.perform(get("/test/api-error/not-found").with(jwt())).andExpect(status().isNotFound());

        assertThat(SENT).isEmpty();
    }

    @Test
    void aLoggedErrorKeepsItsTextButNotItsValues() {
        LoggerFactory.getLogger(SentryReportingTests.class).error("Could not notify {}", "ana@example.com");

        assertThat(SENT).hasSize(1);
        assertThat(SENT.getFirst()).contains("Could not notify {}").doesNotContain("ana@example.com");
    }

    @TestConfiguration
    static class InMemoryTransportConfig {

        @Bean
        ITransportFactory inMemoryTransport() {
            return (options, details) -> new InMemoryTransport();
        }
    }

    private static final class InMemoryTransport implements ITransport {

        @Override
        public void send(SentryEnvelope envelope, Hint hint) {
            for (SentryEnvelopeItem item : envelope.getItems()) {
                try {
                    SENT.add(new String(item.getData(), StandardCharsets.UTF_8));
                } catch (Exception failure) {
                    throw new IllegalStateException(failure);
                }
            }
        }

        @Override
        public void flush(long timeoutMillis) {}

        @Override
        public RateLimiter getRateLimiter() {
            return null;
        }

        @Override
        public void close(boolean isRestarting) {}

        @Override
        public void close() {}
    }
}
