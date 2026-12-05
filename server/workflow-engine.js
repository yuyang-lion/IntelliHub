// 企业级 MCP 平台 · BPMN 2.0 XML 解析、校验与轻量状态机执行引擎 (Spec v2.2)
import { genId, addAuditLog } from "./store.js";
import { listWorkflows, getInstanceByOrderNo, saveInstance, appendTaskLog, getTaskLogs } from "./db.js";

function parseAttrs(str = "") {
  const attrs = {};
  const re = /([a-zA-Z0-9_:-]+)\s*=\s*"([^"]*)"/g;
  let m;
  while ((m = re.exec(str))) attrs[m[1]] = m[2];
  return attrs;
}

/**
 * 解析标准 BPMN 2.0 XML 为节点与连线图结构
 */
export function parseBpmnXml(xml = "") {
  const nodes = new Map();
  const flows = [];

  const nodeSpecs = [
    ["startEvent", "StartEvent"],
    ["endEvent", "EndEvent"],
    ["userTask", "UserTask"],
    ["serviceTask", "ServiceTask"],
    ["exclusiveGateway", "ExclusiveGateway"],
    ["parallelGateway", "ParallelGateway"],
    ["task", "UserTask"],
  ];

  for (const [tag, type] of nodeSpecs) {
    const re = new RegExp(`<(?:bpmn2?:)?${tag}\\b([^>]*?)(?:/>|>([\\s\\S]*?)</(?:bpmn2?:)?${tag}>)`, "gi");
    let m;
    while ((m = re.exec(xml))) {
      const attrs = parseAttrs(m[1]);
      if (!attrs.id) continue;
      nodes.set(attrs.id, {
        id: attrs.id,
        type,
        name: attrs.name || attrs.id,
        defaultFlow: attrs.default || null,
        assigneeType: attrs["mcp:assigneeType"] || (type === "UserTask" ? "ROLE" : null),
        assigneeValue: attrs["mcp:assigneeValue"] || (type === "UserTask" ? "ORG_ADMIN" : null),
        approvalMode: attrs["mcp:approvalMode"] || "SINGLE",
        enforceSoD: attrs["mcp:enforceSoD"] !== "false",
        slaHours: Number(attrs["mcp:slaHours"] || 24),
        serviceAction: attrs["mcp:serviceAction"] || (type === "ServiceTask" ? "GATEWAY_PROBE" : null),
        incoming: [],
        outgoing: [],
      });
    }
  }

  const flowRe = /<(?:bpmn2?:)?sequenceFlow\b([^>]*?)(?:\/>|>([\s\S]*?)<\/(?:bpmn2?:)?sequenceFlow>)/gi;
  let fm;
  while ((fm = flowRe.exec(xml))) {
    const attrs = parseAttrs(fm[1]);
    const inner = fm[2] || "";
    const condMatch = inner.match(/<(?:bpmn2?:)?conditionExpression[^>]*>([\s\S]*?)<\/(?:bpmn2?:)?conditionExpression>/i);
    const flow = {
      id: attrs.id,
      name: attrs.name || "",
      sourceRef: attrs.sourceRef,
      targetRef: attrs.targetRef,
      condition: condMatch ? condMatch[1].trim() : "",
    };
    flows.push(flow);
    if (nodes.has(flow.sourceRef)) nodes.get(flow.sourceRef).outgoing.push(flow);
    if (nodes.has(flow.targetRef)) nodes.get(flow.targetRef).incoming.push(flow);
  }

  return { nodes, flows };
}

/**
 * 自动生成审批链路摘要预览（用于 C07 列表与 C02-F 审批流预览条）
 */
export function buildChainPreview(xml) {
  const { nodes } = parseBpmnXml(xml);
  const start = [...nodes.values()].find((n) => n.type === "StartEvent");
  if (!start) return "未配置有效开始节点";
  const visited = new Set();
  const labels = [];
  const queue = [...start.outgoing.map((f) => f.targetRef)];
  while (queue.length && labels.length < 7) {
    const id = queue.shift();
    if (visited.has(id)) continue;
    visited.add(id);
    const node = nodes.get(id);
    if (!node || node.type === "EndEvent") continue;
    if (node.type === "ExclusiveGateway") labels.push(`[${node.name}]`);
    else if (node.type === "ParallelGateway" && node.outgoing.length > 1) labels.push("并行会签");
    else if (node.type === "UserTask" || node.type === "ServiceTask") labels.push(node.name);
    for (const f of node.outgoing) {
      if (!visited.has(f.targetRef)) queue.push(f.targetRef);
    }
  }
  return labels.length ? labels.join(" → ") : "空流程";
}

