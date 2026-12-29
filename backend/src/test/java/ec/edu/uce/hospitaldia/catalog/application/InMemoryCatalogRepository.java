package ec.edu.uce.hospitaldia.catalog.application;

import ec.edu.uce.hospitaldia.catalog.domain.CareUnit;
import ec.edu.uce.hospitaldia.catalog.domain.Professional;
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
    public List<WeeklyScheduleEntry> findWeeklySchedule(UUID professionalId) {
        return List.copyOf(schedules.getOrDefault(professionalId, List.of()));
    }

    @Override
    public Set<LocalDate> findClosedDates(LocalDate from, LocalDate to) {
        return Set.of(); // the application tests have no closed days
    }
}
