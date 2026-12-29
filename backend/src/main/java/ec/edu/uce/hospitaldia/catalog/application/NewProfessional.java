package ec.edu.uce.hospitaldia.catalog.application;

import java.util.UUID;

/**
 * Data to create a professional. The domain validates the values.
 *
 * @param userId Identity user who signs in as this professional; a user has at most one professional
 * @param careUnitId care unit where the professional works; it must exist and be active
 */
public record NewProfessional(UUID userId, UUID careUnitId, String displayName) {}
