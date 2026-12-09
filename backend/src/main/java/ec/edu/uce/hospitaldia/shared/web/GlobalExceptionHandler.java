package ec.edu.uce.hospitaldia.shared.web;

import ec.edu.uce.hospitaldia.shared.error.BusinessRuleViolationException;
import ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * Turns every exception raised by a REST controller into the common {@link ApiErrorResponse} body,
 * so the web, desktop and mobile clients handle errors in one way.
 *
 * <p>Authentication (401) and authorization (403) errors are left to Spring Security: they are
 * rethrown unchanged so the existing responses, including the {@code WWW-Authenticate} header, stay
 * as they are. Unexpected errors are logged and answered with a generic 500 message that never
 * exposes stack traces or internal details.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    static final String VALIDATION_FAILED = "VALIDATION_FAILED";
    static final String MALFORMED_REQUEST = "MALFORMED_REQUEST";
    static final String NOT_FOUND = "NOT_FOUND";
    static final String INTERNAL_ERROR = "INTERNAL_ERROR";

    private final Clock clock;

    public GlobalExceptionHandler(Clock clock) {
        this.clock = clock;
    }

    /** 400: a request body failed bean validation ({@code @Valid}); lists every invalid field. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiErrorResponse> handleValidation(
            MethodArgumentNotValidException exception, HttpServletRequest request) {
        List<ApiErrorResponse.FieldError> details = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> new ApiErrorResponse.FieldError(
                        error.getField(),
                        error.getDefaultMessage() == null ? "is invalid" : error.getDefaultMessage()))
                .toList();
        return build(HttpStatus.BAD_REQUEST, VALIDATION_FAILED, "The request contains invalid fields.", request, details);
    }

    /** 400: the JSON body could not be read, or a path or query parameter has the wrong type. */
    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    ResponseEntity<ApiErrorResponse> handleMalformedRequest(Exception exception, HttpServletRequest request) {
        return build(
                HttpStatus.BAD_REQUEST,
                MALFORMED_REQUEST,
                "The request body or one of its parameters could not be read.",
                request,
                List.of());
    }

    /** 404: an application service could not find the requested resource. */
    @ExceptionHandler(ResourceNotFoundException.class)
    ResponseEntity<ApiErrorResponse> handleNotFound(ResourceNotFoundException exception, HttpServletRequest request) {
        return build(HttpStatus.NOT_FOUND, NOT_FOUND, exception.getMessage(), request, List.of());
    }

    /** 409: the request is valid but breaks a business rule; the rule's own code is returned. */
    @ExceptionHandler(BusinessRuleViolationException.class)
    ResponseEntity<ApiErrorResponse> handleBusinessRule(
            BusinessRuleViolationException exception, HttpServletRequest request) {
        return build(HttpStatus.CONFLICT, exception.code(), exception.getMessage(), request, List.of());
    }

    /**
     * Everything else. Spring's own web errors (unknown route, wrong HTTP method, unsupported media
     * type...) keep their status; any other exception becomes a generic 500.
     */
    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiErrorResponse> handleOther(Exception exception, HttpServletRequest request)
            throws Exception {
        if (exception instanceof AccessDeniedException || exception instanceof AuthenticationException) {
            // Let Spring Security answer 401/403 exactly as before.
            throw exception;
        }
        if (exception instanceof ErrorResponse errorResponse) {
            HttpStatusCode status = errorResponse.getStatusCode();
            HttpStatus knownStatus = HttpStatus.resolve(status.value());
            String code = knownStatus == null ? "HTTP_" + status.value() : knownStatus.name();
            String message = knownStatus == null ? "The request could not be processed." : knownStatus.getReasonPhrase() + ".";
            return build(status, code, message, request, List.of());
        }
        LOGGER.error("Unexpected error while handling {} {}", request.getMethod(), request.getRequestURI(), exception);
        return build(
                HttpStatus.INTERNAL_SERVER_ERROR,
                INTERNAL_ERROR,
                "An unexpected error occurred. Please try again later.",
                request,
                List.of());
    }

    private ResponseEntity<ApiErrorResponse> build(
            HttpStatusCode status,
            String code,
            String message,
            HttpServletRequest request,
            List<ApiErrorResponse.FieldError> details) {
        ApiErrorResponse body = new ApiErrorResponse(
                status.value(), code, message, clock.instant().toString(), request.getRequestURI(), details);
        return ResponseEntity.status(status).body(body);
    }
}
