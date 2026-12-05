package com.corp.mcp.controller;

import com.corp.mcp.service.IamMemoryStore;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@RestController
public class SkillsController {
    private static final DateTimeFormatter DT_MIN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private final IamMemoryStore iam;

    public SkillsController(IamMemoryStore iam) {
        this.iam = iam;
    }

    private Map<String, Object> enrich(Map<String, Object> s) {
        String code = String.valueOf(s.get("skillCode"));
        Map<String, Object> copy = new LinkedHashMap<>(s);
        Map<String, Object> inst = iam.skillInstalls.stream()
                .filter(i -> code.equals(i.get("skillCode"))).findFirst().orElse(null);
        copy.put("installed", inst != null);
        copy.put("installRecord", inst);
        copy.put("starred", iam.skillStars.contains(code));
        return copy;
    }

    @GetMapping("/api/v1/market/skills")
    public Map<String, Object> marketSkills(@RequestParam(required = false) String q,
                                            @RequestParam(required = false) String categoryId,
                                            @RequestParam(required = false) Boolean mine,
                                            @RequestParam(required = false) Boolean featured,
                                            @RequestParam(required = false) String agent,
                                            @RequestParam(required = false) Boolean withMcp,
                                            @RequestParam(required = false) String sort) {
        List<Map<String, Object>> list = iam.skills.stream()
                .filter(s -> "LISTED".equals(s.get("marketStatus")))
                .map(this::enrich)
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
                .toList();
        return Map.of("items", list);
    }

