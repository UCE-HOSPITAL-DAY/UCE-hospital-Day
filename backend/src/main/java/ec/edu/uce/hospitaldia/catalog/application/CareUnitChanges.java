package ec.edu.uce.hospitaldia.catalog.application;

import java.util.Optional;

/**
 * Partial change of a care unit. A {@code null} value keeps the current one.
 *
 * @param active {@code true} to activate the unit, {@code false} to deactivate it
 * @param tariff the change of the tariff, or {@code null} to keep it
 */
public record CareUnitChanges(String name, String description, String type, Boolean active, TariffChange tariff) {

    /**
     * New state of the tariff.
     *
     * @param value the tariff to configure; empty removes the current one
     */
    public record TariffChange(Optional<ConfiguredTariff> value) {}
}