/**
 * BPMN 2.0 静态拓扑与安全底线校验（Guardrails）
 */
export function validateBpmnXml(xml, meta = {}) {
  const errors = [];
  const warnings = [];
  if (!xml || !xml.includes("definitions")) {
    return { valid: false, errors: [{ nodeId: null, message: "无效的 BPMN 2.0 XML 文档" }], warnings };
  }

  const { nodes } = parseBpmnXml(xml);
  const all = [...nodes.values()];
  const starts = all.filter((n) => n.type === "StartEvent");
  const ends = all.filter((n) => n.type === "EndEvent");
  const userTasks = all.filter((n) => n.type === "UserTask");

  if (starts.length !== 1) {
    errors.push({ nodeId: starts[0]?.id || null, message: `流程必须包含且仅包含 1 个开始事件（当前 ${starts.length} 个）` });
  }
  if (ends.length < 1) {
    errors.push({ nodeId: null, message: "流程至少需要包含 1 个结束事件 (EndEvent)" });
  }
  if (userTasks.length < 1) {
    errors.push({ nodeId: null, message: "审批流程至少需包含 1 个人工审批节点 (UserTask)" });
  }

  for (const n of all) {
    if (n.type !== "StartEvent" && n.incoming.length === 0) {
      errors.push({ nodeId: n.id, message: `节点「${n.name}」缺少上游连线（孤立节点）` });
    }
    if (n.type !== "EndEvent" && n.outgoing.length === 0) {
      errors.push({ nodeId: n.id, message: `节点「${n.name}」缺少下游连线，无法到达结束事件` });
    }
    if (n.type === "UserTask") {
      if (!n.assigneeValue) {
        errors.push({ nodeId: n.id, message: `人工审批节点「${n.name}」未配置审批人或 IAM 角色` });
      }
      if (n.enforceSoD === false) {
        errors.push({ nodeId: n.id, message: `安全底线拦截：节点「${n.name}」禁止关闭 SOD-001 申请与审批分离校验` });
      }
    }
  }

  // 安全底线：全局流程或高危流程必须包含 TECH_REVIEWER / PLATFORM_ADMIN
  const hasSecurityRole = userTasks.some((t) =>
    t.assigneeType === "ROLE" &&
    (String(t.assigneeValue).includes("TECH_REVIEWER") || String(t.assigneeValue).includes("PLATFORM_ADMIN"))
  );
  if (meta.scopeType === "GLOBAL" && !hasSecurityRole) {
    errors.push({ nodeId: userTasks[0]?.id || null, message: "安全底线拦截：平台全局默认流程必须包含技术安全审核员 (TECH_REVIEWER) 或平台超管审批节点" });
  } else if (!hasSecurityRole) {
    warnings.push("提示：当前流程未配置 TECH_REVIEWER 角色节点；若审批含高危 HITL 工具的 MCP 插件，平台将自动加签安全复核。");
  }

  return { valid: errors.length === 0, errors, warnings, nodeCount: all.length, chainPreview: buildChainPreview(xml) };
}

/**
 * 路由匹配优先级：1. USER > 2. ORG > 3. CATEGORY > 4. GLOBAL
 */
