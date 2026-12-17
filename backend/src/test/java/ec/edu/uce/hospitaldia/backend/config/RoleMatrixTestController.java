package ec.edu.uce.hospitaldia.backend.config;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Test-only endpoints, one per business role, used by the authentication and role matrix. */
@RestController
class RoleMatrixTestController {

    static final String BASE_PATH = "/test/auth-matrix/";

    @GetMapping(BASE_PATH + "patient")
    @PreAuthorize("hasRole('PATIENT')")
    String patientOnly() {
        return "patient";
    }

    @GetMapping(BASE_PATH + "professional")
    @PreAuthorize("hasRole('PROFESSIONAL')")
    String professionalOnly() {
        return "professional";
    }

    @GetMapping(BASE_PATH + "admin")
    @PreAuthorize("hasRole('ADMIN')")
    String adminOnly() {
        return "admin";
    }
}
