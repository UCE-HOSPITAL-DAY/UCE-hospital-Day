package ec.edu.uce.hospitaldia.catalog.application;

import ec.edu.uce.hospitaldia.catalog.domain.CareUnit;
import ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates, updates, activates and deactivates care units with their uniform tariff (DP-164).
 *
 * <p>Invalid values are rejected by the domain before anything is written. Appointments and payments
 * keep the price captured at booking, so changing or removing a tariff only affects new bookings
 * (BR-34).
 *
 * <p>It does not check who calls it: the endpoint must restrict it to ADMIN (DP-165).
 */
@Service
public class ManageCareUnit {

    private final CatalogRepository catalogRepository;

    public ManageCareUnit(CatalogRepository catalogRepository) {
        this.catalogRepository = catalogRepository;
    }

    /**
     * Creates an active care unit and returns its id.
     *
     * @throws DuplicateCareUnitNameException when another care unit has the same name
     */
    @Transactional
    public UUID create(CareUnitCommand command) {
        Objects.requireNonNull(command, "command must not be null");
        CareUnit unit = new CareUnit(
                UUID.randomUUID(),
                command.name(),
                command.description(),
                command.type(),
                true,
                command.tariff().map(ConfiguredTariff::toDomain));
        catalogRepository.insertCareUnit(unit);
        return unit.id();
    }

    /**
     * Replaces the name, description, type and tariff of a care unit. An inactive unit can be updated
     * and stays inactive.
     *
     * @throws ResourceNotFoundException when the care unit does not exist
     * @throws DuplicateCareUnitNameException when another care unit has the same name
     */
    @Transactional
    public void update(UUID careUnitId, CareUnitCommand command) {
        Objects.requireNonNull(careUnitId, "careUnitId must not be null");
        Objects.requireNonNull(command, "command must not be null");
        CareUnit current = catalogRepository.findCareUnitById(careUnitId).orElseThrow(() -> notFound(careUnitId));
        catalogRepository.updateCareUnitDetails(new CareUnit(
                current.id(),
                command.name(),
                command.description(),
                command.type(),
                current.active(),
                command.tariff().map(ConfiguredTariff::toDomain)));
    }

    /**
     * Changes only the given values of a care unit, in one transaction: either every change is saved or
     * none (DP-165).
     *
     * @throws ResourceNotFoundException when the care unit does not exist
     * @throws DuplicateCareUnitNameException when another care unit has the same name
     */
    @Transactional
    public void change(UUID careUnitId, CareUnitChanges changes) {
        Objects.requireNonNull(careUnitId, "careUnitId must not be null");
        Objects.requireNonNull(changes, "changes must not be null");
        CareUnit current = catalogRepository.findCareUnitForUpdate(careUnitId).orElseThrow(() -> notFound(careUnitId));
        update(careUnitId, new CareUnitCommand(
                Objects.requireNonNullElse(changes.name(), current.name()),
                Objects.requireNonNullElse(changes.description(), current.description()),
                Objects.requireNonNullElse(changes.type(), current.type()),
                changes.tariff() == null ? current.tariff().map(ConfiguredTariff::from) : changes.tariff().value()));
        if (Boolean.TRUE.equals(changes.active())) {
            activate(careUnitId);
        } else if (Boolean.FALSE.equals(changes.active())) {
            deactivate(careUnitId);
        }
    }

    /**
     * Activates a care unit, which accepts new reservations again. Activating an active unit changes
     * nothing.
     *
     * @throws ResourceNotFoundException when the care unit does not exist
     */
    @Transactional
    public void activate(UUID careUnitId) {
        Objects.requireNonNull(careUnitId, "careUnitId must not be null");
        if (!catalogRepository.activateCareUnit(careUnitId)) {
            throw notFound(careUnitId);
        }
    }

    /**
     * Deactivates a care unit, which keeps its data for historical records (BR-09). Deactivating an
     * inactive unit changes nothing.
     *
     * @throws ResourceNotFoundException when the care unit does not exist
     */
    @Transactional
    public void deactivate(UUID careUnitId) {
        Objects.requireNonNull(careUnitId, "careUnitId must not be null");
        if (!catalogRepository.deactivateCareUnit(careUnitId)) {
            throw notFound(careUnitId);
        }
    }

    private static ResourceNotFoundException notFound(UUID careUnitId) {
        return new ResourceNotFoundException("Care unit " + careUnitId + " not found");
    }
}
