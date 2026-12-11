package io.zoro.stock.service;

import io.zoro.stock.domain.PullType;

import java.time.LocalDate;

public interface DataPullLogService extends BaseService {

    boolean existsPullLog(LocalDate date, PullType pullType);

    boolean notNeedPull(LocalDate date, PullType pullType);

    void savePullLogIfNeed(LocalDate date, PullType pullType);

}
