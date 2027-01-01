package com.corp.mcp.service;

import com.corp.mcp.entity.ImNotifyLog;
import com.corp.mcp.entity.ImUserPref;
import com.corp.mcp.entity.ImWebhookChannel;
import com.corp.mcp.entity.McpOrder;
import com.corp.mcp.mapper.ImNotifyLogMapper;
import com.corp.mcp.mapper.ImUserPrefMapper;
import com.corp.mcp.mapper.ImWebhookChannelMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.net.InetAddress;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class ImWebhookServiceTests {

    private final Map<String, ImWebhookChannel> chDb = new LinkedHashMap<>();
    private final List<ImNotifyLog> logDb = new ArrayList<>();
    private final Map<String, ImUserPref> prefDb = new LinkedHashMap<>();
    private ImWebhookService service;
    private CryptoService crypto;

    @SuppressWarnings("unchecked")
    private <T> T proxyMapper(Class<T> iface, java.util.function.BiFunction<String, Object[], Object> handler) {
        return (T) Proxy.newProxyInstance(iface.getClassLoader(), new Class<?>[]{iface}, (p, m, a) -> handler.apply(m.getName(), a));
    }

    @BeforeEach
    void setUp() {
        chDb.clear();
        logDb.clear();
        prefDb.clear();
        crypto = new CryptoService();

        ImWebhookChannelMapper chMapper = proxyMapper(ImWebhookChannelMapper.class, (name, args) -> switch (name) {
            case "insert" -> { ImWebhookChannel c = (ImWebhookChannel) args[0]; chDb.put(c.getId(), c); yield 1; }
            case "updateById" -> { ImWebhookChannel c = (ImWebhookChannel) args[0]; chDb.put(c.getId(), c); yield 1; }
            case "deleteById" -> { chDb.remove(String.valueOf(args[0])); yield 1; }
            case "selectById" -> chDb.get(String.valueOf(args[0]));
            case "selectList" -> new ArrayList<>(chDb.values());
            default -> null;
        });
        ImNotifyLogMapper logMapper = proxyMapper(ImNotifyLogMapper.class, (name, args) -> switch (name) {
            case "insert" -> { logDb.add((ImNotifyLog) args[0]); yield 1; }
            case "selectList" -> new ArrayList<>(logDb);
            default -> null;
        });
        ImUserPrefMapper prefMapper = proxyMapper(ImUserPrefMapper.class, (name, args) -> switch (name) {
            case "insert" -> { ImUserPref p = (ImUserPref) args[0]; prefDb.put(p.getUserId(), p); yield 1; }
            case "updateById" -> { ImUserPref p = (ImUserPref) args[0]; prefDb.put(p.getUserId(), p); yield 1; }
            case "selectById" -> prefDb.get(String.valueOf(args[0]));
            default -> null;
        });

        OutboundUrlGuard.DnsResolver dns = host -> {
            if ("127.0.0.1".equals(host) || "localhost".equalsIgnoreCase(host)) {
                return new InetAddress[]{InetAddress.getByName("127.0.0.1")};
            }
            if ("169.254.169.254".equals(host)) {
                return new InetAddress[]{InetAddress.getByName("169.254.169.254")};
            }
            return new InetAddress[]{InetAddress.getByName("93.184.216.34")};
        };
        OutboundUrlGuard guard = new OutboundUrlGuard(null, null, null, dns, k -> null);
        service = new ImWebhookService(chMapper, logMapper, prefMapper, guard, crypto, new ObjectMapper());
    }

    @Test
    void allSevenPlatformPayloadAdaptersShouldGenerateValidNativeCards() {
        String h5 = "http://127.0.0.1:8080/m/approve/MNC772104";
        for (String platform : ImWebhookService.SUPPORTED_PLATFORMS) {
            Map<String, Object> payload = service.buildPlatformPayload(
                    platform, "MNC772104", "PUBLISH_VERIFY", "技术安全复核",
                    "订单中心 MCP 上架", "李娜", "3 Tools · SSRF PASS",
                    "平台标准 MCP 发布审批流", h5, false,
                    "GLOBAL".equals(ImWebhookService.regionForPlatform(platform)) ? "en-US" : "zh-CN",
                    "my-secret-key");
            assertNotNull(payload, "Payload should not be null for " + platform);
            String json = payload.toString();
            assertTrue(json.contains(h5), platform + " payload must embed Mobile H5 link");
            if ("SLACK".equals(platform)) assertTrue(payload.containsKey("blocks"));
            if ("MS_TEAMS".equals(platform)) assertTrue(payload.containsKey("attachments"));
            if ("GOOGLE_CHAT".equals(platform)) assertTrue(payload.containsKey("cardsV2"));
            if ("FEISHU".equals(platform)) {
                assertEquals("interactive", payload.get("msg_type"));
                assertNotNull(payload.get("sign"));
            }
            if ("WECOM".equals(platform)) assertEquals("markdown", payload.get("msgtype"));
            if ("DINGTALK".equals(platform)) assertEquals("actionCard", payload.get("msgtype"));
            if ("GENERIC_WEBHOOK".equals(platform)) assertEquals(h5, payload.get("h5ApproveUrl"));
        }
    }

    @Test
    void ssrfGuardShouldBlockMetadataAndLoopbackWebhooksOnSave() {
        Map<String, Object> metaBody = Map.of(
                "platform", "SLACK",
                "name", "Evil Metadata Hook",
                "webhookUrl", "http://169.254.169.254/latest/meta-data/iam",
                "enabled", true
        );
        assertThrows(SecurityException.class, () -> service.upsertChannel("im_evil_1", metaBody, "admin"));

        Map<String, Object> loopBody = Map.of(
                "platform", "FEISHU",
                "name", "Evil Loopback Hook",
                "webhookUrl", "http://127.0.0.1:8080/api/v1/health",
                "enabled", true
        );
        assertThrows(SecurityException.class, () -> service.upsertChannel("im_evil_2", loopBody, "admin"));
    }

    @Test
    void signingSecretAndEnterpriseAppSecretShouldBeEncryptedAtRestAndNeverLeakedInDto() {
        Map<String, Object> saved = service.upsertChannel("im_feishu_test", Map.of(
                "platform", "FEISHU",
                "name", "飞书",
                "authMode", "ENTERPRISE_APP",
                "appId", "cli_a7f9c4e21b80001d",
                "appSecret", "super-app-secret-feishu-9K2m",
                "deliveryMode", "DM_AND_GROUP",
                "targetChatId", "oc_9e8a3f1",
                "webhookUrl", "https://open.feishu.example.com/demo-hook/v2/abc",
                "signingSecret", "super-secret-feishu-key-999",
                "enabled", true
        ), "admin");

        assertEquals(true, saved.get("installed"));
        assertEquals("ENTERPRISE_APP", saved.get("authMode"));
        assertEquals("cli_a7f9c4e21b80001d", saved.get("appId"));
        assertEquals(true, saved.get("hasAppSecret"));
        assertEquals("••••••••••••••••9K2m", saved.get("appSecretMask"));
        assertEquals(true, saved.get("hasSigningSecret"));
        assertFalse(saved.toString().contains("super-app-secret-feishu-9K2m"));
        assertFalse(saved.toString().contains("super-secret-feishu-key-999"));
        ImWebhookChannel entity = chDb.get("im_feishu_test");
        assertNotNull(entity.getAppSecretEnc());
        assertEquals("super-app-secret-feishu-9K2m", crypto.decryptSecret(entity.getAppSecretEnc()));
        assertEquals("super-secret-feishu-key-999", crypto.decryptSecret(entity.getSigningSecretEnc()));

        // Uninstall must disable and hide connector from active dispatches
        Map<String, Object> uninstalled = service.uninstallChannel("im_feishu_test", "admin");
        assertEquals(false, uninstalled.get("installed"));
        assertEquals(false, uninstalled.get("enabled"));
    }

    @Test
    void bpmnParserShouldReadNodeImExtensionAttributesFromTemplates() {
        BpmnWorkflowEngine engine = new BpmnWorkflowEngine(null, null, null, null, null, null, null, new ObjectMapper());
        BpmnWorkflowEngine.BpmnGraph std = engine.parseXml(BpmnTemplates.STANDARD_XML);
        BpmnWorkflowEngine.BpmnNode orgNode = std.nodes.get("Task_OrgReview");
        BpmnWorkflowEngine.BpmnNode techNode = std.nodes.get("Task_TechReview");
        assertNotNull(orgNode);
        assertNotNull(techNode);
        assertTrue(orgNode.imNotifyChannels.contains("SLACK"));
        assertTrue(orgNode.imNotifyChannels.contains("FEISHU"));
        assertTrue(techNode.imNotifyChannels.contains("MS_TEAMS"));
        assertTrue(techNode.imNotifyChannels.contains("WECOM"));

        BpmnWorkflowEngine.BpmnGraph hitl = engine.parseXml(BpmnTemplates.CLI_HITL_XML);
        BpmnWorkflowEngine.BpmnNode hitlNode = hitl.nodes.get("Task_HitlConfirm");
        assertNotNull(hitlNode);
        assertTrue(hitlNode.imUrgent);
    }

    @Test
    void dispatchForBpmnTaskShouldSendOnlyToMatchedEnabledChannels() {
        // Stub HTTP transport for offline unit test verification of real dispatch path
        service.setHttpTransportForTest((method, url, headers, body) -> new ImWebhookService.HttpRespResult(200, "{\"ok\":true,\"code\":0}"));

        service.upsertChannel("im_slack_01", Map.of(
                "platform", "SLACK", "name", "#ai-approvals", "authMode", "WEBHOOK",
                "webhookUrl", "https://hooks.slack.example.com/hook/1", "enabled", true
        ), "admin");
        service.upsertChannel("im_teams_01", Map.of(
                "platform", "MS_TEAMS", "name", "SecOps", "authMode", "WEBHOOK",
                "webhookUrl", "https://teams.webhook.example.com/hook/2", "enabled", false
        ), "admin");
        service.upsertChannel("im_feishu_01", Map.of(
                "platform", "FEISHU", "name", "飞书群", "authMode", "WEBHOOK",
                "webhookUrl", "https://open.feishu.example.com/hook/3", "enabled", true
        ), "admin");

        McpOrder order = new McpOrder();
        order.setOrderNo("MNC990011");
        order.setOrderType("PUBLISH_VERIFY");
        order.setTitle("订单中心 MCP 上架审批");
        order.setApplicantName("李娜");
        order.setReason("3 Tools · 4步探测通过");

        BpmnWorkflowEngine.BpmnNode node = new BpmnWorkflowEngine.BpmnNode();
        node.id = "Task_TechReview";
        node.name = "技术安全复核";
        node.imNotifyChannels = "SLACK,MS_TEAMS,FEISHU";

        List<ImNotifyLog> logs = service.dispatchForBpmnTask(order, node, "平台标准 MCP 发布审批流");
        assertEquals(2, logs.size(), "Only enabled SLACK and FEISHU should receive notifications (MS_TEAMS is disabled)");
        assertTrue(logs.stream().allMatch(l -> "SENT".equals(l.getDeliveryStatus())));
        assertTrue(logs.stream().allMatch(l -> l.getTargetUrl().endsWith("/m/approve/MNC990011")));
    }

    @Test
    void realTestMustFailOnEmptyOrInvalidCredentialsAndSupportCustomConnectorCrud() {
        // 1. Empty Feishu credentials must NEVER fake-pass
        ImNotifyLog emptyTest = service.testDraft(Map.of(
                "platform", "FEISHU", "authMode", "ENTERPRISE_APP", "appId", "", "appSecret", ""
        ), false);
        assertEquals("FAILED", emptyTest.getDeliveryStatus());

        // 2. Feishu returning non-zero error code from real HTTP must FAIL (no silent SIMULATED)
        service.setHttpTransportForTest((method, url, headers, body) ->
                new ImWebhookService.HttpRespResult(200, "{\"code\":10003,\"msg\":\"invalid app_id\"}"));
        ImNotifyLog badCreds = service.testDraft(Map.of(
                "platform", "FEISHU", "authMode", "ENTERPRISE_APP",
                "appId", "cli_wrong_id", "appSecret", "wrong_secret"
        ), false);
        assertEquals("FAILED", badCreds.getDeliveryStatus());
        assertTrue(badCreds.getErrorMessage().contains("invalid app_id"));

        // 3. Create & delete custom connector (non-builtin)
        Map<String, Object> custom = service.upsertChannel(null, Map.of(
                "platform", "CUSTOM", "name", "内部 OA 审批通知", "description", "推送至内部 OA",
                "authMode", "BEARER_TOKEN", "webhookUrl", "https://oa.corp.example.com/notify",
                "appSecret", "oa-bearer-token-8899", "enabled", true
        ), "admin");
        String cid = String.valueOf(custom.get("id"));
        assertEquals(false, custom.get("builtin"));
        assertEquals(true, custom.get("hasAppSecret"));
        assertFalse(custom.toString().contains("oa-bearer-token-8899"));
        service.deleteChannel(cid, "admin");
        assertNull(chDb.get(cid));
    }
}
