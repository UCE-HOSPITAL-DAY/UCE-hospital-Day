package ec.edu.uce.hospitaldia.shared.web;

import java.util.List;

/**
 * The single error body returned by every REST endpoint. It mirrors the shared frontend model
 * {@code ApiError} in {@code packages/shared/src/models/api-error.ts}.
 *
 * @param status HTTP status code, repeated in the body for clients that only read JSON
 * @param code machine-readable error code, such as {@code VALIDATION_FAILED} or {@code NOT_FOUND}
 * @param message human-readable explanation that never includes stack traces or internal details
 * @param timestamp ISO-8601 instant in UTC when the error was produced
 * @param path request path that produced the error
 * @param details field-level problems; empty when the error is not about specific fields
 */
public record ApiErrorResponse(
        int status, String code, String message, String timestamp, String path, List<FieldError> details) {

    public ApiErrorResponse {
        details = details == null ? List.of() : List.copyOf(details);
    }

    /** One invalid field of the request, mirroring {@code ApiFieldError} in the frontend. */
    public record FieldError(String field, String message) {}
}
