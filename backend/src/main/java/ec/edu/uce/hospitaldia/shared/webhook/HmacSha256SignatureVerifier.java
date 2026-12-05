package ec.edu.uce.hospitaldia.shared.webhook;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Objects;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.http.HttpHeaders;

/**
 * Generic HMAC-SHA256 verifier: the signature header must hold the hex-encoded HMAC-SHA256 of the
 * raw request body computed with the shared secret. The comparison runs in constant time.
 */
public class HmacSha256SignatureVerifier implements WebhookSignatureVerifier {

    private static final String ALGORITHM = "HmacSHA256";

    private final SecretKeySpec key;
    private final String headerName;

    public HmacSha256SignatureVerifier(String secret, String headerName) {
        Objects.requireNonNull(secret, "secret must not be null");
        Objects.requireNonNull(headerName, "headerName must not be null");
        if (secret.isBlank() || headerName.isBlank()) {
            throw new IllegalArgumentException("secret and headerName must not be blank");
        }
        this.key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), ALGORITHM);
        this.headerName = headerName;
    }

    @Override
    public boolean isValid(byte[] rawBody, HttpHeaders headers) {
        String signature = headers.getFirst(headerName);
        if (rawBody == null || signature == null || signature.isBlank()) {
            return false;
        }
        byte[] provided;
        try {
            provided = HexFormat.of().parseHex(signature.trim());
        } catch (IllegalArgumentException invalidHex) {
            return false;
        }
        return MessageDigest.isEqual(sign(rawBody), provided);
    }

    /** Computes the HMAC-SHA256 of the payload with this verifier's secret. */
    public byte[] sign(byte[] payload) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(key);
            return mac.doFinal(payload);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA256 is not available", e);
        }
    }
}
