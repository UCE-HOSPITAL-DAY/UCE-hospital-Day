package ec.edu.uce.hospitaldia.shared.webhook;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

class HmacSha256SignatureVerifierTests {

    private static final String HEADER = "X-Test-Signature";
    private static final byte[] BODY = "{\"id\":\"evt_1\",\"type\":\"test.event\"}".getBytes(StandardCharsets.UTF_8);

    private final HmacSha256SignatureVerifier verifier = new HmacSha256SignatureVerifier("test-secret", HEADER);

    @Test
    void correctSignaturePasses() {
        assertThat(verifier.isValid(BODY, headersWith(signatureOf(BODY)))).isTrue();
    }

    @Test
    void wrongSignatureFails() {
        HmacSha256SignatureVerifier otherSecret = new HmacSha256SignatureVerifier("other-secret", HEADER);
        String wrong = HexFormat.of().formatHex(otherSecret.sign(BODY));

        assertThat(verifier.isValid(BODY, headersWith(wrong))).isFalse();
    }

    @Test
    void nonHexSignatureFails() {
        assertThat(verifier.isValid(BODY, headersWith("not-a-hex-signature"))).isFalse();
    }

    @Test
    void missingHeaderFails() {
        assertThat(verifier.isValid(BODY, new HttpHeaders())).isFalse();
    }

    @Test
    void modifiedBodyFails() {
        byte[] modified = "{\"id\":\"evt_1\",\"type\":\"other.event\"}".getBytes(StandardCharsets.UTF_8);

        assertThat(verifier.isValid(modified, headersWith(signatureOf(BODY)))).isFalse();
    }

    private String signatureOf(byte[] body) {
        return HexFormat.of().formatHex(verifier.sign(body));
    }

    private static HttpHeaders headersWith(String signature) {
        HttpHeaders headers = new HttpHeaders();
        headers.set(HEADER, signature);
        return headers;
    }
}
