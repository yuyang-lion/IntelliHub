package com.corp.mcp.controller;

import com.corp.mcp.service.EvalService;
import com.corp.mcp.service.IamMemoryStore;
import com.corp.mcp.service.UserSessionContext;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * v5.2.0 Four-Domain Online Evaluation Suite & Regression Benchmark Controller.
 * Covers MCP, Skill, CLI, and vMCP suites, cases, Trace-to-Case import,
 * single-case preview, full regression runs, baseline promotion, and BPMN gate status.
 */
@RestController
@RequestMapping("/api/v1/eval")
public class EvalController {

    private final EvalService evalService;
    private final IamMemoryStore iam;
    private final UserSessionContext sessionContext;

    public EvalController(EvalService evalService,
                          IamMemoryStore iam,
                          UserSessionContext sessionContext) {
        this.evalService = evalService;
        this.iam = iam;
        this.sessionContext = sessionContext;
    }

    private boolean canRead() {
        return sessionContext.hasPermission(iam, "C16")
                || sessionContext.hasPermission(iam, "C02")
                || sessionContext.hasPermission(iam, "C08")
                || sessionContext.hasPermission(iam, "C11")
                || sessionContext.hasPermission(iam, "C12")
                || sessionContext.hasPermission(iam, "P06");
    }

    private boolean canWrite() {
        return sessionContext.hasWritePermission(iam, "C16")
                || sessionContext.hasWritePermission(iam, "C02")
                || sessionContext.hasWritePermission(iam, "C08")
                || sessionContext.hasWritePermission(iam, "C11");
    }

    private String actor() {
        String name = sessionContext.getCurrentUserName(iam);
        return (name != null && !name.isBlank()) ? name : sessionContext.getCurrentUserId(iam);
    }

    private String orgCode() {
        java.util.Set<String> allowed = sessionContext.getAllowedOrgCodes(iam);
        return (allowed != null && !allowed.isEmpty()) ? allowed.iterator().next() : "00601";
    }

    private boolean isFullScope() {
        return sessionContext.isFullDataScope(iam);
    }

