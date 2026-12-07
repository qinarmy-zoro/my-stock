package io.zoro.stock.support;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/// AKTools 响应行的容错读取工具。
///
/// 上游列名与取值格式随 akshare 版本变化，这里的读取方法统一按“候选列名 + 宽松解析”
/// 处理：取不到或解析失败一律返回 `null`，由调用方按缺失值处理。
///
/// ## 使用示例
/// ```java
/// String code = AkToolsRowReader.str(row, "code", "股票代码", "证券代码");
/// BigDecimal price = AkToolsRowReader.decimal(row, "发行价", "value");
/// ```
///
/// ## 注意事项
/// - 本类只做读取与格式清洗，不校验业务含义，也不抛解析异常；
/// - 所有方法都是无状态静态方法，可安全并发调用；
/// - `abstract` + private 构造器保证不可实例化、不可继承。
public abstract class AkToolsRowReader {

    private static final Logger LOG = LoggerFactory.getLogger(AkToolsRowReader.class);

    private static final DateTimeFormatter DATE_TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final DateTimeFormatter DATE_TIME_MINUTE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private static final List<DateTimeFormatter> DATE_TIME_FORMATTERS =
            List.of(DATE_TIME_FMT, DATE_TIME_MINUTE_FMT);

    private AkToolsRowReader() {
        throw new UnsupportedOperationException();
    }

    /// 按候选列名顺序读取第一个非占位字符串值。
    ///
    /// **注意事项**：
    /// - 跳过空白、`None`（忽略大小写）、`-`、`--` 这几种占位值；
    /// - 返回值已 `trim`；全部候选都缺失时返回 `null`，而不是空字符串；
    /// - `row` 不能为 `null`，`names` 不能为 `null`（允许为空数组）。
    ///
    /// @param row   上游返回的单行数据
    /// @param names 候选列名，按优先级排列
    /// @return 第一个有效值，全部缺失时为 `null`
    public static @Nullable String str(Map<String, Object> row, String... names) {
        String result;
        result = null;

        for (String name : names) {
            if (result != null) {
                break;
            }

            final Object value;
            value = row.get(name);

            if (value == null) {
                continue;
            }

            final String text;
            text = String.valueOf(value).trim();

            if (!text.isEmpty() && !"None".equalsIgnoreCase(text) && !"-".equals(text) && !"--".equals(text)) {
                result = text;
            }
        } // loop

        return result;
    }

    /// 按候选列名读取 `BigDecimal` 值。
    ///
    /// **注意事项**：
    /// - 百分比按原值返回（`12.5%` -> `12.5`），不会除以 100；
    /// - 文本无法解析为数字时返回 `null`，由调用方按缺失值处理，不抛异常；
    /// - 只做字符串清洗，不做单位换算。
    ///
    /// @param row   上游返回的单行数据
    /// @param names 候选列名，按优先级排列
    /// @return 解析后的数值，缺失或无法解析时为 `null`
    public static @Nullable BigDecimal decimal(Map<String, Object> row, String... names) {
        final String text;
        text = str(row, names);

        if (text == null) {
            return null;
        }

        final String cleaned;
        cleaned = text.replace(",", "")
                .replace("%", "")
                .replace("元", "")
                .replace("股", "")
                .replace("万元", "0000")
                .trim();

        BigDecimal parsed;
        parsed = null;

        try {
            parsed = new BigDecimal(cleaned);
        } catch (NumberFormatException e) {
            LOG.debug("cannot parse decimal '{}'", text);
        }

        return parsed;
    }

    /// 按候选列名读取 `LocalDate` 值。
    ///
    /// **注意事项**：
    /// - 解析失败返回 `null`，不抛异常；
    /// - 只识别公历日期，不做时区转换。
    ///
    /// @param row   上游返回的单行数据
    /// @param names 候选列名，按优先级排列
    /// @return 解析后的日期，缺失或无法解析时为 `null`
    public static @Nullable LocalDate date(Map<String, Object> row, String... names) {
        final String text;
        text = str(row, names);

        if (text == null) {
            return null;
        }

        final String normalized;
        if (text.length() >= 10) {
            normalized = text.substring(0, 10);
        } else {
            normalized = text;
        }

        LocalDate parsed;
        parsed = null;

        try {
            if (normalized.length() == 8 && normalized.chars().allMatch(Character::isDigit)) {
                parsed = LocalDate.parse(normalized, DateTimeFormatter.BASIC_ISO_DATE);
            } else {
                parsed = LocalDate.parse(normalized.replace('/', '-'), DATE_FMT);
            }
        } catch (RuntimeException e) {
            LOG.debug("cannot parse date '{}'", text);
        }

        return parsed;
    }

    /// 按候选列名读取 `LocalDateTime` 值。
    ///
    /// **注意事项**：
    /// - 支持 `yyyy-MM-dd HH:mm:ss`、`yyyy-MM-dd HH:mm`，以及只有日期（补 `00:00`）三种形态；
    /// - `/` 会先归一化为 `-`；解析失败返回 `null`，不抛异常；
    /// - 不处理时区偏移，带 `+08:00` 的文本会退化为当天 `00:00`。
    ///
    /// @param row   上游返回的单行数据
    /// @param names 候选列名，按优先级排列
    /// @return 解析后的日期时间，缺失或无法解析时为 `null`
    public static @Nullable LocalDateTime dateTime(Map<String, Object> row, String... names) {
        final String text;
        text = str(row, names);

        if (text == null) {
            return null;
        }

        final String normalized;
        normalized = text.replace('/', '-').trim();

        LocalDateTime parsed;
        parsed = null;

        for (DateTimeFormatter formatter : DATE_TIME_FORMATTERS) {
            if (parsed != null) {
                break;
            }

            try {
                parsed = LocalDateTime.parse(normalized, formatter);
            } catch (RuntimeException ignored) {
                // try next
            }
        } // loop

        if (parsed != null) {
            return parsed;
        }

        final String dayPart;
        if (normalized.length() >= 10) {
            dayPart = normalized.substring(0, 10);
        } else {
            dayPart = normalized;
        }

        try {
            parsed = LocalDate.parse(dayPart, DATE_FMT).atStartOfDay();
        } catch (RuntimeException e) {
            LOG.debug("cannot parse date-time '{}'", text);
        }

        return parsed;
    }

}
