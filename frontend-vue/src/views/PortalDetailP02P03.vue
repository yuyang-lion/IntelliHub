<template>
  <div v-if="m" class="container">
    <div style="font-size:12px;color:#6b7280;margin-bottom:14px">
      <button class="btn-link" @click="router.push('/portal/mcp')">MCP 广场</button> / {{ m.categoryName }} / <strong>{{ m.nameCn }}</strong>
    </div>

    <div class="card" style="margin-bottom:18px;display:flex;justify-content:space-between;align-items:center;gap:16px;flex-wrap:wrap">
      <div style="display:flex;gap:14px;align-items:center">
        <div class="mcp-icon" style="width:52px;height:52px;font-size:22px" :style="{ background: m.iconBg, color: m.iconColor }">{{ m.iconText }}</div>
        <div>
          <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap">
            <h1 style="font-size:20px">{{ m.nameCn }}</h1>
            <span class="badge badge-violet">{{ m.version || 'v1.0.0' }}</span>
            <span class="badge badge-blue">{{ m.invokeMode }}</span>
            <span class="badge badge-green">{{ (m.transport || []).join(' / ') }}</span>
            <span v-if="m.featured" class="badge badge-amber">★ 精选推荐</span>
          </div>
          <div style="font-size:12px;color:#6b7280;margin-top:4px">
            服务编码：<code>{{ m.mcpCode }}</code> &nbsp;|&nbsp; 英文名：<code>{{ m.nameEn }}</code> &nbsp;|&nbsp; 提供方：{{ m.orgName }}
            <template v-if="m.appCode"> &nbsp;|&nbsp; 归属应用：<span class="badge badge-blue">{{ m.appCode }} · {{ m.appName || m.appCode }}</span></template>
          </div>
          <div style="font-size:11.5px;color:#64748b;margin-top:6px;display:flex;flex-wrap:wrap;gap:6px 14px">
            <span>版本号：<code>{{ m.version || 'v1.0.0' }}</code></span>
            <span>创建人：<strong>{{ m.createdBy || '—' }}</strong></span>
            <span>修改人：<strong>{{ m.updatedBy || '—' }}</strong></span>
            <span>创建时间：{{ m.createdAt || '—' }}</span>
            <span>更新时间：{{ m.updatedAt || '—' }}</span>
            <span>发布时间：<strong style="color:#059669">{{ m.publishedAt || '未发布' }}</strong></span>
          </div>
        </div>
      </div>
      <div style="display:flex;gap:10px">
        <button v-if="m.trialEnabled" class="btn btn-outline" @click="showTrial = true">申请自助试用</button>
        <button class="btn btn-primary" @click="showFormal = true">申请正式授权</button>
      </div>
    </div>

    <AssetHealthReportCard v-if="m.healthScore" :score="m.healthScore" />

    <div v-if="coveredBundles.length" class="card" style="margin-bottom:16px;padding:12px 16px;background:#eff6ff;border:1px solid #bfdbfe;display:flex;justify-content:space-between;align-items:center;gap:12px;flex-wrap:wrap">
      <div style="font-size:12.5px;color:#1e3a8a">
        🎁 <strong>防重复挂载提醒：</strong>该 MCP 服务已包含在为你开通的 vMCP 能力包
        <strong v-for="(cb, idx) in coveredBundles" :key="cb.bundleCode">「{{ cb.name }}」{{ idx < coveredBundles.length - 1 ? '、' : '' }}</strong>
        中，无需单独重复配置（避免浪费客户端工具位与 Token）。
      </div>
      <button class="btn btn-primary btn-sm" @click="router.push('/portal/bundles')">前往 vMCP 能力包一键接入 →</button>
    </div>

    <div class="detail-grid">
      <div>
        <div class="tabs">
          <button class="tab-btn" :class="{ active: tab === 'detail' }" @click="tab = 'detail'">服务详情与 Tools ({{ (m.tools || []).length }})</button>
          <button class="tab-btn" :class="{ active: tab === 'inspector' }" @click="tab = 'inspector'">⚡ P03 工具在线测试 (Tool Inspector)</button>
        </div>

        <template v-if="tab === 'detail'">
          <div class="card" style="margin-bottom:16px">
            <h3 style="font-size:15px;margin-bottom:8px">能力简介与使用说明</h3>
            <p style="font-size:13px;color:#374151;line-height:1.7;margin-bottom:10px">{{ m.summary }}</p>
            <div style="background:#f8fafc;padding:12px;border-radius:8px;font-size:12.5px;white-space:pre-line;color:#4b5563">{{ m.usageMd }}</div>
          </div>

          <McpPolicyTopologyCard v-if="m.policyTopology" :topology="m.policyTopology" />

          <div v-if="m.invokeMode === 'LOCAL' && m.artifact" class="card" style="margin-bottom:16px;border-left:4px solid #0284c7">
            <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px">
              <h3 style="font-size:15px">📦 Local 本地制品包与安全扫描报告</h3>
              <span class="badge badge-green">{{ m.artifact.scanStatus || '安全扫描通过' }}</span>
            </div>
            <div style="font-size:12.5px;color:#374151;display:grid;grid-template-columns:1fr 1fr;gap:8px;margin-bottom:12px">
              <div>制品文件：<code>{{ m.artifact.fileName }}</code></div>
              <div>包体积：<strong>{{ m.artifact.size }}</strong></div>
              <div style="grid-column:span 2">SHA-256 校验值：<code>{{ m.artifact.sha256 }}</code></div>
            </div>
            <button class="btn btn-outline btn-sm" @click="toast(`✓ 已开始下载离线制品包 ${m.artifact.fileName}`)">⬇ 下载本地制品 Zip 包</button>
          </div>

          <div class="card">
            <h3 style="font-size:15px;margin-bottom:12px">已注册 Tools 列表</h3>
            <div v-for="t in m.tools || []" :key="t.toolName" class="tool-item">
              <div>
                <div style="display:flex;align-items:center;gap:8px;margin-bottom:4px">
                  <strong>{{ t.toolCnName }}</strong>
                  <code>{{ t.toolName }}</code>
                  <span class="badge" :class="t.riskLevel === 'HIGH_RISK' ? 'badge-red' : t.riskLevel === 'WRITE' ? 'badge-blue' : 'badge-green'">
                    {{ t.riskLevel === 'HIGH_RISK' ? '高危 · 需HITL确认' : t.riskLevel === 'WRITE' ? '写操作' : '只读' }}
                  </span>
                </div>
                <div style="font-size:12px;color:#6b7280">{{ t.desc }}</div>
              </div>
              <div style="display:flex;gap:10px;align-items:center">
                <button class="btn-link" @click="jumpToInspector(t.toolName)">在线测试</button>
                <button class="btn-link" @click="schemaTool = t">参数 Schema →</button>
              </div>
            </div>
          </div>
        </template>

        <template v-else>
          <div class="card">
            <div style="display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap;margin-bottom:14px">
              <div style="display:flex;gap:10px;align-items:center">
                <label class="form-label" style="margin:0">选择工具：</label>
                <select v-model="selectedToolName" class="form-select" style="width:260px" @change="syncFromSelectedTool">
                  <option v-for="t in m.tools || []" :key="t.toolName" :value="t.toolName">{{ t.toolCnName }} ({{ t.toolName }})</option>
                </select>
                <span v-if="selectedTool" class="badge" :class="selectedTool.riskLevel === 'HIGH_RISK' ? 'badge-red' : selectedTool.riskLevel === 'WRITE' ? 'badge-blue' : 'badge-green'">
                  {{ selectedTool.riskLevel }}
                </span>
              </div>
              <div style="display:flex;gap:8px;align-items:center">
                <div style="display:inline-flex;border:1px solid #d1d5db;border-radius:6px;overflow:hidden">
                  <button class="btn btn-sm" :class="inputMode === 'form' ? 'btn-primary' : 'btn-secondary'" style="border-radius:0;border:none" @click="switchInputMode('form')">表单模式</button>
                  <button class="btn btn-sm" :class="inputMode === 'json' ? 'btn-primary' : 'btn-secondary'" style="border-radius:0;border:none" @click="switchInputMode('json')">Raw JSON</button>
                </div>
                <button class="btn btn-outline btn-sm" @click="fillExample">✨ 一键填充示例</button>
                <button class="btn btn-primary btn-sm" @click="runInvoke(false)">▶ 执行工具调用</button>
              </div>
            </div>

            <div v-if="inputMode === 'form'" style="margin-bottom:14px">
              <div v-if="schemaFields.length" style="display:grid;grid-template-columns:1fr 1fr;gap:12px">
                <div v-for="f in schemaFields" :key="f.name" class="form-group" style="margin-bottom:4px">
                  <label class="form-label">
                    <span v-if="f.required" style="color:#dc2626">* </span>
                    <code>{{ f.name }}</code>
                    <span style="font-weight:400;color:#6b7280;margin-left:6px">({{ f.type }})</span>
                  </label>
                  <input
                    v-if="f.type === 'number' || f.type === 'integer'"
                    type="number"
                    class="form-input"
                    :value="formValues[f.name]"
                    :placeholder="f.description"
                    @input="updateFormField(f.name, Number($event.target.value))"
                  />
                  <input
                    v-else
                    type="text"
                    class="form-input"
                    :value="formValues[f.name]"
                    :placeholder="f.description"
                    @input="updateFormField(f.name, $event.target.value)"
                  />
                  <div style="font-size:11px;color:#9ca3af;margin-top:2px">{{ f.description }}</div>
                </div>
              </div>
              <div v-else style="padding:14px;background:#f8fafc;border-radius:8px;font-size:12.5px;color:#6b7280">
                该工具未声明结构化属性，请切换至 <strong>Raw JSON</strong> 模式输入参数。
              </div>
            </div>

            <div v-else class="form-group">
              <label class="form-label">请求参数 (Raw JSON，与表单模式实时双向同步)</label>
              <textarea v-model="rawArgs" class="form-textarea" rows="7" style="font-family:monospace" @input="syncJsonToForm"></textarea>
              <div v-if="jsonError" style="color:#dc2626;font-size:12px;margin-top:4px">JSON 语法错误：{{ jsonError }}</div>
            </div>

            <div v-if="invokeResult" style="background:#0f172a;color:#e2e8f0;padding:14px;border-radius:8px;font-family:monospace;font-size:12px">
              <div style="display:flex;justify-content:space-between;margin-bottom:8px;color:#34d399">
                <span>HTTP {{ invokeResult.statusCode }} · 耗时 {{ invokeResult.latencyMs }}ms</span>
                <span>x-sg-mcp-message-id: {{ invokeResult.messageId }}</span>
              </div>
              <pre style="white-space:pre-wrap">{{ JSON.stringify(invokeResult.result, null, 2) }}</pre>
            </div>
          </div>
        </template>
      </div>

      <aside class="card" style="position:sticky;top:74px">
        <h3 style="font-size:15px;margin-bottom:10px">网关连接凭证与接入配置</h3>
        <template v-if="activeSub">
          <div style="background:#ecfdf5;border:1px solid #86efac;border-radius:8px;padding:10px 12px;margin-bottom:12px;font-size:12px;color:#065f46">
            <strong>● {{ activeSub.grantType === 'TRIAL' ? '个人自助试用生效中' : '正式应用授权生效中' }}</strong>
            <div style="margin-top:4px">应用：{{ activeSub.appName }} · 有效期至 {{ activeSub.expireAt }}</div>
          </div>
          <div v-if="m.invokeMode !== 'LOCAL'" style="display:flex;gap:6px;margin-bottom:8px">
            <button type="button" class="pill" :class="{ active: configKeyMode === 'PAT' }" style="flex:1;justify-content:center;font-size:11.5px;padding:4px 6px" @click="configKeyMode = 'PAT'">个人端 (PAT)</button>
            <button type="button" class="pill" :class="{ active: configKeyMode === 'APP' }" style="flex:1;justify-content:center;font-size:11.5px;padding:4px 6px" @click="configKeyMode = 'APP'">企业应用 (App Key)</button>
          </div>
          <div v-if="m.invokeMode !== 'LOCAL'" style="font-size:11px;color:#64748b;margin-bottom:8px;line-height:1.45">
            {{ configKeyMode === 'PAT'
              ? '💡 适用于本机 Cursor / WorkBuddy / 个人豆包（请在 P05 获取个人 PAT 明文）。'
              : '💡 适用于企业豆包 / Dify / 团队机器人（请在 C01 获取该应用 app_live_* 明文）。' }}
          </div>
          <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:6px;gap:6px">
            <span style="font-size:12px;font-weight:600">{{ m.invokeMode === 'LOCAL' ? 'Cursor / WorkBuddy / Claude 本地配置' : (configKeyMode === 'PAT' ? '个人客户端统一配置 (PAT)' : '企业应用统一配置 (App Key)') }}</span>
            <div style="display:inline-flex;align-items:center;gap:6px">
              <button v-if="m.invokeMode !== 'LOCAL'" type="button" class="btn btn-outline btn-sm" style="padding:2px 6px;font-size:12px" :title="reveal ? '隐藏明文密钥' : '显示明文密钥'" @click="reveal = !reveal">{{ reveal ? '🙈' : '👁' }}</button>
              <button type="button" class="btn btn-outline btn-sm" style="padding:2px 6px;font-size:12px" title="复制配置 JSON" @click="copyConfig">📋</button>
            </div>
          </div>
          <pre class="code-block" style="margin-bottom:12px">{{ configJson }}</pre>
          <div style="display:flex;gap:8px">
            <button class="btn btn-primary btn-sm" style="flex:1" @click="copyConfig">复制配置 JSON</button>
            <button v-if="m.invokeMode !== 'LOCAL'" class="btn btn-outline btn-sm" style="flex:1" @click="router.push('/portal/playground')">去实验场体验 →</button>
          </div>
          <div v-if="m.invokeMode === 'LOCAL'" style="margin-top:8px;font-size:11.5px;color:#64748b">
            💡 Local Stdio 服务请复制上方配置至 Cursor / Claude Code / Antigravity 本地运行（AI 实验场仅挂载 Remote MCP）。
          </div>
        </template>
        <div v-else style="text-align:center;padding:24px 10px;color:#6b7280;font-size:12.5px">
          您尚未开通该 MCP 的访问凭证
          <div style="margin-top:12px;display:flex;gap:8px;justify-content:center">
            <button v-if="m.trialEnabled" class="btn btn-outline btn-sm" @click="showTrial = true">自助试用</button>
            <button class="btn btn-primary btn-sm" @click="showFormal = true">申请正式授权</button>
          </div>
        </div>
      </aside>
    </div>

    <!-- P02-M1 参数 Schema 抽屉 -->
    <div v-if="schemaTool" class="drawer-backdrop" @click.self="schemaTool = null">
      <div class="drawer">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:14px">
          <h3>工具参数 Schema · {{ schemaTool.toolCnName }}</h3>
          <button class="btn-link" @click="schemaTool = null">✕ 关闭</button>
        </div>
        <div style="font-size:12px;color:#6b7280;margin-bottom:12px">工具标识：<code>{{ schemaTool.toolName }}</code></div>
        <p style="font-size:13px;margin-bottom:14px">{{ schemaTool.desc }}</p>
        <pre class="code-block">{{ JSON.stringify(schemaTool.inputSchema || { type: "object", properties: { query: { type: "string" } } }, null, 2) }}</pre>
      </div>
    </div>

    <!-- P02-M3 自助试用确认弹窗 -->
    <div v-if="showTrial" class="backdrop" @click.self="showTrial = false">
      <div class="modal">
        <h3 style="margin-bottom:10px">确认开通 MCP 自助试用？</h3>
        <p style="font-size:13px;color:#4b5563;margin-bottom:16px">
          开通后将即时生成专属试用 Endpoint 与临时 Token：<br />
          • 试用有效期：<strong>{{ m.trialHours || 2 }} 小时</strong><br />
          • 调用限额：<strong>{{ m.trialQuota || 25 }} 次</strong>
        </p>
        <div style="display:flex;justify-content:flex-end;gap:10px">
          <button class="btn btn-secondary" @click="showTrial = false">取消</button>
          <button class="btn btn-primary" @click="confirmTrial">确认开通试用</button>
        </div>
      </div>
    </div>

    <!-- P02-M2 正式授权弹窗 -->
    <div v-if="showFormal" class="backdrop" @click.self="showFormal = false">
      <div class="modal">
        <h3 style="margin-bottom:12px">申请正式授权工单 · {{ m.nameCn }}</h3>
        <div class="form-group">
          <label class="form-label">* 订购应用（来自 C01 机构与应用管理）</label>
          <select v-model="formalForm.appCode" class="form-select">
            <option v-for="a in (m.availableApps || [])" :key="a.appCode" :value="a.appCode" :disabled="['PENDING', 'DISABLED', 'CLOSED'].includes(a.status)">
              {{ a.appCode }} · {{ a.appName }} ({{ a.maxQps }} QPS){{ ['PENDING', 'DISABLED', 'CLOSED'].includes(a.status) ? ' [待激活不可用]' : '' }}
            </option>
          </select>
        </div>
        <div class="form-group">
          <label class="form-label">* 审批方式</label>
          <select v-model="formalForm.approvalMode" class="form-select">
            <option value="ONLINE">线上工单审批（流转至 P06 流程中心）</option>
            <option value="SMS_FAST">密钥管理员短信验证码快速核验（即时生效）</option>
          </select>
        </div>
        <div v-if="formalForm.approvalMode === 'SMS_FAST'" class="form-group">
          <label class="form-label">* 密钥管理员短信验证码（6 位数字）</label>
          <div style="display:flex;gap:8px">
            <input v-model="formalForm.smsCode" class="form-input" maxlength="6" placeholder="请输入 6 位验证码（演示测试码 123456）" />
            <button type="button" class="btn btn-outline btn-sm" style="white-space:nowrap" @click="sendFormalSms">获取验证码</button>
          </div>
        </div>
        <div class="form-group"><label class="form-label">* 申请理由</label><textarea v-model="formalForm.reason" class="form-textarea" rows="3"></textarea></div>
        <div style="display:flex;justify-content:flex-end;gap:10px">
          <button class="btn btn-secondary" @click="showFormal = false">取消</button>
          <button class="btn btn-primary" @click="submitFormal">提交授权申请</button>
        </div>
      </div>
    </div>

    <!-- HITL 二次确认弹窗 -->
    <div v-if="showHitl" class="backdrop" @click.self="showHitl = false">
      <div class="modal">
        <h3 style="color:#b91c1c;margin-bottom:10px">⚠ 高危工具人工二次确认 (HITL)</h3>
        <p style="font-size:13px;color:#7f1d1d;margin-bottom:16px">您即将调用高危工具 <code>{{ selectedToolName }}</code>，MCP 网关已拦截并要求人工确认后放行。</p>
        <div style="display:flex;justify-content:flex-end;gap:10px">
          <button class="btn btn-secondary" @click="showHitl = false">取消</button>
          <button class="btn btn-danger" @click="showHitl = false; runInvoke(true)">确认放行执行</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, reactive, onMounted } from "vue";
