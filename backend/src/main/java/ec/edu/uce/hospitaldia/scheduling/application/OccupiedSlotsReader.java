package ec.edu.uce.hospitaldia.scheduling.application;

import ec.edu.uce.hospitaldia.scheduling.domain.TimeSlot;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Output port: active (PENDING or CONFIRMED) appointments of a professional (BR-03). Booking arrives with N12. */
public interface OccupiedSlotsReader {

    /** Returns the active appointments of the professional that overlap the period from {@code from} to {@code to}. */
    List<TimeSlot> occupiedSlotsOf(UUID professionalId, Instant from, Instant to);
}