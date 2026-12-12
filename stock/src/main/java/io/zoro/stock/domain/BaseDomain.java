package io.zoro.stock.domain;

import io.army.annotation.Column;
import io.army.annotation.MappedSuperclass;

import java.time.LocalDateTime;

/// 基础领域类，继承 `MinBaseDomain`，提供 **`updateTime`** 与 **`version`** 两个托管字段。
///
/// 通过 `version` 字段提供乐观锁支持，Army 框架会在每次 UPDATE 操作时
/// 自动递增该字段。
///
/// ### 托管字段
/// | 字段         | 类型             | 行为                                  |
/// |--------------|------------------|---------------------------------------|
/// | `createTime` | `LocalDateTime`  | 继承自父类；INSERT 时自动设置          |
/// | `updateTime` | `LocalDateTime`  | INSERT 及每次 UPDATE 时自动设置        |
/// | `version`    | `int`            | UPDATE 时自动递增                     |
///
/// @param <T> 具体的领域类型，用于流式 setter 的链式调用
@MappedSuperclass
@SuppressWarnings("unchecked")
public abstract class BaseDomain<T extends BaseDomain<T>> extends MinBaseDomain<T> {

    @Column(comment = "更新时间")
    public LocalDateTime updateTime;

    @Column(defaultValue = "0", comment = "乐观锁版本")
    public int version;

    public LocalDateTime getUpdateTime() {
        return updateTime;
    }

    public T setUpdateTime(LocalDateTime updateTime) {
        this.updateTime = updateTime;
        return (T) this;
    }

    public int getVersion() {
        return version;
    }

    public T setVersion(int version) {
        this.version = version;
        return (T) this;
    }
}
