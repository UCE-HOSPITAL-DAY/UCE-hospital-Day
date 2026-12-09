package ec.edu.uce.hospitaldia.shared.error;

import java.util.Objects;

/**
 * Thrown when a request is valid but breaks a business rule, for example booking a slot that is
 * already taken. The web layer turns it into a 409 response whose {@code code} is the given
 * machine-readable code (such as {@code SLOT_UNAVAILABLE}), so clients can react to each case.
 */
public class BusinessRuleViolationException extends RuntimeException {

    private final String code;

    public BusinessRuleViolationException(String code, String message) {
        super(message);
        this.code = Objects.requireNonNull(code, "code");
    }

    public String code() {
        return code;
    }
}
