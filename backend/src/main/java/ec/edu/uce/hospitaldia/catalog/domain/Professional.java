package ec.edu.uce.hospitaldia.catalog.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * Healthcare professional attached to one {@link CareUnit}.
 *
 * <p>The user account lives in the Identity context and is referenced only by {@code userId}.
 * {@code displayName} is a copy kept here so the catalog can list professionals without reading
 * another context.
 */
public record Professional(UUID id, UUID userId, UUID careUnitId, String displayName, boolean active) {

    // Same length as the display_name column of catalog.professionals (V4).
    private static final int MAX_DISPLAY_NAME_LENGTH = 200;

    public Professional {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(userId, "userId must not be null");
        Objects.requireNonNull(careUnitId, "careUnitId must not be null");
        RequiredText.atMost(MAX_DISPLAY_NAME_LENGTH, RequiredText.of(displayName, "displayName"), "displayName");
    }

    public Professional deactivate() {
        return new Professional(id, userId, careUnitId, displayName, false);
    }
}
