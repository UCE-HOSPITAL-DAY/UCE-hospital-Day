package ec.edu.uce.hospitaldia.catalog.infrastructure;

import static ec.edu.uce.hospitaldia.catalog.infrastructure.CatalogFixtures.insertCareUnit;
import static ec.edu.uce.hospitaldia.catalog.infrastructure.CatalogFixtures.insertProfessional;
import static ec.edu.uce.hospitaldia.catalog.infrastructure.CatalogFixtures.insertSchedule;
import static ec.edu.uce.hospitaldia.catalog.infrastructure.CatalogFixtures.setTariff;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.edu.uce.hospitaldia.backend.BackendApplication;
import ec.edu.uce.hospitaldia.catalog.application.ClosedDayAlreadyExistsException;
import ec.edu.uce.hospitaldia.catalog.application.DuplicateCareUnitNameException;
import ec.edu.uce.hospitaldia.catalog.application.ProfessionalUserTakenException;
import ec.edu.uce.hospitaldia.catalog.application.WeeklyScheduleEntry;
import ec.edu.uce.hospitaldia.catalog.domain.CareUnit;
import ec.edu.uce.hospitaldia.catalog.domain.ClosedDay;
import ec.edu.uce.hospitaldia.catalog.domain.Professional;
import ec.edu.uce.hospitaldia.catalog.domain.ServiceTariff;
import ec.edu.uce.hospitaldia.catalog.domain.WorkingSchedule;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Integration tests for {@link JdbcCatalogRepository} against PostgreSQL 15 in a container. Each
 * test runs in a transaction that is rolled back, so its rows do not leak into the others.
 */
@JdbcTest(properties = "spring.flyway.enabled=true")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ContextConfiguration(classes = BackendApplication.class)
@Import(JdbcCatalogRepository.class)
@ActiveProfiles("test")
@Testcontainers
class JdbcCatalogRepositoryTests {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:15-alpine");

    @Autowired
    private JdbcCatalogRepository repository;

    @Autowired
    private JdbcClient jdbc;

    @Test
    void activeCareUnitsAreListedByNameAndInactiveOnesAreSkipped() {
        UUID dental = insertCareUnit(jdbc, "Zz Odontología", true);
        UUID general = insertCareUnit(jdbc, "Zz Medicina General", true);
        UUID closed = insertCareUnit(jdbc, "Zz Cerrada", false);

        assertThat(repository.findActiveCareUnits()).extracting(CareUnit::id)
                .containsSubsequence(general, dental)
                .doesNotContain(closed);
    }

    @Test
    void careUnitCanBeFoundByIdEvenWhenInactive() {
        UUID inactive = insertCareUnit(jdbc, "Zz Cerrada", false);

        assertThat(repository.findCareUnitById(inactive)).get().extracting(CareUnit::active).isEqualTo(false);
        assertThat(repository.findCareUnitById(UUID.randomUUID())).isEmpty();
    }

    @Test
    void careUnitsAreReadWithAndWithoutTariff() {
        UUID priced = insertCareUnit(jdbc, "Zz Medicina General", true);
        UUID unpriced = insertCareUnit(jdbc, "Zz Psicología", true);
        setTariff(jdbc, priced, 1500, "USD");
        ServiceTariff tariff = new ServiceTariff(1500, "USD");

        assertThat(repository.findCareUnitById(priced).orElseThrow().tariff()).contains(tariff);
        assertThat(repository.findCareUnitById(unpriced).orElseThrow().tariff()).isEmpty();
        assertThat(repository.findActiveCareUnits())
                .filteredOn(unit -> unit.id().equals(priced) || unit.id().equals(unpriced))
                .extracting(CareUnit::tariff)
                .containsExactly(Optional.of(tariff), Optional.empty());
    }

    @Test
    void insertedCareUnitsAreReadBackWithAndWithoutTariff() {
        CareUnit priced = careUnit("Zz Medicina General", Optional.of(new ServiceTariff(1500, "USD")));
        CareUnit unpriced = careUnit("Zz Psicología", Optional.empty());

        repository.insertCareUnit(priced);
        repository.insertCareUnit(unpriced);

        assertThat(repository.findCareUnitById(priced.id())).contains(priced);
        assertThat(repository.findCareUnitById(unpriced.id())).contains(unpriced);
    }

