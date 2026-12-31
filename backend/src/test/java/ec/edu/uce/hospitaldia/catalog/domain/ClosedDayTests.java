package ec.edu.uce.hospitaldia.catalog.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ClosedDayTests {

    /** Monday 1 March 2027, 07:00 in Guayaquil. */
    private static final Instant NOW = Instant.parse("2027-03-01T12:00:00Z");
    /** Wednesday 3 March opens at 07:30 (12:30 UTC); 36 hours before is Monday 1 March, 19:30 in Guayaquil. */
    private static final LocalDate WEDNESDAY = LocalDate.of(2027, 3, 3);
    private static final Instant WEDNESDAY_DEADLINE = Instant.parse("2027-03-02T00:30:00Z");

    @Test
    void aWeekdayRegisteredInTimeKeepsItsDateAndDescription() {
        ClosedDay closedDay = ClosedDay.register(UUID.randomUUID(), WEDNESDAY, "  Feriado  ", NOW);

        assertThat(closedDay.date()).isEqualTo(WEDNESDAY);
        assertThat(closedDay.description()).isEqualTo("Feriado");
    }

    @Test
    void theDescriptionIsOptional() {
        assertThat(ClosedDay.register(UUID.randomUUID(), WEDNESDAY, null, NOW).description()).isEmpty();
    }

    @Test
    void exactlyThirtySixHoursBeforeTheOpeningIsStillAllowed() {
        assertThatCode(() -> ClosedDay.register(UUID.randomUUID(), WEDNESDAY, "", WEDNESDAY_DEADLINE))
                .doesNotThrowAnyException();
    }

    @Test
    void oneSecondAfterTheDeadlineIsRejected() {
        Instant oneSecondLate = WEDNESDAY_DEADLINE.plusSeconds(1);

        assertThatThrownBy(() -> ClosedDay.register(UUID.randomUUID(), WEDNESDAY, "", oneSecondLate))
                .isInstanceOf(ClosedDayNotAllowedException.class)
                .hasMessageContaining("36 hours");
    }

    @Test
    void tomorrowIsAlreadyTooLate() {
        assertThatThrownBy(() -> ClosedDay.register(UUID.randomUUID(), LocalDate.of(2027, 3, 2), "", NOW))
                .isInstanceOf(ClosedDayNotAllowedException.class);
    }

    @Test
    void upToTwelveMonthsAheadIsAllowedAndOneDayMoreIsRejected() {
        assertThatCode(() -> ClosedDay.register(UUID.randomUUID(), LocalDate.of(2028, 3, 1), "", NOW))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> ClosedDay.register(UUID.randomUUID(), LocalDate.of(2028, 3, 2), "", NOW))
                .isInstanceOf(ClosedDayNotAllowedException.class)
                .hasMessageContaining("12 months");
    }

    @ParameterizedTest
    @ValueSource(strings = {"2027-03-06", "2027-03-07"})
    void weekendsAreAlwaysClosedAndCannotBeRegistered(String date) {
        assertThatThrownBy(() -> ClosedDay.register(UUID.randomUUID(), LocalDate.parse(date), "", NOW))
                .isInstanceOf(ClosedDayNotAllowedException.class)
                .hasMessageContaining("Saturdays and Sundays");
    }

    @Test
    void aDescriptionLongerThanItsColumnIsRejected() {
        assertThatThrownBy(() -> ClosedDay.register(UUID.randomUUID(), WEDNESDAY, "x".repeat(501), NOW))
                .isInstanceOf(InvalidCatalogDataException.class);
    }

    @Test
    void aClosedDayCanBeRemovedOnlyBeforeItStarts() {
        assertThatCode(() -> closedDayOn(LocalDate.of(2027, 3, 2)).requireRemovable(NOW)).doesNotThrowAnyException();
        assertThatThrownBy(() -> closedDayOn(LocalDate.of(2027, 3, 1)).requireRemovable(NOW))
                .isInstanceOf(ClosedDayNotAllowedException.class);
        assertThatThrownBy(() -> closedDayOn(LocalDate.of(2027, 2, 26)).requireRemovable(NOW))
                .isInstanceOf(ClosedDayNotAllowedException.class);
    }

    private static ClosedDay closedDayOn(LocalDate date) {
        return new ClosedDay(UUID.randomUUID(), date, "");
    }
}
