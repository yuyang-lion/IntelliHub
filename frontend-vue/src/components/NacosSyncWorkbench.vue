<template>
  <div>
    <!-- Header -->
    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:16px;gap:12px;flex-wrap:wrap">
      <div>
        <div style="font-size:12px;color:#64748b;margin-bottom:4px">
          <button class="btn-link" @click="$emit('back')">← 返回存量 API 封装列表</button> / Nacos 服务与 OpenAPI 双向同步
        </div>
        <h2 style="font-size:20px;margin:0">Nacos 服务 / OpenAPI 双向同步中心</h2>
        <div style="font-size:12px;color:#64748b;margin-top:4px">
          正向拉取 Spring Cloud / Dubbo 存量微服务与 OpenAPI 一键生成受控 MCP（强制 BPMN 2.0 审批）；反向将已审批上架且未熔断的 MCP / Skill 元数据注册至 Nacos AI Registry
        </div>
      </div>
      <div style="display:flex;gap:10px;flex-wrap:wrap">
        <button class="btn btn-outline" @click="loadOverview">↻ 刷新状态</button>
        <button class="btn btn-primary" @click="openRegModal(null)">+ 新增 Nacos 注册中心</button>
      </div>
    </div>

    <!-- KPI Row -->
    <div style="display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:12px;margin-bottom:16px">
      <div class="card" style="padding:14px 16px">
        <div style="font-size:12px;color:#64748b">已纳管 Nacos 注册中心</div>
        <div style="font-size:24px;font-weight:800;color:#0f172a;margin-top:4px">{{ kpi.registryCount || 0 }}</div>
      </div>
      <div class="card" style="padding:14px 16px">
        <div style="font-size:12px;color:#64748b">已发现存量微服务</div>
        <div style="font-size:24px;font-weight:800;color:#1d4ed8;margin-top:4px">{{ kpi.pulledServices || 0 }}</div>
      </div>
      <div class="card" style="padding:14px 16px">
        <div style="font-size:12px;color:#64748b">已一键转受控 MCP</div>
        <div style="font-size:24px;font-weight:800;color:#059669;margin-top:4px">{{ kpi.wrappedMcps || 0 }}</div>
      </div>
      <div class="card" style="padding:14px 16px">
        <div style="font-size:12px;color:#64748b">反向注册至 Nacos AI</div>
        <div style="font-size:24px;font-weight:800;color:#7c3aed;margin-top:4px">{{ kpi.pushedAssets || 0 }}</div>
      </div>
    </div>

    <!-- Active Registry Selector Card -->
    <div class="card" style="margin-bottom:16px;padding:14px 16px">
      <div style="display:flex;justify-content:space-between;align-items:center;gap:12px;flex-wrap:wrap">
        <div style="display:flex;align-items:center;gap:10px;flex-wrap:wrap">
          <strong style="font-size:13.5px">当前操作注册中心：</strong>
          <select v-model="activeRegId" class="form-select" style="width:auto;min-width:260px;padding:6px 10px;font-size:13px">
            <option v-for="r in registries" :key="r.id" :value="r.id">
              {{ r.name }} ({{ r.namespaceId }} · {{ r.groupName }})
            </option>
          </select>
          <span v-if="activeReg" class="badge" :class="statusBadgeClass(activeReg.lastStatus)">
            {{ statusLabel(activeReg.lastStatus) }}
          </span>
          <span v-if="activeReg?.hasSecret" class="badge badge-green">AES-256 加密凭据</span>
        </div>
        <div v-if="activeReg" style="display:flex;gap:8px;flex-wrap:wrap">
          <button class="btn btn-outline btn-sm" :disabled="busy" @click="testReg">⚡ 测试连通</button>
          <button class="btn btn-outline btn-sm" @click="openRegModal(activeReg)">编辑配置</button>
          <button class="btn btn-outline btn-sm" style="color:#dc2626" @click="deleteReg(activeReg)">删除</button>
        </div>
      </div>
      <div v-if="activeReg" style="margin-top:10px;padding-top:10px;border-top:1px solid #f1f5f9;font-size:12px;color:#475569;display:flex;gap:16px;flex-wrap:wrap">
        <span>服务地址：<code>{{ activeReg.serverAddr }}</code></span>
        <span>命名空间：<code>{{ activeReg.namespaceId }}</code></span>
        <span>OpenAPI 路径：<code>{{ activeReg.openapiPath }}</code></span>
        <span>AI Registry 分组：<code>{{ activeReg.aiRegistryGroup }}</code></span>
        <span v-if="activeReg.lastSummary" style="color:#0f172a">最近状态：{{ activeReg.lastSummary }}</span>
      </div>
      <div v-else style="margin-top:8px;font-size:12.5px;color:#94a3b8">
        尚未配置 Nacos 注册中心，请点击右上角「+ 新增 Nacos 注册中心」。
      </div>
    </div>

    <!-- Direction Tabs -->
    <div v-if="activeReg">
      <div class="tabs" style="margin-bottom:14px">
        <button class="tab-btn" :class="{ active: syncTab === 'PULL' }" @click="syncTab = 'PULL'">
          ↓ 正向拉取：Nacos 微服务 / OpenAPI → 生成受控 MCP ({{ pullRecords.length }})
        </button>
        <button class="tab-btn" :class="{ active: syncTab === 'PUSH' }" @click="syncTab = 'PUSH'">
          ↑ 反向注册：已审批 MCP / Skill → Nacos AI Registry ({{ eligibleAssets.length }})
        </button>
      </div>

      <!-- TAB 1: FORWARD PULL -->
      <div v-if="syncTab === 'PULL'" class="card" style="padding:16px">
        <div style="display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap;margin-bottom:14px">
          <div style="display:flex;gap:10px;align-items:center;flex-wrap:wrap">
            <button class="btn btn-primary btn-sm" :disabled="busy" @click="discoverServices">
              {{ busy ? '拉取中...' : '↓ 拉取 Nacos 微服务与 OpenAPI' }}
            </button>
            <span style="font-size:12px;color:#64748b">归属应用：</span>
            <select v-model="wrapOpts.appCode" class="form-select" style="width:auto;padding:5px 8px;font-size:12px">
              <option v-for="a in apps" :key="a.appCode" :value="a.appCode">{{ a.appName }} ({{ a.appCode }})</option>
            </select>
            <span style="font-size:12px;color:#64748b">目标分类：</span>
            <select v-model="wrapOpts.categoryId" class="form-select" style="width:auto;padding:5px 8px;font-size:12px">
              <option v-for="c in categories" :key="c.id" :value="c.id">{{ c.name }}</option>
            </select>
          </div>
          <span style="font-size:11.5px;color:#64748b">一键生成将自动创建 NACOS_SYNC 数据源并进入 BPMN 2.0 审批</span>
        </div>

        <table class="data-table">
          <thead>
            <tr>
              <th>Nacos 微服务名称</th>
              <th>微服务协议</th>
              <th>健康实例</th>
              <th>OpenAPI 接口</th>
              <th>同步与封装状态</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="rec in pullRecords" :key="rec.id">
              <td>
                <strong>{{ rec.nacosServiceName }}</strong>
                <div style="font-size:11px;color:#64748b;margin-top:2px"><code>{{ rec.baseUrl }}</code></div>
              </td>
              <td>
                <span class="badge" :class="rec.protocol === 'DUBBO' ? 'badge-violet' : 'badge-blue'">{{ rec.protocol }}</span>
              </td>
              <td>
                <span class="badge badge-green">{{ rec.healthyInstances }} / {{ rec.instanceCount }}</span>
              </td>
              <td>
                <strong>{{ rec.apiCount }} 条接口</strong>
                <button v-if="(rec.discoveredApis || []).length" class="btn-link" style="margin-left:6px;font-size:11.5px" @click="previewApisRec = rec">
                  查看接口清单
                </button>
              </td>
              <td>
                <span class="badge" :class="rec.linkedAssetCode ? 'badge-green' : 'badge-amber'">
                  {{ rec.syncStatus === 'WRAPPED_PUBLISHING' ? '已生成 · 审批中' : rec.syncStatus === 'WRAPPED_DRAFT' ? '已生成草稿' : '已发现待封装' }}
                </span>
                <div v-if="rec.linkedAssetCode" style="font-size:11px;color:#059669;margin-top:2px">
                  MCP：<code>{{ rec.linkedAssetCode }}</code>
                </div>
              </td>
              <td style="white-space:nowrap">
                <button class="btn-link" style="color:#059669;font-weight:600" :disabled="busy" @click="wrapToMcp(rec, 'SUBMIT')">
                  一键生成 MCP (提审)
                </button>
                <button class="btn-link" style="margin-left:8px" :disabled="busy" @click="wrapToMcp(rec, 'DRAFT')">
                  存草稿
                </button>
                <button v-if="rec.linkedAssetCode" class="btn-link" style="margin-left:8px;color:#1d4ed8" @click="$emit('wrapped', rec.linkedAssetCode)">
                  查看封装 →
                </button>
              </td>
            </tr>
            <tr v-if="!pullRecords.length">
              <td colspan="6" style="text-align:center;color:#94a3b8;padding:28px">
                暂无已发现的微服务，请点击上方 <strong>「↓ 拉取 Nacos 微服务与 OpenAPI」</strong>。
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      <!-- TAB 2: REVERSE PUSH -->
      <div v-else class="card" style="padding:16px">
        <div style="display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap;margin-bottom:14px">
          <div style="display:flex;gap:8px;align-items:center;flex-wrap:wrap">
            <button class="pill" :class="{ active: pushTypeFilter === 'ALL' }" @click="pushTypeFilter = 'ALL'">全部已审批资产 ({{ eligibleAssets.length }})</button>
            <button class="pill" :class="{ active: pushTypeFilter === 'MCP' }" @click="pushTypeFilter = 'MCP'">MCP 服务</button>
            <button class="pill" :class="{ active: pushTypeFilter === 'SKILL' }" @click="pushTypeFilter = 'SKILL'">Skill 技能</button>
          </div>
          <div style="display:flex;gap:8px;align-items:center">
            <button class="btn btn-primary btn-sm" :disabled="busy || !filteredEligible.length" @click="pushSelected">
              {{ busy ? '推送中...' : `↑ 反向推送至 Nacos AI Registry (${selectedPushCodes.length || filteredEligible.length})` }}
            </button>
          </div>
        </div>

        <table class="data-table">
          <thead>
            <tr>
              <th style="width:36px">
                <input type="checkbox" :checked="allEligibleSelected" @change="toggleAllEligible($event.target.checked)" />
              </th>
              <th>资产名称与编码</th>
              <th>类型 / 版本</th>
              <th>Nacos AI Registry 同步状态</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="a in filteredEligible" :key="a.assetType + ':' + a.assetCode">
              <td>
                <input type="checkbox" :value="a.assetCode" v-model="selectedPushCodes" />
              </td>
              <td>
                <strong>{{ a.title }}</strong>
                <div style="font-size:11px;color:#64748b;margin-top:2px"><code>{{ a.assetCode }}</code> · {{ a.category }}</div>
              </td>
              <td>
                <span class="badge" :class="a.assetType === 'MCP' ? 'badge-blue' : 'badge-violet'">{{ a.assetType }}</span>
                <span class="badge badge-gray" style="margin-left:4px">{{ a.version }}</span>
              </td>
              <td>
                <template v-if="pushRecordByCode[a.assetCode]">
                  <span class="badge" :class="pushRecordByCode[a.assetCode].syncStatus === 'SYNCED' ? 'badge-green' : 'badge-blue'">
                    {{ pushRecordByCode[a.assetCode].syncStatus === 'SYNCED' ? '已直连同步' : '已生成标准报文' }}
                  </span>
                  <div style="font-size:11px;color:#64748b;margin-top:2px">
                    <code>{{ pushRecordByCode[a.assetCode].nacosServiceName }}</code> · {{ pushRecordByCode[a.assetCode].syncedAt }}
                  </div>
                </template>
                <span v-else style="font-size:12px;color:#94a3b8">尚未同步</span>
              </td>
              <td style="white-space:nowrap">
                <button class="btn-link" @click="previewReverseJson(a)">预览 Nacos JSON</button>
                <button class="btn-link" style="margin-left:8px;color:#7c3aed;font-weight:600" :disabled="busy" @click="pushSingle(a)">立即推送 ↑</button>
              </td>
            </tr>
          </tbody>
        </table>

        <div v-if="lastPushResult" style="margin-top:14px;padding:12px 14px;border-radius:10px;background:#f8fafc;border:1px solid #e2e8f0;font-size:12px">
          <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:6px">
            <strong>最近一次反向推送结果：{{ lastPushResult.message }}</strong>
            <button class="btn-link" @click="lastPushResult = null">关闭</button>
          </div>
          <div style="color:#475569">推送总数：{{ lastPushResult.pushedCount }} · 直连 Nacos 成功：{{ lastPushResult.liveDelivered }} · 离线报文生成：{{ lastPushResult.stagedOffline }}</div>
        </div>
      </div>
    </div>

    <!-- Modal: Create / Edit Nacos Registry -->
    <div v-if="regModal.open" class="backdrop" @click.self="regModal.open = false">
      <div class="modal" style="max-width:560px">
        <h3 style="margin-bottom:12px">{{ regModal.form.id ? '编辑 Nacos 注册中心' : '新增 Nacos 注册中心' }}</h3>
        <div style="display:grid;grid-template-columns:1fr 1fr;gap:10px">
          <div class="form-group" style="grid-column:span 2">
            <label class="form-label">* 注册中心名称</label>
            <input v-model="regModal.form.name" class="form-input" placeholder="例如：集团生产 Nacos 集群" />
          </div>
          <div class="form-group" style="grid-column:span 2">
            <label class="form-label">* Nacos 服务地址（强制经 SSRF 底线校验）</label>
            <input v-model="regModal.form.serverAddr" class="form-input" placeholder="https://nacos.corp.internal:8848" />
          </div>
          <div class="form-group">
            <label class="form-label">命名空间 (Namespace ID)</label>
            <input v-model="regModal.form.namespaceId" class="form-input" placeholder="public 或 prod-microservices" />
          </div>
          <div class="form-group">
            <label class="form-label">服务分组 (Group)</label>
            <input v-model="regModal.form.groupName" class="form-input" placeholder="DEFAULT_GROUP" />
          </div>
          <div class="form-group">
            <label class="form-label">鉴权方式</label>
            <select v-model="regModal.form.authMode" class="form-select">
              <option value="NONE">无鉴权</option>
              <option value="USER_PASS">用户名 + 密码 (AES-256 加密)</option>
              <option value="ACCESS_TOKEN">Access Token (AES-256 加密)</option>
            </select>
          </div>
          <div class="form-group">
            <label class="form-label">OpenAPI 文档路径</label>
            <input v-model="regModal.form.openapiPath" class="form-input" placeholder="/v3/api-docs" />
          </div>
          <div v-if="regModal.form.authMode === 'USER_PASS'" class="form-group">
            <label class="form-label">Nacos 用户名</label>
            <input v-model="regModal.form.username" class="form-input" placeholder="nacos" />
          </div>
          <div v-if="regModal.form.authMode !== 'NONE'" class="form-group" :style="regModal.form.authMode === 'ACCESS_TOKEN' ? 'grid-column:span 2' : ''">
            <label class="form-label">{{ regModal.form.authMode === 'ACCESS_TOKEN' ? 'Access Token' : '密码' }}（留空保持不变）</label>
            <input v-model="regModal.form.secret" type="password" class="form-input" placeholder="AES-256-GCM 加密存储" />
          </div>
          <div class="form-group" style="grid-column:span 2">
            <label class="form-label">反向同步目标组 (Nacos AI Registry Group)</label>
            <input v-model="regModal.form.aiRegistryGroup" class="form-input" placeholder="INTELLIHUB_AI_REGISTRY" />
          </div>
        </div>
        <div style="display:flex;justify-content:flex-end;gap:10px;margin-top:12px">
          <button class="btn btn-secondary" @click="regModal.open = false">取消</button>
          <button class="btn btn-primary" :disabled="busy" @click="saveReg">保存注册中心</button>
        </div>
      </div>
    </div>

    <!-- Modal: Discovered OpenAPI Preview -->
    <div v-if="previewApisRec" class="backdrop" @click.self="previewApisRec = null">
      <div class="modal" style="max-width:660px">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px">
          <h3 style="margin:0">{{ previewApisRec.nacosServiceName }} · OpenAPI 接口清单 ({{ (previewApisRec.discoveredApis || []).length }})</h3>
          <button class="btn-link" @click="previewApisRec = null">✕ 关闭</button>
        </div>
        <div style="font-size:12px;color:#64748b;margin-bottom:10px">OpenAPI 端点：<code>{{ previewApisRec.openapiEndpoint }}</code></div>
        <table class="data-table">
          <thead><tr><th>方法 / 路径</th><th>接口与工具名</th><th>风险等级</th></tr></thead>
          <tbody>
            <tr v-for="(a, idx) in previewApisRec.discoveredApis || []" :key="idx">
              <td><span class="badge badge-blue">{{ a.method }}</span> <code>{{ a.path }}</code></td>
              <td><strong>{{ a.name }}</strong><div style="font-size:11px;color:#64748b"><code>{{ a.toolName }}</code></div></td>
              <td><span class="badge" :class="a.riskLevel === 'HIGH_RISK' ? 'badge-red' : a.riskLevel === 'WRITE' ? 'badge-amber' : 'badge-green'">{{ a.riskLevel }}</span></td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>

    <!-- Modal: Nacos AI Registry JSON Payload Preview -->
    <div v-if="previewJsonPayload" class="backdrop" @click.self="previewJsonPayload = null">
      <div class="modal" style="max-width:680px">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px">
          <h3 style="margin:0">Nacos AI Registry 标准报文预览（<code>{{ previewJsonPayload.dataId }}</code>）</h3>
          <button class="btn-link" @click="previewJsonPayload = null">✕ 关闭</button>
        </div>
        <pre class="code-block" style="max-height:420px;overflow:auto">{{ JSON.stringify(previewJsonPayload, null, 2) }}</pre>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from "vue";
