package ec.edu.uce.hospitaldia.scheduling.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class PaidHoldExpirationTests {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-28T13:05:10Z"), ZoneOffset.UTC);

    @Test
    void theHoldExpiresTheConfiguredTimeAfterNow() {
        assertThat(new PaidHoldExpiration(CLOCK, Duration.ofMinutes(30)).expiresAt())
                .isEqualTo(Instant.parse("2026-12-28T13:35:10Z"));
        assertThat(new PaidHoldExpiration(CLOCK, Duration.ofMinutes(5)).expiresAt())
                .isEqualTo(Instant.parse("2026-12-28T13:10:10Z"));
    }

    @Test
    void aHoldThatIsNotPositiveIsRejected() {
        assertThatThrownBy(() -> new PaidHoldExpiration(CLOCK, Duration.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PaidHoldExpiration(CLOCK, Duration.ofMinutes(-1)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
