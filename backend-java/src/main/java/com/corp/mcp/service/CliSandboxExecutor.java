package com.corp.mcp.service;

import com.corp.mcp.entity.CliAsset;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * Pluggable Real CLI Sandbox Executor (AUTO | SUBPROCESS | DOCKER | SIMULATED).
 * Security invariants:
 * - Strictly uses ProcessBuilder parameter arrays — NEVER invokes sh -c / bash -c / cmd /c.
 * - Clears inherited host environment; injects only ephemeral memory-only CLI vault credentials.
 * - Enforces hard timeout (destroyForcibly), 64 KB output cap, and secret redaction on stdout/stderr.
 * - Docker mode enforces --rm, --read-only, --cap-drop=ALL, --security-opt=no-new-privileges,
 *   --pids-limit=64, CPU/memory cgroup quotas, and --network=none when DENY_ALL.
 */
@Service
public class CliSandboxExecutor {

    public record ExecutionResult(
            String executorMode,
            int exitCode,
            int latencyMs,
            boolean timedOut,
            String stdout,
            String commandSummary
    ) {}

    private final String mode;
    private final Set<String> allowedBinaries;
    private final int defaultTimeoutSec;
    private final int maxOutputBytes;
    private volatile Boolean dockerAvailableCache;

    public CliSandboxExecutor(
            @Value("${app.cli.sandbox.mode:AUTO}") String mode,
            @Value("${app.cli.sandbox.allowed-binaries:}") String allowedBinariesCsv,
            @Value("${app.cli.sandbox.default-timeout-sec:30}") int defaultTimeoutSec,
            @Value("${app.cli.sandbox.max-output-bytes:65536}") int maxOutputBytes) {
        this.mode = (mode != null && !mode.isBlank()) ? mode.trim().toUpperCase(Locale.ROOT) : "AUTO";
        Set<String> bins = new LinkedHashSet<>();
        if (allowedBinariesCsv != null && !allowedBinariesCsv.isBlank()) {
            for (String item : allowedBinariesCsv.split(",")) {
                String clean = item.trim();
                if (!clean.isBlank()) bins.add(clean);
            }
        }
        this.allowedBinaries = Collections.unmodifiableSet(bins);
        this.defaultTimeoutSec = Math.max(3, Math.min(120, defaultTimeoutSec));
        this.maxOutputBytes = Math.max(4096, Math.min(512 * 1024, maxOutputBytes));
    }

    public String getMode() {
        return mode;
    }

    /**
     * Attempts real sandbox execution (DOCKER or SUBPROCESS).
     * Returns null when mode=SIMULATED or in AUTO mode when no real binary/Docker runtime is available,
     * allowing caller to fall back transparently to simulated execution.
     */
    public ExecutionResult execute(CliAsset cli,
                                   Path uploadedArtifactPath,
                                   String subcommand,
                                   List<String> args,
                                   Map<String, String> injectedEnv,
                                   Map<String, Object> sandboxConfig) {
        if ("SIMULATED".equals(mode)) {
            return null;
        }
        Map<String, Object> cfg = sandboxConfig != null ? sandboxConfig : Map.of();
        int timeoutSec = resolveTimeoutSec(cfg);
        Collection<String> secretsToRedact = injectedEnv != null ? injectedEnv.values() : List.of();

        // 1. DOCKER mode (explicit or AUTO when image configured & docker daemon reachable)
        String image = cfg.get("image") != null ? String.valueOf(cfg.get("image")).trim() : "";
        if ("DOCKER".equals(mode) || ("AUTO".equals(mode) && !image.isBlank() && isDockerAvailable())) {
            if (image.isBlank()) {
                return new ExecutionResult("DOCKER", 126, 5, false,
                        "Docker 沙箱模式要求在 CLI 配置中填写有效的沙箱容器镜像地址 (sandboxConfig.image)",
                        "docker run (missing image)");
            }
            if (!isDockerAvailable()) {
                return new ExecutionResult("DOCKER", 127, 5, false,
                        "当前宿主机未检测到可用 Docker 引擎，无法启动容器沙箱",
                        "docker run (daemon unavailable)");
            }
            String entrypoint = cfg.get("entrypoint") != null && !String.valueOf(cfg.get("entrypoint")).isBlank()
                    ? String.valueOf(cfg.get("entrypoint")).trim()
                    : cli.getCommandName();
            List<String> argv = buildDockerArgv(image, entrypoint, subcommand, args, injectedEnv, cfg);
            return runProcessBuilder("DOCKER", argv, Map.of(), timeoutSec, secretsToRedact, "docker run " + image);
        }

        // 2. SUBPROCESS mode (explicit or AUTO when uploaded real artifact or allowlisted binary exists)
        Path executable = resolveAllowedExecutable(cli, uploadedArtifactPath);
        if (executable != null) {
            List<String> argv = buildSubprocessArgv(executable.toString(), subcommand, args);
            return runProcessBuilder("SUBPROCESS", argv, injectedEnv != null ? injectedEnv : Map.of(),
                    timeoutSec, secretsToRedact, executable.getFileName().toString());
        }

        if ("SUBPROCESS".equals(mode)) {
            return new ExecutionResult("SUBPROCESS", 127, 5, false,
                    "未找到已上传或白名单放行的可执行二进制（请先在「CLI 工具管理」上传真实制品包或配置 APP_CLI_ALLOWED_BINARIES）",
                    cli.getCommandName() + " (binary not found)");
        }

        // AUTO fallback to simulated
        return null;
    }

