package ec.edu.uce.hospitaldia.scheduling.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.edu.uce.hospitaldia.scheduling.domain.AvailabilityCalculator;
import ec.edu.uce.hospitaldia.scheduling.domain.TimeSlot;
import ec.edu.uce.hospitaldia.scheduling.domain.WorkingHours;
import ec.edu.uce.hospitaldia.shared.error.ResourceNotFoundException;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ListAvailableSlotsTests {

    private static final LocalDate MONDAY_14 = LocalDate.of(2026, 12, 14);
    private static final Clock MONDAY_AT_SIX = Clock.fixed(local(6, 0), ZoneOffset.UTC);
    private static final UUID PROFESSIONAL = UUID.randomUUID();
    private static final List<WorkingHours> MONDAY_MORNING =
            List.of(new WorkingHours(DayOfWeek.MONDAY, LocalTime.of(7, 30), LocalTime.of(9, 0)));

    @Test
    void listsTheFreeSlotsOfTheProfessionalScheduleUsingTheBackendClock() {
        ListAvailableSlots useCase = new ListAvailableSlots(
                id -> MONDAY_MORNING, (from, to) -> Set.of(), (id, from, to) -> List.of(), MONDAY_AT_SIX);

        assertThat(useCase.forProfessional(PROFESSIONAL)).extracting(TimeSlot::start).containsExactly(
                local(7, 30), local(7, 45), local(8, 0), local(8, 15), local(8, 30), local(8, 45));
    }

    @Test
    void closedDaysFromTheirPortAreExcluded() {
        ListAvailableSlots useCase = new ListAvailableSlots(
                id -> MONDAY_MORNING, (from, to) -> Set.of(MONDAY_14), (id, from, to) -> List.of(), MONDAY_AT_SIX);

        assertThat(useCase.forProfessional(PROFESSIONAL)).isEmpty();
    }

    @Test
    void occupiedSlotsFromTheirPortAreExcluded() {
        TimeSlot occupied = new TimeSlot(local(8, 0), local(8, 15));
        ListAvailableSlots useCase = new ListAvailableSlots(
                id -> MONDAY_MORNING, (from, to) -> Set.of(), (id, from, to) -> List.of(occupied), MONDAY_AT_SIX);

        assertThat(useCase.forProfessional(PROFESSIONAL)).extracting(TimeSlot::start)
                .hasSize(5)
                .doesNotContain(local(8, 0));
    }

    @Test
    void professionalWithoutScheduleHasNoSlots() {
        ListAvailableSlots useCase = new ListAvailableSlots(
                id -> List.of(), (from, to) -> Set.of(), (id, from, to) -> List.of(), MONDAY_AT_SIX);

        assertThat(useCase.forProfessional(PROFESSIONAL)).isEmpty();
    }

    @Test
    void unknownProfessionalIsNotFound() {
        ListAvailableSlots useCase = new ListAvailableSlots(
                id -> {
                    throw new ResourceNotFoundException("Professional " + id + " not found");
                },
                (from, to) -> Set.of(), (id, from, to) -> List.of(), MONDAY_AT_SIX);

        assertThatThrownBy(() -> useCase.forProfessional(PROFESSIONAL))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private static Instant local(int hour, int minute) {
        return LocalDateTime.of(MONDAY_14, LocalTime.of(hour, minute))
                .atZone(AvailabilityCalculator.INSTITUTION_ZONE)
                .toInstant();
    }
}