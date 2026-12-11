package io.zoro.stock.dao;

import io.zoro.stock.domain.PullType;

import java.time.LocalDate;

public interface DataPullLogDao extends BaseDao {

    boolean existsPullLog(LocalDate date, PullType pullType);

    boolean notNeedPull(LocalDate date, PullType pullType);

}
