package ec.edu.uce.hospitaldia.catalog.application;

import ec.edu.uce.hospitaldia.catalog.domain.CareUnit;
import ec.edu.uce.hospitaldia.catalog.domain.ClosedDay;
import ec.edu.uce.hospitaldia.catalog.domain.Professional;
import ec.edu.uce.hospitaldia.catalog.domain.WorkingSchedule;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Output port for the healthcare catalog. */
public interface CatalogRepository {

    /** Returns the active care units, ordered by name. */
    List<CareUnit> findActiveCareUnits();

    /** Returns the care unit with the given id, whether it is active or not. */
    Optional<CareUnit> findCareUnitById(UUID careUnitId);

    /**
     * Returns the care unit and locks it until the end of the transaction, so that a change based on
     * its current values does not overwrite another one.
     */
    Optional<CareUnit> findCareUnitForUpdate(UUID careUnitId);

    /** Returns up to {@code limit} active and inactive care units ordered by name, after skipping {@code offset}. */
    List<CareUnit> findCareUnits(int limit, long offset);

    /** Returns the number of active and inactive care units. */
    long countCareUnits();

    /**
     * Inserts a new care unit.
     *
     * @throws DuplicateCareUnitNameException when another care unit has the same name
     */
    void insertCareUnit(CareUnit careUnit);

    /**
     * Saves the name, description, type and tariff of an existing care unit. The active flag is not
     * written, so an update cannot reactivate a unit that is being deactivated at the same time.
     *
     * @throws DuplicateCareUnitNameException when another care unit has the same name
     */
    void updateCareUnitDetails(CareUnit careUnit);

    /** Marks the care unit as inactive; returns {@code false} when it does not exist. */
    boolean deactivateCareUnit(UUID careUnitId);

    /** Marks the care unit as active; returns {@code false} when it does not exist. */
    boolean activateCareUnit(UUID careUnitId);

    /** Returns the active professionals of the given care unit, ordered by display name. */
    List<Professional> findActiveProfessionalsByCareUnit(UUID careUnitId);

    /** Returns the professional with the given id, whether it is active or not. */
    Optional<Professional> findProfessionalById(UUID professionalId);
    
    /** Returns the professional linked to the given Identity user, whether it is active or not. */
    Optional<Professional> findProfessionalByUserId(UUID userId);

    /**
     * Returns the professional and locks it until the end of the transaction, so that a change based on
     * its current values does not overwrite another one.
     */
    Optional<Professional> findProfessionalForUpdate(UUID professionalId);

    /**
     * Returns up to {@code limit} active and inactive professionals ordered by display name, after skipping
     * {@code offset}. Professionals with the same name keep a stable order between pages.
     */
    List<Professional> findProfessionals(int limit, long offset);

    /** Returns the number of active and inactive professionals. */
    long countProfessionals();

    /**
     * Inserts a new professional.
     *
     * @throws ProfessionalUserTakenException when the user is already linked to another professional
     */
    void insertProfessional(Professional professional);

    /**
     * Saves the care unit and display name of an existing professional. The active flag is not written,
     * so an update cannot reactivate a professional that is being deactivated at the same time.
     */
    void updateProfessionalDetails(Professional professional);

    /** Marks the professional as inactive; returns {@code false} when it does not exist. */
    boolean deactivateProfessional(UUID professionalId);

    /** Marks the professional as active; returns {@code false} when it does not exist. */
    boolean activateProfessional(UUID professionalId);

    /** Returns the weekly schedule of the given professional, ordered by day and start time. */
    List<WeeklyScheduleEntry> findWeeklySchedule(UUID professionalId);

    /** Returns the active and inactive blocks of the professional's weekly schedule, ordered by day and start. */
    List<WorkingSchedule> findSchedulesOfProfessional(UUID professionalId);

    /**
     * Returns the block and locks it until the end of the transaction, so that a change based on its
     * current values does not overwrite another one.
     */
    Optional<WorkingSchedule> findScheduleForUpdate(UUID scheduleId);

    /** Inserts a new block of a weekly schedule. */
    void insertSchedule(WorkingSchedule schedule);

    /** Saves the day, start, end and active flag of an existing block. */
    void updateSchedule(WorkingSchedule schedule);

    /** Returns the institutional closed dates between {@code from} and {@code to}, both included. */
    Set<LocalDate> findClosedDates(LocalDate from, LocalDate to);

    /** Returns every closed day, ordered by date. */
    List<ClosedDay> findAllClosedDays();

    /** Returns the closed days between {@code from} and {@code to}, both included, ordered by date. */
    List<ClosedDay> findClosedDaysBetween(LocalDate from, LocalDate to);

    /** Returns the closed day with the given id. */
    Optional<ClosedDay> findClosedDay(UUID closedDayId);

    /**
     * Inserts a closed day.
     *
     * @throws ClosedDayAlreadyExistsException when the date is already closed
     */
    void insertClosedDay(ClosedDay closedDay);

    /** Deletes the closed day with the given id. */
    void deleteClosedDay(UUID closedDayId);
}
