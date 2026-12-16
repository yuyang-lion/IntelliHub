package com.corp.mcp.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.support.ReloadableResourceBundleMessageSource;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.i18n.AcceptHeaderLocaleResolver;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

/**
 * Multi-language (i18n) configuration supporting 6 locales:
 * zh, en, ru, ja, ko, de via HTTP Accept-Language header,
 * falling back to APP_DEFAULT_LOCALE or the server's OS/JVM locale.
 */
@Configuration
public class I18nConfig {
    public static final List<Locale> SUPPORTED_LOCALES = List.of(
            Locale.SIMPLIFIED_CHINESE,
            Locale.CHINESE,
            Locale.ENGLISH,
            new Locale("ru"),
            Locale.JAPANESE,
            Locale.KOREAN,
            Locale.GERMAN
    );

    private final Locale serverDefaultLocale;

    public I18nConfig() {
        this("auto");
    }

    public I18nConfig(@Value("${app.default-locale:auto}") String configuredDefault) {
        this.serverDefaultLocale = resolveServerDefaultLocale(
                configuredDefault,
                Locale.getDefault(),
                System.getenv("LC_ALL"),
                System.getenv("LANG")
        );
    }

    public Locale getServerDefaultLocale() {
        return serverDefaultLocale;
    }

    public static Locale resolveServerDefaultLocale(String configured, Locale jvmDefault, String lcAll, String langEnv) {
        Locale explicit = matchSupportedTag(configured);
        if (explicit != null) return explicit;

        Locale fromJvm = matchSupportedLocale(jvmDefault);
        if (fromJvm != null) return fromJvm;

        Locale fromLc = matchSupportedTag(lcAll);
        if (fromLc != null) return fromLc;

        Locale fromLang = matchSupportedTag(langEnv);
        if (fromLang != null) return fromLang;

        return Locale.ENGLISH;
    }

    public static Locale matchSupportedLocale(Locale locale) {
        if (locale == null) return null;
        return matchSupportedTag(locale.getLanguage());
    }

    public static Locale matchSupportedTag(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String norm = raw.trim().toLowerCase(Locale.ROOT).replace('_', '-');
        if ("auto".equals(norm) || "system".equals(norm)) return null;
        if (norm.startsWith("zh")) return Locale.SIMPLIFIED_CHINESE;
        if (norm.startsWith("en")) return Locale.ENGLISH;
        if (norm.startsWith("ru")) return new Locale("ru");
        if (norm.startsWith("ja")) return Locale.JAPANESE;
        if (norm.startsWith("ko")) return Locale.KOREAN;
        if (norm.startsWith("de")) return Locale.GERMAN;
        return null;
    }

    @Bean
    public MessageSource messageSource() {
        ReloadableResourceBundleMessageSource source = new ReloadableResourceBundleMessageSource();
        source.setBasename("classpath:i18n/messages");
        source.setDefaultEncoding(StandardCharsets.UTF_8.name());
        source.setFallbackToSystemLocale(false);
        source.setDefaultLocale(serverDefaultLocale);
        return source;
    }

    @Bean
    public LocaleResolver localeResolver() {
        AcceptHeaderLocaleResolver resolver = new AcceptHeaderLocaleResolver();
        resolver.setSupportedLocales(SUPPORTED_LOCALES);
        resolver.setDefaultLocale(serverDefaultLocale);
        return resolver;
    }
}
