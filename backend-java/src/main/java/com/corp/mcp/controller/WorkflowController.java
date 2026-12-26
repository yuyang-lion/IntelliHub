package com.corp.mcp.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.corp.mcp.entity.WfProcessDef;
import com.corp.mcp.entity.WfProcessInstance;
import com.corp.mcp.mapper.WfProcessDefMapper;
import com.corp.mcp.mapper.WfProcessInstanceMapper;
import com.corp.mcp.service.BpmnTemplates;
import com.corp.mcp.service.BpmnWorkflowEngine;
import com.corp.mcp.service.IamMemoryStore;
import com.corp.mcp.service.UserSessionContext;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@RestController
public class WorkflowController {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private final WfProcessDefMapper defMapper;
    private final WfProcessInstanceMapper instanceMapper;
    private final BpmnWorkflowEngine engine;
    private final IamMemoryStore iam;
    private final UserSessionContext sessionContext;

    public WorkflowController(WfProcessDefMapper defMapper,
                              WfProcessInstanceMapper instanceMapper,
                              BpmnWorkflowEngine engine,
                              IamMemoryStore iam,
                              UserSessionContext sessionContext) {
        this.defMapper = defMapper;
        this.instanceMapper = instanceMapper;
        this.engine = engine;
        this.iam = iam;
        this.sessionContext = sessionContext;
    }

    private boolean canManageWorkflow(String scopeType) {
        if ("USER".equalsIgnoreCase(scopeType)) {
            return sessionContext.hasAnyRole(iam, "PLATFORM_ADMIN", "ORG_ADMIN", "PROVIDER");
        }
        return sessionContext.hasAnyRole(iam, "PLATFORM_ADMIN", "ORG_ADMIN");
    }

    private Map<String, Object> toDto(WfProcessDef w, List<WfProcessInstance> running) {
        long cnt = running.stream().filter(i -> w.getId().equals(i.getProcessDefId())).count();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", w.getId());
        m.put("processKey", w.getProcessKey());
        m.put("name", w.getName());
        m.put("description", w.getDescription() != null ? w.getDescription() : "");
        m.put("scopeType", w.getScopeType());
        m.put("scopeId", w.getScopeId());
        m.put("scopeLabel", w.getScopeLabel());
        m.put("triggerEvent", w.getTriggerEvent());
        m.put("version", w.getVersion());
        m.put("isDefault", Boolean.TRUE.equals(w.getIsDefault()));
        m.put("status", w.getStatus());
        m.put("chainPreview", w.getChainPreview() != null ? w.getChainPreview() : "");
        m.put("bpmnXml", w.getBpmnXml());
        m.put("createdBy", w.getCreatedBy());
        m.put("createdByName", w.getCreatedByName());
        m.put("updatedAt", w.getUpdatedAt() != null ? w.getUpdatedAt().format(FMT) : "");
        m.put("inFlightCount", cnt);
        return m;
    }

    @GetMapping("/api/v1/workflows")
    public Map<String, Object> list(@RequestParam(required = false) String scopeType,
                                    @RequestParam(required = false) String q) {
        List<WfProcessDef> defs = defMapper.selectList(new LambdaQueryWrapper<WfProcessDef>()
                .orderByDesc(WfProcessDef::getIsDefault)
                .orderByDesc(WfProcessDef::getUpdatedAt));
        List<WfProcessInstance> running = instanceMapper.selectList(new LambdaQueryWrapper<WfProcessInstance>()
                .eq(WfProcessInstance::getStatus, "RUNNING"));
        List<Map<String, Object>> items = defs.stream()
                .filter(w -> scopeType == null || scopeType.isBlank() || scopeType.equals(w.getScopeType()))
                .filter(w -> q == null || q.isBlank() ||
                        w.getName().toLowerCase().contains(q.toLowerCase()) ||
                        w.getProcessKey().toLowerCase().contains(q.toLowerCase()))
                .map(w -> toDto(w, running))
                .toList();
        return Map.of(
                "items", items,
                "dbStatus", Map.of("engine", "MySQL (Spring Boot + MyBatis-Plus)", "connected", true, "database", "mcp_platform")
        );
    }

