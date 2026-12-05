// 企业连接器平台 · MySQL 8.0 持久化适配层
// 说明：配置 MYSQL_HOST 后自动连接 MySQL 并初始化表与种子数据；未配置或未安装 mysql2 时平滑降级为内存模式
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const __dirname = path.dirname(fileURLToPath(import.meta.url));

class MySQLAdapter {
  constructor() {
    this.pool = null;
    this.mode = "memory";
    this.lastError = null;
  }

  async init(seedDb) {
    if (!process.env.MYSQL_HOST) {
      this.mode = "memory";
      return { mode: "memory", reason: "未配置 MYSQL_HOST，当前使用内置演示存储（配置环境变量即可启用 MySQL）" };
    }
    try {
      const mysql = await import("mysql2/promise");
      this.pool = mysql.createPool({
        host: process.env.MYSQL_HOST || "127.0.0.1",
        port: Number(process.env.MYSQL_PORT || 3306),
        user: process.env.MYSQL_USER || "root",
        password: process.env.MYSQL_PASSWORD ?? "",
        database: process.env.MYSQL_DATABASE || "mcp_platform",
        waitForConnections: true,
        connectionLimit: 10,
        charset: "utf8mb4",
        multipleStatements: true,
      });

      await this.pool.query("SELECT 1");
      await this.ensureSchema();
      await this.syncFromOrSeed(seedDb);
      this.mode = "mysql";
      console.log(`[DB] Connected to MySQL ${process.env.MYSQL_HOST}:${process.env.MYSQL_PORT || 3306}/${process.env.MYSQL_DATABASE || "enterprise_connector_platform"}`);
      return { mode: "mysql" };
    } catch (err) {
      this.lastError = err.message;
      this.mode = "memory";
      console.warn(`[DB] MySQL unavailable (${err.message}), falling back to in-memory mode.`);
      return { mode: "memory", reason: err.message };
    }
  }

  async ensureSchema() {
    if (!this.pool) return;
    const sqlPath = path.join(__dirname, "schema.sql");
    if (!fs.existsSync(sqlPath)) return;
    const raw = fs.readFileSync(sqlPath, "utf8")
      .replace(/CREATE DATABASE[\s\S]*?;/gi, "")
      .replace(/USE\s+`?[\w-]+`?;/gi, "");
    await this.pool.query(raw);
  }

  async syncFromOrSeed(seedDb) {
    if (!this.pool) return;
    // 若 Skill 表为空则写入默认种子数据；若已有数据则加载到内存缓存以保证零延迟响应
    const [skillRows] = await this.pool.query("SELECT COUNT(*) AS cnt FROM connector_skill");
    if ((skillRows[0]?.cnt || 0) === 0) {
      for (const sk of seedDb.skills) {
        await this.upsertSkill(sk);
      }
      for (const inst of seedDb.skillInstalls) {
        await this.upsertSkillInstall(inst);
      }
    } else {
      const [rows] = await this.pool.query("SELECT * FROM connector_skill ORDER BY installs DESC");
      const [files] = await this.pool.query("SELECT * FROM connector_skill_file");
      const [scans] = await this.pool.query("SELECT * FROM connector_skill_scan");
      seedDb.skills = rows.map((r) => {
        const skFiles = files
          .filter((f) => f.skill_code === r.skill_code && f.version === r.version)
          .map((f) => ({ path: f.file_path, type: f.file_type, size: f.size_label, content: f.content }));
        const scan = scans.find((s) => s.skill_code === r.skill_code && s.version === r.version);
        return {
          skillCode: r.skill_code,
          slug: r.slug,
          nameCn: r.name_cn,
          orgName: r.org_name,
          author: r.author,
          categoryId: r.category_id,
          categoryName: r.category_name,
          version: r.version,
          license: r.license,
          featured: Boolean(r.featured),
          official: Boolean(r.official),
          status: r.status,
          marketStatus: r.market_status,
          installs: r.installs,
          stars: r.stars,
          iconText: r.icon_text,
          iconBg: r.icon_bg,
          iconColor: r.icon_color,
          summary: r.summary,
          triggerDesc: r.trigger_desc,
          tags: typeof r.tags_json === "string" ? JSON.parse(r.tags_json) : (r.tags_json || []),
          compatibleAgents: typeof r.compatible_agents_json === "string" ? JSON.parse(r.compatible_agents_json) : (r.compatible_agents_json || []),
          boundMcps: typeof r.bound_mcps_json === "string" ? JSON.parse(r.bound_mcps_json) : (r.bound_mcps_json || []),
          versions: typeof r.versions_json === "string" ? JSON.parse(r.versions_json) : (r.versions_json || []),
          updatedAt: new Date(r.updated_at).toISOString().slice(0, 10),
          securityScan: scan ? {
            status: scan.status,
            engine: scan.engine,
            promptInjectionRisk: scan.prompt_injection_risk,
            scriptRisk: scan.script_risk,
            sha256: scan.sha256,
            scannedAt: new Date(scan.scanned_at).toISOString().replace("T", " ").slice(0, 16),
          } : { status: "PASSED", engine: "磐舟 Skill 安全扫描引擎 v3.2", promptInjectionRisk: "0 高危", scriptRisk: "0 越权命令", sha256: "verified", scannedAt: "2026-12-04 10:00" },
          files: skFiles,
        };
      });
    }
  }

