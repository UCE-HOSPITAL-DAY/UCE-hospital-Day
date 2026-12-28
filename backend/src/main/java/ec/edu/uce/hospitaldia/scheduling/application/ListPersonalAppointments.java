package ec.edu.uce.hospitaldia.scheduling.application;

import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Service;

/**
 * Returns one page of the signed-in patient's appointment history. The patient always comes from the
 * token, so nobody can read another patient's history.
 */
@Service
public class ListPersonalAppointments {

    // Keeps one request from reading the whole history at once.
    private static final int MAX_SIZE = 50;

    private final PersonalAppointmentsReader appointments;
    private final PatientIdentityQuery identities;

    public ListPersonalAppointments(PersonalAppointmentsReader appointments, PatientIdentityQuery identities) {
        this.appointments = appointments;
        this.identities = identities;
    }

    /**
     * Returns the requested page. A user without a local profile has never booked, so the page is empty.
     *
     * @param subject the {@code sub} claim of the validated token
     * @param page zero-based page number
     * @throws InvalidPageRequestException when the page is negative or the size is not between 1 and 50
     */
    public AppointmentHistoryPage historyOf(String subject, int page, int size) {
        Objects.requireNonNull(subject, "subject must not be null");
        if (page < 0 || size < 1 || size > MAX_SIZE) {
            throw new InvalidPageRequestException(
                    "page must be 0 or greater and size between 1 and " + MAX_SIZE);
        }
        return identities.patientIdOf(subject)
                .map(patientId -> appointments.historyOf(patientId, page, size))
                .orElseGet(() -> new AppointmentHistoryPage(List.of(), page, size, 0));
    }
}