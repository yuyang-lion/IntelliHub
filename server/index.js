// 企业连接器平台 · 后端服务与 MCP & Skill 网关模拟器 (Node 22 + MySQL 8.0 持久化)
import http from "node:http";
import fs from "node:fs";
import path from "node:path";
import crypto from "node:crypto";
import { fileURLToPath } from "node:url";
import { db, CATEGORIES, SKILL_CATEGORIES, CURRENT_USER, dlpMask, addAuditLog, genId, genToken, maskToken } from "./store.js";
import { mysqlDb } from "./db/mysql.js";
import { initDatabase, getDbStatus, listWorkflows, getWorkflowById, saveWorkflow, setWorkflowDefault } from "./db.js";
import { validateBpmnXml, buildChainPreview, matchWorkflowForMcp, startWorkflowForOrder, startWorkflowForSkillOrder, advanceWorkflowTask, getWorkflowTrace } from "./workflow-engine.js";
import { BPMN_XML_GLOBAL_PUBLISH, BPMN_XML_HIGHRISK_DUAL, BPMN_XML_USER_LITE, BPMN_XML_SKILL_PUBLISH } from "./bpmn-templates.js";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const WEB_DIR = path.resolve(__dirname, "../web");
const PORT = Number(process.env.PORT || 3456);

const MIME = {
  ".html": "text/html; charset=utf-8",
  ".css": "text/css; charset=utf-8",
  ".js": "application/javascript; charset=utf-8",
  ".json": "application/json; charset=utf-8",
  ".svg": "image/svg+xml",
  ".woff": "font/woff",
  ".woff2": "font/woff2",
  ".ttf": "font/ttf",
  ".eot": "application/vnd.ms-fontobject",
  ".xml": "application/xml; charset=utf-8",
  ".bpmn": "application/xml; charset=utf-8",
};

function sendJson(res, status, data) {
  res.writeHead(status, { "Content-Type": "application/json; charset=utf-8", "Access-Control-Allow-Origin": "*" });
  res.end(JSON.stringify(data));
}

function readBody(req) {
  return new Promise((resolve) => {
    let raw = "";
    req.on("data", (chunk) => (raw += chunk));
    req.on("end", () => {
      try { resolve(raw ? JSON.parse(raw) : {}); } catch { resolve({}); }
    });
  });
}

function enrichMcpForUser(mcp) {
  const subs = db.subscriptions.filter((s) => s.mcpCode === mcp.mcpCode && s.status === "ACTIVE");
  return {
    ...mcp,
    mySubscriptions: subs.map((s) => ({ ...s, tokenMasked: maskToken(s.token) })),
  };
}

function enrichSkillForUser(skill) {
  const installRecord = db.skillInstalls.find((i) => i.skillCode === skill.skillCode) || null;
  const boundMcpDetails = (skill.boundMcps || [])
    .map((code) => db.mcps.find((m) => m.mcpCode === code))
    .filter(Boolean)
    .map((m) => ({ mcpCode: m.mcpCode, nameCn: m.nameCn, nameEn: m.nameEn, invokeMode: m.invokeMode, transport: m.transport, summary: m.summary }));
  return {
    ...skill,
    installed: Boolean(installRecord),
    installRecord,
    starred: db.skillStars.includes(skill.skillCode),
    boundMcpDetails,
  };
}