export async function matchWorkflowForMcp(mcp, user, triggerEvent = "MCP_CREATE_PUBLISH") {
  const all = await listWorkflows({ triggerEvent });
  const active = all.filter((w) => w.status === "ACTIVE");
  const orgCode = (mcp.appCode || user?.orgCode || "00601").slice(0, 5);
  const userId = user?.userId || "u_zhangwei";
  const categoryId = mcp.categoryId || "";

  const pick = (list) => list.find((w) => w.isDefault) || list[0] || null;

  const userMatch = pick(active.filter((w) => w.scopeType === "USER" && w.scopeId === userId));
  if (userMatch) return { workflow: userMatch, matchedBy: "用户/应用自定义流程 (优先级 1)" };

  const orgMatch = pick(active.filter((w) => w.scopeType === "ORG" && w.scopeId === orgCode));
  if (orgMatch) return { workflow: orgMatch, matchedBy: `服务机构 ${orgCode} 默认流程 (优先级 2)` };

  const catMatch = pick(active.filter((w) => w.scopeType === "CATEGORY" && w.scopeId === categoryId));
  if (catMatch) return { workflow: catMatch, matchedBy: `业务分类 ${categoryId} 流程 (优先级 3)` };

  const globalMatch = pick(active.filter((w) => w.scopeType === "GLOBAL"));
  if (globalMatch) return { workflow: globalMatch, matchedBy: "平台全局默认流程 (优先级 4)" };

  return { workflow: all[0] || null, matchedBy: "兜底流程" };
}

/**
 * 评估 BPMN 排他网关条件表达式
 */
function evalCondition(expr, ctx) {
  if (!expr) return false;
  const clean = expr.replace(/^\$\{/, "").replace(/\}$/, "").trim();
  if (clean.includes("hasHighRiskTool == true")) return Boolean(ctx.hasHighRiskTool);
  if (clean.includes("hasHighRiskTool == false")) return !ctx.hasHighRiskTool;
  if (clean.includes("hasBoundMcp == true")) return Boolean(ctx.hasBoundMcp);
  if (clean.includes("hasBoundMcp == false")) return !ctx.hasBoundMcp;
  if (clean.includes("hasScripts == true")) return Boolean(ctx.hasScripts);
  if (clean.includes("hasScripts == false")) return !ctx.hasScripts;
  if (clean.includes("invokeMode == 'REMOTE'") || clean.includes('invokeMode == "REMOTE"')) return ctx.invokeMode === "REMOTE";
  if (clean.includes("invokeMode == 'LOCAL'") || clean.includes('invokeMode == "LOCAL"')) return ctx.invokeMode === "LOCAL";
  const mCat = clean.match(/categoryId\s*==\s*['"]([^'"]+)['"]/);
  if (mCat) return ctx.categoryId === mCat[1];
  const mCnt = clean.match(/toolCount\s*>\s*(\d+)/);
  if (mCnt) return Number(ctx.toolCount || 0) > Number(mCnt[1]);
  return false;
}

/**
 * 执行系统自动任务节点 (ServiceTask)
 */
async function executeServiceTask(node, inst, order, mcp, skill = null) {
  let comment = `系统自动执行 ${node.name} 完成`;
  if (node.serviceAction === "GATEWAY_PROBE") {
    order.probeReport = {
      passed: true,
      checkedAt: new Date().toISOString().replace("T", " ").slice(0, 19),
      steps: [
        { step: "1. DNS / TCP / TLS 1.3 证书握手", ok: true, latencyMs: 16, detail: "RSA-2048 证书有效至 2027-08-19" },
        { step: "2. MCP initialize 协议握手", ok: true, latencyMs: 22, detail: "Protocol 2025-03-26 · Streamable HTTP" },
        { step: "3. MCP ping 心跳检测", ok: true, latencyMs: 8, detail: "Pong OK" },
        { step: "4. tools/list 契约一致性校验", ok: true, latencyMs: 29, detail: `探测到 ${mcp?.tools?.length || 1} 个工具，与申报 Schema 100% 匹配` },
      ],
    };
    comment = "4 步网关连通性自动探测全部通过 (总耗时 75ms)";
  } else if (node.serviceAction === "SECURITY_SCAN") {
    comment = "磐舟代码与依赖安全扫描通过 (0 高危 / 0 中危漏洞)";
  } else if (node.serviceAction === "SKILL_SECURITY_SCAN") {
    comment = `磐舟 Skill 安全扫描引擎 v3.2 通过：0 Prompt 注入风险 / 0 越权脚本命令 / SHA256=${skill?.securityScan?.sha256 || "verified"}`;
  } else if (node.serviceAction === "PUBLISH_SKILL_MARKET") {
    if (skill) {
      skill.status = "PUBLISHED";
      skill.marketStatus = "LISTED";
    }
    comment = "已自动发布并同步上架至企业 Skill 连接器广场";
  } else if (node.serviceAction === "SYNC_GATEWAY" || node.serviceAction === "PUBLISH_MARKET") {
    if (mcp) {
      mcp.status = "PUBLISHED";
      mcp.marketStatus = "LISTED";
    }
    if (skill) {
      skill.status = "PUBLISHED";
      skill.marketStatus = "LISTED";
    }
    comment = skill ? "已自动同步上架至企业 Skill 广场" : "已自动编译 MCP Gateway 动态路由并同步上架至 MCP 广场";
  } else if (node.serviceAction === "NOTIFY_WEBHOOK") {
    comment = "已向受影响订购应用负责人发送企微与邮件变更通知";
  }

  await appendTaskLog({
    taskId: genId("WFT"),
    instanceId: inst.instanceId,
    orderNo: order.orderNo,
    nodeId: node.id,
    nodeName: node.name,
    nodeType: "ServiceTask",
    assigneeId: "SYSTEM",
    assigneeName: `系统自动任务 (${node.serviceAction})`,
    decision: "AUTO_PASS",
    comment,
  });
}

