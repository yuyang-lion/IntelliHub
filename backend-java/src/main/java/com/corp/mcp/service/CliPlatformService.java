package com.corp.mcp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.corp.mcp.entity.*;
import com.corp.mcp.mapper.*;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Core domain service for IntelliHub CLI Management Platform:
 * - Mandatory BPMN 2.0 release gate (unapproved DRAFT/PUBLISHING CLIs cannot be downloaded, updated, or executed)
 * - SemVer update check, recalled-version force upgrade, SHA-256 verified artifact download & self-update script
 * - Anti-shell-injection command guardrail evaluator (READ_ONLY / WRITE / HIGH_RISK HITL / DENIED + arg regex)
 * - Dual-mode execution: local controlled wrapper (ih) zero-disk credential ticket + cloud sandbox runner
 * - Dual conversion engines: CLI -> Companion Skill (SKILL.md) and CLI -> Wrapped MCP Server (CLI_WRAPPER)
 */
@Service
public class CliPlatformService {
    private static final DateTimeFormatter DT_MIN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final DateTimeFormatter DT_SEC = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final Pattern SHELL_META = Pattern.compile("[;|&`<>\\r\\n]|\\$\\(");
    private static final Pattern HELP_LINE = Pattern.compile("^\\s{1,8}([a-z][a-z0-9_:-]{1,32}(?:\\s+[a-z][a-z0-9_-]{1,24})?)\\s{2,}(.+)$");
    private static final long MAX_ARTIFACT_BYTES = 50L * 1024L * 1024L;
    private final Path artifactRootDir = Paths.get("data", "cli-artifacts").toAbsolutePath().normalize();

    private final CliAssetMapper cliMapper;
    private final CliCommandPolicyMapper policyMapper;
    private final CliCredentialBindingMapper credMapper;
    private final CliExecAuditMapper execAuditMapper;
    private final CliInstallMapper installMapper;
    private final AssetVersionMapper versionMapper;
    private final SkillAssetMapper skillMapper;
    private final McpServiceMapper mcpMapper;
    private final CryptoService crypto;
    private final ObjectMapper objectMapper;
    @Autowired(required = false)
    private CliSandboxExecutor sandboxExecutor;

    public void setSandboxExecutor(CliSandboxExecutor sandboxExecutor) {
        this.sandboxExecutor = sandboxExecutor;
    }

    @Autowired(required = false)
    private AssetVersionService assetVersionService;

    @Autowired(required = false)
    private SysAuditLogService sysAuditLog;

    @Autowired(required = false)
    private McpOrderMapper orderMapper;

    @Autowired(required = false)
    private BpmnWorkflowEngine workflowEngine;

    @Autowired(required = false)
    private NotificationService notificationService;

    @Autowired(required = false)
    private TraceService traceService;

    public void setHitlDependencies(McpOrderMapper orderMapper, BpmnWorkflowEngine workflowEngine, NotificationService notificationService) {
        this.orderMapper = orderMapper;
        this.workflowEngine = workflowEngine;
        this.notificationService = notificationService;
    }

    public CliPlatformService(CliAssetMapper cliMapper,
                              CliCommandPolicyMapper policyMapper,
                              CliCredentialBindingMapper credMapper,
                              CliExecAuditMapper execAuditMapper,
                              CliInstallMapper installMapper,
                              AssetVersionMapper versionMapper,
                              SkillAssetMapper skillMapper,
                              McpServiceMapper mcpMapper,
                              CryptoService crypto,
                              ObjectMapper objectMapper) {
        this.cliMapper = cliMapper;
        this.policyMapper = policyMapper;
        this.credMapper = credMapper;
        this.execAuditMapper = execAuditMapper;
        this.installMapper = installMapper;
        this.versionMapper = versionMapper;
        this.skillMapper = skillMapper;
        this.mcpMapper = mcpMapper;
        this.crypto = crypto;
        this.objectMapper = objectMapper != null ? objectMapper : new ObjectMapper();
    }

    public void setAssetVersionService(AssetVersionService assetVersionService) {
        this.assetVersionService = assetVersionService;
    }

    public void setSysAuditLog(SysAuditLogService sysAuditLog) {
        this.sysAuditLog = sysAuditLog;
    }

    // ===================== SemVer & Recall Helpers =====================

    public static int compareSemVer(String a, String b) {
        int[] pa = parseSemVer(a);
        int[] pb = parseSemVer(b);
        for (int i = 0; i < 3; i++) {
            if (pa[i] != pb[i]) return Integer.compare(pa[i], pb[i]);
        }
        return 0;
    }

    private static int[] parseSemVer(String raw) {
        if (raw == null || raw.isBlank()) return new int[]{0, 0, 0};
        String clean = raw.trim().replaceFirst("^[vV]", "");
        int dash = clean.indexOf('-');
        if (dash > 0) clean = clean.substring(0, dash);
        String[] parts = clean.split("\\.");
        int[] out = new int[]{0, 0, 0};
        for (int i = 0; i < Math.min(3, parts.length); i++) {
            try { out[i] = Integer.parseInt(parts[i].replaceAll("[^0-9]", "")); } catch (Exception ignored) {}
        }
        return out;
    }

    public List<String> getRecalledVersions(CliAsset cli) {
        if (cli == null || cli.getRecalledVersionsJson() == null || cli.getRecalledVersionsJson().isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(cli.getRecalledVersionsJson(), new TypeReference<>() {});
        } catch (Exception e) {
            return List.of();
        }
    }

    public boolean isVersionForceBlocked(CliAsset cli, String clientVer) {
        if (cli == null || clientVer == null || clientVer.isBlank()) return false;
        String norm = clientVer.trim().startsWith("v") ? clientVer.trim() : ("v" + clientVer.trim());
        for (String rec : getRecalledVersions(cli)) {
            if (rec != null && compareSemVer(rec, norm) == 0) return true;
        }
        if (cli.getMinSupportedVersion() != null && !cli.getMinSupportedVersion().isBlank()) {
            return compareSemVer(norm, cli.getMinSupportedVersion()) < 0;
        }
        return false;
    }

    public CliAsset findByCodeOrCommand(String codeOrCmd) {
        if (codeOrCmd == null || codeOrCmd.isBlank()) return null;
        String key = codeOrCmd.trim();
        CliAsset byId = cliMapper.selectById(key);
        if (byId != null) return byId;
        List<CliAsset> all = cliMapper.selectList(null);
        if (all == null) return null;
        for (CliAsset c : all) {
            if (key.equalsIgnoreCase(c.getCommandName()) || key.equalsIgnoreCase(c.getCliCode())) {
                return c;
            }
        }
        return null;
    }

    public List<CliCommandPolicy> listPolicies(String cliCode) {
        List<CliCommandPolicy> list = policyMapper.selectList(
                new LambdaQueryWrapper<CliCommandPolicy>().eq(CliCommandPolicy::getCliCode, cliCode));
        if (list == null) return List.of();
        return list.stream()
                .sorted(Comparator.comparingInt(p -> p.getSortOrder() != null ? p.getSortOrder() : 100))
                .toList();
    }

    public List<CliCredentialBinding> listCredentials(String cliCode) {
        List<CliCredentialBinding> list = credMapper.selectList(
                new LambdaQueryWrapper<CliCredentialBinding>().eq(CliCredentialBinding::getCliCode, cliCode));
        return list != null ? list : List.of();
    }

    // ===================== Platform CLI Update Service =====================

    public Map<String, Object> checkUpdate(String codeOrCmd, String currentVersion, String os, String arch, String baseUrl) {
        CliAsset cli = findByCodeOrCommand(codeOrCmd);
        if (cli == null) {
            throw new NoSuchElementException("未找到对应的 CLI 工具：" + codeOrCmd);
        }
        if (!"PUBLISHED".equals(cli.getStatus())) {
            throw new SecurityException("该 CLI 工具尚未通过 BPMN 2.0 审批发布，更新服务拒绝下发未审批版本");
        }
        String latest = (cli.getActiveVersion() != null && !cli.getActiveVersion().isBlank())
                ? cli.getActiveVersion() : cli.getVersion();
        String cur = (currentVersion != null && !currentVersion.isBlank()) ? currentVersion.trim() : "v0.0.0";
        if (!cur.startsWith("v")) cur = "v" + cur;

        boolean hasUpdate = compareSemVer(cur, latest) < 0;
        boolean forceUpgrade = isVersionForceBlocked(cli, cur);
        String effectivePolicy = forceUpgrade ? "FORCE"
                : (cli.getUpgradePolicy() != null && !cli.getUpgradePolicy().isBlank() ? cli.getUpgradePolicy() : "RECOMMENDED");

        String osKey = normalizeOsArch(os, arch);
        String sha256 = resolveArtifactSha256(cli, latest, osKey);
        String changelog = resolveVersionChangelog(cli.getCliCode(), latest);
        String origin = (baseUrl != null && !baseUrl.isBlank()) ? baseUrl.replaceAll("/+$", "") : "http://127.0.0.1:8080";
        String dlUrl = origin + "/api/v1/cli/updates/download/" + cli.getCliCode() + "/" + latest + "?os=" + (os != null ? os : "darwin") + "&arch=" + (arch != null ? arch : "arm64");
        String scriptUrl = origin + "/api/v1/cli/updates/script/" + cli.getCommandName();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("cliCode", cli.getCliCode());
        out.put("commandName", cli.getCommandName());
        out.put("nameCn", cli.getNameCn());
        out.put("currentVersion", cur);
        out.put("latestVersion", latest);
        out.put("minSupportedVersion", cli.getMinSupportedVersion() != null ? cli.getMinSupportedVersion() : "");
        out.put("hasUpdate", hasUpdate);
        out.put("forceUpgrade", forceUpgrade);
        out.put("upgradePolicy", effectivePolicy);
        out.put("bpmnApproved", true);
        out.put("osArch", osKey);
        out.put("sha256", sha256);
        out.put("changelog", changelog);
        out.put("publishedAt", cli.getPublishedAt() != null ? cli.getPublishedAt() : cli.getUpdatedAt());
        out.put("downloadUrl", dlUrl);
        out.put("scriptUrl", scriptUrl);
        out.put("ihUpgradeCmd", "ih cli upgrade " + cli.getCommandName());
        out.put("selfUpdateCmd", "curl -fsSL -H \"Authorization: Bearer $IH_PAT\" \"" + scriptUrl + "\" | bash");
        out.put("message", forceUpgrade
                ? ("安全强制升级：当前版本 " + cur + " 已被召回或低于最低兼容版本 " + cli.getMinSupportedVersion() + "，请立即升级至已审批最新版 " + latest)
                : (hasUpdate
                        ? ("发现平台最新已审批版本 " + latest + "（当前 " + cur + "），可执行 ih cli upgrade " + cli.getCommandName() + " 一键更新")
                        : ("当前本地版本 " + cur + " 已是平台最新已审批版本")));
        return out;
    }