    @Test
    void updateSavesTheDetailsAndSetsChangesOrRemovesTheTariff() {
        CareUnit original = careUnit("Zz Medicina General", Optional.empty());
        CareUnit other = careUnit("Zz Psicología", Optional.of(new ServiceTariff(900, "USD")));
        repository.insertCareUnit(original);
        repository.insertCareUnit(other);

        for (Optional<ServiceTariff> tariff : List.of(
                Optional.of(new ServiceTariff(1500, "USD")),
                Optional.of(new ServiceTariff(2500, "USD")),
                Optional.<ServiceTariff>empty())) {
            CareUnit updated =
                    new CareUnit(original.id(), "Zz Odontología", "Consulta dental", "DENTAL", true, tariff);
            repository.updateCareUnitDetails(updated);
            assertThat(repository.findCareUnitById(original.id())).contains(updated);
        }
        assertThat(repository.findCareUnitById(other.id())).contains(other);
    }

    @Test
    void deactivationKeepsTheRowAndALaterUpdateDoesNotReactivateIt() {
        CareUnit unit = careUnit("Zz Medicina General", Optional.of(new ServiceTariff(1500, "USD")));
        repository.insertCareUnit(unit);

        assertThat(repository.deactivateCareUnit(unit.id())).isTrue();
        assertThat(repository.deactivateCareUnit(unit.id())).isTrue();
        repository.updateCareUnitDetails(unit); // read as active before the deactivation

        assertThat(repository.findCareUnitById(unit.id())).contains(unit.deactivate());
        assertThat(repository.deactivateCareUnit(UUID.randomUUID())).isFalse();
    }

    @Test
    void activationRestoresAnInactiveUnit() {
        CareUnit unit = careUnit("Zz Medicina General", Optional.of(new ServiceTariff(1500, "USD")));
        repository.insertCareUnit(unit);
        repository.deactivateCareUnit(unit.id());

        assertThat(repository.activateCareUnit(unit.id())).isTrue();

        assertThat(repository.findCareUnitForUpdate(unit.id())).contains(unit);
        assertThat(repository.activateCareUnit(UUID.randomUUID())).isFalse();
        assertThat(repository.findCareUnitForUpdate(UUID.randomUUID())).isEmpty();
    }

    @Test
    void pagesListActiveAndInactiveUnitsByName() {
        long before = repository.countCareUnits();
        UUID third = insertCareUnit(jdbc, "Zz C", true);
        UUID first = insertCareUnit(jdbc, "Zz A", false);
        UUID second = insertCareUnit(jdbc, "Zz B", true);

        assertThat(repository.countCareUnits()).isEqualTo(before + 3);
        assertThat(repository.findCareUnits(2, before)).extracting(CareUnit::id).containsExactly(first, second);
        assertThat(repository.findCareUnits(2, before + 2)).extracting(CareUnit::id).containsExactly(third);
    }

    @Test
    void insertingARepeatedNameIsReportedAsADuplicate() {
        repository.insertCareUnit(careUnit("Zz Medicina General", Optional.empty()));

        assertThatThrownBy(() -> repository.insertCareUnit(careUnit("Zz Medicina General", Optional.empty())))
                .isInstanceOf(DuplicateCareUnitNameException.class);
    }

    @Test
    void renamingToARepeatedNameIsReportedAsADuplicate() {
        repository.insertCareUnit(careUnit("Zz Medicina General", Optional.empty()));
        CareUnit dental = careUnit("Zz Odontología", Optional.empty());
        repository.insertCareUnit(dental);

        assertThatThrownBy(() -> repository.updateCareUnitDetails(
                        new CareUnit(dental.id(), "Zz Medicina General", "", "DENTAL", true)))
                .isInstanceOf(DuplicateCareUnitNameException.class);
    }

    @Test
    void insertedProfessionalIsReadBackAndLocked() {
        Professional ana = professional(insertCareUnit(jdbc, "Zz Medicina General", true), "Ana Torres");

        repository.insertProfessional(ana);

        assertThat(repository.findProfessionalById(ana.id())).contains(ana);
        assertThat(repository.findProfessionalForUpdate(ana.id())).contains(ana);
        assertThat(repository.findProfessionalForUpdate(UUID.randomUUID())).isEmpty();
    }

