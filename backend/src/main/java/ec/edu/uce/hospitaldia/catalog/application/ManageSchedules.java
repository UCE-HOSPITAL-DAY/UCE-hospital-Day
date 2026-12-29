package ec.edu.uce.hospitaldia.catalog.application;

import ec.edu.uce.hospitaldia.catalog.domain.ScheduleOutsideInstitutionalHoursException;
import ec.edu.uce.hospitaldia.catalog.domain.WorkingSchedule;
import ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adds and changes the blocks of a professional's weekly schedule. The domain keeps every block within
 * the institutional hours (BR-01, BR-13) before anything is written.
 *
 * <p>A block is never deleted: a deactivated block keeps its data and no slot is offered from it.
 *
 * <p>It does not check who calls it: the endpoint must restrict it to ADMIN.
 */
@Service
public class ManageSchedules {

    private final CatalogRepository catalogRepository;

    public ManageSchedules(CatalogRepository catalogRepository) {
        this.catalogRepository = catalogRepository;
    }

    /**
     * Adds an active block to the professional's weekly schedule and returns it.
     *
     * @throws ResourceNotFoundException when the professional does not exist
     * @throws ScheduleOutsideInstitutionalHoursException when the block falls outside the institutional hours
     */
    @Transactional
    public ScheduleDetails create(UUID professionalId, NewSchedule data) {
        Objects.requireNonNull(professionalId, "professionalId must not be null");
        Objects.requireNonNull(data, "data must not be null");
        if (catalogRepository.findProfessionalById(professionalId).isEmpty()) {
            throw new ResourceNotFoundException("Professional " + professionalId + " not found");
        }
        WorkingSchedule schedule =
                new WorkingSchedule(UUID.randomUUID(), professionalId, data.day(), data.start(), data.end(), true);
        catalogRepository.insertSchedule(schedule);
        return ScheduleDetails.from(schedule);
    }

    /**
     * Changes only the given values of a block, in one transaction, and returns it.
     *
     * @throws ResourceNotFoundException when the block does not exist
     * @throws ScheduleOutsideInstitutionalHoursException when the block would fall outside the institutional
     *     hours
     */
    @Transactional
    public ScheduleDetails change(UUID scheduleId, ScheduleChanges changes) {
        Objects.requireNonNull(scheduleId, "scheduleId must not be null");
        Objects.requireNonNull(changes, "changes must not be null");
        WorkingSchedule current = catalogRepository.findScheduleForUpdate(scheduleId)
                .orElseThrow(() -> new ResourceNotFoundException("Schedule " + scheduleId + " not found"));
        WorkingSchedule changed = new WorkingSchedule(
                current.id(),
                current.professionalId(),
                Objects.requireNonNullElse(changes.day(), current.day()),
                Objects.requireNonNullElse(changes.start(), current.start()),
                Objects.requireNonNullElse(changes.end(), current.end()),
                Objects.requireNonNullElse(changes.active(), current.active()));
        catalogRepository.updateSchedule(changed);
        return ScheduleDetails.from(changed);
    }
}
