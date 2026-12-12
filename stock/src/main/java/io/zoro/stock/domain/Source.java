package io.zoro.stock.domain;

import io.army.struct.CodeEnum;

/// 信息披露公告的数据来源。
public enum Source implements CodeEnum {


    /// 巨潮资讯 `stock_zh_a_disclosure_report_cninfo`。
    CNINFO(100);


    public final int code;

    Source(int code) {
        this.code = code;
    }

    @Override
    public int code() {
        return this.code;
    }


}
