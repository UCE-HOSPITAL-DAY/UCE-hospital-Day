package ec.edu.uce.hospitaldia.backend.integration;

import ec.edu.uce.hospitaldia.identity.application.StudentEligibilityQuery;
import ec.edu.uce.hospitaldia.identity.domain.VerifiedEmail;
import ec.edu.uce.hospitaldia.scheduling.application.PatientEmail;
import ec.edu.uce.hospitaldia.scheduling.application.StudentExemptionQuery;
import org.springframework.stereotype.Component;

/**
 * Connects Scheduling to the public Identity eligibility query (DP-140) without either bounded
 * context depending on the other, as HexagonalArchitectureTest requires. A missing or unverified
 * email is never exempt and does not reach Identity.
 */
@Component
class IdentityStudentExemptionBridge implements StudentExemptionQuery {

    private final StudentEligibilityQuery studentEligibility;

    IdentityStudentExemptionBridge(StudentEligibilityQuery studentEligibility) {
        this.studentEligibility = studentEligibility;
    }

    @Override
    public boolean isVerifiedActiveStudent(PatientEmail email) {
        return VerifiedEmail.from(email.address(), email.verified())
                .map(studentEligibility::isVerifiedActiveStudent)
                .orElse(false);
    }
}
