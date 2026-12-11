package io.zoro.stock.support;

import org.jspecify.annotations.Nullable;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/// 同步服务共用的交易日辅助方法。
///
/// 这里刻意只按周末判断，不使用交易所节假日日历。
public abstract class DateUtils {

    /// A 股 15:00 收盘，数据在一小时后完整。
    private static final LocalTime CUTOFF = LocalTime.of(16, 0);

    private DateUtils() {
        throw new UnsupportedOperationException();
    }

    /// 返回日线数据已完整的最新工作日。
    ///
    /// 仅当今天是工作日且当前时间在 16:00 及之后时才包含今天，
    /// 否则返回上一个工作日。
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

    public static boolean isAfterMarketClose(LocalTime time) {
        return time.isAfter(CUTOFF);
    }

    public static boolean isNeedSavePullLog(LocalDateTime now) {
        return isWeekend(now.toLocalDate()) || isAfterMarketClose(now.toLocalTime());
    }

    public static boolean isWeekdayAfterLastTradeDate(LocalDate date, @Nullable LocalDate lastTradeDate) {
        if (lastTradeDate == null || lastTradeDate.getDayOfWeek() != DayOfWeek.FRIDAY) {
            return false;
        }

        return switch (date.getDayOfWeek()) {
            case SATURDAY -> date.minusDays(1).equals(lastTradeDate);
            case SUNDAY -> date.minusDays(2).equals(lastTradeDate);
            default -> false;
        };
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
