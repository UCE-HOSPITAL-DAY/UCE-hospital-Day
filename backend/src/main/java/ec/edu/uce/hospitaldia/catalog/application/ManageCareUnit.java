package ec.edu.uce.hospitaldia.catalog.application;

import ec.edu.uce.hospitaldia.catalog.domain.CareUnit;
import ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates, updates and deactivates care units with their uniform tariff (DP-164).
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
