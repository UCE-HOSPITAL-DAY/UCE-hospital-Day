package ec.edu.uce.hospitaldia.backend.config;

import static org.assertj.core.api.Assertions.assertThat;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import io.sentry.Sentry;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/** DP-259: without a DSN the application starts and Sentry stays off. */
@SpringBootTest(classes = BackendApplication.class)
@ActiveProfiles("test")
class SentryDisabledTests {

    @Test
    void sentryIsOffWithoutADsn() {
        assertThat(Sentry.isEnabled()).isFalse();
    }
}
