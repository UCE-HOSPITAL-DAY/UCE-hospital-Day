package ec.edu.uce.hospitaldia.catalog.domain;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Healthcare unit where appointments are offered.
 *
 * <p>A unit is never deleted: {@link #deactivate()} keeps it for historical records while new
 * reservations can no longer select it.
 *
 * <p>{@code tariff} is empty when the unit has no tariff configured.
 */
public record CareUnit(
        UUID id, String name, String description, String type, boolean active, Optional<ServiceTariff> tariff) {

    public CareUnit {
        Objects.requireNonNull(id, "id must not be null");
        RequiredText.of(name, "name");
        Objects.requireNonNull(description, "description must not be null");
        RequiredText.of(type, "type");
        Objects.requireNonNull(tariff, "tariff must not be null");
    }

    /** Creates a care unit without a configured tariff. */
    public CareUnit(UUID id, String name, String description, String type, boolean active) {
        this(id, name, description, type, active, Optional.empty());
    }

    public CareUnit deactivate() {
        return new CareUnit(id, name, description, type, false, tariff);
    }
}
