package io.zoro.stock.dao;

import io.zoro.stock.domain.PullType;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;

public interface DataPullLogDao extends BaseDao {

    boolean existsPullLog(PullType pullType);

    @Nullable
    LocalDate lastDateOfDate(LocalDate date, PullType pullType);

}