import { api, toast } from "../api.js";

const props = defineProps({
  apps: { type: Array, default: () => [] },
  categories: { type: Array, default: () => [] },
});
const emit = defineEmits(["back", "wrapped", "changed"]);

const busy = ref(false);
const syncTab = ref("PULL");
const kpi = ref({});
const registries = ref([]);
const records = ref([]);
const eligibleAssets = ref([]);
const activeRegId = ref("");
const pushTypeFilter = ref("ALL");
const selectedPushCodes = ref([]);
const lastPushResult = ref(null);
const previewApisRec = ref(null);
const previewJsonPayload = ref(null);

const wrapOpts = reactive({
  appCode: props.apps?.[0]?.appCode || "00601001",
  categoryId: props.categories?.[0]?.id || "business",
});

const regModal = reactive({
  open: false,
  form: {
    id: "",
    name: "",
    serverAddr: "",
    namespaceId: "public",
    groupName: "DEFAULT_GROUP",
    authMode: "NONE",
    username: "",
    secret: "",
    openapiPath: "/v3/api-docs",
    aiRegistryGroup: "INTELLIHUB_AI_REGISTRY",
    autoReverseSync: false,
  },
});

const activeReg = computed(() => registries.value.find((r) => r.id === activeRegId.value) || null);
const pullRecords = computed(() => records.value.filter((r) => r.registryId === activeRegId.value && r.direction === "PULL_SERVICE"));
const pushRecordByCode = computed(() => {
  const map = {};
  for (const r of records.value) {
    if (r.registryId === activeRegId.value && String(r.direction || "").startsWith("PUSH_") && r.linkedAssetCode) {
      map[r.linkedAssetCode] = r;
    }
  }
  return map;
});
const filteredEligible = computed(() => eligibleAssets.value.filter((a) => pushTypeFilter.value === "ALL" || a.assetType === pushTypeFilter.value));
const allEligibleSelected = computed(() => filteredEligible.value.length > 0 && filteredEligible.value.every((a) => selectedPushCodes.value.includes(a.assetCode)));

