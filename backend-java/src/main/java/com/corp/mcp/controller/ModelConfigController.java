package com.corp.mcp.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.corp.mcp.entity.LlmModelConfig;
import com.corp.mcp.mapper.LlmModelConfigMapper;
import com.corp.mcp.service.CryptoService;
import com.corp.mcp.service.IamMemoryStore;
import com.corp.mcp.service.UserSessionContext;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@RestController
public class ModelConfigController {
    private static final DateTimeFormatter DT_MIN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private final LlmModelConfigMapper modelMapper;
    private final CryptoService crypto;
    private final UserSessionContext sessionContext;
    private final IamMemoryStore iam;
    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();

    public ModelConfigController(LlmModelConfigMapper modelMapper,
                                 CryptoService crypto,
                                 UserSessionContext sessionContext,
                                 IamMemoryStore iam) {
        this.modelMapper = modelMapper;
        this.crypto = crypto;
        this.sessionContext = sessionContext;
        this.iam = iam;
    }

    private boolean isModelAdmin() {
        return sessionContext.hasAnyRole(iam, "PLATFORM_ADMIN", "ORG_ADMIN");
    }

    public static final List<Map<String, Object>> PROVIDERS = List.of(
            Map.of(
                    "id", "qwen",
                    "name", "阿里云通义千问 (DashScope)",
                    "icon", "通",
                    "color", "#4F46E5",
                    "bg", "#EEF2FF",
                    "defaultBaseUrl", "https://dashscope.aliyuncs.com/compatible-mode/v1",
                    "models", List.of("qwen3-coder-480b-a35b-instruct", "qwen-max", "qwen-plus", "qwen-turbo", "qwq-32b")
            ),
            Map.of(
                    "id", "deepseek",
                    "name", "DeepSeek",
                    "icon", "深",
                    "color", "#1D4ED8",
                    "bg", "#DBEAFE",
                    "defaultBaseUrl", "https://api.deepseek.com/v1",
                    "models", List.of("deepseek-chat", "deepseek-reasoner")
            ),
            Map.of(
                    "id", "openai",
                    "name", "OpenAI",
                    "icon", "OA",
                    "color", "#047857",
                    "bg", "#D1FAE5",
                    "defaultBaseUrl", "https://api.openai.com/v1",
                    "models", List.of("gpt-4.1", "gpt-4o", "gpt-4o-mini", "o3-mini")
            ),
            Map.of(
                    "id", "anthropic",
                    "name", "Anthropic Claude",
                    "icon", "CL",
                    "color", "#B45309",
                    "bg", "#FEF3C7",
                    "defaultBaseUrl", "https://api.anthropic.com/v1",
                    "models", List.of("claude-sonnet-4-20250514", "claude-3-7-sonnet-20250219", "claude-3-5-haiku-20241022")
            ),
            Map.of(
                    "id", "gemini",
                    "name", "Google Gemini",
                    "icon", "GM",
                    "color", "#0369A1",
                    "bg", "#E0F2FE",
                    "defaultBaseUrl", "https://generativelanguage.googleapis.com/v1beta/openai",
                    "models", List.of("gemini-2.5-pro", "gemini-2.5-flash")
            ),
            Map.of(
                    "id", "zhipu",
                    "name", "智谱清言 (GLM)",
                    "icon", "智",
                    "color", "#6D28D9",
                    "bg", "#EDE9FE",
                    "defaultBaseUrl", "https://open.bigmodel.cn/api/paas/v4",
                    "models", List.of("glm-4-plus", "glm-4-air", "glm-4-flash")
            ),
            Map.of(
                    "id", "moonshot",
                    "name", "月之暗面 Kimi",
                    "icon", "K",
                    "color", "#BE185D",
                    "bg", "#FCE7F3",
                    "defaultBaseUrl", "https://api.moonshot.cn/v1",
                    "models", List.of("kimi-latest", "moonshot-v1-128k", "moonshot-v1-32k")
            ),
            Map.of(
                    "id", "custom",
                    "name", "自定义 OpenAI 兼容服务",
                    "icon", "自",
                    "color", "#374151",
                    "bg", "#F3F4F6",
                    "defaultBaseUrl", "http://127.0.0.1:11434/v1",
                    "models", List.of("qwen2.5:14b", "llama3.1:8b", "deepseek-r1:14b")
            )
    );

    private String maskApiKey(String key) {
        if (key == null || key.isBlank()) return "";
        if (key.length() <= 8) return "****";
        return key.substring(0, 4) + "****" + key.substring(key.length() - 4);
    }

