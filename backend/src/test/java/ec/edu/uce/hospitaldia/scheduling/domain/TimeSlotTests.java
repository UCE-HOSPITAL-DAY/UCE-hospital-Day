package ec.edu.uce.hospitaldia.scheduling.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TimeSlotTests {

    private static final Instant ON_GRID = Instant.parse("2026-12-16T13:15:00Z");

    @Test
    void acceptsFifteenMinutesStartingOnTheGrid() {
        TimeSlot slot = new TimeSlot(ON_GRID, Instant.parse("2026-12-16T13:30:00Z"));

        assertThat(slot.duration()).isEqualTo(Duration.ofMinutes(15));
    }

    @Test
    void buildsTheSlotFromItsStart() {
        assertThat(TimeSlot.startingAt(ON_GRID).end()).isEqualTo(Instant.parse("2026-12-16T13:30:00Z"));
    }

    @ParameterizedTest
    @ValueSource(ints = {14, 16, 30, 60})
    void rejectsADurationOtherThanFifteenMinutes(int minutes) {
        assertThatThrownBy(() -> new TimeSlot(ON_GRID, ON_GRID.plus(Duration.ofMinutes(minutes))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("A time slot must last exactly 15 minutes");
    }

    @Test
    void rejectsAnEndBeforeTheStart() {
        assertThatThrownBy(() -> new TimeSlot(ON_GRID, ON_GRID.minus(TimeSlot.DURATION)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"2026-12-16T13:10:00Z", "2026-12-16T13:15:30Z", "2026-12-16T13:15:00.001Z"})
    void rejectsAStartOutsideTheGrid(String start) {
        assertThatThrownBy(() -> TimeSlot.startingAt(Instant.parse(start)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("A time slot must start on the 15-minute grid in UTC");
    }

    @Test
    void adjacentSlotsDoNotOverlap() {
        TimeSlot first = TimeSlot.startingAt(ON_GRID);
        TimeSlot next = TimeSlot.startingAt(first.end());

        assertThat(first.overlaps(next)).isFalse();
        assertThat(first.overlaps(TimeSlot.startingAt(ON_GRID))).isTrue();
    }
}
