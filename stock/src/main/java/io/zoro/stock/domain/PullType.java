package io.zoro.stock.domain;

public enum PullType {

    STOCK("股票数据"),

    CANDLE("K线数据"),

    ANNOUNCEMENT("公告数据");

    public final String display;

    PullType(String display) {
        this.display = display;
    }


    public String getDisplay() {
        return this.display;
    }
}
