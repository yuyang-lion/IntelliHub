package com.corp.mcp;

import com.corp.mcp.config.I18nConfig;
import com.corp.mcp.service.I18nService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class I18nServiceTests {
    private I18nService i18n;

    @BeforeEach
    void setUp() {
        I18nConfig config = new I18nConfig();
        i18n = new I18nService(config.messageSource());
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

    private void assertLocale(String acceptLang, String expectedLang) {
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.addHeader("Accept-Language", acceptLang);
        assertEquals(expectedLang, i18n.resolveLocale(req).getLanguage());
    }
}