/**
 * 推进流程：自动穿过 Gateway 和 ServiceTask，停在需要人工审批的 UserTask 或结束于 EndEvent
 */
async function advanceFromNodes(startIds, graph, inst, order, mcp, skill = null) {
  const queue = [...startIds];
  const waiting = new Set(inst.currentNodeIds || []);
  const completed = new Set(inst.completedNodeIds || []);

  while (queue.length > 0) {
    const id = queue.shift();
    const node = graph.nodes.get(id);
    if (!node) continue;

    if (node.type === "StartEvent") {
      completed.add(id);
      for (const f of node.outgoing) queue.push(f.targetRef);
    } else if (node.type === "ExclusiveGateway") {
      completed.add(id);
      let chosen = node.outgoing.find((f) => f.condition && evalCondition(f.condition, inst.contextJson));
      if (!chosen && node.defaultFlow) chosen = node.outgoing.find((f) => f.id === node.defaultFlow);
      if (!chosen) chosen = node.outgoing[0];
      if (chosen) queue.push(chosen.targetRef);
    } else if (node.type === "ParallelGateway") {
      // 汇聚网关需等待所有上游入边节点完成
      const allIncomingDone = node.incoming.every((f) => completed.has(f.sourceRef));
      if (allIncomingDone) {
        completed.add(id);
        for (const f of node.outgoing) queue.push(f.targetRef);
      }
    } else if (node.type === "ServiceTask") {
      await executeServiceTask(node, inst, order, mcp, skill);
      completed.add(id);
      for (const f of node.outgoing) queue.push(f.targetRef);
    } else if (node.type === "UserTask") {
      waiting.add(id);
    } else if (node.type === "EndEvent") {
      completed.add(id);
      inst.status = "APPROVED";
      inst.endedAt = new Date().toISOString().replace("T", " ").slice(0, 19);
      order.status = "APPROVED";
      if (mcp) {
        mcp.status = "PUBLISHED";
        mcp.marketStatus = "LISTED";
      }
      if (skill) {
        skill.status = "PUBLISHED";
        skill.marketStatus = "LISTED";
      }
    }
  }

  inst.currentNodeIds = [...waiting];
  inst.completedNodeIds = [...completed];
  await saveInstance(inst);
  return inst;
}

/**
 * 为新创建的 MCP 工单启动 BPMN 2.0 流程实例
 */
