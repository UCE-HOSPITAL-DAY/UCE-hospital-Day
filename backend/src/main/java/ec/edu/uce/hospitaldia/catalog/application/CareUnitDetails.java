package ec.edu.uce.hospitaldia.catalog.application;

import ec.edu.uce.hospitaldia.catalog.domain.CareUnit;
import java.util.Optional;
import java.util.UUID;

/**
 * Administration view of a care unit, active or not.
 *
 * @param tariff empty when the unit has no tariff configured
 */
public record CareUnitDetails(
        UUID id, String name, String description, String type, boolean active, Optional<ConfiguredTariff> tariff) {

    static CareUnitDetails from(CareUnit unit) {
        return new CareUnitDetails(unit.id(), unit.name(), unit.description(), unit.type(), unit.active(),
                unit.tariff().map(ConfiguredTariff::from));
    }
}
