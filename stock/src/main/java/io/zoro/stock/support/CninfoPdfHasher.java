package io.zoro.stock.support;

import org.jspecify.annotations.Nullable;

import java.time.LocalDate;

/// 巨潮公告 PDF 下载与哈希接口。
public interface CninfoPdfHasher {

    /// 下载公告 PDF 并返回文件内容和 SHA-256。
    ///
    /// @param detailUrl        巨潮公告详情页链接
    /// @param announcementDate 公告日期
    /// @return PDF 内容和 64 位十六进制 SHA-256
    /// @throws IllegalStateException 链接无法解析、下载失败或 PDF 为空时抛出
    PdfContent download(String detailUrl, LocalDate announcementDate);

    /// 下载后的 PDF 内容、SHA-256 和响应 Content-Type。
    record PdfContent(byte[] content, String sha256, @Nullable String contentType) {
    }

}
