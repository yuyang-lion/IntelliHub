package com.corp.mcp;

import com.corp.mcp.entity.CliAsset;
import com.corp.mcp.service.CliSandboxExecutor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CliSandboxExecutorTests {

    @Test
    void realSubprocessExecutesArgArrayInjectsMemoryEnvAndRedactsLeakedSecrets(@TempDir Path tmpDir) throws Exception {
        Path bin = tmpDir.resolve("crm-cli-real");
        String script = """
                #!/usr/bin/env bash
                echo "ARGS=$*"
                if [[ "${CRM_API_TOKEN:-}" == "super_secret_crm_token_9911" ]]; then
                  echo "VAULT_INJECTED=YES"
                fi
                echo "LEAK_ATTEMPT=${CRM_API_TOKEN:-}"
                echo "HOST_LEAK=${MYSQL_PASSWORD:-NONE}"
                """;
        Files.writeString(bin, script, StandardCharsets.UTF_8);
        bin.toFile().setExecutable(true);

        CliAsset cli = new CliAsset();
        cli.setCliCode("CLI006010001");
        cli.setCommandName("crm-cli");
        cli.setActiveVersion("v2.4.0");

        CliSandboxExecutor exec = new CliSandboxExecutor("AUTO", "", 10, 65536);
        CliSandboxExecutor.ExecutionResult res = exec.execute(
                cli,
                bin,
                "customer get",
                List.of("--phone", "13800138000"),
                Map.of("CRM_API_TOKEN", "super_secret_crm_token_9911"),
                Map.of("timeoutSec", 10)
        );

        assertNotNull(res);
        assertEquals("SUBPROCESS", res.executorMode());
        assertEquals(0, res.exitCode());
        assertFalse(res.timedOut());
        assertTrue(res.stdout().contains("ARGS=customer get --phone 13800138000"), "Expected exact arg array: " + res.stdout());
        assertTrue(res.stdout().contains("VAULT_INJECTED=YES"), "Vault env var must be injected into child memory");
        assertTrue(res.stdout().contains("HOST_LEAK=NONE"), "Inherited host env vars must be cleared");
        assertFalse(res.stdout().contains("super_secret_crm_token_9911"), "Leaked secret MUST be redacted from stdout!");
        assertTrue(res.stdout().contains("LEAK_ATTEMPT=******"));
    }

    @Test
    void realSubprocessEnforcesTimeoutAndKillsRunawayProcess(@TempDir Path tmpDir) throws Exception {
        Path bin = tmpDir.resolve("slow-cli");
        Files.writeString(bin, "#!/usr/bin/env bash\nsleep 12\necho SHOULD_NOT_FINISH\n", StandardCharsets.UTF_8);
        bin.toFile().setExecutable(true);

        CliAsset cli = new CliAsset();
        cli.setCliCode("CLI_SLOW");
        cli.setCommandName("slow-cli");

        CliSandboxExecutor exec = new CliSandboxExecutor("SUBPROCESS", "", 3, 65536);
        CliSandboxExecutor.ExecutionResult res = exec.execute(cli, bin, "run", List.of(), Map.of(), Map.of("timeoutSec", 3));

        assertNotNull(res);
        assertEquals("SUBPROCESS", res.executorMode());
        assertTrue(res.timedOut());
        assertEquals(124, res.exitCode());
        assertTrue(res.stdout().contains("执行超时"));
    }

    @Test
    void dockerArgvBuilderEnforcesHardenedIsolationFlagsWithoutShell() {
        CliSandboxExecutor exec = new CliSandboxExecutor("DOCKER", "", 30, 65536);
        List<String> argv = exec.buildDockerArgv(
                "registry.corp/sandbox/ops-k8s:v3.1.2",
                "/usr/local/bin/ops-k8s-cli",
                "pod logs",
                List.of("-n", "prod", "--pod", "gw-1"),
                Map.of("KUBE_TOKEN", "tok_xyz"),
                Map.of("quota", "1C / 1GB", "networkMode", "DENY_ALL")
        );

        assertEquals("docker", argv.get(0));
        assertEquals("run", argv.get(1));
        assertTrue(argv.contains("--rm"));
        assertTrue(argv.contains("--read-only"));
        assertTrue(argv.contains("--cap-drop=ALL"));
        assertTrue(argv.contains("--security-opt=no-new-privileges"));
        assertTrue(argv.contains("--pids-limit=64"));
        assertTrue(argv.contains("--network"));
        assertEquals("none", argv.get(argv.indexOf("--network") + 1));
        assertEquals("1.0", argv.get(argv.indexOf("--cpus") + 1));
        assertEquals("1g", argv.get(argv.indexOf("--memory") + 1));
        assertFalse(argv.contains("-c"), "Must NEVER invoke sh -c / bash -c");
        assertTrue(argv.contains("registry.corp/sandbox/ops-k8s:v3.1.2"));
        assertTrue(argv.contains("/usr/local/bin/ops-k8s-cli"));
        assertTrue(argv.contains("pod"));
        assertTrue(argv.contains("logs"));
    }

    @Test
    void simulatedModeReturnsNullForGracefulFallback() {
        CliAsset cli = new CliAsset();
        cli.setCliCode("CLI006010001");
        cli.setCommandName("crm-cli");

        CliSandboxExecutor sim = new CliSandboxExecutor("SIMULATED", "", 30, 65536);
        assertNull(sim.execute(cli, null, "customer get", List.of(), Map.of(), Map.of()));
    }
}