    public List<String> buildDockerArgv(String image, String entrypoint, String subcommand, List<String> args,
                                        Map<String, String> injectedEnv, Map<String, Object> sandboxConfig) {
        Map<String, Object> cfg = sandboxConfig != null ? sandboxConfig : Map.of();
        String quota = cfg.get("quota") != null ? String.valueOf(cfg.get("quota")) : "0.5C / 512MB";
        String cpus = quota.contains("2C") ? "2.0" : (quota.contains("1C") ? "1.0" : "0.5");
        String memory = quota.contains("2GB") ? "2g" : (quota.contains("1GB") ? "1g" : "512m");
        String netMode = cfg.get("networkMode") != null ? String.valueOf(cfg.get("networkMode")).toUpperCase(Locale.ROOT) : "DENY_ALL";
        String dockerNet = "DENY_ALL".equals(netMode) ? "none" : "bridge";

        List<String> argv = new ArrayList<>();
        argv.add("docker");
        argv.add("run");
        argv.add("--rm");
        argv.add("--read-only");
        argv.add("--cap-drop=ALL");
        argv.add("--security-opt=no-new-privileges");
        argv.add("--pids-limit=64");
        argv.add("--cpus");
        argv.add(cpus);
        argv.add("--memory");
        argv.add(memory);
        argv.add("--network");
        argv.add(dockerNet);

        if (injectedEnv != null) {
            for (Map.Entry<String, String> e : injectedEnv.entrySet()) {
                if (e.getKey() != null && !e.getKey().isBlank() && e.getValue() != null) {
                    argv.add("-e");
                    argv.add(e.getKey() + "=" + e.getValue());
                }
            }
        }
        argv.add(image);
        if (entrypoint != null && !entrypoint.isBlank()) {
            argv.add(entrypoint);
        }
        appendSubcommandAndArgs(argv, subcommand, args);
        return argv;
    }

    public List<String> buildSubprocessArgv(String executablePath, String subcommand, List<String> args) {
        List<String> argv = new ArrayList<>();
        argv.add(executablePath);
        appendSubcommandAndArgs(argv, subcommand, args);
        return argv;
    }

    private void appendSubcommandAndArgs(List<String> argv, String subcommand, List<String> args) {
        if (subcommand != null && !subcommand.isBlank()) {
            for (String tok : subcommand.trim().split("\\s+")) {
                if (!tok.isBlank()) argv.add(tok);
            }
        }
        if (args != null) {
            for (String a : args) {
                if (a != null) argv.add(a);
            }
        }
    }

    private Path resolveAllowedExecutable(CliAsset cli, Path uploadedArtifactPath) {
        if (uploadedArtifactPath != null && Files.isRegularFile(uploadedArtifactPath)) {
            try {
                uploadedArtifactPath.toFile().setExecutable(true, true);
            } catch (Exception ignored) {}
            return uploadedArtifactPath;
        }
        if (cli == null || cli.getCommandName() == null || allowedBinaries.isEmpty()) return null;
        String cmd = cli.getCommandName().trim();
        for (String entry : allowedBinaries) {
            Path p = Paths.get(entry);
            String fileName = p.getFileName() != null ? p.getFileName().toString() : entry;
            if (entry.equals(cmd) || fileName.equals(cmd)) {
                if (p.isAbsolute() && Files.isRegularFile(p) && Files.isExecutable(p)) {
                    return p;
                }
                for (String dir : List.of("/usr/local/bin", "/opt/homebrew/bin", "/usr/bin", "/bin")) {
                    Path candidate = Paths.get(dir, cmd);
                    if (Files.isRegularFile(candidate) && Files.isExecutable(candidate)) {
                        return candidate;
                    }
                }
            }
        }
        return null;
    }

