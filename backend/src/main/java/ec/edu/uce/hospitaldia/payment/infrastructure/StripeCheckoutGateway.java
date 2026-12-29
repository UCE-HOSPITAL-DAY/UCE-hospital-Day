package ec.edu.uce.hospitaldia.payment.infrastructure;

import com.stripe.StripeClient;
import com.stripe.exception.StripeException;
import com.stripe.model.checkout.Session;
import com.stripe.net.RequestOptions;
import com.stripe.param.checkout.SessionCreateParams;
import com.stripe.param.checkout.SessionCreateParams.LineItem;
import com.stripe.param.checkout.SessionCreateParams.LineItem.PriceData;
import com.stripe.param.checkout.SessionCreateParams.LineItem.PriceData.ProductData;
import ec.edu.uce.hospitaldia.payment.application.CheckoutGateway;
import ec.edu.uce.hospitaldia.payment.application.PaymentGatewayException;
import ec.edu.uce.hospitaldia.payment.application.PaymentGatewayUnavailableException;
import ec.edu.uce.hospitaldia.payment.application.PendingPayment;
import java.util.Locale;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Anti-corruption layer for Stripe Checkout in Sandbox mode (DP-232). It is the only class that knows
 * the Stripe SDK. Without a secret key the application still starts and only the checkout fails.
 *
 * <p>The idempotency key is the payment id: Stripe answers a repeated request with the first session
 * as long as every parameter is the same, so nothing that changes between calls may be sent.
 * {@code expires_at} is left out for that reason too; Stripe uses its default of 24 hours.
 */
@Component
class StripeCheckoutGateway implements CheckoutGateway {

    private static final Logger LOGGER = LoggerFactory.getLogger(StripeCheckoutGateway.class);
    private static final int CONNECT_TIMEOUT_MILLIS = 5_000;
    private static final int READ_TIMEOUT_MILLIS = 10_000;
    private static final int MAX_NETWORK_RETRIES = 2;
    /** Shown to the patient on the Stripe page. */
    private static final String PRODUCT_NAME = "Cita médica - Hospital del Día UCE";

    private final Optional<StripeClient> stripe;
    private final String successUrl;
    private final String cancelUrl;

    @Autowired
    StripeCheckoutGateway(
            @Value("${stripe.secret-key}") String secretKey,
            @Value("${payment.checkout.success-url}") String successUrl,
            @Value("${payment.checkout.cancel-url}") String cancelUrl) {
        this(secretKey.isBlank() ? Optional.empty() : Optional.of(client(secretKey.strip())), successUrl, cancelUrl);
    }

    StripeCheckoutGateway(Optional<StripeClient> stripe, String successUrl, String cancelUrl) {
        this.stripe = stripe;
        this.successUrl = successUrl;
        this.cancelUrl = cancelUrl;
    }

    private static StripeClient client(String secretKey) {
        return StripeClient.builder()
                .setApiKey(secretKey)
                .setConnectTimeout(CONNECT_TIMEOUT_MILLIS)
                .setReadTimeout(READ_TIMEOUT_MILLIS)
                .setMaxNetworkRetries(MAX_NETWORK_RETRIES)
                .build();
    }

    @Override
    public GatewaySession openSession(PendingPayment payment) {
        StripeClient client = stripe.orElseThrow(PaymentGatewayUnavailableException::new);
        RequestOptions options = RequestOptions.builder()
                .setIdempotencyKey("checkout-" + payment.id())
                .build();
        try {
            Session session = client.v1().checkout().sessions().create(sessionParams(payment), options);
            return new GatewaySession(session.getId(), session.getUrl());
        } catch (StripeException failure) {
            // The message is not logged: for a wrong key, Stripe includes part of the key in it.
            LOGGER.error("Stripe could not open the checkout of payment {}: {}, status {}, code {}, request {}",
                    payment.id(), failure.getClass().getSimpleName(), failure.getStatusCode(), failure.getCode(),
                    failure.getRequestId());
            throw new PaymentGatewayException();
        }
    }

    /** Sends the price and our own identifiers only; no personal data of the patient. */
    private SessionCreateParams sessionParams(PendingPayment payment) {
        return SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.PAYMENT)
                .setLocale(SessionCreateParams.Locale.ES)
                .setSuccessUrl(successUrl)
                .setCancelUrl(cancelUrl)
                .setClientReferenceId(payment.appointmentId().toString())
                .putMetadata("appointmentId", payment.appointmentId().toString())
                .putMetadata("paymentId", payment.id().toString())
                .addLineItem(LineItem.builder()
                        .setQuantity(1L)
                        .setPriceData(PriceData.builder()
                                .setCurrency(payment.currency().toLowerCase(Locale.ROOT))
                                .setUnitAmount(payment.amountMinor())
                                .setProductData(ProductData.builder().setName(PRODUCT_NAME).build())
                                .build())
                        .build())
                .build();
    }
}
