package ec.edu.uce.hospitaldia.catalog.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.edu.uce.hospitaldia.catalog.domain.CareUnit;
import ec.edu.uce.hospitaldia.catalog.domain.ClosedDay;
import ec.edu.uce.hospitaldia.catalog.domain.Professional;
import ec.edu.uce.hospitaldia.catalog.domain.ServiceTariff;
import ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CatalogQueriesTests {

    private InMemoryCatalogRepository repository;
    private CatalogQueries queries;

    @BeforeEach
    void setUp() {
        repository = new InMemoryCatalogRepository();
        queries = new CatalogQueries(repository);
    }

    @Test
    void activeCareUnitsExcludesInactiveOnes() {
        CareUnit general = repository.add(unit("Medicina General"));
        repository.add(unit("Odontología").deactivate());

        assertThat(queries.activeCareUnits())
                .containsExactly(new CareUnitSummary(general.id(), "Medicina General", "Consulta", "CONSULTATION"));
    }

    @Test
    void activeCareUnitsIsEmptyWhenNothingIsActive() {
        repository.add(unit("Odontología").deactivate());

        assertThat(queries.activeCareUnits()).isEmpty();
    }

    @Test
    void activeProfessionalsOfReturnsOnlyActiveProfessionalsOfThatUnit() {
        CareUnit general = repository.add(unit("Medicina General"));
        CareUnit dental = repository.add(unit("Odontología"));
        Professional ana = repository.add(professional(general, "Dra. Ana Torres"));
        repository.add(professional(general, "Dr. Luis Vera").deactivate());
        repository.add(professional(dental, "Dra. Sofía Mena"));

        assertThat(queries.activeProfessionalsOf(general.id()))
                .containsExactly(new ProfessionalSummary(ana.id(), general.id(), "Dra. Ana Torres"));
    }

    @Test
    void serviceTariffIsReturnedOnlyWhenConfigured() {
        CareUnit priced = repository.add(pricedUnit("Medicina General"));
        CareUnit unpriced = repository.add(unit("Psicología"));

        assertThat(queries.serviceTariffOf(priced.id())).contains(new ConfiguredTariff(1500, "USD"));
        assertThat(queries.serviceTariffOf(unpriced.id())).isEmpty();
    }

    @Test
    void serviceTariffOfAnUnknownOrInactiveCareUnitIsNotFound() {
        CareUnit inactive = repository.add(pricedUnit("Nutrición").deactivate());

        assertThatThrownBy(() -> queries.serviceTariffOf(UUID.randomUUID()))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> queries.serviceTariffOf(inactive.id()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void unknownCareUnitIsNotFound() {
        assertThatThrownBy(() -> queries.activeProfessionalsOf(UUID.randomUUID()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void inactiveCareUnitIsNotFoundEvenWhenItHasActiveProfessionals() {
        CareUnit inactive = repository.add(unit("Odontología").deactivate());
        repository.add(professional(inactive, "Dra. Sofía Mena"));

        assertThatThrownBy(() -> queries.activeProfessionalsOf(inactive.id()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private static final WeeklyScheduleEntry MONDAY_MORNING =
            new WeeklyScheduleEntry(DayOfWeek.MONDAY, LocalTime.of(7, 30), LocalTime.of(12, 0));

    @Test
    void weeklyScheduleOfAnActiveProfessionalIsReturned() {
        CareUnit general = repository.add(unit("Medicina General"));
        Professional ana = repository.add(professional(general, "Dra. Ana Torres"));
        repository.addSchedule(ana.id(), MONDAY_MORNING);

        assertThat(queries.weeklyScheduleOf(ana.id())).containsExactly(MONDAY_MORNING);
    }

    @Test
    void inactiveProfessionalHasNoSchedule() {
        CareUnit general = repository.add(unit("Medicina General"));
        Professional luis = repository.add(professional(general, "Dr. Luis Vera").deactivate());
        repository.addSchedule(luis.id(), MONDAY_MORNING);

        assertThat(queries.weeklyScheduleOf(luis.id())).isEmpty();
    }

    @Test
    void professionalOfAnInactiveCareUnitHasNoSchedule() {
        CareUnit closed = repository.add(unit("Nutrición").deactivate());
        Professional fabian = repository.add(professional(closed, "Lic. Fabián Ríos"));
        repository.addSchedule(fabian.id(), MONDAY_MORNING);

        assertThat(queries.weeklyScheduleOf(fabian.id())).isEmpty();
    }

    @Test
    void unknownProfessionalIsNotFound() {
        assertThatThrownBy(() -> queries.weeklyScheduleOf(UUID.randomUUID()))
                .isInstanceOf(ResourceNotFoundException.class);
    }
    
    @Test
    void userIdOfProfessionalIncludesInactiveProfessionals() {
        CareUnit general = repository.add(unit("Medicina General"));
        Professional luis = repository.add(professional(general, "Dr. Luis Vera").deactivate());

        assertThat(queries.userIdOfProfessional(luis.id())).contains(luis.userId());
    }

    @Test
    void userIdOfAnUnknownProfessionalIsEmpty() {
        assertThat(queries.userIdOfProfessional(UUID.randomUUID())).isEmpty();
    }

    @Test
    void professionalIdOfUserIncludesInactiveProfessionals() {
        CareUnit general = repository.add(unit("Medicina General"));
        Professional luis = repository.add(professional(general, "Dr. Luis Vera").deactivate());

        assertThat(queries.professionalIdOfUser(luis.userId())).contains(luis.id());
    }

    @Test
    void professionalIdOfAUserWhoIsNotAProfessionalIsEmpty() {
        assertThat(queries.professionalIdOfUser(UUID.randomUUID())).isEmpty();
    }

    @Test
    void closedDaysBetweenReturnsOnlyTheDateAndDescriptionOfTheRangeInDateOrder() {
        repository.insertClosedDay(new ClosedDay(UUID.randomUUID(), LocalDate.of(2027, 1, 4), ""));
        repository.insertClosedDay(new ClosedDay(UUID.randomUUID(), LocalDate.of(2027, 1, 1), "Año Nuevo"));
        repository.insertClosedDay(new ClosedDay(UUID.randomUUID(), LocalDate.of(2027, 2, 1), "Fuera del rango"));

        assertThat(queries.closedDaysBetween(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 31)))
                .containsExactly(
                        new ClosedDayNotice(LocalDate.of(2027, 1, 1), "Año Nuevo"),
                        new ClosedDayNotice(LocalDate.of(2027, 1, 4), ""));
    }
        private static CareUnit unit(String name) {
        return new CareUnit(UUID.randomUUID(), name, "Consulta", "CONSULTATION", true);
    }

    private static CareUnit pricedUnit(String name) {
        return new CareUnit(UUID.randomUUID(), name, "Consulta", "CONSULTATION", true,
                Optional.of(new ServiceTariff(1500, "USD")));
    }

    private static Professional professional(CareUnit unit, String displayName) {
        return new Professional(UUID.randomUUID(), UUID.randomUUID(), unit.id(), displayName, true);
    }
}