    private ExecutionResult runProcessBuilder(String executorMode,
                                              List<String> argv,
                                              Map<String, String> injectedEnv,
                                              int timeoutSec,
                                              Collection<String> secretsToRedact,
                                              String cmdSummary) {
        long t0 = System.currentTimeMillis();
        Process proc = null;
        try {
            ProcessBuilder pb = new ProcessBuilder(argv);
            pb.redirectErrorStream(true);
            // Zero host secret leakage: clear inherited server env completely
            Map<String, String> env = pb.environment();
            env.clear();
            env.put("PATH", "/usr/local/bin:/opt/homebrew/bin:/usr/bin:/bin");
            env.put("LANG", "C.UTF-8");
            env.put("HOME", System.getProperty("java.io.tmpdir", "/tmp"));
            if (injectedEnv != null) {
                for (Map.Entry<String, String> e : injectedEnv.entrySet()) {
                    if (e.getKey() != null && !e.getKey().isBlank() && e.getValue() != null) {
                        env.put(e.getKey(), e.getValue());
                    }
                }
            }

            proc = pb.start();
            ByteArrayOutputStream outBuf = new ByteArrayOutputStream();
            final Process startedProc = proc;
            Thread reader = new Thread(() -> {
                try (InputStream is = startedProc.getInputStream()) {
                    byte[] chunk = new byte[4096];
                    int n;
                    while ((n = is.read(chunk)) != -1) {
                        int remaining = maxOutputBytes - outBuf.size();
                        if (remaining > 0) {
                            outBuf.write(chunk, 0, Math.min(n, remaining));
                        }
                    }
                } catch (Exception ignored) {}
            }, "cli-sandbox-reader");
            reader.setDaemon(true);
            reader.start();

            boolean finished = proc.waitFor(timeoutSec, TimeUnit.SECONDS);
            boolean timedOut = !finished;
            int exitCode;
            if (timedOut) {
                proc.destroyForcibly();
                proc.waitFor(2, TimeUnit.SECONDS);
                exitCode = 124;
            } else {
                exitCode = proc.exitValue();
            }
            reader.join(1500);

            String rawOut = outBuf.toString(StandardCharsets.UTF_8);
            if (outBuf.size() >= maxOutputBytes) {
                rawOut += "\n... [IntelliHub Sandbox: output truncated at " + maxOutputBytes + " bytes]";
            }
            if (timedOut) {
                rawOut = (rawOut.isBlank() ? "" : rawOut + "\n") + "[IntelliHub Sandbox] 执行超时（超过 " + timeoutSec + " 秒），已强制终止子进程";
            }
            String redacted = redactSecrets(rawOut, secretsToRedact);
            int latency = (int) Math.max(1, System.currentTimeMillis() - t0);
            return new ExecutionResult(executorMode, exitCode, latency, timedOut, redacted, cmdSummary);
        } catch (Exception e) {
            if (proc != null) proc.destroyForcibly();
            int latency = (int) Math.max(1, System.currentTimeMillis() - t0);
            String msg = redactSecrets("沙箱执行异常：" + e.getMessage(), secretsToRedact);
            return new ExecutionResult(executorMode, 1, latency, false, msg, cmdSummary);
        }
    }

    public String redactSecrets(String text, Collection<String> secretValues) {
        if (text == null || text.isEmpty() || secretValues == null || secretValues.isEmpty()) {
            return text != null ? text : "";
        }
        String out = text;
        for (String secret : secretValues) {
            if (secret != null && secret.length() >= 4) {
                out = out.replace(secret, "******");
            }
        }
        return out;
    }

    private int resolveTimeoutSec(Map<String, Object> cfg) {
        if (cfg != null && cfg.get("timeoutSec") != null) {
            try {
                int v = Integer.parseInt(String.valueOf(cfg.get("timeoutSec")).trim());
                return Math.max(3, Math.min(120, v));
            } catch (Exception ignored) {}
        }
        return defaultTimeoutSec;
    }

    private boolean isDockerAvailable() {
        if (dockerAvailableCache != null) return dockerAvailableCache;
        try {
            Process p = new ProcessBuilder("docker", "info", "--format", "{{.ServerVersion}}")
                    .redirectErrorStream(true)
                    .start();
            boolean ok = p.waitFor(2, TimeUnit.SECONDS) && p.exitValue() == 0;
            dockerAvailableCache = ok;
            return ok;
        } catch (Exception e) {
            dockerAvailableCache = false;
            return false;
        }
    }
}
