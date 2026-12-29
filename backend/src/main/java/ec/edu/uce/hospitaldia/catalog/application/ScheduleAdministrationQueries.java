package ec.edu.uce.hospitaldia.catalog.application;

import ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads of the weekly schedules for administration. Unlike the availability, they include the inactive
 * blocks. The endpoint must restrict them to ADMIN.
 */
@Service
public class ScheduleAdministrationQueries {

    private final CatalogRepository catalogRepository;

    public ScheduleAdministrationQueries(CatalogRepository catalogRepository) {
        this.catalogRepository = catalogRepository;
    }

    /**
     * Returns the active and inactive blocks of the professional's weekly schedule, ordered by day and start.
     *
     * @throws ResourceNotFoundException when the professional does not exist
     */
    @Transactional(readOnly = true)
    public List<ScheduleDetails> schedulesOf(UUID professionalId) {
        Objects.requireNonNull(professionalId, "professionalId must not be null");
        if (catalogRepository.findProfessionalById(professionalId).isEmpty()) {
            throw new ResourceNotFoundException("Professional " + professionalId + " not found");
        }
        return catalogRepository.findSchedulesOfProfessional(professionalId).stream()
                .map(ScheduleDetails::from)
                .toList();
    }
}
