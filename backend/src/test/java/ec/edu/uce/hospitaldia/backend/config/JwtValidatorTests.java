package ec.edu.uce.hospitaldia.backend.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;

/** Unit tests for the claim validator built by {@link SecurityConfig#jwtValidator}. */
class JwtValidatorTests {

    private static final String ISSUER = "https://auth.example.test/realms/uce-day-hospital";
    private static final String AUDIENCE = "hospital-api";

    private final OAuth2TokenValidator<Jwt> validator = SecurityConfig.jwtValidator(ISSUER, AUDIENCE);

    @Test
    void validTokenPasses() {
        assertThat(validator.validate(token().build()).hasErrors()).isFalse();
    }

    @Test
    void expiredTokenFails() {
        Instant issuedAt = Instant.now().minus(2, ChronoUnit.HOURS);
        Jwt jwt = token()
                .issuedAt(issuedAt)
                .expiresAt(issuedAt.plus(1, ChronoUnit.HOURS))
                .build();

        assertThat(validator.validate(jwt).hasErrors()).isTrue();
    }

    @Test
    void wrongIssuerFails() {
        Jwt jwt = token().issuer("https://other.example.test/realms/other").build();

        assertThat(validator.validate(jwt).hasErrors()).isTrue();
    }

    @Test
    void audienceWithoutHospitalApiFails() {
        Jwt jwt = token().audience(List.of("account")).build();

        assertThat(validator.validate(jwt).hasErrors()).isTrue();
    }

    @Test
    void missingAudienceFails() {
        Jwt jwt = token().claims(claims -> claims.remove("aud")).build();

        assertThat(validator.validate(jwt).hasErrors()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"hospital-web", "hospital-desktop", "hospital-mobile"})
    void tokensFromRegisteredClientsPass(String clientId) {
        Jwt jwt = token()
                .claim("azp", clientId)
                .audience(List.of(AUDIENCE, "account"))
                .build();

        assertThat(validator.validate(jwt).hasErrors()).isFalse();
    }

    private static Jwt.Builder token() {
        Instant now = Instant.now();
        return Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .header("typ", "JWT")
                .subject("user-id")
                .issuer(ISSUER)
                .audience(List.of(AUDIENCE))
                .claim("azp", "hospital-web")
                .issuedAt(now)
                .notBefore(now)
                .expiresAt(now.plus(5, ChronoUnit.MINUTES));
    }
}
