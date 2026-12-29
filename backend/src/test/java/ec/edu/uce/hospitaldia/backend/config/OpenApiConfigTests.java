package ec.edu.uce.hospitaldia.backend.config;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasItems;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** Generates the OpenAPI specification and saves it as target/openapi.json, published by CI (DP-180). */
@SpringBootTest(
        classes = BackendApplication.class,
        // Test-only controllers are left out of the published specification.
        properties = "springdoc.paths-to-exclude=/test/**,/api/v1/webhooks/test-provider")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OpenApiConfigTests {

    private static final String BOOKING = "$.paths['/api/v1/appointments'].post";
    private static final String CHECKOUT = "$.paths['/api/v1/payments/checkout'].post";
    private static final String CANCELLATION = "$.paths['/api/v1/appointments/{appointmentId}/cancel'].patch";
    private static final String STRIPE_WEBHOOK = "$.paths['/api/v1/webhooks/stripe'].post";

    private static final String ADMIN_UNITS = "$.paths['/api/v1/admin/units']";
    private static final String ADMIN_UNIT = "$.paths['/api/v1/admin/units/{careUnitId}']";
    private static final String ERROR_SCHEMA = ".content['application/json'].schema['$ref']";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void publishesTheSpecificationWithoutAToken() throws Exception {
        String specification = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("UCE Day Hospital API"))
                .andExpect(jsonPath("$.paths['/api/v1/auth/me']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/professionals/{professionalId}/availability']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/appointments/me'].get.parameters[*].name",
                        containsInAnyOrder("page", "size")))
                .andExpect(jsonPath("$.paths['/api/v1/appointments/{appointmentId}'].get").exists())
                .andExpect(jsonPath(BOOKING + ".requestBody.content['application/json'].schema['$ref']")
                        .value("#/components/schemas/BookAppointmentRequest"))
                .andExpect(jsonPath(BOOKING + ".responses.keys()", containsInAnyOrder(
                        "201", "400", "401", "403", "404", "409", "422", "500")))
                .andExpect(jsonPath(BOOKING + ".responses['201'].content['application/json'].examples.keys()",
                        containsInAnyOrder("FREE_STUDENT", "SANDBOX_PAYMENT_REQUIRED")))
                .andExpect(jsonPath(BOOKING + ".responses['422'].content['application/json'].schema['$ref']")
                        .value("#/components/schemas/ApiErrorResponse"))
                .andExpect(jsonPath(CANCELLATION + ".responses.keys()", hasItems(
                        "204", "401", "403", "404", "409", "422")))
                .andExpect(jsonPath(CANCELLATION + ".responses['409'].content['application/json'].schema['$ref']")
                        .value("#/components/schemas/ApiErrorResponse"))
                .andExpect(jsonPath(CHECKOUT + ".requestBody.content['application/json'].schema['$ref']")
                        .value("#/components/schemas/CreateCheckoutRequest"))
                .andExpect(jsonPath(CHECKOUT + ".responses.keys()", containsInAnyOrder(
                        "201", "400", "401", "403", "404", "409", "422", "500", "502", "503")))
                .andExpect(jsonPath(ADMIN_UNITS + ".get.parameters[*].name", containsInAnyOrder("page", "size")))
                .andExpect(jsonPath(ADMIN_UNITS + ".get.responses.keys()", hasItems("200", "400", "401", "403")))
                .andExpect(jsonPath(ADMIN_UNITS + ".get.responses['400']" + ERROR_SCHEMA)
                        .value("#/components/schemas/ApiErrorResponse"))
                .andExpect(jsonPath(ADMIN_UNITS + ".post.responses.keys()",
                        hasItems("201", "400", "401", "403", "409")))
                .andExpect(jsonPath(ADMIN_UNITS + ".post.responses['409']" + ERROR_SCHEMA)
                        .value("#/components/schemas/ApiErrorResponse"))
                .andExpect(jsonPath(ADMIN_UNIT + ".get.responses.keys()",
                        hasItems("200", "400", "401", "403", "404")))
                .andExpect(jsonPath(ADMIN_UNIT + ".get.responses['404']" + ERROR_SCHEMA)
                        .value("#/components/schemas/ApiErrorResponse"))
                .andExpect(jsonPath(ADMIN_UNIT + ".patch.responses.keys()",
                        hasItems("200", "400", "401", "403", "404", "409")))
                .andExpect(jsonPath(ADMIN_UNIT + ".patch.responses['409']" + ERROR_SCHEMA)
                        .value("#/components/schemas/ApiErrorResponse"))
                .andExpect(jsonPath("$.components.schemas.UpdateCareUnitRequest.properties.name.type").value("string"))
                .andExpect(jsonPath("$.components.schemas.UpdateCareUnitRequest.properties.name.maxLength").value(150))
                .andExpect(jsonPath("$.components.schemas.UpdateCareUnitRequest.properties.tariff.description")
                        .isNotEmpty())
                .andExpect(jsonPath("$.components.schemas.TariffRequest.properties.amountMinor.type").value("integer"))
                // An empty list overrides the global bearer token: Stripe signs the request instead.
                .andExpect(jsonPath(STRIPE_WEBHOOK + ".security").isEmpty())
                .andExpect(jsonPath(STRIPE_WEBHOOK + ".parameters[*].name", contains("Stripe-Signature")))
                .andExpect(jsonPath(STRIPE_WEBHOOK + ".responses.keys()", hasItems("200", "400", "503")))
                .andExpect(jsonPath("$.paths['/api/v1/auth/me'].get.responses['422']").doesNotExist())
                .andExpect(jsonPath("$.components.schemas.ApiErrorResponse").exists())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
                .andReturn().getResponse().getContentAsString();
        Files.writeString(Path.of("target", "openapi.json"), specification);
    }
}
