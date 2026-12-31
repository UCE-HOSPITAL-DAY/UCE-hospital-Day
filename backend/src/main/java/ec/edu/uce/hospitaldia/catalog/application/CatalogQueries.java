package ec.edu.uce.hospitaldia.catalog.application;

import ec.edu.uce.hospitaldia.catalog.domain.CareUnit;
import ec.edu.uce.hospitaldia.catalog.domain.Professional;
import ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Read-only queries over the healthcare catalog.
 *
 * <p>Only active units and professionals are returned, so inactive ones cannot be selected for new
 * reservations. They stay in the database for historical records.
 */
@Service
public class CatalogQueries {

    private final CatalogRepository catalogRepository;

    public CatalogQueries(CatalogRepository catalogRepository) {
        this.catalogRepository = catalogRepository;
    }

    @Transactional(readOnly = true)
    public List<CareUnitSummary> activeCareUnits() {
        return catalogRepository.findActiveCareUnits().stream().map(CareUnitSummary::from).toList();
    }

    /**
     * Returns the active professionals of an active care unit.
     *
     * @throws ResourceNotFoundException when the unit does not exist or is inactive
     */
    @Transactional(readOnly = true)
    public List<ProfessionalSummary> activeProfessionalsOf(UUID careUnitId) {
        Objects.requireNonNull(careUnitId, "careUnitId must not be null");
        CareUnit unit = requireActiveCareUnit(careUnitId);
        return catalogRepository.findActiveProfessionalsByCareUnit(unit.id()).stream()
                .map(ProfessionalSummary::from)
                .toList();
    }

    /**
     * Returns the uniform tariff configured for an active care unit (BR-34), or empty when the unit
     * has no tariff.
     *
     * @throws ResourceNotFoundException when the unit does not exist or is inactive
     */
    @Transactional(readOnly = true)
    public Optional<ConfiguredTariff> serviceTariffOf(UUID careUnitId) {
        Objects.requireNonNull(careUnitId, "careUnitId must not be null");
        return requireActiveCareUnit(careUnitId).tariff().map(ConfiguredTariff::from);
    }

    /**
     * Returns the weekly schedule of a professional who can take appointments. An inactive
     * professional, or one in an inactive care unit, has no schedule (BR-09).
     *
     * @throws ResourceNotFoundException when the professional does not exist
     */
    @Transactional(readOnly = true)
    public List<WeeklyScheduleEntry> weeklyScheduleOf(UUID professionalId) {
        Objects.requireNonNull(professionalId, "professionalId must not be null");
        Professional professional = catalogRepository.findProfessionalById(professionalId)
                .orElseThrow(() -> new ResourceNotFoundException("Professional " + professionalId + " not found"));
        boolean unitActive = catalogRepository.findCareUnitById(professional.careUnitId())
                .map(CareUnit::active)
                .orElse(false);
        if (!professional.active() || !unitActive) {
            return List.of();
        }
        return catalogRepository.findWeeklySchedule(professionalId);
    }

    /**
     * Returns the institutional closed America/Guayaquil dates between {@code from} and {@code to},
     * both included (BR-14).
     */
    @Transactional(readOnly = true)
    public Set<LocalDate> closedDatesBetween(LocalDate from, LocalDate to) {
        Objects.requireNonNull(from, "from must not be null");
        Objects.requireNonNull(to, "to must not be null");
        return catalogRepository.findClosedDates(from, to);
    }

    /**
     * Returns the Identity user of a professional, or empty when the professional does not exist.
     * Inactive professionals are included, so they keep access to their past appointments.
     */
    @Transactional(readOnly = true)
    public Optional<UUID> userIdOfProfessional(UUID professionalId) {
        Objects.requireNonNull(professionalId, "professionalId must not be null");
        return catalogRepository.findProfessionalById(professionalId).map(Professional::userId);
    }

    /**
     * Returns the professional linked to an Identity user, or empty when the user is not a
     * professional. Inactive professionals are included, so they keep seeing their past agenda.
     */
    @Transactional(readOnly = true)
    public Optional<UUID> professionalIdOfUser(UUID userId) {
        Objects.requireNonNull(userId, "userId must not be null");
        return catalogRepository.findProfessionalByUserId(userId).map(Professional::id);
    }

    /**
     * Returns the closed days between {@code from} and {@code to}, both included, ordered by date, so a
     * patient knows that there is no attention on them (DP-355). Only the date and description are shown.
     */
    @Transactional(readOnly = true)
    public List<ClosedDayNotice> closedDaysBetween(LocalDate from, LocalDate to) {
        Objects.requireNonNull(from, "from must not be null");
        Objects.requireNonNull(to, "to must not be null");
        return catalogRepository.findClosedDaysBetween(from, to).stream().map(ClosedDayNotice::from).toList();
    }

    private CareUnit requireActiveCareUnit(UUID careUnitId) {
        return catalogRepository.findCareUnitById(careUnitId)
                .filter(CareUnit::active)
                .orElseThrow(() -> new ResourceNotFoundException("Care unit " + careUnitId + " not found"));
    }
}