    private List<String> parseModels(String json) {
        if (json == null || json.isBlank()) return new ArrayList<>();
        try {
            return mapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    private Map<String, Object> toView(LlmModelConfig c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getId());
        m.put("providerId", c.getProviderId());
        m.put("providerName", c.getProviderName());
        m.put("baseUrl", c.getBaseUrl());
        String plainKey = crypto.decryptSecret(c.getApiKey());
        m.put("apiKeyMasked", maskApiKey(plainKey));
        m.put("apiKeyEncrypted", crypto.isEncryptedSecret(c.getApiKey()));
        m.put("hasApiKey", plainKey != null && !plainKey.isBlank());
        m.put("models", parseModels(c.getModelsJson()));
        m.put("defaultModel", c.getDefaultModel());
        m.put("enabled", Boolean.TRUE.equals(c.getEnabled()));
        m.put("lastTest", c.getLastTest());
        m.put("updatedAt", c.getUpdatedAt());
        return m;
    }

    private Map<String, Object> findProviderMeta(String providerId) {
        return PROVIDERS.stream().filter(p -> p.get("id").equals(providerId)).findFirst().orElse(null);
    }

    @GetMapping("/api/v1/console/models")
    public Map<String, Object> listConsoleModels() {
        List<Map<String, Object>> configs = modelMapper.selectList(
                new LambdaQueryWrapper<LlmModelConfig>().orderByDesc(LlmModelConfig::getUpdatedAt)
        ).stream().map(this::toView).toList();
        return Map.of("providers", PROVIDERS, "configs", configs);
    }

    @PostMapping("/api/v1/console/models/fetch-models")
    public ResponseEntity<?> fetchProviderModels(@RequestBody Map<String, Object> body) {
        String providerId = String.valueOf(body.getOrDefault("providerId", "qwen"));
        String baseUrl = String.valueOf(body.getOrDefault("baseUrl", "")).trim();
        String apiKey = String.valueOf(body.getOrDefault("apiKey", "")).trim();
        if (apiKey.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "请先输入 API Key 再拉取供应商模型列表"));
        }

        Map<String, Object> meta = findProviderMeta(providerId);
        if (baseUrl.isBlank() && meta != null) {
            baseUrl = String.valueOf(meta.get("defaultBaseUrl"));
        }

