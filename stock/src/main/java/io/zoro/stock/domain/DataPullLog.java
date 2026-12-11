package io.zoro.stock.domain;

import io.army.annotation.*;
import io.army.generator.snowflake.Snowflake8Generator;
import io.army.pojo.FieldAccessPojo;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Table(name = "data_pull_log",
        indexes = @Index(name = "${DEFAULT_VALUE}", unique = true, fieldList = {"date", "pullType"}),
        immutable = true, comment = "数据拉取日志")
public class DataPullLog implements FieldAccessPojo {

    @Generator(value = MinBaseDomain.SNOWFLAKE8,
            params = @Param(name = Snowflake8Generator.START_TIME, value = "1796905468477"))
    @Column
    public long id;

    @Column
    public LocalDateTime createTime;

    @Column(notNull = true, comment = "拉取日期 ")
    public LocalDate date;

    @Column(notNull = true, comment = "拉取类型")
    public PullType pullType;


}
