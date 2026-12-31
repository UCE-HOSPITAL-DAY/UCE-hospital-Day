package ec.edu.uce.hospitaldia.payment.infrastructure;

import com.stripe.StripeClient;
import com.stripe.exception.StripeException;
import com.stripe.model.Refund;
import com.stripe.model.checkout.Session;
import com.stripe.net.RequestOptions;
import com.stripe.param.RefundCreateParams;
import ec.edu.uce.hospitaldia.payment.application.RefundGateway;
import ec.edu.uce.hospitaldia.payment.application.RefundablePayment;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Stripe Refunds in Sandbox mode (DP-356). It reads the payment intent of the checkout that charged the
 * payment and refunds the whole amount with one idempotency key per payment, so a retry never refunds
 * twice. Without a secret key every refund stays waiting.
 */
@Component
class StripeRefundGateway implements RefundGateway {

    private static final Logger LOGGER = LoggerFactory.getLogger(StripeRefundGateway.class);
    private static final int CONNECT_TIMEOUT_MILLIS = 5_000;
    private static final int READ_TIMEOUT_MILLIS = 10_000;
    private static final int MAX_NETWORK_RETRIES = 2;
    /** Refund statuses that mean Stripe accepted the refund. */
    private static final Set<String> ACCEPTED = Set.of("succeeded", "pending");

    private final Optional<StripeClient> stripe;

    @Autowired
    StripeRefundGateway(@Value("${stripe.secret-key}") String secretKey) {
        this(secretKey.isBlank() ? Optional.empty() : Optional.of(client(secretKey.strip())));
    }

    StripeRefundGateway(Optional<StripeClient> stripe) {
        this.stripe = stripe;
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
    public boolean refund(RefundablePayment payment) {
        if (stripe.isEmpty()) {
            LOGGER.warn("Stripe is not configured; the refund of payment {} stays waiting", payment.id());
            return false;
        }
        if (payment.checkoutSessionId() == null) {
            LOGGER.warn("Payment {} has no Stripe checkout to refund; review it", payment.id());
            return false;
        }
        try {
            Session session = stripe.get().v1().checkout().sessions().retrieve(payment.checkoutSessionId());
            RequestOptions options = RequestOptions.builder()
                    .setIdempotencyKey("refund-" + payment.id())
                    .build();
            Refund refund = stripe.get().v1().refunds().create(
                    RefundCreateParams.builder().setPaymentIntent(session.getPaymentIntent()).build(), options);
            if (ACCEPTED.contains(refund.getStatus())) {
                return true;
            }
            LOGGER.warn("Stripe did not accept the refund of payment {}: status {}", payment.id(), refund.getStatus());
            return false;
        } catch (StripeException failure) {
            // The message is not logged: for a wrong key, Stripe includes part of the key in it.
            LOGGER.error("Stripe could not refund payment {}: {}, status {}, code {}, request {}",
                    payment.id(), failure.getClass().getSimpleName(), failure.getStatusCode(), failure.getCode(),
                    failure.getRequestId());
            return false;
        }
    }
}
