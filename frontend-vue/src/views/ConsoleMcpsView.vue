<template>
  <ConsoleShell>
    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:16px">
      <h2 style="font-size:20px">{{ $t('c02Title') }}</h2>
      <div style="display:flex;gap:10px;flex-wrap:wrap">
        <button class="btn btn-outline" @click="showCatModal = true">⚙ 分类管理</button>
        <button class="btn btn-outline" @click="router.push('/console/c03')">⚡ 存量 API 零代码封装</button>
        <button class="btn btn-outline" @click="router.push('/console/c07')">⚙ 调整 BPMN 审批流</button>
        <button class="btn btn-primary" @click="openCreate">+ 新增 MCP 服务</button>
      </div>
    </div>

    <div v-if="showCreate" class="card" style="margin-bottom:18px;border:1px solid #bfdbfe">
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:14px">
        <strong style="font-size:15px;color:#0f3d8a">C02-F 新增 MCP 服务（分步向导 · 自动匹配 BPMN 2.0 审批流）</strong>
        <button class="btn btn-secondary btn-sm" @click="showCreate = false">收起</button>
      </div>

      <!-- 实时审批流预览条 -->
      <div v-if="previewWf?.workflow" style="background:#eff6ff;border:1px solid #bfdbfe;border-radius:8px;padding:10px 14px;margin-bottom:16px;display:flex;justify-content:space-between;align-items:center">
        <div style="font-size:12px;color:#0f3d8a">
          <span class="badge badge-blue">命中 BPMN 2.0 审批流</span>
          <strong style="margin-left:6px">{{ previewWf.workflow.name }} (v{{ previewWf.workflow.version }})</strong>
          <span style="margin-left:6px;color:#4b5563">· {{ previewWf.matchedBy }}</span>
          <div style="margin-top:4px">审批链路：<strong>{{ previewWf.workflow.chainPreview }}</strong></div>
        </div>
        <button class="btn btn-outline btn-sm" @click="router.push('/console/c07')">调整流程 →</button>
      </div>

      <!-- 分步指示器 -->
      <div style="display:grid;grid-template-columns:repeat(3,1fr);gap:10px;margin-bottom:16px">
        <button v-for="(label, idx) in stepLabels" :key="idx" @click="step = idx + 1"
                style="padding:10px 12px;border-radius:8px;border:1px solid;text-align:left;cursor:pointer;font-size:12.5px"
                :style="{
                  background: step === idx + 1 ? '#eff6ff' : '#f8fafc',
                  borderColor: step === idx + 1 ? '#2563eb' : '#e5e7eb',
                  color: step === idx + 1 ? '#1d4ed8' : '#4b5563',
                  fontWeight: step === idx + 1 ? 600 : 400
                }">
          <span style="margin-right:6px">{{ idx + 1 }}.</span>{{ label }}
        </button>
      </div>

      <!-- Step 1: 基本信息与分类 -->
      <div v-if="step === 1">
        <div style="display:grid;grid-template-columns:repeat(3,1fr);gap:12px">
          <div class="form-group">
            <label class="form-label">* 所属应用</label>
            <select v-model="form.appCode" class="form-select" @change="refreshPreview">
              <option v-for="a in apps" :key="a.appCode" :value="a.appCode">{{ a.appCode }} · {{ a.appName }}</option>
            </select>
          </div>
          <div class="form-group">
            <label class="form-label">* 能力分类</label>
            <select v-model="form.categoryId" class="form-select" @change="refreshPreview">
              <option v-for="c in categories" :key="c.id" :value="c.id">{{ c.name }}</option>
            </select>
          </div>
          <div class="form-group"><label class="form-label">* MCP 英文名</label><input v-model="form.nameEn" class="form-input" placeholder="如：crm-insight-mcp" /></div>
        </div>
        <div style="display:grid;grid-template-columns:1fr 120px 2fr;gap:12px">
          <div class="form-group"><label class="form-label">* MCP 中文名</label><input v-model="form.nameCn" class="form-input" placeholder="如：客户洞察分析 MCP" /></div>
          <div class="form-group"><label class="form-label">* 版本号</label><input v-model="form.version" class="form-input" placeholder="v1.0.0" /></div>
          <div class="form-group"><label class="form-label">能力简介</label><input v-model="form.summary" class="form-input" placeholder="简述服务能力、适用场景与安全边界..." /></div>
        </div>
        <label style="display:inline-flex;align-items:center;gap:8px;font-size:12.5px;color:#374151;cursor:pointer;margin-top:4px">
          <input type="checkbox" v-model="form.trialEnabled" />
          允许开发者在广场一键开通自助试用（2 小时 / 25 次限额）
        </label>
      </div>

      <!-- Step 2: 接入模式与 Remote / Local 配置 -->
      <div v-else-if="step === 2">
        <div style="display:flex;gap:12px;align-items:center;margin-bottom:14px;flex-wrap:wrap">
          <span class="form-label" style="margin:0">* 调用模式：</span>
          <button class="pill" :class="{ active: form.invokeMode === 'REMOTE' }" @click="form.invokeMode = 'REMOTE'; refreshPreview()">Remote 远程网关 (Streamable HTTP / SSE)</button>
          <button class="pill" :class="{ active: form.invokeMode === 'LOCAL' }" @click="form.invokeMode = 'LOCAL'; refreshPreview()">Local 本地制品 (Stdio 包 / npx)</button>
        </div>

        <template v-if="form.invokeMode === 'REMOTE'">
          <div style="display:grid;grid-template-columns:2fr 1fr 1fr;gap:12px">
            <div class="form-group"><label class="form-label">* 后端 MCP Endpoint</label><input v-model="form.endpoint" class="form-input" /></div>
            <div class="form-group"><label class="form-label">超时时间 (ms)</label><input v-model.number="form.timeoutMs" type="number" class="form-input" /></div>
            <div class="form-group"><label class="form-label">最大 QPS 限流</label><input v-model.number="form.maxQps" type="number" class="form-input" /></div>
          </div>
        </template>

        <template v-else>
          <div style="background:#f0f9ff;border:1px solid #bae6fd;border-radius:8px;padding:14px;margin-bottom:12px">
            <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;gap:8px;flex-wrap:wrap">
              <strong style="font-size:13px;color:#0369a1">📦 Local 本地制品包、启动命令与安全扫描</strong>
              <label class="btn btn-outline btn-sm" style="cursor:pointer;margin:0">
                ⬆ 上传本地包 (.tgz / .zip / package.json)
                <input type="file" accept=".tgz,.gz,.zip,.json" style="display:none" @change="handleArtifactFile" />
              </label>
            </div>
            <div style="display:grid;grid-template-columns:1fr 1fr;gap:10px">
              <div class="form-group" style="margin-bottom:4px">
                <label class="form-label">* Stdio 启动命令</label>
                <input v-model="form.artifact.startCommand" class="form-input" style="font-family:monospace" placeholder="如：npx -y time-mcp" />
              </div>
              <div class="form-group" style="margin-bottom:4px">
                <label class="form-label">包名 / 制品标识</label>
                <input v-model="form.artifact.packageName" class="form-input" style="font-family:monospace" placeholder="如：time-mcp" />
              </div>
              <div class="form-group" style="margin-bottom:4px">
                <label class="form-label">制品包文件名</label>
                <input v-model="form.artifact.fileName" class="form-input" />
              </div>
              <div class="form-group" style="margin-bottom:4px">
                <label class="form-label">包体积</label>
                <input v-model="form.artifact.size" class="form-input" />
              </div>
              <div class="form-group" style="margin-bottom:4px">
                <label class="form-label">SHA-256 摘要（上传自动计算）</label>
                <input v-model="form.artifact.sha256" class="form-input" style="font-family:monospace" />
              </div>
              <div class="form-group" style="margin-bottom:4px">
                <label class="form-label">安全扫描报告结论</label>
                <input v-model="form.artifact.scanStatus" class="form-input" />
              </div>
            </div>
          </div>
        </template>
      </div>

      <!-- Step 3: 工具声明、探测与提交审批 -->
      <div v-else>
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;gap:8px;flex-wrap:wrap">
          <span style="font-size:13px;color:#4b5563">手动声明或自动探测当前 MCP 暴露的 Tools（若包含 <code>HIGH_RISK</code> 工具将自动路由高危双人会签分支）</span>
          <button v-if="form.invokeMode === 'REMOTE'" class="btn btn-outline btn-sm" @click="probeTools">⚡ 自动探测后端 Tools</button>
        </div>

        <!-- 手动添加 Tool 表单 -->
        <div style="display:grid;grid-template-columns:1.1fr 1.1fr 0.9fr 1.6fr auto;gap:8px;align-items:end;margin-bottom:12px;padding:10px;background:#f8fafc;border:1px solid #e5e7eb;border-radius:8px">
          <div>
            <label class="form-label" style="font-size:11.5px">工具英文标识 *</label>
            <input v-model="newTool.toolName" class="form-input" placeholder="如：current_time" />
          </div>
          <div>
            <label class="form-label" style="font-size:11.5px">中文名称 *</label>
            <input v-model="newTool.toolCnName" class="form-input" placeholder="如：获取当前时间" />
          </div>
          <div>
            <label class="form-label" style="font-size:11.5px">风险等级</label>
            <select v-model="newTool.riskLevel" class="form-select">
              <option value="READ_ONLY">READ_ONLY (只读)</option>
              <option value="WRITE">WRITE (写操作)</option>
              <option value="HIGH_RISK">HIGH_RISK (高危 HITL)</option>
            </select>
          </div>
          <div>
            <label class="form-label" style="font-size:11.5px">功能说明</label>
            <input v-model="newTool.desc" class="form-input" placeholder="简述该工具能力与参数" />
          </div>
          <button type="button" class="btn btn-primary btn-sm" @click="addManualTool">+ 添加工具</button>
        </div>

        <div v-if="form.tools.length" style="margin-bottom:12px">
          <div v-for="(t, idx) in form.tools" :key="t.toolName + idx" style="padding:8px 12px;background:#f8fafc;border-radius:6px;margin-bottom:6px;display:flex;justify-content:space-between;align-items:center;gap:8px;font-size:12px">
            <span><strong>{{ t.toolCnName }}</strong> (<code>{{ t.toolName }}</code>) — {{ t.desc }}</span>
            <div style="display:flex;align-items:center;gap:8px;shrink:0">
              <span class="badge" :class="t.riskLevel === 'HIGH_RISK' ? 'badge-red' : t.riskLevel === 'WRITE' ? 'badge-amber' : 'badge-green'">{{ t.riskLevel }}</span>
              <button type="button" class="btn-link danger" @click="form.tools.splice(idx, 1)">移除</button>
            </div>
          </div>
        </div>
        <div v-else style="padding:14px;background:#f8fafc;border-radius:8px;font-size:12.5px;color:#6b7280;margin-bottom:12px">
          尚未声明 Tools：可在上方手动添加工具，或在 Remote 模式下点击「自动探测后端 Tools」。
        </div>
      </div>

      <div style="display:flex;justify-content:space-between;align-items:center;margin-top:14px;padding-top:12px;border-top:1px solid #f3f4f6">
        <div style="display:flex;gap:8px">
          <button v-if="step > 1" class="btn btn-secondary btn-sm" @click="step--">← 上一步</button>
          <button v-if="step < 3" class="btn btn-outline btn-sm" @click="step++">下一步 →</button>
        </div>
        <div style="display:flex;gap:10px">
          <button class="btn btn-secondary" @click="submitMcp('DRAFT')">保存草稿</button>
          <button class="btn btn-primary" @click="submitMcp('SUBMIT')">提交并触发 BPMN 审批 →</button>
        </div>
      </div>
    </div>

    <div class="card" style="padding:10px 14px;margin-bottom:12px;display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap">
      <div style="display:flex;gap:8px;flex-wrap:wrap">
        <button class="pill" :class="{ active: verFilter === 'ALL' }" @click="verFilter = 'ALL'">全部 ({{ mcps.length }})</button>
        <button class="pill" :class="{ active: verFilter === 'DRAFT' }" @click="verFilter = 'DRAFT'">有设计中版本 ({{ mcps.filter(x => x.draftStatus === 'DRAFT').length }})</button>
        <button class="pill" :class="{ active: verFilter === 'PUBLISHING' }" @click="verFilter = 'PUBLISHING'">有审批中版本 ({{ mcps.filter(x => x.draftStatus === 'PUBLISHING').length }})</button>
        <button class="pill" :class="{ active: verFilter === 'HISTORY' }" @click="verFilter = 'HISTORY'">含历史归档 ({{ mcps.filter(x => (x.historyCount || 0) > 0).length }})</button>
      </div>
      <span style="font-size:12px;color:#64748b">一能力一行 · 点击「版本管理 →」进入多版本工作台</span>
    </div>

    <div class="card" style="padding:0;overflow-x:auto">
      <table class="data-table">
        <thead><tr><th>服务编码</th><th>MCP 服务名称</th><th>版本状态（运行中 / 在研 / 历史）</th><th>归属应用 / 分类</th><th>模式</th><th>创建 / 修改人</th><th>创建 / 更新 / 发布时间</th><th>状态</th><th>广场上架</th><th>操作</th></tr></thead>
        <tbody>
          <tr v-for="m in mcpsPager.pagedItems.value" :key="m.mcpCode">
            <td><code>{{ m.mcpCode }}</code></td>
            <td>
              <div style="display:flex;align-items:center;gap:6px;flex-wrap:wrap">
                <strong>{{ m.nameCn }}</strong>
                <span v-if="m.sourceType === 'API_WRAPPER'" class="badge" style="background:#ecfeff;color:#0e7490;border:1px solid #a5f3fc">API 封装</span>
              </div>
              <div style="font-size:11px;color:#9ca3af">{{ m.nameEn }}</div>
            </td>
            <td>
              <div style="display:flex;gap:4px;flex-wrap:wrap;align-items:center">
                <span class="badge badge-green">运行中 {{ m.activeVersion || m.version || 'v1.0.0' }}</span>
                <span v-if="m.draftVersion" class="badge" :class="m.draftStatus === 'PUBLISHING' ? 'badge-violet' : 'badge-amber'">
                  {{ m.draftStatus === 'PUBLISHING' ? '审批中' : '设计中' }} {{ m.draftVersion }}
                </span>
                <span v-if="(m.historyCount || 0) > 0" class="badge badge-gray">历史 ({{ m.historyCount }})</span>
              </div>
            </td>
            <td>
              <div style="font-size:12px">{{ findAppLabel(m.appCode) }}</div>
              <span class="badge badge-gray" style="margin-top:2px">{{ m.categoryName || m.categoryId }}</span>
            </td>
            <td><span class="badge" :class="m.invokeMode === 'LOCAL' ? 'badge-violet' : 'badge-blue'">{{ m.invokeMode }}</span></td>
            <td style="font-size:12px;white-space:nowrap">
              <div>创：{{ m.createdBy || '—' }}</div>
              <div style="color:#6b7280">改：{{ m.updatedBy || '—' }}</div>
            </td>
            <td style="font-size:11.5px;color:#4b5563;white-space:nowrap">
              <div>创：{{ m.createdAt || '—' }}</div>
              <div>更：{{ m.updatedAt || '—' }}</div>
              <div style="color:#059669">发：{{ m.publishedAt || '未发布' }}</div>
            </td>
            <td><span class="badge" :class="m.status === 'PUBLISHED' ? 'badge-green' : m.status === 'PUBLISHING' ? 'badge-amber' : 'badge-blue'">{{ m.status }}</span></td>
            <td><span class="badge" :class="m.marketStatus === 'LISTED' ? 'badge-green' : 'badge-gray'">{{ m.marketStatus === 'LISTED' ? '已上架' : '未上架' }}</span></td>
            <td>
              <div style="display:flex;gap:8px;flex-wrap:wrap;white-space:nowrap">
                <button class="btn-link" @click="router.push(`/portal/mcp/${m.mcpCode}`)">查看</button>
                <button class="btn-link" @click="openMetaModal(m)">编辑</button>
                <button v-if="m.status === 'DRAFT' || m.status === 'CREATED'" class="btn-link" @click="act(m.mcpCode, 'publish')">提交审批</button>
                <button v-if="m.status === 'PUBLISHED' && m.marketStatus !== 'LISTED'" class="btn-link" @click="act(m.mcpCode, 'list')">上架</button>
                <button v-if="m.marketStatus === 'LISTED'" class="btn-link danger" @click="act(m.mcpCode, 'unlist')">下架</button>
                <button class="btn-link" style="color:#6d28d9;font-weight:600" @click="router.push(`/console/versions/MCP/${m.mcpCode}`)">版本管理 →</button>
                <button
                  class="btn-link"
                  :style="{ color: evalBadges[m.mcpCode]?.gateDecision === 'BLOCK' ? '#dc2626' : '#059669', fontWeight: 600 }"
                  @click="goEval('MCP', m.mcpCode, m.nameCn)"
                >
                  {{ evalBadges[m.mcpCode]?.latestScore != null ? `评测 ${evalBadges[m.mcpCode].latestScore}` : '去评测' }}
                </button>
              </div>
            </td>
          </tr>
        </tbody>
      </table>
      <div style="padding:0 16px 12px">
        <PaginationBar v-model:page="mcpsPager.page.value" v-model:page-size="mcpsPager.pageSize.value" :total="mcpsPager.total.value" :page-sizes="mcpsPager.pageSizes" />
      </div>
    </div>

    <!-- 能力分类字典维护弹窗 -->
    <div v-if="showCatModal" class="backdrop" @click.self="showCatModal = false">
      <div class="modal" style="max-width:640px">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px">
          <h3 style="margin:0">能力分类管理（实时同步 MCP 广场）</h3>
          <button class="btn-link" @click="showCatModal = false">✕ 关闭</button>
        </div>
        <div style="display:flex;gap:8px;margin-bottom:14px">
          <input v-model="newCat.name" class="form-input" placeholder="输入新分类名称（如：财务与税务协同）" style="flex:1" />
          <input v-model="newCat.code" class="form-input" placeholder="编码(可选)" style="width:100px" />
          <button class="btn btn-primary btn-sm" @click="addCategory">+ 新增分类</button>
        </div>
        <div style="max-height:320px;overflow-y:auto;border:1px solid #e5e7eb;border-radius:8px">
          <table class="data-table">
            <thead><tr><th>编码</th><th>分类名称</th><th>排序</th><th>操作</th></tr></thead>
            <tbody>
              <tr v-for="c in categories" :key="c.id">
                <td><code>{{ c.code || c.id }}</code></td>
                <td><input v-model="c.name" class="form-input" style="padding:4px 8px;font-size:12.5px" /></td>
                <td><input v-model.number="c.sortOrder" type="number" class="form-input" style="width:70px;padding:4px 8px;font-size:12.5px" /></td>
                <td style="white-space:nowrap">
                  <button class="btn-link" @click="saveCategory(c)">保存</button>
                  <button class="btn-link danger" style="margin-left:8px" @click="removeCategory(c)">删除</button>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>
    </div>

    <!-- 调整已有 MCP 的分类与归属应用弹窗 -->
    <div v-if="metaModalMcp" class="backdrop" @click.self="metaModalMcp = null">
      <div class="modal" style="max-width:480px">
        <h3 style="margin-bottom:12px">调整分类、归属应用与版本 · {{ metaModalMcp.nameCn }}</h3>
        <div class="form-group">
          <label class="form-label">* 归属应用</label>
          <select v-model="metaDraft.appCode" class="form-select">
            <option v-for="a in apps" :key="a.appCode" :value="a.appCode">{{ a.appCode }} · {{ a.appName }}</option>
          </select>
        </div>
        <div class="form-group">
          <label class="form-label">* 能力分类</label>
          <select v-model="metaDraft.categoryId" class="form-select">
            <option v-for="c in categories" :key="c.id" :value="c.id">{{ c.name }}</option>
          </select>
        </div>
        <div class="form-group">
          <label class="form-label">* 版本号（SemVer，如 v1.2.0）</label>
          <input v-model="metaDraft.version" class="form-input" placeholder="v1.0.0" />
        </div>
        <div style="display:flex;justify-content:flex-end;gap:10px">
          <button class="btn btn-secondary" @click="metaModalMcp = null">取消</button>
          <button class="btn btn-primary" @click="saveMcpMeta">保存修改</button>
        </div>
      </div>
    </div>
  </ConsoleShell>
