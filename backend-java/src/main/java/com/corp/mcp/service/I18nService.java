package com.corp.mcp.service;

import com.corp.mcp.config.I18nConfig;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class I18nService {
    private static final Map<String, String> EXACT_ZH_TO_KEY = Map.ofEntries(
            Map.entry("登录会话已失效或未认证，请重新登录", "auth.session.invalid"),
            Map.entry("账户不存在或已被移除，请重新登录", "auth.account.missing"),
            Map.entry("该账户已被冻结或销户，会话已终止", "auth.account.locked"),
            Map.entry("已安全退出登录", "auth.logout.success"),
            Map.entry("账号不存在或认证凭据无效", "auth.login.invalid"),
            Map.entry("系统未初始化管理员账户", "auth.login.uninitialized"),
            Map.entry("该账户已被冻结或销户，无法登录", "auth.login.locked"),
            Map.entry("密码错误，请使用重置后的密码（默认 12345678）重新登录", "auth.login.bad_password"),
            Map.entry("请求失败", "common.request.failed"),
            Map.entry("服务不存在", "mcp.not_found"),
            Map.entry("订阅不存在", "mcp.sub.not_found"),
            Map.entry("自助试用开通成功（2小时 / 25次）", "mcp.sub.trial_ok"),
            Map.entry("密钥管理员短信核验通过，正式授权已即时生效", "mcp.sub.fast_approved"),
            Map.entry("密钥轮换成功，旧密钥保留 24 小时双活过渡期", "mcp.sub.rotated"),
            Map.entry("凭证已立即吊销并同步网关生效", "mcp.sub.revoked"),
            Map.entry("高危工具需人工二次确认 (HITL) 后方可放行", "mcp.hitl.required"),
            Map.entry("已保存为草稿", "mcp.draft.saved"),
            Map.entry("流程不存在", "workflow.not_found"),
            Map.entry("BPMN 2.0 流程草稿已保存至 MySQL", "workflow.draft.saved"),
            Map.entry("流程校验未通过", "workflow.invalid"),
            Map.entry("审批已通过", "process.approved"),
            Map.entry("已驳回该流程", "process.rejected"),
            Map.entry("已审批通过，正式访问凭证已自动签发并同步至「我的服务与凭证」", "process.approved_issued"),
            Map.entry("流程已撤销，可随时重新提交或作废", "process.revoked"),
            Map.entry("该流程已作废", "process.voided"),
            Map.entry("已重新提交审批，BPMN 流程实例已重置并重新进入待办队列", "process.resubmitted"),
            Map.entry("已向当前节点处理人发送站内信/Webhook 催办提醒，并写入 C06 审计记录", "process.urged"),
            Map.entry("触发 SOD-001：不可将审批单转办给发起人本人", "process.sod.transfer"),
            Map.entry("不可将审批权限委托给本人", "process.delegation.self"),
            Map.entry("检测到环形委托冲突：对方已将审批委托给您，不可互为委托人", "process.delegation.cycle"),
            Map.entry("委托结束日期不能早于开始日期", "process.delegation.date_invalid"),
            Map.entry("委托规则不存在", "process.delegation.not_found"),
            Map.entry("已删除委托规则", "process.delegation.deleted")
    );

    private record PatternRule(Pattern pattern, String key) {}

    private static final List<PatternRule> PATTERN_RULES = List.of(
            new PatternRule(Pattern.compile("^已批量处理 (\\d+) 条审批事项$"), "process.batch.done"),
            new PatternRule(Pattern.compile("^已创建流程草稿「(.+)」$"), "workflow.draft.created"),
            new PatternRule(Pattern.compile("^已将「(.+)」设为当前作用域默认审批流$"), "workflow.default.set"),
            new PatternRule(Pattern.compile("^应用 (.+) 创建成功$"), "app.created"),
            new PatternRule(Pattern.compile("^已抄送给 (.+)$"), "process.cc.done"),
            new PatternRule(Pattern.compile("^单据密级已更新为 (.+)$"), "process.level.updated"),
            new PatternRule(Pattern.compile("^不支持的操作类型: (.+)$"), "common.unsupported_action")
    );

    private final MessageSource messageSource;
    private final Locale serverDefaultLocale;

    public I18nService(MessageSource messageSource) {
        this(messageSource, Locale.SIMPLIFIED_CHINESE);
    }

    @Autowired
    public I18nService(MessageSource messageSource, I18nConfig i18nConfig) {
        this(messageSource, i18nConfig != null ? i18nConfig.getServerDefaultLocale() : Locale.SIMPLIFIED_CHINESE);
    }

    public I18nService(MessageSource messageSource, Locale serverDefaultLocale) {
        this.messageSource = messageSource;
        this.serverDefaultLocale = serverDefaultLocale != null ? serverDefaultLocale : Locale.SIMPLIFIED_CHINESE;
    }

    public String getServerDefaultLocaleCode() {
        String lang = serverDefaultLocale.getLanguage();
        return switch (lang) {
            case "en", "ru", "ja", "ko", "de", "zh" -> lang;
            default -> "en";
        };
    }

    public String get(String code, Object... args) {
        return messageSource.getMessage(code, args, code, LocaleContextHolder.getLocale());
    }

    public String get(HttpServletRequest request, String code, Object... args) {
        Locale locale = resolveLocale(request);
        return messageSource.getMessage(code, args, code, locale);
    }

    public String localizeMessage(HttpServletRequest request, String message) {
        return localizeMessage(resolveLocale(request), message);
    }

    public String localizeMessage(Locale locale, String message) {
        if (message == null || message.isBlank()) return message;
        if (locale == null || "zh".equalsIgnoreCase(locale.getLanguage())) {
            return message;
        }
        String exactKey = EXACT_ZH_TO_KEY.get(message);
        if (exactKey != null) {
            return messageSource.getMessage(exactKey, null, message, locale);
        }
        if (message.startsWith("RBAC 拦截：")) {
            return messageSource.getMessage("common.forbidden", null, message, locale);
        }
        for (PatternRule rule : PATTERN_RULES) {
            Matcher m = rule.pattern().matcher(message);
            if (m.matches()) {
                Object[] args = new Object[m.groupCount()];
                for (int i = 0; i < m.groupCount(); i++) {
                    args[i] = m.group(i + 1);
                }
                return messageSource.getMessage(rule.key(), args, message, locale);
            }
        }
        return message;
    }

    public Locale resolveLocale(HttpServletRequest request) {
        if (request == null) return serverDefaultLocale;
        String header = request.getHeader("Accept-Language");
        if (header == null || header.isBlank()) return serverDefaultLocale;
        try {
            List<Locale.LanguageRange> ranges = Locale.LanguageRange.parse(header);
            for (Locale.LanguageRange range : ranges) {
                Locale matched = I18nConfig.matchSupportedTag(range.getRange());
                if (matched != null) return matched;
            }
        } catch (IllegalArgumentException ignored) {
            Locale fallback = I18nConfig.matchSupportedTag(header);
            if (fallback != null) return fallback;
        }
        return serverDefaultLocale;
    }
}
