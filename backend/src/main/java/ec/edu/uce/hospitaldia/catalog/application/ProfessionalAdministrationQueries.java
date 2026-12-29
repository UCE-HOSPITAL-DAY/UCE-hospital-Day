package ec.edu.uce.hospitaldia.catalog.application;

import ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads of the professionals for administration. Unlike {@link CatalogQueries}, they include the
 * inactive professionals and the linked user. The endpoint must restrict them to ADMIN.
 */
@Service
public class ProfessionalAdministrationQueries {

    // Keeps one request from reading every professional at once.
    private static final int MAX_SIZE = 50;

    private final CatalogRepository catalogRepository;

    public ProfessionalAdministrationQueries(CatalogRepository catalogRepository) {
        this.catalogRepository = catalogRepository;
    }

    /**
     * Returns one page of the active and inactive professionals, ordered by display name.
     *
     * @param page zero-based page number
     * @throws InvalidPageRequestException when the page is negative or the size is not between 1 and 50
     */
    @Transactional(readOnly = true)
    public ProfessionalPage professionals(int page, int size) {
        if (page < 0 || size < 1 || size > MAX_SIZE) {
            throw new InvalidPageRequestException("page must be 0 or greater and size between 1 and " + MAX_SIZE);
        }
        return new ProfessionalPage(
                catalogRepository.findProfessionals(size, (long) page * size).stream()
                        .map(ProfessionalDetails::from)
                        .toList(),
                page,
                size,
                catalogRepository.countProfessionals());
    }

    /**
     * Returns a professional, active or not.
     *
     * @throws ResourceNotFoundException when the professional does not exist
     */
    @Transactional(readOnly = true)
    public ProfessionalDetails professional(UUID professionalId) {
        Objects.requireNonNull(professionalId, "professionalId must not be null");
        return catalogRepository.findProfessionalById(professionalId)
                .map(ProfessionalDetails::from)
                .orElseThrow(() -> new ResourceNotFoundException("Professional " + professionalId + " not found"));
    }
}
