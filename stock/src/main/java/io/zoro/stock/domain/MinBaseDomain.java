package io.zoro.stock.domain;

import io.army.annotation.Column;
import io.army.annotation.MappedSuperclass;
import io.army.pojo.FieldAccessPojo;

import java.time.LocalDateTime;

/// Minimal base domain class providing the **`createTime`** managed field.
///
/// <p>All Army domain entities in the stock module extend this class (directly or transitively)
/// to inherit the `createTime` column, which is automatically managed by the framework
/// and never updatable.</p>
///
/// <p>The `SNOWFLAKE8` constant is the fully-qualified class name of the 8-byte Snowflake ID
/// generator shared by all stock domains.</p>
///
/// ### Inheritance Hierarchy
/// ```
/// MinBaseDomain<T>           → createTime
///   └─ BaseDomain<T>         → + updateTime, version
///       └─ concrete entity
/// ```
///
/// ### Field access
/// Army 的字段访问器沿继承链逐级收集 public 字段，遇到未实现 {@link FieldAccessPojo}
/// 的父类即停止；因此基类同样实现该接口，保证 `createTime/updateTime/version` 可读写。
///
/// @param <T> the concrete domain type for fluent setter chaining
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
