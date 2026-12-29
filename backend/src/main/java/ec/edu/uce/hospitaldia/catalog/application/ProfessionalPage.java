package ec.edu.uce.hospitaldia.catalog.application;

import java.util.List;

/**
 * One page of the professionals for administration.
 *
 * @param page zero-based page number
 * @param totalItems number of professionals in every page
 */
public record ProfessionalPage(List<ProfessionalDetails> items, int page, int size, long totalItems) {

    public ProfessionalPage {
        items = List.copyOf(items);
    }
}
