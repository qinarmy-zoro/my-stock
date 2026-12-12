package io.zoro.stock.support;

import io.zoro.stock.domain.Exchange;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;

/// 公告 PDF 对象存储接口。
public interface DisclosureStorage {

    /// 上传 PDF 并返回对象路径。
    ///
    /// 对象路径由实现内部生成。
    ///
    /// @param exchange         交易所
    /// @param code             股票代码
    /// @param announcementDate 公告日期
    /// @param fileHash         PDF 的 SHA-256
    /// @param content          PDF 内容
    /// @param contentType      下载响应中的 Content-Type
    /// @return bucket 内的对象路径
    String upload(Exchange exchange, String code, LocalDate announcementDate,
                  String fileHash, byte[] content, @Nullable String contentType);

}