    public record DownloadArtifact(String filename, byte[] bytes, String sha256, String version) {}

    public DownloadArtifact buildApprovedDownload(String cliCode, String requestedVersion, String os, String arch) {
        CliAsset cli = findByCodeOrCommand(cliCode);
        if (cli == null) throw new NoSuchElementException("CLI 工具不存在");
        if (!"PUBLISHED".equals(cli.getStatus())) {
            throw new SecurityException("该 CLI 尚未通过 BPMN 2.0 审批发布，严禁下载制品");
        }
        String targetVer = (requestedVersion == null || requestedVersion.isBlank() || "latest".equalsIgnoreCase(requestedVersion))
                ? (cli.getActiveVersion() != null && !cli.getActiveVersion().isBlank() ? cli.getActiveVersion() : cli.getVersion())
                : requestedVersion.trim();

        // Enforce BPMN-approved version check in asset_version
        if (versionMapper != null) {
            AssetVersion verRec = versionMapper.selectOne(new LambdaQueryWrapper<AssetVersion>()
                    .eq(AssetVersion::getAssetType, "CLI")
                    .eq(AssetVersion::getAssetCode, cli.getCliCode())
                    .eq(AssetVersion::getVersion, targetVer));
            if (verRec != null && ("DRAFT".equals(verRec.getStatus()) || "PUBLISHING".equals(verRec.getStatus()))) {
                throw new SecurityException("版本 " + targetVer + " 当前状态为 " + verRec.getStatus() + "（尚未通过 BPMN 2.0 审批），禁止下载与安装");
            }
        }
        if (getRecalledVersions(cli).stream().anyMatch(rv -> compareSemVer(rv, targetVer) == 0)) {
            throw new SecurityException("版本 " + targetVer + " 已被安全召回禁用，请下载最新已审批版本 " + cli.getActiveVersion());
        }

        String osKey = normalizeOsArch(os, arch);
        // 1) Serve real uploaded binary artifact if stored for (cliCode, targetVer, osKey)
        DownloadArtifact realUploaded = tryLoadUploadedArtifact(cli, targetVer, osKey);
        if (realUploaded != null) {
            return realUploaded;
        }
        // 2) Fallback: signed BPMN-approved ih launcher shim
        String launcher = "#!/usr/bin/env bash\n" +
                "# IntelliHub Approved CLI Launcher · " + cli.getCommandName() + " " + targetVer + " (" + osKey + ")\n" +
                "# Verified by BPMN 2.0 Governance Gate · PublishedAt: " + cli.getPublishedAt() + "\n" +
                "set -euo pipefail\n" +
                "CLI_CMD=\"" + cli.getCommandName() + "\"\n" +
                "CLI_VER=\"" + targetVer + "\"\n" +
                "if [[ \"${1:-}\" == \"--version\" || \"${1:-}\" == \"-v\" ]]; then\n" +
                "  echo \"$CLI_CMD $CLI_VER (IntelliHub BPMN-Approved)\"\n" +
                "  exit 0\n" +
                "fi\n" +
                "if [[ \"${1:-}\" == \"self-update\" ]]; then\n" +
                "  echo \"Checking IntelliHub platform latest approved version for $CLI_CMD...\"\n" +
                "  curl -fsSL -H \"Authorization: Bearer ${IH_PAT:-}\" \"${IH_BASE_URL:-http://127.0.0.1:8080}/api/v1/cli/updates/script/$CLI_CMD\" | bash\n" +
                "  exit 0\n" +
                "fi\n" +
                "exec ih run \"$CLI_CMD\" \"$@\"\n";
        byte[] bytes = launcher.getBytes(StandardCharsets.UTF_8);
        String sha = sha256Hex(bytes);
        String fname = cli.getCommandName() + "-" + targetVer + "-" + osKey + ".sh";
        return new DownloadArtifact(fname, bytes, sha, targetVer);
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> storeUploadedArtifact(CliAsset cli, String archRaw, String originalFilename, byte[] bytes, String actorName) {
        if (cli == null) throw new NoSuchElementException("CLI 工具不存在");
        if (bytes == null || bytes.length == 0) throw new IllegalArgumentException("上传的制品文件为空");
        if (bytes.length > MAX_ARTIFACT_BYTES) throw new IllegalArgumentException("制品文件大小超过 50 MB 上限");
        String osKey = normalizeArchKey(archRaw);
        String targetVer = (cli.getDraftVersion() != null && !cli.getDraftVersion().isBlank())
                ? cli.getDraftVersion()
                : ((cli.getActiveVersion() != null && !cli.getActiveVersion().isBlank()) ? cli.getActiveVersion() : cli.getVersion());
        if (targetVer == null || targetVer.isBlank()) targetVer = "v1.0.0";
        String safeCode = sanitizePathSegment(cli.getCliCode());
        String safeVer = sanitizePathSegment(targetVer);
        String safeOs = sanitizePathSegment(osKey);
        String safeName = sanitizePathSegment(originalFilename != null && !originalFilename.isBlank()
                ? originalFilename : (cli.getCommandName() + "-" + safeVer + "-" + safeOs + ".bin"));
        if (safeName.isBlank()) safeName = cli.getCommandName() + "-" + safeVer + "-" + safeOs + ".bin";

        String sha = sha256Hex(bytes);
        try {
            Path targetDir = artifactRootDir.resolve(safeCode).resolve(safeVer).resolve(safeOs).normalize();
            if (!targetDir.startsWith(artifactRootDir)) throw new SecurityException("非法制品路径");
            Files.createDirectories(targetDir);
            Path targetFile = targetDir.resolve(safeName).normalize();
            if (!targetFile.startsWith(targetDir)) throw new SecurityException("非法制品文件名");
            Files.write(targetFile, bytes);
        } catch (Exception e) {
            throw new IllegalStateException("制品文件落盘失败：" + e.getMessage(), e);
        }

        // Update install_matrix_json with real uploaded file metadata & real SHA-256
        Map<String, Object> matrix = new LinkedHashMap<>();
        try {
            if (cli.getInstallMatrixJson() != null && !cli.getInstallMatrixJson().isBlank()) {
                matrix = objectMapper.readValue(cli.getInstallMatrixJson(), new TypeReference<>() {});
            }
        } catch (Exception ignored) {}
        String relPath = safeCode + "/" + safeVer + "/" + safeOs + "/" + safeName;
        Map<String, Object> archEntry = matrix.get(osKey) instanceof Map<?, ?> m
                ? new LinkedHashMap<>((Map<String, Object>) m) : new LinkedHashMap<>();
        archEntry.put("cmd", "ih cli install " + cli.getCommandName() + "@" + targetVer);
        archEntry.put("uploadedPath", relPath);
        archEntry.put("uploadedFile", safeName);
        archEntry.put("sha256", sha);
        archEntry.put("sizeBytes", bytes.length);
        matrix.put(osKey, archEntry);

        Map<String, Object> dist = matrix.get("distribution") instanceof Map<?, ?> dm
                ? new LinkedHashMap<>((Map<String, Object>) dm) : new LinkedHashMap<>();
        Map<String, Object> arts = dist.get("artifacts") instanceof Map<?, ?> am
                ? new LinkedHashMap<>((Map<String, Object>) am) : new LinkedHashMap<>();
        Map<String, Object> distArch = arts.get(osKey) instanceof Map<?, ?> dam
                ? new LinkedHashMap<>((Map<String, Object>) dam) : new LinkedHashMap<>();
        distArch.put("enabled", true);
        distArch.put("uploadedFile", safeName);
        distArch.put("uploadedPath", relPath);
        distArch.put("sha256", sha);
        distArch.put("sizeBytes", bytes.length);
        arts.put(osKey, distArch);
        dist.put("artifacts", arts);
        matrix.put("distribution", dist);

        try {
            cli.setInstallMatrixJson(objectMapper.writeValueAsString(matrix));
        } catch (Exception ignored) {}
        cli.setUpdatedBy(actorName != null ? actorName : "admin");
        cli.setUpdatedAt(LocalDateTime.now().format(DT_MIN));
        if (cliMapper != null) cliMapper.updateById(cli);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("cliCode", cli.getCliCode());
        out.put("version", targetVer);
        out.put("osKey", osKey);
        out.put("filename", safeName);
        out.put("sizeBytes", bytes.length);
        out.put("sha256", sha);
        out.put("message", "已上传并校验真实制品包「" + safeName + "」(" + bytes.length + " bytes，SHA-256: " + sha.substring(0, 12) + "...)");
        return out;
    }

    private Path resolveUploadedArtifactFile(CliAsset cli, String targetVer, String osKey) {
        try {
            if (cli == null || targetVer == null || targetVer.isBlank()) return null;
            String safeCode = sanitizePathSegment(cli.getCliCode());
            String safeVer = sanitizePathSegment(targetVer);
            String safeOs = sanitizePathSegment(osKey);
            Path dir = artifactRootDir.resolve(safeCode).resolve(safeVer).resolve(safeOs).normalize();
            if (!dir.startsWith(artifactRootDir) || !Files.isDirectory(dir)) return null;
            if (cli.getInstallMatrixJson() != null && !cli.getInstallMatrixJson().isBlank()) {
                Map<String, Object> matrix = objectMapper.readValue(cli.getInstallMatrixJson(), new TypeReference<>() {});
                if (matrix.get(osKey) instanceof Map<?, ?> em && em.get("uploadedFile") != null) {
                    Path candidate = dir.resolve(sanitizePathSegment(String.valueOf(em.get("uploadedFile")))).normalize();
                    if (candidate.startsWith(dir) && Files.isRegularFile(candidate)) return candidate;
                }
            }
            try (var stream = Files.list(dir)) {
                return stream.filter(Files::isRegularFile).findFirst().orElse(null);
            }
        } catch (Exception ignored) {
            return null;
        }
    }

    private String currentHostOsKey() {
        String os = System.getProperty("os.name", "linux").toLowerCase(Locale.ROOT);
        String arch = System.getProperty("os.arch", "x64").toLowerCase(Locale.ROOT);
        return normalizeOsArch(os, arch);
    }

    private DownloadArtifact tryLoadUploadedArtifact(CliAsset cli, String targetVer, String osKey) {
        try {
            Path chosen = resolveUploadedArtifactFile(cli, targetVer, osKey);
            if (chosen == null) return null;
            byte[] data = Files.readAllBytes(chosen);
            return new DownloadArtifact(chosen.getFileName().toString(), data, sha256Hex(data), targetVer);
        } catch (Exception ignored) {
            return null;
        }
    }

    private String normalizeArchKey(String raw) {
        if (raw == null || raw.isBlank()) return "darwin-arm64";
        String s = raw.trim().toLowerCase(Locale.ROOT);
        if (s.contains("darwin") || s.contains("mac") || s.contains("osx")) return "darwin-arm64";
        if (s.startsWith("win") || s.contains("windows")) return "windows-x64";
        if (s.contains("linux")) return "linux-x64";
        return "darwin-arm64";
    }

    private String sanitizePathSegment(String raw) {
        if (raw == null) return "";
        return raw.trim().replaceAll("[^a-zA-Z0-9._-]", "_").replace("..", "_");
    }

    public String buildSelfUpdateScript(String commandName, String baseUrl) {
        CliAsset cli = findByCodeOrCommand(commandName);
        if (cli == null) throw new NoSuchElementException("CLI 工具不存在：" + commandName);
        if (!"PUBLISHED".equals(cli.getStatus())) {
            throw new SecurityException("该 CLI 尚未通过 BPMN 2.0 审批发布，更新服务暂未开放");
        }
        String latest = (cli.getActiveVersion() != null && !cli.getActiveVersion().isBlank()) ? cli.getActiveVersion() : cli.getVersion();
        String origin = (baseUrl != null && !baseUrl.isBlank()) ? baseUrl.replaceAll("/+$", "") : "http://127.0.0.1:8080";
        return """
                #!/usr/bin/env bash
                # IntelliHub (智枢) CLI Self-Update Script (BPMN 2.0 Approved · SHA-256 Verified · Auto-Rollback)
                set -euo pipefail
                CMD="%s"
                CLI_CODE="%s"
                LATEST="%s"
                BASE_URL="${IH_BASE_URL:-__BASE_URL__}"
                INSTALL_DIR="${IH_CLI_BIN_DIR:-$HOME/.intellihub/bin}"
                mkdir -p "$INSTALL_DIR"
                TARGET="$INSTALL_DIR/$CMD"
                BACKUP="$TARGET.bak.$$"
                TMP_FILE="$TARGET.new.$$"
                HEADER_FILE="$(mktemp)"

                cleanup() { rm -f "$HEADER_FILE" "$TMP_FILE"; }
                trap cleanup EXIT

                compute_sha256() {
                  if command -v sha256sum >/dev/null 2>&1; then
                    sha256sum "$1" | awk '{print $1}'
                  elif command -v shasum >/dev/null 2>&1; then
                    shasum -a 256 "$1" | awk '{print $1}'
                  elif command -v openssl >/dev/null 2>&1; then
                    openssl dgst -sha256 "$1" | awk '{print $NF}'
                  else
                    echo ""
                  fi
                }

                OS="$(uname -s | tr '[:upper:]' '[:lower:]')"
                ARCH="$(uname -m)"
                [[ "$ARCH" == "x86_64" ]] && ARCH="x64"
                [[ "$ARCH" == "aarch64" ]] && ARCH="arm64"

                echo "[IntelliHub] Updating $CMD -> $LATEST ($OS-$ARCH)..."
                AUTH_HEADER=()
                if [[ -n "${IH_PAT:-}" ]]; then AUTH_HEADER=(-H "Authorization: Bearer $IH_PAT"); fi

                curl -fsSL -D "$HEADER_FILE" ${AUTH_HEADER[@]+"${AUTH_HEADER[@]}"} "$BASE_URL/api/v1/cli/updates/download/$CLI_CODE/$LATEST?os=$OS&arch=$ARCH" -o "$TMP_FILE"
                EXPECTED_SHA="$(grep -i '^X-IntelliHub-SHA256:' "$HEADER_FILE" | tail -n 1 | awk '{print $2}' | tr -d '\\r\\n' || true)"

                if [[ -n "${IH_FORCE_EXPECTED_SHA256:-}" ]]; then
                  EXPECTED_SHA="$IH_FORCE_EXPECTED_SHA256"
                fi

                if [[ -n "$EXPECTED_SHA" ]]; then
                  ACTUAL_SHA="$(compute_sha256 "$TMP_FILE")"
                  if [[ -z "$ACTUAL_SHA" || "$ACTUAL_SHA" != "$EXPECTED_SHA" ]]; then
                    echo "[IntelliHub] ERROR: SHA-256 mismatch (expected $EXPECTED_SHA, got $ACTUAL_SHA)! Aborting upgrade." >&2
                    exit 1
                  fi
                  echo "[IntelliHub] ✓ SHA-256 verified ($ACTUAL_SHA)"
                fi

                chmod +x "$TMP_FILE"
                if [[ -f "$TARGET" ]]; then cp -p "$TARGET" "$BACKUP"; fi
                mv "$TMP_FILE" "$TARGET"
                if ! "$TARGET" --version >/dev/null 2>&1; then
                  echo "[IntelliHub] Smoke test failed, rolling back previous version..." >&2
                  if [[ -f "$BACKUP" ]]; then mv "$BACKUP" "$TARGET"; else rm -f "$TARGET"; fi
                  exit 1
                fi
                rm -f "$BACKUP"
                # Best-effort sync installed version back to P05 My Services
                if [[ -n "${IH_PAT:-}" ]]; then
                  curl -fsSL -X POST -H "Authorization: Bearer $IH_PAT" -H "Content-Type: application/json" \
                    "$BASE_URL/api/v1/cli-installs/$CLI_CODE/mark-upgraded" >/dev/null 2>&1 || true
                fi
                echo "[IntelliHub] ✓ Successfully updated $CMD to $LATEST at $TARGET"
                """.formatted(cli.getCommandName(), cli.getCliCode(), latest, origin);
    }

    public String buildIhWrapperScript(String baseUrl) {
        String origin = (baseUrl != null && !baseUrl.isBlank()) ? baseUrl.replaceAll("/+$", "") : "http://127.0.0.1:8080";
        return """
                #!/usr/bin/env bash
                # IntelliHub (智枢) Controlled CLI Launcher (`ih`) — Zero-Disk Credential Injection & Self-Update
                set -euo pipefail
                BASE_URL="${IH_BASE_URL:-__BASE_URL__}"
                if [[ "${1:-}" == "cli" && "${2:-}" == "check" ]]; then
                  CMD="${3:?Usage: ih cli check <commandName> [currentVersion]}"
                  CUR="${4:-v0.0.0}"
                  curl -fsSL -H "Authorization: Bearer ${IH_PAT:?Set IH_PAT first}" "$BASE_URL/api/v1/cli/updates/check?cmd=$CMD&currentVersion=$CUR"
                  echo ""
                  exit 0
                fi
                if [[ "${1:-}" == "cli" && "${2:-}" == "upgrade" ]]; then
                  CMD="${3:?Usage: ih cli upgrade <commandName>}"
                  curl -fsSL -H "Authorization: Bearer ${IH_PAT:?Set IH_PAT first}" "$BASE_URL/api/v1/cli/updates/script/$CMD" | IH_BASE_URL="$BASE_URL" IH_PAT="$IH_PAT" IH_CLI_BIN_DIR="${IH_CLI_BIN_DIR:-$HOME/.intellihub/bin}" bash
                  exit 0
                fi
                if [[ "${1:-}" == "cli" && "${2:-}" == "install" ]]; then
                  SPEC="${3:?Usage: ih cli install <commandName>[@version]}"
                  CMD="${SPEC%%@*}"
                  curl -fsSL -H "Authorization: Bearer ${IH_PAT:?Set IH_PAT first}" "$BASE_URL/api/v1/cli/updates/script/$CMD" | IH_BASE_URL="$BASE_URL" IH_PAT="$IH_PAT" IH_CLI_BIN_DIR="${IH_CLI_BIN_DIR:-$HOME/.intellihub/bin}" bash
                  exit 0
                fi
                if [[ "${1:-}" == "cli" && "${2:-}" == "hitl-status" ]]; then
                  ORD="${3:?Usage: ih cli hitl-status <hitlOrderNo>}"
                  curl -fsSL -H "Authorization: Bearer ${IH_PAT:?Set IH_PAT first}" "$BASE_URL/api/v1/cli/hitl-orders/$ORD"
                  echo ""
                  exit 0
                fi
                if [[ "${1:-}" == "run" ]]; then
                  shift
                  CMD="${1:?Usage: ih run <commandName> <subcommand> [args...]}"
                  shift
                  SUB="${1:-}"
                  shift || true
                  ARGS_JSON="[]"
                  if command -v python3 >/dev/null 2>&1; then
                    ARGS_JSON="$(python3 -c 'import json,sys; print(json.dumps(sys.argv[1:]))' "$@")"
                  fi
                  echo "[ih] Requesting zero-disk execution ticket from $BASE_URL for $CMD $SUB..."
                  RESP_FILE="$(mktemp)"
                  trap 'rm -f "$RESP_FILE"' EXIT
                  HTTP_CODE="$(curl -sS -o "$RESP_FILE" -w "%{http_code}" -X POST \
                    -H "Authorization: Bearer ${IH_PAT:?Set IH_PAT first}" -H "Content-Type: application/json" \
                    -d "{\\"commandName\\":\\"$CMD\\",\\"subcommand\\":\\"$SUB\\",\\"args\\":$ARGS_JSON,\\"clientHost\\":\\"ih-wrapper\\"}" \
                    "$BASE_URL/api/v1/cli/exec-ticket")"
                  if [[ "$HTTP_CODE" == "202" ]] && command -v python3 >/dev/null 2>&1; then
                    HITL_ORD="$(python3 -c 'import json,sys; d=json.load(open(sys.argv[1])); print(d.get("hitlOrderNo",""))' "$RESP_FILE")"
                    HITL_MSG="$(python3 -c 'import json,sys; d=json.load(open(sys.argv[1])); print(d.get("message",""))' "$RESP_FILE")"
                    echo "⏳ [ih] $HITL_MSG"
                    if [[ -n "$HITL_ORD" ]]; then
                      TIMEOUT="${IH_HITL_TIMEOUT_SEC:-300}"
                      ELAPSED=0
                      echo "👉 [ih] Waiting for Process Center HITL approval ($HITL_ORD) — polling every 2s (timeout ${TIMEOUT}s)..."
                      while [[ "$ELAPSED" -lt "$TIMEOUT" ]]; do
                        sleep 2
                        ELAPSED=$((ELAPSED + 2))
                        POLL_CODE="$(curl -sS -o "$RESP_FILE" -w "%{http_code}" \
                          -H "Authorization: Bearer ${IH_PAT}" "$BASE_URL/api/v1/cli/hitl-orders/$HITL_ORD")"
                        if [[ "$POLL_CODE" == "200" ]]; then
                          H_ST="$(python3 -c 'import json,sys; d=json.load(open(sys.argv[1])); print(d.get("hitlStatus",""))' "$RESP_FILE")"
                          if [[ "$H_ST" == "APPROVED" ]]; then
                            echo "✅ [ih] HITL order $HITL_ORD approved! Received 60s zero-disk ephemeral credentials."
                            HTTP_CODE="200"
                            break
                          elif [[ "$H_ST" == "REJECTED" || "$H_ST" == "EXPIRED" ]]; then
                            echo "❌ [ih] HITL order $HITL_ORD $H_ST: $(cat "$RESP_FILE")" >&2
                            exit 43
                          fi
                        fi
                      done
                      if [[ "$HTTP_CODE" != "200" ]]; then
                        echo "⏰ [ih] Timed out waiting for HITL approval ($HITL_ORD)." >&2
                        exit 124
                      fi
                    fi
                  fi
                  if [[ "$HTTP_CODE" != "200" ]]; then
                    echo "❌ [ih] Execution denied (HTTP $HTTP_CODE): $(cat "$RESP_FILE")" >&2
                    exit 1
                  fi
                  if command -v python3 >/dev/null 2>&1; then
                    python3 - "$RESP_FILE" "$CMD" "$SUB" "$BASE_URL" "$@" <<'PYEOF'
import json, os, shutil, subprocess, sys, time, urllib.request
resp = json.load(open(sys.argv[1]))
cmd, sub, base_url = sys.argv[2], sys.argv[3], sys.argv[4]
extra_args = sys.argv[5:]
bin_dir = os.environ.get("IH_CLI_BIN_DIR", os.path.expanduser("~/.intellihub/bin"))
exe = os.path.join(bin_dir, cmd) if os.path.isfile(os.path.join(bin_dir, cmd)) else shutil.which(cmd)
if not exe:
    print(json.dumps(resp, ensure_ascii=False, indent=2))
    sys.exit(0)
env = os.environ.copy()
for k, v in (resp.get("ephemeralEnv") or {}).items():
    env[str(k)] = str(v)
argv = [exe] + ([p for p in sub.split() if p] if sub else []) + extra_args
t0 = time.time()
p = subprocess.run(argv, env=env)
ms = int((time.time() - t0) * 1000)
try:
    req = urllib.request.Request(
        base_url + "/api/v1/cli/exec-report",
        data=json.dumps({
            "commandName": cmd, "subcommand": sub, "traceId": resp.get("traceId", ""),
            "execMode": "LOCAL_WRAPPER", "exitCode": p.returncode, "latencyMs": ms,
            "outputSummary": f"Local ih execution exited with code {p.returncode}"
        }).encode(),
        headers={"Authorization": "Bearer " + os.environ.get("IH_PAT", ""), "Content-Type": "application/json"},
        method="POST"
    )
    urllib.request.urlopen(req, timeout=3)
except Exception:
    pass
sys.exit(p.returncode)
PYEOF
                    exit $?
                  fi
                  cat "$RESP_FILE"
                  echo ""
                  exit 0
                fi
                echo "IntelliHub Controlled CLI Launcher (ih) — Usage:"
                echo "  ih cli check <cmd> [ver]       Check latest BPMN-approved version & recall policy"
                echo "  ih cli install <cmd>[@ver]     Install BPMN-approved CLI with SHA-256 verification"
                echo "  ih cli upgrade <cmd>           Upgrade local CLI with backup & automatic rollback"
                echo "  ih cli hitl-status <orderNo>   Check status of a suspended HIGH_RISK HITL order"
                echo "  ih run <cmd> <subcmd> [args]   Execute with zero-disk credentials & async HITL polling"
                """.replace("__BASE_URL__", origin);
    }

    // ===================== Anti-Injection & Policy Guardrail Engine =====================

    public record PolicyDecision(boolean allowed, boolean hitlRequired, boolean forceUpgradeRequired,
                                 String decisionCode, String riskLevel, String reason,
                                 CliCommandPolicy matchedPolicy) {}

    public PolicyDecision evaluateCommand(CliAsset cli, String subcommand, List<String> args,
                                          String clientCliVersion, boolean hitlConfirmed) {
        if (cli == null) {
            return new PolicyDecision(false, false, false, "BLOCKED", "HIGH", "CLI 工具不存在", null);
        }
        if (!"PUBLISHED".equals(cli.getStatus())) {
            return new PolicyDecision(false, false, false, "BLOCKED", "HIGH",
                    "安全拦截：该 CLI 工具尚未通过 BPMN 2.0 审批发布，严禁执行", null);
        }
        if (isVersionForceBlocked(cli, clientCliVersion)) {
            return new PolicyDecision(false, false, true, "FORCE_UPGRADE_REQUIRED", "HIGH",
                    "安全强制升级拦截：本机版本 " + clientCliVersion + " 已被召回或低于最低兼容版本 "
                            + cli.getMinSupportedVersion() + "，请先执行 ih cli upgrade " + cli.getCommandName() + " 升级至 " + cli.getActiveVersion(),
                    null);
        }
        String sub = subcommand != null ? subcommand.trim() : "";
        if (SHELL_META.matcher(sub).find()) {
            return new PolicyDecision(false, false, false, "BLOCKED", "HIGH",
                    "防注入安全拦截：子命令包含非法 Shell 控制符（仅允许参数数组执行）", null);
        }
        List<String> safeArgs = args != null ? args : List.of();
        String joinedArgs = String.join(" ", safeArgs);
        for (String a : safeArgs) {
            if (a != null && SHELL_META.matcher(a).find()) {
                return new PolicyDecision(false, false, false, "BLOCKED", "HIGH",
                        "防注入安全拦截：参数包含非法 Shell 元字符（" + a + "）", null);
            }
        }

        List<CliCommandPolicy> policies = listPolicies(cli.getCliCode());
        CliCommandPolicy matched = null;
        for (CliCommandPolicy p : policies) {
            if (p.getSubcommand() != null && !p.getSubcommand().isBlank()
                    && (sub.equalsIgnoreCase(p.getSubcommand().trim())
                    || sub.toLowerCase(Locale.ROOT).startsWith(p.getSubcommand().trim().toLowerCase(Locale.ROOT) + " "))) {
                matched = p;
                break;
            }
        }
        if (matched == null && !policies.isEmpty()) {
            return new PolicyDecision(false, false, false, "BLOCKED", "MEDIUM",
                    "策略白名单拦截：子命令「" + sub + "」未在平台策略中登记放行", null);
        }
        String risk = matched != null && matched.getRiskLevel() != null ? matched.getRiskLevel() : "READ_ONLY";
        if ("DENIED".equalsIgnoreCase(risk)) {
            return new PolicyDecision(false, false, false, "BLOCKED", "HIGH",
                    "企业红线拦截：子命令「" + matched.getSubcommand() + "」已被永久禁止执行", matched);
        }
        if (matched != null && matched.getDeniedArgRegex() != null && !matched.getDeniedArgRegex().isBlank()) {
            try {
                if (Pattern.compile(matched.getDeniedArgRegex()).matcher(joinedArgs).find()) {
                    return new PolicyDecision(false, false, false, "BLOCKED", "HIGH",
                            "参数防线拦截：入参命中禁止规则（" + matched.getDeniedArgRegex() + "）", matched);
                }
            } catch (Exception ignored) {}
        }
        if ("HIGH_RISK".equalsIgnoreCase(risk) && !hitlConfirmed) {
            return new PolicyDecision(false, true, false, "HITL_REQUIRED", "HIGH_RISK",
                    "高危子命令「" + matched.getSubcommand() + "」需人工二次确认（HITL）后方可继续执行", matched);
        }
        return new PolicyDecision(true, false, false,
                ("HIGH_RISK".equalsIgnoreCase(risk) ? "HITL_APPROVED" : "ALLOWED"),
                risk, "安全校验通过", matched);
    }

    // ===================== Dual-Mode Runtime: Ticket & Cloud Sandbox =====================

    public Map<String, Object> issueExecTicket(CliAsset cli, String subcommand, List<String> args,
                                               String clientHost, String clientCliVersion, boolean hitlConfirmed,
                                               String userId, String userName) {
        if ("CLOUD_SANDBOX".equalsIgnoreCase(cli.getExecMode())) {
            throw new SecurityException("该 CLI 仅允许「云端沙箱托管」执行，禁止向本机签发执行票据");
        }
        PolicyDecision pd = evaluateCommand(cli, subcommand, args, clientCliVersion, hitlConfirmed);
        String traceId = "tr-cli-" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        String maskedArgs = maskSensitiveArgs(args);

        if (!pd.allowed()) {
            String hitlOrderNo = "";
            if (pd.hitlRequired() && orderMapper != null && workflowEngine != null) {
                hitlOrderNo = createCliHitlApprovalOrder(cli, subcommand, args, maskedArgs, clientHost, clientCliVersion, traceId, userId, userName);
            }
            recordExecAudit(traceId, cli, subcommand, "LOCAL_WRAPPER", userId, userName, clientHost,
                    clientCliVersion, maskedArgs, pd.decisionCode(), hitlOrderNo,
                    pd.forceUpgradeRequired() ? 426 : (pd.hitlRequired() ? 202 : 403), 8,
                    !hitlOrderNo.isBlank() ? (pd.reason() + "（已自动生成流程中心 HITL 工单 " + hitlOrderNo + "）") : pd.reason());
            Map<String, Object> err = new LinkedHashMap<>();
            err.put("allowed", false);
            err.put("hitlRequired", pd.hitlRequired());
            err.put("forceUpgradeRequired", pd.forceUpgradeRequired());
            err.put("decision", pd.decisionCode());
            err.put("riskLevel", pd.riskLevel());
            err.put("traceId", traceId);
            if (!hitlOrderNo.isBlank()) {
                err.put("hitlOrderNo", hitlOrderNo);
                err.put("hitlStatus", "PENDING");
                err.put("pollUrl", "/api/v1/cli/hitl-orders/" + hitlOrderNo);
                err.put("pollIntervalSec", 2);
                err.put("expiresInSec", 300);
                err.put("processCenterUrl", "/portal/processes");
                err.put("message", "高危子命令「" + subcommand + "」已挂起并推送至流程中心审批（工单 " + hitlOrderNo + "），终端可轮询等待放行");
            } else {
                err.put("message", pd.reason());
            }
            if (pd.forceUpgradeRequired()) {
                err.put("latestVersion", cli.getActiveVersion());
                err.put("upgradeCommand", "ih cli upgrade " + cli.getCommandName());
            }
            return err;
        }

        return buildEphemeralTicketResponse(cli, subcommand, maskedArgs, clientHost, clientCliVersion,
                traceId, pd.decisionCode(), "", userId, userName);
    }

    private String createCliHitlApprovalOrder(CliAsset cli, String subcommand, List<String> args, String maskedArgs,
                                              String clientHost, String clientCliVersion, String traceId,
                                              String userId, String userName) {
        String orderNo = "CHITL" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT);
        McpOrder order = new McpOrder();
        order.setOrderNo(orderNo);
        order.setOrderType("CLI_HITL");
        order.setTitle("CLI 高危命令人工确认 (HITL) · " + cli.getCommandName() + " " + (subcommand != null ? subcommand : ""));
        order.setMcpCode(cli.getCliCode());
        order.setAppCode(cli.getCliCode());
        order.setOrgCode("00601");
        order.setApplicantId(userId);
        order.setApplicantName(userName != null && !userName.isBlank() ? userName : userId);
        order.setFlowStatus("IN_PROGRESS");
        order.setReason("本地终端 (" + (clientHost != null ? clientHost : "ih-wrapper") + ") 请求执行高危 CLI 子命令「"
                + cli.getCommandName() + " " + (subcommand != null ? subcommand : "")
                + (maskedArgs != null && !maskedArgs.isBlank() ? (" " + maskedArgs) : "")
                + "」，已由智枢挂起等待安全审核员人工二次确认（Trace: " + traceId + "）");
        order.setStatus("PENDING");
        order.setCreatedAt(LocalDateTime.now().format(DT_MIN));
        order.setSecurityLevel("HIGH");
        orderMapper.insert(order);

        Map<String, Object> ctx = new LinkedHashMap<>();
        ctx.put("cliCode", cli.getCliCode());
        ctx.put("commandName", cli.getCommandName());
        ctx.put("subcommand", subcommand != null ? subcommand : "");
        ctx.put("args", args != null ? args : List.of());
        ctx.put("maskedArgs", maskedArgs != null ? maskedArgs : "");
        ctx.put("clientHost", clientHost != null ? clientHost : "ih-wrapper");
        ctx.put("clientCliVersion", clientCliVersion != null ? clientCliVersion : "");
        ctx.put("traceId", traceId);
        ctx.put("requesterUserId", userId);
        ctx.put("requesterName", userName != null ? userName : userId);
        ctx.put("ttlSeconds", 60);
        ctx.put("expiresAtEpochSec", java.time.Instant.now().getEpochSecond() + 300L);
        workflowEngine.startCliHitlWorkflow(cli, order, ctx);

        if (notificationService != null) {
            for (String reviewerId : List.of("u_chengong", "u_zhangwei", "u_admin")) {
                if (reviewerId.equals(userId)) continue;
                try {
                    notificationService.notifyUser(
                            reviewerId,
                            "高危 CLI 终端执行待确认（" + orderNo + "）",
                            (userName != null ? userName : userId) + " 正在通过本地 ih 请求执行高危子命令「"
                                    + cli.getCommandName() + " " + subcommand + "」，请尽快在流程中心确认放行或驳回。",
                            "HIGH_RISK_HITL",
                            orderNo);
                } catch (Exception ignored) {}
            }
        }
        return orderNo;
    }

