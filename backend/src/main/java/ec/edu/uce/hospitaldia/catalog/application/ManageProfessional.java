package ec.edu.uce.hospitaldia.catalog.application;

import ec.edu.uce.hospitaldia.catalog.domain.CareUnit;
import ec.edu.uce.hospitaldia.catalog.domain.Professional;
import ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates, changes, activates and deactivates professionals.
 *
 * <p>A professional is never deleted (BR-09). Each appointment keeps the care unit it was booked in, so
 * moving or deactivating a professional keeps their appointment history; an inactive professional is
 * no longer offered for new bookings.
 *
 * <p>It does not check who calls it: the endpoint must restrict it to ADMIN.
 */
@Service
public class ManageProfessional {

    private final CatalogRepository catalogRepository;

    public ManageProfessional(CatalogRepository catalogRepository) {
        this.catalogRepository = catalogRepository;
    }

    /**
     * Creates an active professional and returns its id.
     *
     * @throws CareUnitNotAssignableException when the care unit does not exist or is inactive
     * @throws ProfessionalUserTakenException when the user is already linked to another professional
     */
    @Transactional
    public UUID create(NewProfessional data) {
        Objects.requireNonNull(data, "data must not be null");
        Professional professional =
                new Professional(UUID.randomUUID(), data.userId(), data.careUnitId(), data.displayName(), true);
        requireAssignable(professional.careUnitId());
        catalogRepository.insertProfessional(professional);
        return professional.id();
    }

    /**
     * Changes only the given values of a professional, in one transaction: either every change is saved
     * or none. An inactive professional can be changed and stays inactive unless activated.
     *
     * @throws ResourceNotFoundException when the professional does not exist
     * @throws CareUnitNotAssignableException when the new care unit does not exist or is inactive
     */
    @Transactional
    public void change(UUID professionalId, ProfessionalChanges changes) {
        Objects.requireNonNull(professionalId, "professionalId must not be null");
        Objects.requireNonNull(changes, "changes must not be null");
        Professional current = catalogRepository.findProfessionalForUpdate(professionalId)
                .orElseThrow(() -> new ResourceNotFoundException("Professional " + professionalId + " not found"));
        Professional changed = new Professional(
                current.id(),
                current.userId(),
                Objects.requireNonNullElse(changes.careUnitId(), current.careUnitId()),
                Objects.requireNonNullElse(changes.displayName(), current.displayName()),
                current.active());
        // Only a new unit is checked, so renaming a professional of a closed unit still works.
        if (!changed.careUnitId().equals(current.careUnitId())) {
            requireAssignable(changed.careUnitId());
        }
        catalogRepository.updateProfessionalDetails(changed);
        if (Boolean.TRUE.equals(changes.active())) {
            catalogRepository.activateProfessional(professionalId);
        } else if (Boolean.FALSE.equals(changes.active())) {
            catalogRepository.deactivateProfessional(professionalId);
        }
    }

    private void requireAssignable(UUID careUnitId) {
        boolean active = catalogRepository.findCareUnitById(careUnitId).map(CareUnit::active).orElse(false);
        if (!active) {
            throw new CareUnitNotAssignableException(careUnitId);
        }
    }
}