function statusBadgeClass(st) {
  if (st === "CONNECTED" || st === "SYNCED") return "badge-green";
  if (st === "CATALOG_FALLBACK" || st === "STAGED_OFFLINE") return "badge-blue";
  if (st === "UNREACHABLE" || st === "SSRF_BLOCKED") return "badge-red";
  return "badge-gray";
}
function statusLabel(st) {
  if (st === "CONNECTED") return "已连通";
  if (st === "SYNCED") return "已实时同步";
  if (st === "CATALOG_FALLBACK") return "离线目录模式";
  if (st === "STAGED_OFFLINE") return "报文已就绪";
  if (st === "UNREACHABLE") return "暂不可达";
  return "待同步";
}

function toggleAllEligible(checked) {
  selectedPushCodes.value = checked ? filteredEligible.value.map((a) => a.assetCode) : [];
}

async function loadOverview() {
  try {
    const r = await api("/api/v1/console/nacos/registries");
    kpi.value = r.kpi || {};
    registries.value = r.registries || [];
    records.value = r.records || [];
    eligibleAssets.value = r.eligibleAssets || [];
    if (!activeRegId.value && registries.value.length) {
      activeRegId.value = registries.value[0].id;
    } else if (activeRegId.value && !registries.value.some((x) => x.id === activeRegId.value)) {
      activeRegId.value = registries.value[0]?.id || "";
    }
    if (props.apps?.length && !props.apps.some((a) => a.appCode === wrapOpts.appCode)) {
      wrapOpts.appCode = props.apps[0].appCode;
    }
    if (props.categories?.length && !props.categories.some((c) => c.id === wrapOpts.categoryId)) {
      wrapOpts.categoryId = props.categories[0].id;
    }
  } catch (e) {
    toast(e?.message || "加载 Nacos 同步数据失败");
  }
}