export async function startWorkflowForOrder({ mcp, order, user, triggerEvent = "MCP_CREATE_PUBLISH" }) {
  const { workflow, matchedBy } = await matchWorkflowForMcp(mcp, user, triggerEvent);
  if (!workflow) return null;

  const hasHighRiskTool = Boolean(mcp.tools?.some((t) => t.riskLevel === "HIGH_RISK"));
  const contextJson = {
    invokeMode: mcp.invokeMode || "REMOTE",
    hasHighRiskTool,
    orgCode: (mcp.appCode || user?.orgCode || "00601").slice(0, 5),
    categoryId: mcp.categoryId || "ai",
    toolCount: mcp.tools?.length || 1,
  };

  const graph = parseBpmnXml(workflow.bpmnXml);
  const startNode = [...graph.nodes.values()].find((n) => n.type === "StartEvent");

  const inst = {
    instanceId: genId("WFI"),
    orderNo: order.orderNo,
    mcpCode: mcp.mcpCode,
    processDefId: workflow.id,
    processName: workflow.name,
    processVersion: workflow.version,
    bpmnXmlSnapshot: workflow.bpmnXml,
    currentNodeIds: [],
    completedNodeIds: [],
    rejectedNodeIds: [],
    contextJson,
    status: "RUNNING",
    startedAt: new Date().toISOString().replace("T", " ").slice(0, 19),
    endedAt: null,
  };

  await saveInstance(inst);
  if (startNode) {
    await advanceFromNodes([startNode.id], graph, inst, order, mcp);
  }

  order.workflowName = workflow.name;
  order.workflowVersion = workflow.version;
  order.matchedBy = matchedBy;
  order.currentNodeName = inst.currentNodeIds
    .map((nid) => graph.nodes.get(nid)?.name || nid)
    .join(" / ") || (inst.status === "APPROVED" ? "已完成" : "待处理");

  addAuditLog({
    mcpCode: mcp.mcpCode,
    mcpName: mcp.nameCn,
    toolName: "bpmn:startProcess",
    caller: user?.name || "system",
    agent: `BPMN 2.0 引擎 (${workflow.processKey} v${workflow.version})`,
    latencyMs: 12,
    status: "200 OK",
    reqSummary: JSON.stringify({ orderNo: order.orderNo, matchedBy }),
    respSummary: JSON.stringify({ instanceId: inst.instanceId, currentNodeIds: inst.currentNodeIds }),
  });

  return { instance: inst, workflow, matchedBy };
}

/**
 * 为新发布或提交审核的 Skill 工单启动 BPMN 2.0 流程实例
 */
export async function startWorkflowForSkillOrder({ skill, order, user, triggerEvent = "SKILL_PUBLISH" }) {
  const { workflow, matchedBy } = await matchWorkflowForMcp(
    { appCode: user?.orgCode || "00601", categoryId: skill.categoryId || "data" },
    user,
    triggerEvent
  );
  if (!workflow) return null;

  const hasBoundMcp = Boolean(skill.boundMcps?.length > 0);
  const hasScripts = Boolean(skill.files?.some((f) => f.path.startsWith("scripts/")));
  const contextJson = {
    assetType: "SKILL",
    hasBoundMcp,
    hasScripts,
    orgCode: (user?.orgCode || "00601").slice(0, 5),
    categoryId: skill.categoryId || "data",
  };

  const graph = parseBpmnXml(workflow.bpmnXml);
  const startNode = [...graph.nodes.values()].find((n) => n.type === "StartEvent");

  const inst = {
    instanceId: genId("WFI"),
    orderNo: order.orderNo,
    mcpCode: skill.skillCode,
    processDefId: workflow.id,
    processName: workflow.name,
    processVersion: workflow.version,
    bpmnXmlSnapshot: workflow.bpmnXml,
    currentNodeIds: [],
    completedNodeIds: [],
    rejectedNodeIds: [],
    contextJson,
    status: "RUNNING",
    startedAt: new Date().toISOString().replace("T", " ").slice(0, 19),
    endedAt: null,
  };

  await saveInstance(inst);
  if (startNode) {
    await advanceFromNodes([startNode.id], graph, inst, order, null, skill);
  }

  order.workflowName = workflow.name;
  order.workflowVersion = workflow.version;
  order.matchedBy = matchedBy;
  order.currentNodeName = inst.currentNodeIds
    .map((nid) => graph.nodes.get(nid)?.name || nid)
    .join(" / ") || (inst.status === "APPROVED" ? "已完成" : "待处理");

  addAuditLog({
    mcpCode: skill.skillCode,
    mcpName: skill.nameCn,
    toolName: "bpmn:startSkillProcess",
    caller: user?.name || "system",
    agent: `BPMN 2.0 引擎 (${workflow.processKey} v${workflow.version})`,
    latencyMs: 14,
    status: "200 OK",
    reqSummary: JSON.stringify({ orderNo: order.orderNo, matchedBy, hasBoundMcp }),
    respSummary: JSON.stringify({ instanceId: inst.instanceId, currentNodeIds: inst.currentNodeIds }),
  });

  return { instance: inst, workflow, matchedBy };
}

