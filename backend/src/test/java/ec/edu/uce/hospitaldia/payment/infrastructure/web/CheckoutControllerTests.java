package ec.edu.uce.hospitaldia.payment.infrastructure.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import ec.edu.uce.hospitaldia.payment.application.CheckoutNotAllowedException;
import ec.edu.uce.hospitaldia.payment.application.CheckoutSession;
import ec.edu.uce.hospitaldia.payment.application.CreateCheckoutSession;
import ec.edu.uce.hospitaldia.payment.application.PaymentGatewayException;
import ec.edu.uce.hospitaldia.payment.application.PaymentGatewayUnavailableException;
import ec.edu.uce.hospitaldia.payment.application.PaymentHoldExpiredException;
import ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException;
import ec.edu.uce.hospitaldia.shared.security.Role;
import java.time.Instant;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Checks the HTTP contract of the checkout endpoint. The use case is mocked and has its own tests. */
@SpringBootTest(classes = BackendApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CheckoutControllerTests {

    private static final String PATH = "/api/v1/payments/checkout";
    private static final String SUBJECT = "kc-patient-1";
    private static final UUID APPOINTMENT = UUID.randomUUID();
    private static final UUID PAYMENT = UUID.randomUUID();
    private static final String BODY = "{\"appointmentId\": \"" + APPOINTMENT + "\"}";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CreateCheckoutSession createCheckoutSession;

    @Test
    void returnsTheCheckoutOfTheAuthenticatedPatient() throws Exception {
        given(createCheckoutSession.create(APPOINTMENT, SUBJECT)).willReturn(new CheckoutSession(
                PAYMENT, "https://checkout.example/1", Instant.parse("2027-03-01T12:30:00Z")));

        // An amount or a patient sent by the client is ignored.
        checkoutAs(Role.PATIENT, """
                {"appointmentId": "%s", "amountMinor": 1, "currency": "EUR", "patientId": "%s"}
                """.formatted(APPOINTMENT, UUID.randomUUID()))
                .andExpect(status().isCreated())
                .andExpect(content().json("""
                        {"paymentId": "%s", "checkoutUrl": "https://checkout.example/1",
                         "holdExpiresAt": "2027-03-01T12:30:00Z"}
                        """.formatted(PAYMENT), true));

        verify(createCheckoutSession).create(APPOINTMENT, SUBJECT);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "{}", "{not json", "{\"appointmentId\": null}", "{\"appointmentId\": \"not-a-uuid\"}"})
    void anIncompleteOrMalformedBodyReturns400(String body) throws Exception {
        assertCommonError(checkoutAs(Role.PATIENT, body), 400, "MALFORMED_REQUEST");

        verifyNoInteractions(createCheckoutSession);
    }

    @Test
    void withoutTokenReturns401() throws Exception {
        mockMvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(createCheckoutSession);
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"PROFESSIONAL", "ADMIN"})
    void otherRolesAreForbidden(Role role) throws Exception {
        assertCommonError(checkoutAs(role, BODY), 403, "FORBIDDEN");

        verifyNoInteractions(createCheckoutSession);
    }

    static Stream<Arguments> checkoutErrors() {
        return Stream.of(
                Arguments.of(new ResourceNotFoundException("Appointment not found"), 404, "NOT_FOUND"),
                Arguments.of(new CheckoutNotAllowedException(), 409, "CHECKOUT_NOT_ALLOWED"),
                Arguments.of(new PaymentHoldExpiredException(), 422, "PAYMENT_HOLD_EXPIRED"),
                Arguments.of(new PaymentGatewayException(), 502, "PAYMENT_GATEWAY_ERROR"),
                Arguments.of(new PaymentGatewayUnavailableException(), 503, "PAYMENT_GATEWAY_UNAVAILABLE"));
    }

    @ParameterizedTest(name = "{2}")
    @MethodSource("checkoutErrors")
    void checkoutErrorsUseTheCommonBody(RuntimeException error, int status, String code) throws Exception {
        given(createCheckoutSession.create(any(), any())).willThrow(error);

        assertCommonError(checkoutAs(Role.PATIENT, BODY), status, code);
    }

    private ResultActions checkoutAs(Role role, String body) throws Exception {
        return mockMvc.perform(post(PATH)
                .with(jwt()
                        .jwt(token -> token.subject(SUBJECT))
                        .authorities(new SimpleGrantedAuthority(role.authority())))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private static void assertCommonError(ResultActions result, int status, String code) throws Exception {
        result.andExpect(status().is(status))
                .andExpect(jsonPath("$.status").value(status))
                .andExpect(jsonPath("$.code").value(code))
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.path").value(PATH));
    }
}