import { useRoute, useRouter } from "vue-router";
import { api, toast } from "../api.js";
import AssetHealthReportCard from "../components/AssetHealthReportCard.vue";
import McpPolicyTopologyCard from "../components/McpPolicyTopologyCard.vue";

const route = useRoute();
const router = useRouter();
const m = ref(null);
const coveredBundles = ref([]);
const tab = ref("detail");
const reveal = ref(false);
const configKeyMode = ref("PAT");
const myPatMasked = ref("");
const myPatRaw = ref("");
const schemaTool = ref(null);
const showTrial = ref(false);
const showFormal = ref(false);
const showHitl = ref(false);
const selectedToolName = ref("");
const inputMode = ref("form");
const formValues = reactive({});
const rawArgs = ref("{}");
const jsonError = ref("");
const invokeResult = ref(null);
const formalForm = reactive({ appCode: "00601001", approvalMode: "ONLINE", smsCode: "", reason: "用于企业智能体业务查询与流程编排。" });

function sendFormalSms() {
  toast("已向密钥管理员发送 6 位短信验证码（演示环境测试码：123456）");
}

const activeSub = computed(() => m.value?.mySubscriptions?.[0] || null);
const selectedTool = computed(() => (m.value?.tools || []).find((t) => t.toolName === selectedToolName.value) || null);
const schemaFields = computed(() => {
  const props = selectedTool.value?.inputSchema?.properties || {};
  const req = new Set(selectedTool.value?.inputSchema?.required || []);
  return Object.entries(props).map(([name, def]) => ({
    name,
    type: def.type || "string",
    description: def.description || "",
    defaultVal: def.default ?? "",
    required: req.has(name),
  }));
});

