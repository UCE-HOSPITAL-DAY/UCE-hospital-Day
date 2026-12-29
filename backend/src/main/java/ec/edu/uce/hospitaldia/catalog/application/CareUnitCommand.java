package ec.edu.uce.hospitaldia.catalog.application;

import java.util.Objects;
import java.util.Optional;

/**
 * Data to create or update a care unit. An update replaces every value.
 *
 * @param tariff the tariff to configure; empty leaves the unit without a tariff, so an update removes it
 */
public record CareUnitCommand(String name, String description, String type, Optional<ConfiguredTariff> tariff) {

    public CareUnitCommand {
        Objects.requireNonNull(tariff, "tariff must not be null");
    }
}
