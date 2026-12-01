package io.zoro.stock.domain;

import io.army.annotation.Column;
import io.army.annotation.Generator;
import io.army.annotation.Index;
import io.army.annotation.Param;
import io.army.annotation.Table;
import io.army.generator.snowflake.Snowflake8Generator;
import io.army.pojo.FieldAccessPojo;

import java.time.LocalDateTime;

/// Domain entity representing a **synchronization checkpoint**.
///
/// <p>Maps to `stock_db.stock_sync_checkpoint` with a unique composite index on
/// `(task_type, target_key)`. One row per sync unit, for example one stock for the
/// `CANDLE` task or one date for the `ANNOUNCEMENT` task.</p>
///
/// <p>The checkpoint makes every synchronization step resumable: a failed or interrupted
/// run only re-processes rows whose status is not `DONE`.</p>
///
/// @see SyncTaskType
/// @see SyncStatus
@Table(name = "stock_sync_checkpoint", catalog = "postgres", schema = "stock_db",
        indexes = {
                @Index(name = "${DEFAULT}", unique = true, fieldList = {"taskType", "targetKey"}),
                @Index(name = "${DEFAULT}", fieldList = "status")
        },
        comment = "同步断点")
public class StockSyncCheckpoint extends BaseDomain<StockSyncCheckpoint> implements FieldAccessPojo {

    @Generator(value = SNOWFLAKE8, params = @Param(name = Snowflake8Generator.START_TIME, value = "1767232600000"))
    @Column
    public long id;

    @Column(notNull = true, precision = 30, comment = "任务类型")
    public SyncTaskType taskType;

    @Column(notNull = true, precision = 64, comment = "任务目标键")
    public String targetKey;

    @Column(notNull = true, precision = 20, defaultValue = "'PENDING'", comment = "任务状态")
    public SyncStatus status;

    @Column(defaultValue = "0", comment = "总数")
    public long totalCount;

    @Column(defaultValue = "0", comment = "完成数")
    public long doneCount;

    @Column(precision = 200, comment = "断点游标")
    public String cursor;

    @Column(precision = 1000, comment = "错误信息")
    public String errorMsg;

    @Column(comment = "开始时间")
    public LocalDateTime startedTime;

    @Column(comment = "结束时间")
    public LocalDateTime finishedTime;

}