    @Test
    void insertingAUserLinkedToAnotherProfessionalIsReportedAsTaken() {
        UUID general = insertCareUnit(jdbc, "Zz Medicina General", true);
        Professional ana = professional(general, "Ana Torres");
        repository.insertProfessional(ana);
        repository.deactivateProfessional(ana.id()); // an inactive professional still keeps the user

        assertThatThrownBy(() -> repository.insertProfessional(
                        new Professional(UUID.randomUUID(), ana.userId(), general, "Luis Vera", true)))
                .isInstanceOf(ProfessionalUserTakenException.class);
    }

    @Test
    void updateSavesTheUnitAndNameWithoutReactivatingTheProfessional() {
        UUID general = insertCareUnit(jdbc, "Zz Medicina General", true);
        UUID dental = insertCareUnit(jdbc, "Zz Odontología", true);
        Professional ana = professional(general, "Ana Torres");
        Professional luis = professional(general, "Luis Vera");
        repository.insertProfessional(ana);
        repository.insertProfessional(luis);
        repository.deactivateProfessional(ana.id());

        // Built from the data read before the deactivation, so it still says active.
        Professional changed = new Professional(ana.id(), ana.userId(), dental, "Ana Torres Vega", true);
        repository.updateProfessionalDetails(changed);

        assertThat(repository.findProfessionalById(ana.id())).contains(changed.deactivate());
        assertThat(repository.findProfessionalById(luis.id())).contains(luis);
    }

    @Test
    void professionalCanBeDeactivatedAndActivatedAgain() {
        Professional ana = professional(insertCareUnit(jdbc, "Zz Medicina General", true), "Ana Torres");
        repository.insertProfessional(ana);

        assertThat(repository.deactivateProfessional(ana.id())).isTrue();
        assertThat(repository.findProfessionalById(ana.id())).contains(ana.deactivate());

        assertThat(repository.activateProfessional(ana.id())).isTrue();
        assertThat(repository.findProfessionalById(ana.id())).contains(ana);

        assertThat(repository.deactivateProfessional(UUID.randomUUID())).isFalse();
        assertThat(repository.activateProfessional(UUID.randomUUID())).isFalse();
    }

    @Test
    void pagesListActiveAndInactiveProfessionalsByNameWithoutRepeatingAny() {
        UUID general = insertCareUnit(jdbc, "Zz Medicina General", true);
        long before = repository.countProfessionals();
        UUID last = insertProfessional(jdbc, general, "Zz C", true);
        UUID first = insertProfessional(jdbc, general, "Zz A", false);
        UUID sameName = insertProfessional(jdbc, general, "Zz B", true);
        UUID otherSameName = insertProfessional(jdbc, general, "Zz B", true);

        assertThat(repository.countProfessionals()).isEqualTo(before + 4);
        List<UUID> firstPage = ids(repository.findProfessionals(2, before));
        List<UUID> secondPage = ids(repository.findProfessionals(2, before + 2));
        assertThat(firstPage).hasSize(2).startsWith(first);
        assertThat(secondPage).hasSize(2).endsWith(last);
        assertThat(List.of(firstPage.get(1), secondPage.get(0)))
                .containsExactlyInAnyOrder(sameName, otherSameName);
    }

    @Test
    void insertedScheduleIsReadBackAndLocked() {
        UUID ana = insertProfessional(jdbc, insertCareUnit(jdbc, "Zz Medicina General", true), "Ana Torres", true);
        WorkingSchedule monday = schedule(ana, DayOfWeek.MONDAY, "07:30", "12:00", true);

        repository.insertSchedule(monday);

        assertThat(repository.findScheduleForUpdate(monday.id())).contains(monday);
        assertThat(repository.findSchedulesOfProfessional(ana)).containsExactly(monday);
        assertThat(repository.findScheduleForUpdate(UUID.randomUUID())).isEmpty();
    }

    @Test
    void updateSavesTheDayTimesAndActiveFlagOfThatBlockOnly() {
        UUID ana = insertProfessional(jdbc, insertCareUnit(jdbc, "Zz Medicina General", true), "Ana Torres", true);
        WorkingSchedule monday = schedule(ana, DayOfWeek.MONDAY, "07:30", "12:00", true);
        WorkingSchedule friday = schedule(ana, DayOfWeek.FRIDAY, "12:00", "16:00", true);
        repository.insertSchedule(monday);
        repository.insertSchedule(friday);

        WorkingSchedule changed = new WorkingSchedule(
                monday.id(), ana, DayOfWeek.TUESDAY, LocalTime.of(8, 0), LocalTime.of(10, 30), false);
        repository.updateSchedule(changed);

        assertThat(repository.findScheduleForUpdate(monday.id())).contains(changed);
        assertThat(repository.findScheduleForUpdate(friday.id())).contains(friday);
    }

