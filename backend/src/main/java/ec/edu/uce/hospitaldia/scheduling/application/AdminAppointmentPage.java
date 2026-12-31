package ec.edu.uce.hospitaldia.scheduling.application;

import java.util.List;

/**
 * One page of the administrator's appointment list.
 *
 * @param page zero-based page number
 * @param totalItems number of matching appointments in every page
 */
public record AdminAppointmentPage(List<AdminAppointmentView> items, int page, int size, long totalItems) {

    public AdminAppointmentPage {
        items = List.copyOf(items);
    }
}