    @GetMapping("/api/v1/workflows/{id}")
    public ResponseEntity<?> getOne(@PathVariable String id) {
        WfProcessDef wf = defMapper.selectById(id);
        if (wf == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "流程不存在"));
        return ResponseEntity.ok(Map.of("workflow", toDto(wf, List.of())));
    }

    @PostMapping("/api/v1/workflows/validate")
    public Map<String, Object> validate(@RequestBody Map<String, Object> body) {
        return engine.validateXml((String) body.get("bpmnXml"), (String) body.get("scopeType"));
    }

    @PostMapping("/api/v1/workflows/preview-match")
    public Map<String, Object> previewMatch(@RequestBody Map<String, Object> body) {
        Map<String, Object> match = engine.matchWorkflow(
                (String) body.get("appCode"),
                (String) body.get("categoryId"),
                sessionContext.getCurrentUserId(iam),
                (String) body.get("triggerEvent")
        );
        boolean hasHighRisk = Boolean.TRUE.equals(body.get("hasHighRiskTool"));
        String trigger = body.get("triggerEvent") != null ? String.valueOf(body.get("triggerEvent")) : "";
        WfProcessDef wf = (WfProcessDef) match.get("workflow");
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("matchedBy", match.get("matchedBy"));
        res.put("branchHint", "NET_POLICY_APPROVAL".equals(trigger)
                ? "网络开通申请：审批通过后将自动加入「允许平台调用的外部系统」名单"
                : (hasHighRisk ? "检测到高危 Tool：将命中【高危双人会签 / 安全复核】分支" : "常规能力：将按标准审批分支流转"));
        res.put("workflow", wf == null ? null : Map.of(
                "id", wf.getId(),
                "name", wf.getName(),
                "version", wf.getVersion(),
                "scopeLabel", wf.getScopeLabel(),
                "chainPreview", wf.getChainPreview() != null ? wf.getChainPreview() : engine.buildChainPreview(wf.getBpmnXml())
        ));
        return res;
    }

    @PostMapping("/api/v1/workflows")
    public ResponseEntity<?> create(@RequestBody Map<String, Object> body) {
        String scopeType = body.get("scopeType") != null ? String.valueOf(body.get("scopeType")).toUpperCase() : "CATEGORY";
        if ("USER".equals(scopeType)) {
            return ResponseEntity.badRequest().body(Map.of("message", "为保障审批合规防绕审，已停用个人级自定义流，请选择「分类红线」「机构特例」或「平台全局默认」"));
        }
        if (!canManageWorkflow(scopeType)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权创建该作用域的审批流程"));
        }
        String xml = (String) body.get("bpmnXml");
        String cloneId = (String) body.get("cloneFromId");
        if ((xml == null || xml.isBlank()) && cloneId != null && !cloneId.isBlank()) {
            WfProcessDef src = defMapper.selectById(cloneId);
            if (src != null) xml = src.getBpmnXml();
        }
        if (xml == null || xml.isBlank()) {
            xml = BpmnTemplates.byTemplate((String) body.get("template"));
        }

        String userId = sessionContext.getCurrentUserId(iam);
        String userName = sessionContext.getCurrentUserName(iam);
        String scopeId = body.get("scopeId") != null && !String.valueOf(body.get("scopeId")).isBlank()
                ? String.valueOf(body.get("scopeId"))
                : ("GLOBAL".equals(scopeType) ? "ALL" : "ORG".equals(scopeType) ? "00601" : "security");
        String scopeLabel;
        if (body.get("scopeLabel") != null && !String.valueOf(body.get("scopeLabel")).isBlank()) {
            scopeLabel = String.valueOf(body.get("scopeLabel"));
        } else if ("GLOBAL".equals(scopeType)) {
            scopeLabel = "平台全局 · 默认";
        } else if ("ORG".equals(scopeType)) {
            scopeLabel = "机构特例 · " + scopeId;
        } else {
            scopeLabel = "分类红线 · " + iam.findCategoryName("MCP", scopeId);
        }

        WfProcessDef wf = new WfProcessDef();
        wf.setId("WF_" + (System.currentTimeMillis() % 100000000));
        wf.setProcessKey("wf_" + scopeType.toLowerCase() + "_" + (System.currentTimeMillis() % 100000));
        wf.setName(body.get("name") != null && !String.valueOf(body.get("name")).isBlank()
                ? String.valueOf(body.get("name")) : "新建 MCP 审批流程");
        wf.setDescription("通过 Vue + Java BPMN 2.0 设计器创建");
        wf.setScopeType(scopeType);
        wf.setScopeId(scopeId);
        wf.setScopeLabel(scopeLabel);
        wf.setTriggerEvent(body.get("triggerEvent") != null ? String.valueOf(body.get("triggerEvent")) : "MCP_CREATE_PUBLISH");
        wf.setVersion(1);
        wf.setIsDefault(false);
        wf.setStatus("DRAFT");
        wf.setChainPreview(engine.buildChainPreview(xml));
        wf.setBpmnXml(xml);
        wf.setCreatedBy(userId);
        wf.setCreatedByName(userName);
        wf.setCreatedAt(LocalDateTime.now());
        wf.setUpdatedAt(LocalDateTime.now());
        defMapper.insert(wf);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "workflow", toDto(wf, List.of()),
                "message", "已创建流程草稿「" + wf.getName() + "」"
        ));
    }

    @PutMapping("/api/v1/workflows/{id}")
    public ResponseEntity<?> update(@PathVariable String id, @RequestBody Map<String, Object> body) {
        WfProcessDef wf = defMapper.selectById(id);
        if (wf == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "流程不存在"));
        String targetScope = body.get("scopeType") != null ? String.valueOf(body.get("scopeType")) : wf.getScopeType();
        if (!canManageWorkflow(targetScope)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权编辑该审批流程"));
        }
        if (body.get("name") != null) wf.setName(String.valueOf(body.get("name")));
        if (body.get("description") != null) wf.setDescription(String.valueOf(body.get("description")));
        if (body.get("scopeType") != null) wf.setScopeType(String.valueOf(body.get("scopeType")));
        if (body.get("scopeId") != null) wf.setScopeId(String.valueOf(body.get("scopeId")));
        if (body.get("scopeLabel") != null) wf.setScopeLabel(String.valueOf(body.get("scopeLabel")));
        if (body.get("triggerEvent") != null) wf.setTriggerEvent(String.valueOf(body.get("triggerEvent")));
        if (body.get("bpmnXml") != null) {
            wf.setBpmnXml(String.valueOf(body.get("bpmnXml")));
            wf.setChainPreview(engine.buildChainPreview(wf.getBpmnXml()));
        }
        wf.setUpdatedAt(LocalDateTime.now());
        defMapper.updateById(wf);
        return ResponseEntity.ok(Map.of("workflow", toDto(wf, List.of()), "message", "BPMN 2.0 流程草稿已保存至 MySQL"));
    }

    @DeleteMapping("/api/v1/workflows/{id}")
    public ResponseEntity<?> deleteWorkflow(@PathVariable String id) {
        WfProcessDef wf = defMapper.selectById(id);
        if (wf == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "流程不存在"));
        if (!canManageWorkflow(wf.getScopeType())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权删除该审批流程"));
        }
        if ("GLOBAL".equals(wf.getScopeType()) && "ACTIVE".equals(wf.getStatus())) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "生效中的平台全局默认流不可删除"));
        }
        if ("ACTIVE".equals(wf.getStatus()) && !"USER".equals(wf.getScopeType())) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "请先停用该流程后再删除"));
        }
        defMapper.deleteById(id);
        return ResponseEntity.ok(Map.of("message", "已删除流程「" + wf.getName() + "」"));
    }

    @PostMapping("/api/v1/workflows/{id}/toggle")
    public ResponseEntity<?> toggleStatus(@PathVariable String id) {
        WfProcessDef wf = defMapper.selectById(id);
        if (wf == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "流程不存在"));
        if (!canManageWorkflow(wf.getScopeType())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权启停该审批流程"));
        }
        boolean currentlyActive = "ACTIVE".equals(wf.getStatus());
        if (currentlyActive && "GLOBAL".equals(wf.getScopeType())) {
            long activeGlobal = defMapper.selectCount(new LambdaQueryWrapper<WfProcessDef>()
                    .eq(WfProcessDef::getScopeType, "GLOBAL")
                    .eq(WfProcessDef::getTriggerEvent, wf.getTriggerEvent())
                    .eq(WfProcessDef::getStatus, "ACTIVE"));
            if (activeGlobal <= 1) {
                return ResponseEntity.status(HttpStatus.CONFLICT)
                        .body(Map.of("message", "该业务动作至少需保留 1 条生效中的平台全局默认流，不可停用"));
            }
        }
        wf.setStatus(currentlyActive ? "DRAFT" : "ACTIVE");
        wf.setUpdatedAt(LocalDateTime.now());
        defMapper.updateById(wf);
        return ResponseEntity.ok(Map.of(
                "workflow", toDto(wf, List.of()),
                "message", currentlyActive ? ("已停用流程「" + wf.getName() + "」，将自动回退至下级/全局默认流") : ("已启用流程「" + wf.getName() + "」")
        ));
    }

    @PostMapping("/api/v1/workflows/{id}/set-default")
    public ResponseEntity<?> setDefault(@PathVariable String id) {
        WfProcessDef wf = defMapper.selectById(id);
        if (wf == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "流程不存在"));
        if (!canManageWorkflow(wf.getScopeType())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：仅平台或机构管理员可设置默认审批流"));
        }
        defMapper.update(null, new LambdaUpdateWrapper<WfProcessDef>()
                .eq(WfProcessDef::getScopeType, wf.getScopeType())
                .eq(WfProcessDef::getScopeId, wf.getScopeId())
                .eq(WfProcessDef::getTriggerEvent, wf.getTriggerEvent())
                .set(WfProcessDef::getIsDefault, false));
        wf.setIsDefault(true);
        wf.setUpdatedAt(LocalDateTime.now());
        defMapper.updateById(wf);
        return ResponseEntity.ok(Map.of("workflow", toDto(wf, List.of()), "message", "已将「" + wf.getName() + "」设为当前作用域默认审批流"));
    }

    @PostMapping("/api/v1/workflows/{id}/publish")
    public ResponseEntity<?> publish(@PathVariable String id, @RequestBody(required = false) Map<String, Object> body) {
        WfProcessDef wf = defMapper.selectById(id);
        if (wf == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "流程不存在"));
        String scopeType = (body != null && body.get("scopeType") != null) ? String.valueOf(body.get("scopeType")) : wf.getScopeType();
        if (!canManageWorkflow(scopeType)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "RBAC 拦截：无权发布该作用域的审批流程"));
        }
        String xml = (body != null && body.get("bpmnXml") != null) ? String.valueOf(body.get("bpmnXml")) : wf.getBpmnXml();

        Map<String, Object> check = engine.validateXml(xml, scopeType);
        if (!Boolean.TRUE.equals(check.get("valid"))) {
            return ResponseEntity.badRequest().body(Map.of("error", "BPMN_INVALID", "errors", check.get("errors"), "message", "流程校验未通过"));
        }
        if (body != null && body.get("name") != null) wf.setName(String.valueOf(body.get("name")));
        wf.setBpmnXml(xml);
        wf.setChainPreview(String.valueOf(check.get("chainPreview")));
        if ("ACTIVE".equals(wf.getStatus())) wf.setVersion(wf.getVersion() + 1);
        wf.setStatus("ACTIVE");
        wf.setUpdatedAt(LocalDateTime.now());
        defMapper.updateById(wf);

        if (body != null && Boolean.TRUE.equals(body.get("setDefault"))) {
            setDefault(id);
            wf = defMapper.selectById(id);
        }
        return ResponseEntity.ok(Map.of(
                "workflow", toDto(wf, List.of()),
                "message", "流程「" + wf.getName() + "」v" + wf.getVersion() + " 已发布启用（在途工单不受影响）"
        ));
    }

    @GetMapping("/api/v1/console/orders/{orderNo}/workflow-trace")
    public Map<String, Object> trace(@PathVariable String orderNo) {
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("trace", engine.getTrace(orderNo));
        return res;
    }
}