    @Test
    void schedulesOfAProfessionalIncludeInactiveBlocksByDayAndStart() {
        UUID general = insertCareUnit(jdbc, "Zz Medicina General", true);
        UUID ana = insertProfessional(jdbc, general, "Ana Torres", true);
        UUID luis = insertProfessional(jdbc, general, "Luis Vera", true);
        WorkingSchedule wednesday = schedule(ana, DayOfWeek.WEDNESDAY, "07:30", "12:00", true);
        WorkingSchedule mondayAfternoon = schedule(ana, DayOfWeek.MONDAY, "12:00", "16:00", false);
        WorkingSchedule mondayMorning = schedule(ana, DayOfWeek.MONDAY, "07:30", "12:00", true);
        for (WorkingSchedule block : List.of(wednesday, mondayAfternoon, mondayMorning,
                schedule(luis, DayOfWeek.MONDAY, "07:30", "12:00", true))) {
            repository.insertSchedule(block);
        }

        assertThat(repository.findSchedulesOfProfessional(ana))
                .containsExactly(mondayMorning, mondayAfternoon, wednesday);
    }

    @Test
    void aDeactivatedBlockIsNoLongerPartOfTheAvailableSchedule() {
        UUID ana = insertProfessional(jdbc, insertCareUnit(jdbc, "Zz Medicina General", true), "Ana Torres", true);
        WorkingSchedule monday = schedule(ana, DayOfWeek.MONDAY, "07:30", "12:00", true);
        repository.insertSchedule(monday);

        repository.updateSchedule(monday.deactivate());

        assertThat(repository.findWeeklySchedule(ana)).isEmpty();
        assertThat(repository.findSchedulesOfProfessional(ana)).containsExactly(monday.deactivate());
    }

    private static WorkingSchedule schedule(
            UUID professionalId, DayOfWeek day, String start, String end, boolean active) {
        return new WorkingSchedule(
                UUID.randomUUID(), professionalId, day, LocalTime.parse(start), LocalTime.parse(end), active);
    }

    private static Professional professional(UUID careUnitId, String displayName) {
        return new Professional(UUID.randomUUID(), UUID.randomUUID(), careUnitId, displayName, true);
    }

    private static List<UUID> ids(List<Professional> professionals) {
        return professionals.stream().map(Professional::id).toList();
    }

    private static CareUnit careUnit(String name, Optional<ServiceTariff> tariff) {
        return new CareUnit(UUID.randomUUID(), name, "Consulta", "CONSULTATION", true, tariff);
    }

    @Test
    void activeProfessionalsAreListedByNameForTheirUnitOnly() {
        UUID general = insertCareUnit(jdbc, "Zz Medicina General", true);
        UUID dental = insertCareUnit(jdbc, "Zz Odontología", true);
        UUID vera = insertProfessional(jdbc, general, "Luis Vera", true);
        UUID torres = insertProfessional(jdbc, general, "Ana Torres", true);
        insertProfessional(jdbc, general, "Inactivo", false);
        insertProfessional(jdbc, dental, "Sofía Mena", true);

        assertThat(repository.findActiveProfessionalsByCareUnit(general))
                .extracting(Professional::id)
                .containsExactly(torres, vera);
    }

    @Test
    void professionalCanBeFoundByIdEvenWhenInactive() {
        UUID general = insertCareUnit(jdbc, "Zz Medicina General", true);
        UUID inactive = insertProfessional(jdbc, general, "Inactivo", false);

        assertThat(repository.findProfessionalById(inactive)).get().extracting(Professional::active).isEqualTo(false);
        assertThat(repository.findProfessionalById(UUID.randomUUID())).isEmpty();
    }