const configJson = computed(() => {
  if (!m.value || !activeSub.value) return "";
  if (m.value.invokeMode === "LOCAL") {
    const art = m.value.artifact || {};
    const cmdStr = String(art.startCommand || "").trim();
    let command = "npx";
    let args = ["-y", art.packageName || m.value.nameEn];
    if (cmdStr) {
      const parts = cmdStr.split(/\s+/).filter(Boolean);
      if (parts.length > 0) {
        command = parts[0];
        args = parts.slice(1);
      }
    }
    return JSON.stringify({
      mcpServers: {
        [m.value.nameEn]: {
          command,
          args,
        },
      },
    }, null, 2);
  }
  const bearerPlaceholder = configKeyMode.value === "PAT"
    ? (reveal.value && myPatRaw.value ? myPatRaw.value : (myPatMasked.value || "ih_pat_请从P05轮换获取明文PAT"))
    : (reveal.value && activeSub.value.token ? activeSub.value.token : `app_live_请从C01应用(${activeSub.value.appCode || '当前应用'})获取明文Key`);
  return JSON.stringify({
    mcpServers: {
      [m.value.nameEn]: {
        transport: "streamable-http",
        url: `http://127.0.0.1:8080/mcp/v1/${m.value.mcpCode}`,
        headers: { Authorization: `Bearer ${bearerPlaceholder}` },
      },
    },
  }, null, 2);
});