function openRegModal(reg) {
  if (reg) {
    Object.assign(regModal.form, {
      id: reg.id,
      name: reg.name,
      serverAddr: reg.serverAddr,
      namespaceId: reg.namespaceId || "public",
      groupName: reg.groupName || "DEFAULT_GROUP",
      authMode: reg.authMode || "NONE",
      username: reg.username || "",
      secret: "",
      openapiPath: reg.openapiPath || "/v3/api-docs",
      aiRegistryGroup: reg.aiRegistryGroup || "INTELLIHUB_AI_REGISTRY",
      autoReverseSync: !!reg.autoReverseSync,
    });
  } else {
    Object.assign(regModal.form, {
      id: "",
      name: "",
      serverAddr: "",
      namespaceId: "public",
      groupName: "DEFAULT_GROUP",
      authMode: "NONE",
      username: "",
      secret: "",
      openapiPath: "/v3/api-docs",
      aiRegistryGroup: "INTELLIHUB_AI_REGISTRY",
      autoReverseSync: false,
    });
  }
  regModal.open = true;
}

async function saveReg() {
  busy.value = true;
  try {
    const f = regModal.form;
    const url = f.id ? `/api/v1/console/nacos/registries/${f.id}` : "/api/v1/console/nacos/registries";
    const saved = await api(url, { method: f.id ? "PUT" : "POST", body: { ...f } });
    regModal.open = false;
    activeRegId.value = saved.id;
    toast(f.id ? "Nacos 注册中心已更新" : "Nacos 注册中心已创建");
    await loadOverview();
  } catch (e) {
    toast(e?.message || "保存失败");
  } finally {
    busy.value = false;
  }
}

