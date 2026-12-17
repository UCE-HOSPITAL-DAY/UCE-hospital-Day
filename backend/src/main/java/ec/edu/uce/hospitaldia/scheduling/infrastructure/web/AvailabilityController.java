package ec.edu.uce.hospitaldia.scheduling.infrastructure.web;

import ec.edu.uce.hospitaldia.scheduling.application.ListAvailableSlots;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Read-only REST adapter for professional availability (DP-131). Only patients can query it. The
 * slots are information, not a reservation: booking validates them again.
 */
@RestController
@RequestMapping("/api/v1/professionals")
public class AvailabilityController {

    private final ListAvailableSlots listAvailableSlots;

    public AvailabilityController(ListAvailableSlots listAvailableSlots) {
        this.listAvailableSlots = listAvailableSlots;
    }

    @GetMapping("/{professionalId}/availability")
    @PreAuthorize("hasRole('PATIENT')")
    public AvailabilityResponse availability(@PathVariable UUID professionalId) {
        return AvailabilityResponse.of(professionalId, listAvailableSlots.forProfessional(professionalId));
    }
}