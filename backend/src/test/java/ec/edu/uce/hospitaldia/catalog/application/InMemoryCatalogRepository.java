package ec.edu.uce.hospitaldia.catalog.application;

import ec.edu.uce.hospitaldia.catalog.domain.CareUnit;
import ec.edu.uce.hospitaldia.catalog.domain.ClosedDay;
import ec.edu.uce.hospitaldia.catalog.domain.Professional;
import ec.edu.uce.hospitaldia.catalog.domain.WorkingSchedule;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** In-memory fake of {@link CatalogRepository} for the application tests. */
class InMemoryCatalogRepository implements CatalogRepository {

    private final List<CareUnit> careUnits = new ArrayList<>();
    private final List<Professional> professionals = new ArrayList<>();
    private final Map<UUID, List<WeeklyScheduleEntry>> schedules = new HashMap<>();
    private final List<WorkingSchedule> workingSchedules = new ArrayList<>();
    private final List<ClosedDay> closedDays = new ArrayList<>();
    CareUnit add(CareUnit careUnit) {
        careUnits.add(careUnit);
        return careUnit;
    }

    Professional add(Professional professional) {
        professionals.add(professional);
        return professional;
    }

    @Override
    public List<CareUnit> findActiveCareUnits() {
        return careUnits.stream().filter(CareUnit::active).sorted(Comparator.comparing(CareUnit::name)).toList();
    }

    @Override
    public Optional<CareUnit> findCareUnitById(UUID careUnitId) {
        return careUnits.stream().filter(unit -> unit.id().equals(careUnitId)).findFirst();
    }

    @Override
    public Optional<CareUnit> findCareUnitForUpdate(UUID careUnitId) {
        return findCareUnitById(careUnitId);
    }

    @Override
    public List<CareUnit> findCareUnits(int limit, long offset) {
        return careUnits.stream().sorted(Comparator.comparing(CareUnit::name)).skip(offset).limit(limit).toList();
    }

    @Override
    public long countCareUnits() {
        return careUnits.size();
    }

    @Override
    public void insertCareUnit(CareUnit careUnit) {
        requireUniqueName(careUnit);
        careUnits.add(careUnit);
    }

    @Override
    public void updateCareUnitDetails(CareUnit careUnit) {
        requireUniqueName(careUnit);
        careUnits.replaceAll(unit -> unit.id().equals(careUnit.id())
                ? new CareUnit(unit.id(), careUnit.name(), careUnit.description(), careUnit.type(),
                        unit.active(), careUnit.tariff())
                : unit);
    }

    @Override
    public boolean deactivateCareUnit(UUID careUnitId) {
        boolean exists = findCareUnitById(careUnitId).isPresent();
        careUnits.replaceAll(unit -> unit.id().equals(careUnitId) ? unit.deactivate() : unit);
        return exists;
    }

    @Override
    public boolean activateCareUnit(UUID careUnitId) {
        boolean exists = findCareUnitById(careUnitId).isPresent();
        careUnits.replaceAll(unit -> unit.id().equals(careUnitId)
                ? new CareUnit(unit.id(), unit.name(), unit.description(), unit.type(), true, unit.tariff())
                : unit);
        return exists;
    }

    private void requireUniqueName(CareUnit careUnit) {
        if (careUnits.stream().anyMatch(
                unit -> unit.name().equals(careUnit.name()) && !unit.id().equals(careUnit.id()))) {
            throw new DuplicateCareUnitNameException(careUnit.name(), null);
        }
    }

    @Override
    public List<Professional> findActiveProfessionalsByCareUnit(UUID careUnitId) {
        return professionals.stream()
                .filter(professional -> professional.careUnitId().equals(careUnitId) && professional.active())
                .sorted(Comparator.comparing(Professional::displayName))
                .toList();
    }

    void addSchedule(UUID professionalId, WeeklyScheduleEntry entry) {
        schedules.computeIfAbsent(professionalId, id -> new ArrayList<>()).add(entry);
    }

    @Override
    public Optional<Professional> findProfessionalById(UUID professionalId) {
        return professionals.stream().filter(professional -> professional.id().equals(professionalId)).findFirst();
    }

