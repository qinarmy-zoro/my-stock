package io.zoro.stock.support;

import io.zoro.stock.domain.Exchange;

/// 股票代码解析与市场前缀解析共用的常量和辅助方法。
///
/// ### 交易所规则
/// | 前缀                         | 交易所   |
/// |------------------------------|----------|
/// | `60`, `68`, `90`       | `SHSE`   |
/// | `00`, `30`, `20`       | `SZSE`   |
/// | `43`, `83`, `87`, `88`, `92` | `BJSE`   |
///
/// 所有映射都是精确的：遇到未知前缀、交易所或板块代码时抛出
/// {@link IllegalArgumentException}，而不是退回到猜测值，因此错误的映射
/// 不可能被静默写入数据库。
public abstract class SyncConstants {

    private static final String MARKET_SH = "SH";

    private static final String MARKET_SZ = "SZ";

    private static final String MARKET_BJ = "BJ";

    private static final String BOARD_ZB = "ZB";

    private static final String BOARD_KCB = "KCB";

    private static final String BOARD_CYB = "CYB";

    private static final String BOARD_BJ = "BJ";

    private static final String BOARD_NAME_ZB = "主板";

    private static final String BOARD_NAME_KCB = "科创板";

    private static final String BOARD_NAME_CYB = "创业板";

    private static final String BOARD_NAME_BJ = "北交所";

    private SyncConstants() {
        throw new UnsupportedOperationException();
    }

    /// 根据 6 位 A 股代码解析交易所。
    public static Exchange exchangeOf(final String code) {
        if (code == null || code.length() < 2) {
            throw new IllegalArgumentException(String.format("stock code is invalid: %s", code));
        }

        final String prefix;
        prefix = code.substring(0, 2);

        final Exchange exchange;
        exchange = switch (prefix) {
            case "60", "68", "90" -> Exchange.SH;

            case "00", "30", "20" -> Exchange.SZ;
            case "43", "83", "87", "88", "92" -> Exchange.BJ;
            default -> throw new IllegalArgumentException(String.format("unknown stock code prefix: %s", prefix));
        }; // switch

        return exchange;
    }

    /// 解析部分接口使用的 akshare 市场前缀（`SH` / `SZ` / `BJ`）。
    public static String marketPrefix(final String code) {
        final Exchange exchange;
        exchange = exchangeOf(code);

        final String marketPrefix;
        marketPrefix = switch (exchange) {
            case SH -> MARKET_SH;

            case SZ -> MARKET_SZ;
            case BJ -> MARKET_BJ;
        }; // switch

        return marketPrefix;
    }

    /// 解析股票代码对应的板块代码（主板 / 科创板 / 创业板 / 北交所）。
    public static String boardCodeOf(final String code) {
        final Exchange exchange;
        exchange = exchangeOf(code);

        if (exchange == Exchange.BJ) {
            return BOARD_BJ;
        }

        final String prefix;
        prefix = code.substring(0, 2);

        final String boardCode;
        switch (prefix) {
            case "60", "90", "00", "20":
                boardCode = BOARD_ZB;
                break;
            case "68":
                boardCode = BOARD_KCB;
                break;
            case "30":
                boardCode = BOARD_CYB;
                break;
            default:
                throw new IllegalArgumentException(String.format("unknown stock code prefix: %s", prefix));
        } // switch

        return boardCode;
    }

    /// 解析板块代码对应的板块显示名称。
    public static String boardNameOf(final String boardCode) {
        final String boardName;

        switch (boardCode) {
            case BOARD_ZB:
                boardName = BOARD_NAME_ZB;
                break;
            case BOARD_KCB:
                boardName = BOARD_NAME_KCB;
                break;
            case BOARD_CYB:
                boardName = BOARD_NAME_CYB;
                break;
            case BOARD_BJ:
                boardName = BOARD_NAME_BJ;
                break;
            default:
                throw new IllegalArgumentException(String.format("unknown board code: %s", boardCode));
        } // switch

        return boardName;
    }
}