const server = http.createServer(async (req, res) => {
  const urlObj = new URL(req.url, `http://localhost:${PORT}`);
  const pathname = urlObj.pathname;
  const method = req.method;

  if (method === "OPTIONS") {
    res.writeHead(204, { "Access-Control-Allow-Origin": "*", "Access-Control-Allow-Methods": "GET,POST,PUT,DELETE,OPTIONS", "Access-Control-Allow-Headers": "*" });
    return res.end();
  }

  // ===================== API: 公共上下文 =====================
  if (method === "GET" && pathname === "/api/v1/bootstrap") {
    const listedSkills = db.skills.filter((s) => s.marketStatus === "LISTED");
    return sendJson(res, 200, {
      user: CURRENT_USER,
      storageMode: mysqlDb.mode,
      categories: CATEGORIES,
      skillCategories: SKILL_CATEGORIES,
      counts: {
        totalListed: db.mcps.filter((m) => m.marketStatus === "LISTED").length,
        featured: db.mcps.filter((m) => m.marketStatus === "LISTED" && m.featured).length,
        myServices: new Set(db.subscriptions.filter((s) => s.status === "ACTIVE").map((s) => s.mcpCode)).size,
        pendingOrders: db.orders.filter((o) => o.status === "PENDING").length,
        totalSkills: listedSkills.length,
        featuredSkills: listedSkills.filter((s) => s.featured).length,
        officialSkills: listedSkills.filter((s) => s.official).length,
        mySkills: db.skillInstalls.length,
        withMcpSkills: listedSkills.filter((s) => s.boundMcps?.length > 0).length,
        totalSkillInstalls: listedSkills.reduce((acc, s) => acc + (s.installs || 0), 0),
      },
    });
  }

  // ===================== S01: Skill 连接器广场检索 =====================
  if (method === "GET" && pathname === "/api/v1/market/skills") {
    const q = (urlObj.searchParams.get("q") || "").trim().toLowerCase();
    const cat = urlObj.searchParams.get("categoryId") || "";
    const agent = urlObj.searchParams.get("agent") || "";
    const sort = urlObj.searchParams.get("sort") || "installs";
    const onlyFeatured = urlObj.searchParams.get("featured") === "true";
    const onlyMine = urlObj.searchParams.get("mine") === "true";
    const withMcp = urlObj.searchParams.get("withMcp") === "true";

    let list = db.skills.filter((s) => s.marketStatus === "LISTED");
    if (onlyFeatured) list = list.filter((s) => s.featured);
    if (onlyMine) {
      const mySet = new Set(db.skillInstalls.map((i) => i.skillCode));
      list = list.filter((s) => mySet.has(s.skillCode));
    }
    if (cat) list = list.filter((s) => s.categoryId === cat);
    if (agent) list = list.filter((s) => (s.compatibleAgents || []).includes(agent));
    if (withMcp) list = list.filter((s) => (s.boundMcps || []).length > 0);
    if (q) {
      list = list.filter((s) =>
        s.nameCn.toLowerCase().includes(q) ||
        s.slug.toLowerCase().includes(q) ||
        s.skillCode.toLowerCase().includes(q) ||
        (s.summary || "").toLowerCase().includes(q) ||
        (s.triggerDesc || "").toLowerCase().includes(q) ||
        (s.tags || []).some((t) => t.toLowerCase().includes(q))
      );
    }
    list = [...list].sort((a, b) => {
      if (sort === "stars") return (b.stars || 0) - (a.stars || 0);
      if (sort === "updated") return String(b.updatedAt || "").localeCompare(String(a.updatedAt || ""));
      return (b.installs || 0) - (a.installs || 0);
    });
    return sendJson(res, 200, { total: list.length, items: list.map(enrichSkillForUser) });
  }

  // ===================== S02: Skill 详情 / 安装 / 收藏 =====================
  const skillDetailMatch = pathname.match(/^\/api\/v1\/market\/skills\/([^/]+)$/);
  if (method === "GET" && skillDetailMatch) {
    const sk = db.skills.find((s) => s.skillCode === skillDetailMatch[1] || s.slug === decodeURIComponent(skillDetailMatch[1]));
    if (!sk) return sendJson(res, 404, { error: "SKILL_NOT_FOUND", message: "未找到该 Skill 连接器" });
    return sendJson(res, 200, enrichSkillForUser(sk));
  }

  const skillInstallMatch = pathname.match(/^\/api\/v1\/market\/skills\/([^/]+)\/install$/);
  if (method === "POST" && skillInstallMatch) {
    const sk = db.skills.find((s) => s.skillCode === skillInstallMatch[1]);
    if (!sk) return sendJson(res, 404, { error: "SKILL_NOT_FOUND" });
    const { client = "CLI", installPath } = await readBody(req);
    const shortName = sk.slug.split("/")[1] || sk.skillCode;
    let rec = db.skillInstalls.find((i) => i.skillCode === sk.skillCode);
    if (!rec) {
      rec = {
        id: genId("SKI"),
        skillCode: sk.skillCode,
        userId: CURRENT_USER.userId,
        client,
        installPath: installPath || (client === "Cursor" ? `.cursor/skills/${shortName}` : `~/.agents/skills/${shortName}`),
        installedAt: new Date().toISOString().replace("T", " ").slice(0, 16),
      };
      db.skillInstalls.unshift(rec);
      sk.installs = (sk.installs || 0) + 1;
    } else {
      rec.client = client;
      rec.installedAt = new Date().toISOString().replace("T", " ").slice(0, 16);
    }
    await mysqlDb.upsertSkill(sk).catch(() => {});
    await mysqlDb.upsertSkillInstall(rec).catch(() => {});
    const log = addAuditLog({
      mcpCode: sk.skillCode, mcpName: sk.nameCn, toolName: `skill/install (${client})`,
      caller: `${CURRENT_USER.name} (${CURRENT_USER.phoneMasked})`, agent: client,
      latencyMs: 18, status: "200 OK", reqSummary: JSON.stringify({ slug: sk.slug, client }), respSummary: JSON.stringify({ installPath: rec.installPath }),
    });
    await mysqlDb.insertAuditLog(log);
    return sendJson(res, 201, { skill: enrichSkillForUser(sk), installRecord: rec, message: `已记录安装 ${sk.slug}（${client}）` });
  }

  if (method === "DELETE" && skillInstallMatch) {
    const code = skillInstallMatch[1];
    db.skillInstalls = db.skillInstalls.filter((i) => i.skillCode !== code);
    await mysqlDb.deleteSkillInstall(code, CURRENT_USER.userId).catch(() => {});
    return sendJson(res, 200, { message: "已从「我安装的 Skills」中移除" });
  }

  const skillStarMatch = pathname.match(/^\/api\/v1\/market\/skills\/([^/]+)\/star$/);
  if (method === "POST" && skillStarMatch) {
    const sk = db.skills.find((s) => s.skillCode === skillStarMatch[1]);
    if (!sk) return sendJson(res, 404, { error: "SKILL_NOT_FOUND" });
    const idx = db.skillStars.indexOf(sk.skillCode);
    if (idx >= 0) {
      db.skillStars.splice(idx, 1);
      sk.stars = Math.max(0, (sk.stars || 1) - 1);
    } else {
      db.skillStars.push(sk.skillCode);
      sk.stars = (sk.stars || 0) + 1;
    }
    await mysqlDb.upsertSkill(sk).catch(() => {});
    return sendJson(res, 200, { skill: enrichSkillForUser(sk), message: idx >= 0 ? "已取消收藏" : "★ 收藏成功" });
  }

  if (method === "GET" && pathname === "/api/v1/skill-installs") {
    const items = db.skillInstalls.map((inst) => {
      const sk = db.skills.find((s) => s.skillCode === inst.skillCode);
      return { ...inst, skill: sk ? enrichSkillForUser(sk) : null };
    }).filter((x) => x.skill);
    return sendJson(res, 200, { items });
  }

  // 真实 Skill 一键安装脚本端点
  if (method === "GET" && pathname === "/skills/install.sh") {
    res.writeHead(200, { "Content-Type": "text/plain; charset=utf-8" });
    return res.end(`#!/usr/bin/env bash
# 企业连接器平台 · Skill 一键安装脚本 (ModelScope / Agent Skills 兼容标准)
set -euo pipefail
SLUG="\${1:-@corp/sql-insight-analyst}"
TARGET_DIR="\${HOME}/.agents/skills/\${SLUG##*/}"
mkdir -p "\${TARGET_DIR}"
echo "[ECP] Installing skill \${SLUG} into \${TARGET_DIR}..."
curl -fsSL "http://127.0.0.1:${PORT}/api/v1/market/skills/\$(python3 -c "import urllib.parse,sys;print(urllib.parse.quote(sys.argv[1],safe=''))" "\${SLUG}")" > "\${TARGET_DIR}/manifest.json"
echo "[ECP] Done! Restart Cursor / Claude Code / Antigravity to activate \${SLUG}."
`);
  }

  // ===================== C08: Skill 资产与生命周期管理 =====================
  if (method === "GET" && pathname === "/api/v1/console/skills") {
    return sendJson(res, 200, { items: db.skills.map(enrichSkillForUser) });
  }

  if (method === "POST" && pathname === "/api/v1/console/skills") {
    const body = await readBody(req);
    const skillCode = `S00601${String(10000 + db.skills.length + 1).slice(-5)}`;
    const isDraft = body.action === "DRAFT";
    const slug = (body.slug || `@corp/custom-skill-${db.skills.length + 1}`).trim();
    const skillMd = body.skillMd || `---\nname: ${slug.split("/")[1] || "custom-skill"}\nslug: "${slug}"\nversion: ${body.version || "1.0.0"}\n---\n\n# ${body.nameCn || "新企业 Skill"}\n1. 按企业规范执行任务。`;
    const digest = crypto.createHash("sha256").update(skillMd).digest("hex");
    const cat = SKILL_CATEGORIES.find((c) => c.id === body.categoryId) || SKILL_CATEGORIES[0];
    const newSkill = {
      skillCode,
      slug,
      nameCn: body.nameCn || "新发布企业 Skill 连接器",
      orgName: CURRENT_USER.orgName,
      author: CURRENT_USER.name,
      categoryId: cat.id,
      categoryName: cat.name,
      version: body.version || "v1.0.0",
      license: "Enterprise Internal",
      featured: false,
      official: true,
      status: isDraft ? "DRAFT" : "PUBLISHING",
      marketStatus: "UNLISTED",
      installs: 0,
      stars: 0,
      updatedAt: new Date().toISOString().slice(0, 10),
      iconText: (body.nameCn || "技").slice(0, 1),
      iconBg: "#EDE9FE",
      iconColor: "#6D28D9",
      summary: body.summary || "企业内部注册的标准 Skill 连接器资产。",
      triggerDesc: body.triggerDesc || "当用户提出相关业务需求时自动激活。",
      tags: body.tags?.length ? body.tags : ["企业规范", ...(body.boundMcps?.length ? ["MCP联动"] : [])],
      compatibleAgents: body.compatibleAgents?.length ? body.compatibleAgents : ["Cursor", "Claude Code", "Antigravity"],
      boundMcps: body.boundMcps || [],
      securityScan: {
        status: "PASSED",
        engine: "磐舟 Skill 安全扫描引擎 v3.2",
        promptInjectionRisk: "0 高危",
        scriptRisk: "0 越权命令",
        sha256: `${digest.slice(0, 16)}...${digest.slice(-4)}`,
        scannedAt: new Date().toISOString().replace("T", " ").slice(0, 16),
      },
      versions: [{ version: body.version || "v1.0.0", date: new Date().toISOString().slice(0, 10), notes: "首次创建提交" }],
      files: [{ path: "SKILL.md", type: "markdown", size: `${(Buffer.byteLength(skillMd, "utf8") / 1024).toFixed(1)} KB`, content: skillMd }],
    };
    db.skills.unshift(newSkill);
    await mysqlDb.upsertSkill(newSkill).catch(() => {});

    if (!isDraft) {
      const order = {
        orderNo: genId("SKP"),
        orderType: "SKILL_PUBLISH",
        title: `Skill 发布与安全扫描审核 · ${newSkill.nameCn}`,
        skillCode,
        mcpCode: skillCode,
        applicantId: "u_provider_demo",
        applicantName: CURRENT_USER.name,
        orgCode: CURRENT_USER.orgCode,
        status: "PENDING",
        createdAt: new Date().toISOString().replace("T", " ").slice(0, 16),
        reason: `已完成磐舟 Skill 安全扫描（0 高危 · SHA256: ${newSkill.securityScan.sha256}），申请上架至企业 Skill 广场。`,
      };
      db.orders.unshift(order);
      const wfRun = await startWorkflowForSkillOrder({ skill: newSkill, order, user: CURRENT_USER, triggerEvent: "SKILL_PUBLISH" });
      return sendJson(res, 201, {
        skill: newSkill,
        order,
        workflow: wfRun?.workflow ? { name: wfRun.workflow.name, version: wfRun.workflow.version, matchedBy: wfRun.matchedBy } : null,
        message: `Skill ${skillCode} 已触发 BPMN 2.0 审批流「${wfRun?.workflow?.name || "默认流程"}」（单号 ${order.orderNo}）`,
      });
    }
    return sendJson(res, 201, { skill: newSkill, message: `Skill ${skillCode} 已保存为草稿` });
  }

  const skillActMatch = pathname.match(/^\/api\/v1\/console\/skills\/([^/]+)\/(publish|list|unlist|toggle-featured)$/);
  if (method === "POST" && skillActMatch) {
    const [, code, act] = skillActMatch;
    const sk = db.skills.find((s) => s.skillCode === code);
    if (!sk) return sendJson(res, 404, { error: "SKILL_NOT_FOUND" });
    if (act === "publish") {
      sk.status = "PUBLISHING";
      const order = {
        orderNo: genId("SKP"), orderType: "SKILL_PUBLISH",
        title: `Skill 发布与安全扫描审核 · ${sk.nameCn}`, skillCode: code, mcpCode: code,
        applicantId: "u_provider_demo", applicantName: CURRENT_USER.name, orgCode: "00601",
        status: "PENDING", createdAt: new Date().toISOString().replace("T", " ").slice(0, 16),
        reason: "磐舟安全扫描 0 高危，申请上架至 Skill 广场。",
      };
      db.orders.unshift(order);
      const wfRun = await startWorkflowForSkillOrder({ skill: sk, order, user: CURRENT_USER, triggerEvent: "SKILL_PUBLISH" });
      await mysqlDb.upsertSkill(sk).catch(() => {});
      return sendJson(res, 200, { skill: sk, order, message: `已按 BPMN 2.0 流程「${wfRun?.workflow?.name || "默认流程"}」发起审批单 ${order.orderNo}` });
    }
    if (act === "list") { sk.status = "PUBLISHED"; sk.marketStatus = "LISTED"; }
    if (act === "unlist") { sk.marketStatus = "UNLISTED"; }
    if (act === "toggle-featured") { sk.featured = !sk.featured; }
    await mysqlDb.upsertSkill(sk).catch(() => {});
    return sendJson(res, 200, { skill: sk, message: act === "list" ? "已上架至 Skill 广场" : act === "unlist" ? "已从 Skill 广场下架" : sk.featured ? "已设为精选 Skill" : "已取消精选标记" });
  }

  // ===================== P01: 广场检索 =====================
  if (method === "GET" && pathname === "/api/v1/market/mcps") {
    const q = (urlObj.searchParams.get("q") || "").trim().toLowerCase();
    const cat = urlObj.searchParams.get("categoryId") || "";
    const mode = urlObj.searchParams.get("invokeMode") || "";
    const proto = urlObj.searchParams.get("transport") || "";
    const onlyFeatured = urlObj.searchParams.get("featured") === "true";
    const onlyMine = urlObj.searchParams.get("mine") === "true";

    let list = db.mcps.filter((m) => m.marketStatus === "LISTED");
    if (onlyFeatured) list = list.filter((m) => m.featured);
    if (onlyMine) {
      const mineCodes = new Set(db.subscriptions.filter((s) => s.status === "ACTIVE").map((s) => s.mcpCode));
      list = list.filter((m) => mineCodes.has(m.mcpCode));
    }
    if (cat) list = list.filter((m) => m.categoryId === cat);
    if (mode) list = list.filter((m) => m.invokeMode === mode);
    if (proto) list = list.filter((m) => m.transport.includes(proto));
    if (q) {
      list = list.filter((m) =>
        m.nameCn.toLowerCase().includes(q) ||
        m.nameEn.toLowerCase().includes(q) ||
        m.mcpCode.toLowerCase().includes(q) ||
        m.summary.toLowerCase().includes(q) ||
        m.tools.some((t) => t.toolName.toLowerCase().includes(q) || t.toolCnName.toLowerCase().includes(q))
      );
    }
    return sendJson(res, 200, { total: list.length, items: list.map(enrichMcpForUser) });
  }

  // ===================== P02: 服务详情 =====================
  const detailMatch = pathname.match(/^\/api\/v1\/market\/mcps\/([^/]+)$/);
  if (method === "GET" && detailMatch) {
    const mcp = db.mcps.find((m) => m.mcpCode === detailMatch[1]);
    if (!mcp) return sendJson(res, 404, { error: "MCP_NOT_FOUND" });
    return sendJson(res, 200, enrichMcpForUser(mcp));
  }

  // ===================== P02-M3: 自助试用 =====================
  if (method === "POST" && pathname === "/api/v1/subscriptions/trial") {
    const { mcpCode } = await readBody(req);
    const mcp = db.mcps.find((m) => m.mcpCode === mcpCode);
    if (!mcp || !mcp.trialEnabled) return sendJson(res, 400, { error: "TRIAL_NOT_SUPPORTED", message: "该服务不支持自助试用" });
    const existing = db.subscriptions.find((s) => s.mcpCode === mcpCode && s.grantType === "TRIAL" && s.status === "ACTIVE");
    if (existing) {
      if (existing.remainingQuota <= 0) {
        return sendJson(res, 429, { error: "MCP_TRIAL_QUOTA_EXCEEDED", message: "本轮试用次数已用尽，请等待到期后再次申请或申请正式授权" });
      }
      return sendJson(res, 200, { subscription: existing, message: "您已有生效中的试用授权" });
    }
    const sub = {
      id: genId("SUB"),
      mcpCode,
      grantType: "TRIAL",
      appCode: null,
      appName: "当前个人试用",
      userId: CURRENT_USER.userId,
      allowedTools: mcp.tools.filter((t) => t.riskLevel !== "HIGH_RISK").map((t) => t.toolName),
      token: genToken("mcp_trial_"),
      remainingQuota: mcp.trialQuota || 25,
      totalQuota: mcp.trialQuota || 25,
      expireAt: new Date(Date.now() + (mcp.trialHours || 2) * 3600 * 1000).toISOString(),
      status: "ACTIVE",
    };
    db.subscriptions.unshift(sub);
    return sendJson(res, 201, { subscription: sub, message: "自助试用开通成功" });
  }

  // ===================== P02-M2: 申请正式授权 =====================
  if (method === "POST" && pathname === "/api/v1/subscriptions/formal") {
    const { mcpCode, appCode, allowedTools, expireMonths, reason, approvalMode } = await readBody(req);
    const mcp = db.mcps.find((m) => m.mcpCode === mcpCode);
    const app = db.apps.find((a) => a.appCode === appCode);
    if (!mcp || !app) return sendJson(res, 400, { error: "INVALID_PARAMS", message: "请选择有效的服务与应用" });

    if (approvalMode === "SMS_FAST") {
      const sub = {
        id: genId("SUB"),
        mcpCode,
        grantType: "FORMAL",
        appCode,
        appName: app.appName,
        userId: CURRENT_USER.userId,
        allowedTools: allowedTools?.length ? allowedTools : mcp.tools.map((t) => t.toolName),
        token: genToken("mcp_live_"),
        graceOldToken: null,
        graceExpireAt: null,
        expireAt: `2027-12-04`,
        status: "ACTIVE",
      };
      db.subscriptions.unshift(sub);
      return sendJson(res, 201, { fastApproved: true, subscription: sub, message: "短信核验通过，正式授权已即时生效" });
    }

    const order = {
      orderNo: genId("MAU"),
      orderType: "SUBSCRIBE",
      title: `正式授权审批 · ${mcp.nameCn} → ${app.appName}`,
      mcpCode,
      appCode,
      allowedTools: allowedTools?.length ? allowedTools : mcp.tools.map((t) => t.toolName),
      expireMonths: expireMonths || 12,
      applicantId: "u_external_req", // 模拟他人提交以便当前管理员在 C04 体验审批
      applicantName: `${CURRENT_USER.name} (${app.appName})`,
      orgCode: app.orgCode,
      status: "PENDING",
      createdAt: new Date().toISOString().replace("T", " ").slice(0, 16),
      reason: reason || "业务系统接入 MCP 工具能力",
    };
    db.orders.unshift(order);
    return sendJson(res, 201, { fastApproved: false, order, message: `授权工单 ${order.orderNo} 已提交，请在 C04 审批工作台审批` });
  }

  // ===================== P05: 我的服务 & 密钥轮换/吊销 =====================
  if (method === "GET" && pathname === "/api/v1/subscriptions") {
    const items = db.subscriptions.map((s) => {
      const mcp = db.mcps.find((m) => m.mcpCode === s.mcpCode);
      return { ...s, mcpName: mcp?.nameCn || s.mcpCode, invokeMode: mcp?.invokeMode || "REMOTE", tokenMasked: maskToken(s.token) };
    });
    return sendJson(res, 200, { items });
  }

  const rotateMatch = pathname.match(/^\/api\/v1\/subscriptions\/([^/]+)\/rotate$/);
  if (method === "POST" && rotateMatch) {
    const sub = db.subscriptions.find((s) => s.id === rotateMatch[1]);
    if (!sub) return sendJson(res, 404, { error: "NOT_FOUND" });
    sub.graceOldToken = sub.token;
    sub.graceExpireAt = new Date(Date.now() + 24 * 3600 * 1000).toISOString();
    sub.token = genToken("mcp_live_");
    return sendJson(res, 200, { subscription: sub, newPlainToken: sub.token, message: "密钥轮换成功，旧密钥保留 24 小时平滑过渡期" });
  }

  const revokeMatch = pathname.match(/^\/api\/v1\/subscriptions\/([^/]+)\/revoke$/);
  if (method === "POST" && revokeMatch) {
    const sub = db.subscriptions.find((s) => s.id === revokeMatch[1]);
    if (!sub) return sendJson(res, 404, { error: "NOT_FOUND" });
    sub.status = "REVOKED";
    sub.graceOldToken = null;
    return sendJson(res, 200, { subscription: sub, message: "凭证已立即吊销并同步网关生效" });
  }

  // ===================== P03: 工具在线测试 (Inspector) & MCP Gateway 核心逻辑 =====================
  if (method === "POST" && pathname === "/api/v1/inspector/invoke") {
    const { mcpCode, subscriptionId, toolName, arguments: args, hitlConfirmed } = await readBody(req);
    const mcp = db.mcps.find((m) => m.mcpCode === mcpCode);
    const sub = db.subscriptions.find((s) => s.id === subscriptionId && s.status === "ACTIVE");
    if (!mcp || !sub) return sendJson(res, 401, { error: "MCP_AUTH_REQUIRED", message: "未找到有效授权凭证" });
    const tool = mcp.tools.find((t) => t.toolName === toolName);
    if (!tool) return sendJson(res, 404, { error: "TOOL_NOT_FOUND" });

    // ACL 校验 (Tool 级权限)
    if (sub.allowedTools && !sub.allowedTools.includes(toolName)) {
      const log = addAuditLog({ mcpCode, mcpName: mcp.nameCn, toolName, caller: sub.appName, agent: "Tool Inspector", latencyMs: 8, status: "403 越权拦截", reqSummary: dlpMask(args), respSummary: '{"error":"MCP_TOOL_FORBIDDEN"}' });
      return sendJson(res, 403, { error: "MCP_TOOL_FORBIDDEN", message: `当前凭证未获授权调用工具 ${toolName}`, messageId: log.messageId });
    }
    // 试用次数校验
    if (sub.grantType === "TRIAL") {
      if (sub.remainingQuota <= 0) {
        return sendJson(res, 429, { error: "MCP_TRIAL_QUOTA_EXCEEDED", message: "试用次数已耗尽 (0/25)，请申请正式授权" });
      }
      sub.remainingQuota -= 1;
    }
    // 高危 HITL 拦截
    if (tool.riskLevel === "HIGH_RISK" && !hitlConfirmed) {
      const log = addAuditLog({ mcpCode, mcpName: mcp.nameCn, toolName, caller: sub.appName, agent: "Tool Inspector", latencyMs: 11, status: "403 HITL拦截", reqSummary: dlpMask(args), respSummary: '{"error":"MCP_HITL_REQUIRED"}' });
      return sendJson(res, 403, { error: "MCP_HITL_REQUIRED", message: "检测到高危资金/写操作工具，需要人工二次确认（HITL）后放行", messageId: log.messageId });
    }

    const latencyMs = Math.floor(45 + Math.random() * 140);
    const responsePayload = { ...(tool.mockResponse || { status: "ok" }), echoedArgs: JSON.parse(dlpMask(args || {})), timestamp: new Date().toISOString() };
    const log = addAuditLog({
      mcpCode, mcpName: mcp.nameCn, toolName,
      caller: sub.grantType === "TRIAL" ? `${CURRENT_USER.phoneMasked} (试用)` : `${sub.appCode} · ${sub.appName}`,
      agent: "Tool Inspector", latencyMs, status: "200 OK",
      reqSummary: dlpMask(args || {}), respSummary: dlpMask(responsePayload),
    });
    return sendJson(res, 200, { statusCode: 200, latencyMs, messageId: log.messageId, remainingQuota: sub.remainingQuota, result: responsePayload });
  }

  // ===================== P04: AI 实验场对话 (MCP + Skill 双引擎协同) =====================
  if (method === "POST" && pathname === "/api/v1/playground/chat") {
    const { prompt, model, mcpCodes = [], skillCodes = [], hitlConfirmed = false } = await readBody(req);
    const pLower = (prompt || "").toLowerCase();
    const mountedSkills = db.skills.filter((s) => skillCodes.includes(s.skillCode));
    const activeSkill = mountedSkills[0] || null;
    const activatedSkill = activeSkill
      ? {
          skillCode: activeSkill.skillCode,
          slug: activeSkill.slug,
          nameCn: activeSkill.nameCn,
          version: activeSkill.version,
          steps: [
            `已加载 L1/L2 指令：${activeSkill.slug}/SKILL.md`,
            activeSkill.files.length > 1 ? `渐进式披露引用：${activeSkill.files.slice(1).map((f) => f.path).join("、")}` : "已应用企业规范与安全护栏检查清单",
            activeSkill.boundMcps?.length ? `已协同调度绑定 MCP：${activeSkill.boundMcps.join(", ")}` : "纯知识与 SOP 规范推理模式",
          ],
        }
      : null;

    // 识别高危调账意图
    if ((pLower.includes("调账") || pLower.includes("退费")) && mcpCodes.includes("M0060100021") && !hitlConfirmed) {
      addAuditLog({ mcpCode: "M0060100021", mcpName: "综合业务查询办理 MCP", toolName: "account-balance-adjust", caller: CURRENT_USER.phoneMasked, agent: `实验场(${model})`, latencyMs: 14, status: "403 HITL拦截", reqSummary: dlpMask({ prompt }), respSummary: '{"action":"AWAIT_HITL"}' });
      return sendJson(res, 200, {
        hitlRequired: true,
        activatedSkill,
        toolCall: { mcpCode: "M0060100021", mcpName: "综合业务查询办理 MCP", toolName: "account-balance-adjust", arguments: { ServiceNumber: "138****8000", AmountYuan: 200, Reason: "用户请求退费调账" } },
        reply: "检测到需要调用高危资金工具 `account-balance-adjust`，网关已挂起本次调用，请确认是否放行。",
      });
    }
    // 识别图表生成意图
    if ((pLower.includes("柱状图") || pLower.includes("图表") || pLower.includes("统计") || pLower.includes("洞察") || pLower.includes("报告")) && mcpCodes.includes("M0060100045")) {
      const log = addAuditLog({ mcpCode: "M0060100045", mcpName: "智能图表处理 MCP", toolName: "generate_bar_chart", caller: CURRENT_USER.phoneMasked, agent: `实验场(${model})`, latencyMs: 186, status: "200 OK", reqSummary: dlpMask({ prompt, skills: skillCodes }), respSummary: '{"chartType":"bar"}' });
      return sendJson(res, 200, {
        activatedSkill,
        toolCall: { mcpName: "智能图表处理 MCP", toolName: "generate_bar_chart", latencyMs: 186, status: "SUCCESS", messageId: log.messageId, arguments: { title: "2026 核心业务线连接器调用量对比", unit: "万次" }, result: { status: "success", chartType: "bar" } },
        chart: {
          title: "各核心业务线连接器月均调用量对比（万次）",
          bars: [
            { label: "智慧办公协同", value: 146.7, color: "#1677FF" },
            { label: "营销业务支撑", value: 118.2, color: "#7C3AED" },
            { label: "云网运维排障", value: 89.5, color: "#10B981" },
            { label: "数据可视化分析", value: 67.4, color: "#0EA5E9" },
          ],
        },
        reply: `${activeSkill ? `已按 Skill **${activeSkill.nameCn}**（\`${activeSkill.slug}\`）标准作业流完成指标校验，并` : ""}通过模型 **${model}** 调用「智能图表处理 MCP」完成数据可视化渲染（链路 ID: \`${log.messageId}\`）。`,
      });
    }
    // 默认调用第一个已挂载 MCP
    const targetMcp = db.mcps.find((m) => mcpCodes.includes(m.mcpCode));
    if (targetMcp && targetMcp.tools.length) {
      const tool = targetMcp.tools[0];
      const lat = Math.floor(80 + Math.random() * 120);
      const log = addAuditLog({ mcpCode: targetMcp.mcpCode, mcpName: targetMcp.nameCn, toolName: tool.toolName, caller: CURRENT_USER.phoneMasked, agent: `实验场(${model})`, latencyMs: lat, status: "200 OK", reqSummary: dlpMask(tool.requestExample || { prompt }), respSummary: dlpMask(tool.mockResponse || { ok: true }) });
      return sendJson(res, 200, {
        activatedSkill,
        toolCall: { mcpName: targetMcp.nameCn, toolName: tool.toolName, latencyMs: lat, status: "SUCCESS", messageId: log.messageId, arguments: tool.requestExample || { query: prompt }, result: tool.mockResponse || { status: "ok" } },
        reply: hitlConfirmed
          ? `已收到人工确认令牌，高危工具执行完成！返回结果已同步记录至全链路审计中心（\`${log.messageId}\`）。`
          : `${activeSkill ? `已激活 Skill「${activeSkill.nameCn}」并` : ""}调用「${targetMcp.nameCn}」的 \`${tool.toolName}\` 工具完成执行，详细返回结果见上方卡片。`,
      });
    }
    if (activatedSkill) {
      return sendJson(res, 200, {
        activatedSkill,
        reply: `已激活 Skill「${activeSkill.nameCn}」（\`${activeSkill.slug}\`），模型 **${model}** 已按 \`SKILL.md\` 规范工作流完成推理与合规检查。如需调用企业业务系统工具，可在左侧同时挂载 Remote MCP。`,
      });
    }
    return sendJson(res, 200, { reply: `当前未挂载 Skill 或 Remote MCP，模型 **${model}** 以纯对话模式回复：请在左侧勾选挂载 Skill 或 MCP 连接器后体验双引擎协同。` });
  }

  // ===================== C01: 机构与应用管理 =====================
  if (method === "GET" && pathname === "/api/v1/console/orgs-apps") {
    return sendJson(res, 200, { orgs: db.orgs, apps: db.apps });
  }
  if (method === "POST" && pathname === "/api/v1/console/apps") {
    const body = await readBody(req);
    const appCode = `${body.orgCode || "00601"}${String(db.apps.length + 101).slice(-3)}`;
    const app = { appCode, orgCode: body.orgCode || "00601", appName: body.appName, gateway: body.gateway || "集团AMG · 呼池双活", maxQps: Number(body.maxQps || 300), timeoutMs: Number(body.timeoutMs || 15000), keyAdmin: body.keyAdmin || "张伟 (138****8001)", status: "CREATED" };
    db.apps.unshift(app);
    return sendJson(res, 201, { app, message: `应用 ${appCode} 创建成功` });
  }

  // ===================== C02: MCP 服务管理 & 注册 & 自动探测 =====================
  if (method === "GET" && pathname === "/api/v1/console/mcps") {
    return sendJson(res, 200, { items: db.mcps });
  }
  if (method === "POST" && pathname === "/api/v1/console/mcps/probe-tools") {
    const { endpoint } = await readBody(req);
    return sendJson(res, 200, {
      endpoint,
      tools: [
        { toolName: "auto_probed_query", toolCnName: "自动探测查询工具", riskLevel: "READ_ONLY", desc: `由网关从 ${endpoint || "后端服务"} 自动探测拉取的标准查询工具`, inputSchema: { type: "object", required: ["id"], properties: { id: { type: "string", description: "业务主键ID", default: "10001" } } }, requestExample: { id: "10001" }, mockResponse: { code: "0000", data: { status: "active" } } },
        { toolName: "auto_probed_update", toolCnName: "自动探测状态更新", riskLevel: "WRITE", desc: "由网关自动探测拉取的写操作工具", inputSchema: { type: "object", required: ["id", "state"], properties: { id: { type: "string", description: "业务ID" }, state: { type: "string", description: "目标状态" } } }, requestExample: { id: "10001", state: "DONE" }, mockResponse: { code: "0000", updated: true } },
      ],
    });
  }
  if (method === "POST" && pathname === "/api/v1/console/mcps") {
    const body = await readBody(req);
    const mcpCode = `M${(body.appCode || "00601001").slice(0, 5)}${String(10000 + db.mcps.length + 1).slice(-5)}`;
    const isDraft = body.action === "DRAFT";
    const newMcp = {
      mcpCode,
      appCode: body.appCode || "00601001",
      orgName: "信息技术中心 · 能力运营",
      nameEn: body.nameEn || `custom-mcp-${db.mcps.length + 1}`,
      nameCn: body.nameCn || "新注册企业 MCP 服务",
      invokeMode: body.invokeMode || "REMOTE",
      transport: body.invokeMode === "LOCAL" ? ["STDIO"] : (body.transport || ["STREAMABLE_HTTP"]),
      authMode: body.authMode || "OAUTH21_OR_BEARER",
      identityMode: body.identityMode || "OBO_TOKEN_EXCHANGE",
      categoryId: body.categoryId || "ai",
      categoryName: CATEGORIES.find((c) => c.id === body.categoryId)?.name || "AI 智能与大模型",
      tags: body.tags || ["自研能力"],
      featured: false,
      health: "HEALTHY",
      status: isDraft ? "DRAFT" : "CREATED",
      marketStatus: "UNLISTED",
      trialEnabled: body.invokeMode !== "LOCAL" && body.trialEnabled !== false,
      trialHours: Number(body.trialHours || 2),
      trialQuota: Number(body.trialQuota || 25),
      endpoint: body.endpoint || `https://mcp-${mcpCode.toLowerCase()}.app.corp.internal:8443/mcp`,
      timeoutMs: Number(body.timeoutMs || 15000),
      maxQps: Number(body.maxQps || 300),
      updatedAt: new Date().toISOString().slice(0, 10),
      iconText: (body.nameCn || "新").slice(0, 1),
      iconBg: "#DBEAFE",
      iconColor: "#1D4ED8",
      summary: body.summary || "企业内部注册的标准 MCP 服务能力。",
      usageMd: body.usageMd || "申请授权后即可接入企业 MCP 网关调用。",
      docs: [],
      tools: body.tools?.length ? body.tools : [{ toolName: "default_tool", toolCnName: "默认工具", riskLevel: "READ_ONLY", desc: "标准工具", inputSchema: { type: "object", properties: {} }, mockResponse: { ok: true } }],
    };
    db.mcps.unshift(newMcp);
    if (!isDraft && body.submitApproval !== false) {
      newMcp.status = "PUBLISHING";
      const order = {
        orderNo: genId("MPB"),
        orderType: "PUBLISH_VERIFY",
        title: `创建与发布审批 · ${newMcp.nameCn}`,
        mcpCode,
        applicantId: "u_provider_demo",
        applicantName: CURRENT_USER.name,
        orgCode: (newMcp.appCode || "00601").slice(0, 5),
        status: "PENDING",
        createdAt: new Date().toISOString().replace("T", " ").slice(0, 16),
        probeReport: null,
        impactedApps: [],
      };
      db.orders.unshift(order);
      const wfRun = await startWorkflowForOrder({ mcp: newMcp, order, user: CURRENT_USER, triggerEvent: "MCP_CREATE_PUBLISH" });
      return sendJson(res, 201, {
        mcp: newMcp,
        order,
        workflow: wfRun?.workflow ? { id: wfRun.workflow.id, name: wfRun.workflow.name, version: wfRun.workflow.version, matchedBy: wfRun.matchedBy } : null,
        message: `MCP 服务 ${mcpCode} 已创建，已自动匹配 BPMN 流程「${wfRun?.workflow?.name || "默认流"}」并生成审批单 ${order.orderNo}`,
      });
    }
    return sendJson(res, 201, { mcp: newMcp, message: isDraft ? "已保存为草稿" : `MCP 服务 ${mcpCode} 创建成功` });
  }

  // MCP 状态快捷流转（发布 / 上架 / 下架 / 精选切换）
  const mcpActionMatch = pathname.match(/^\/api\/v1\/console\/mcps\/([^/]+)\/(publish|list|unlist|toggle-featured)$/);
  if (method === "POST" && mcpActionMatch) {
    const [, code, action] = mcpActionMatch;
    const mcp = db.mcps.find((m) => m.mcpCode === code);
    if (!mcp) return sendJson(res, 404, { error: "NOT_FOUND" });
    if (action === "publish") {
      mcp.status = "PUBLISHING";
      const order = { orderNo: genId("MPB"), orderType: "PUBLISH_VERIFY", title: `发布与连通性验证 · ${mcp.nameCn}`, mcpCode: code, applicantId: "u_provider_demo", applicantName: CURRENT_USER.name, orgCode: (mcp.appCode || "00601").slice(0, 5), status: "PENDING", createdAt: new Date().toISOString().replace("T", " ").slice(0, 16), probeReport: null, impactedApps: [] };
      db.orders.unshift(order);
      const wfRun = await startWorkflowForOrder({ mcp, order, user: CURRENT_USER, triggerEvent: "MCP_CREATE_PUBLISH" });
      return sendJson(res, 200, { mcp, order, message: `已提交发布单 ${order.orderNo}（匹配流程：${wfRun?.workflow?.name || "默认流"}），请前往 C04 完成审批` });
    }
    if (action === "list") {
      mcp.marketStatus = "LISTED";
      return sendJson(res, 200, { mcp, message: "已上架至 MCP 广场" });
    }
    if (action === "unlist") {
      mcp.marketStatus = "UNLISTED";
      return sendJson(res, 200, { mcp, message: "已从 MCP 广场下架" });
    }
    if (action === "toggle-featured") {
      mcp.featured = !mcp.featured;
      return sendJson(res, 200, { mcp, message: mcp.featured ? "已标记为精选能力" : "已取消精选标记" });
    }
  }

  // ===================== C03: 存量 API 零代码封装 =====================
  if (method === "GET" && pathname === "/api/v1/console/legacy-apis") {
    return sendJson(res, 200, { items: db.legacyApis });
  }
  if (method === "POST" && pathname === "/api/v1/console/wrappers") {
    const { nameEn, nameCn, wrapMode, apiCodes = [] } = await readBody(req);
    const chosen = db.legacyApis.filter((a) => apiCodes.includes(a.apiCode));
    if (!chosen.length) return sendJson(res, 400, { error: "NO_API_SELECTED", message: "请至少选择一个存量 API" });
    const mcpCode = `M00601${String(10000 + db.mcps.length + 1).slice(-5)}`;
    const wrapped = {
      mcpCode,
      appCode: "00601001",
      orgName: "信息技术中心 · 网关零代码托管",
      nameEn: nameEn || `wrapped-api-${db.mcps.length + 1}`,
      nameCn: nameCn || `零代码封装 · ${chosen[0].cnName}`,
      invokeMode: "REMOTE",
      transport: ["STREAMABLE_HTTP"],
      authMode: "OAUTH21_OR_BEARER",
      identityMode: "OBO_TOKEN_EXCHANGE",
      categoryId: "marketing",
      categoryName: "业务与营销支撑",
      tags: [wrapMode === "GATEWAY_PROXY" ? "网关零代码托管" : "标准引擎制品"],
      featured: false,
      health: "HEALTHY",
      status: "PUBLISHED",
      marketStatus: "LISTED",
      trialEnabled: true,
      trialHours: 2,
      trialQuota: 25,
      endpoint: `https://mcp-proxy.corp.internal/v1/${mcpCode}/mcp`,
      timeoutMs: 15000,
      maxQps: 500,
      updatedAt: new Date().toISOString().slice(0, 10),
      iconText: "封",
      iconBg: "#E0E7FF",
      iconColor: "#4338CA",
      summary: `通过零代码封装引擎将 ${chosen.length} 个存量网关 API 直接转为标准 Streamable HTTP MCP 服务。`,
      usageMd: "由 MCP Gateway 自动完成 JSON-RPC 到 REST HTTP 协议转换，零代码改动。",
      docs: [],
      tools: chosen.map((a) => ({
        toolName: a.defaultTool,
        toolCnName: a.cnName,
        riskLevel: a.risk,
        desc: `[API ${a.apiCode}:${a.version}] ${a.desc}`,
        inputSchema: { type: "object", required: ["queryKey"], properties: { queryKey: { type: "string", description: "业务查询参数", default: "CUST_001" } } },
        requestExample: { queryKey: "CUST_001" },
        mockResponse: { apiRef: `${a.apiCode}:${a.version}`, code: "0000", message: "网关协议转换调用成功" },
      })),
    };
    db.mcps.unshift(wrapped);
    return sendJson(res, 201, { mcp: wrapped, message: `封装成功！已自动生成托管 MCP ${mcpCode} 并同步至广场` });
  }

  // ===================== C04: 审批与一键连通性验证 + BPMN 2.0 进度轨迹 =====================
  if (method === "GET" && pathname === "/api/v1/console/orders") {
    const enriched = await Promise.all(db.orders.map(async (o) => {
      const trace = await getWorkflowTrace(o.orderNo);
      return trace
        ? {
            ...o,
            workflowName: trace.processName,
            workflowVersion: trace.processVersion,
            currentNodeName: trace.currentNodes?.map((n) => n.name).join(" / ") || (trace.status === "APPROVED" ? "全部通过" : trace.status),
          }
        : o;
    }));
    return sendJson(res, 200, { items: enriched });
  }
  const traceMatch = pathname.match(/^\/api\/v1\/console\/orders\/([^/]+)\/workflow-trace$/);
  if (method === "GET" && traceMatch) {
    const trace = await getWorkflowTrace(traceMatch[1]);
    return sendJson(res, 200, { trace });
  }
  const verifyMatch = pathname.match(/^\/api\/v1\/console\/orders\/([^/]+)\/verify$/);
  if (method === "POST" && verifyMatch) {
    const order = db.orders.find((o) => o.orderNo === verifyMatch[1]);
    if (!order) return sendJson(res, 404, { error: "NOT_FOUND" });
    order.probeReport = {
      passed: true,
      checkedAt: new Date().toISOString().replace("T", " ").slice(0, 19),
      steps: [
        { step: "1. DNS / TCP / TLS 1.3 证书握手", ok: true, latencyMs: 18, detail: "RSA-2048 证书有效至 2027-08-19" },
        { step: "2. MCP initialize 协议握手", ok: true, latencyMs: 24, detail: "Protocol 2025-03-26 · Streamable HTTP" },
        { step: "3. MCP ping 心跳检测", ok: true, latencyMs: 9, detail: "Pong OK" },
        { step: "4. tools/list 契约一致性校验", ok: true, latencyMs: 31, detail: "探测工具与申报 Schema 100% 匹配" },
      ],
    };
    return sendJson(res, 200, { order, message: "4 步网关连通性探测全部通过" });
  }

  const decMatch = pathname.match(/^\/api\/v1\/console\/orders\/([^/]+)\/decision$/);
  if (method === "POST" && decMatch) {
    const { decision, comment, setFeatured } = await readBody(req);
    const order = db.orders.find((o) => o.orderNo === decMatch[1]);
    if (!order) return sendJson(res, 404, { error: "NOT_FOUND" });
    const mcp = db.mcps.find((m) => m.mcpCode === order.mcpCode);
    const skill = order.orderType === "SKILL_PUBLISH" ? db.skills.find((s) => s.skillCode === (order.skillCode || order.mcpCode)) : null;

    // 优先交由 BPMN 2.0 引擎按节点逐级推进（支持 MCP 与 Skill 双资产）
    try {
      const wfResult = await advanceWorkflowTask({ order, mcp, skill, decision, comment, actor: CURRENT_USER, setFeatured });
      if (wfResult) {
        if (skill) await mysqlDb.upsertSkill(skill).catch(() => {});
        return sendJson(res, 200, { order, workflowInstance: wfResult.instance, finished: wfResult.finished, message: wfResult.message });
      }
    } catch (err) {
      return sendJson(res, err.statusCode || 400, { error: err.code || "WORKFLOW_ERROR", message: err.message });
    }

    if (order.applicantId === CURRENT_USER.userId) {
      return sendJson(res, 403, { error: "SOD_VIOLATION", message: "按安全职责分离原则，申请人不可审批本人提交的工单" });
    }
    order.status = decision === "APPROVE" ? "APPROVED" : "REJECTED";
    order.comment = comment || (decision === "APPROVE" ? "审核通过" : "驳回修改");
    if (decision === "APPROVE" && order.orderType === "SKILL_PUBLISH") {
      const sk = db.skills.find((s) => s.skillCode === (order.skillCode || order.mcpCode));
      if (sk) {
        sk.status = "PUBLISHED";
        sk.marketStatus = "LISTED";
        if (setFeatured) sk.featured = true;
        await mysqlDb.upsertSkill(sk).catch(() => {});
      }
      return sendJson(res, 200, { order, message: "Skill 安全审核通过，已自动上架至企业 Skill 广场" });
    }
    if (decision === "APPROVE" && mcp) {
      if (order.orderType === "PUBLISH_VERIFY") {
        mcp.status = "PUBLISHED";
        mcp.marketStatus = "LISTED";
        if (setFeatured) mcp.featured = true;
      } else if (order.orderType === "SUBSCRIBE") {
        const app = db.apps.find((a) => a.appCode === order.appCode);
        db.subscriptions.unshift({
          id: genId("SUB"),
          mcpCode: order.mcpCode,
          grantType: "FORMAL",
          appCode: order.appCode,
          appName: app?.appName || order.appCode,
          userId: CURRENT_USER.userId,
          allowedTools: order.allowedTools || mcp.tools.map((t) => t.toolName),
          token: genToken("mcp_live_"),
          graceOldToken: null,
          graceExpireAt: null,
          expireAt: "2027-12-04",
          status: "ACTIVE",
        });
      }
    }
    return sendJson(res, 200, { order, message: decision === "APPROVE" ? "审批已通过并同步网关" : "已驳回该工单" });
  }

  // ===================== C07: BPMN 2.0 审批流程设计器 (MySQL 持久化) =====================
  if (method === "GET" && pathname === "/api/v1/workflows") {
    const items = await listWorkflows({
      scopeType: urlObj.searchParams.get("scopeType") || "",
      scopeId: urlObj.searchParams.get("scopeId") || "",
      triggerEvent: urlObj.searchParams.get("triggerEvent") || "",
      q: urlObj.searchParams.get("q") || "",
    });
    return sendJson(res, 200, { items, dbStatus: getDbStatus() });
  }
  if (method === "POST" && pathname === "/api/v1/workflows/validate") {
    const b = await readBody(req);
    const result = validateBpmnXml(b.bpmnXml, { scopeType: b.scopeType });
    return sendJson(res, 200, result);
  }
  if (method === "POST" && pathname === "/api/v1/workflows/preview-match") {
    const b = await readBody(req);
    const matched = await matchWorkflowForMcp(b, CURRENT_USER, b.triggerEvent || "MCP_CREATE_PUBLISH");
    return sendJson(res, 200, {
      matchedBy: matched.matchedBy,
      workflow: matched.workflow
        ? {
            id: matched.workflow.id,
            name: matched.workflow.name,
            version: matched.workflow.version,
            scopeLabel: matched.workflow.scopeLabel,
            chainPreview: matched.workflow.chainPreview || buildChainPreview(matched.workflow.bpmnXml),
          }
        : null,
    });
  }
  if (method === "POST" && pathname === "/api/v1/workflows") {
    const b = await readBody(req);
    const tplMap = {
      STANDARD: BPMN_XML_GLOBAL_PUBLISH,
      HIGHRISK: BPMN_XML_HIGHRISK_DUAL,
      LITE: BPMN_XML_USER_LITE,
      SKILL_STANDARD: BPMN_XML_SKILL_PUBLISH,
    };
    let xml = b.bpmnXml || tplMap[b.template] || BPMN_XML_GLOBAL_PUBLISH;
    if (b.cloneFromId) {
      const src = await getWorkflowById(b.cloneFromId);
      if (src) xml = src.bpmnXml;
    }
    const id = genId("WF_");
    const scopeType = b.scopeType || "USER";
    const scopeId = b.scopeId || (scopeType === "GLOBAL" ? "ALL" : scopeType === "ORG" ? CURRENT_USER.orgCode : CURRENT_USER.userId);
    const scopeLabel = b.scopeLabel || (scopeType === "GLOBAL" ? "平台全局" : scopeType === "ORG" ? `机构 ${scopeId}` : `个人自定义 (${CURRENT_USER.name})`);
    const wf = await saveWorkflow({
      id,
      processKey: b.processKey || `wf_${scopeType.toLowerCase()}_${Date.now().toString().slice(-5)}`,
      name: b.name || "新建 MCP 审批流程",
      description: b.description || "通过 C07 BPMN 2.0 设计器创建",
      scopeType,
      scopeId,
      scopeLabel,
      triggerEvent: b.triggerEvent || "MCP_CREATE_PUBLISH",
      version: 1,
      isDefault: false,
      status: "DRAFT",
      chainPreview: buildChainPreview(xml),
      bpmnXml: xml,
      createdBy: CURRENT_USER.userId,
      createdByName: CURRENT_USER.name,
    });
    return sendJson(res, 201, { workflow: wf, message: `已创建流程草稿「${wf.name}」` });
  }
  const wfGetPut = pathname.match(/^\/api\/v1\/workflows\/([^/]+)$/);
  if (wfGetPut && method === "GET") {
    const wf = await getWorkflowById(wfGetPut[1]);
    if (!wf) return sendJson(res, 404, { error: "NOT_FOUND", message: "流程不存在" });
    return sendJson(res, 200, { workflow: wf, dbStatus: getDbStatus() });
  }
  if (wfGetPut && method === "PUT") {
    const existing = await getWorkflowById(wfGetPut[1]);
    if (!existing) return sendJson(res, 404, { error: "NOT_FOUND", message: "流程不存在" });
    const b = await readBody(req);
    const updatedXml = b.bpmnXml || existing.bpmnXml;
    const saved = await saveWorkflow({
      ...existing,
      name: b.name ?? existing.name,
      description: b.description ?? existing.description,
      scopeType: b.scopeType ?? existing.scopeType,
      scopeId: b.scopeId ?? existing.scopeId,
      scopeLabel: b.scopeLabel ?? existing.scopeLabel,
      triggerEvent: b.triggerEvent ?? existing.triggerEvent,
      bpmnXml: updatedXml,
      chainPreview: buildChainPreview(updatedXml),
      updatedAt: new Date().toISOString().replace("T", " ").slice(0, 16),
    });
    return sendJson(res, 200, { workflow: saved, message: "BPMN 2.0 流程草稿已保存" });
  }
  const wfActMatch = pathname.match(/^\/api\/v1\/workflows\/([^/]+)\/(publish|set-default)$/);
  if (wfActMatch && method === "POST") {
    const [, wfId, act] = wfActMatch;
    const existing = await getWorkflowById(wfId);
    if (!existing) return sendJson(res, 404, { error: "NOT_FOUND", message: "流程不存在" });
    if (act === "set-default") {
      const updated = await setWorkflowDefault(wfId);
      return sendJson(res, 200, { workflow: updated, message: `已将「${updated.name}」设为当前作用域默认审批流` });
    }
    if (act === "publish") {
      const b = await readBody(req);
      const xml = b.bpmnXml || existing.bpmnXml;
      const check = validateBpmnXml(xml, { scopeType: b.scopeType || existing.scopeType });
      if (!check.valid) {
        return sendJson(res, 400, { error: "BPMN_INVALID", errors: check.errors, message: check.errors[0]?.message || "流程校验未通过" });
      }
      const nextVer = existing.status === "ACTIVE" ? existing.version + 1 : existing.version;
      let saved = await saveWorkflow({
        ...existing,
        name: b.name ?? existing.name,
        bpmnXml: xml,
        chainPreview: check.chainPreview,
        version: nextVer,
        status: "ACTIVE",
        updatedAt: new Date().toISOString().replace("T", " ").slice(0, 16),
      });
      if (b.setDefault) saved = await setWorkflowDefault(wfId);
      return sendJson(res, 200, { workflow: saved, warnings: check.warnings, message: `流程「${saved.name}」v${saved.version} 已发布启用（在途工单不受影响）` });
    }
  }

  // ===================== C05: 域名证书与网络策略 =====================
  if (method === "GET" && pathname === "/api/v1/console/network") {
    return sendJson(res, 200, { domains: db.domains, netPolicies: db.netPolicies });
  }
  if (method === "POST" && pathname === "/api/v1/console/net-policies") {
    const body = await readBody(req);
    const np = { policyNo: genId("NET"), orgName: "00601 · 信息技术中心", route: `集团MCP网关 → ${body.targetIp} (${body.plane || "内网"})`, port: `HTTPS : ${body.port || "8443"}`, status: "PENDING", createdAt: new Date().toISOString().slice(0, 10) };
    db.netPolicies.unshift(np);
    return sendJson(res, 201, { netPolicy: np, message: `线上网络策略单 ${np.policyNo} 已提交` });
  }

  // ===================== C06: 监控大盘与全链路审计 =====================
  if (method === "GET" && pathname === "/api/v1/console/audit/logs") {
    const q = (urlObj.searchParams.get("q") || "").trim().toLowerCase();
    let logs = db.auditLogs;
    if (q) {
      logs = logs.filter((l) => l.traceId.toLowerCase().includes(q) || l.messageId.toLowerCase().includes(q) || l.mcpCode.toLowerCase().includes(q) || l.toolName.toLowerCase().includes(q));
    }
    return sendJson(res, 200, {
      kpi: { totalCalls: 128450 + db.auditLogs.length, p99LatencyMs: 14.2, dlpMasked: 1246, hitlBlocked: db.auditLogs.filter((l) => l.status.includes("HITL")).length },
      items: logs,
    });
  }

  // ===================== 真实 MCP Streamable HTTP JSON-RPC 2.0 模拟网关端点 =====================
  const gwMatch = pathname.match(/^\/mcp\/v1\/([^/]+)$/);
  if (method === "POST" && gwMatch) {
    const mcpCode = gwMatch[1];
    const auth = req.headers.authorization || "";
    const token = auth.replace(/^Bearer\s+/i, "").trim();
    const sub = db.subscriptions.find((s) => s.mcpCode === mcpCode && s.status === "ACTIVE" && (s.token === token || s.graceOldToken === token));
    if (!sub) {
      res.writeHead(401, { "Content-Type": "application/json", "WWW-Authenticate": 'Bearer resource_metadata="/.well-known/oauth-protected-resource"' });
      return res.end(JSON.stringify({ jsonrpc: "2.0", error: { code: -32001, message: "MCP_AUTH_REQUIRED" } }));
    }
    const rpc = await readBody(req);
    const mcp = db.mcps.find((m) => m.mcpCode === mcpCode);
    if (rpc.method === "initialize") {
      return sendJson(res, 200, { jsonrpc: "2.0", id: rpc.id, result: { protocolVersion: "2025-03-26", serverInfo: { name: mcp.nameEn, version: "2.0.0" }, capabilities: { tools: {} } } });
    }
    if (rpc.method === "ping") {
      return sendJson(res, 200, { jsonrpc: "2.0", id: rpc.id, result: {} });
    }
    if (rpc.method === "tools/list") {
      // Context Narrowing: 仅返回当前凭证有权限的 Tools
      const visible = mcp.tools.filter((t) => !sub.allowedTools || sub.allowedTools.includes(t.toolName));
      return sendJson(res, 200, { jsonrpc: "2.0", id: rpc.id, result: { tools: visible.map((t) => ({ name: t.toolName, description: t.desc, inputSchema: t.inputSchema })) } });
    }
    return sendJson(res, 200, { jsonrpc: "2.0", id: rpc.id, result: { status: "ok" } });
  }

  // ===================== AUTH: 登录 / 会话 / 退出 =====================
  if (method === "POST" && pathname === "/api/v1/auth/login") {
    const { loginType, phone, account, password, smsCode } = await readBody(req);
    let user = db.users[0];
    if (loginType === "SMS") {
      const cleanPhone = (phone || "").replace(/\s+/g, "");
      user = db.users.find((u) => u.phone === cleanPhone);
      if (!user) return sendJson(res, 401, { error: "USER_NOT_FOUND", message: "该手机号未在企业通讯录注册，请联系管理员（演示号：13800138001）" });
      if (!smsCode || smsCode.length < 4) return sendJson(res, 400, { error: "INVALID_SMS", message: "请输入有效的 6 位短信验证码（演示可输入任意6位数字如 123456）" });
    } else if (loginType === "PASSWORD") {
      user = db.users.find((u) => u.master4aId === account || u.subAccount === account || u.empNo === account);
      if (!user) return sendJson(res, 401, { error: "USER_NOT_FOUND", message: "账号不存在（演示账号：zhangwei / lina / wangqiang）" });
      if (user.status === "LOCKED") return sendJson(res, 423, { error: "ACCOUNT_LOCKED", message: "账户因连续登录失败已锁定，请联系管理员在 I02 解锁" });
      if (password !== "Admin@123" && password !== "123456") {
        user.failedAttempts = (user.failedAttempts || 0) + 1;
        if (user.failedAttempts >= db.gatewayAuthConfig.maxFailedAttempts) {
          user.status = "LOCKED";
          return sendJson(res, 423, { error: "ACCOUNT_LOCKED", message: "连续输错 5 次，账户已自动锁定 15 分钟" });
        }
        return sendJson(res, 401, { error: "BAD_PASSWORD", message: `密码错误（已失败 ${user.failedAttempts}/5 次，演示密码：123456）` });
      }
      user.failedAttempts = 0;
    } else {
      // 4A_SSO 一键单点登录
      user = db.users.find((u) => u.userId === "u_zhangwei") || db.users[0];
    }

    if (user.status === "LOCKED" || user.status === "CLOSED") {
      return sendJson(res, 403, { error: "ACCOUNT_DISABLED", message: `当前账户状态为 ${user.status}，禁止登录` });
    }
    const token = genToken("ses_");
    const ses = {
      sessionId: genId("SES-"),
      userId: user.userId,
      userName: `${user.name} (${user.empNo})`,
      loginType: loginType === "SMS" ? "短信验证码登录" : loginType === "PASSWORD" ? "账号密码登录" : "4A SSO 单点登录",
      ip: "127.0.0.1",
      device: "Web Browser · Current",
      lastActiveAt: "刚刚活跃",
      token,
      revoked: false,
    };
    db.sessions.unshift(ses);
    return sendJson(res, 200, { token, session: ses, user, message: `欢迎回来，${user.name}（${ses.loginType}）` });
  }

  if (method === "GET" && pathname === "/api/v1/auth/me") {
    const tok = (req.headers["x-session-token"] || "").trim();
    const ses = db.sessions.find((s) => s.token === tok && !s.revoked);
    if (!ses) return sendJson(res, 401, { error: "SESSION_INVALID", message: "登录态已失效或已被管理员强制下线" });
    const user = db.users.find((u) => u.userId === ses.userId) || CURRENT_USER;
    return sendJson(res, 200, { user, session: ses });
  }

  if (method === "POST" && pathname === "/api/v1/auth/logout") {
    const tok = (req.headers["x-session-token"] || "").trim();
    const ses = db.sessions.find((s) => s.token === tok);
    if (ses) ses.revoked = true;
    return sendJson(res, 200, { message: "已安全退出登录" });
  }

  // ===================== I01: 企业级组织架构管理 =====================
  if (method === "GET" && pathname === "/api/v1/iam/orgs") {
    return sendJson(res, 200, { orgUnits: db.orgUnits, serviceOrgs: db.orgs });
  }
  if (method === "POST" && pathname === "/api/v1/iam/orgs") {
    const { parentId, orgCode, orgName, type, leader } = await readBody(req);
    const parent = db.orgUnits.find((o) => o.orgId === parentId) || db.orgUnits[0];
    if (!orgCode || !orgName) return sendJson(res, 400, { message: "请填写组织编码与名称" });
    const unit = {
      orgId: orgCode,
      parentId: parent.orgId,
      orgCode,
      orgName,
      orgPath: `${parent.orgPath}${orgCode}/`,
      type: type || "TEAM",
      leader: leader || "待指定",
      memberCount: 0,
      source: "本地维护",
      lastSync: new Date().toISOString().replace("T", " ").slice(0, 16),
      linkedServiceOrgs: [],
    };
    db.orgUnits.push(unit);
    return sendJson(res, 201, { unit, message: `子组织 ${orgCode} · ${orgName} 创建成功` });
  }
  if (method === "POST" && pathname === "/api/v1/iam/orgs/sync-hr") {
    const now = new Date().toISOString().replace("T", " ").slice(0, 16);
    db.orgUnits.forEach((o) => (o.lastSync = now));
    return sendJson(res, 200, { syncedAt: now, summary: "增量同步完成：新增 0 部门，更新 7 个组织节点，0 离职冲突", message: "OA / LDAP 组织架构同步成功" });
  }
  const bindSoMatch = pathname.match(/^\/api\/v1\/iam\/orgs\/([^/]+)\/bind-service-org$/);
  if (method === "POST" && bindSoMatch) {
    const unit = db.orgUnits.find((o) => o.orgId === bindSoMatch[1]);
    const { serviceOrgCode, serviceOrgName } = await readBody(req);
    if (!unit) return sendJson(res, 404, { message: "组织不存在" });
    if (serviceOrgCode && !db.orgs.some((s) => s.orgCode === serviceOrgCode)) {
      db.orgs.push({ orgCode: serviceOrgCode, orgName: serviceOrgName || `${unit.orgName}能力机构`, deptCode: unit.orgCode.slice(0, 3), deptName: unit.orgName, status: "ACTIVE" });
    }
    if (serviceOrgCode && !unit.linkedServiceOrgs.includes(serviceOrgCode)) unit.linkedServiceOrgs.push(serviceOrgCode);
    return sendJson(res, 200, { unit, message: `已将服务机构 ${serviceOrgCode} 绑定至 ${unit.orgName}` });
  }

  // ===================== I02: 账户与 4A 从账号生命周期管理 =====================
  if (method === "GET" && pathname === "/api/v1/iam/users") {
    return sendJson(res, 200, { items: db.users });
  }
  if (method === "POST" && pathname === "/api/v1/iam/users") {
    const b = await readBody(req);
    const phone = (b.phone || "13800138888").replace(/\s+/g, "");
    const u = {
      userId: genId("u_"),
      empNo: b.empNo || `E00${Math.floor(10000 + Math.random() * 89999)}`,
      name: b.name || "新入驻员工",
      phone,
      phoneMasked: dlpMask(phone),
      email: b.email || "user@corp.internal",
      orgId: b.orgId || "00601",
      orgName: db.orgUnits.find((o) => o.orgId === b.orgId)?.orgName || "信息技术中心",
      serviceOrgCode: b.serviceOrgCode || "00601",
      master4aId: b.master4aId || "newuser",
      subAccount: `${b.master4aId || "newuser"}_01`,
      roles: b.roles?.length ? b.roles : ["PROVIDER"],
      expireAt: "2027-12-04",
      daysLeft: 365,
      status: "ACTIVE",
      failedAttempts: 0,
    };
    db.users.unshift(u);
    return sendJson(res, 201, { user: u, message: `账户 ${u.name} (${u.empNo}) 开户成功，有效期 1 年` });
  }
  const userActMatch = pathname.match(/^\/api\/v1\/iam\/users\/([^/]+)\/(status|renew|roles|offboard|kick)$/);
  if (method === "POST" && userActMatch) {
    const [, uid, act] = userActMatch;
    const u = db.users.find((x) => x.userId === uid);
    if (!u) return sendJson(res, 404, { message: "账户不存在" });
    const b = await readBody(req);
    if (act === "status") {
      u.status = b.status === "LOCKED" ? "LOCKED" : "ACTIVE";
      if (u.status === "ACTIVE") u.failedAttempts = 0;
      if (u.status === "LOCKED") db.sessions.forEach((s) => { if (s.userId === uid) s.revoked = true; });
      return sendJson(res, 200, { user: u, message: u.status === "LOCKED" ? "账户已冻结并强制下线" : "账户已解锁恢复正常" });
    }
    if (act === "renew") {
      u.expireAt = "2027-12-04";
      u.daysLeft = 365;
      if (u.status === "EXPIRING") u.status = "ACTIVE";
      return sendJson(res, 200, { user: u, message: `账户 ${u.name} 已续期 1 年至 2027-12-04` });
    }
    if (act === "roles") {
      const nextRoles = b.roles || [];
      // SOD-003 强互斥校验：审计员不可兼任管理员或提供者
      const sod3 = db.sodRules.find((r) => r.id === "SOD-003" && r.enabled);
      if (sod3 && nextRoles.includes("SECURITY_AUDITOR") && (nextRoles.includes("PLATFORM_ADMIN") || nextRoles.includes("PROVIDER"))) {
        return sendJson(res, 409, { error: "SOD_CONFLICT", message: "命中职责分离规则 SOD-003：独立安全审计员严禁兼任平台管理员或服务提供者！" });
      }
      u.roles = nextRoles;
      return sendJson(res, 200, { user: u, message: `已更新 ${u.name} 的角色授权（通过 SoD 校验）` });
    }
    if (act === "kick") {
      let kicked = 0;
      db.sessions.forEach((s) => { if (s.userId === uid && !s.revoked) { s.revoked = true; kicked++; } });
      return sendJson(res, 200, { kicked, message: `已强制下线 ${u.name} 的 ${kicked} 个活跃终端` });
    }
    if (act === "offboard") {
      const ownedApps = db.apps.filter((a) => a.keyAdmin.includes(u.name));
      if (ownedApps.length && !b.handoverTo) {
        return sendJson(res, 409, { error: "KEY_ADMIN_HANDOVER_REQUIRED", impactedApps: ownedApps, message: `阻断销户：${u.name} 是 ${ownedApps.length} 个应用的主密钥管理员，请先指定交接人！` });
      }
      if (ownedApps.length && b.handoverTo) {
        ownedApps.forEach((a) => (a.keyAdmin = b.handoverTo));
      }
      u.status = "CLOSED";
      db.sessions.forEach((s) => { if (s.userId === uid) s.revoked = true; });
      db.subscriptions.forEach((s) => { if (s.userId === uid && s.grantType === "TRIAL") s.status = "REVOKED"; });
      return sendJson(res, 200, { user: u, message: `账户 ${u.name} 已完成离职交接与销户，相关会话与个人试用凭证已自动回收` });
    }
  }

  // ===================== I03: 角色权限矩阵与职责分离 (RBAC & SoD) =====================
  if (method === "GET" && pathname === "/api/v1/iam/roles") {
    return sendJson(res, 200, { roles: db.roles, sodRules: db.sodRules });
  }
  if (method === "POST" && pathname === "/api/v1/iam/roles") {
    const b = await readBody(req);
    const role = { roleCode: b.roleCode || `CUSTOM_${db.roles.length + 1}`, roleName: b.roleName || "自定义角色", dataScope: b.dataScope || "SERVICE_ORG", builtin: false, desc: b.desc || "企业自定义权限角色", permissions: b.permissions || ["P01", "P02"] };
    db.roles.push(role);
    return sendJson(res, 201, { role, message: `自定义角色「${role.roleName}」创建成功` });
  }
  const rolePutMatch = pathname.match(/^\/api\/v1\/iam\/roles\/([^/]+)$/);
  if (method === "PUT" && rolePutMatch) {
    const role = db.roles.find((r) => r.roleCode === rolePutMatch[1]);
    if (!role) return sendJson(res, 404, { message: "角色不存在" });
    if (role.roleCode === "SECURITY_AUDITOR") return sendJson(res, 403, { message: "内置独立安全审计员权限已锁定为只读，不可修改" });
    const b = await readBody(req);
    if (Array.isArray(b.permissions)) role.permissions = b.permissions;
    if (b.dataScope) role.dataScope = b.dataScope;
    return sendJson(res, 200, { role, message: `角色「${role.roleName}」权限已保存并热更新至鉴权缓存` });
  }
  if (method === "PUT" && pathname === "/api/v1/iam/sod-rules") {
    const { id, enabled } = await readBody(req);
    const rule = db.sodRules.find((r) => r.id === id);
    if (rule) rule.enabled = Boolean(enabled);
    return sendJson(res, 200, { sodRules: db.sodRules, message: `安全策略 ${id} 已${enabled ? "启用" : "停用"}` });
  }

  // ===================== I04: 用户认证体系与 IdP / OAuth 2.1 / 会话 =====================
  if (method === "GET" && pathname === "/api/v1/iam/auth-config") {
    return sendJson(res, 200, {
      providers: db.authProviders,
      gatewayAuthConfig: db.gatewayAuthConfig,
      sessions: db.sessions.filter((s) => !s.revoked),
    });
  }
  if (method === "PUT" && pathname === "/api/v1/iam/auth-config") {
    const b = await readBody(req);
    Object.assign(db.gatewayAuthConfig, b);
    return sendJson(res, 200, { gatewayAuthConfig: db.gatewayAuthConfig, message: "MCP 网关 OAuth 2.1 与全局安全基线已保存并热更新" });
  }
  const idpTestMatch = pathname.match(/^\/api\/v1\/iam\/providers\/([^/]+)\/(test|toggle)$/);
  if (method === "POST" && idpTestMatch) {
    const [, id, act] = idpTestMatch;
    const p = db.authProviders.find((x) => x.id === id);
    if (!p) return sendJson(res, 404, { message: "身份源不存在" });
    if (act === "test") {
      const ms = Math.floor(12 + Math.random() * 25);
      p.lastTest = `${new Date().toISOString().replace("T", " ").slice(0, 16)} · 正常 (${ms}ms)`;
      return sendJson(res, 200, { provider: p, message: `身份源「${p.name}」连通性探测通过 (${ms}ms)` });
    }
    if (act === "toggle") {
      const enabledCount = db.authProviders.filter((x) => x.enabled).length;
      if (p.enabled && enabledCount <= 1) return sendJson(res, 400, { message: "至少需保留 1 个已启用的身份源，防止锁死系统" });
      p.enabled = !p.enabled;
      return sendJson(res, 200, { provider: p, message: `身份源「${p.name}」已${p.enabled ? "启用" : "停用"}` });
    }
  }
  const sesDelMatch = pathname.match(/^\/api\/v1\/iam\/sessions\/([^/]+)$/);
  if (method === "DELETE" && sesDelMatch) {
    const ses = db.sessions.find((s) => s.sessionId === sesDelMatch[1]);
    if (ses) ses.revoked = true;
    return sendJson(res, 200, { message: `会话 ${sesDelMatch[1]} 已强制踢出并加入 JTI 黑名单` });
  }

  // ===================== 静态前端文件托管 =====================
  let filePath = path.join(WEB_DIR, pathname === "/" ? "index.html" : pathname);
  if (!fs.existsSync(filePath) || fs.statSync(filePath).isDirectory()) {
    filePath = path.join(WEB_DIR, "index.html");
  }
  const ext = path.extname(filePath);
  res.writeHead(200, { "Content-Type": MIME[ext] || "application/octet-stream" });
  fs.createReadStream(filePath).pipe(res);
});

Promise.all([initDatabase(), mysqlDb.init(db)]).then(() => {
  server.listen(PORT, "127.0.0.1", () => {
    const st = getDbStatus();
    console.log(`Enterprise Connector Platform running at http://127.0.0.1:${PORT} [Workflow DB: ${st.engine} | Connector DB: ${mysqlDb.mode}]`);
  });
});
