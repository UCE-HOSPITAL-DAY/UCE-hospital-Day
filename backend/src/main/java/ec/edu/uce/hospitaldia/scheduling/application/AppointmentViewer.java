package ec.edu.uce.hospitaldia.scheduling.application;

import java.util.Objects;

/**
 * Who asks for an appointment. The web layer reads both values from the validated token.
 *
 * @param subject the {@code sub} claim of the token
 * @param admin true when the token carries the ADMIN role
 */
public record AppointmentViewer(String subject, boolean admin) {

    public AppointmentViewer {
        Objects.requireNonNull(subject, "subject must not be null");
    }
}