package ec.edu.uce.hospitaldia.catalog.application;

import ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads of the care units for administration (DP-165). Unlike {@link CatalogQueries}, they include
 * the inactive units and the configured tariff. The endpoint must restrict them to ADMIN.
 */
@Service
public class CareUnitAdministrationQueries {

    // Keeps one request from reading every unit at once.
    private static final int MAX_SIZE = 50;

    private final CatalogRepository catalogRepository;

    public CareUnitAdministrationQueries(CatalogRepository catalogRepository) {
        this.catalogRepository = catalogRepository;
    }

    /**
     * Returns one page of the active and inactive care units, ordered by name.
     *
     * @param page zero-based page number
     * @throws InvalidPageRequestException when the page is negative or the size is not between 1 and 50
     */
    @Transactional(readOnly = true)
    public CareUnitPage careUnits(int page, int size) {
        if (page < 0 || size < 1 || size > MAX_SIZE) {
            throw new InvalidPageRequestException("page must be 0 or greater and size between 1 and " + MAX_SIZE);
        }
        return new CareUnitPage(
                catalogRepository.findCareUnits(size, (long) page * size).stream()
                        .map(CareUnitDetails::from)
                        .toList(),
                page,
                size,
                catalogRepository.countCareUnits());
    }

    /**
     * Returns a care unit, active or not.
     *
     * @throws ResourceNotFoundException when the care unit does not exist
     */
    @Transactional(readOnly = true)
    public CareUnitDetails careUnit(UUID careUnitId) {
        Objects.requireNonNull(careUnitId, "careUnitId must not be null");
        return catalogRepository.findCareUnitById(careUnitId)
                .map(CareUnitDetails::from)
                .orElseThrow(() -> new ResourceNotFoundException("Care unit " + careUnitId + " not found"));
    }
}