async function deleteReg(reg) {
  if (!confirm(`确认删除 Nacos 注册中心「${reg.name}」及其同步目录记录吗？`)) return;
  try {
    await api(`/api/v1/console/nacos/registries/${reg.id}`, { method: "DELETE" });
    toast("已删除 Nacos 注册中心");
    await loadOverview();
  } catch (e) {
    toast(e?.message || "删除失败");
  }
}

async function testReg() {
  if (!activeRegId.value) return;
  busy.value = true;
  try {
    const r = await api(`/api/v1/console/nacos/registries/${activeRegId.value}/test`, { method: "POST" });
    toast(r.message || "连通性检测完成");
    await loadOverview();
  } catch (e) {
    toast(e?.message || "连通性检测失败");
  } finally {
    busy.value = false;
  }
}

async function discoverServices() {
  if (!activeRegId.value) return;
  busy.value = true;
  try {
    const r = await api(`/api/v1/console/nacos/registries/${activeRegId.value}/discover`, {
      method: "POST",
      body: { allowCatalogFallback: true },
    });
    toast(r.message || `已发现 ${r.discoveredCount} 个微服务`);
    await loadOverview();
  } catch (e) {
    toast(e?.message || "拉取服务失败");
  } finally {
    busy.value = false;
  }
}

