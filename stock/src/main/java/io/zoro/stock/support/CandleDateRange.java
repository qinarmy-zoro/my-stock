package io.zoro.stock.support;

import java.time.LocalDate;

/// 单只股票日线请求的闭区间。
public record CandleDateRange(LocalDate startDate, LocalDate endDate) {


    public boolean isRange() {
        return this.startDate.isBefore(this.endDate);
    }
}
