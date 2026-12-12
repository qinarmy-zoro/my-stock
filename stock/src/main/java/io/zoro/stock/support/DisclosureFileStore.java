package io.zoro.stock.support;

import org.jspecify.annotations.Nullable;

/// 公告文件存储组件。
///
/// 负责从数据源下载 PDF、计算哈希，并按指定对象名上传到对象存储。
public interface DisclosureFileStore {

    /// 下载并保存一个公告文件。
    ///
    /// @param row 公告元数据
    /// @return PDF 哈希和对象路径；下载或上传失败时对应字段为 `null`
    StoredFile store(AkDisclosureReportInfo row);

    /// 已保存文件的信息。
    record StoredFile(@Nullable String fileHash, @Nullable String objectName) {
    }

}
