package ec.edu.uce.hospitaldia.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import ec.edu.uce.hospitaldia.identity.application.StudentEligibilityQuery;
import ec.edu.uce.hospitaldia.identity.domain.VerifiedEmail;
import ec.edu.uce.hospitaldia.scheduling.application.PatientEmail;
import org.junit.jupiter.api.Test;

class IdentityStudentExemptionBridgeTests {

    private static final String STUDENT = "sofia.student@uce-demo.test";

    private final StudentEligibilityQuery studentEligibility = mock(StudentEligibilityQuery.class);
    private final IdentityStudentExemptionBridge bridge = new IdentityStudentExemptionBridge(studentEligibility);

    @Test
    void verifiedEmailGetsTheAnswerOfIdentity() {
        when(studentEligibility.isVerifiedActiveStudent(VerifiedEmail.from(STUDENT, true).orElseThrow()))
                .thenReturn(true);

        assertThat(bridge.isVerifiedActiveStudent(new PatientEmail(STUDENT, true))).isTrue();
        assertThat(bridge.isVerifiedActiveStudent(new PatientEmail("mateo.employee@uce-demo.test", true)))
                .isFalse();
    }

    @Test
    void unverifiedOrMissingEmailIsNeverExempt() {
        when(studentEligibility.isVerifiedActiveStudent(any())).thenReturn(true);

        assertThat(bridge.isVerifiedActiveStudent(new PatientEmail(STUDENT, false))).isFalse();
        assertThat(bridge.isVerifiedActiveStudent(new PatientEmail(null, true))).isFalse();
        verifyNoInteractions(studentEligibility);
    }
}
