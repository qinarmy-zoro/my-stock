package io.zoro.stock.support;

/// Shared constants for stock code parsing and market prefix resolution.
///
/// ### Exchange rules
/// | Prefix                 | Exchange |
/// |------------------------|----------|
/// | `60`, `68`, `90`       | `SHSE`   |
/// | `00`, `30`, `20`       | `SZSE`   |
/// | `43`, `83`, `87`, `92` | `BJSE`   |
public final class SyncConstants {

    public static final String SHSE = "SHSE";

    public static final String SZSE = "SZSE";

    public static final String BJSE = "BJSE";

    private SyncConstants() {
        throw new UnsupportedOperationException();
    }

    /// Resolve the exchange from a 6-digit A-share code.
    public static String exchangeOf(String code) {
        if (code == null || code.length() < 2) {
            return SHSE;
        }
        final String prefix = code.substring(0, 2);
        switch (prefix) {
            case "60":
            case "68":
            case "90":
                return SHSE;
            case "00":
            case "30":
            case "20":
                return SZSE;
            case "43":
            case "83":
            case "87":
            case "92":
                return BJSE;
            default:
                return SHSE;
        }
    }

    /// Resolve the akshare market prefix (`SH` / `SZ` / `BJ`) used by some APIs.
    public static String marketPrefix(String code) {
        switch (exchangeOf(code)) {
            case SZSE:
                return "SZ";
            case BJSE:
                return "BJ";
            default:
                return "SH";
        }
    }

    /// Resolve the board code for a stock code (主板 / 科创板 / 创业板 / 北交所).
    public static String boardCodeOf(String code) {
        final String exchange = exchangeOf(code);
        if (BJSE.equals(exchange)) {
            return "BJ";
        }
        final String prefix = code.length() >= 2 ? code.substring(0, 2) : "";
        switch (prefix) {
            case "68":
                return "KCB";
            case "30":
                return "CYB";
            default:
                return "ZB";
        }
    }

    /// Resolve the board display name for a board code.
    public static String boardNameOf(String boardCode) {
        switch (boardCode) {
            case "KCB":
                return "科创板";
            case "CYB":
                return "创业板";
            case "BJ":
                return "北交所";
            default:
                return "主板";
        }
    }

}
