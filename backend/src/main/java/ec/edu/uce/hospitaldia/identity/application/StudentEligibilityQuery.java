package ec.edu.uce.hospitaldia.identity.application;

import ec.edu.uce.hospitaldia.identity.domain.VerifiedEmail;

/**
 * Public query of the Identity context: is a user a verified active UCE student? (BR-33)
 *
 * <p>The answer is independent of the PATIENT role and of anything the client sends, such as an
 * eligibility flag or a price. It is true only when a verified email matches an entry of the
 * approved active-student roster. An institutional email domain or a self-declaration is never
 * enough, and a student who is also an employee is still eligible.
 *
 * <p>Callers get the decision and nothing else: no roster record, no reason for a refusal.
 */
public interface StudentEligibilityQuery {

    boolean isVerifiedActiveStudent(VerifiedEmail email);
}
