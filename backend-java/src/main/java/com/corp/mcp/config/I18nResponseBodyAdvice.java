package com.corp.mcp.config;

import com.corp.mcp.service.I18nService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Automatically localizes REST JSON "message" fields returned by all controllers
 * according to the request's Accept-Language header (zh / en / ru / ja / ko / de).
 */
@RestControllerAdvice(basePackages = "com.corp.mcp.controller")
public class I18nResponseBodyAdvice implements ResponseBodyAdvice<Object> {
    private final I18nService i18n;

    public I18nResponseBodyAdvice(I18nService i18n) {
        this.i18n = i18n;
    }

    @Override
    public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType) {
        return true;
    }

    @Override
    public Object beforeBodyWrite(
            Object body,
            MethodParameter returnType,
            MediaType selectedContentType,
            Class<? extends HttpMessageConverter<?>> selectedConverterType,
            ServerHttpRequest request,
            ServerHttpResponse response
    ) {
        if (!(body instanceof Map<?, ?> map)) {
            return body;
        }
        Object rawMsg = map.get("message");
        if (!(rawMsg instanceof String msg) || msg.isBlank()) {
            return body;
        }
        HttpServletRequest servletReq = (request instanceof ServletServerHttpRequest sreq)
                ? sreq.getServletRequest()
                : null;
        String localized = i18n.localizeMessage(servletReq, msg);
        if (localized == null || localized.equals(msg)) {
            return body;
        }
        Map<Object, Object> copy = new LinkedHashMap<>(map);
        copy.put("message", localized);
        return copy;
    }
}
