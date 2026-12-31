package ec.edu.uce.hospitaldia.scheduling.application;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lists the appointments of every patient for the administrator, with filters, one page at a time,
 * the most recent start first (DP-223). It lets the administrator find the appointments to cancel
 * when the hospital cannot attend them, for example when a professional does not come, and contact
 * the patients (BR-14).
 *
 * <p>It does not check who calls it: the endpoint must restrict it to ADMIN.
 */
@Service
public class ListAdminAppointments {

    private static final int MAX_SIZE = 50;

    private final AdminAppointmentsReader appointments;
    private final PatientContactQuery patientContacts;

    public ListAdminAppointments(AdminAppointmentsReader appointments, PatientContactQuery patientContacts) {
        this.appointments = appointments;
        this.patientContacts = patientContacts;
    }

    /**
     * Returns one page of the matching appointments.
     *
     * @param page zero-based page number
     * @throws InvalidPageRequestException when the page is negative or the size is not between 1 and 50
     */
    @Transactional(readOnly = true)
    public AdminAppointmentPage list(AdminAppointmentFilter filter, int page, int size) {
        Objects.requireNonNull(filter, "filter must not be null");
        if (page < 0 || size < 1 || size > MAX_SIZE) {
            throw new InvalidPageRequestException("page must be 0 or greater and size between 1 and " + MAX_SIZE);
        }
        List<StoredAppointment> rows = appointments.find(filter, size, (long) page * size);
        Set<UUID> patientIds = rows.stream().map(StoredAppointment::patientId).collect(Collectors.toSet());
        Map<UUID, PatientContact> contacts = patientContacts.contactsOf(patientIds);
        List<AdminAppointmentView> items = rows.stream()
                .map(row -> new AdminAppointmentView(row.summary(), row.patientId(), contacts.get(row.patientId())))
                .toList();
        return new AdminAppointmentPage(items, page, size, appointments.count(filter));
    }
}
