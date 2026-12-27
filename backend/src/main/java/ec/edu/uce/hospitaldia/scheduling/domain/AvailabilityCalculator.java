package ec.edu.uce.hospitaldia.scheduling.domain;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * Calculates the free 15-minute appointment slots of a professional (BR-01 to BR-03, BR-05, BR-11
 * and BR-13 to BR-15).
 *
 * <p>It only reports availability: it reserves nothing, and booking must validate the slot again.
 * Patient limits (BR-04) are checked when booking, as refined by the Product Owner in DP-122.
 */
public final class AvailabilityCalculator {

    public static final ZoneId INSTITUTION_ZONE = ZoneId.of("America/Guayaquil");
    public static final Duration SLOT_DURATION = TimeSlot.DURATION;

    private static final LocalTime OPENING = LocalTime.of(7, 30);
    private static final LocalTime CLOSING = LocalTime.of(16, 0);
    private static final Duration MIN_NOTICE = Duration.ofHours(1);
    private static final Duration MAX_NOTICE = Duration.ofHours(24);

    /** Returns true when a slot that starts at {@code start} can be booked at {@code now} (BR-05). */
    public static boolean isWithinBookingWindow(Instant now, Instant start) {
        return !start.isBefore(now.plus(MIN_NOTICE)) && !start.isAfter(now.plus(MAX_NOTICE));
    }

    /**
     * Returns the free slots, ordered by start time.
     *
     * @param now current instant, taken from the backend clock
     * @param schedule weekly working hours of the professional
     * @param closedDates institutional closed days (America/Guayaquil dates)
     * @param occupied active reservations of the professional
     */
    public List<TimeSlot> calculateAvailableSlots(
            Instant now, List<WorkingHours> schedule, Set<LocalDate> closedDates, List<TimeSlot> occupied) {
        Objects.requireNonNull(now, "now must not be null");
        Objects.requireNonNull(schedule, "schedule must not be null");
        Objects.requireNonNull(closedDates, "closedDates must not be null");
        Objects.requireNonNull(occupied, "occupied must not be null");

        Instant earliest = now.plus(MIN_NOTICE);
        Instant latest = now.plus(MAX_NOTICE);
        LocalDate firstDay = LocalDate.ofInstant(earliest, INSTITUTION_ZONE);
        LocalDate lastDay = LocalDate.ofInstant(latest, INSTITUTION_ZONE);

        TreeSet<Instant> freeStarts = new TreeSet<>();
        for (LocalDate day = firstDay; !day.isAfter(lastDay); day = day.plusDays(1)) {
            if (isWeekend(day) || closedDates.contains(day)) {
                continue;
            }
            for (WorkingHours hours : schedule) {
                if (hours.day() != day.getDayOfWeek()) {
                    continue;
                }
                LocalTime from = hours.start().isAfter(OPENING) ? hours.start() : OPENING;
                LocalTime to = hours.end().isBefore(CLOSING) ? hours.end() : CLOSING;
                if (!from.isBefore(to)) {
                    continue;
                }
                for (LocalTime time = alignToGrid(from);
                        !time.plus(SLOT_DURATION).isAfter(to);
                        time = time.plus(SLOT_DURATION)) {
                    Instant start = day.atTime(time).atZone(INSTITUTION_ZONE).toInstant();
                    if (!isWithinBookingWindow(now, start)) {
                        continue;
                    }
                    TimeSlot slot = new TimeSlot(start, start.plus(SLOT_DURATION));
                    if (occupied.stream().noneMatch(slot::overlaps)) {
                        freeStarts.add(start);
                    }
                }
            }
        }
        return freeStarts.stream().map(start -> new TimeSlot(start, start.plus(SLOT_DURATION))).toList();
    }

    private static boolean isWeekend(LocalDate day) {
        DayOfWeek dayOfWeek = day.getDayOfWeek();
        return dayOfWeek == DayOfWeek.SATURDAY || dayOfWeek == DayOfWeek.SUNDAY;
    }

    /** Moves a time forward to the next quarter hour of the common grid (07:40 becomes 07:45). */
    private static LocalTime alignToGrid(LocalTime time) {
        int minutes = time.getHour() * 60 + time.getMinute();
        int aligned = (minutes + 14) / 15 * 15;
        return LocalTime.MIN.plusMinutes(aligned);
    }
}