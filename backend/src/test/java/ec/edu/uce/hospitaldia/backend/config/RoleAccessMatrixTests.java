package ec.edu.uce.hospitaldia.backend.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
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
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

/**
 * Role access on the catalog, availability and demo reset endpoints, with real tokens from the
 * Keycloak test realm and the demo dataset in PostgreSQL. Each role reaches only its own endpoints.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "spring.flyway.enabled=true",
            "spring.flyway.locations=classpath:db/migration,classpath:db/demo",
            "demo.reset.enabled=true"
        })
@ActiveProfiles("test")
@Testcontainers
class RoleAccessMatrixTests {

    private static final String KEYCLOAK_IMAGE = "quay.io/keycloak/keycloak:24.0.1";
    private static final String REALM = "uce-day-hospital-test";
    private static final String REALM_FILE = "keycloak/realm-" + REALM + ".json";
    private static final String CLIENT = "hospital-test-client";
    private static final String PASSWORD = "test-password";
    private static final int KEYCLOAK_PORT = 8080;

    // A care unit and a professional of the demo dataset loaded from db/demo.
    private static final String PROFESSIONALS = "/api/v1/units/00000000-0000-4000-8000-000000000101/professionals";
    private static final String AVAILABILITY =
            "/api/v1/professionals/00000000-0000-4000-8000-000000000201/availability";
    private static final String DEMO_RESET = "/api/v1/admin/demo/reset";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:15-alpine");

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
        registry.add("app.security.jwt.issuer-uri", RoleAccessMatrixTests::realmUrl);
        registry.add("app.security.jwt.jwk-set-uri", () -> realmUrl() + "/protocol/openid-connect/certs");
        registry.add("app.security.jwt.audience", () -> "hospital-api");
    }

    static Stream<Arguments> accessMatrix() {
        return Stream.of(
                Arguments.of("patient", HttpMethod.GET, PROFESSIONALS, 200),
                Arguments.of("professional", HttpMethod.GET, PROFESSIONALS, 403),
                Arguments.of("admin", HttpMethod.GET, PROFESSIONALS, 403),
                Arguments.of("no-role-user", HttpMethod.GET, PROFESSIONALS, 403),
                Arguments.of("patient", HttpMethod.GET, AVAILABILITY, 200),
                Arguments.of("professional", HttpMethod.GET, AVAILABILITY, 403),
                Arguments.of("admin", HttpMethod.GET, AVAILABILITY, 403),
                Arguments.of("no-role-user", HttpMethod.GET, AVAILABILITY, 403),
                Arguments.of("patient", HttpMethod.POST, DEMO_RESET, 403),
                Arguments.of("professional", HttpMethod.POST, DEMO_RESET, 403),
                Arguments.of("no-role-user", HttpMethod.POST, DEMO_RESET, 403),
                Arguments.of("admin", HttpMethod.POST, DEMO_RESET, 204));
    }

    static Stream<Arguments> endpoints() {
        return Stream.of(
                Arguments.of(HttpMethod.GET, PROFESSIONALS),
                Arguments.of(HttpMethod.GET, AVAILABILITY),
                Arguments.of(HttpMethod.POST, DEMO_RESET));
    }

    @ParameterizedTest(name = "{0} {1} {2} = {3}")
    @MethodSource("accessMatrix")
    void eachRoleReachesOnlyItsOwnEndpoints(String username, HttpMethod method, String path, int expectedStatus) {
        assertThat(call(method, path, tokenFor(username))).isEqualTo(expectedStatus);
    }

    @ParameterizedTest(name = "no token {0} {1} = 401")
    @MethodSource("endpoints")
    void anonymousCallersAreUnauthorized(HttpMethod method, String path) {
        assertThat(call(method, path, null)).isEqualTo(401);
    }

    private int call(HttpMethod method, String path, String token) {
        return RestClient.create()
                .method(method)
                .uri("http://localhost:" + port + path)
                .headers(headers -> {
                    if (token != null) {
                        headers.setBearerAuth(token);
                    }
                })
                .exchange((request, response) -> response.getStatusCode().value());
    }

    /** Requests a real access token from the test realm with the password grant, cached per user. */
    private static String tokenFor(String username) {
        return TOKENS.computeIfAbsent(username, key -> {
            MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
            form.add("grant_type", "password");
            form.add("client_id", CLIENT);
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
