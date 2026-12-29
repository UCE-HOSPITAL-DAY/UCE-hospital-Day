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
            throw new InvalidCatalogDataException(field + " must not be blank");
        }
        return value;
    }

    /**
     * Returns {@code value} when it fits in its column and PostgreSQL can store it. The length is
     * counted in characters, as {@code VARCHAR} does.
     */
    static String atMost(int maxLength, String value, String field) {
        if (value.codePointCount(0, value.length()) > maxLength) {
            throw new InvalidCatalogDataException(field + " must have at most " + maxLength + " characters");
        }
        if (value.indexOf('\0') >= 0) {
            throw new InvalidCatalogDataException(field + " contains a character that is not allowed");
        }
        return value;
    }
}