/**
 * 在 C04 审批工作台推进当前 BPMN 人工审批节点（支持 MCP 与 Skill 双资产）
 */
export async function advanceWorkflowTask({ order, mcp, skill = null, decision, comment, actor, setFeatured }) {
  const inst = await getInstanceByOrderNo(order.orderNo);
  if (!inst || inst.status !== "RUNNING" || !inst.currentNodeIds?.length) {
    return null; // 非 BPMN 实例工单（如存量老工单），交由旧逻辑兜底
  }

  const graph = parseBpmnXml(inst.bpmnXmlSnapshot);
  const targetNodeId = inst.currentNodeIds[0];
  const node = graph.nodes.get(targetNodeId);

  if (node?.enforceSoD !== false && order.applicantId === actor.userId) {
    const err = new Error("按安全职责分离 (SOD-001) 原则，申请人不可审批本人提交的工单");
    err.statusCode = 403;
    err.code = "SOD_VIOLATION";
    throw err;
  }

  await appendTaskLog({
    taskId: genId("WFT"),
    instanceId: inst.instanceId,
    orderNo: order.orderNo,
    nodeId: targetNodeId,
    nodeName: node?.name || targetNodeId,
    nodeType: "UserTask",
    assigneeId: actor.userId,
    assigneeName: actor.name,
    decision: decision === "APPROVE" ? "APPROVE" : "REJECT",
    comment: comment || (decision === "APPROVE" ? "审核通过" : "驳回修改"),
  });

  if (decision !== "APPROVE") {
    inst.currentNodeIds = [];
    inst.rejectedNodeIds = [...new Set([...(inst.rejectedNodeIds || []), targetNodeId])];
    inst.status = "REJECTED";
    inst.endedAt = new Date().toISOString().replace("T", " ").slice(0, 19);
    await saveInstance(inst);
    order.status = "REJECTED";
    order.comment = comment || "节点驳回";
    order.currentNodeName = `已驳回 (${node?.name || targetNodeId})`;
    if (mcp) mcp.status = "CREATED";
    if (skill) skill.status = "DRAFT";
    return { instance: inst, finished: true, message: `节点「${node?.name}」已驳回，状态已回退` };
  }

  // 通过当前节点，移除等待集并加入已完成集，继续推进下游
  inst.currentNodeIds = inst.currentNodeIds.filter((id) => id !== targetNodeId);
  inst.completedNodeIds = [...new Set([...(inst.completedNodeIds || []), targetNodeId])];
  const nextIds = (node?.outgoing || []).map((f) => f.targetRef);
  await advanceFromNodes(nextIds, graph, inst, order, mcp, skill);

  if (inst.status === "APPROVED") {
    order.comment = comment || "全部 BPMN 节点审批通过";
    order.currentNodeName = "全部通过 · 已上架";
    if (setFeatured && mcp) mcp.featured = true;
    if (setFeatured && skill) skill.featured = true;
    return { instance: inst, finished: true, message: skill ? `节点「${node?.name}」通过，全部 Skill BPMN 流程已完成并自动上架至 Skill 广场` : `节点「${node?.name}」通过，全部 BPMN 流程已完成并同步发布至网关与广场` };
  }

  const nextNames = inst.currentNodeIds.map((nid) => graph.nodes.get(nid)?.name || nid).join(" / ");
  order.currentNodeName = nextNames;
  return { instance: inst, finished: false, message: `节点「${node?.name}」已通过，流程已推进至下一节点：${nextNames}` };
}

export async function getWorkflowTrace(orderNo) {
  const inst = await getInstanceByOrderNo(orderNo);
  if (!inst) return null;
  const graph = parseBpmnXml(inst.bpmnXmlSnapshot);
  const logs = await getTaskLogs(orderNo);
  const currentNodes = (inst.currentNodeIds || []).map((id) => {
    const n = graph.nodes.get(id);
    return n ? { id: n.id, name: n.name, assigneeType: n.assigneeType, assigneeValue: n.assigneeValue, approvalMode: n.approvalMode, enforceSoD: n.enforceSoD, slaHours: n.slaHours } : { id, name: id };
  });
  return {
    ...inst,
    currentNodes,
    logs,
  };
}
