package ec.edu.uce.hospitaldia.catalog.domain;

import java.util.Objects;

/** Validation shared by the Catalog domain records. */
final class RequiredText {

    private RequiredText() {
    }

    /** Returns {@code value} when it has visible characters; fails with a message naming the field. */
    static String of(String value, String field) {
        Objects.requireNonNull(value, field + " must not be null");
        if (value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        return value;
    }
}