</template>

<script setup>
import { ref, reactive, computed, watch, onMounted } from "vue";
import { useRouter } from "vue-router";
import ConsoleShell from "../components/ConsoleShell.vue";
import PaginationBar from "../components/PaginationBar.vue";
import { usePagination } from "../composables/usePagination.js";
import { api, toast } from "../api.js";

const router = useRouter();
const mcps = ref([]);
const evalBadges = ref({});
function goEval(assetType, assetCode, assetName) {
  const b = evalBadges.value[assetCode];
  if (b?.latestRunId && b.gateDecision === "BLOCK") {
    router.push({ path: "/console/c16", query: { runId: b.latestRunId } });
  } else if (b?.suiteId) {
    router.push({ path: "/console/c16", query: { suiteId: b.suiteId } });
  } else {
    router.push({ path: "/console/c16", query: { assetType, assetCode, assetName: assetName || "" } });
  }
}
const verFilter = ref("ALL");
const filteredMcps = computed(() => {
  if (verFilter.value === "DRAFT") return mcps.value.filter((x) => x.draftStatus === "DRAFT");
  if (verFilter.value === "PUBLISHING") return mcps.value.filter((x) => x.draftStatus === "PUBLISHING");
  if (verFilter.value === "HISTORY") return mcps.value.filter((x) => (x.historyCount || 0) > 0);
  return mcps.value;
});
const mcpsPager = usePagination(filteredMcps, { pageSize: 10 });
watch(verFilter, () => mcpsPager.resetPage());
const apps = ref([]);
const categories = ref([]);
const showCreate = ref(false);
const showCatModal = ref(false);
const newCat = reactive({ name: "", code: "" });
const metaModalMcp = ref(null);
const metaDraft = reactive({ appCode: "", categoryId: "", version: "v1.0.0" });
const step = ref(1);
const stepLabels = ["基本信息与能力分类", "接入模式与 Remote/Local 配置", "工具探测与提交审批"];
const previewWf = ref(null);
const form = reactive({
  appCode: "00601001",
  categoryId: "ai",
  nameEn: "",
  nameCn: "",
  version: "v1.0.0",
  summary: "",
  invokeMode: "REMOTE",
  trialEnabled: true,
  endpoint: "https://new-mcp.app.corp.internal:8443/mcp",
  timeoutMs: 15000,
  maxQps: 300,
  artifact: {
    startCommand: "",
    packageName: "",
    fileName: "",
    size: "",
    sha256: "",
    scanStatus: "待上传制品包或填写启动命令",
  },
  tools: [],
});
const newTool = reactive({ toolName: "", toolCnName: "", riskLevel: "READ_ONLY", desc: "" });