    @Override
    public Optional<Professional> findProfessionalByUserId(UUID userId) {
        return professionals.stream().filter(professional -> professional.userId().equals(userId)).findFirst();
    }

    @Override
    public Optional<Professional> findProfessionalForUpdate(UUID professionalId) {
        return findProfessionalById(professionalId);
    }

    @Override
    public List<Professional> findProfessionals(int limit, long offset) {
        return professionals.stream()
                .sorted(Comparator.comparing(Professional::displayName).thenComparing(Professional::id))
                .skip(offset)
                .limit(limit)
                .toList();
    }

    @Override
    public long countProfessionals() {
        return professionals.size();
    }

    @Override
    public void insertProfessional(Professional professional) {
        if (findProfessionalByUserId(professional.userId()).isPresent()) {
            throw new ProfessionalUserTakenException(professional.userId(), null);
        }
        professionals.add(professional);
    }

    @Override
    public void updateProfessionalDetails(Professional professional) {
        professionals.replaceAll(current -> current.id().equals(professional.id())
                ? new Professional(current.id(), current.userId(), professional.careUnitId(),
                        professional.displayName(), current.active())
                : current);
    }

    @Override
    public boolean deactivateProfessional(UUID professionalId) {
        return setActive(professionalId, false);
    }

    @Override
    public boolean activateProfessional(UUID professionalId) {
        return setActive(professionalId, true);
    }

    private boolean setActive(UUID professionalId, boolean active) {
        boolean exists = findProfessionalById(professionalId).isPresent();
        professionals.replaceAll(current -> current.id().equals(professionalId)
                ? new Professional(current.id(), current.userId(), current.careUnitId(), current.displayName(), active)
                : current);
        return exists;
    }

    @Override
    public List<WeeklyScheduleEntry> findWeeklySchedule(UUID professionalId) {
        return List.copyOf(schedules.getOrDefault(professionalId, List.of()));
    }

    @Override
    public List<WorkingSchedule> findSchedulesOfProfessional(UUID professionalId) {
        return workingSchedules.stream()
                .filter(schedule -> schedule.professionalId().equals(professionalId))
                .sorted(Comparator.comparing(WorkingSchedule::day)
                        .thenComparing(WorkingSchedule::start)
                        .thenComparing(WorkingSchedule::id))
                .toList();
    }

    @Override
    public Optional<WorkingSchedule> findScheduleForUpdate(UUID scheduleId) {
        return workingSchedules.stream().filter(schedule -> schedule.id().equals(scheduleId)).findFirst();
    }

    @Override
    public void insertSchedule(WorkingSchedule schedule) {
        workingSchedules.add(schedule);
    }

    @Override
    public void updateSchedule(WorkingSchedule schedule) {
        workingSchedules.replaceAll(current -> current.id().equals(schedule.id()) ? schedule : current);
    }

    @Override
    public Set<LocalDate> findClosedDates(LocalDate from, LocalDate to) {
        return Set.of(); // the application tests have no closed days
    }

    @Override
    public List<ClosedDay> findAllClosedDays() {
        return closedDays.stream().sorted(Comparator.comparing(ClosedDay::date)).toList();
    }

    @Override
    public List<ClosedDay> findClosedDaysBetween(LocalDate from, LocalDate to) {
        return findAllClosedDays().stream()
                .filter(closedDay -> !closedDay.date().isBefore(from) && !closedDay.date().isAfter(to))
                .toList();
    }

    @Override
    public Optional<ClosedDay> findClosedDay(UUID closedDayId) {
        return closedDays.stream().filter(closedDay -> closedDay.id().equals(closedDayId)).findFirst();
    }

    @Override
    public void insertClosedDay(ClosedDay closedDay) {
        if (closedDays.stream().anyMatch(existing -> existing.date().equals(closedDay.date()))) {
            throw new ClosedDayAlreadyExistsException(closedDay.date(), null);
        }
        closedDays.add(closedDay);
    }

    @Override
    public void deleteClosedDay(UUID closedDayId) {
        closedDays.removeIf(closedDay -> closedDay.id().equals(closedDayId));
    }
}
