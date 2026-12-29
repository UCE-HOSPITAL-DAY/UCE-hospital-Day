package ec.edu.uce.hospitaldia.catalog.application;

import java.util.List;

/**
 * One page of the care units for administration.
 *
 * @param page zero-based page number
 * @param totalItems number of care units in every page
 */
public record CareUnitPage(List<CareUnitDetails> items, int page, int size, long totalItems) {

    public CareUnitPage {
        items = List.copyOf(items);
    }
}
