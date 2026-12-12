package io.zoro.stock.support;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;


/// 默认公告文件存储实现。
@Component("disclosureFileStore")
public class DefaultDisclosureFileStore implements DisclosureFileStore {

    private static final Logger LOG = LoggerFactory.getLogger(DefaultDisclosureFileStore.class);

    private final CninfoPdfHasher pdfHasher;

    private final DisclosureStorage disclosureStorage;

    public DefaultDisclosureFileStore(CninfoPdfHasher pdfHasher,
                                      DisclosureStorage disclosureStorage) {
        this.pdfHasher = pdfHasher;
        this.disclosureStorage = disclosureStorage;
    }

    @Override
    public StoredFile store(AkDisclosureReportInfo row) {
        final CninfoPdfHasher.PdfContent pdf;
        try {
            LOG.debug("从数据源下载 公告: {} {} 公告日[{}] {} ...",
                    row.exchange, row.code, row.announcementDate, row.url);

            pdf = this.pdfHasher.download(row.url, row.announcementDate);
            row.contentType = pdf.contentType();

            LOG.debug("从数据源下载 公告: {} {} 公告日[{}] {} 完成，SHA-256[{}]",
                    row.exchange, row.code, row.announcementDate, row.url, pdf.sha256());
        } catch (RuntimeException e) {
            LOG.warn("从数据源下载 公告 失败: {} {} 公告日[{}] {}",
                    row.exchange, row.code, row.announcementDate, row.url, e);
            return new StoredFile(null, null);
        }

        final String objectName;
        try {
            objectName = this.disclosureStorage.upload(row.exchange, row.code,
                    row.announcementDate, pdf.sha256(), pdf.content(), pdf.contentType());
        } catch (RuntimeException e) {
            LOG.warn("上传公告到对象存储失败: {} {} 公告日[{}] SHA-256[{}]",
                    row.exchange, row.code, row.announcementDate, pdf.sha256(), e);
            return new StoredFile(pdf.sha256(), null);
        }

        return new StoredFile(pdf.sha256(), objectName);
    }


}
