package ec.edu.uce.hospitaldia.scheduling.application;

/**
 * Email of the authenticated patient, exactly as the validated access token reports it.
 *
 * <p>Both values must come from the token claims, never from the request. The verified flag travels
 * with the address so that an unverified email can never earn the student exemption (BR-33).
 *
 * @param address the {@code email} claim; may be null when the token has none
 * @param verified the {@code email_verified} claim; false when the token has none
 */
public record PatientEmail(String address, boolean verified) {}