        // Live /models discovery via provider API
        if (!baseUrl.isBlank()) {
            try {
                String url = baseUrl.endsWith("/") ? baseUrl + "models" : baseUrl + "/models";
                HttpRequest.Builder rb = HttpRequest.newBuilder()
                        .uri(URI.create(url))
                        .timeout(Duration.ofSeconds(8))
                        .GET();
                if ("anthropic".equals(providerId)) {
                    rb.header("x-api-key", apiKey).header("anthropic-version", "2023-06-01");
                } else {
                    rb.header("Authorization", "Bearer " + apiKey);
                }
                HttpResponse<String> resp = httpClient.send(rb.build(), HttpResponse.BodyHandlers.ofString());
                if (resp.statusCode() == 401 || resp.statusCode() == 403) {
                    return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of(
                            "message", "API Key 鉴权失败（HTTP " + resp.statusCode() + "），请检查密钥是否正确或有权限"
                    ));
                }
                if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                    JsonNode root = mapper.readTree(resp.body());
                    JsonNode data = root.path("data");
                    if (data.isArray() && !data.isEmpty()) {
                        List<String> liveModels = new ArrayList<>();
                        for (JsonNode item : data) {
                            String mid = item.path("id").asText("");
                            if (!mid.isBlank()) liveModels.add(mid);
                        }
                        if (!liveModels.isEmpty()) {
                            Collections.sort(liveModels);
                            return ResponseEntity.ok(Map.of(
                                    "models", liveModels,
                                    "source", "LIVE",
                                    "message", "已通过真实 API 实时拉取到 " + liveModels.size() + " 个供应商模型"
                            ));
                        }
                    }
                }
            } catch (Exception ex) {
                // Network unreachable or non-standard /models endpoint: fall back to catalog with clear notice
                @SuppressWarnings("unchecked")
                List<String> catalog = meta != null ? (List<String>) meta.get("models") : List.of();
                return ResponseEntity.ok(Map.of(
                        "models", catalog,
                        "source", "CATALOG",
                        "message", "未能直连 " + baseUrl + "/models（" + ex.getClass().getSimpleName() + "），已加载预置模型清单供勾选或手动追加"
                ));
            }
        }

        @SuppressWarnings("unchecked")
        List<String> catalog = meta != null ? (List<String>) meta.get("models") : List.of();
        return ResponseEntity.ok(Map.of(
                "models", catalog,
                "source", "CATALOG",
                "message", "已加载该供应商预置模型清单（共 " + catalog.size() + " 个，可手动追加自定义模型 ID）"
        ));
    }

    @PostMapping("/api/v1/console/models")
    public ResponseEntity<?> saveModelConfig(@RequestBody Map<String, Object> body) {
        if (!isModelAdmin()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：仅平台管理员或机构管理员可维护模型配置"));
        }
        String id = body.get("id") != null && !String.valueOf(body.get("id")).isBlank()
                ? String.valueOf(body.get("id"))
                : "MDL_" + System.currentTimeMillis() % 100000000;
        String providerId = String.valueOf(body.getOrDefault("providerId", "qwen"));
        Map<String, Object> meta = findProviderMeta(providerId);
        String providerName = body.get("providerName") != null && !String.valueOf(body.get("providerName")).isBlank()
                ? String.valueOf(body.get("providerName"))
                : (meta != null ? String.valueOf(meta.get("name")) : providerId);
        String baseUrl = body.get("baseUrl") != null && !String.valueOf(body.get("baseUrl")).isBlank()
                ? String.valueOf(body.get("baseUrl")).trim()
                : (meta != null ? String.valueOf(meta.get("defaultBaseUrl")) : "");
        String rawApiKey = body.get("apiKey") != null ? String.valueOf(body.get("apiKey")).trim() : "";

        @SuppressWarnings("unchecked")
        List<String> models = body.get("models") instanceof List<?> l
                ? l.stream().map(String::valueOf).filter(s -> !s.isBlank()).distinct().toList()
                : List.of();
        if (models.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "请至少勾选 1 个供应商模型"));
        }

        LlmModelConfig existing = modelMapper.selectById(id);
        String finalApiKey = rawApiKey;
        if (existing != null && (finalApiKey.isBlank() || finalApiKey.contains("****"))) {
            finalApiKey = existing.getApiKey();
        }
        if (finalApiKey.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "请输入有效的 API Key"));
        }

        String defaultModel = body.get("defaultModel") != null && !String.valueOf(body.get("defaultModel")).isBlank()
                ? String.valueOf(body.get("defaultModel"))
                : models.get(0);
        if (!models.contains(defaultModel)) defaultModel = models.get(0);

        LlmModelConfig cfg = existing != null ? existing : new LlmModelConfig();
        cfg.setId(id);
        cfg.setProviderId(providerId);
        cfg.setProviderName(providerName);
        cfg.setBaseUrl(baseUrl);
        cfg.setApiKey(crypto.encryptSecret(finalApiKey));
        try {
            cfg.setModelsJson(mapper.writeValueAsString(models));
        } catch (Exception e) {
            cfg.setModelsJson("[]");
        }
        cfg.setDefaultModel(defaultModel);
        cfg.setEnabled(body.get("enabled") == null || Boolean.TRUE.equals(body.get("enabled")));
        cfg.setLastTest(LocalDateTime.now().format(DT_MIN) + " · 已配置 (" + models.size() + " 模型)");
        cfg.setUpdatedAt(LocalDateTime.now().format(DT_MIN));

        if (existing != null) {
            modelMapper.updateById(cfg);
        } else {
            modelMapper.insert(cfg);
        }
        return ResponseEntity.status(existing != null ? HttpStatus.OK : HttpStatus.CREATED)
                .body(Map.of("config", toView(cfg), "message", "模型供应商「" + providerName + "」已保存，可在 P04 AI 实验场选择使用"));
    }

    @PostMapping("/api/v1/console/models/{id}/toggle")
    public ResponseEntity<?> toggleModelConfig(@PathVariable String id) {
        if (!isModelAdmin()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：仅平台管理员或机构管理员可启停模型配置"));
        }
        LlmModelConfig cfg = modelMapper.selectById(id);
        if (cfg == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "模型配置不存在"));
        boolean next = !Boolean.TRUE.equals(cfg.getEnabled());
        cfg.setEnabled(next);
        cfg.setUpdatedAt(LocalDateTime.now().format(DT_MIN));
        modelMapper.updateById(cfg);
        return ResponseEntity.ok(Map.of("config", toView(cfg), "message", "已" + (next ? "启用" : "停用") + "模型供应商「" + cfg.getProviderName() + "」"));
    }

    @DeleteMapping("/api/v1/console/models/{id}")
    public ResponseEntity<?> deleteModelConfig(@PathVariable String id) {
        if (!isModelAdmin()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：仅平台管理员或机构管理员可删除模型配置"));
        }
        modelMapper.deleteById(id);
        return ResponseEntity.ok(Map.of("message", "已删除该模型供应商配置"));
    }

    @GetMapping("/api/v1/playground/models")
    public Map<String, Object> playgroundModels() {
        List<LlmModelConfig> configs = modelMapper.selectList(
                new LambdaQueryWrapper<LlmModelConfig>().eq(LlmModelConfig::getEnabled, true)
                        .orderByDesc(LlmModelConfig::getUpdatedAt)
        );
        List<Map<String, Object>> items = new ArrayList<>();
        for (LlmModelConfig c : configs) {
            for (String m : parseModels(c.getModelsJson())) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("configId", c.getId());
                item.put("providerId", c.getProviderId());
                item.put("providerName", c.getProviderName());
                item.put("modelId", m);
                item.put("label", c.getProviderName() + " · " + m);
                item.put("isDefault", m.equals(c.getDefaultModel()));
                items.add(item);
            }
        }
        return Map.of("items", items);
    }
}
