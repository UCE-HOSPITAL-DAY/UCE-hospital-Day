package ec.edu.uce.hospitaldia.scheduling.infrastructure;

import ec.edu.uce.hospitaldia.scheduling.application.OccupiedSlotsReader;
import ec.edu.uce.hospitaldia.scheduling.domain.TimeSlot;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Temporary adapter decided by the Product Owner in DP-122: there are no appointments until booking
 * exists (N12, DP-124), which will replace this class with a PostgreSQL adapter.
 */
@Component
class NoOccupiedSlots implements OccupiedSlotsReader {

    @Override
    public List<TimeSlot> occupiedSlotsOf(UUID professionalId, Instant from, Instant to) {
        return List.of();
    }
}