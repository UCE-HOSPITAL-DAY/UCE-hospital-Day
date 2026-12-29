package ec.edu.uce.hospitaldia.payment.infrastructure.web;

import ec.edu.uce.hospitaldia.payment.application.PaymentGatewayUnavailableException;
import ec.edu.uce.hospitaldia.payment.application.ProcessPaymentWebhook;
import ec.edu.uce.hospitaldia.shared.web.ApiErrorResponse;
import ec.edu.uce.hospitaldia.shared.webhook.WebhookEvent;
import ec.edu.uce.hospitaldia.shared.webhook.WebhookProvider;
import ec.edu.uce.hospitaldia.shared.webhook.WebhookReceiver;
import ec.edu.uce.hospitaldia.shared.webhook.WebhookResponses;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Receives the Stripe events (DP-235). The route has no access token: the signature authenticates
 * each request. Without a signing secret the application still starts and only this endpoint answers
 * 503, so that Stripe sends the event again later.
 */
@RestController
@RequestMapping("/api/v1/webhooks")
public class StripeWebhookController {

    private static final String PROVIDER_NAME = "stripe";
    private static final JsonMapper JSON = JsonMapper.shared();

    private final Optional<WebhookProvider> stripe;
    private final WebhookReceiver receiver;
    private final ProcessPaymentWebhook processPaymentWebhook;

    public StripeWebhookController(
            @Value("${stripe.webhook-secret}") String webhookSecret,
            WebhookReceiver receiver,
            ProcessPaymentWebhook processPaymentWebhook) {
        this.stripe = webhookSecret.isBlank()
                ? Optional.empty()
                : Optional.of(new WebhookProvider(
                        PROVIDER_NAME,
                        new StripeSignatureVerifier(webhookSecret.strip()),
                        StripeWebhookController::parse));
        this.receiver = receiver;
        this.processPaymentWebhook = processPaymentWebhook;
    }

    @Operation(
            summary = "Receive a Stripe event",
            description = "Called by Stripe, not by the clients. It needs no access token: the Stripe-Signature "
                    + "header is checked against the raw body and must be at most 300 seconds old. Each event is "
                    + "processed once.",
            parameters = @Parameter(
                    name = StripeSignatureVerifier.SIGNATURE_HEADER,
                    in = ParameterIn.HEADER,
                    required = true,
                    description = "Timestamp and signature sent by Stripe",
                    schema = @Schema(type = "string")),
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    required = true,
                    description = "Stripe event. Only id and type are read",
                    content = @Content(
                            mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(type = "object"),
                            examples = @ExampleObject(
                                    value = "{\"id\": \"evt_example\", \"type\": \"checkout.session.completed\"}"))))
    @SecurityRequirements
    @ApiResponse(
            responseCode = "200",
            description = "The event was recorded now or had already been recorded",
            content = @Content)
    @ApiResponse(
            responseCode = "400",
            description = "The signature is missing, wrong or too old (empty body), or MALFORMED_REQUEST: the signed "
                    + "body is not a Stripe event",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @ApiResponse(
            responseCode = "503",
            description = "PAYMENT_GATEWAY_UNAVAILABLE: the signing secret is not configured in this environment",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @PostMapping("/stripe")
    public ResponseEntity<Void> receive(
            @RequestBody(required = false) byte[] rawBody,
            @Parameter(hidden = true) @RequestHeader HttpHeaders headers) {
        WebhookProvider provider = stripe.orElseThrow(PaymentGatewayUnavailableException::new);
        return WebhookResponses.toResponse(
                receiver.receive(provider, rawBody, headers, processPaymentWebhook::process));
    }

    private static WebhookEvent parse(byte[] rawBody) {
        JsonNode event;
        try {
            event = JSON.readTree(rawBody);
        } catch (JacksonException notJson) {
            // The cause is left out because its message can quote the body.
            throw new InvalidStripeEventException();
        }
        return new WebhookEvent(requiredText(event, "id"), requiredText(event, "type"), rawBody);
    }

    private static String requiredText(JsonNode event, String field) {
        JsonNode value = event.path(field);
        if (!value.isString() || value.stringValue().isBlank()) {
            throw new InvalidStripeEventException();
        }
        return value.stringValue();
    }
}
