package io.zoro.stock.domain;

import io.army.struct.CodeEnum;

/// 数据来源。
public enum Source implements CodeEnum {


    /// 巨潮资讯 `stock_zh_a_disclosure_report_cninfo`。
    CNINFO(100),

    /// 东方财富 `stock_zh_a_hist_em`。
    EASTMONEY(200),

    /// 腾讯 `stock_zh_a_hist_tx`。
    TENCENT(300);


    public final int code;

    Source(int code) {
        this.code = code;
    }

    @Override
    public int code() {
        return this.code;
    }


}
