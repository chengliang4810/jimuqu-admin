package com.jimuqu.common.web.filter;

import org.junit.jupiter.api.Test;
import org.noear.solon.core.handle.Context;
import org.noear.solon.core.handle.FilterChain;
import tech.smartboot.feat.core.common.io.BodyInputStream;
import tech.smartboot.feat.core.server.impl.HttpEndpoint;
import tech.smartboot.feat.core.server.ServerOptions;
import io.github.smartboot.socket.transport.AioSession;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 验证空 h2c 请求兼容处理不会覆盖真实正文或 WebSocket 流。 */
class FeatHttpEmptyBodyFilterTest {

    /** 空请求在读取表单或日志正文之前必须立即到达流末尾。 */
    @Test
    void replacesAnEmptyH2cBodyBeforeContinuingTheChain() throws Throwable {
        Context context = mock(Context.class);
        HttpEndpoint endpoint = endpoint();
        FilterChain chain = mock(FilterChain.class);
        when(context.request()).thenReturn(endpoint);
        when(context.header("Upgrade")).thenReturn("h2c");
        when(context.contentLength()).thenReturn(-1L);

        new FeatHttpEmptyBodyFilter().doFilter(context, chain);

        assertSame(BodyInputStream.EMPTY_INPUT_STREAM, endpoint.getInputStream());
        verify(context).bodyNew("");
        verify(chain).doFilter(context);
    }

    /** 定长、分块和 WebSocket 请求必须保留容器原有输入流。 */
    @Test
    void preservesFramedBodiesAndWebSocketUpgrades() throws Throwable {
        Context context = mock(Context.class);
        HttpEndpoint endpoint = endpoint();
        BodyInputStream original = mock(BodyInputStream.class);
        endpoint.setInputStream(original);
        FilterChain chain = mock(FilterChain.class);
        when(context.request()).thenReturn(endpoint);
        when(context.header("Upgrade")).thenReturn("h2c");
        when(context.contentLength()).thenReturn(20L);
        FeatHttpEmptyBodyFilter filter = new FeatHttpEmptyBodyFilter();
        filter.doFilter(context, chain);

        when(context.contentLength()).thenReturn(0L);
        when(context.header("Transfer-Encoding")).thenReturn("chunked");
        filter.doFilter(context, chain);

        when(context.header("Transfer-Encoding")).thenReturn(null);
        when(context.header("Upgrade")).thenReturn("websocket");
        filter.doFilter(context, chain);
        assertSame(original, endpoint.getInputStream());
    }

    /** 使用容器真实端点验证输入流替换，不依赖对 final 类的模拟。 */
    private HttpEndpoint endpoint() throws Exception {
        var constructor = HttpEndpoint.class.getDeclaredConstructor(ServerOptions.class, AioSession.class);
        constructor.setAccessible(true);
        ServerOptions options = new ServerOptions();
        options.setIdleTimeout(0);
        return constructor.newInstance(options, mock(AioSession.class));
    }
}
