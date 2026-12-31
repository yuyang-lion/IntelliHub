package com.corp.mcp.controller;

import com.corp.mcp.entity.McpOrder;
import com.corp.mcp.entity.SkillAsset;
import com.corp.mcp.entity.WfProcessDef;
import com.corp.mcp.mapper.McpOrderMapper;
import com.corp.mcp.service.AssetHealthService;
import com.corp.mcp.service.AssetVersionService;
import com.corp.mcp.service.BpmnWorkflowEngine;
import com.corp.mcp.service.IamMemoryStore;
import com.corp.mcp.service.UserSessionContext;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@RestController
public class SkillsController {
    private static final DateTimeFormatter DT_MIN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private final IamMemoryStore iam;
    private final UserSessionContext sessionContext;
    private final McpOrderMapper orderMapper;
    private final BpmnWorkflowEngine workflowEngine;
    private final AssetVersionService assetVersionService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private AssetHealthService assetHealthService;

    public SkillsController(IamMemoryStore iam,
                            UserSessionContext sessionContext,
                            McpOrderMapper orderMapper,
                            BpmnWorkflowEngine workflowEngine,
                            AssetVersionService assetVersionService) {
        this.iam = iam;
        this.sessionContext = sessionContext;
        this.orderMapper = orderMapper;
        this.workflowEngine = workflowEngine;
        this.assetVersionService = assetVersionService;
    }

    @GetMapping("/api/v1/market/skills")
    public Map<String, Object> marketSkills(@RequestParam(required = false) String q,
                                            @RequestParam(required = false) String categoryId,
                                            @RequestParam(required = false) Boolean mine,
                                            @RequestParam(required = false) Boolean featured,
                                            @RequestParam(required = false) String agent,
                                            @RequestParam(required = false) Boolean withMcp,
                                            @RequestParam(required = false) String sort) {
        List<Map<String, Object>> list = iam.listSkills().stream()
                .filter(s -> "PUBLISHED".equals(s.get("status")) && "LISTED".equals(s.get("marketStatus")))
                .filter(s -> !Boolean.TRUE.equals(mine) || Boolean.TRUE.equals(s.get("installed")))
                .filter(s -> !Boolean.TRUE.equals(featured) || Boolean.TRUE.equals(s.get("featured")))
                .filter(s -> categoryId == null || categoryId.isBlank() || categoryId.equals(s.get("categoryId")))
                .filter(s -> {
                    if (agent == null || agent.isBlank()) return true;
                    @SuppressWarnings("unchecked")
                    List<String> ags = (List<String>) s.getOrDefault("compatibleAgents", List.of());
                    return ags.contains(agent);
                })
                .filter(s -> {
                    if (!Boolean.TRUE.equals(withMcp)) return true;
                    @SuppressWarnings("unchecked")
                    List<String> bm = (List<String>) s.getOrDefault("boundMcps", List.of());
                    return !bm.isEmpty();
                })
                .filter(s -> {
                    if (q == null || q.isBlank()) return true;
                    String kw = q.toLowerCase();
                    return String.valueOf(s.get("nameCn")).toLowerCase().contains(kw)
                            || String.valueOf(s.get("slug")).toLowerCase().contains(kw)
                            || String.valueOf(s.get("summary")).toLowerCase().contains(kw);
                })
                .map(s -> {
                    if (assetHealthService == null) return s;
                    Map<String, Object> copy = new LinkedHashMap<>(s);
                    copy.put("healthScore", assetHealthService.scoreSkill(s));
                    return copy;
                })
                .toList();
        return Map.of("items", list);
    }

