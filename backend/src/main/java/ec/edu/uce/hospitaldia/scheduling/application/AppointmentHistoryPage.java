package ec.edu.uce.hospitaldia.scheduling.application;

import java.util.List;

/**
 * One page of a patient's appointment history.
 *
 * @param page zero-based page number
 * @param totalItems number of appointments of the patient in every page
 */
public record AppointmentHistoryPage(
        List<AppointmentSummary> items, int page, int size, long totalItems) {

    public AppointmentHistoryPage {
        // Callers cannot change the page after the query.
        items = List.copyOf(items);
    }
}