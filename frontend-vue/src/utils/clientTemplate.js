export const DEFAULT_CLI_TEMPLATE =
  "ecp skills add {slug} --agent {client}{scopeFlag}\n# 或一键脚本安装至 {dir}\ncurl -fsSL {gatewayUrl}/skills/install.sh | bash -s -- {slug} --dir {dir}";

export const CLIENT_TYPE_OPTIONS = [
  { value: "IDE", label: "AI IDE", drawerLabel: "AI IDE (IDE)" },
  { value: "DESKTOP", label: "桌面智能体", drawerLabel: "桌面智能体 (DESKTOP)" },
  { value: "CLI", label: "CLI 工具", drawerLabel: "CLI 工具 (CLI)" },
  { value: "PLATFORM", label: "智能体平台", drawerLabel: "智能体平台 (PLATFORM)" },
];

export const TEMPLATE_VARS = [
  "{slug}",
  "{skillCode}",
  "{version}",
  "{client}",
  "{dir}",
  "{scopeFlag}",
  "{gatewayUrl}",
];

export function clientTypeLabel(type) {
  const found = CLIENT_TYPE_OPTIONS.find((x) => x.value === String(type || "").toUpperCase());
  return found ? found.label : type || "AI IDE";
}

export function resolveClientBasePath(client, installMode = "GLOBAL") {
  if (!client) {
    return installMode === "PROJECT" ? ".cursor/skills" : "~/.agents/skills";
  }
  const hasProject = Boolean(client.projectPath && client.projectPath.trim());
  if (installMode === "PROJECT" && hasProject) {
    return client.projectPath.trim();
  }
  return (client.globalPath && client.globalPath.trim()) || "~/.agents/skills";
}

export function resolveClientInstallDir(client, installMode = "GLOBAL", skillCode = "S0060100002") {
  const base = resolveClientBasePath(client, installMode);
  // Descriptive non-filesystem paths (e.g. Web workflow import) shouldn't append /{skillCode}
  if (!base.includes("/") && !base.includes("\\") && !base.startsWith(".") && !base.startsWith("~")) {
    return base;
  }
  const trimmed = base.replace(/\/+$/, "");
  return `${trimmed}/${skillCode}`;
}

export function renderClientCliSnippet(client, skill, installMode = "GLOBAL", gatewayOrigin = "") {
  const slug = skill?.slug || "@corp/contract-risk-auditor";
  const skillCode = skill?.skillCode || "S0060100002";
  const version = skill?.version || "v2.1.0";
  const clientCode = client?.clientCode || "cursor";
  const clientName = client?.name || "Cursor";
  const hasProject = Boolean(client?.projectPath && client.projectPath.trim());
  const effectiveMode = installMode === "PROJECT" && hasProject ? "PROJECT" : "GLOBAL";
  const dir = resolveClientInstallDir(client, effectiveMode, skillCode);
  const scopeFlag = effectiveMode === "PROJECT" ? " --scope project" : " --global";
  const gw = gatewayOrigin || (typeof window !== "undefined" ? window.location.origin : "http://127.0.0.1:8080");
  const tpl = client?.cliTemplate && client.cliTemplate.trim() ? client.cliTemplate.trim() : DEFAULT_CLI_TEMPLATE;

  return tpl
    .replaceAll("{slug}", slug)
    .replaceAll("{skillCode}", skillCode)
    .replaceAll("{version}", version)
    .replaceAll("{client}", clientCode)
    .replaceAll("{clientName}", clientName)
    .replaceAll("{dir}", dir)
    .replaceAll("{scopeFlag}", scopeFlag)
    .replaceAll("{gatewayUrl}", gw);
}

export function renderClientIdeSnippet(client, skill, installMode = "GLOBAL") {
  const slug = skill?.slug || "@corp/contract-risk-auditor";
  const skillCode = skill?.skillCode || "S0060100002";
  const version = skill?.version || "v2.1.0";
  const dir = resolveClientInstallDir(client, installMode, skillCode);
  return JSON.stringify(
    {
      skills: [
        {
          slug,
          version,
          client: client?.clientCode || "cursor",
          agent: client?.name || "Cursor",
          path: dir,
        },
      ],
    },
    null,
    2
  );
}

export function renderClientGitSnippet(client, skill, installMode = "GLOBAL") {
  const skillCode = skill?.skillCode || "S0060100002";
  const version = skill?.version || "v2.1.0";
  const dir = resolveClientInstallDir(client, installMode, skillCode);
  const base = resolveClientBasePath(client, installMode);
  if (!base.includes("/") && !base.includes("\\") && !base.startsWith(".") && !base.startsWith("~")) {
    return `# ${client?.name || "当前客户端"} 支持 Web 平台导入（${base}）\ngit clone https://git.corp.internal/skills/${skillCode}.git ./${skillCode}\ncd ./${skillCode} && git checkout ${version}`;
  }
  return `git clone https://git.corp.internal/skills/${skillCode}.git ${dir}\ncd ${dir} && git checkout ${version}`;
}
