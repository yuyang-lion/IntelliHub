// MySQL 8.0 持久化层（mysql2/promise）+ 零阻断内存兜底
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import mysql from "mysql2/promise";
import { INITIAL_WORKFLOWS, INITIAL_INSTANCES, INITIAL_TASK_LOGS } from "./bpmn-templates.js";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const ROOT_DIR = path.resolve(__dirname, "..");

// 轻量读取项目根目录 .env（零外部 dotenv 依赖）
function loadEnvFile() {
  const envPath = path.join(ROOT_DIR, ".env");
  if (!fs.existsSync(envPath)) return;
  const lines = fs.readFileSync(envPath, "utf8").split(/\r?\n/);
  for (const line of lines) {
    const m = line.match(/^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*)\s*$/);
    if (!m) continue;
    const key = m[1];
    let val = m[2].replace(/^['"]|['"]$/g, "");
    if (!(key in process.env)) process.env[key] = val;
  }
}
loadEnvFile();

const DB_CONFIG = {
  host: process.env.MYSQL_HOST || "127.0.0.1",
  port: Number(process.env.MYSQL_PORT || 3306),
  user: process.env.MYSQL_USER || "root",
  password: process.env.MYSQL_PASSWORD ?? "",
  database: process.env.MYSQL_DATABASE || "mcp_platform",
};

let pool = null;
let mysqlConnected = false;
let mysqlError = null;

// 内存兜底存储（当本地 MySQL 未启动或密码未配置时自动降级，保障系统随时可演示）
const mem = {
  workflows: structuredClone(INITIAL_WORKFLOWS),
  instances: structuredClone(INITIAL_INSTANCES),
  taskLogs: structuredClone(INITIAL_TASK_LOGS),
};

function fmtDate(d) {
  if (!d) return null;
  if (typeof d === "string") return d.replace("T", " ").slice(0, 19);
  return new Date(d).toISOString().replace("T", " ").slice(0, 19);
}

function parseJsonCol(v, fallback) {
  if (v == null) return fallback;
  if (typeof v === "object") return v;
  try { return JSON.parse(v); } catch { return fallback; }
}

function rowToWorkflow(r) {
  return {
    id: r.id,
    processKey: r.process_key,
    name: r.name,
    description: r.description || "",
    scopeType: r.scope_type,
    scopeId: r.scope_id,
    scopeLabel: r.scope_label,
    triggerEvent: r.trigger_event,
    version: Number(r.version),
    isDefault: Boolean(r.is_default),
    status: r.status,
    chainPreview: r.chain_preview || "",
    bpmnXml: r.bpmn_xml,
    createdBy: r.created_by,
    createdByName: r.created_by_name,
    updatedAt: fmtDate(r.updated_at)?.slice(0, 16) || "",
  };
}

function rowToInstance(r) {
  return {
    instanceId: r.instance_id,
    orderNo: r.order_no,
    mcpCode: r.mcp_code,
    processDefId: r.process_def_id,
    processName: r.process_name,
    processVersion: Number(r.process_version),
    bpmnXmlSnapshot: r.bpmn_xml_snapshot,
    currentNodeIds: parseJsonCol(r.current_node_ids, []),
    completedNodeIds: parseJsonCol(r.completed_node_ids, []),
    rejectedNodeIds: parseJsonCol(r.rejected_node_ids, []),
    contextJson: parseJsonCol(r.context_json, {}),
    status: r.status,
    startedAt: fmtDate(r.started_at),
    endedAt: fmtDate(r.ended_at),
  };
}

function rowToTaskLog(r) {
  return {
    taskId: r.task_id,
    instanceId: r.instance_id,
    orderNo: r.order_no,
    nodeId: r.node_id,
    nodeName: r.node_name,
    nodeType: r.node_type,
    assigneeId: r.assignee_id,
    assigneeName: r.assignee_name,
    decision: r.decision,
    comment: r.comment || "",
    createdAt: fmtDate(r.created_at),
  };
}

export async function initDatabase() {
  try {
    // 1. 先连接 MySQL 实例并自动创建数据库
    const bootConn = await mysql.createConnection({
      host: DB_CONFIG.host,
      port: DB_CONFIG.port,
      user: DB_CONFIG.user,
      password: DB_CONFIG.password,
      connectTimeout: 3000,
    });
    await bootConn.query(
      `CREATE DATABASE IF NOT EXISTS \`${DB_CONFIG.database}\` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci`
    );
    await bootConn.end();

    // 2. 创建连接池并执行 DDL 建表
    pool = mysql.createPool({
      ...DB_CONFIG,
      waitForConnections: true,
      connectionLimit: 10,
      queueLimit: 0,
      multipleStatements: true,
    });

    const ddlPath = path.join(__dirname, "sql/bpmn_workflow_schema.sql");
    const ddl = fs.readFileSync(ddlPath, "utf8")
      .replace(/CREATE DATABASE[\s\S]*?;/i, "")
      .replace(/USE\s+`?[^`;]+`?;/i, "");
    await pool.query(ddl);

    // 3. 若 wf_process_def 为空，自动初始化 5 套预置 BPMN 2.0 流程与示例实例
    const [[{ cnt }]] = await pool.query("SELECT COUNT(*) AS cnt FROM wf_process_def");
    if (cnt === 0) {
      for (const wf of INITIAL_WORKFLOWS) {
        await saveWorkflow(wf, { forceMysql: true });
      }
      for (const inst of INITIAL_INSTANCES) {
        await saveInstance(inst, { forceMysql: true });
      }
      for (const log of INITIAL_TASK_LOGS) {
        await appendTaskLog(log, { forceMysql: true });
      }
      console.log(`[MySQL] Seeded ${INITIAL_WORKFLOWS.length} BPMN 2.0 workflows into ${DB_CONFIG.database}`);
    }

    mysqlConnected = true;
    mysqlError = null;
    console.log(`[MySQL] Connected to ${DB_CONFIG.user}@${DB_CONFIG.host}:${DB_CONFIG.port}/${DB_CONFIG.database}`);
  } catch (err) {
    mysqlConnected = false;
    mysqlError = err.message;
    pool = null;
    console.warn(`[MySQL] Fallback to in-memory workflow store (${err.message}). Configure .env or MYSQL_* env vars to enable MySQL persistence.`);
  }
}

export function getDbStatus() {
  return {
    engine: mysqlConnected ? "MySQL" : "InMemory (Fallback)",
    connected: mysqlConnected,
    host: DB_CONFIG.host,
    port: DB_CONFIG.port,
    database: DB_CONFIG.database,
    error: mysqlError,
  };
}

export async function listWorkflows({ scopeType, scopeId, triggerEvent, q } = {}) {
  let rows;
  if (mysqlConnected && pool) {
    const [res] = await pool.query("SELECT * FROM wf_process_def ORDER BY is_default DESC, updated_at DESC");
    rows = res.map(rowToWorkflow);
  } else {
    rows = [...mem.workflows];
  }
  if (scopeType) rows = rows.filter((w) => w.scopeType === scopeType);
  if (scopeId) rows = rows.filter((w) => w.scopeId === scopeId);
  if (triggerEvent) rows = rows.filter((w) => w.triggerEvent === triggerEvent);
  if (q) {
    const kw = q.toLowerCase();
    rows = rows.filter((w) =>
      w.name.toLowerCase().includes(kw) ||
      w.processKey.toLowerCase().includes(kw) ||
      w.createdByName.toLowerCase().includes(kw) ||
      w.scopeLabel.toLowerCase().includes(kw)
    );
  }
  // 附带关联在途工单数
  const instances = await listInstances();
  return rows.map((w) => ({
    ...w,
    inFlightCount: instances.filter((i) => i.processDefId === w.id && i.status === "RUNNING").length,
  }));
}

export async function getWorkflowById(id) {
  if (mysqlConnected && pool) {
    const [res] = await pool.query("SELECT * FROM wf_process_def WHERE id = ? LIMIT 1", [id]);
    return res[0] ? rowToWorkflow(res[0]) : null;
  }
  return mem.workflows.find((w) => w.id === id) || null;
}

export async function saveWorkflow(wf, { forceMysql = false } = {}) {
  const nowStr = new Date().toISOString().replace("T", " ").slice(0, 16);
  const rec = { ...wf, updatedAt: wf.updatedAt || nowStr };
  if ((mysqlConnected || forceMysql) && pool) {
    await pool.query(
      `INSERT INTO wf_process_def
        (id, process_key, name, description, scope_type, scope_id, scope_label, trigger_event, version, is_default, status, chain_preview, bpmn_xml, created_by, created_by_name)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
       ON DUPLICATE KEY UPDATE
        name=VALUES(name), description=VALUES(description), scope_type=VALUES(scope_type),
        scope_id=VALUES(scope_id), scope_label=VALUES(scope_label), trigger_event=VALUES(trigger_event),
        version=VALUES(version), is_default=VALUES(is_default), status=VALUES(status),
        chain_preview=VALUES(chain_preview), bpmn_xml=VALUES(bpmn_xml)`,
      [
        rec.id, rec.processKey, rec.name, rec.description || "",
        rec.scopeType, rec.scopeId, rec.scopeLabel, rec.triggerEvent,
        rec.version, rec.isDefault ? 1 : 0, rec.status, rec.chainPreview || "",
        rec.bpmnXml, rec.createdBy, rec.createdByName,
      ]
    );
  }
  const idx = mem.workflows.findIndex((w) => w.id === rec.id);
  if (idx >= 0) mem.workflows[idx] = rec;
  else mem.workflows.unshift(rec);
  return rec;
}

export async function setWorkflowDefault(id) {
  const wf = await getWorkflowById(id);
  if (!wf) return null;
  if (mysqlConnected && pool) {
    await pool.query(
      "UPDATE wf_process_def SET is_default = 0 WHERE scope_type = ? AND scope_id = ? AND trigger_event = ?",
      [wf.scopeType, wf.scopeId, wf.triggerEvent]
    );
    await pool.query("UPDATE wf_process_def SET is_default = 1 WHERE id = ?", [id]);
  }
  for (const w of mem.workflows) {
    if (w.scopeType === wf.scopeType && w.scopeId === wf.scopeId && w.triggerEvent === wf.triggerEvent) {
      w.isDefault = w.id === id;
    }
  }
  return getWorkflowById(id);
}

export async function listInstances() {
  if (mysqlConnected && pool) {
    const [res] = await pool.query("SELECT * FROM wf_process_instance ORDER BY started_at DESC");
    return res.map(rowToInstance);
  }
  return [...mem.instances];
}

export async function getInstanceByOrderNo(orderNo) {
  if (mysqlConnected && pool) {
    const [res] = await pool.query("SELECT * FROM wf_process_instance WHERE order_no = ? LIMIT 1", [orderNo]);
    return res[0] ? rowToInstance(res[0]) : null;
  }
  return mem.instances.find((i) => i.orderNo === orderNo) || null;
}

export async function saveInstance(inst, { forceMysql = false } = {}) {
  if ((mysqlConnected || forceMysql) && pool) {
    await pool.query(
      `INSERT INTO wf_process_instance
        (instance_id, order_no, mcp_code, process_def_id, process_name, process_version, bpmn_xml_snapshot, current_node_ids, completed_node_ids, rejected_node_ids, context_json, status, ended_at)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
       ON DUPLICATE KEY UPDATE
        current_node_ids=VALUES(current_node_ids), completed_node_ids=VALUES(completed_node_ids),
        rejected_node_ids=VALUES(rejected_node_ids), status=VALUES(status), ended_at=VALUES(ended_at)`,
      [
        inst.instanceId, inst.orderNo, inst.mcpCode, inst.processDefId, inst.processName, inst.processVersion,
        inst.bpmnXmlSnapshot,
        JSON.stringify(inst.currentNodeIds || []),
        JSON.stringify(inst.completedNodeIds || []),
        JSON.stringify(inst.rejectedNodeIds || []),
        JSON.stringify(inst.contextJson || {}),
        inst.status,
        inst.endedAt || null,
      ]
    );
  }
  const idx = mem.instances.findIndex((i) => i.orderNo === inst.orderNo);
  if (idx >= 0) mem.instances[idx] = inst;
  else mem.instances.unshift(inst);
  return inst;
}

export async function appendTaskLog(log, { forceMysql = false } = {}) {
  const rec = { ...log, createdAt: log.createdAt || new Date().toISOString().replace("T", " ").slice(0, 19) };
  if ((mysqlConnected || forceMysql) && pool) {
    await pool.query(
      `INSERT IGNORE INTO wf_task_log
        (task_id, instance_id, order_no, node_id, node_name, node_type, assignee_id, assignee_name, decision, comment)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`,
      [rec.taskId, rec.instanceId, rec.orderNo, rec.nodeId, rec.nodeName, rec.nodeType, rec.assigneeId, rec.assigneeName, rec.decision, rec.comment || ""]
    );
  }
  mem.taskLogs.push(rec);
  return rec;
}

export async function getTaskLogs(orderNo) {
  if (mysqlConnected && pool) {
    const [res] = await pool.query("SELECT * FROM wf_task_log WHERE order_no = ? ORDER BY created_at ASC", [orderNo]);
    return res.map(rowToTaskLog);
  }
  return mem.taskLogs.filter((l) => l.orderNo === orderNo);
}
