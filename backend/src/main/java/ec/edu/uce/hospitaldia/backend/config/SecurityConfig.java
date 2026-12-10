package ec.edu.uce.hospitaldia.backend.config;

import static org.springframework.security.config.Customizer.withDefaults;

import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Configures the API as an OAuth2 resource server that accepts Keycloak access tokens (DP-188).
 *
 * <p>Every request except the Actuator health endpoints, the OpenAPI documentation routes and the inbound webhooks under
 * {@code /api/v1/webhooks/**} (verified by provider signature, DP-287) needs a bearer token. The catalog
 * listing {@code GET /api/v1/units} (DP-104) is also public. A
 * token is accepted only when its signature matches a key from the realm's JWK set and its
 * expiration, not-before, issuer and audience claims are valid. Missing or invalid tokens get
 * {@code 401 Unauthorized} with a {@code WWW-Authenticate} header.
 *
 * <p>The issuer and the JWK set URI are configured separately: in AWS the keys are fetched over
 * the internal network, while the tokens carry the public HTTPS issuer. The keys are downloaded
 * lazily on the first token, so the application starts even if Keycloak is not running.
 *
 * <p>Keycloak realm roles are mapped to {@code ROLE_*} authorities by
 * {@link KeycloakRealmRoleConverter}, and method security is enabled so endpoints declare the
 * required role with {@code @PreAuthorize} (DP-189). An authenticated user without that role gets
 * {@code 403 Forbidden}.
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    // Webhook routes carry no JWT: each request is authenticated by its provider signature (DP-287).
    // The OpenAPI spec and Swagger UI are public in dev; they are disabled in prod (DP-180).
    private static final String[] PUBLIC_PATHS = {
        "/health", "/health/**", "/api/v1/webhooks/**",
        "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html"
    };

    // Read-only catalog listing that visitors can browse before signing in (DP-104).
    private static final String[] PUBLIC_GET_PATHS = {"/api/v1/units"};

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http.cors(withDefaults())
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers(PUBLIC_PATHS).permitAll()
                        .requestMatchers(HttpMethod.GET, PUBLIC_GET_PATHS).permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(resourceServer -> resourceServer.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter())));
        return http.build();
    }

    /** Builds authentication tokens whose authorities come from the Keycloak realm roles. */
    static JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(new KeycloakRealmRoleConverter());
        return converter;
    }

    @Bean
    JwtDecoder jwtDecoder(
            @Value("${app.security.jwt.issuer-uri}") String issuerUri,
            @Value("${app.security.jwt.jwk-set-uri}") String jwkSetUri,
            @Value("${app.security.jwt.audience}") String audience) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(jwkSetUri).build();
        decoder.setJwtValidator(jwtValidator(issuerUri, audience));
        return decoder;
    }

    /**
     * Builds the claim validator: the default validators with issuer (expiration, not-before and
     * issuer) plus a check that the {@code aud} claim contains the expected audience.
     */
    static OAuth2TokenValidator<Jwt> jwtValidator(String issuerUri, String audience) {
        return new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(issuerUri), audienceValidator(audience));
    }

    private static OAuth2TokenValidator<Jwt> audienceValidator(String audience) {
        OAuth2Error error = new OAuth2Error(
                OAuth2ErrorCodes.INVALID_TOKEN, "The token audience must include " + audience, null);
        return jwt -> {
            List<String> tokenAudience = jwt.getAudience();
            return tokenAudience != null && tokenAudience.contains(audience)
                    ? OAuth2TokenValidatorResult.success()
                    : OAuth2TokenValidatorResult.failure(error);
        };
    }
}
