package ec.edu.uce.hospitaldia.catalog.application;

import ec.edu.uce.hospitaldia.catalog.domain.ClosedDay;
import ec.edu.uce.hospitaldia.catalog.domain.ClosedDayNotAllowedException;
import ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Registers, lists and removes the institutional closed days (DP-222, BR-14). Each change locks its
 * day first, so a booking of that day in progress finishes before it, and a booking that comes after
 * sees the change. The rules of {@link ClosedDay} are checked with the backend clock.
 *
 * <p>It does not check who calls it: the endpoint must restrict it to ADMIN.
 */
@Service
public class ManageClosedDays {

    private final CatalogRepository catalogRepository;
    private final ClosureLock closureLock;
    private final Clock clock;

    public ManageClosedDays(CatalogRepository catalogRepository, ClosureLock closureLock, Clock clock) {
        this.catalogRepository = catalogRepository;
        this.closureLock = closureLock;
        this.clock = clock;
    }

    /** Returns every closed day, past and future, ordered by date. */
    @Transactional(readOnly = true)
    public List<ClosedDay> list() {
        return catalogRepository.findAllClosedDays();
    }

    /**
     * Registers a closed day and returns it.
     *
     * @throws ClosedDayNotAllowedException when the date breaks a rule of {@link ClosedDay}
     * @throws ClosedDayAlreadyExistsException when the date is already closed
     */
    @Transactional
    public ClosedDay register(LocalDate date, String description) {
        Objects.requireNonNull(date, "date must not be null");
        ClosedDay closedDay = ClosedDay.register(UUID.randomUUID(), date, description, clock.instant());
        closureLock.lockDay(date);
        catalogRepository.insertClosedDay(closedDay);
        return closedDay;
    }

    /**
     * Removes a closed day, so its date can be booked again.
     *
     * @throws ResourceNotFoundException when the closed day does not exist
     * @throws ClosedDayNotAllowedException when the day has already started or passed
     */
    @Transactional
    public void remove(UUID closedDayId) {
        Objects.requireNonNull(closedDayId, "closedDayId must not be null");
        ClosedDay closedDay = catalogRepository.findClosedDay(closedDayId)
                .orElseThrow(() -> new ResourceNotFoundException("Closed day " + closedDayId + " not found"));
        closedDay.requireRemovable(clock.instant());
        closureLock.lockDay(closedDay.date());
        catalogRepository.deleteClosedDay(closedDayId);
    }
}
