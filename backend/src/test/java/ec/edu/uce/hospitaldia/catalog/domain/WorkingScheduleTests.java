package ec.edu.uce.hospitaldia.catalog.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class WorkingScheduleTests {

    private static WorkingSchedule block(DayOfWeek day, String start, String end) {
        return new WorkingSchedule(
                UUID.randomUUID(), UUID.randomUUID(), day, LocalTime.parse(start), LocalTime.parse(end), true);
    }

    @ParameterizedTest
    @EnumSource(value = DayOfWeek.class, names = {"MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY"})
    void aBlockFromOpeningToClosingIsAcceptedOnWeekdays(DayOfWeek day) {
        WorkingSchedule schedule = block(day, "07:30", "16:00");

        assertThat(schedule.day()).isEqualTo(day);
        assertThat(schedule.active()).isTrue();
    }

    @ParameterizedTest
    @EnumSource(value = DayOfWeek.class, names = {"SATURDAY", "SUNDAY"})
    void weekendDaysAreRejected(DayOfWeek day) {
        assertThatThrownBy(() -> block(day, "08:00", "10:00"))
                .isInstanceOf(ScheduleOutsideInstitutionalHoursException.class)
                .hasMessage("day must be from Monday to Friday");
    }

    @ParameterizedTest
    @CsvSource({"07:15, 08:00", "07:00, 07:30", "15:00, 16:15", "16:00, 16:30"})
    void blocksOutsideTheInstitutionalHoursAreRejected(String start, String end) {
        assertThatThrownBy(() -> block(DayOfWeek.MONDAY, start, end))
                .isInstanceOf(ScheduleOutsideInstitutionalHoursException.class)
                .hasMessage("the block must be between 07:30 and 16:00");
    }

    @ParameterizedTest
    @CsvSource({"10:00, 09:00", "09:00, 09:00"})
    void aBlockMustStartBeforeItEnds(String start, String end) {
        assertThatThrownBy(() -> block(DayOfWeek.MONDAY, start, end))
                .isInstanceOf(ScheduleOutsideInstitutionalHoursException.class)
                .hasMessage("start must be before end");
    }

    @ParameterizedTest
    @CsvSource({"08:10, 09:00", "08:00, 09:05", "08:00:30, 09:00"})
    void timesOffTheFifteenMinuteGridAreRejected(String start, String end) {
        assertThatThrownBy(() -> block(DayOfWeek.MONDAY, start, end))
                .isInstanceOf(ScheduleOutsideInstitutionalHoursException.class)
                .hasMessage("start and end must be on the 15-minute grid");
    }

    @Test
    void deactivateReturnsAnInactiveCopyAndKeepsTheOriginal() {
        WorkingSchedule original = block(DayOfWeek.TUESDAY, "08:00", "12:00");

        WorkingSchedule deactivated = original.deactivate();

        assertThat(deactivated.active()).isFalse();
        assertThat(deactivated).usingRecursiveComparison().ignoringFields("active").isEqualTo(original);
        assertThat(original.active()).isTrue();
    }

    @Test
    void referencesAndTimesAreRequired() {
        LocalTime start = LocalTime.of(8, 0);
        LocalTime end = LocalTime.of(9, 0);

        assertThatThrownBy(() -> new WorkingSchedule(UUID.randomUUID(), null, DayOfWeek.MONDAY, start, end, true))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("professionalId must not be null");
        assertThatThrownBy(() -> new WorkingSchedule(UUID.randomUUID(), UUID.randomUUID(), null, start, end, true))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("day must not be null");
    }
}
