package io.zoro.stock.support;

import io.zoro.stock.domain.Exchange;

/// Shared constants and helpers for stock code parsing and market prefix resolution.
///
/// ### Exchange rules
/// | Prefix                 | Exchange |
/// |------------------------|----------|
/// | `60`, `68`, `90`       | `SHSE`   |
/// | `00`, `30`, `20`       | `SZSE`   |
/// | `43`, `83`, `87`, `92` | `BJSE`   |
///
/// <p>Every mapping is exact: an unknown prefix, exchange or board code raises
/// {@link IllegalArgumentException} instead of falling back to a guessed value, so a
/// mis-mapping can never be silently persisted.</p>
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

    /// Resolve the exchange from a 6-digit A-share code.
    public static Exchange exchangeOf(final String code) {
        if (code == null || code.length() < 2) {
            throw new IllegalArgumentException("stock code is invalid: " + code);
        }
        final String prefix;
        prefix = code.substring(0, 2);
        final Exchange exchange;
        exchange = switch (prefix) {
            case "60", "68", "90" -> Exchange.SH;
            case "00", "30", "20" -> Exchange.SZ;
            case "43", "83", "87", "92" -> Exchange.BJ;
            default -> throw new IllegalArgumentException("unknown stock code prefix: " + prefix);
        };
        return exchange;
    }

    /// Resolve the akshare market prefix (`SH` / `SZ` / `BJ`) used by some APIs.
    public static String marketPrefix(final String code) {
        final Exchange exchange;
        exchange = exchangeOf(code);
        final String marketPrefix;
        marketPrefix = switch (exchange) {
            case SH -> MARKET_SH;
            case SZ -> MARKET_SZ;
            case BJ -> MARKET_BJ;
        };
        return marketPrefix;
    }

    /// Resolve the board code for a stock code (主板 / 科创板 / 创业板 / 北交所).
    public static String boardCodeOf(final String code) {
        final Exchange exchange;
        exchange = exchangeOf(code);
        final String boardCode;
        if (exchange == Exchange.BJ) {
            boardCode = BOARD_BJ;
        } else {
            final String prefix;
            prefix = code.substring(0, 2);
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
                    throw new IllegalArgumentException("unknown stock code prefix: " + prefix);
            }
        }
        return boardCode;
    }

    /// Resolve the board display name for a board code.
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
                throw new IllegalArgumentException("unknown board code: " + boardCode);
        }
        return boardName;
    }

}