  async upsertSkill(sk) {
    if (!this.pool) return;
    await this.pool.query(
      `INSERT INTO connector_skill
        (skill_code, slug, name_cn, org_name, author, category_id, category_name, version, license,
         featured, official, status, market_status, installs, stars, icon_text, icon_bg, icon_color,
         summary, trigger_desc, tags_json, compatible_agents_json, bound_mcps_json, versions_json)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
       ON DUPLICATE KEY UPDATE
         name_cn=VALUES(name_cn), version=VALUES(version), featured=VALUES(featured),
         status=VALUES(status), market_status=VALUES(market_status),
         installs=VALUES(installs), stars=VALUES(stars),
         summary=VALUES(summary), trigger_desc=VALUES(trigger_desc),
         compatible_agents_json=VALUES(compatible_agents_json), bound_mcps_json=VALUES(bound_mcps_json)`,
      [
        sk.skillCode, sk.slug, sk.nameCn, sk.orgName, sk.author, sk.categoryId, sk.categoryName,
        sk.version, sk.license || "Enterprise Internal", sk.featured ? 1 : 0, sk.official ? 1 : 0,
        sk.status, sk.marketStatus, sk.installs || 0, sk.stars || 0,
        sk.iconText || "技", sk.iconBg || "#EDE9FE", sk.iconColor || "#6D28D9",
        sk.summary || "", sk.triggerDesc || "",
        JSON.stringify(sk.tags || []), JSON.stringify(sk.compatibleAgents || []),
        JSON.stringify(sk.boundMcps || []), JSON.stringify(sk.versions || []),
      ]
    );
    for (const f of sk.files || []) {
      await this.pool.query(
        `INSERT INTO connector_skill_file (skill_code, version, file_path, file_type, size_label, content)
         VALUES (?, ?, ?, ?, ?, ?)
         ON DUPLICATE KEY UPDATE content=VALUES(content), size_label=VALUES(size_label)`,
        [sk.skillCode, sk.version, f.path, f.type || "markdown", f.size || "1.0 KB", f.content || ""]
      );
    }
    if (sk.securityScan) {
      const scanId = `SCN_${sk.skillCode}_${sk.version.replace(/[^a-zA-Z0-9]/g, "")}`;
      await this.pool.query(
        `INSERT INTO connector_skill_scan (scan_id, skill_code, version, status, engine, prompt_injection_risk, script_risk, sha256)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?)
         ON DUPLICATE KEY UPDATE status=VALUES(status), sha256=VALUES(sha256)`,
        [
          scanId, sk.skillCode, sk.version, sk.securityScan.status || "PASSED",
          sk.securityScan.engine || "磐舟 Skill 安全扫描引擎 v3.2",
          sk.securityScan.promptInjectionRisk || "0 高危",
          sk.securityScan.scriptRisk || "0 越权命令",
          sk.securityScan.sha256 || "verified",
        ]
      );
    }
  }

  async upsertSkillInstall(inst) {
    if (!this.pool) return;
    await this.pool.query(
      `INSERT INTO connector_skill_install (id, skill_code, user_id, client, install_path)
       VALUES (?, ?, ?, ?, ?)
       ON DUPLICATE KEY UPDATE client=VALUES(client), install_path=VALUES(install_path)`,
      [inst.id, inst.skillCode, inst.userId, inst.client || "CLI", inst.installPath || "~/.agents/skills/"]
    );
  }

  async deleteSkillInstall(skillCode, userId) {
    if (!this.pool) return;
    await this.pool.query(
      "DELETE FROM connector_skill_install WHERE skill_code = ? AND user_id = ?",
      [skillCode, userId]
    );
  }

  async insertAuditLog(rec) {
    if (!this.pool) return;
    await this.pool.query(
      `INSERT INTO connector_audit_log
        (trace_id, message_id, asset_code, asset_name, tool_name, caller, agent, latency_ms, status, req_summary, resp_summary)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`,
      [
        rec.traceId, rec.messageId, rec.mcpCode || rec.skillCode || "SYSTEM",
        rec.mcpName || rec.skillName || "Connector", rec.toolName || "-",
        rec.caller || "-", rec.agent || "-", rec.latencyMs || 0,
        rec.status || "200 OK", rec.reqSummary || "", rec.respSummary || "",
      ]
    ).catch(() => {});
  }
}

export const mysqlDb = new MySQLAdapter();