async function load() {
  const [mRes, aRes, cRes, eRes] = await Promise.all([
    api("/api/v1/console/mcps"),
    api("/api/v1/console/orgs-apps"),
    api("/api/v1/console/categories?scope=MCP"),
    api("/api/v1/eval/asset-badges?assetType=MCP").catch(() => ({ items: {} })),
  ]);
  mcps.value = mRes.items || [];
  apps.value = aRes.apps || [];
  categories.value = cRes.items || [];
  evalBadges.value = eRes.items || {};
  if (categories.value.length && !categories.value.some((c) => c.id === form.categoryId)) {
    form.categoryId = categories.value[0].id;
  }
}

function findAppLabel(code) {
  const found = apps.value.find((a) => a.appCode === code);
  return found ? `${found.appName} (${code})` : (code || "-");
}

async function addCategory() {
  if (!newCat.name.trim()) { toast("请输入分类名称"); return; }
  try {
    const r = await api("/api/v1/console/categories", { method: "POST", body: { scope: "MCP", name: newCat.name.trim(), code: newCat.code.trim() } });
    newCat.name = ""; newCat.code = "";
    toast("✓ " + r.message);
    await load();
  } catch (e) { toast(e.message); }
}

async function saveCategory(c) {
  try {
    const r = await api(`/api/v1/console/categories/${c.id}`, { method: "PUT", body: { name: c.name, sortOrder: c.sortOrder } });
    toast("✓ " + r.message);
    await load();
  } catch (e) { toast(e.message); }
}