    @GetMapping("/api/v1/market/skills/{code}")
    public ResponseEntity<?> skillDetail(@PathVariable String code) {
        Map<String, Object> s = iam.findSkillMap(code);
        if (s == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "Skill 不存在"));
        if (assetHealthService != null) {
            Map<String, Object> copy = new LinkedHashMap<>(s);
            copy.put("healthScore", assetHealthService.scoreSkill(s));
            return ResponseEntity.ok(copy);
        }
        return ResponseEntity.ok(s);
    }

    @PostMapping("/api/v1/market/skills/{code}/install")
    public ResponseEntity<?> installSkill(@PathVariable String code, @RequestBody(required = false) Map<String, Object> body) {
        String targetAgent = body != null && body.get("targetAgent") != null ? String.valueOf(body.get("targetAgent")) : "Cursor";
        String installMode = body != null && body.get("installMode") != null ? String.valueOf(body.get("installMode")) : "GLOBAL";
        String installPath = body != null && body.get("installPath") != null ? String.valueOf(body.get("installPath")) : "";
        Map<String, Object> rec = iam.installSkill(code, targetAgent, installMode, installPath);
        if (rec == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "Skill 不存在"));
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("record", rec, "message", "已安装 Skill「" + rec.get("nameCn") + "」至 " + targetAgent));
    }

    @PostMapping("/api/v1/market/skills/{code}/star")
    public ResponseEntity<?> starSkill(@PathVariable String code) {
        Map<String, Object> res = iam.toggleSkillStar(code);
        if (res == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "Skill 不存在"));
        return ResponseEntity.ok(res);
    }

    @GetMapping("/api/v1/skill-installs")
    public Map<String, Object> listInstalls() {
        return Map.of("items", iam.listSkillInstalls());
    }

    @DeleteMapping("/api/v1/skill-installs/{code}")
    public Map<String, Object> uninstallSkill(@PathVariable String code) {
        iam.uninstallSkill(code);
        return Map.of("message", "已卸载该 Skill");
    }

    @GetMapping(value = "/skills/install.sh", produces = MediaType.TEXT_PLAIN_VALUE)
    public String installScript() {
        return "#!/usr/bin/env bash\necho 'IntelliHub (智枢) Skill Installer (Spring Boot 3)'\necho 'Installing skill: '$1\n";
    }

    @GetMapping("/api/v1/console/skills")
    public Map<String, Object> consoleSkills() {
        List<Map<String, Object>> list = iam.listSkills().stream().map(s -> {
            Map<String, Object> copy = new LinkedHashMap<>(s);
            copy.putAll(assetVersionService.getVersionSummary("SKILL", String.valueOf(s.get("skillCode"))));
            return copy;
        }).toList();
        return Map.of("items", list);
    }

    @PostMapping("/api/v1/console/skills")
    public ResponseEntity<?> createSkill(@RequestBody Map<String, Object> body) {
        if (!sessionContext.hasWritePermission(iam, "C08")) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "权限拦截：当前账号缺少「Skill 连接器管理」权限"));
        }
        String nameCn = body.get("nameCn") != null ? String.valueOf(body.get("nameCn")).trim() : "";
        String slug = body.get("slug") != null ? String.valueOf(body.get("slug")).trim() : "";
        if (nameCn.isBlank() || slug.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Skill 名称与 Slug 不能为空"));
        }
        boolean isDraft = Boolean.TRUE.equals(body.get("saveAsDraft"));
        Map<String, Object> payload = new LinkedHashMap<>(body);
        payload.put("_actorName", sessionContext.getCurrentUserName(iam));
        Map<String, Object> sk = iam.createSkill(payload);
        String skillCode = String.valueOf(sk.get("skillCode"));
        if (isDraft) {
            return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                    "skill", sk,
                    "message", "Skill " + skillCode + " 已保存为草稿"
            ));
        }
        McpOrder order = submitSkillApproval(iam.findSkillEntity(skillCode));
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                "skill", iam.findSkillMap(skillCode),
                "order", order,
                "message", "Skill " + skillCode + " 已创建并触发 BPMN 2.0 审批流，生成审批单 " + order.getOrderNo() + "（审批通过后自动上架）"
        ));
    }

    @PostMapping("/api/v1/console/skills/{code}/{action}")
    public ResponseEntity<?> skillAction(@PathVariable String code, @PathVariable String action) {
        if ("publish".equals(action)) {
            if (!sessionContext.hasWritePermission(iam, "C08")) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "权限拦截：当前账号缺少「Skill 连接器管理」权限"));
            }
            SkillAsset s = iam.findSkillEntity(code);
            if (s == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "Skill 不存在"));
            if ("PUBLISHING".equals(s.getStatus())) {
                return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "该 Skill 已在审批流程中，请勿重复提交"));
            }
            s.setStatus("PUBLISHING");
            s.setMarketStatus("UNLISTED");
            iam.updateSkill(s);
            McpOrder order = submitSkillApproval(s);
            return ResponseEntity.ok(Map.of(
                    "skill", iam.findSkillMap(code),
                    "order", order,
                    "message", "已提交 Skill 发布 BPMN 审批，工单号：" + order.getOrderNo()
            ));
        }
        if (!sessionContext.hasWritePermission(iam, "C08")) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "权限拦截：当前账号缺少「Skill 连接器管理」权限"));
        }
        SkillAsset s = iam.findSkillEntity(code);
        if (s == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "Skill 不存在"));
        String nowStr = LocalDateTime.now().format(DT_MIN);
        String actorName = sessionContext.getCurrentUserName(iam);
        if ("list".equals(action)) {
            if (!"PUBLISHED".equals(s.getStatus())) {
                return ResponseEntity.status(HttpStatus.CONFLICT)
                        .body(Map.of("message", "审批拦截：仅审批通过（PUBLISHED）的 Skill 允许上架至广场"));
            }
            s.setMarketStatus("LISTED");
            if (s.getPublishedAt() == null || s.getPublishedAt().isBlank()) s.setPublishedAt(nowStr);
        }
        else if ("unlist".equals(action)) s.setMarketStatus("UNLISTED");
        else if ("toggle-featured".equals(action)) s.setFeatured(!Boolean.TRUE.equals(s.getFeatured()));
        s.setUpdatedAt(nowStr);
        s.setUpdatedBy(actorName);
        iam.updateSkill(s);
        return ResponseEntity.ok(Map.of("skill", iam.findSkillMap(code), "message", "Skill 状态已更新"));
    }

    @PostMapping("/api/v1/console/skills/{code}/versions")
    public ResponseEntity<?> publishSkillVersion(@PathVariable String code, @RequestBody Map<String, Object> body) {
        if (!sessionContext.hasWritePermission(iam, "C08")) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "权限拦截：当前账号缺少「Skill 连接器管理」权限"));
        }
        String version = body.get("version") != null ? String.valueOf(body.get("version")).trim() : "";
        if (!version.matches("^v?\\d+\\.\\d+\\.\\d+$")) {
            return ResponseEntity.badRequest().body(Map.of("message", "版本号须符合语义化版本规范（如 v1.5.0）"));
        }
        String notes = body.get("notes") != null ? String.valueOf(body.get("notes")) : "";
        String skillMd = body.get("skillMd") != null ? String.valueOf(body.get("skillMd")) : "";
        Map<String, Object> updated = iam.publishSkillVersion(code, version, notes, skillMd, sessionContext.getCurrentUserName(iam));
        if (updated == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "Skill 不存在"));
        return ResponseEntity.ok(Map.of("skill", updated, "message", "已发布新版本 " + updated.get("version")));
    }

    private McpOrder submitSkillApproval(SkillAsset skill) {
        McpOrder order = new McpOrder();
        order.setOrderNo("SKB" + System.currentTimeMillis() % 100000000);
        order.setOrderType("SKILL_PUBLISH");
        order.setTitle("Skill 发布审批 · " + skill.getNameCn());
        order.setMcpCode(skill.getSkillCode());
        order.setApplicantId(sessionContext.getCurrentUserId(iam));
        order.setApplicantName(sessionContext.getCurrentUserName(iam));
        order.setOrgCode("00601");
        order.setStatus("PENDING");
        order.setCreatedAt(LocalDateTime.now().format(DT_MIN));
        orderMapper.insert(order);
        workflowEngine.startSkillWorkflowForOrder(
                skill, order, sessionContext.getCurrentUserId(iam), sessionContext.getCurrentUserName(iam));
        return order;
    }
}
