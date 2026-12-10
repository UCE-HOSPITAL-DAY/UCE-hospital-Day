package ec.edu.uce.hospitaldia.catalog.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * Healthcare unit where appointments are offered.
 *
 * <p>A unit is never deleted: {@link #deactivate()} keeps it for historical records while new
 * reservations can no longer select it.
 */
public record CareUnit(UUID id, String name, String description, String type, boolean active) {

    public CareUnit {
        Objects.requireNonNull(id, "id must not be null");
        RequiredText.of(name, "name");
        Objects.requireNonNull(description, "description must not be null");
        RequiredText.of(type, "type");
    }

    public CareUnit deactivate() {
        return new CareUnit(id, name, description, type, false);
    }
}
