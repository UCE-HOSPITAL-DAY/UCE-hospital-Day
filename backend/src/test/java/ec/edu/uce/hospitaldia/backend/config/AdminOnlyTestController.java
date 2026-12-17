package ec.edu.uce.hospitaldia.backend.config;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Test-only endpoint that requires the ADMIN role, used to verify method security. */
@RestController
class AdminOnlyTestController {

    static final String PATH = "/test/role-based-authorization/admin-only";

    @GetMapping(PATH)
    @PreAuthorize("hasRole('ADMIN')")
    String adminOnly() {
        return "ok";
    }
}