function syncFromSelectedTool() {
  Object.keys(formValues).forEach((k) => delete formValues[k]);
  const t = selectedTool.value;
  const example = t?.requestExample ? { ...t.requestExample } : {};
  for (const f of schemaFields.value) {
    formValues[f.name] = example[f.name] !== undefined ? example[f.name] : f.defaultVal;
  }
  rawArgs.value = JSON.stringify(Object.keys(formValues).length ? { ...formValues } : example, null, 2);
  jsonError.value = "";
}

function updateFormField(name, val) {
  formValues[name] = val;
  rawArgs.value = JSON.stringify({ ...formValues }, null, 2);
  jsonError.value = "";
}

function syncJsonToForm() {
  try {
    const parsed = JSON.parse(rawArgs.value || "{}");
    jsonError.value = "";
    if (parsed && typeof parsed === "object" && !Array.isArray(parsed)) {
      Object.keys(formValues).forEach((k) => delete formValues[k]);
      Object.assign(formValues, parsed);
    }
  } catch (e) {
    jsonError.value = e.message;
  }
}

function switchInputMode(next) {
  if (next === "form") syncJsonToForm();
  else rawArgs.value = JSON.stringify({ ...formValues }, null, 2);
  inputMode.value = next;
}

function fillExample() {
  syncFromSelectedTool();
  toast("✓ 已一键填充当前工具标准示例参数");
}

