package ec.edu.uce.hospitaldia.scheduling.application;

/** Output port: the active student exemption (BR-33), decided by the Identity context. */
public interface StudentExemptionQuery {

    /** Returns true only when the email is verified and belongs to an active student. */
    boolean isVerifiedActiveStudent(PatientEmail email);
}
