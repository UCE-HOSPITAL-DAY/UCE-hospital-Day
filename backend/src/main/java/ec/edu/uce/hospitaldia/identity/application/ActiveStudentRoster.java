package ec.edu.uce.hospitaldia.identity.application;

import ec.edu.uce.hospitaldia.identity.domain.VerifiedEmail;

/** Output port for the approved roster of active UCE students (BR-33). */
public interface ActiveStudentRoster {

    /** Returns true when the roster has an active entry for the email; inactive or missing entries give false. */
    boolean hasActiveStudent(VerifiedEmail email);
}
