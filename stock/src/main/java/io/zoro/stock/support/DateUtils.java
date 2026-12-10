package io.zoro.stock.support;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;

/// Trading-day helpers shared by the synchronization services.
///
/// This intentionally uses only weekends, not an exchange holiday calendar.
public abstract class DateUtils {

    /// A-share market closes at 15:00; data is complete one hour later.
    private static final LocalTime CUTOFF = LocalTime.of(16, 0);

    private DateUtils() {
        throw new UnsupportedOperationException();
    }

    /// Return the latest weekday whose daily data is complete.
    ///
    /// Today is included only when it is a weekday and the current time is at or
    /// after 16:00. Otherwise the previous weekday is returned.
    public static LocalDate lastCompletedTradeDate() {
        final LocalDate today;
        today = LocalDate.now();

        final LocalDate endDate;
        if (isWeekend(today) || LocalTime.now().isBefore(CUTOFF)) {
            endDate = previousWeekday(today);
        } else {
            endDate = today;
        }

        return endDate;
    }


    public static boolean isWeekend(LocalDate date) {
        final DayOfWeek dayOfWeek;
        dayOfWeek = date.getDayOfWeek();

        return dayOfWeek == DayOfWeek.SATURDAY || dayOfWeek == DayOfWeek.SUNDAY;
    }

    /// @see DateUtils#lastCompletedTradeDate
    private static LocalDate previousWeekday(LocalDate date) {
        LocalDate previous;
        previous = date.minusDays(1);

        while (isWeekend(previous)) {
            previous = previous.minusDays(1);
        } // loop

        return previous;
    }

}
