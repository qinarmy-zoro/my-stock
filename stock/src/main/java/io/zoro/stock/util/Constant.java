package io.zoro.stock.util;

public abstract class Constant {

    private Constant() {
        throw new UnsupportedOperationException();
    }


    public static final String AVOID_DUPLICATE_PULL_LOG = "避免重复拉取造成上游API调用频率限制.";

    public static final String AVOID_DUPLICATE_PULL_RECORD = "避免重复拉取造成上游API调用频率限制.";

}
