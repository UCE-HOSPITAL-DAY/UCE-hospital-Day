package ec.edu.uce.hospitaldia.shared.web;

import ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** Test-only endpoints that raise the errors handled by GlobalExceptionHandler. */
@RestController
class ApiErrorTestController {

    static final String BASE = "/test/api-error";

    @GetMapping(BASE + "/not-found")
    String notFound() {
        throw new ResourceNotFoundException("Healthcare unit 42 was not found.");
    }

    @GetMapping(BASE + "/unexpected")
    String unexpected() {
        throw new IllegalStateException("database password is secret-value");
    }

    @GetMapping(BASE + "/items/{id}")
    String item(@PathVariable UUID id) {
        return id.toString();
    }
    @GetMapping(BASE + "/admin-only")
    @PreAuthorize("hasRole('ADMIN')")
    String adminOnly() {
        return "ok";
    }
}