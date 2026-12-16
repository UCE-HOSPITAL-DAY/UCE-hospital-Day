package ec.edu.uce.hospitaldia.scheduling.domain;

import static java.time.DayOfWeek.MONDAY;
import static java.time.DayOfWeek.SATURDAY;
import static java.time.DayOfWeek.TUESDAY;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class AvailabilityCalculatorTests {

    private static final LocalDate MONDAY_14 = LocalDate.of(2026, 12, 14);

    private final AvailabilityCalculator calculator = new AvailabilityCalculator();

    @Test
    void offersSlotsFromOpeningAtSevenThirtyToTheLastOneEndingAtFour() {
        List<TimeSlot> slots = calculator.calculateAvailableSlots(
                local(MONDAY_14, 6, 0), List.of(hours(MONDAY, 7, 0, 17, 0)), Set.of(), List.of());

        assertThat(slots).hasSize(34);
        assertThat(slots.getFirst().start()).isEqualTo(local(MONDAY_14, 7, 30));
        assertThat(slots.getLast().start()).isEqualTo(local(MONDAY_14, 15, 45));
        assertThat(slots.getLast().end()).isEqualTo(local(MONDAY_14, 16, 0));
    }

    @Test
    void offersOnlyStartsBetweenOneAndTwentyFourHoursAheadInclusive() {
        List<TimeSlot> slots = calculator.calculateAvailableSlots(
                local(MONDAY_14, 9, 0),
                List.of(hours(MONDAY, 7, 30, 16, 0), hours(TUESDAY, 7, 30, 16, 0)),
                Set.of(), List.of());

        assertThat(slots.getFirst().start()).isEqualTo(local(MONDAY_14, 10, 0));
        assertThat(slots.getLast().start()).isEqualTo(local(MONDAY_14.plusDays(1), 9, 0));
    }

    @Test
    void excludesAnOccupiedSlotButKeepsTheAdjacentOnes() {
        TimeSlot occupied = new TimeSlot(local(MONDAY_14, 8, 0), local(MONDAY_14, 8, 15));

        List<TimeSlot> slots = calculator.calculateAvailableSlots(
                local(MONDAY_14, 6, 0), List.of(hours(MONDAY, 7, 30, 9, 0)), Set.of(), List.of(occupied));

        assertThat(slots).extracting(TimeSlot::start).containsExactly(
                local(MONDAY_14, 7, 30), local(MONDAY_14, 7, 45),
                local(MONDAY_14, 8, 15), local(MONDAY_14, 8, 30), local(MONDAY_14, 8, 45));
    }

    @Test
    void offersNothingOnAClosedDay() {
        List<TimeSlot> slots = calculator.calculateAvailableSlots(
                local(MONDAY_14, 6, 0), List.of(hours(MONDAY, 7, 30, 16, 0)), Set.of(MONDAY_14), List.of());

        assertThat(slots).isEmpty();
    }

    @Test
    void offersNothingOnAWeekend() {
        LocalDate saturday = LocalDate.of(2026, 12, 12);

        List<TimeSlot> slots = calculator.calculateAvailableSlots(
                local(saturday, 6, 0), List.of(hours(SATURDAY, 7, 30, 16, 0)), Set.of(), List.of());

        assertThat(slots).isEmpty();
    }

    private static Instant local(LocalDate day, int hour, int minute) {
        return LocalDateTime.of(day, LocalTime.of(hour, minute))
                .atZone(AvailabilityCalculator.INSTITUTION_ZONE)
                .toInstant();
    }

    private static WorkingHours hours(DayOfWeek day, int fromHour, int fromMinute, int toHour, int toMinute) {
        return new WorkingHours(day, LocalTime.of(fromHour, fromMinute), LocalTime.of(toHour, toMinute));
    }
}