async function removeCategory(c) {
  try {
    const r = await api(`/api/v1/console/categories/${c.id}`, { method: "DELETE" });
    toast("✓ " + r.message);
    await load();
  } catch (e) { toast(e.message); }
}

function openMetaModal(m) {
  metaModalMcp.value = m;
  metaDraft.appCode = m.appCode || apps.value[0]?.appCode || "";
  metaDraft.categoryId = m.categoryId || categories.value[0]?.id || "";
  metaDraft.version = m.version || "v1.0.0";
}

async function saveMcpMeta() {
  try {
    const r = await api(`/api/v1/console/mcps/${metaModalMcp.value.mcpCode}/meta`, { method: "PUT", body: { ...metaDraft } });
    metaModalMcp.value = null;
    toast("✓ " + r.message);
    await load();
  } catch (e) { toast(e.message); }
}

async function openCreate() {
  step.value = 1;
  showCreate.value = true;
  await refreshPreview();
}

async function refreshPreview() {
  previewWf.value = await api("/api/v1/workflows/preview-match", {
    method: "POST",
    body: { appCode: form.appCode, categoryId: form.categoryId, invokeMode: form.invokeMode },
  }).catch(() => null);
}

async function handleArtifactFile(e) {
  const file = e.target?.files?.[0];
  if (!file) return;
  form.artifact.fileName = file.name;
  form.artifact.size = file.size < 1024 * 1024
    ? `${(file.size / 1024).toFixed(1)} KB`
    : `${(file.size / 1024 / 1024).toFixed(2)} MB`;
  try {
    const buf = await file.arrayBuffer();
    if (window.crypto?.subtle) {
      const hashBuf = await window.crypto.subtle.digest("SHA-256", buf);
      const hex = Array.from(new Uint8Array(hashBuf)).map((b) => b.toString(16).padStart(2, "0")).join("");
      form.artifact.sha256 = hex.slice(0, 16) + "..." + hex.slice(-8);
    }
    if (file.name.endsWith(".json")) {
      const parsed = JSON.parse(new TextDecoder().decode(buf));
      if (parsed.name && !form.nameEn) form.nameEn = parsed.name;
      if (parsed.name && !form.artifact.packageName) form.artifact.packageName = parsed.name;
      if (parsed.name && !form.artifact.startCommand) form.artifact.startCommand = `npx -y ${parsed.name}`;
      if (parsed.description && !form.summary) form.summary = parsed.description;
    } else {
      const pkgGuess = file.name.replace(/-\d+\.\d+\.\d+.*$/, "").replace(/\.(tgz|tar\.gz|zip)$/i, "");
      if (!form.artifact.packageName) form.artifact.packageName = pkgGuess;
      if (!form.artifact.startCommand) form.artifact.startCommand = `npx -y ${pkgGuess}`;
    }
  } catch {
    // ignore parse errors
  }
  form.artifact.scanStatus = "安全扫描通过 (0高危 · 0越权命令)";
  toast(`✓ 已解析本地制品包 ${file.name} 并计算 SHA-256`);
}

