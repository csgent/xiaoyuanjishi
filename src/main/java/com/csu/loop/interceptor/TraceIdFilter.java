package com.csu.loop.interceptor;

import com.csu.loop.common.TraceContext;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;

/**
 * 统一入口：为每个请求生成或透传 traceId，并写入 {@link TraceContext}。
 */
public class TraceIdFilter implements Filter {

    public static final String HEADER_NAME = "X-Trace-Id";
    private static final int MAX_LENGTH = 64;

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;

        String traceId = normalize(httpRequest.getHeader(HEADER_NAME));
        if (traceId == null) {
            traceId = UUID.randomUUID().toString().replace("-", "");
        }

        TraceContext.set(traceId);
        try {
            httpResponse.setHeader(HEADER_NAME, traceId);
            chain.doFilter(request, response);
        } finally {
            TraceContext.clear();
        }
    }

    private static String normalize(String value) {
        if (value == null) {
            return null;
        }
        String candidate = value.trim();
        if (candidate.isEmpty() || candidate.length() > MAX_LENGTH) {
            return null;
        }
        for (int i = 0; i < candidate.length(); i++) {
            char c = candidate.charAt(i);
            boolean valid = (c >= 'a' && c <= 'z')
                    || (c >= 'A' && c <= 'Z')
                    || (c >= '0' && c <= '9')
                    || c == '-'
                    || c == '_';
            if (!valid) {
                return null;
            }
        }
        return candidate;
    }
}