function jumpToInspector(toolName) {
  selectedToolName.value = toolName;
  syncFromSelectedTool();
  tab.value = "inspector";
}

async function load() {
  const [detail, patRes, covRes] = await Promise.all([
    api(`/api/v1/market/mcps/${route.params.code}`),
    api("/api/v1/pat").catch(() => null),
    api(`/api/v1/portal/bundles/covered-by/${route.params.code}`).catch(() => null),
  ]);
  m.value = detail;
  coveredBundles.value = covRes?.bundles || [];
  if (patRes?.patMasked) myPatMasked.value = patRes.patMasked;
  if (patRes?.patToken) myPatRaw.value = patRes.patToken;
  if (m.value.tools?.length) {
    selectedToolName.value = m.value.tools[0].toolName;
    syncFromSelectedTool();
  }
}

function copyConfig() {
  navigator.clipboard?.writeText(configJson.value);
  toast("✓ 已复制标准客户端接入 JSON 配置");
}

async function confirmTrial() {
  const r = await api("/api/v1/subscriptions/trial", { method: "POST", body: { mcpCode: m.value.mcpCode } });
  showTrial.value = false;
  toast(r.message);
  await load();
}

async function submitFormal() {
  const r = await api("/api/v1/subscriptions/formal", { method: "POST", body: { mcpCode: m.value.mcpCode, ...formalForm } });
  showFormal.value = false;
  toast(r.message);
  await load();
}

async function runInvoke(hitlConfirmed) {
  try {
    const args = inputMode.value === "form" ? { ...formValues } : JSON.parse(rawArgs.value || "{}");
    invokeResult.value = await api("/api/v1/inspector/invoke", {
      method: "POST",
      body: { mcpCode: m.value.mcpCode, toolName: selectedToolName.value, arguments: args, hitlConfirmed },
    });
    toast("✓ 工具调用成功");
  } catch (e) {
    if (String(e.message).includes("HITL")) showHitl.value = true;
    else toast(e.message);
  }
}

onMounted(load);
</script>
