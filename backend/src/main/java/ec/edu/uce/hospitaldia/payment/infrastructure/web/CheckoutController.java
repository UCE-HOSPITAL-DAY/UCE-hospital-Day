package ec.edu.uce.hospitaldia.payment.infrastructure.web;

import ec.edu.uce.hospitaldia.payment.application.CreateCheckoutSession;
import ec.edu.uce.hospitaldia.shared.web.ApiErrorResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST adapter to pay for a held appointment (DP-232). The patient comes from the validated access
 * token and the price from the booking, never from the body.
 */
@RestController
@RequestMapping("/api/v1/payments")
public class CheckoutController {

    private static final String EXAMPLE = """
            {
              "paymentId": "2f1c7a90-3f0b-4a55-8a53-1d9f5b7c0e21",
              "checkoutUrl": "https://checkout.stripe.com/c/pay/cs_test_example",
              "holdExpiresAt": "2027-03-01T12:30:00Z"
            }""";

    private final CreateCheckoutSession createCheckoutSession;

    public CheckoutController(CreateCheckoutSession createCheckoutSession) {
        this.createCheckoutSession = createCheckoutSession;
    }

    @Operation(
            summary = "Create the checkout of a held appointment",
            description = "Opens a Stripe Sandbox page to pay for a PENDING appointment of the authenticated "
                    + "patient, for the amount saved at booking. Requires the PATIENT role. Requesting it again "
                    + "returns the same checkout. Coming back from the page does not confirm the appointment.")
    @ApiResponse(
            responseCode = "201",
            description = "Checkout created",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = CheckoutResponse.class),
                    examples = @ExampleObject(value = EXAMPLE)))
    @ApiResponse(
            responseCode = "400",
            description = "MALFORMED_REQUEST: the body is missing, incomplete or malformed",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @ApiResponse(
            responseCode = "401",
            description = "Missing or invalid access token. The body is empty; see the WWW-Authenticate header",
            content = @Content)
    @ApiResponse(
            responseCode = "403",
            description = "FORBIDDEN: the user does not have the PATIENT role",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @ApiResponse(
            responseCode = "404",
            description = "NOT_FOUND: the appointment does not exist or belongs to another patient",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @ApiResponse(
            responseCode = "409",
            description = "CHECKOUT_NOT_ALLOWED: the appointment is free, confirmed or cancelled",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @ApiResponse(
            responseCode = "422",
            description = "PAYMENT_HOLD_EXPIRED: the time to pay for the appointment has ended",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @ApiResponse(
            responseCode = "502",
            description = "PAYMENT_GATEWAY_ERROR: Stripe failed; the request can be repeated safely",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @ApiResponse(
            responseCode = "503",
            description = "PAYMENT_GATEWAY_UNAVAILABLE: Stripe is not configured in this environment",
            content = @Content(
                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                    schema = @Schema(implementation = ApiErrorResponse.class)))
    @PostMapping("/checkout")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('PATIENT')")
    public CheckoutResponse createCheckout(
            @AuthenticationPrincipal Jwt jwt, @RequestBody CreateCheckoutRequest request) {
        return CheckoutResponse.of(createCheckoutSession.create(request.appointmentId(), jwt.getSubject()));
    }
}
