package io.zoro.stock.support;

import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLDecoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;

/// 基于 JDK HttpClient 的巨潮公告 PDF 下载与哈希实现。
@Component("cninfoPdfHasher")
public class DefaultCninfoPdfHasher implements CninfoPdfHasher {

    private static final DateTimeFormatter BASIC_DATE = DateTimeFormatter.ISO_LOCAL_DATE;

    private final HttpClient httpClient;

    public DefaultCninfoPdfHasher(AkToolsProperties properties) {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(properties.connectTimeout)
                .followRedirects(HttpClient.Redirect.ALWAYS)
                .build();
    }

    @Override
    public CninfoPdfHasher.PdfContent download(String detailUrl, LocalDate announcementDate) {
        final URI pdfUri;
        pdfUri = resolvePdfUri(detailUrl, announcementDate);

        final HttpRequest request;
        request = HttpRequest.newBuilder(pdfUri).GET().build();

        try {
            final HttpResponse<InputStream> response;
            response = this.httpClient.send(request,
                    HttpResponse.BodyHandlers.ofInputStream());

            if (response.statusCode() / 100 != 2) {
                throw new IllegalStateException(String.format(
                        "CNINFO PDF download failed: HTTP %s %s", response.statusCode(), pdfUri));
            }

            final MessageDigest digest;
            digest = MessageDigest.getInstance("SHA-256");

            final ByteArrayOutputStream output;
            output = new ByteArrayOutputStream();
            final byte[] buffer;
            buffer = new byte[8192];
            try (InputStream input = response.body()) {
                int length;
                while ((length = input.read(buffer)) != -1) {
                    digest.update(buffer, 0, length);
                    output.write(buffer, 0, length);
                }
            } // loop

            final byte[] content;
            content = output.toByteArray();
            if (content.length == 0) {
                throw new IllegalStateException(String.format("CNINFO PDF is empty: %s", pdfUri));
            }

            final String contentType;
            contentType = response.headers().firstValue("Content-Type").orElse(null);

            return new CninfoPdfHasher.PdfContent(content,
                    HexFormat.of().formatHex(digest.digest()), contentType);
        } catch (IOException e) {
            throw new IllegalStateException(String.format("CNINFO PDF download failed: %s", pdfUri), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(String.format("CNINFO PDF download interrupted: %s", pdfUri), e);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is unavailable", e);
        }
    }

    /// @see DefaultCninfoPdfHasher#download
    private static URI resolvePdfUri(String detailUrl, LocalDate announcementDate) {
        final URI detailUri;
        detailUri = URI.create(detailUrl.replace(" ", "%20"));

        final String announcementId;
        announcementId = queryValue(detailUri.getRawQuery(), "announcementId");

        if (announcementId == null || announcementId.isBlank()) {
            throw new IllegalStateException(String.format("CNINFO announcementId is missing: %s", detailUrl));
        }

        final LocalDate date;
        final String timeText;
        timeText = queryValue(detailUri.getRawQuery(), "announcementTime");
        if (timeText == null || timeText.length() < 10) {
            date = announcementDate;
        } else {
            date = LocalDate.parse(timeText.substring(0, 10));
        }

        return URI.create(String.format("https://static.cninfo.com.cn/finalpage/%s/%s.PDF",
                date.format(BASIC_DATE), announcementId));
    }

    /// @see DefaultCninfoPdfHasher#resolvePdfUri
    private static String queryValue(String rawQuery, String name) {
        if (rawQuery == null || rawQuery.isEmpty()) {
            return null;
        }

        String value;
        value = null;
        for (String pair : rawQuery.split("&")) {
            final int separator;
            separator = pair.indexOf('=');

            final String key;
            if (separator < 0) {
                key = pair;
            } else {
                key = pair.substring(0, separator);
            }

            if (!name.equals(URLDecoder.decode(key, StandardCharsets.UTF_8))) {
                continue;
            }

            if (separator >= 0) {
                value = URLDecoder.decode(pair.substring(separator + 1), StandardCharsets.UTF_8);
            }
            break;
        } // loop

        return value;
    }

}
