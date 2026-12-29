package ec.edu.uce.hospitaldia.catalog.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.edu.uce.hospitaldia.catalog.domain.Professional;
import ec.edu.uce.hospitaldia.catalog.domain.WorkingSchedule;
import ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ScheduleAdministrationQueriesTests {

    private final InMemoryCatalogRepository repository = new InMemoryCatalogRepository();
    private final ScheduleAdministrationQueries queries = new ScheduleAdministrationQueries(repository);

    private final Professional ana = repository.add(
            new Professional(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), "Dra. Ana Torres", true));

    @Test
    void listsActiveAndInactiveBlocksByDayAndStart() {
        WorkingSchedule wednesday = add(ana.id(), DayOfWeek.WEDNESDAY, "07:30", true);
        WorkingSchedule mondayAfternoon = add(ana.id(), DayOfWeek.MONDAY, "12:00", false);
        WorkingSchedule mondayMorning = add(ana.id(), DayOfWeek.MONDAY, "07:30", true);
        add(UUID.randomUUID(), DayOfWeek.MONDAY, "07:30", true);

        assertThat(queries.schedulesOf(ana.id())).containsExactly(
                ScheduleDetails.from(mondayMorning),
                ScheduleDetails.from(mondayAfternoon),
                ScheduleDetails.from(wednesday));
    }

    @Test
    void aProfessionalWithoutBlocksHasAnEmptySchedule() {
        assertThat(queries.schedulesOf(ana.id())).isEmpty();
    }

    @Test
    void anUnknownProfessionalIsNotFound() {
        UUID missing = UUID.randomUUID();

        assertThatThrownBy(() -> queries.schedulesOf(missing))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Professional " + missing + " not found");
    }

    private WorkingSchedule add(UUID professionalId, DayOfWeek day, String start, boolean active) {
        LocalTime from = LocalTime.parse(start);
        WorkingSchedule schedule =
                new WorkingSchedule(UUID.randomUUID(), professionalId, day, from, from.plusHours(2), active);
        repository.insertSchedule(schedule);
        return schedule;
    }
}
