package ec.edu.uce.hospitaldia.catalog.application;

import ec.edu.uce.hospitaldia.catalog.domain.CareUnit;
import ec.edu.uce.hospitaldia.catalog.domain.Professional;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Output port for reading the healthcare catalog. */
public interface CatalogRepository {

    /** Returns the active care units, ordered by name. */
    List<CareUnit> findActiveCareUnits();

    /** Returns the care unit with the given id, whether it is active or not. */
    Optional<CareUnit> findCareUnitById(UUID careUnitId);

    /** Returns the active professionals of the given care unit, ordered by display name. */
    List<Professional> findActiveProfessionalsByCareUnit(UUID careUnitId);

    /** Returns the professional with the given id, whether it is active or not. */
    Optional<Professional> findProfessionalById(UUID professionalId);
    
    /** Returns the professional linked to the given Identity user, whether it is active or not. */
    Optional<Professional> findProfessionalByUserId(UUID userId);

    /** Returns the weekly schedule of the given professional, ordered by day and start time. */
    List<WeeklyScheduleEntry> findWeeklySchedule(UUID professionalId);

    /** Returns the institutional closed dates between {@code from} and {@code to}, both included. */
    Set<LocalDate> findClosedDates(LocalDate from, LocalDate to);
}
