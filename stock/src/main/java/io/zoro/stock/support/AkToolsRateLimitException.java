package io.zoro.stock.support;

/// AKTools 上游返回 HTTP 429 时抛出的异常。
///
/// 东方财富行情接口触发限流后需要等待数分钟，期间重复请求会延长限流时间，
/// 因此该异常不参与自动重试，调用方应立即停止本轮同步。
public class AkToolsRateLimitException extends AkToolsException {

    /// 使用限流响应构造异常。
    ///
    /// @param message 限流接口和截断后的响应体
    public AkToolsRateLimitException(String message) {
        super(message);
    }
}
