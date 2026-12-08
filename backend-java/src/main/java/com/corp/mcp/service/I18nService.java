package com.corp.mcp.service;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Service;

import java.util.Locale;

@Service
public class I18nService {
    private final MessageSource messageSource;

    public I18nService(MessageSource messageSource) {
        this.messageSource = messageSource;
    }

    public String get(String code, Object... args) {
        return messageSource.getMessage(code, args, code, LocaleContextHolder.getLocale());
    }

    public String get(HttpServletRequest request, String code, Object... args) {
        Locale locale = resolveLocale(request);
        return messageSource.getMessage(code, args, code, locale);
    }

    public Locale resolveLocale(HttpServletRequest request) {
        if (request == null) return Locale.SIMPLIFIED_CHINESE;
        String header = request.getHeader("Accept-Language");
        if (header == null || header.isBlank()) return Locale.SIMPLIFIED_CHINESE;
        String lower = header.toLowerCase();
        if (lower.startsWith("en")) return Locale.ENGLISH;
        if (lower.startsWith("ru")) return new Locale("ru");
        if (lower.startsWith("ja")) return Locale.JAPANESE;
        if (lower.startsWith("ko")) return Locale.KOREAN;
        if (lower.startsWith("de")) return Locale.GERMAN;
        return Locale.SIMPLIFIED_CHINESE;
    }
}