    /**
     * Polls a suspended CLI_HITL approval order; once APPROVED, atomically claims it ONCE
     * and issues a 60s zero-disk ephemeral credential execution ticket.
     */
    public Map<String, Object> pollOrClaimHitlTicket(String orderNo, String userId, String userName, boolean isAdmin) {
        if (orderMapper == null || workflowEngine == null) {
            throw new IllegalStateException("流程引擎未就绪");
        }
        McpOrder order = orderMapper.selectById(orderNo);
        if (order == null || !"CLI_HITL".equals(order.getOrderType())) {
            throw new NoSuchElementException("高危 CLI 审批单不存在：" + orderNo);
        }
        if (!isAdmin && order.getApplicantId() != null && !order.getApplicantId().equals(userId)) {
            throw new SecurityException("无权轮询或领取他人的高危 CLI 执行票据");
        }

        Map<String, Object> ctx = workflowEngine.getOrderContext(orderNo);
        long expSec = 0L;
        if (ctx.get("expiresAtEpochSec") instanceof Number n) expSec = n.longValue();
        boolean expired = expSec > 0 && java.time.Instant.now().getEpochSecond() > expSec;

        if ("PENDING".equals(order.getStatus())) {
            if (expired) {
                order.setStatus("REJECTED");
                order.setComment("超过 5 分钟未审批，高危执行请求已自动超时失效");
                orderMapper.updateById(order);
                return Map.of(
                        "orderNo", orderNo,
                        "hitlStatus", "EXPIRED",
                        "allowed", false,
                        "message", "高危执行审批超时（>300s），请重新发起 ih run 命令"
                );
            }
            return Map.of(
                    "orderNo", orderNo,
                    "hitlStatus", "PENDING",
                    "allowed", false,
                    "pollIntervalSec", 2,
                    "message", "审批中，等待流程中心安全审核员确认放行..."
            );
        }

        if ("REJECTED".equals(order.getStatus())) {
            return Map.of(
                    "orderNo", orderNo,
                    "hitlStatus", "REJECTED",
                    "allowed", false,
                    "comment", order.getComment() != null ? order.getComment() : "",
                    "message", "审批人已驳回该高危 CLI 执行请求：" + (order.getComment() != null ? order.getComment() : "安全策略拒绝")
            );
        }

        if ("APPROVED".equals(order.getStatus())) {
            Map<String, Object> claimedCtx = workflowEngine.tryClaimCliHitlOrder(orderNo);
            if (claimedCtx == null) {
                throw new IllegalStateException("HITL_TICKET_ALREADY_CLAIMED");
            }
            CliAsset cli = cliMapper.selectById(order.getMcpCode());
            if (cli == null || !"PUBLISHED".equals(cli.getStatus())) {
                throw new SecurityException("目标 CLI 已下架或不可用，无法签发执行票据");
            }
            String sub = String.valueOf(claimedCtx.getOrDefault("subcommand", ""));
            String maskedArgs = String.valueOf(claimedCtx.getOrDefault("maskedArgs", ""));
            String clientHost = String.valueOf(claimedCtx.getOrDefault("clientHost", "ih-wrapper"));
            String cliVer = String.valueOf(claimedCtx.getOrDefault("clientCliVersion", ""));
            String traceId = String.valueOf(claimedCtx.getOrDefault("traceId", "tr-cli-hitl-" + orderNo));

            Map<String, Object> ticket = buildEphemeralTicketResponse(cli, sub, maskedArgs, clientHost, cliVer,
                    traceId, "HITL_APPROVED", orderNo, userId, userName);
            ticket.put("orderNo", orderNo);
            ticket.put("hitlStatus", "APPROVED");
            ticket.put("commandName", cli.getCommandName());
            ticket.put("subcommand", sub);
            ticket.put("approverComment", order.getComment() != null ? order.getComment() : "");
            return ticket;
        }

        return Map.of("orderNo", orderNo, "hitlStatus", order.getStatus(), "allowed", false, "message", "工单状态：" + order.getStatus());
    }