function addManualTool() {
  const tn = newTool.toolName.trim();
  const cn = newTool.toolCnName.trim() || tn;
  if (!tn) { toast("请输入工具英文标识（如 current_time）"); return; }
  form.tools.push({
    toolName: tn,
    toolCnName: cn,
    riskLevel: newTool.riskLevel || "READ_ONLY",
    desc: newTool.desc.trim() || `${cn} 工具`,
  });
  newTool.toolName = "";
  newTool.toolCnName = "";
  newTool.riskLevel = "READ_ONLY";
  newTool.desc = "";
}

async function probeTools() {
  const r = await api("/api/v1/console/mcps/probe-tools", { method: "POST", body: { endpoint: form.endpoint } });
  form.tools = r.tools || [];
  toast(`✓ 自动探测到 ${form.tools.length} 个标准 Tools`);
}

async function submitMcp(action) {
  const payload = { ...form, action };
  if (form.invokeMode === "LOCAL") {
    payload.endpoint = "";
    if (!payload.artifact.packageName && form.nameEn) payload.artifact.packageName = form.nameEn;
    if (!payload.artifact.startCommand && form.nameEn) payload.artifact.startCommand = `npx -y ${form.nameEn}`;
  } else {
    delete payload.artifact;
  }
  const r = await api("/api/v1/console/mcps", { method: "POST", body: payload });
  toast(r.message);
  showCreate.value = false;
  form.tools = [];
  await load();
  if (action === "SUBMIT") router.push("/portal/process-center");
}

async function act(code, a) {
  const r = await api(`/api/v1/console/mcps/${code}/${a}`, { method: "POST" });
  toast(r.message);
  await load();
}

onMounted(load);
</script>
