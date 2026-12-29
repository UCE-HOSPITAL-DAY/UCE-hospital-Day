package ec.edu.uce.hospitaldia.catalog.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.edu.uce.hospitaldia.catalog.domain.Professional;
import ec.edu.uce.hospitaldia.catalog.domain.ScheduleOutsideInstitutionalHoursException;
import ec.edu.uce.hospitaldia.catalog.domain.WorkingSchedule;
import ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ManageSchedulesTests {

    private static final LocalTime EIGHT = LocalTime.of(8, 0);
    private static final LocalTime TEN = LocalTime.of(10, 0);
    private static final LocalTime NOON = LocalTime.of(12, 0);

    private final InMemoryCatalogRepository repository = new InMemoryCatalogRepository();
    private final ManageSchedules manageSchedules = new ManageSchedules(repository);

    private final Professional ana = repository.add(professional("Dra. Ana Torres", true));

    @Test
    void createsAnActiveBlockForTheProfessional() {
        ScheduleDetails created = create(DayOfWeek.MONDAY, EIGHT, NOON);

        assertThat(created).isEqualTo(
                new ScheduleDetails(created.id(), ana.id(), DayOfWeek.MONDAY, EIGHT, NOON, true));
        assertThat(saved(created.id())).isEqualTo(
                new WorkingSchedule(created.id(), ana.id(), DayOfWeek.MONDAY, EIGHT, NOON, true));
    }

    @Test
    void anInactiveProfessionalCanStillGetABlock() {
        Professional inactive = repository.add(professional("Dr. Luis Vera", false));

        ScheduleDetails created =
                manageSchedules.create(inactive.id(), new NewSchedule(DayOfWeek.FRIDAY, EIGHT, NOON));

        assertThat(created.professionalId()).isEqualTo(inactive.id());
    }

    @Test
    void createForAMissingProfessionalIsNotFoundAndSavesNothing() {
        UUID missing = UUID.randomUUID();

        assertThatThrownBy(() -> manageSchedules.create(missing, new NewSchedule(DayOfWeek.MONDAY, EIGHT, NOON)))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Professional " + missing + " not found");

        assertThat(repository.findSchedulesOfProfessional(missing)).isEmpty();
    }

    @Test
    void createRejectsABlockOutsideTheInstitutionalHoursAndSavesNothing() {
        assertThatThrownBy(() -> create(DayOfWeek.SATURDAY, EIGHT, NOON))
                .isInstanceOf(ScheduleOutsideInstitutionalHoursException.class);

        assertThat(repository.findSchedulesOfProfessional(ana.id())).isEmpty();
    }

    @Test
    void changeKeepsTheValuesThatAreNotSent() {
        UUID id = create(DayOfWeek.MONDAY, EIGHT, NOON).id();

        ScheduleDetails changed = manageSchedules.change(id, new ScheduleChanges(null, null, TEN, null));

        assertThat(changed).isEqualTo(new ScheduleDetails(id, ana.id(), DayOfWeek.MONDAY, EIGHT, TEN, true));
        assertThat(saved(id).end()).isEqualTo(TEN);
    }

    @Test
    void changeChecksTheResultingBlockAndSavesNothingWhenItBreaksTheHours() {
        UUID id = create(DayOfWeek.MONDAY, EIGHT, NOON).id();
        WorkingSchedule before = saved(id);

        // Only the start is sent, but the block it produces (13:00 to 12:00) is not valid.
        assertThatThrownBy(() -> manageSchedules.change(id, new ScheduleChanges(null, LocalTime.of(13, 0), null, null)))
                .isInstanceOf(ScheduleOutsideInstitutionalHoursException.class)
                .hasMessage("start must be before end");

        assertThat(saved(id)).isEqualTo(before);
    }

    @Test
    void deactivationKeepsTheDataAndActivationRestoresIt() {
        UUID id = create(DayOfWeek.TUESDAY, EIGHT, NOON).id();
        WorkingSchedule before = saved(id);

        manageSchedules.change(id, new ScheduleChanges(null, null, null, false));
        assertThat(saved(id)).isEqualTo(before.deactivate());

        manageSchedules.change(id, new ScheduleChanges(null, null, null, true));
        assertThat(saved(id)).isEqualTo(before);
    }

    @Test
    void changingAMissingBlockIsNotFound() {
        UUID missing = UUID.randomUUID();

        assertThatThrownBy(() -> manageSchedules.change(missing, new ScheduleChanges(null, null, null, false)))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Schedule " + missing + " not found");
    }

    private ScheduleDetails create(DayOfWeek day, LocalTime start, LocalTime end) {
        return manageSchedules.create(ana.id(), new NewSchedule(day, start, end));
    }

    private WorkingSchedule saved(UUID scheduleId) {
        return repository.findScheduleForUpdate(scheduleId).orElseThrow();
    }

    private static Professional professional(String displayName, boolean active) {
        return new Professional(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), displayName, active);
    }
}
