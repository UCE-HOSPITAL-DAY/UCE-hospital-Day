package ec.edu.uce.hospitaldia.catalog.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.edu.uce.hospitaldia.catalog.domain.ClosedDay;
import ec.edu.uce.hospitaldia.catalog.domain.ClosedDayNotAllowedException;
import ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ManageClosedDaysTests {

    /** Monday 1 March 2027, 07:00 in Guayaquil. */
    private static final Instant NOW = Instant.parse("2027-03-01T12:00:00Z");
    private static final LocalDate WEDNESDAY = LocalDate.of(2027, 3, 3);

    private final InMemoryCatalogRepository repository = new InMemoryCatalogRepository();
    private final List<LocalDate> lockedDays = new ArrayList<>();
    private final ManageClosedDays manageClosedDays =
            new ManageClosedDays(repository, lockedDays::add, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void registeringLocksTheDayAndSavesIt() {
        ClosedDay closedDay = manageClosedDays.register(WEDNESDAY, "Feriado");

        assertThat(lockedDays).containsExactly(WEDNESDAY);
        assertThat(manageClosedDays.list()).containsExactly(closedDay);
    }

    @Test
    void aRejectedDateIsNeitherLockedNorSaved() {
        assertThatThrownBy(() -> manageClosedDays.register(LocalDate.of(2027, 3, 2), ""))
                .isInstanceOf(ClosedDayNotAllowedException.class);

        assertThat(lockedDays).isEmpty();
        assertThat(manageClosedDays.list()).isEmpty();
    }

    @Test
    void theSameDateCannotBeClosedTwice() {
        manageClosedDays.register(WEDNESDAY, "");

        assertThatThrownBy(() -> manageClosedDays.register(WEDNESDAY, ""))
                .isInstanceOf(ClosedDayAlreadyExistsException.class);
    }

    @Test
    void removingLocksTheDayAndDeletesIt() {
        ClosedDay closedDay = manageClosedDays.register(WEDNESDAY, "");
        lockedDays.clear();

        manageClosedDays.remove(closedDay.id());

        assertThat(lockedDays).containsExactly(WEDNESDAY);
        assertThat(manageClosedDays.list()).isEmpty();
    }

    @Test
    void aClosedDayThatHasStartedIsKept() {
        ClosedDay today = new ClosedDay(UUID.randomUUID(), LocalDate.of(2027, 3, 1), "");
        repository.insertClosedDay(today);

        assertThatThrownBy(() -> manageClosedDays.remove(today.id()))
                .isInstanceOf(ClosedDayNotAllowedException.class);

        assertThat(lockedDays).isEmpty();
        assertThat(manageClosedDays.list()).containsExactly(today);
    }

    @Test
    void removingAnUnknownClosedDayIsNotFound() {
        assertThatThrownBy(() -> manageClosedDays.remove(UUID.randomUUID()))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
