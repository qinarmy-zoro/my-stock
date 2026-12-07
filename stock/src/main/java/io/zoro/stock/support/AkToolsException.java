package io.zoro.stock.support;

/// AKTools 调用失败时抛出的运行时异常。
///
/// 覆盖上游不可达、重试耗尽、返回非 JSON / 非数组载荷等情况，消息中保留接口名、URL、
/// HTTP 状态和截断后的响应体，便于定位；不包含请求参数中的敏感信息。
public class AkToolsException extends IllegalStateException {

    /// 使用失败原因构造异常。
    ///
    /// @param message 失败原因，包含接口名、状态码或截断后的响应体
    public AkToolsException(String message) {
        super(message);
    }

    /// 使用失败原因和底层异常构造异常。
    ///
    /// @param message 失败原因
    /// @param cause   底层异常（如 `IOException`）
    public AkToolsException(String message, Throwable cause) {
        super(message, cause);
    }

}
