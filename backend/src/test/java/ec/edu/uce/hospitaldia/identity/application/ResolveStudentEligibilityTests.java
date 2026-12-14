package ec.edu.uce.hospitaldia.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.edu.uce.hospitaldia.identity.domain.VerifiedEmail;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ResolveStudentEligibilityTests {

    private static final String ACTIVE = "sofia.student@uce-demo.test";

    private final ActiveStudentRoster roster = email -> Set.of(ACTIVE).contains(email.value());
    private final ResolveStudentEligibility eligibility = new ResolveStudentEligibility(roster);

    @Test
    void emailWithAnActiveRosterEntryIsEligible() {
        assertThat(eligibility.isVerifiedActiveStudent(verified(ACTIVE))).isTrue();
    }

    @Test
    void emailWithoutAnActiveRosterEntryIsNotEligible() {
        assertThat(eligibility.isVerifiedActiveStudent(verified("mateo.employee@uce-demo.test"))).isFalse();
    }

    @Test
    void institutionalDomainAloneIsNotEnough() {
        assertThat(eligibility.isVerifiedActiveStudent(verified("alguien@uce.edu.ec"))).isFalse();
    }

    @Test
    void missingEmailIsRejected() {
        assertThatThrownBy(() -> eligibility.isVerifiedActiveStudent(null))
                .isInstanceOf(NullPointerException.class);
    }

    private static VerifiedEmail verified(String email) {
        return VerifiedEmail.from(email, true).orElseThrow();
    }
}