    @Test
    void professionalCanBeFoundByUserEvenWhenInactive() {
        UUID general = insertCareUnit(jdbc, "Zz Medicina General", true);
        UUID inactive = insertProfessional(jdbc, general, "Inactivo", false);
        UUID userId = repository.findProfessionalById(inactive).orElseThrow().userId();

        assertThat(repository.findProfessionalByUserId(userId)).get().extracting(Professional::id).isEqualTo(inactive);
        assertThat(repository.findProfessionalByUserId(UUID.randomUUID())).isEmpty();
    }

    @Test
    void weeklyScheduleIsOrderedByDayAndStartTime() {
        UUID general = insertCareUnit(jdbc, "Zz Medicina General", true);
        UUID ana = insertProfessional(jdbc, general, "Ana Torres", true);
        insertSchedule(jdbc, ana, 3, LocalTime.of(7, 30), LocalTime.of(12, 0));
        insertSchedule(jdbc, ana, 1, LocalTime.of(12, 0), LocalTime.of(16, 0));
        insertSchedule(jdbc, ana, 1, LocalTime.of(7, 30), LocalTime.of(10, 0));

        assertThat(repository.findWeeklySchedule(ana)).containsExactly(
                new WeeklyScheduleEntry(DayOfWeek.MONDAY, LocalTime.of(7, 30), LocalTime.of(10, 0)),
                new WeeklyScheduleEntry(DayOfWeek.MONDAY, LocalTime.of(12, 0), LocalTime.of(16, 0)),
                new WeeklyScheduleEntry(DayOfWeek.WEDNESDAY, LocalTime.of(7, 30), LocalTime.of(12, 0)));
    }
    @Test
    void inactiveScheduleBlocksAreIgnored() {
        UUID general = insertCareUnit(jdbc, "Zz Medicina General", true);
        UUID ana = insertProfessional(jdbc, general, "Ana Torres", true);
        insertSchedule(jdbc, ana, 1, LocalTime.of(7, 30), LocalTime.of(12, 0));
        insertSchedule(jdbc, ana, 2, LocalTime.of(7, 30), LocalTime.of(12, 0), false);

        assertThat(repository.findWeeklySchedule(ana)).containsExactly(
                new WeeklyScheduleEntry(DayOfWeek.MONDAY, LocalTime.of(7, 30), LocalTime.of(12, 0)));
    }

    @Test
    void closedDaysAreSavedListedByDateFoundAndDeleted() {
        ClosedDay later = new ClosedDay(UUID.randomUUID(), LocalDate.of(2099, 6, 2), "Mantenimiento");
        ClosedDay earlier = new ClosedDay(UUID.randomUUID(), LocalDate.of(2099, 6, 1), "");
        repository.insertClosedDay(later);
        repository.insertClosedDay(earlier);

        assertThat(repository.findAllClosedDays()).containsSubsequence(earlier, later);
        assertThat(repository.findClosedDay(later.id())).contains(later);
        assertThat(repository.findClosedDates(LocalDate.of(2099, 6, 1), LocalDate.of(2099, 6, 30)))
                .containsExactlyInAnyOrder(earlier.date(), later.date());

        repository.deleteClosedDay(later.id());

        assertThat(repository.findClosedDay(later.id())).isEmpty();
        assertThat(repository.findClosedDay(earlier.id())).contains(earlier);
    }

    @Test
    void closedDaysBetweenIncludesBothEndsAndIsOrderedByDate() {
        ClosedDay last = new ClosedDay(UUID.randomUUID(), LocalDate.of(2098, 3, 31), "");
        ClosedDay first = new ClosedDay(UUID.randomUUID(), LocalDate.of(2098, 3, 1), "Feriado");
        repository.insertClosedDay(last);
        repository.insertClosedDay(first);
        repository.insertClosedDay(new ClosedDay(UUID.randomUUID(), LocalDate.of(2098, 4, 1), ""));

        assertThat(repository.findClosedDaysBetween(LocalDate.of(2098, 3, 1), LocalDate.of(2098, 3, 31)))
                .containsExactly(first, last);
    }

    @Test
    void theSameDateCannotBeClosedTwice() {
        repository.insertClosedDay(new ClosedDay(UUID.randomUUID(), LocalDate.of(2099, 7, 1), ""));

        ClosedDay sameDate = new ClosedDay(UUID.randomUUID(), LocalDate.of(2099, 7, 1), "");

        assertThatThrownBy(() -> repository.insertClosedDay(sameDate))
                .isInstanceOf(ClosedDayAlreadyExistsException.class);
    }
}

