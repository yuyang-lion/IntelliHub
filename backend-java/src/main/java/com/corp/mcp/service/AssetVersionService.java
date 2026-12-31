package com.corp.mcp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.corp.mcp.entity.*;
import com.corp.mcp.mapper.*;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class AssetVersionService {
    private static final DateTimeFormatter DT_MIN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final AssetVersionMapper versionMapper;
    private final McpServiceMapper mcpMapper;
    private final SkillAssetMapper skillMapper;
    private final McpOrderMapper orderMapper;
    private final BpmnWorkflowEngine workflowEngine;
    private final SysAuditLogService auditLog;
    private final ObjectMapper objectMapper;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private CliAssetMapper cliMapper;

    public void setCliMapper(CliAssetMapper cliMapper) {
        this.cliMapper = cliMapper;
    }

    public AssetVersionService(AssetVersionMapper versionMapper,
                               McpServiceMapper mcpMapper,
                               SkillAssetMapper skillMapper,
                               McpOrderMapper orderMapper,
                               BpmnWorkflowEngine workflowEngine,
                               SysAuditLogService auditLog,
                               ObjectMapper objectMapper) {
        this.versionMapper = versionMapper;
        this.mcpMapper = mcpMapper;
        this.skillMapper = skillMapper;
        this.orderMapper = orderMapper;
        this.workflowEngine = workflowEngine;
        this.auditLog = auditLog;
        this.objectMapper = objectMapper;
    }

    public String normalizeType(String raw) {
        if ("SKILL".equalsIgnoreCase(raw)) return "SKILL";
        if ("CLI".equalsIgnoreCase(raw)) return "CLI";
        return "MCP";
    }

    public void markInitialCliPublished(CliAsset cli, String actorName) {
        if (cli == null) return;
        ensureSeededForAsset("CLI", cli.getCliCode());
        AssetVersion v = findByCodeAndVer("CLI", cli.getCliCode(), nonBlank(cli.getVersion(), "v1.0.0"));
        if (v != null && !"PUBLISHED".equals(v.getStatus())) {
            String now = LocalDateTime.now().format(DT_MIN);
            v.setStatus("PUBLISHED");
            v.setPublishedAt(now);
            v.setUpdatedAt(now);
            v.setUpdatedBy(actorName);
            versionMapper.updateById(v);
        }
        syncMainVersionPointers("CLI", cli.getCliCode());
    }

    public void ensureSeededForAsset(String assetType, String assetCode) {
        String type = normalizeType(assetType);
        long cnt = versionMapper.selectCount(new LambdaQueryWrapper<AssetVersion>()
                .eq(AssetVersion::getAssetType, type)
                .eq(AssetVersion::getAssetCode, assetCode));
        if (cnt > 0) return;

        if ("MCP".equals(type)) {
            McpService m = mcpMapper.selectById(assetCode);
            if (m == null) return;
            String ver = (m.getVersion() != null && !m.getVersion().isBlank()) ? m.getVersion() : "v1.0.0";
            String st = "PUBLISHED".equals(m.getStatus()) ? "PUBLISHED"
                    : ("PUBLISHING".equals(m.getStatus()) ? "PUBLISHING" : "DRAFT");
            AssetVersion av = new AssetVersion();
            av.setId("VER" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase());
            av.setAssetType("MCP");
            av.setAssetCode(assetCode);
            av.setVersion(ver);
            av.setStatus(st);
            av.setChangelog("初始版本发布");
            av.setSnapshotJson(toJson(buildMcpSnapshot(m)));
            av.setCreatedBy(nonBlank(m.getCreatedBy(), "李娜"));
            av.setUpdatedBy(nonBlank(m.getUpdatedBy(), "张伟"));
            av.setCreatedAt(nonBlank(m.getCreatedAt(), LocalDateTime.now().format(DT_MIN)));
            av.setUpdatedAt(nonBlank(m.getUpdatedAt(), LocalDateTime.now().format(DT_MIN)));
            av.setPublishedAt("PUBLISHED".equals(st) ? nonBlank(m.getPublishedAt(), av.getUpdatedAt()) : "");
            av.setOfflineAt("");
            versionMapper.insert(av);
            syncMainVersionPointers("MCP", assetCode);
        } else if ("SKILL".equals(type)) {
            SkillAsset s = skillMapper.selectById(assetCode);
            if (s == null) return;
            String curVer = nonBlank(s.getVersion(), "v1.0.0");
            String curSt = "PUBLISHED".equals(s.getStatus()) ? "PUBLISHED"
                    : ("PUBLISHING".equals(s.getStatus()) ? "PUBLISHING" : "DRAFT");
            List<Map<String, Object>> hist = fromJsonMapList(s.getVersionsJson());
            Set<String> inserted = new HashSet<>();
            for (int i = 0; i < hist.size(); i++) {
                Map<String, Object> h = hist.get(i);
                String v = nonBlank(String.valueOf(h.getOrDefault("version", "")), "");
                if (v.isBlank() || !inserted.add(v)) continue;
                boolean isCur = v.equals(curVer) || (i == 0 && !hist.stream().anyMatch(x -> curVer.equals(x.get("version"))));
                AssetVersion av = new AssetVersion();
                av.setId("VER" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase());
                av.setAssetType("SKILL");
                av.setAssetCode(assetCode);
                av.setVersion(v);
                av.setStatus(isCur ? curSt : "OFFLINE");
                av.setChangelog(String.valueOf(h.getOrDefault("notes", "历史版本")));
                av.setSnapshotJson(toJson(buildSkillSnapshot(s)));
                av.setCreatedBy(nonBlank(s.getCreatedBy(), nonBlank(s.getAuthor(), "李娜")));
                av.setUpdatedBy(nonBlank(s.getUpdatedBy(), nonBlank(s.getAuthor(), "张伟")));
                String d = nonBlank(String.valueOf(h.getOrDefault("date", "")), nonBlank(s.getCreatedAt(), LocalDate.now().toString()));
                av.setCreatedAt(d);
                av.setUpdatedAt(d);
                av.setPublishedAt(isCur && "PUBLISHED".equals(curSt) ? nonBlank(s.getPublishedAt(), d) : d);
                av.setOfflineAt(isCur ? "" : nonBlank(s.getPublishedAt(), d));
                versionMapper.insert(av);
            }
            if (!inserted.contains(curVer)) {
                AssetVersion av = new AssetVersion();
                av.setId("VER" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase());
                av.setAssetType("SKILL");
                av.setAssetCode(assetCode);
                av.setVersion(curVer);
                av.setStatus(curSt);
                av.setChangelog("初始版本");
                av.setSnapshotJson(toJson(buildSkillSnapshot(s)));
                av.setCreatedBy(nonBlank(s.getCreatedBy(), nonBlank(s.getAuthor(), "李娜")));
                av.setUpdatedBy(nonBlank(s.getUpdatedBy(), nonBlank(s.getAuthor(), "张伟")));
                av.setCreatedAt(nonBlank(s.getCreatedAt(), LocalDateTime.now().format(DT_MIN)));
                av.setUpdatedAt(nonBlank(s.getUpdatedAt(), LocalDateTime.now().format(DT_MIN)));
                av.setPublishedAt("PUBLISHED".equals(curSt) ? nonBlank(s.getPublishedAt(), av.getUpdatedAt()) : "");
                av.setOfflineAt("");
                versionMapper.insert(av);
            }
            syncMainVersionPointers("SKILL", assetCode);
        } else if ("CLI".equals(type) && cliMapper != null) {
            CliAsset c = cliMapper.selectById(assetCode);
            if (c == null) return;
            String ver = nonBlank(c.getVersion(), "v1.0.0");
            String st = "PUBLISHED".equals(c.getStatus()) ? "PUBLISHED"
                    : ("PUBLISHING".equals(c.getStatus()) ? "PUBLISHING" : "DRAFT");
            AssetVersion av = new AssetVersion();
            av.setId("VER" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase());
            av.setAssetType("CLI");
            av.setAssetCode(assetCode);
            av.setVersion(ver);
            av.setStatus(st);
            av.setChangelog("初始版本发布");
            av.setSnapshotJson(toJson(buildCliSnapshot(c)));
            av.setCreatedBy(nonBlank(c.getCreatedBy(), "李娜"));
            av.setUpdatedBy(nonBlank(c.getUpdatedBy(), "张伟"));
            av.setCreatedAt(nonBlank(c.getCreatedAt(), LocalDateTime.now().format(DT_MIN)));
            av.setUpdatedAt(nonBlank(c.getUpdatedAt(), LocalDateTime.now().format(DT_MIN)));
            av.setPublishedAt("PUBLISHED".equals(st) ? nonBlank(c.getPublishedAt(), av.getUpdatedAt()) : "");
            av.setOfflineAt("");
            versionMapper.insert(av);
            syncMainVersionPointers("CLI", assetCode);
        }
    }

    public Map<String, Object> getVersionSummary(String assetType, String assetCode) {
        String type = normalizeType(assetType);
        ensureSeededForAsset(type, assetCode);
        List<AssetVersion> list = listEntities(type, assetCode);
        String activeVer = "";
        String draftVer = "";
        String draftStatus = "";
        int historyCount = 0;
        for (AssetVersion v : list) {
            if ("PUBLISHED".equals(v.getStatus())) activeVer = v.getVersion();
            else if ("DRAFT".equals(v.getStatus()) || "PUBLISHING".equals(v.getStatus())) {
                draftVer = v.getVersion();
                draftStatus = v.getStatus();
            } else if ("OFFLINE".equals(v.getStatus())) {
                historyCount++;
            }
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("activeVersion", activeVer);
        m.put("draftVersion", draftVer);
        m.put("draftStatus", draftStatus);
        m.put("historyCount", historyCount);
        m.put("totalVersions", list.size());
        return m;
    }

    public Map<String, Object> getWorkbenchData(String assetType, String assetCode) {
        String type = normalizeType(assetType);
        ensureSeededForAsset(type, assetCode);
        List<AssetVersion> list = listEntities(type, assetCode);
        Map<String, Object> asset = new LinkedHashMap<>();
        if ("MCP".equals(type)) {
            McpService m = mcpMapper.selectById(assetCode);
            if (m == null) return null;
            asset.put("assetType", "MCP");
            asset.put("assetCode", m.getMcpCode());
            asset.put("nameCn", m.getNameCn());
            asset.put("nameEn", m.getNameEn());
            asset.put("invokeMode", m.getInvokeMode());
            asset.put("gatewayRoute", "/mcp/v1/" + m.getMcpCode());
            asset.put("marketStatus", m.getMarketStatus());
            asset.put("status", m.getStatus());
        } else if ("SKILL".equals(type)) {
            SkillAsset s = skillMapper.selectById(assetCode);
            if (s == null) return null;
            asset.put("assetType", "SKILL");
            asset.put("assetCode", s.getSkillCode());
            asset.put("nameCn", s.getNameCn());
            asset.put("nameEn", s.getSlug());
            asset.put("invokeMode", "SKILL.md");
            asset.put("gatewayRoute", "/api/v1/market/skills/" + s.getSkillCode());
            asset.put("marketStatus", s.getMarketStatus());
            asset.put("status", s.getStatus());
        } else if ("CLI".equals(type) && cliMapper != null) {
            CliAsset c = cliMapper.selectById(assetCode);
            if (c == null) return null;
            asset.put("assetType", "CLI");
            asset.put("assetCode", c.getCliCode());
            asset.put("nameCn", c.getNameCn());
            asset.put("nameEn", c.getCommandName());
            asset.put("commandName", c.getCommandName());
            asset.put("invokeMode", c.getExecMode());
            asset.put("gatewayRoute", "/api/v1/cli/updates/check?cmd=" + c.getCommandName());
            asset.put("marketStatus", c.getMarketStatus());
            asset.put("status", c.getStatus());
            asset.put("minSupportedVersion", nonBlank(c.getMinSupportedVersion(), ""));
            asset.put("upgradePolicy", nonBlank(c.getUpgradePolicy(), "RECOMMENDED"));
            asset.put("recalledVersions", fromJsonStringList(c.getRecalledVersionsJson()));
        } else {
            return null;
        }
        Map<String, Object> summary = getVersionSummary(type, assetCode);
        asset.putAll(summary);
        int publishedCnt = 0, inProgressCnt = 0, offlineCnt = 0;
        List<Map<String, Object>> versions = new ArrayList<>();
        for (AssetVersion v : list) {
            if ("PUBLISHED".equals(v.getStatus())) publishedCnt++;
            else if ("DRAFT".equals(v.getStatus()) || "PUBLISHING".equals(v.getStatus())) inProgressCnt++;
            else if ("OFFLINE".equals(v.getStatus())) offlineCnt++;
            versions.add(toMap(v));
        }
        return Map.of(
                "asset", asset,
                "versions", versions,
                "counts", Map.of(
                        "all", list.size(),
                        "published", publishedCnt,
                        "inProgress", inProgressCnt,
                        "offline", offlineCnt
                )
        );
    }

    public Map<String, Object> createDraftVersion(String assetType, String assetCode, String version,
                                                  String changelog, String actorName) {
        String type = normalizeType(assetType);
        ensureSeededForAsset(type, assetCode);
        List<AssetVersion> existing = listEntities(type, assetCode);
        for (AssetVersion v : existing) {
            if ("DRAFT".equals(v.getStatus()) || "PUBLISHING".equals(v.getStatus())) {
                throw new IllegalStateException("该能力已有在研版本 " + v.getVersion() + "（" + v.getStatus() + "），请先完成发布或删除草稿后再创建新版本");
            }
        }
        AssetVersion base = existing.stream().filter(v -> "PUBLISHED".equals(v.getStatus())).findFirst()
                .orElse(existing.isEmpty() ? null : existing.get(0));
        String targetVer = (version != null && !version.isBlank()) ? version.trim() : suggestNextVersion(base != null ? base.getVersion() : "v1.0.0");
        if (!targetVer.matches("^v?\\d+\\.\\d+\\.\\d+$")) {
            throw new IllegalArgumentException("版本号须符合语义化版本规范（如 v1.5.0）");
        }
        if (!targetVer.startsWith("v")) targetVer = "v" + targetVer;
        final String finalVer = targetVer;
        if (existing.stream().anyMatch(v -> finalVer.equals(v.getVersion()))) {
            throw new IllegalStateException("版本号 " + finalVer + " 已存在，请使用新的版本号");
        }

        String snapshotJson;
        if (base != null && base.getSnapshotJson() != null && !base.getSnapshotJson().isBlank()) {
            snapshotJson = base.getSnapshotJson();
        } else if ("MCP".equals(type)) {
            McpService m = mcpMapper.selectById(assetCode);
            if (m == null) throw new NoSuchElementException("MCP 服务不存在");
            snapshotJson = toJson(buildMcpSnapshot(m));
        } else if ("SKILL".equals(type)) {
            SkillAsset s = skillMapper.selectById(assetCode);
            if (s == null) throw new NoSuchElementException("Skill 不存在");
            snapshotJson = toJson(buildSkillSnapshot(s));
        } else if ("CLI".equals(type) && cliMapper != null) {
            CliAsset c = cliMapper.selectById(assetCode);
            if (c == null) throw new NoSuchElementException("CLI 工具不存在");
            snapshotJson = toJson(buildCliSnapshot(c));
        } else {
            throw new NoSuchElementException("资产不存在");
        }

        String now = LocalDateTime.now().format(DT_MIN);
        AssetVersion draft = new AssetVersion();
        draft.setId("VER" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase());
        draft.setAssetType(type);
        draft.setAssetCode(assetCode);
        draft.setVersion(finalVer);
        draft.setStatus("DRAFT");
        draft.setChangelog(nonBlank(changelog, "基于 " + (base != null ? base.getVersion() : "v1.0.0") + " 迭代新版本"));
        draft.setSnapshotJson(snapshotJson);
        draft.setOrderNo("");
        draft.setCreatedBy(actorName);
        draft.setUpdatedBy(actorName);
        draft.setCreatedAt(now);
        draft.setUpdatedAt(now);
        draft.setPublishedAt("");
        draft.setOfflineAt("");
        versionMapper.insert(draft);
        syncMainVersionPointers(type, assetCode);
        return toMap(draft);
    }

    public Map<String, Object> updateDraftVersion(String assetType, String assetCode, String ver,
                                                  Map<String, Object> body, String actorName) {
        String type = normalizeType(assetType);
        AssetVersion v = findByCodeAndVer(type, assetCode, ver);
        if (v == null) throw new NoSuchElementException("版本不存在");
        if (!"DRAFT".equals(v.getStatus())) {
            throw new IllegalStateException("仅设计中（DRAFT）状态的版本允许编辑");
        }
        if (body.get("changelog") != null) {
            v.setChangelog(String.valueOf(body.get("changelog")));
        }
        Map<String, Object> snap = new LinkedHashMap<>(fromJsonMap(v.getSnapshotJson()));
        if (body.get("snapshot") instanceof Map<?, ?> patch) {
            for (Map.Entry<?, ?> e : patch.entrySet()) {
                snap.put(String.valueOf(e.getKey()), e.getValue());
            }
        }
        for (String key : List.of("summary", "endpoint", "timeoutMs", "maxQps", "tools", "artifact", "skillMd", "triggerDesc", "boundMcps",
                "execMode", "installType", "minSupportedVersion", "upgradePolicy", "installMatrix", "sha256")) {
            if (body.containsKey(key)) snap.put(key, body.get(key));
        }
        v.setSnapshotJson(toJson(snap));
        v.setUpdatedAt(LocalDateTime.now().format(DT_MIN));
        v.setUpdatedBy(actorName);
        versionMapper.updateById(v);
        return toMap(v);
    }

    public void deleteDraftVersion(String assetType, String assetCode, String ver) {
        String type = normalizeType(assetType);
        AssetVersion v = findByCodeAndVer(type, assetCode, ver);
        if (v == null) throw new NoSuchElementException("版本不存在");
        if (!"DRAFT".equals(v.getStatus())) {
            throw new IllegalStateException("仅设计中（DRAFT）草稿允许删除");
        }
        versionMapper.deleteById(v.getId());
        syncMainVersionPointers(type, assetCode);
    }

    public Map<String, Object> submitDraftForApproval(String assetType, String assetCode, String ver,
                                                      String actorId, String actorName) {
        String type = normalizeType(assetType);
        AssetVersion v = findByCodeAndVer(type, assetCode, ver);
        if (v == null) throw new NoSuchElementException("版本不存在");
        if (!"DRAFT".equals(v.getStatus())) {
            throw new IllegalStateException("仅设计中（DRAFT）版本可提交 BPMN 审批");
        }

        String now = LocalDateTime.now().format(DT_MIN);
        McpOrder order = new McpOrder();
        if ("MCP".equals(type)) {
            McpService m = mcpMapper.selectById(assetCode);
            if (m == null) throw new NoSuchElementException("MCP 服务不存在");
            order.setOrderNo("MVB" + System.currentTimeMillis() % 100000000);
            order.setOrderType("MCP_VERSION_PUBLISH");
            order.setTitle("MCP 新版本发布审批 · " + m.getNameCn() + " (" + v.getVersion() + ")");
            order.setMcpCode(assetCode);
            order.setAppCode(m.getAppCode());
            order.setOrgCode(m.getAppCode() != null && m.getAppCode().length() >= 5 ? m.getAppCode().substring(0, 5) : "00601");
            order.setApplicantId(actorId);
            order.setApplicantName(actorName);
            order.setStatus("PENDING");
            order.setReason("VERSION:" + v.getVersion() + " | " + nonBlank(v.getChangelog(), "版本迭代发布"));
            order.setCreatedAt(now);
            orderMapper.insert(order);
            workflowEngine.startWorkflowForOrder(m, order, actorId, actorName);
        } else if ("SKILL".equals(type)) {
            SkillAsset s = skillMapper.selectById(assetCode);
            if (s == null) throw new NoSuchElementException("Skill 不存在");
            order.setOrderNo("SVB" + System.currentTimeMillis() % 100000000);
            order.setOrderType("SKILL_VERSION_PUBLISH");
            order.setTitle("Skill 新版本发布审批 · " + s.getNameCn() + " (" + v.getVersion() + ")");
            order.setMcpCode(assetCode);
            order.setOrgCode("00601");
            order.setApplicantId(actorId);
            order.setApplicantName(actorName);
            order.setStatus("PENDING");
            order.setReason("VERSION:" + v.getVersion() + " | " + nonBlank(v.getChangelog(), "版本迭代发布"));
            order.setCreatedAt(now);
            orderMapper.insert(order);
            workflowEngine.startSkillWorkflowForOrder(s, order, actorId, actorName);
        } else if ("CLI".equals(type) && cliMapper != null) {
            CliAsset c = cliMapper.selectById(assetCode);
            if (c == null) throw new NoSuchElementException("CLI 工具不存在");
            order.setOrderNo("CVB" + System.currentTimeMillis() % 100000000);
            order.setOrderType("CLI_VERSION_PUBLISH");
            order.setTitle("CLI 新版本发布审批 · " + c.getNameCn() + " (" + c.getCommandName() + " " + v.getVersion() + ")");
            order.setMcpCode(assetCode);
            order.setOrgCode("00601");
            order.setApplicantId(actorId);
            order.setApplicantName(actorName);
            order.setStatus("PENDING");
            order.setReason("VERSION:" + v.getVersion() + " | " + nonBlank(v.getChangelog(), "CLI 版本升级发布"));
            order.setCreatedAt(now);
            orderMapper.insert(order);
            workflowEngine.startCliWorkflowForOrder(c, order, actorId, actorName);
        } else {
            throw new NoSuchElementException("资产不存在");
        }

        v.setStatus("PUBLISHING");
        v.setOrderNo(order.getOrderNo());
        v.setUpdatedAt(now);
        v.setUpdatedBy(actorName);
        versionMapper.updateById(v);
        syncMainVersionPointers(type, assetCode);
        return Map.of("version", toMap(v), "order", order, "message", "版本 " + v.getVersion() + " 已提交 BPMN 2.0 审批（工单 " + order.getOrderNo() + "），审批期间线上版本不受影响");
    }

    /**
     * 审批通过后的原子切换：新版本 PUBLISHED，原运行版本自动 OFFLINE，主表同步新快照。
     */
    public void activateVersionByOrder(McpOrder order, String actorName) {
        if (order == null) return;
        String type = "SKILL_VERSION_PUBLISH".equals(order.getOrderType()) ? "SKILL"
                : ("CLI_VERSION_PUBLISH".equals(order.getOrderType()) ? "CLI" : "MCP");
        AssetVersion target = versionMapper.selectOne(new LambdaQueryWrapper<AssetVersion>()
                .eq(AssetVersion::getOrderNo, order.getOrderNo()));
        if (target == null) return;
        atomicSwitchToVersion(type, target.getAssetCode(), target, actorName, false);
    }

    public void rejectVersionByOrder(McpOrder order, String actorName) {
        if (order == null) return;
        AssetVersion target = versionMapper.selectOne(new LambdaQueryWrapper<AssetVersion>()
                .eq(AssetVersion::getOrderNo, order.getOrderNo()));
        if (target == null) return;
        target.setStatus("DRAFT");
        target.setUpdatedAt(LocalDateTime.now().format(DT_MIN));
        target.setUpdatedBy(actorName);
        versionMapper.updateById(target);
        syncMainVersionPointers(target.getAssetType(), target.getAssetCode());
    }

    /**
     * 方案 1：直接回切历史 OFFLINE 版本为 PUBLISHED，原线上版本自动置为 OFFLINE。
     */
    public Map<String, Object> rollbackToVersion(String assetType, String assetCode, String ver,
                                                 String actorId, String actorName) {
        String type = normalizeType(assetType);
        ensureSeededForAsset(type, assetCode);
        AssetVersion target = findByCodeAndVer(type, assetCode, ver);
        if (target == null) throw new NoSuchElementException("历史版本不存在");
        if (!"OFFLINE".equals(target.getStatus())) {
            throw new IllegalStateException("仅已下线（OFFLINE）的历史版本支持直接回切");
        }
        String prevVer = atomicSwitchToVersion(type, assetCode, target, actorName, true);
        if (auditLog != null) {
            auditLog.recordWithOperator("OPERATION", type, "ASSET_VERSION_ROLLBACK",
                    actorId, actorName, actorId, type, assetCode, assetCode,
                    "版本直接回切：" + prevVer + " → " + target.getVersion(),
                    Map.of("activeVersion", prevVer), Map.of("activeVersion", target.getVersion()),
                    "HIGH", "SUCCESS", "");
        }
        return Map.of(
                "version", toMap(target),
                "previousVersion", prevVer,
                "message", "已直接回切至历史版本 " + target.getVersion() + "（原运行版本 " + prevVer + " 已自动下线归档）"
        );
    }

    public Map<String, Object> diffVersions(String assetType, String assetCode, String fromVer, String toVer) {
        String type = normalizeType(assetType);
        ensureSeededForAsset(type, assetCode);
        List<AssetVersion> all = listEntities(type, assetCode);
        AssetVersion from = (fromVer != null && !fromVer.isBlank())
                ? findByCodeAndVer(type, assetCode, fromVer)
                : all.stream().filter(v -> "PUBLISHED".equals(v.getStatus())).findFirst().orElse(null);
        AssetVersion to = (toVer != null && !toVer.isBlank())
                ? findByCodeAndVer(type, assetCode, toVer)
                : all.stream().filter(v -> "DRAFT".equals(v.getStatus()) || "PUBLISHING".equals(v.getStatus())).findFirst().orElse(null);
        if (from == null || to == null) {
            return Map.of("fromVersion", from != null ? from.getVersion() : "", "toVersion", to != null ? to.getVersion() : "", "items", List.of(), "hasNewHighRiskTool", false);
        }

        Map<String, Object> sFrom = fromJsonMap(from.getSnapshotJson());
        Map<String, Object> sTo = fromJsonMap(to.getSnapshotJson());
        List<Map<String, Object>> items = new ArrayList<>();
        boolean hasNewHighRisk = false;

        if ("MCP".equals(type)) {
            if (!Objects.equals(sFrom.get("endpoint"), sTo.get("endpoint"))) {
                items.add(Map.of("kind", "CONFIG", "change", "MODIFIED", "field", "endpoint",
                        "before", String.valueOf(sFrom.getOrDefault("endpoint", "")),
                        "after", String.valueOf(sTo.getOrDefault("endpoint", ""))));
            }
            if (!Objects.equals(sFrom.get("summary"), sTo.get("summary"))) {
                items.add(Map.of("kind", "CONFIG", "change", "MODIFIED", "field", "summary",
                        "before", String.valueOf(sFrom.getOrDefault("summary", "")),
                        "after", String.valueOf(sTo.getOrDefault("summary", ""))));
            }
            Map<String, Map<String, Object>> mFrom = indexTools(sFrom.get("tools"));
            Map<String, Map<String, Object>> mTo = indexTools(sTo.get("tools"));
            for (var e : mTo.entrySet()) {
                String tName = e.getKey();
                Map<String, Object> tObj = e.getValue();
                String risk = String.valueOf(tObj.getOrDefault("riskLevel", "READ_ONLY"));
                if (!mFrom.containsKey(tName)) {
                    boolean hr = "HIGH_RISK".equals(risk);
                    if (hr) hasNewHighRisk = true;
                    items.add(Map.of("kind", "TOOL", "change", "ADDED", "toolName", tName,
                            "toolCnName", String.valueOf(tObj.getOrDefault("toolCnName", tName)),
                            "riskLevel", risk, "requireReAuth", hr,
                            "desc", String.valueOf(tObj.getOrDefault("desc", ""))));
                } else if (!toJson(mFrom.get(tName)).equals(toJson(tObj))) {
                    items.add(Map.of("kind", "TOOL", "change", "MODIFIED", "toolName", tName,
                            "toolCnName", String.valueOf(tObj.getOrDefault("toolCnName", tName)),
                            "riskLevel", risk, "requireReAuth", false,
                            "desc", String.valueOf(tObj.getOrDefault("desc", ""))));
                } else {
                    items.add(Map.of("kind", "TOOL", "change", "UNCHANGED", "toolName", tName,
                            "toolCnName", String.valueOf(tObj.getOrDefault("toolCnName", tName)),
                            "riskLevel", risk, "requireReAuth", false,
                            "desc", String.valueOf(tObj.getOrDefault("desc", ""))));
                }
            }
            for (var e : mFrom.entrySet()) {
                if (!mTo.containsKey(e.getKey())) {
                    Map<String, Object> tObj = e.getValue();
                    items.add(Map.of("kind", "TOOL", "change", "REMOVED", "toolName", e.getKey(),
                            "toolCnName", String.valueOf(tObj.getOrDefault("toolCnName", e.getKey())),
                            "riskLevel", String.valueOf(tObj.getOrDefault("riskLevel", "READ_ONLY")),
                            "requireReAuth", false,
                            "desc", String.valueOf(tObj.getOrDefault("desc", ""))));
                }
            }
        } else if ("SKILL".equals(type)) {
            if (!Objects.equals(sFrom.get("summary"), sTo.get("summary"))) {
                items.add(Map.of("kind", "SKILL", "change", "MODIFIED", "field", "summary",
                        "before", String.valueOf(sFrom.getOrDefault("summary", "")),
                        "after", String.valueOf(sTo.getOrDefault("summary", ""))));
            }
            String mdFrom = String.valueOf(sFrom.getOrDefault("skillMd", ""));
            String mdTo = String.valueOf(sTo.getOrDefault("skillMd", ""));
            items.add(Map.of("kind", "SKILL_MD", "change", mdFrom.equals(mdTo) ? "UNCHANGED" : "MODIFIED",
                    "field", "SKILL.md", "before", mdFrom, "after", mdTo));
        } else if ("CLI".equals(type)) {
            for (String f : List.of("summary", "execMode", "installType", "minSupportedVersion", "upgradePolicy", "sha256")) {
                String b = String.valueOf(sFrom.getOrDefault(f, ""));
                String a = String.valueOf(sTo.getOrDefault(f, ""));
                if (!b.equals(a)) {
                    items.add(Map.of("kind", "CLI", "change", "MODIFIED", "field", f, "before", b, "after", a));
                }
            }
        }

        return Map.of(
                "fromVersion", from.getVersion(),
                "toVersion", to.getVersion(),
                "hasNewHighRiskTool", hasNewHighRisk,
                "items", items
        );
    }

    private String atomicSwitchToVersion(String type, String assetCode, AssetVersion target, String actorName, boolean isRollback) {
        String now = LocalDateTime.now().format(DT_MIN);
        String prevVer = "";
        List<AssetVersion> all = listEntities(type, assetCode);
        for (AssetVersion v : all) {
            if ("PUBLISHED".equals(v.getStatus()) && !v.getId().equals(target.getId())) {
                prevVer = v.getVersion();
                v.setStatus("OFFLINE");
                v.setOfflineAt(now);
                v.setUpdatedAt(now);
                v.setUpdatedBy(actorName);
                versionMapper.updateById(v);
            }
        }
        target.setStatus("PUBLISHED");
        target.setPublishedAt(now);
        target.setOfflineAt("");
        target.setUpdatedAt(now);
        target.setUpdatedBy(actorName);
        versionMapper.updateById(target);

        Map<String, Object> snap = fromJsonMap(target.getSnapshotJson());
        if ("MCP".equals(type)) {
            McpService m = mcpMapper.selectById(assetCode);
            if (m != null) {
                m.setVersion(target.getVersion());
                m.setActiveVersion(target.getVersion());
                if (snap.get("summary") != null) m.setSummary(String.valueOf(snap.get("summary")));
                if (snap.get("endpoint") != null) m.setEndpoint(String.valueOf(snap.get("endpoint")));
                if (snap.get("timeoutMs") != null) m.setTimeoutMs(Integer.parseInt(String.valueOf(snap.get("timeoutMs"))));
                if (snap.get("maxQps") != null) m.setMaxQps(Integer.parseInt(String.valueOf(snap.get("maxQps"))));
                if (snap.get("tools") != null) m.setToolsJson(toJson(snap.get("tools")));
                if (snap.get("artifact") != null) m.setArtifactJson(toJson(snap.get("artifact")));
                m.setStatus("PUBLISHED");
                m.setMarketStatus("LISTED");
                m.setPublishedAt(now);
                m.setUpdatedAt(now);
                m.setUpdatedBy(actorName);
                mcpMapper.updateById(m);
            }
        } else if ("SKILL".equals(type)) {
            SkillAsset s = skillMapper.selectById(assetCode);
            if (s != null) {
                s.setVersion(target.getVersion());
                s.setActiveVersion(target.getVersion());
                if (snap.get("summary") != null) s.setSummary(String.valueOf(snap.get("summary")));
                if (snap.get("triggerDesc") != null) s.setTriggerDesc(String.valueOf(snap.get("triggerDesc")));
                if (snap.get("boundMcps") != null) s.setBoundMcpsJson(toJson(snap.get("boundMcps")));
                if (snap.get("skillMd") != null) {
                    String md = String.valueOf(snap.get("skillMd"));
                    List<Map<String, Object>> files = new ArrayList<>(fromJsonMapList(s.getFilesJson()));
                    boolean found = false;
                    for (Map<String, Object> f : files) {
                        if ("SKILL.md".equals(f.get("path"))) {
                            f.put("content", md);
                            f.put("size", String.format("%.1f KB", Math.max(0.1, md.getBytes().length / 1024.0)));
                            found = true;
                            break;
                        }
                    }
                    if (!found) files.add(0, Map.of("path", "SKILL.md", "type", "markdown", "size", "1.1 KB", "content", md));
                    s.setFilesJson(toJson(files));
                }
                List<Map<String, Object>> vLogs = new ArrayList<>(fromJsonMapList(s.getVersionsJson()));
                vLogs.removeIf(x -> target.getVersion().equals(x.get("version")));
                vLogs.add(0, Map.of("version", target.getVersion(), "date", LocalDate.now().toString(),
                        "notes", isRollback ? ("直接回切至 " + target.getVersion()) : nonBlank(target.getChangelog(), "版本发布")));
                s.setVersionsJson(toJson(vLogs));
                s.setStatus("PUBLISHED");
                s.setMarketStatus("LISTED");
                s.setPublishedAt(now);
                s.setUpdatedAt(now);
                s.setUpdatedBy(actorName);
                skillMapper.updateById(s);
            }
        } else if ("CLI".equals(type) && cliMapper != null) {
            CliAsset c = cliMapper.selectById(assetCode);
            if (c != null) {
                c.setVersion(target.getVersion());
                c.setActiveVersion(target.getVersion());
                if (snap.get("summary") != null) c.setSummary(String.valueOf(snap.get("summary")));
                if (snap.get("execMode") != null) c.setExecMode(String.valueOf(snap.get("execMode")));
                if (snap.get("installType") != null) c.setInstallType(String.valueOf(snap.get("installType")));
                if (snap.get("minSupportedVersion") != null) c.setMinSupportedVersion(String.valueOf(snap.get("minSupportedVersion")));
                if (snap.get("upgradePolicy") != null) c.setUpgradePolicy(String.valueOf(snap.get("upgradePolicy")));
                if (snap.get("installMatrix") != null) c.setInstallMatrixJson(toJson(snap.get("installMatrix")));
                c.setStatus("PUBLISHED");
                c.setMarketStatus("LISTED");
                c.setPublishedAt(now);
                c.setUpdatedAt(now);
                c.setUpdatedBy(actorName);
                cliMapper.updateById(c);
            }
        }
        syncMainVersionPointers(type, assetCode);
        return prevVer;
    }

    private void syncMainVersionPointers(String type, String assetCode) {
        List<AssetVersion> all = listEntities(type, assetCode);
        String activeVer = "";
        String draftVer = "";
        for (AssetVersion v : all) {
            if ("PUBLISHED".equals(v.getStatus())) activeVer = v.getVersion();
            else if ("DRAFT".equals(v.getStatus()) || "PUBLISHING".equals(v.getStatus())) draftVer = v.getVersion();
        }
        if ("MCP".equals(type)) {
            McpService m = mcpMapper.selectById(assetCode);
            if (m != null) {
                if (!activeVer.isBlank()) { m.setActiveVersion(activeVer); m.setVersion(activeVer); }
                m.setDraftVersion(draftVer);
                mcpMapper.updateById(m);
            }
        } else if ("SKILL".equals(type)) {
            SkillAsset s = skillMapper.selectById(assetCode);
            if (s != null) {
                if (!activeVer.isBlank()) { s.setActiveVersion(activeVer); s.setVersion(activeVer); }
                s.setDraftVersion(draftVer);
                skillMapper.updateById(s);
            }
        } else if ("CLI".equals(type) && cliMapper != null) {
            CliAsset c = cliMapper.selectById(assetCode);
            if (c != null) {
                if (!activeVer.isBlank()) { c.setActiveVersion(activeVer); c.setVersion(activeVer); }
                c.setDraftVersion(draftVer);
                cliMapper.updateById(c);
            }
        }
    }

    private List<AssetVersion> listEntities(String type, String assetCode) {
        List<AssetVersion> list = versionMapper.selectList(new LambdaQueryWrapper<AssetVersion>()
                .eq(AssetVersion::getAssetType, type)
                .eq(AssetVersion::getAssetCode, assetCode));
        list.sort((a, b) -> {
            int ra = statusRank(a.getStatus());
            int rb = statusRank(b.getStatus());
            if (ra != rb) return Integer.compare(ra, rb);
            return nonBlank(b.getUpdatedAt(), "").compareTo(nonBlank(a.getUpdatedAt(), ""));
        });
        return list;
    }

    private int statusRank(String st) {
        if ("DRAFT".equals(st) || "PUBLISHING".equals(st)) return 0;
        if ("PUBLISHED".equals(st)) return 1;
        return 2;
    }

    private AssetVersion findByCodeAndVer(String type, String code, String ver) {
        return versionMapper.selectOne(new LambdaQueryWrapper<AssetVersion>()
                .eq(AssetVersion::getAssetType, type)
                .eq(AssetVersion::getAssetCode, code)
                .eq(AssetVersion::getVersion, ver));
    }

    private Map<String, Object> buildMcpSnapshot(McpService m) {
        Map<String, Object> snap = new LinkedHashMap<>();
        snap.put("summary", nonBlank(m.getSummary(), ""));
        snap.put("invokeMode", nonBlank(m.getInvokeMode(), "REMOTE"));
        snap.put("endpoint", nonBlank(m.getEndpoint(), ""));
        snap.put("timeoutMs", m.getTimeoutMs() != null ? m.getTimeoutMs() : 15000);
        snap.put("maxQps", m.getMaxQps() != null ? m.getMaxQps() : 300);
        snap.put("tools", fromJsonMapList(m.getToolsJson()));
        if (m.getArtifactJson() != null && !m.getArtifactJson().isBlank()) {
            snap.put("artifact", fromJsonMap(m.getArtifactJson()));
        }
        return snap;
    }

    private Map<String, Object> buildSkillSnapshot(SkillAsset s) {
        Map<String, Object> snap = new LinkedHashMap<>();
        snap.put("summary", nonBlank(s.getSummary(), ""));
        snap.put("triggerDesc", nonBlank(s.getTriggerDesc(), ""));
        snap.put("boundMcps", fromJsonStringList(s.getBoundMcpsJson()));
        String md = "";
        for (Map<String, Object> f : fromJsonMapList(s.getFilesJson())) {
            if ("SKILL.md".equals(f.get("path"))) {
                md = String.valueOf(f.getOrDefault("content", ""));
                break;
            }
        }
        snap.put("skillMd", md);
        return snap;
    }

    private Map<String, Object> buildCliSnapshot(CliAsset c) {
        Map<String, Object> snap = new LinkedHashMap<>();
        snap.put("summary", nonBlank(c.getSummary(), ""));
        snap.put("commandName", nonBlank(c.getCommandName(), ""));
        snap.put("execMode", nonBlank(c.getExecMode(), "HYBRID"));
        snap.put("installType", nonBlank(c.getInstallType(), "ARTIFACT"));
        snap.put("minSupportedVersion", nonBlank(c.getMinSupportedVersion(), ""));
        snap.put("upgradePolicy", nonBlank(c.getUpgradePolicy(), "RECOMMENDED"));
        snap.put("installMatrix", fromJsonMap(c.getInstallMatrixJson()));
        Map<String, Object> scan = fromJsonMap(c.getSecurityScanJson());
        snap.put("sha256", String.valueOf(scan.getOrDefault("sha256", "")));
        return snap;
    }

    private Map<String, Object> toMap(AssetVersion v) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", v.getId());
        m.put("assetType", v.getAssetType());
        m.put("assetCode", v.getAssetCode());
        m.put("version", v.getVersion());
        m.put("status", v.getStatus());
        m.put("changelog", nonBlank(v.getChangelog(), ""));
        m.put("snapshot", fromJsonMap(v.getSnapshotJson()));
        m.put("orderNo", nonBlank(v.getOrderNo(), ""));
        m.put("createdBy", nonBlank(v.getCreatedBy(), ""));
        m.put("updatedBy", nonBlank(v.getUpdatedBy(), ""));
        m.put("createdAt", nonBlank(v.getCreatedAt(), ""));
        m.put("updatedAt", nonBlank(v.getUpdatedAt(), ""));
        m.put("publishedAt", nonBlank(v.getPublishedAt(), ""));
        m.put("offlineAt", nonBlank(v.getOfflineAt(), ""));
        return m;
    }

    private String suggestNextVersion(String cur) {
        if (cur != null && cur.matches("^v?\\d+\\.\\d+\\.\\d+$")) {
            String[] p = cur.replaceFirst("^v", "").split("\\.");
            return "v" + p[0] + "." + (Integer.parseInt(p[1]) + 1) + ".0";
        }
        return "v1.1.0";
    }

    @SuppressWarnings("unchecked")
    private Map<String, Map<String, Object>> indexTools(Object raw) {
        Map<String, Map<String, Object>> map = new LinkedHashMap<>();
        if (raw instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Map<?, ?> tm) {
                    String name = String.valueOf(tm.get("toolName"));
                    map.put(name, (Map<String, Object>) tm);
                }
            }
        }
        return map;
    }

    private String nonBlank(String s, String def) {
        return (s != null && !s.isBlank()) ? s : def;
    }

    private String toJson(Object obj) {
        try { return objectMapper.writeValueAsString(obj); } catch (Exception e) { return "{}"; }
    }

    private Map<String, Object> fromJsonMap(String json) {
        if (json == null || json.isBlank()) return Map.of();
        try { return objectMapper.readValue(json, new TypeReference<>() {}); } catch (Exception e) { return Map.of(); }
    }

    private List<Map<String, Object>> fromJsonMapList(String json) {
        if (json == null || json.isBlank()) return List.of();
        try { return objectMapper.readValue(json, new TypeReference<>() {}); } catch (Exception e) { return List.of(); }
    }

    private List<String> fromJsonStringList(String json) {
        if (json == null || json.isBlank()) return List.of();
        try { return objectMapper.readValue(json, new TypeReference<>() {}); } catch (Exception e) { return List.of(); }
    }
}
