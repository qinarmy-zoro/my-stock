package io.zoro.stock.domain;

import io.army.annotation.Column;
import io.army.annotation.MappedSuperclass;
import io.army.pojo.FieldAccessPojo;

import java.time.LocalDateTime;

/// 最小基础领域类，提供 **`createTime`** 托管字段。
///
/// stock 模块中所有 Army 领域实体（直接或间接）继承本类，
/// 以继承由框架自动管理、且永不可更新的 `createTime` 列。
///
/// `SNOWFLAKE8` 常量是 8 字节 Snowflake ID 生成器的全限定类名，
/// 由所有 stock 领域共享。
///
/// ### 继承层次
/// ```
/// MinBaseDomain<T>           → createTime
///   └─ BaseDomain<T>         → + updateTime, version
///       └─ 具体实体
/// ```
///
/// ### 字段访问
/// Army 的字段访问器沿继承链逐级收集 public 字段，遇到未实现 {@link FieldAccessPojo}
/// 的父类即停止；因此基类同样实现该接口，保证 `createTime/updateTime/version` 可读写。
///
/// @param <T> 具体的领域类型，用于流式 setter 的链式调用
@MappedSuperclass
@SuppressWarnings("unchecked")
public abstract class MinBaseDomain<T extends MinBaseDomain<T>> implements FieldAccessPojo {

    protected static final String SNOWFLAKE8 = "io.army.generator.snowflake.Snowflake8Generator";

    @Column(updatable = false, comment = "创建时间")
    public LocalDateTime createTime;

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public T setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
        return (T) this;
    }
}