async function wrapToMcp(rec, action) {
  busy.value = true;
  try {
    const r = await api(`/api/v1/console/nacos/registries/${activeRegId.value}/wrap-mcp`, {
      method: "POST",
      body: {
        recordId: rec.id,
        serviceName: rec.nacosServiceName,
        action,
        appCode: wrapOpts.appCode,
        categoryId: wrapOpts.categoryId,
      },
    });
    toast(r.message || "已一键生成受控 MCP");
    emit("changed");
    await loadOverview();
  } catch (e) {
    toast(e?.message || "生成 MCP 失败");
  } finally {
    busy.value = false;
  }
}

async function previewReverseJson(asset) {
  try {
    const g = encodeURIComponent(activeReg.value?.aiRegistryGroup || "INTELLIHUB_AI_REGISTRY");
    const ns = encodeURIComponent(activeReg.value?.namespaceId || "public");
    previewJsonPayload.value = await api(`/api/v1/console/nacos/preview/${asset.assetType}/${asset.assetCode}?group=${g}&namespaceId=${ns}`);
  } catch (e) {
    toast(e?.message || "预览失败");
  }
}

async function pushSingle(asset) {
  busy.value = true;
  try {
    const r = await api(`/api/v1/console/nacos/registries/${activeRegId.value}/push-ai-registry`, {
      method: "POST",
      body: { assetType: asset.assetType, assetCodes: [asset.assetCode] },
    });
    lastPushResult.value = r;
    toast(r.message || "推送完成");
    await loadOverview();
  } catch (e) {
    toast(e?.message || "推送失败");
  } finally {
    busy.value = false;
  }
}

async function pushSelected() {
  busy.value = true;
  try {
    const codes = selectedPushCodes.value.length ? [...selectedPushCodes.value] : filteredEligible.value.map((a) => a.assetCode);
    const r = await api(`/api/v1/console/nacos/registries/${activeRegId.value}/push-ai-registry`, {
      method: "POST",
      body: { assetType: pushTypeFilter.value, assetCodes: codes },
    });
    lastPushResult.value = r;
    toast(r.message || "批量反向推送完成");
    await loadOverview();
  } catch (e) {
    toast(e?.message || "推送失败");
  } finally {
    busy.value = false;
  }
}

onMounted(loadOverview);
</script>
