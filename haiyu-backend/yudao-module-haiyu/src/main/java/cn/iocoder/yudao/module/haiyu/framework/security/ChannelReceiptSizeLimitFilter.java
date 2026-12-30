package cn.iocoder.yudao.module.haiyu.framework.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * 限制渠道回执接口（/app-api/haiyu/mini/channel/receipt）请求体大小，
 * 在 Spring 将 {@code @RequestBody byte[]} 读入堆内存之前截断超大包体或 chunked 炸弹，防止 OOM。
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
public class ChannelReceiptSizeLimitFilter extends OncePerRequestFilter {

    static final long DEFAULT_MAX_BODY_BYTES = 24L * 1024 * 1024;
    private static final String RECEIPT_PATH = "/app-api/haiyu/mini/channel/receipt";

    private final long maxBodyBytes;

    public ChannelReceiptSizeLimitFilter() {
        this(DEFAULT_MAX_BODY_BYTES);
    }

    public ChannelReceiptSizeLimitFilter(long maxBodyBytes) {
        this.maxBodyBytes = maxBodyBytes;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !RECEIPT_PATH.equals(request.getRequestURI());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (isContentLengthExceeded(request)) {
            rejectPayloadTooLarge(response);
            return;
        }
        try {
            chain.doFilter(new LimitedRequestWrapper(request, maxBodyBytes), response);
        } catch (PayloadTooLargeException ex) {
            if (!response.isCommitted()) {
                rejectPayloadTooLarge(response);
            }
        }
    }

    private boolean isContentLengthExceeded(HttpServletRequest request) {
        if (request.getContentLengthLong() > maxBodyBytes) {
            return true;
        }
        String header = request.getHeader("Content-Length");
        if (header == null || header.isBlank()) {
            return false;
        }
        try {
            return Long.parseLong(header.trim()) > maxBodyBytes;
        } catch (NumberFormatException ex) {
            return true;
        }
    }

    private static void rejectPayloadTooLarge(HttpServletResponse response) throws IOException {
        response.setStatus(HttpStatus.PAYLOAD_TOO_LARGE.value());
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"code\":413,\"msg\":\"回执包体超出限制\"}");
    }

    private static final class PayloadTooLargeException extends RuntimeException {
    }

    private static final class LimitedRequestWrapper extends HttpServletRequestWrapper {

        private final long limit;

        private LimitedRequestWrapper(HttpServletRequest request, long limit) {
            super(request);
            this.limit = limit;
        }

        @Override
        public ServletInputStream getInputStream() throws IOException {
            return new LimitedInputStream(super.getInputStream(), limit);
        }
    }

    private static final class LimitedInputStream extends ServletInputStream {

        private final ServletInputStream delegate;
        private final long limit;
        private long readCount;

        private LimitedInputStream(ServletInputStream delegate, long limit) {
            this.delegate = delegate;
            this.limit = limit;
        }

        @Override
        public int read() throws IOException {
            int value = delegate.read();
            if (value != -1) {
                increment(1);
            }
            return value;
        }

        @Override
        public int read(byte[] b, int off, int len) throws IOException {
            int n = delegate.read(b, off, len);
            if (n > 0) {
                increment(n);
            }
            return n;
        }

        private void increment(long delta) {
            readCount += delta;
            if (readCount > limit) {
                throw new PayloadTooLargeException();
            }
        }

        @Override
        public boolean isFinished() {
            return delegate.isFinished();
        }

        @Override
        public boolean isReady() {
            return delegate.isReady();
        }

        @Override
        public void setReadListener(ReadListener readListener) {
            delegate.setReadListener(readListener);
        }
    }
}
