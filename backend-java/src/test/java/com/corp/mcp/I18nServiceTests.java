package com.corp.mcp;

import com.corp.mcp.config.I18nConfig;
import com.corp.mcp.config.I18nResponseBodyAdvice;
import com.corp.mcp.service.I18nService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.Locale;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class I18nServiceTests {
    private I18nService i18n;
    private I18nResponseBodyAdvice advice;

    @BeforeEach
    void setUp() {
        I18nConfig config = new I18nConfig();
        i18n = new I18nService(config.messageSource());
        advice = new I18nResponseBodyAdvice(i18n);
    }

    @Test
    void resolvesAllSixSupportedLocales() {
        assertLocale("zh-CN,zh;q=0.9", "zh");
        assertLocale("en-US,en;q=0.9", "en");
        assertLocale("ru-RU,ru;q=0.9", "ru");
        assertLocale("ja-JP,ja;q=0.9", "ja");
        assertLocale("ko-KR,ko;q=0.9", "ko");
        assertLocale("de-DE,de;q=0.9", "de");
    }

    @Test
    void localizesExactAndParameterizedControllerMessagesAcrossLocales() {
        assertEquals("Service not found", i18n.localizeMessage(Locale.ENGLISH, "服务不存在"));
        assertEquals("Сервис не найден", i18n.localizeMessage(new Locale("ru"), "服务不存在"));
        assertEquals("サービスが見つかりません", i18n.localizeMessage(Locale.JAPANESE, "服务不存在"));
        assertEquals("서비스를 찾을 수 없습니다", i18n.localizeMessage(Locale.KOREAN, "服务不存在"));
        assertEquals("Dienst nicht gefunden", i18n.localizeMessage(Locale.GERMAN, "服务不存在"));

        assertEquals("Processed 5 approval items in batch",
                i18n.localizeMessage(Locale.ENGLISH, "已批量处理 5 条审批事项"));
        assertEquals("Application APP-001 created successfully",
                i18n.localizeMessage(Locale.ENGLISH, "应用 APP-001 创建成功"));
        assertTrue(i18n.localizeMessage(Locale.ENGLISH, "RBAC 拦截：无权创建应用").contains("RBAC"));
        assertEquals("服务不存在", i18n.localizeMessage(Locale.SIMPLIFIED_CHINESE, "服务不存在"));
    }

    @Test
    void responseBodyAdviceTranslatesImmutableControllerMapsSafely() {
        Map<String, Object> body = Map.of("error", "NOT_FOUND", "message", "服务不存在");

        MockHttpServletRequest deReq = new MockHttpServletRequest();
        deReq.addHeader("Accept-Language", "de-DE");
        Object deResult = advice.beforeBodyWrite(
                body, null, MediaType.APPLICATION_JSON, null, new ServletServerHttpRequest(deReq), null);
        Map<?, ?> deMap = assertInstanceOf(Map.class, deResult);
        assertEquals("Dienst nicht gefunden", deMap.get("message"));
        assertEquals("NOT_FOUND", deMap.get("error"));

        MockHttpServletRequest zhReq = new MockHttpServletRequest();
        zhReq.addHeader("Accept-Language", "zh-CN");
        Object zhResult = advice.beforeBodyWrite(
                body, null, MediaType.APPLICATION_JSON, null, new ServletServerHttpRequest(zhReq), null);
        assertSame(body, zhResult, "Chinese requests should return original map without copying");
    }

    @Test
    void detectsServerLocaleAndMultiRangeAcceptLanguageHeader() {
        assertEquals("ja", I18nConfig.resolveServerDefaultLocale("auto", Locale.JAPAN, null, null).getLanguage());
        assertEquals("ru", I18nConfig.resolveServerDefaultLocale("auto", Locale.FRANCE, "ru_RU.UTF-8", null).getLanguage());
        assertEquals("ko", I18nConfig.resolveServerDefaultLocale("auto", Locale.FRANCE, null, "ko_KR.UTF-8").getLanguage());
        assertEquals("de", I18nConfig.resolveServerDefaultLocale("de", Locale.SIMPLIFIED_CHINESE, null, null).getLanguage());
        assertEquals("en", I18nConfig.resolveServerDefaultLocale("auto", Locale.FRANCE, "C.UTF-8", null).getLanguage());

        I18nService germanServerI18n = new I18nService(new I18nConfig("de").messageSource(), Locale.GERMAN);
        assertEquals("de", germanServerI18n.getServerDefaultLocaleCode());

        // Missing or unsupported Accept-Language falls back to server's configured/OS locale
        MockHttpServletRequest noHeader = new MockHttpServletRequest();
        assertEquals("de", germanServerI18n.resolveLocale(noHeader).getLanguage());

        MockHttpServletRequest unsupportedHeader = new MockHttpServletRequest();
        unsupportedHeader.addHeader("Accept-Language", "fr-FR, es-ES;q=0.9");
        assertEquals("de", germanServerI18n.resolveLocale(unsupportedHeader).getLanguage());

        // Priority-ordered multi-range Accept-Language picks first supported locale
        MockHttpServletRequest multiRange = new MockHttpServletRequest();
        multiRange.addHeader("Accept-Language", "fr-FR, ja-JP;q=0.9, en-US;q=0.8");
        assertEquals("ja", germanServerI18n.resolveLocale(multiRange).getLanguage());
    }

    private void assertLocale(String acceptLang, String expectedLang) {
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader("Accept-Language", acceptLang);
        assertEquals(expectedLang, i18n.resolveLocale(req).getLanguage());
    }
}