    @GetMapping("/api/v1/market/skills/{code}")
    public ResponseEntity<?> skillDetail(@PathVariable String code) {
        Map<String, Object> s = iam.skills.stream().filter(x -> code.equals(x.get("skillCode"))).findFirst().orElse(null);
        if (s == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "Skill 不存在"));
        return ResponseEntity.ok(enrich(s));
    }

    @PostMapping("/api/v1/market/skills/{code}/install")
    public ResponseEntity<?> installSkill(@PathVariable String code, @RequestBody(required = false) Map<String, Object> body) {
        Map<String, Object> s = iam.skills.stream().filter(x -> code.equals(x.get("skillCode"))).findFirst().orElse(null);
        if (s == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "Skill 不存在"));
        String targetAgent = body != null && body.get("targetAgent") != null ? String.valueOf(body.get("targetAgent")) : "Cursor";
        String installMode = body != null && body.get("installMode") != null ? String.valueOf(body.get("installMode")) : "GLOBAL";
        iam.skillInstalls.removeIf(i -> code.equals(i.get("skillCode")));
        Map<String, Object> rec = new LinkedHashMap<>();
        rec.put("skillCode", code);
        rec.put("slug", s.get("slug"));
        rec.put("nameCn", s.get("nameCn"));
        rec.put("version", s.get("version"));
        rec.put("targetAgent", targetAgent);
        rec.put("installMode", installMode);
        rec.put("installPath", "PROJECT".equals(installMode) ? ".cursor/skills/" + code : "~/.agents/skills/" + code);
        rec.put("installedAt", LocalDateTime.now().format(DT_MIN));
        iam.skillInstalls.add(0, rec);
        s.put("installs", ((Number) s.getOrDefault("installs", 0)).intValue() + 1);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("record", rec, "message", "已安装 Skill「" + s.get("nameCn") + "」至 " + targetAgent));
    }

    @PostMapping("/api/v1/market/skills/{code}/star")
    public ResponseEntity<?> starSkill(@PathVariable String code) {
        Map<String, Object> s = iam.skills.stream().filter(x -> code.equals(x.get("skillCode"))).findFirst().orElse(null);
        if (s == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "Skill 不存在"));
        boolean starred;
        if (iam.skillStars.contains(code)) {
            iam.skillStars.remove(code);
            s.put("stars", Math.max(0, ((Number) s.getOrDefault("stars", 1)).intValue() - 1));
            starred = false;
        } else {
            iam.skillStars.add(code);
            s.put("stars", ((Number) s.getOrDefault("stars", 0)).intValue() + 1);
            starred = true;
        }
        return ResponseEntity.ok(Map.of("starred", starred, "stars", s.get("stars"), "message", starred ? "已收藏该 Skill" : "已取消收藏"));
    }

    @GetMapping("/api/v1/skill-installs")
    public Map<String, Object> listInstalls() {
        return Map.of("items", iam.skillInstalls);
    }

    @DeleteMapping("/api/v1/skill-installs/{code}")
    public Map<String, Object> uninstallSkill(@PathVariable String code) {
        iam.skillInstalls.removeIf(i -> code.equals(i.get("skillCode")));
        return Map.of("message", "已卸载该 Skill");
    }

    @GetMapping(value = "/skills/install.sh", produces = MediaType.TEXT_PLAIN_VALUE)
    public String installScript() {
        return "#!/usr/bin/env bash\necho 'Enterprise Connector Platform Skill Installer (Spring Boot 3)'\necho 'Installing skill: '$1\n";
    }

    @GetMapping("/api/v1/console/skills")
    public Map<String, Object> consoleSkills() {
        return Map.of("items", iam.skills.stream().map(this::enrich).toList());
    }

    @PostMapping("/api/v1/console/skills")
    public ResponseEntity<?> createSkill(@RequestBody Map<String, Object> body) {
        String code = "SK" + (100000 + iam.skills.size() + 1);
        Map<String, Object> sk = new LinkedHashMap<>();
        sk.put("skillCode", code);
        sk.put("slug", body.getOrDefault("slug", "@corp/custom-skill-" + (iam.skills.size() + 1)));
        sk.put("nameCn", body.getOrDefault("nameCn", "新发布企业 Skill"));
        sk.put("orgName", "信息技术中心 · 能力运营");
        sk.put("categoryId", body.getOrDefault("categoryId", "dev"));
        sk.put("categoryName", "研发与工程规范");
        sk.put("version", body.getOrDefault("version", "v1.0.0"));
        sk.put("official", false);
        sk.put("featured", false);
        sk.put("status", "PUBLISHED");
        sk.put("marketStatus", "LISTED");
        sk.put("installs", 1);
        sk.put("stars", 0);
        sk.put("iconText", "技");
        sk.put("iconBg", "#EDE9FE");
        sk.put("iconColor", "#6D28D9");
        sk.put("summary", body.getOrDefault("summary", "企业标准 SKILL.md 技能包"));
        sk.put("compatibleAgents", List.of("Cursor", "Claude Code", "Antigravity"));
        sk.put("boundMcps", body.getOrDefault("boundMcps", List.of()));
        sk.put("files", List.of(Map.of("path", "SKILL.md", "content", body.getOrDefault("skillMd", "---\nname: custom-skill\n---\n# 技能说明"))));
        sk.put("updatedAt", LocalDate.now().toString());
        iam.skills.add(0, sk);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("skill", enrich(sk), "message", "Skill " + code + " 已创建并上架至 Skill 广场"));
    }

    @PostMapping("/api/v1/console/skills/{code}/{action}")
    public ResponseEntity<?> skillAction(@PathVariable String code, @PathVariable String action) {
        Map<String, Object> s = iam.skills.stream().filter(x -> code.equals(x.get("skillCode"))).findFirst().orElse(null);
        if (s == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "Skill 不存在"));
        if ("list".equals(action)) s.put("marketStatus", "LISTED");
        else if ("unlist".equals(action)) s.put("marketStatus", "UNLISTED");
        else if ("toggle-featured".equals(action)) s.put("featured", !Boolean.TRUE.equals(s.get("featured")));
        return ResponseEntity.ok(Map.of("skill", enrich(s), "message", "Skill 状态已更新"));
    }
}
