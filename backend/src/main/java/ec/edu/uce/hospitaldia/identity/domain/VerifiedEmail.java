package ec.edu.uce.hospitaldia.identity.domain;

import java.util.Locale;
import java.util.Optional;

/**
 * An email address that the identity provider has confirmed the user owns.
 *
 * <p>{@link #from} is the only way to get one and it refuses unverified addresses, so code that
 * receives a {@code VerifiedEmail} never has to check verification again. The address is trimmed
 * and lower-cased so that roster comparisons do not depend on how the user typed it.
 */
public final class VerifiedEmail {

    private final String value;

    private VerifiedEmail(String value) {
        this.value = value;
    }

    /** Returns the verified email, or empty when the address is missing, blank or not verified. */
    public static Optional<VerifiedEmail> from(String email, boolean verified) {
        if (!verified || email == null || email.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(new VerifiedEmail(email.strip().toLowerCase(Locale.ROOT)));
    }

    public String value() {
        return value;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof VerifiedEmail that && value.equals(that.value);
    }

    @Override
    public int hashCode() {
        return value.hashCode();
    }
}
