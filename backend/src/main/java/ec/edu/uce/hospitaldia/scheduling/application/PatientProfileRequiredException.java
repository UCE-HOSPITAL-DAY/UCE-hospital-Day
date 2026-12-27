package ec.edu.uce.hospitaldia.scheduling.application;

/** Thrown when the authenticated patient has no local profile, so an appointment cannot be linked to them. */
public class PatientProfileRequiredException extends RuntimeException {

    public PatientProfileRequiredException() {
        super("The patient has no profile yet; sign in with a verified email first");
    }
}
