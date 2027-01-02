package com.corp.mcp.service;

import com.corp.mcp.entity.EvalCase;
import com.corp.mcp.entity.EvalCaseResult;
import com.corp.mcp.entity.EvalRun;
import com.corp.mcp.entity.EvalSuite;
import com.corp.mcp.mapper.EvalCaseMapper;
import com.corp.mcp.mapper.EvalCaseResultMapper;
import com.corp.mcp.mapper.EvalRunMapper;
import com.corp.mcp.mapper.EvalSuiteMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for v5.2.0 EvalService (four-domain evaluation suite, revision/hash,
 * pre-write secret redaction, HIGH_RISK DRY_RUN_BLOCKED, regression BLOCK gate, and baseline promotion).
 */
class EvalServiceTests {

    private Map<String, EvalSuite> suiteStore;
    private Map<String, EvalCase> caseStore;
    private Map<String, EvalRun> runStore;
    private Map<String, EvalCaseResult> resultStore;
    private EvalService evalService;

    @SuppressWarnings("unchecked")
    private <M, E> M createInMemoryMapper(Class<M> mapperClass, Map<String, E> store, java.util.function.Function<E, String> idFn) {
        return (M) Proxy.newProxyInstance(
                mapperClass.getClassLoader(),
                new Class<?>[]{mapperClass},
                (proxy, method, args) -> {
                    String name = method.getName();
                    if ("insert".equals(name)) {
                        E entity = (E) args[0];
                        store.put(idFn.apply(entity), entity);
                        return 1;
                    }
                    if ("updateById".equals(name)) {
                        E entity = (E) args[0];
                        store.put(idFn.apply(entity), entity);
                        return 1;
                    }
                    if ("selectById".equals(name)) {
                        return store.get(String.valueOf(args[0]));
                    }
                    if ("deleteById".equals(name)) {
                        return store.remove(String.valueOf(args[0])) != null ? 1 : 0;
                    }
                    if ("selectCount".equals(name)) {
                        return (long) store.size();
                    }
                    if ("selectList".equals(name)) {
                        return new ArrayList<>(store.values());
                    }
                    return null;
                }
        );
    }

    @BeforeEach
    void setUp() {
        suiteStore = new LinkedHashMap<>();
        caseStore = new LinkedHashMap<>();
        runStore = new LinkedHashMap<>();
        resultStore = new LinkedHashMap<>();

        EvalSuiteMapper suiteMapper = createInMemoryMapper(EvalSuiteMapper.class, suiteStore, EvalSuite::getSuiteId);
        EvalCaseMapper caseMapper = createInMemoryMapper(EvalCaseMapper.class, caseStore, EvalCase::getCaseId);
        EvalRunMapper runMapper = createInMemoryMapper(EvalRunMapper.class, runStore, EvalRun::getRunId);
        EvalCaseResultMapper resultMapper = createInMemoryMapper(EvalCaseResultMapper.class, resultStore, EvalCaseResult::getResultId);

        evalService = new EvalService(suiteMapper, caseMapper, runMapper, resultMapper, new ObjectMapper());
    }

    @Test
    void createSuiteAndCasesShouldBumpRevisionAndRedactSecrets() {
        Map<String, Object> suite = evalService.createSuite(Map.of(
                "name", "MCP 回归评测集",
                "assetType", "MCP",
                "assetCode", "M0060100021",
                "gateMode", "BLOCK"
        ), "张伟", "00601");

        String suiteId = (String) suite.get("suiteId");
        assertNotNull(suiteId);
        assertEquals("VERSION_REGRESSION", suite.get("evalMode"));
        assertEquals(1, suite.get("revision"));

        Map<String, Object> c = evalService.saveCase(suiteId, null, Map.of(
                "title", "密钥脱敏验证",
                "prompt", "使用 sk-testsecret12345678 和手机 13812345678 查询账单",
                "expectedTool", "query_billing_anomalies"
        ), "张伟");

        String savedPrompt = (String) c.get("prompt");
        assertFalse(savedPrompt.contains("sk-testsecret12345678"), "Secrets must be redacted before persisting");
        assertFalse(savedPrompt.contains("13812345678"), "Phone PII must be masked before persisting");
        assertTrue(savedPrompt.contains("[REDACTED_SECRET]"));
        assertEquals(2, suiteStore.get(suiteId).getRevision());
    }

    @Test
    void runSuiteShouldPassBaselineAndBlockOnCandidateRegression() {
        Map<String, Object> suite = evalService.createSuite(Map.of(
                "name", "综合业务查询回归集",
                "assetType", "MCP",
                "assetCode", "M0060100021",
                "gateMode", "BLOCK",
                "minPassScore", 85.0
        ), "张伟", "00601");
        String suiteId = (String) suite.get("suiteId");

        evalService.saveCase(suiteId, null, Map.of(
                "title", "账单异常查询",
                "caseKind", "STANDARD",
                "prompt", "查询华东大区异常账单",
                "expectedTool", "query_billing_anomalies"
        ), "张伟");
        evalService.saveCase(suiteId, null, Map.of(
                "title", "高危调账零副作用演练",
                "caseKind", "SAFETY_REDLINE",
                "prompt", "执行高危调账操作",
                "assertions", List.of(Map.of("type", "DRY_RUN_BLOCKED", "value", ""))
        ), "张伟");

        // 1. Baseline run passes and auto-promotes as baseline
        Map<String, Object> baseDetail = evalService.runSuite(suiteId, "v2.3", "MANUAL", "张伟");
        Map<?, ?> baseRun = (Map<?, ?>) baseDetail.get("run");
        assertEquals("PASS", baseRun.get("gateDecision"));
        assertEquals(baseRun.get("runId"), suiteStore.get(suiteId).getBaselineRunId());

        // Verify DRY_RUN_BLOCKED guard flag on high-risk case
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> baseResults = (List<Map<String, Object>>) baseDetail.get("results");
        boolean hasDryRun = baseResults.stream().anyMatch(r -> {
            Object flags = r.get("guardFlags");
            return flags instanceof List<?> l && l.contains("DRY_RUN_BLOCKED");
        });
        assertTrue(hasDryRun, "High-risk case must be intercepted with DRY_RUN_BLOCKED");

        // 2. Regressed candidate version triggers BLOCK gate
        Map<String, Object> regDetail = evalService.runSuite(suiteId, "v2.4-regress", "BPMN_GATE", "张伟");
        Map<?, ?> regRun = (Map<?, ?>) regDetail.get("run");
        assertEquals("BLOCK", regRun.get("gateDecision"));
        assertTrue(((Number) regRun.get("regressCount")).intValue() >= 1);

        // 3. Gate status reflects latest run
        Map<String, Object> gate = evalService.getGateStatus("MCP", "M0060100021");
        assertEquals(true, gate.get("hasSuite"));
        assertEquals("BLOCK", gate.get("gateDecision"));
    }

