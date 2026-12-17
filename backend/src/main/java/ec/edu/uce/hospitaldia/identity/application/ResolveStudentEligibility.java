package ec.edu.uce.hospitaldia.identity.application;

import ec.edu.uce.hospitaldia.identity.domain.VerifiedEmail;
import java.util.Objects;
import org.springframework.stereotype.Service;

/**
 * Decides student eligibility from the approved roster alone (BR-33).
 *
 * <p>Only a verified email can be asked about, so an unverified or missing email never reaches the
 * roster. Roles, token claims and the email domain take no part in the decision.
 */
@Service
public class ResolveStudentEligibility implements StudentEligibilityQuery {

    private final ActiveStudentRoster roster;

    public ResolveStudentEligibility(ActiveStudentRoster roster) {
        this.roster = roster;
    }

    @Override
    public boolean isVerifiedActiveStudent(VerifiedEmail email) {
        Objects.requireNonNull(email, "email must not be null");
        return roster.hasActiveStudent(email);
    }
}
