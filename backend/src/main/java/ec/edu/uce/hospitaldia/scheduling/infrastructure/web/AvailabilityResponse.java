package ec.edu.uce.hospitaldia.scheduling.infrastructure.web;

import ec.edu.uce.hospitaldia.scheduling.domain.AvailabilityCalculator;
import ec.edu.uce.hospitaldia.scheduling.domain.TimeSlot;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Free slots of a professional, as agreed with the Product Owner in DP-122. Instants are UTC
 * (ISO 8601); {@code timeZone} tells the client how to display them (BR-15).
 */
public record AvailabilityResponse(UUID professionalId, String timeZone, List<Slot> slots) {

    /** One free 15-minute slot. Listing it does not hold it. */
    public record Slot(Instant start, Instant end) {
    }

    static AvailabilityResponse of(UUID professionalId, List<TimeSlot> freeSlots) {
        return new AvailabilityResponse(
                professionalId,
                AvailabilityCalculator.INSTITUTION_ZONE.getId(),
                freeSlots.stream().map(slot -> new Slot(slot.start(), slot.end())).toList());
    }
}