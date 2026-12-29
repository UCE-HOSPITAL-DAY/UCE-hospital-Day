package ec.edu.uce.hospitaldia.catalog.application;

import java.util.UUID;

/**
 * Partial change of a professional. A {@code null} value keeps the current one.
 *
 * <p>The linked user is not editable: another account means another professional, and the
 * appointment history must stay with the one who attended it.
 *
 * @param careUnitId new care unit; it must exist and be active
 * @param active {@code true} to activate the professional, {@code false} to deactivate it
 */
public record ProfessionalChanges(UUID careUnitId, String displayName, Boolean active) {}
