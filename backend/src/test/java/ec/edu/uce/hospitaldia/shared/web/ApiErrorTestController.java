package ec.edu.uce.hospitaldia.shared.web;

import ec.edu.uce.hospitaldia.shared.error.BusinessRuleViolationException;
import ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Test-only endpoints that raise each kind of error handled by {@link GlobalExceptionHandler}. */
@RestController
class ApiErrorTestController {

    static final String BASE = "/test/api-error";

    record Payload(String name) {}

    @GetMapping(BASE + "/not-found")
    String notFound() {
        throw new ResourceNotFoundException("Healthcare unit 42 was not found.");
    }

    @GetMapping(BASE + "/conflict")
    String conflict() {
        throw new BusinessRuleViolationException("SLOT_UNAVAILABLE", "The selected slot is no longer available.");
    }

    @GetMapping(BASE + "/unexpected")
    String unexpected() {
        throw new IllegalStateException("database password is secret-value");
    }

    @GetMapping(BASE + "/items/{id}")
    String item(@PathVariable UUID id) {
        return id.toString();
    }

    @PostMapping(BASE + "/echo")
    Payload echo(@RequestBody Payload payload) {
        return payload;
    }
}