    @GetMapping("/assets")
    public ResponseEntity<?> listBindableAssets(@RequestParam(required = false, defaultValue = "MCP") String assetType) {
        if (!canRead()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "权限拦截：当前账号缺少「评测基准」查看权限"));
        }
        return ResponseEntity.ok(evalService.listBindableAssets(assetType));
    }

    @GetMapping("/asset-badges")
    public ResponseEntity<?> listAssetBadges(@RequestParam(required = false) String assetType) {
        if (!canRead()) {
            return ResponseEntity.ok(Map.of("items", Map.of()));
        }
        return ResponseEntity.ok(evalService.listAssetEvalBadges(assetType));
    }

    @GetMapping("/templates/{assetType}")
    public ResponseEntity<?> downloadTemplate(@PathVariable String assetType) {
        Map<String, Object> tpl = evalService.getTemplate(assetType);
        String filename = String.valueOf(tpl.getOrDefault("filename", "eval_template.json"));
        String content = String.valueOf(tpl.getOrDefault("content", "{}"));
        String contentType = String.valueOf(tpl.getOrDefault("contentType", "application/json;charset=UTF-8"));
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType(contentType))
                .body(content.getBytes(StandardCharsets.UTF_8));
    }

    @PostMapping(value = "/datasets/parse-preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> parseDatasetPreview(@RequestParam("file") MultipartFile file) {
        if (!canWrite()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "权限拦截：当前账号缺少「评测基准」编辑权限"));
        }
        try {
            return ResponseEntity.ok(evalService.parseDatasetPreview(file.getOriginalFilename(), file.getBytes()));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @PostMapping(value = "/suites/{suiteId}/cases/import-file", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> importCasesFromFile(@PathVariable String suiteId,
                                                 @RequestParam("file") MultipartFile file) {
        if (!canWrite()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "权限拦截：当前账号缺少「评测基准」编辑权限"));
        }
        try {
            return ResponseEntity.ok(evalService.importCasesFromFile(suiteId, file.getOriginalFilename(), file.getBytes(), actor()));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @GetMapping("/suites/{suiteId}/export")
    public ResponseEntity<?> exportSuiteDataset(@PathVariable String suiteId) {
        if (!canRead()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "权限拦截：当前账号缺少「评测基准」查看权限"));
        }
        try {
            return ResponseEntity.ok(evalService.exportSuiteDataset(suiteId));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", e.getMessage()));
        }
    }

    @PostMapping(value = "/suites/{suiteId}/cases/{caseId}/fixtures", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> uploadCaseFixture(@PathVariable String suiteId,
                                               @PathVariable String caseId,
                                               @RequestParam("file") MultipartFile file,
                                               @RequestParam(required = false, defaultValue = "测试样本 / 只读夹具") String role) {
        if (!canWrite()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "权限拦截：当前账号缺少「评测基准」编辑权限"));
        }
        try {
            return ResponseEntity.ok(evalService.uploadCaseFixture(suiteId, caseId, file.getOriginalFilename(), file.getBytes(), role, actor()));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @DeleteMapping("/suites/{suiteId}/cases/{caseId}/fixtures/{fixtureId}")
    public ResponseEntity<?> deleteCaseFixture(@PathVariable String suiteId,
                                               @PathVariable String caseId,
                                               @PathVariable String fixtureId) {
        if (!canWrite()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "权限拦截：当前账号缺少「评测基准」编辑权限"));
        }
        try {
            return ResponseEntity.ok(evalService.deleteCaseFixture(suiteId, caseId, fixtureId, actor()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @GetMapping("/suites")
    public ResponseEntity<?> listSuites(@RequestParam(required = false) String assetType,
                                        @RequestParam(required = false) String keyword) {
        if (!canRead()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "权限拦截：当前账号缺少「评测基准」查看权限"));
        }
        Map<String, Object> data = evalService.listSuites(assetType, keyword, orgCode(), isFullScope());
        data.put("canWrite", canWrite());
        return ResponseEntity.ok(data);
    }

    @PostMapping("/suites")
    public ResponseEntity<?> createSuite(@RequestBody Map<String, Object> body) {
        if (!canWrite()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "权限拦截：当前账号缺少「评测基准」编辑权限"));
        }
        try {
            return ResponseEntity.ok(evalService.createSuite(body, actor(), orgCode()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @PutMapping("/suites/{suiteId}")
    public ResponseEntity<?> updateSuite(@PathVariable String suiteId, @RequestBody Map<String, Object> body) {
        if (!canWrite()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "权限拦截：当前账号缺少「评测基准」编辑权限"));
        }
        try {
            return ResponseEntity.ok(evalService.updateSuite(suiteId, body, actor()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @DeleteMapping("/suites/{suiteId}")
    public ResponseEntity<?> deleteSuite(@PathVariable String suiteId) {
        if (!canWrite()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "权限拦截：当前账号缺少「评测基准」删除权限"));
        }
        evalService.deleteSuite(suiteId, actor());
        return ResponseEntity.ok(Map.of("ok", true));
    }

    @GetMapping("/suites/{suiteId}/cases")
    public ResponseEntity<?> listCases(@PathVariable String suiteId) {
        if (!canRead()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "权限拦截：当前账号缺少「评测基准」查看权限"));
        }
        try {
            Map<String, Object> data = evalService.listCases(suiteId);
            data.put("canWrite", canWrite());
            return ResponseEntity.ok(data);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", e.getMessage()));
        }
    }

    @PostMapping("/suites/{suiteId}/cases")
    public ResponseEntity<?> createCase(@PathVariable String suiteId, @RequestBody Map<String, Object> body) {
        if (!canWrite()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "权限拦截：当前账号缺少「评测基准」编辑权限"));
        }
        try {
            return ResponseEntity.ok(evalService.saveCase(suiteId, null, body, actor()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @PutMapping("/suites/{suiteId}/cases/{caseId}")
    public ResponseEntity<?> updateCase(@PathVariable String suiteId,
                                        @PathVariable String caseId,
                                        @RequestBody Map<String, Object> body) {
        if (!canWrite()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "权限拦截：当前账号缺少「评测基准」编辑权限"));
        }
        try {
            return ResponseEntity.ok(evalService.saveCase(suiteId, caseId, body, actor()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @DeleteMapping("/suites/{suiteId}/cases/{caseId}")
    public ResponseEntity<?> deleteCase(@PathVariable String suiteId, @PathVariable String caseId) {
        if (!canWrite()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "权限拦截：当前账号缺少「评测基准」删除权限"));
        }
        evalService.deleteCase(suiteId, caseId, actor());
        return ResponseEntity.ok(Map.of("ok", true));
    }

    @PostMapping("/suites/{suiteId}/cases/import-trace")
    public ResponseEntity<?> importFromTrace(@PathVariable String suiteId, @RequestBody Map<String, Object> body) {
        if (!canWrite()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "权限拦截：当前账号缺少「评测基准」编辑权限"));
        }
        String traceId = body != null && body.get("traceId") != null ? String.valueOf(body.get("traceId")).trim() : "";
        if (traceId.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "请提供需要沉淀的 TraceID"));
        }
        try {
            return ResponseEntity.ok(evalService.importFromTrace(suiteId, traceId, actor()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @PostMapping("/suites/{suiteId}/cases/{caseId}/preview")
    public ResponseEntity<?> previewCase(@PathVariable String suiteId,
                                         @PathVariable String caseId,
                                         @RequestBody(required = false) Map<String, Object> body) {
        if (!canRead()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "权限拦截：当前账号缺少「评测基准」查看权限"));
        }
        String ver = body != null && body.get("assetVersion") != null ? String.valueOf(body.get("assetVersion")) : "preview";
        String execMode = body != null && body.get("executionMode") != null ? String.valueOf(body.get("executionMode")) : null;
        try {
            return ResponseEntity.ok(evalService.previewCase(suiteId, caseId, ver, execMode));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @PostMapping("/suites/{suiteId}/run")
    public ResponseEntity<?> runSuite(@PathVariable String suiteId,
                                      @RequestBody(required = false) Map<String, Object> body) {
        if (!canWrite()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "权限拦截：当前账号缺少「评测基准」运行权限"));
        }
        String ver = body != null && body.get("assetVersion") != null ? String.valueOf(body.get("assetVersion")) : "";
        String trigger = body != null && body.get("triggerType") != null ? String.valueOf(body.get("triggerType")) : "MANUAL";
        String execMode = body != null && body.get("executionMode") != null ? String.valueOf(body.get("executionMode")) : null;
        try {
            return ResponseEntity.ok(evalService.runSuite(suiteId, ver, trigger, actor(), execMode));
        } catch (SecurityException se) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", se.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @GetMapping("/suites/{suiteId}/runs")
    public ResponseEntity<?> listRuns(@PathVariable String suiteId) {
        if (!canRead()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "权限拦截：当前账号缺少「评测基准」查看权限"));
        }
        return ResponseEntity.ok(Map.of("items", evalService.listRuns(suiteId)));
    }

    @GetMapping("/runs/{runId}")
    public ResponseEntity<?> getRunDetail(@PathVariable String runId) {
        if (!canRead()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "权限拦截：当前账号缺少「评测基准」查看权限"));
        }
        try {
            Map<String, Object> data = evalService.getRunDetail(runId);
            data.put("canWrite", canWrite());
            return ResponseEntity.ok(data);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", e.getMessage()));
        }
    }

    @PostMapping("/runs/{runId}/promote-baseline")
    public ResponseEntity<?> promoteBaseline(@PathVariable String runId) {
        if (!canWrite()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("message", "权限拦截：当前账号缺少「评测基准」基线管理权限"));
        }
        try {
            return ResponseEntity.ok(evalService.promoteBaseline(runId, actor()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @GetMapping("/gate-status")
    public ResponseEntity<?> gateStatus(@RequestParam(required = false) String assetType,
                                        @RequestParam(required = false) String assetCode) {
        return ResponseEntity.ok(evalService.getGateStatus(assetType, assetCode));
    }
}
