package ec.edu.uce.hospitaldia.backend.demo;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Protected demo reset (DP-194): only an ADMIN can call it, and only where the demo flag is on. */
@RestController
@RequestMapping("/api/v1/admin/demo")
public class DemoResetController {

    private final DemoReset demoReset;

    public DemoResetController(DemoReset demoReset) {
        this.demoReset = demoReset;
    }

    @PostMapping("/reset")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reset(@AuthenticationPrincipal Jwt jwt) {
        demoReset.reset(jwt.getSubject());
    }
}