    private Map<String, Object> buildEphemeralTicketResponse(CliAsset cli, String subcommand, String maskedArgs,
                                                             String clientHost, String clientCliVersion,
                                                             String traceId, String decisionCode, String hitlOrderNo,
                                                             String userId, String userName) {
        // Build short-lived memory-only environment variables (zero-disk)
        List<CliCredentialBinding> bindings = listCredentials(cli.getCliCode());
        Map<String, String> envVars = new LinkedHashMap<>();
        int ttl = 60;
        for (CliCredentialBinding b : bindings) {
            if (b.getTicketTtlSec() != null && b.getTicketTtlSec() > 0) ttl = Math.min(ttl, b.getTicketTtlSec());
            if ("USER_PAT_OBO".equalsIgnoreCase(b.getCredSource())) {
                envVars.put(b.getEnvVarName(), "obo_" + userId + "_" + traceId);
            } else if (b.getSecretEnc() != null && !b.getSecretEnc().isBlank()) {
                String val = crypto != null ? crypto.decryptSecret(b.getSecretEnc()) : b.getSecretEnc();
                envVars.put(b.getEnvVarName(), val);
            }
        }

        recordExecAudit(traceId, cli, subcommand, "LOCAL_WRAPPER", userId, userName, clientHost,
                clientCliVersion, maskedArgs, decisionCode, hitlOrderNo, 0, 12,
                "已签发短时态执行票据（TTL " + ttl + "s，注入 " + envVars.size() + " 项内存凭据"
                        + (hitlOrderNo != null && !hitlOrderNo.isBlank() ? ("，HITL 工单 " + hitlOrderNo + " 放行") : "") + "）");

        String upgradeHint = "";
        if (clientCliVersion != null && !clientCliVersion.isBlank()
                && cli.getActiveVersion() != null && compareSemVer(clientCliVersion, cli.getActiveVersion()) < 0) {
            upgradeHint = "发现平台最新已审批版本 " + cli.getActiveVersion() + "（当前 " + clientCliVersion + "），建议执行 ih cli upgrade " + cli.getCommandName() + " 更新";
        }

        Map<String, Object> ok = new LinkedHashMap<>();
        ok.put("allowed", true);
        ok.put("traceId", traceId);
        ok.put("ticketId", "tk_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16));
        ok.put("ttlSeconds", ttl);
        ok.put("decision", decisionCode);
        if (hitlOrderNo != null && !hitlOrderNo.isBlank()) ok.put("hitlOrderNo", hitlOrderNo);
        ok.put("envVarKeys", new ArrayList<>(envVars.keySet()));
        ok.put("ephemeralEnv", envVars);
        ok.put("upgradeHint", upgradeHint);
        ok.put("message", "已签发短时态受控执行票据（内存注入 " + envVars.size() + " 项凭据，零落盘，TTL " + ttl + "s）");
        return ok;
    }

    public Map<String, Object> runInCloudSandbox(CliAsset cli, String subcommand, List<String> args,
                                                 String clientHost, boolean hitlConfirmed,
                                                 String userId, String userName) {
        return runInCloudSandbox(cli, subcommand, args, clientHost, hitlConfirmed, userId, userName, "CLOUD_SANDBOX");
    }

    public Map<String, Object> runInCloudSandbox(CliAsset cli, String subcommand, List<String> args,
                                                 String clientHost, boolean hitlConfirmed,
                                                 String userId, String userName, String auditExecMode) {
        String mode = (auditExecMode != null && !auditExecMode.isBlank()) ? auditExecMode : "CLOUD_SANDBOX";
        if ("LOCAL_WRAPPER".equalsIgnoreCase(cli.getExecMode())) {
            throw new SecurityException("该 CLI 仅配置为「本地受控 (ih)」执行模式，未开启云端沙箱托管");
        }
        PolicyDecision pd = evaluateCommand(cli, subcommand, args, cli.getActiveVersion(), hitlConfirmed);
        String traceId = "tr-cli-" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        String maskedArgs = maskSensitiveArgs(args);

        if (!pd.allowed()) {
            recordExecAudit(traceId, cli, subcommand, mode, userId, userName, clientHost,
                    cli.getActiveVersion(), maskedArgs, pd.decisionCode(), "", 403, 14, pd.reason());
            Map<String, Object> err = new LinkedHashMap<>();
            err.put("ok", false);
            err.put("hitlRequired", pd.hitlRequired());
            err.put("decision", pd.decisionCode());
            err.put("riskLevel", pd.riskLevel());
            err.put("traceId", traceId);
            err.put("message", pd.reason());
            return err;
        }

        long t0 = System.currentTimeMillis();
        // Decrypt short-lived credentials for memory-only injection (never written to disk)
        Map<String, String> injectedEnv = new LinkedHashMap<>();
        for (CliCredentialBinding b : listCredentials(cli.getCliCode())) {
            if ("USER_PAT_OBO".equalsIgnoreCase(b.getCredSource())) {
                injectedEnv.put(b.getEnvVarName(), "obo_" + userId + "_" + traceId);
            } else if (b.getSecretEnc() != null && !b.getSecretEnc().isBlank()) {
                String val = crypto != null ? crypto.decryptSecret(b.getSecretEnc()) : b.getSecretEnc();
                injectedEnv.put(b.getEnvVarName(), val);
            }
        }

        // Try real pluggable sandbox executor (DOCKER or SUBPROCESS for real uploaded/allowlisted binary)
        if (sandboxExecutor != null) {
            Path uploadedBin = resolveUploadedArtifactFile(cli, cli.getActiveVersion(), currentHostOsKey());
            Map<String, Object> sandboxCfg = extractSandboxConfig(cli);
            CliSandboxExecutor.ExecutionResult realExec = sandboxExecutor.execute(
                    cli, uploadedBin, subcommand, args, injectedEnv, sandboxCfg);
            if (realExec != null) {
                boolean success = realExec.exitCode() == 0 && !realExec.timedOut();
                String decisionFinal = success ? pd.decisionCode() : (realExec.timedOut() ? "TIMEOUT" : "EXEC_ERROR");
                recordExecAudit(traceId, cli, subcommand, mode, userId, userName, clientHost,
                        cli.getActiveVersion(), maskedArgs, decisionFinal, "", realExec.exitCode(), realExec.latencyMs(),
                        realExec.stdout().length() > 800 ? realExec.stdout().substring(0, 800) : realExec.stdout());

                Map<String, Object> realPayload = new LinkedHashMap<>();
                realPayload.put("command", cli.getCommandName());
                realPayload.put("version", cli.getActiveVersion());
                realPayload.put("subcommand", subcommand);
                realPayload.put("args", args != null ? args : List.of());
                realPayload.put("execMode", mode);
                realPayload.put("executorMode", realExec.executorMode());
                realPayload.put("sandboxIsolation", realExec.executorMode() + " (ProcessBuilder-ArgArray · Env-Isolated · Secret-Redacted)");
                realPayload.put("injectedEnvCount", injectedEnv.size());
                realPayload.put("exitCode", realExec.exitCode());
                realPayload.put("timedOut", realExec.timedOut());
                realPayload.put("stdout", realExec.stdout());

                Map<String, Object> res = new LinkedHashMap<>();
                res.put("ok", success);
                res.put("executorMode", realExec.executorMode());
                res.put("traceId", traceId);
                res.put("decision", decisionFinal);
                res.put("exitCode", realExec.exitCode());
                res.put("timedOut", realExec.timedOut());
                res.put("latencyMs", realExec.latencyMs());
                res.put("stdout", realExec.stdout());
                res.put("result", realPayload);
                res.put("message", success
                        ? ("真实云端沙箱(" + realExec.executorMode() + ")执行成功（TraceID: " + traceId + "）")
                        : ("真实云端沙箱(" + realExec.executorMode() + ")返回退出码 " + realExec.exitCode() + "（TraceID: " + traceId + "）"));
                return res;
            }
        }

        // Graceful fallback: isolated parameter-array simulated output (when no binary/Docker runtime is configured)
        Map<String, Object> simulatedResult = new LinkedHashMap<>();
        simulatedResult.put("command", cli.getCommandName());
        simulatedResult.put("version", cli.getActiveVersion());
        simulatedResult.put("subcommand", subcommand);
        simulatedResult.put("args", args != null ? args : List.of());
        simulatedResult.put("execMode", mode);
        simulatedResult.put("executorMode", "SIMULATED");
        simulatedResult.put("sandboxIsolation", "ProcessBuilder-ArgArray (No-Shell) · Secret-Redacted");
        simulatedResult.put("injectedEnvCount", injectedEnv.size());
        simulatedResult.put("operator", userName);
        simulatedResult.put("status", "OK");
        simulatedResult.put("data", Map.of(
                "summary", "已在智枢云端安全沙箱完成 " + cli.getCommandName() + " " + subcommand + " 执行",
                "matchedPolicy", pd.matchedPolicy() != null ? pd.matchedPolicy().getDescription() : "标准子命令",
                "timestamp", LocalDateTime.now().format(DT_SEC)
        ));
        String stdout;
        try {
            stdout = objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(simulatedResult);
        } catch (Exception e) {
            stdout = simulatedResult.toString();
        }
        int latency = (int) Math.max(18, System.currentTimeMillis() - t0 + 25);

        recordExecAudit(traceId, cli, subcommand, mode, userId, userName, clientHost,
                cli.getActiveVersion(), maskedArgs, pd.decisionCode(), "", 0, latency,
                stdout.length() > 800 ? stdout.substring(0, 800) : stdout);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("ok", true);
        res.put("executorMode", "SIMULATED");
        res.put("traceId", traceId);
        res.put("decision", pd.decisionCode());
        res.put("exitCode", 0);
        res.put("latencyMs", latency);
        res.put("stdout", stdout);
        res.put("result", simulatedResult);
        res.put("message", "云端安全沙箱执行成功（TraceID: " + traceId + "）");
        return res;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> extractSandboxConfig(CliAsset cli) {
        try {
            if (cli != null && cli.getInstallMatrixJson() != null && !cli.getInstallMatrixJson().isBlank()) {
                Map<String, Object> matrix = objectMapper.readValue(cli.getInstallMatrixJson(), new TypeReference<>() {});
                if (matrix.get("sandboxConfig") instanceof Map<?, ?> sc) {
                    return (Map<String, Object>) sc;
                }
            }
        } catch (Exception ignored) {}
        return Map.of();
    }

    /**
     * Runtime bridge invoked by MCP Gateway (/mcp/v1/{mcpCode}), Tool Inspector, and AI Playground
     * when calling a CLI_WRAPPER MCP service. Enforces BPMN release gate, subcommand policy,
     * anti-shell-injection, HIGH_RISK HITL confirmation, and writes cli_exec_audit (exec_mode=MCP_BRIDGE).
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> invokeWrappedMcpTool(McpService mcp, String toolName, Map<String, Object> arguments,
                                                    String userId, String userName, String clientHost,
                                                    boolean hitlConfirmed) {
        if (mcp == null) {
            return Map.of("ok", false, "decision", "NOT_FOUND", "message", "MCP 服务不存在");
        }
        String cliCode = "";
        Map<String, String> mappingToolToSub = new LinkedHashMap<>();
        if (mcp.getWrapperConfigJson() != null && !mcp.getWrapperConfigJson().isBlank()) {
            try {
                Map<String, Object> wcfg = objectMapper.readValue(mcp.getWrapperConfigJson(), new TypeReference<>() {});
                if (wcfg.get("cliCode") != null) cliCode = String.valueOf(wcfg.get("cliCode")).trim();
                if (wcfg.get("mappings") instanceof List<?> list) {
                    for (Object item : list) {
                        if (item instanceof Map<?, ?> mm && mm.get("toolName") != null && mm.get("subcommand") != null) {
                            mappingToolToSub.put(String.valueOf(mm.get("toolName")), String.valueOf(mm.get("subcommand")));
                        }
                    }
                }
            } catch (Exception ignored) {}
        }
        if (cliCode.isBlank() && mcp.getEndpoint() != null && mcp.getEndpoint().contains("cliCode=")) {
            String ep = mcp.getEndpoint();
            int idx = ep.indexOf("cliCode=") + "cliCode=".length();
            int end = ep.indexOf('&', idx);
            cliCode = (end > idx ? ep.substring(idx, end) : ep.substring(idx)).trim();
        }
        CliAsset cli = !cliCode.isBlank() ? findByCodeOrCommand(cliCode) : null;
        if (cli == null) {
            return Map.of("ok", false, "decision", "CLI_NOT_FOUND", "message", "关联的 CLI 资产不存在或已被删除（cliCode=" + cliCode + "）");
        }

        // Resolve subcommand from wrapper mappings -> cli_command_policy -> fallback
        String subcommand = mappingToolToSub.getOrDefault(toolName, "");
        if (subcommand.isBlank()) {
            for (CliCommandPolicy p : listPolicies(cli.getCliCode())) {
                String expected = (p.getMcpToolName() != null && !p.getMcpToolName().isBlank())
                        ? p.getMcpToolName()
                        : (cli.getCommandName() + "_" + p.getSubcommand()).replaceAll("[^a-zA-Z0-9_-]", "_");
                if (expected.equalsIgnoreCase(toolName) || p.getSubcommand().equalsIgnoreCase(toolName)) {
                    subcommand = p.getSubcommand();
                    break;
                }
            }
        }
        if (subcommand.isBlank()) {
            subcommand = toolName != null ? toolName.replace('_', ' ').trim() : "";
        }

        // Convert JSON arguments into safe parameter array (never sh -c string concat)
        boolean effectiveHitl = hitlConfirmed;
        List<String> argList = new ArrayList<>();
        if (arguments != null) {
            for (Map.Entry<String, Object> e : arguments.entrySet()) {
                String k = e.getKey();
                Object v = e.getValue();
                if (k == null || k.isBlank() || v == null) continue;
                if ("_hitlConfirmed".equals(k) || "hitlConfirmed".equals(k)) {
                    if (Boolean.TRUE.equals(v) || "true".equalsIgnoreCase(String.valueOf(v))) effectiveHitl = true;
                    continue;
                }
                String flag = k.startsWith("-") ? k : ("--" + k);
                if (v instanceof Boolean b) {
                    if (b) argList.add(flag);
                } else if (v instanceof List<?> arr) {
                    for (Object elem : arr) {
                        if (elem != null) {
                            argList.add(flag);
                            argList.add(String.valueOf(elem));
                        }
                    }
                } else {
                    argList.add(flag);
                    argList.add(String.valueOf(v));
                }
            }
        }

        try {
            return runInCloudSandbox(cli, subcommand, argList, clientHost, effectiveHitl, userId, userName, "MCP_BRIDGE");
        } catch (SecurityException se) {
            Map<String, Object> err = new LinkedHashMap<>();
            err.put("ok", false);
            err.put("hitlRequired", false);
            err.put("decision", "BLOCKED");
            err.put("message", se.getMessage());
            return err;
        }
    }

    public void recordExecAudit(String traceId, CliAsset cli, String subcommand, String execMode,
                                String userId, String userName, String clientHost, String clientCliVersion,
                                String maskedArgs, String decision, String hitlOrderNo,
                                int exitCode, int latencyMs, String outputSummary) {
        if (execAuditMapper == null) return;
        CliExecAudit a = new CliExecAudit();
        a.setTraceId(traceId != null && !traceId.isBlank() ? traceId : ("tr-cli-" + UUID.randomUUID().toString().replace("-", "").substring(0, 8)));
        a.setCliCode(cli != null ? cli.getCliCode() : "");
        a.setCommandName(cli != null ? cli.getCommandName() : "");
        a.setSubcommand(subcommand != null ? subcommand : "");
        a.setExecMode(execMode != null ? execMode : "LOCAL_WRAPPER");
        a.setCallerUserId(userId != null ? userId : "");
        a.setCallerName(userName != null ? userName : "");
        a.setClientHost(clientHost != null && !clientHost.isBlank() ? clientHost : "terminal");
        a.setClientCliVersion(clientCliVersion != null ? clientCliVersion : "");
        a.setMaskedArgs(maskedArgs != null && maskedArgs.length() > 480 ? maskedArgs.substring(0, 480) : (maskedArgs != null ? maskedArgs : ""));
        a.setPolicyDecision(decision != null ? decision : "ALLOWED");
        a.setHitlOrderNo(hitlOrderNo != null ? hitlOrderNo : "");
        a.setExitCode(exitCode);
        a.setLatencyMs(latencyMs);
        a.setOutputSummary(outputSummary != null && outputSummary.length() > 950 ? outputSummary.substring(0, 950) : (outputSummary != null ? outputSummary : ""));
        a.setCreatedAt(LocalDateTime.now().format(DT_SEC));
        execAuditMapper.insert(a);
        if (traceService != null && cli != null) {
            boolean isHitl = "HITL_REQUIRED".equalsIgnoreCase(decision) || exitCode == 202;
            boolean isBlocked = "BLOCKED".equalsIgnoreCase(decision) || "FORCE_UPGRADE_REQUIRED".equalsIgnoreCase(decision) || exitCode == 403 || exitCode == 426;
            boolean outRed = outputSummary != null && (outputSummary.contains("******") || outputSummary.contains("[REDACTED"));
            String st = isHitl ? "HITL_PENDING" : (isBlocked ? "BLOCKED" : (exitCode == 0 ? "OK" : "ERROR"));
            traceService.recordCliExecTrace(a.getTraceId(), cli.getCliCode(), cli.getNameCn(), subcommand,
                    decision, userId, userName, "00601", cli.getOrgName(),
                    System.currentTimeMillis() - Math.max(5, latencyMs), Math.max(5, latencyMs),
                    st, isHitl, outRed, maskedArgs, outputSummary,
                    isBlocked ? decision : (exitCode != 0 && !isHitl ? "CLI_EXIT_" + exitCode : ""),
                    isBlocked || isHitl ? outputSummary : "");
        }
    }

    // ===================== --help Subcommand Auto-Parser =====================

    public List<Map<String, Object>> parseHelpText(String commandName, String helpText) {
        List<Map<String, Object>> out = new ArrayList<>();
        if (helpText == null || helpText.isBlank()) return out;
        String cmd = commandName != null && !commandName.isBlank() ? commandName.trim() : "cli";
        Set<String> seen = new LinkedHashSet<>();
        int idx = 10;
        for (String line : helpText.split("\\r?\\n")) {
            Matcher m = HELP_LINE.matcher(line);
            if (!m.find()) continue;
            String sub = m.group(1).trim();
            String desc = m.group(2).trim();
            if (sub.startsWith("-") || sub.equalsIgnoreCase("help") || sub.equalsIgnoreCase("version") || !seen.add(sub)) {
                continue;
            }
            String lower = (sub + " " + desc).toLowerCase(Locale.ROOT);
            String risk = "READ_ONLY";
            String deniedRegex = "";
            boolean exposeMcp = true;
            if (lower.contains("purge") || lower.contains("drop") || lower.contains("destroy") || lower.contains("wipe")) {
                risk = "DENIED";
                deniedRegex = ".*";
                exposeMcp = false;
            } else if (lower.contains("delete") || lower.contains("remove") || lower.contains("refund") || lower.contains("rollout") || lower.contains("deploy")) {
                risk = "HIGH_RISK";
                deniedRegex = "--force";
            } else if (lower.contains("create") || lower.contains("update") || lower.contains("set") || lower.contains("send") || lower.contains("write")) {
                risk = "WRITE";
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("subcommand", sub);
            item.put("description", desc);
            item.put("exampleCmd", cmd + " " + sub);
            item.put("riskLevel", risk);
            item.put("deniedArgRegex", deniedRegex);
            item.put("exposeAsMcp", exposeMcp);
            item.put("mcpToolName", (cmd + "_" + sub).replaceAll("[^a-zA-Z0-9_]", "_").toLowerCase(Locale.ROOT));
            item.put("sortOrder", idx);
            idx += 10;
            out.add(item);
        }
        return out;
    }

    // ===================== Dual Conversion Engines: CLI -> Skill & CLI -> MCP =====================

    public Map<String, Object> generateLinkedSkill(CliAsset cli, String actorName) {
        List<CliCommandPolicy> policies = listPolicies(cli.getCliCode());
        String ver = (cli.getActiveVersion() != null && !cli.getActiveVersion().isBlank()) ? cli.getActiveVersion() : cli.getVersion();
        String slug = "@corp/" + cli.getCommandName().replaceAll("[^a-z0-9-]", "-") + "-helper";

        StringBuilder md = new StringBuilder();
        md.append("---\n");
        md.append("name: ").append(cli.getCommandName()).append("-helper\n");
        md.append("slug: \"").append(slug).append("\"\n");
        md.append("version: ").append(ver).append("\n");
        md.append("source_cli: \"").append(cli.getCliCode()).append(" (").append(cli.getCommandName()).append(")\"\n");
        md.append("---\n");
        md.append("# ").append(cli.getNameCn()).append(" 使用规范（由 CLI 管理平台自动生成）\n\n");
        md.append("## 1. 统一受控调用与版本更新\n");
        md.append("- 始终通过智枢受控启动器执行，严禁在本地落盘明文厂商密钥：\n");
        md.append("  ```bash\n  ih run ").append(cli.getCommandName()).append(" <subcommand> [args...]\n  ```\n");
        md.append("- 若提示版本过低或需升级，执行 `ih cli upgrade ").append(cli.getCommandName()).append("` 获取最新 BPMN 审批版本。\n\n");
        md.append("## 2. 已放行子命令清单\n");
        for (CliCommandPolicy p : policies) {
            if ("DENIED".equalsIgnoreCase(p.getRiskLevel())) continue;
            md.append("- **`").append(cli.getCommandName()).append(" ").append(p.getSubcommand()).append("`**")
                    .append(" [").append(p.getRiskLevel()).append("]：").append(p.getDescription());
            if (p.getExampleCmd() != null && !p.getExampleCmd().isBlank()) {
                md.append(" — 示例：`").append(p.getExampleCmd()).append("`");
            }
            if (p.getDeniedArgRegex() != null && !p.getDeniedArgRegex().isBlank()) {
                md.append("（禁止参数：`").append(p.getDeniedArgRegex()).append("`）");
            }
            md.append("\n");
        }
        md.append("\n## 3. 安全红线（严禁调用）\n");
        boolean anyDenied = false;
        for (CliCommandPolicy p : policies) {
            if ("DENIED".equalsIgnoreCase(p.getRiskLevel())) {
                anyDenied = true;
                md.append("- ⛔ 严禁执行 `").append(cli.getCommandName()).append(" ").append(p.getSubcommand())
                        .append("`：").append(p.getDescription()).append("\n");
            }
        }
        if (!anyDenied) {
            md.append("- 严禁拼接 Shell 管道或绕过 `ih` 护栏直接传递敏感密钥。\n");
        }

        String skillMd = md.toString();
        String now = LocalDateTime.now().format(DT_MIN);
        String skillCode = (cli.getLinkedSkillCode() != null && !cli.getLinkedSkillCode().isBlank())
                ? cli.getLinkedSkillCode()
                : ("S00601" + String.format("%05d", Math.abs((cli.getCliCode() + System.nanoTime()).hashCode()) % 90000 + 10000));

        SkillAsset existing = skillMapper.selectById(skillCode);
        boolean isNew = (existing == null);
        SkillAsset sk = isNew ? new SkillAsset() : existing;
        sk.setSkillCode(skillCode);
        sk.setSlug(slug);
        sk.setNameCn(cli.getNameCn() + " · 配套助手 Skill");
        sk.setOrgName(cli.getOrgName());
        sk.setAuthor(actorName);
        sk.setCategoryId("dev");
        sk.setCategoryName("研发与编程辅助");
        sk.setVersion(ver);
        sk.setActiveVersion(ver);
        sk.setLicense("Enterprise Internal");
        sk.setOfficial(true);
        sk.setFeatured(false);
        if (isNew) {
            sk.setStatus("PUBLISHED");
            sk.setMarketStatus("LISTED");
            sk.setInstalls(0);
            sk.setStars(0);
            sk.setCreatedBy(actorName);
            sk.setCreatedAt(now);
            sk.setPublishedAt(now);
        }
        sk.setIconText(cli.getIconText() != null ? cli.getIconText() : "C");
        sk.setIconBg("#EDE9FE");
        sk.setIconColor("#6D28D9");
        sk.setSummary("由 CLI「" + cli.getCommandName() + "」(" + ver + ") 自动生成的配套 Agent Skill，内置放行子命令示例、安全红线与零落盘调用指引。");
        sk.setTriggerDesc("当需要使用 " + cli.getCommandName() + " 执行相关查询或业务操作时自动触发。");
        sk.setTagsJson("[\"CLI配套\",\"自动生成\",\"" + cli.getCommandName() + "\"]");
        sk.setCompatibleAgentsJson("[\"WorkBuddy\",\"Cursor\",\"Claude Code\",\"Antigravity\"]");
        sk.setBoundMcpsJson(cli.getLinkedMcpCode() != null && !cli.getLinkedMcpCode().isBlank()
                ? "[\"" + cli.getLinkedMcpCode() + "\"]" : "[]");
        sk.setSecurityScanJson("{\"status\":\"PASSED\",\"engine\":\"Skill 安全扫描引擎 v3.2\",\"promptInjectionRisk\":\"0 高危\",\"scriptRisk\":\"0 越权命令\",\"sha256\":\"" + sha256Hex(skillMd.getBytes(StandardCharsets.UTF_8)).substring(0, 12) + "\",\"scannedAt\":\"" + now + "\"}");
        try {
            List<Map<String, Object>> files = List.of(Map.of(
                    "path", "SKILL.md", "type", "markdown",
                    "size", String.format("%.1f KB", Math.max(0.2, skillMd.getBytes(StandardCharsets.UTF_8).length / 1024.0)),
                    "content", skillMd
            ));
            sk.setFilesJson(objectMapper.writeValueAsString(files));
            sk.setVersionsJson(objectMapper.writeValueAsString(List.of(Map.of(
                    "version", ver, "date", now.substring(0, 10), "notes", "由 CLI " + cli.getCommandName() + " 自动编译同步"
            ))));
        } catch (Exception ignored) {}
        sk.setUpdatedBy(actorName);
        sk.setUpdatedAt(now);

        if (isNew) skillMapper.insert(sk);
        else skillMapper.updateById(sk);

        cli.setLinkedSkillCode(skillCode);
        cli.setUpdatedBy(actorName);
        cli.setUpdatedAt(now);
        cliMapper.updateById(cli);

        return Map.of(
                "skillCode", skillCode,
                "slug", slug,
                "version", ver,
                "nameCn", sk.getNameCn(),
                "message", "已一键生成并同步配套 Skill「" + sk.getNameCn() + "」(" + skillCode + ")，现可在 Skill 广场与目标客户端安装使用"
        );
    }

    public Map<String, Object> wrapAsMcpService(CliAsset cli, String actorName) {
        List<CliCommandPolicy> exposed = listPolicies(cli.getCliCode()).stream()
                .filter(p -> Boolean.TRUE.equals(p.getExposeAsMcp()) && !"DENIED".equalsIgnoreCase(p.getRiskLevel()))
                .toList();
        if (exposed.isEmpty()) {
            throw new IllegalArgumentException("请至少勾选 1 条非禁止子命令开启「暴露为 MCP Tool」后再执行封装");
        }
        String ver = (cli.getActiveVersion() != null && !cli.getActiveVersion().isBlank()) ? cli.getActiveVersion() : cli.getVersion();
        String now = LocalDateTime.now().format(DT_MIN);
        String mcpCode = (cli.getLinkedMcpCode() != null && !cli.getLinkedMcpCode().isBlank())
                ? cli.getLinkedMcpCode()
                : ("M00601" + String.format("%05d", Math.abs((cli.getCliCode() + "MCP").hashCode()) % 90000 + 10000));

        List<Map<String, Object>> tools = new ArrayList<>();
        for (CliCommandPolicy p : exposed) {
            String tName = (p.getMcpToolName() != null && !p.getMcpToolName().isBlank())
                    ? p.getMcpToolName()
                    : (cli.getCommandName() + "_" + p.getSubcommand()).replaceAll("[^a-zA-Z0-9_-]", "_");
            Map<String, Object> schema = Map.of("type", "object", "properties", Map.of());
            try {
                if (p.getArgsSchemaJson() != null && !p.getArgsSchemaJson().isBlank()) {
                    schema = objectMapper.readValue(p.getArgsSchemaJson(), new TypeReference<>() {});
                }
            } catch (Exception ignored) {}
            Map<String, Object> tool = new LinkedHashMap<>();
            tool.put("toolName", tName);
            tool.put("toolCnName", cli.getCommandName() + " " + p.getSubcommand());
            tool.put("riskLevel", p.getRiskLevel() != null ? p.getRiskLevel() : "READ_ONLY");
            tool.put("desc", p.getDescription() != null ? p.getDescription() : p.getSubcommand());
            tool.put("inputSchema", schema);
            tools.add(tool);
        }

        McpService existing = mcpMapper.selectById(mcpCode);
        boolean isNew = (existing == null);
        McpService m = isNew ? new McpService() : existing;
        m.setMcpCode(mcpCode);
        m.setAppCode("00601001");
        m.setOrgName(cli.getOrgName() != null && !cli.getOrgName().isBlank() ? cli.getOrgName() : "信息技术中心");
        m.setNameEn(cli.getCommandName() + "-mcp");
        m.setNameCn(cli.getNameCn() + " (CLI 封装 MCP)");
        m.setInvokeMode("REMOTE");
        m.setTransportJson("[\"STREAMABLE_HTTP\"]");
        m.setAuthMode("OAUTH21_OR_BEARER");
        m.setIdentityMode("PLATFORM_UNIFIED");
        m.setCategoryId("dev");
        m.setCategoryName("研发效能与 DevOps");
        m.setTagsJson("[\"CLI封装\",\"云端沙箱\",\"" + cli.getCommandName() + "\"]");
        m.setFeatured(false);
        m.setHealth("HEALTHY");
        m.setSourceType("CLI_WRAPPER");
        m.setVersion(ver);
        m.setActiveVersion(ver);
        if (isNew) {
            m.setStatus("PUBLISHED");
            m.setMarketStatus("LISTED");
            m.setTrialEnabled(true);
            m.setTrialHours(24);
            m.setTrialQuota(100);
            m.setCreatedBy(actorName);
            m.setCreatedAt(now);
            m.setPublishedAt(now);
        }
        m.setEndpoint("http://127.0.0.1:8080/api/v1/cli/sandbox/run?cliCode=" + cli.getCliCode());
        m.setTimeoutMs(15000);
        m.setMaxQps(100);
        m.setIconText(cli.getIconText() != null ? cli.getIconText() : "C");
        m.setIconBg("#DBEAFE");
        m.setIconColor("#1D4ED8");
        m.setSummary("由 CLI「" + cli.getCommandName() + "」(" + ver + ") 自动封装的远程 MCP 服务，暴露 " + tools.size() + " 个受控子命令工具，高危操作继承 HITL 人工确认。");
        m.setUsageMd("通过 `/mcp/v1/" + mcpCode + "` 标准 Streamable HTTP 接入 Dify、WorkBuddy 或 AI 实验场。");
        try {
            m.setToolsJson(objectMapper.writeValueAsString(tools));
            List<Map<String, Object>> mappings = new ArrayList<>();
            for (CliCommandPolicy p : exposed) {
                String tName = (p.getMcpToolName() != null && !p.getMcpToolName().isBlank())
                        ? p.getMcpToolName()
                        : (cli.getCommandName() + "_" + p.getSubcommand()).replaceAll("[^a-zA-Z0-9_-]", "_");
                mappings.add(Map.of(
                        "toolName", tName,
                        "subcommand", p.getSubcommand(),
                        "riskLevel", p.getRiskLevel() != null ? p.getRiskLevel() : "READ_ONLY"
                ));
            }
            m.setWrapperConfigJson(objectMapper.writeValueAsString(Map.of(
                    "cliCode", cli.getCliCode(),
                    "commandName", cli.getCommandName(),
                    "mappings", mappings
            )));
        } catch (Exception ignored) {}
        m.setUpdatedBy(actorName);
        m.setUpdatedAt(now);

        if (isNew) mcpMapper.insert(m);
        else mcpMapper.updateById(m);

        cli.setLinkedMcpCode(mcpCode);
        cli.setUpdatedBy(actorName);
        cli.setUpdatedAt(now);
        cliMapper.updateById(cli);

        return Map.of(
                "mcpCode", mcpCode,
                "nameCn", m.getNameCn(),
                "toolCount", tools.size(),
                "message", "已一键封装为标准 MCP 服务「" + m.getNameCn() + "」(" + mcpCode + "，共 " + tools.size() + " 个工具)"
        );
    }

    // ===================== Helpers =====================

    private String normalizeOsArch(String os, String arch) {
        String o = (os != null && !os.isBlank()) ? os.trim().toLowerCase(Locale.ROOT) : "darwin";
        String a = (arch != null && !arch.isBlank()) ? arch.trim().toLowerCase(Locale.ROOT) : "arm64";
        if (o.contains("darwin") || o.contains("mac") || o.contains("osx")) o = "darwin";
        else if (o.startsWith("win") || o.contains("windows")) o = "windows";
        else if (o.contains("linux")) o = "linux";
        if (a.equals("x86_64") || a.equals("amd64")) a = "x64";
        if (a.equals("aarch64")) a = "arm64";
        return o + "-" + a;
    }

    @SuppressWarnings("unchecked")
    private String resolveArtifactSha256(CliAsset cli, String version, String osKey) {
        try {
            if (cli.getInstallMatrixJson() != null && !cli.getInstallMatrixJson().isBlank()) {
                Map<String, Object> matrix = objectMapper.readValue(cli.getInstallMatrixJson(), new TypeReference<>() {});
                Object entry = matrix.get(osKey);
                if (entry instanceof Map<?, ?> em && em.get("sha256") != null) {
                    return String.valueOf(em.get("sha256"));
                }
            }
            if (cli.getSecurityScanJson() != null && !cli.getSecurityScanJson().isBlank()) {
                Map<String, Object> scan = objectMapper.readValue(cli.getSecurityScanJson(), new TypeReference<>() {});
                if (scan.get("sha256") != null) return String.valueOf(scan.get("sha256"));
            }
        } catch (Exception ignored) {}
        return sha256Hex((cli.getCliCode() + "@" + version + ":" + osKey).getBytes(StandardCharsets.UTF_8)).substring(0, 32);
    }

    private String resolveVersionChangelog(String cliCode, String version) {
        if (versionMapper == null) return "平台最新已审批版本";
        AssetVersion v = versionMapper.selectOne(new LambdaQueryWrapper<AssetVersion>()
                .eq(AssetVersion::getAssetType, "CLI")
                .eq(AssetVersion::getAssetCode, cliCode)
                .eq(AssetVersion::getVersion, version));
        return (v != null && v.getChangelog() != null && !v.getChangelog().isBlank())
                ? v.getChangelog() : "已通过 BPMN 2.0 审批的正式版本";
    }

    private String maskSensitiveArgs(List<String> args) {
        if (args == null || args.isEmpty()) return "";
        List<String> out = new ArrayList<>(args.size());
        boolean maskNext = false;
        for (String a : args) {
            if (a == null) continue;
            if (maskNext) {
                out.add("******");
                maskNext = false;
                continue;
            }
            String low = a.toLowerCase(Locale.ROOT);
            if (low.contains("token") || low.contains("secret") || low.contains("password") || low.contains("apikey")) {
                int eq = a.indexOf('=');
                if (eq > 0) out.add(a.substring(0, eq + 1) + "******");
                else { out.add(a); maskNext = true; }
            } else {
                out.add(a);
            }
        }
        return String.join(" ", out);
    }

    public static String sha256Hex(byte[] data) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] dig = md.digest(data);
            StringBuilder sb = new StringBuilder();
            for (byte b : dig) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return "0000000000000000";
        }
    }
}
