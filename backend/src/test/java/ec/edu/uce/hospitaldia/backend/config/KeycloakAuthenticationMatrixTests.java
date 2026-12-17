package ec.edu.uce.hospitaldia.backend.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.MountableFile;

/**
 * Authentication and role matrix against a dedicated Keycloak test realm (DP-39).
 *
 * <p>Keycloak runs in a container with the same image as {@code infra}, importing the fictitious
 * realm {@code uce-day-hospital-test}. Real access tokens are obtained with the password grant and
 * sent over HTTP to the backend, which validates them exactly as in production: signature from the
 * realm's JWK set, issuer, audience and realm role mapping.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Testcontainers
class KeycloakAuthenticationMatrixTests {

    private static final String KEYCLOAK_IMAGE = "quay.io/keycloak/keycloak:24.0.1";
    private static final String REALM = "uce-day-hospital-test";
    private static final String REALM_FILE = "keycloak/realm-" + REALM + ".json";
    private static final String TEST_CLIENT = "hospital-test-client";
    private static final String FOREIGN_CLIENT = "foreign-test-client";
    private static final String PASSWORD = "test-password";
    private static final int KEYCLOAK_PORT = 8080;

    @Container
    static final GenericContainer<?> keycloak = new GenericContainer<>(KEYCLOAK_IMAGE)
            .withExposedPorts(KEYCLOAK_PORT)
            .withCopyFileToContainer(
                    MountableFile.forClasspathResource(REALM_FILE),
                    "/opt/keycloak/data/import/realm-" + REALM + ".json")
            .withCommand("start-dev", "--import-realm")
            .waitingFor(Wait.forHttp("/realms/" + REALM + "/.well-known/openid-configuration")
                    .forPort(KEYCLOAK_PORT)
                    .forStatusCode(200)
                    .withStartupTimeout(Duration.ofMinutes(3)));

    private static final Map<String, String> TOKENS = new ConcurrentHashMap<>();

    @LocalServerPort
    private int port;

    /** The issuer must match the {@code iss} claim exactly, so tokens are requested from this same URL. */
    private static String realmUrl() {
        return "http://" + keycloak.getHost() + ":" + keycloak.getMappedPort(KEYCLOAK_PORT) + "/realms/" + REALM;
    }

    @DynamicPropertySource
    static void keycloakProperties(DynamicPropertyRegistry registry) {
        registry.add("app.security.jwt.issuer-uri", KeycloakAuthenticationMatrixTests::realmUrl);
        registry.add("app.security.jwt.jwk-set-uri", () -> realmUrl() + "/protocol/openid-connect/certs");
        registry.add("app.security.jwt.audience", () -> "hospital-api");
    }

    static Stream<Arguments> roleMatrix() {
        Map<String, String> endpointOfUser = Map.of(
                "patient", "patient",
                "professional", "professional",
                "admin", "admin");
        Stream<Arguments> businessUsers = endpointOfUser.entrySet().stream()
                .flatMap(user -> Stream.of("patient", "professional", "admin")
                        .map(endpoint -> Arguments.of(
                                user.getKey(), endpoint, endpoint.equals(user.getValue()) ? 200 : 403)));
        Stream<Arguments> userWithoutBusinessRoles = Stream.of("patient", "professional", "admin")
                .map(endpoint -> Arguments.of("no-role-user", endpoint, 403));
        return Stream.concat(businessUsers, userWithoutBusinessRoles);
    }

    @ParameterizedTest(name = "{0} -> /{1} = {2}")
    @MethodSource("roleMatrix")
    void roleMatrix(String username, String endpoint, int expectedStatus) {
        int status = get(endpoint, tokenFor(TEST_CLIENT, username));

        assertThat(status).isEqualTo(expectedStatus);
    }

    @ParameterizedTest(name = "no token -> /{0} = 401")
    @ValueSource(strings = {"patient", "professional", "admin"})
    void missingTokenIsUnauthorized(String endpoint) {
        assertThat(get(endpoint, null)).isEqualTo(401);
    }

    @Test
    void tamperedTokenIsUnauthorized() {
        String token = tokenFor(TEST_CLIENT, "patient");
        String[] parts = token.split("\\.");
        String payload = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
        assertThat(payload).contains("\"PATIENT\"");
        String escalated = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(payload.replace("\"PATIENT\"", "\"ADMIN\"").getBytes(StandardCharsets.UTF_8));
        String tampered = parts[0] + "." + escalated + "." + parts[2];

        assertThat(get("admin", tampered)).isEqualTo(401);
        assertThat(get("patient", tampered)).isEqualTo(401);
    }

    @Test
    void tokenWithoutHospitalApiAudienceIsUnauthorized() {
        String foreignToken = tokenFor(FOREIGN_CLIENT, "admin");

        assertThat(get("admin", foreignToken)).isEqualTo(401);
    }

    @Test
    void healthIsPublic() {
        int status = RestClient.create()
                .get()
                .uri(backendUrl("/health"))
                .exchange((request, response) -> response.getStatusCode().value());

        assertThat(status).isEqualTo(200);
    }

    private int get(String endpoint, String token) {
        return RestClient.create()
                .get()
                .uri(backendUrl(RoleMatrixTestController.BASE_PATH + endpoint))
                .headers(headers -> {
                    if (token != null) {
                        headers.setBearerAuth(token);
                    }
                })
                .exchange((request, response) -> response.getStatusCode().value());
    }

    private String backendUrl(String path) {
        return "http://localhost:" + port + path;
    }

    /** Requests a real access token from the test realm with the password grant, cached per client and user. */
    private static String tokenFor(String clientId, String username) {
        return TOKENS.computeIfAbsent(clientId + "/" + username, key -> {
            MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
            form.add("grant_type", "password");
            form.add("client_id", clientId);
            form.add("username", username);
            form.add("password", PASSWORD);
            form.add("scope", "openid");

            Map<?, ?> response = RestClient.create()
                    .post()
                    .uri(realmUrl() + "/protocol/openid-connect/token")
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .header(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                    .body(form)
                    .retrieve()
                    .body(Map.class);
            assertThat(response.get("access_token")).isInstanceOf(String.class);
            return (String) response.get("access_token");
        });
    }
}
