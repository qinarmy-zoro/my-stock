package io.zoro.stock;

import io.zoro.stock.runner.DataPullRunner;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/// Spring 集成测试的公共基类。
///
/// 测试启动时不会真正执行数据拉取 Runner；Spring 只调用 mock 对象的空方法。
public abstract class SpringTestSupport {

    @MockitoBean
    protected DataPullRunner dataPullRunner;

}