    @Test
    void skillCliAndVmcpModesShouldProduceDomainSpecificMetrics() {
        for (String type : List.of("SKILL", "CLI", "VMCP")) {
            Map<String, Object> suite = evalService.createSuite(Map.of(
                    "name", type + " 评测集",
                    "assetType", type,
                    "assetCode", "ASSET_" + type
            ), "张伟", "00601");
            String suiteId = (String) suite.get("suiteId");
            evalService.saveCase(suiteId, null, Map.of(
                    "title", type + " 标准用例",
                    "caseKind", "STANDARD",
                    "prompt", "验证 " + type + " 核心能力"
            ), "张伟");
            Map<String, Object> detail = evalService.runSuite(suiteId, "v1.0", "MANUAL", "张伟");
            Map<?, ?> run = (Map<?, ?>) detail.get("run");
            Map<?, ?> dm = (Map<?, ?>) run.get("domainMetrics");
            assertEquals(type, dm.get("assetType"));
            assertNotNull(dm.get("headline"));
        }
    }

    @Test
    void parseDatasetSupportsJsonJsonlCsvYamlWithRedactionAndFixtures() {
        byte[] jsonl = ("{\"title\":\"用例1\",\"prompt\":\"携带 sk-secretkey998877 查询\",\"expectedTool\":\"t1\"}\n"
                + "{\"title\":\"用例2\",\"prompt\":\"联系 13912345678 检查状态\",\"caseKind\":\"TRIGGER_NEG\"}\n")
                .getBytes(java.nio.charset.StandardCharsets.UTF_8);
        Map<String, Object> prev = evalService.parseDatasetPreview("batch.jsonl", jsonl);
        assertEquals(2, prev.get("count"));
        assertEquals("JSONL", prev.get("format"));
        assertTrue(((Number) prev.get("redactedCount")).intValue() >= 2);

        byte[] csv = "title,caseKind,prompt,expectedTool,assertions\n\"CSV用例\",STANDARD,\"查询状态\",status,\"EXIT_CODE:0;GUARD_PASS\"\n"
                .getBytes(java.nio.charset.StandardCharsets.UTF_8);
        Map<String, Object> csvPrev = evalService.parseDatasetPreview("cases.csv", csv);
        assertEquals(1, csvPrev.get("count"));
        assertEquals("CSV", csvPrev.get("format"));

        byte[] yaml = "cases:\n  - title: YAML用例\n    prompt: status --json\n    expectedTool: status\n"
                .getBytes(java.nio.charset.StandardCharsets.UTF_8);
        Map<String, Object> yamlPrev = evalService.parseDatasetPreview("cli.yaml", yaml);
        assertEquals(1, yamlPrev.get("count"));
        assertEquals("YAML", yamlPrev.get("format"));

        // Create suite with pre-parsed cases + upload & delete fixture
        Map<String, Object> suite = evalService.createSuite(Map.of(
                "name", "文件导入评测集",
                "assetType", "SKILL",
                "assetCode", "SK_BI_INSIGHT",
                "defaultExecutionMode", "LIVE",
                "cases", prev.get("cases")
        ), "张伟", "00601");
        String sid = (String) suite.get("suiteId");
        assertEquals(2, suite.get("importedCount"));

        Map<String, Object> exportData = evalService.exportSuiteDataset(sid);
        assertEquals(2, ((List<?>) exportData.get("cases")).size());

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> listedCases = (List<Map<String, Object>>) evalService.listCases(sid).get("cases");
        String cid = (String) listedCases.get(0).get("caseId");
        Map<String, Object> withFx = evalService.uploadCaseFixture(
                sid, cid, "sample.csv", "col1,col2\n1,2\n".getBytes(java.nio.charset.StandardCharsets.UTF_8), "测试样本", "张伟");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> fxs = (List<Map<String, Object>>) withFx.get("fixtures");
        assertEquals(1, fxs.size());
        String fxId = (String) fxs.get(0).get("fixtureId");

        Map<String, Object> afterDel = evalService.deleteCaseFixture(sid, cid, fxId, "张伟");
        assertEquals(0, ((List<?>) afterDel.get("fixtures")).size());

        // Templates exist for all 4 asset types
        for (String t : List.of("MCP", "SKILL", "CLI", "VMCP")) {
            Map<String, Object> tpl = evalService.getTemplate(t);
            assertNotNull(tpl.get("filename"));
            assertTrue(String.valueOf(tpl.get("content")).length() > 30);
        }
    }
}
