<template>
  <ConsoleShell>
    <div v-if="asset" style="display:flex;flex-direction:column;gap:16px">
      <!-- 顶栏面包屑与资产总览 -->
      <div class="card" style="display:flex;justify-content:space-between;align-items:center;gap:14px;flex-wrap:wrap">
        <div>
          <div style="font-size:12px;color:#64748b;margin-bottom:6px">
            <button class="btn-link" @click="goBack">← 返回 {{ isCli ? 'CLI 工具管理' : (isSkill ? 'Skill 连接器管理' : 'MCP 服务管理') }}</button>
            <span> / {{ asset.nameCn }} (<code>{{ asset.assetCode }}</code>) / 版本管理工作台</span>
          </div>
          <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap">
            <h2 style="font-size:19px;margin:0">{{ asset.nameCn }} · 多版本管理</h2>
            <span v-if="asset.activeVersion" class="badge badge-green">运行中 {{ asset.activeVersion }}</span>
            <span v-if="asset.draftVersion" class="badge" :class="asset.draftStatus === 'PUBLISHING' ? 'badge-violet' : 'badge-amber'">
              {{ asset.draftStatus === 'PUBLISHING' ? '审批中' : '设计中' }} {{ asset.draftVersion }}
            </span>
            <span class="badge badge-blue">固定路由：{{ asset.gatewayRoute }}</span>
          </div>
        </div>
        <div style="display:flex;gap:8px;align-items:center">
          <button
            class="btn btn-primary btn-sm"
            :disabled="Boolean(asset.draftVersion)"
            :title="asset.draftVersion ? `已有在研版本 ${asset.draftVersion}` : '基于当前运行版本克隆创建新草稿'"
            @click="openCreateDraft"
          >
            {{ asset.draftVersion ? `+ 基于线上版迭代新版本（已有在研 ${asset.draftVersion}）` : '+ 基于线上版迭代新版本' }}
          </button>
        </div>
      </div>

      <!-- 主体 Master-Detail 左右分栏 -->
      <div style="display:grid;grid-template-columns:340px 1fr;gap:16px;align-items:start">
        <!-- 左侧：版本时间线与状态筛选 -->
        <div class="card" style="padding:14px">
          <div style="font-weight:700;font-size:14px;margin-bottom:10px">全部版本列表 ({{ counts.all }})</div>
          <div style="display:flex;gap:6px;flex-wrap:wrap;margin-bottom:12px">
            <button class="pill" :class="{ active: filterTab === 'ALL' }" @click="filterTab = 'ALL'">全部 {{ counts.all }}</button>
            <button class="pill" :class="{ active: filterTab === 'PUBLISHED' }" @click="filterTab = 'PUBLISHED'">运行中 {{ counts.published }}</button>
            <button class="pill" :class="{ active: filterTab === 'IN_PROGRESS' }" @click="filterTab = 'IN_PROGRESS'">在研 {{ counts.inProgress }}</button>
            <button class="pill" :class="{ active: filterTab === 'OFFLINE' }" @click="filterTab = 'OFFLINE'">历史 {{ counts.offline }}</button>
          </div>

          <div style="display:flex;flex-direction:column;gap:8px">
            <div
              v-for="v in versionsPager.pagedItems.value"
              :key="v.version"
              @click="selectVersion(v)"
              style="padding:10px 12px;border-radius:10px;cursor:pointer;transition:all .15s"
              :style="{
                background: selected?.version === v.version ? '#eff6ff' : '#f8fafc',
                border: selected?.version === v.version ? '2px solid #2563eb' : '1px solid #e2e8f0'
              }"
            >
              <div style="display:flex;justify-content:space-between;align-items:center;gap:6px">
                <strong :style="{ color: selected?.version === v.version ? '#1d4ed8' : '#0f172a', fontSize: '14px' }">
                  {{ v.version }}
                  <span v-if="selected?.version === v.version" style="font-size:11px;font-weight:500"> (当前查看)</span>
                </strong>
                <span class="badge" :class="statusClass(v.status)">{{ statusText(v.status) }}</span>
              </div>
              <div style="font-size:11px;color:#64748b;margin-top:4px">
                <template v-if="v.status === 'PUBLISHED'">发布人：{{ v.updatedBy || '—' }} · 发布：{{ v.publishedAt || '—' }}</template>
                <template v-else-if="v.status === 'OFFLINE'">下线于：{{ v.offlineAt || v.updatedAt || '—' }} · {{ v.updatedBy || '—' }}</template>
                <template v-else>创建人：{{ v.createdBy || '—' }} · 更新：{{ v.updatedAt || '—' }}</template>
              </div>
              <div style="font-size:11.5px;color:#334155;margin-top:4px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis">
                {{ v.changelog || '—' }}
              </div>
            </div>
            <div v-if="!filteredVersions.length" style="text-align:center;color:#94a3b8;font-size:12px;padding:24px 0">
              当前筛选下暂无版本记录
            </div>
          </div>
          <PaginationBar v-model:page="versionsPager.page.value" v-model:page-size="versionsPager.pageSize.value" :total="versionsPager.total.value" :page-sizes="versionsPager.pageSizes" compact />
        </div>

        <!-- 右侧：选中版本详情与动态操作区 -->
        <div v-if="selected" class="card" style="display:flex;flex-direction:column;gap:14px">
          <div style="display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap">
            <div style="display:flex;align-items:center;gap:10px;flex-wrap:wrap">
              <h3 style="margin:0;font-size:17px">版本 {{ selected.version }} 详情{{ selected.status === 'DRAFT' ? '与编辑' : '' }}</h3>
              <span class="badge" :class="statusClass(selected.status)">{{ statusLongText(selected.status) }}</span>
            </div>
            <div style="display:flex;gap:8px;flex-wrap:wrap">
              <template v-if="selected.status === 'DRAFT'">
                <button class="btn btn-outline btn-sm" @click="saveDraft">保存草稿</button>
                <button class="btn btn-violet btn-sm" @click="submitApproval">提交 BPMN 审批 (方案A)</button>
                <button class="btn btn-secondary btn-sm" style="color:#b91c1c" @click="removeDraft">删除草稿</button>
              </template>
              <template v-else-if="selected.status === 'PUBLISHING'">
                <button class="btn btn-outline btn-sm" @click="router.push('/portal/process-center')">前往流程中心审批 ({{ selected.orderNo }}) →</button>
              </template>
              <template v-else-if="selected.status === 'PUBLISHED'">
                <button class="btn btn-primary btn-sm" :disabled="Boolean(asset.draftVersion)" @click="openCreateDraft">+ 基于此版迭代新版本</button>
              </template>
              <template v-else-if="selected.status === 'OFFLINE'">
                <button class="btn btn-outline btn-sm" @click="switchSubTab('diff')">Diff 对比当前运行版</button>
                <button v-if="isCli" class="btn btn-secondary btn-sm" style="color:#dc2626" @click="toggleRecall(selected.version)">
                  {{ isVersionRecalled(selected.version) ? '解除安全召回' : '标记漏洞召回 (强更)' }}
                </button>
                <button class="btn btn-primary btn-sm" @click="rollbackToSelected">一键直接回切到此版本 (方案1)</button>
              </template>
            </div>
          </div>

          <!-- 6 项审计元数据 -->
          <div style="display:grid;grid-template-columns:repeat(6,minmax(0,1fr));gap:10px;background:#f8fafc;border:1px solid #e2e8f0;border-radius:8px;padding:10px 14px;font-size:12px">
            <div><div style="font-size:11px;color:#64748b">版本号</div><strong>{{ selected.version }}</strong></div>
            <div><div style="font-size:11px;color:#64748b">创建人</div><strong>{{ selected.createdBy || '—' }}</strong></div>
            <div><div style="font-size:11px;color:#64748b">修改人</div><strong>{{ selected.updatedBy || '—' }}</strong></div>
            <div><div style="font-size:11px;color:#64748b">创建时间</div><strong>{{ selected.createdAt || '—' }}</strong></div>
            <div><div style="font-size:11px;color:#64748b">更新时间</div><strong>{{ selected.updatedAt || '—' }}</strong></div>
            <div>
              <div style="font-size:11px;color:#64748b">{{ selected.status === 'OFFLINE' ? '下线时间' : '发布时间' }}</div>
              <strong :style="{ color: selected.status === 'PUBLISHED' ? '#059669' : '#b45309' }">
                {{ selected.status === 'OFFLINE' ? (selected.offlineAt || '—') : (selected.publishedAt || '待审批发布') }}
              </strong>
            </div>
          </div>

          <!-- 双子 Tab -->
          <div style="display:flex;gap:8px;border-bottom:1px solid #e5e7eb;padding-bottom:10px">
            <button class="pill" :class="{ active: subTab === 'config' }" @click="switchSubTab('config')">
              ① 版本配置与 {{ isCli ? 'CLI 发行策略' : (isSkill ? 'SKILL.md' : 'Tools') }} {{ selected.status === 'DRAFT' ? '编辑' : '快照' }}
            </button>
            <button
              v-if="asset.activeVersion && selected.version !== asset.activeVersion"
              class="pill"
              :class="{ active: subTab === 'diff' }"
              @click="switchSubTab('diff')"
            >
              ② 与线上版 {{ asset.activeVersion }} 结构化 Diff 对比
            </button>
          </div>

          <!-- Tab 1: 配置与编辑 -->
          <template v-if="subTab === 'config'">
            <div class="form-group" style="margin:0">
              <label class="form-label">变更说明 (Changelog)</label>
              <input v-model="editForm.changelog" class="form-input" :disabled="selected.status !== 'DRAFT'" />
            </div>
            <div class="form-group" style="margin:0">
              <label class="form-label">能力摘要</label>
              <input v-model="editForm.summary" class="form-input" :disabled="selected.status !== 'DRAFT'" />
            </div>

            <template v-if="isCli">
              <div style="display:grid;grid-template-columns:1fr 1fr 1fr;gap:10px">
                <div class="form-group" style="margin:0">
                  <label class="form-label">执行模式</label>
                  <select v-model="editForm.execMode" class="form-select" :disabled="selected.status !== 'DRAFT'">
                    <option value="HYBRID">双模 (本地 ih + 云端沙箱)</option>
                    <option value="LOCAL_WRAPPER">仅本地受控 (ih)</option>
                    <option value="CLOUD_SANDBOX">仅云端沙箱托管</option>
                  </select>
                </div>
                <div class="form-group" style="margin:0">
                  <label class="form-label">最低允许运行版本</label>
                  <input v-model="editForm.minSupportedVersion" class="form-input" :disabled="selected.status !== 'DRAFT'" placeholder="如 v2.3.0" />
                </div>
                <div class="form-group" style="margin:0">
                  <label class="form-label">版本更新策略</label>
                  <select v-model="editForm.upgradePolicy" class="form-select" :disabled="selected.status !== 'DRAFT'">
                    <option value="OPTIONAL">常规可选</option>
                    <option value="RECOMMENDED">推荐更新</option>
                    <option value="FORCE">安全强制升级</option>
                  </select>
                </div>
              </div>

              <!-- 平台 CLI 更新服务（Self-Update）与老版本模拟检测面板 -->
              <div style="background:#f0fdf4;border:1.5px solid #6ee7b7;border-radius:10px;padding:14px;display:flex;flex-direction:column;gap:10px">
                <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px">
                  <strong style="font-size:13.5px;color:#065f46">🔄 平台 CLI 更新服务（Self-Update · 仅推送已通过 BPMN 2.0 审批版本）</strong>
                  <div v-if="cliFleet" style="display:flex;gap:6px;flex-wrap:wrap;font-size:11px">
                    <span class="badge badge-green">最新 {{ cliFleet.upToDate }} 台</span>
                    <span class="badge badge-blue">待更新 {{ cliFleet.outdated }} 台</span>
                    <span v-if="cliFleet.forceBlocked > 0" class="badge badge-red">强更拦截 {{ cliFleet.forceBlocked }} 台</span>
                  </div>
                </div>
                <pre class="code-block" style="margin:0;font-size:11.5px"># 方式 1：ih 启动器一键升级本地老版本
ih cli upgrade {{ asset.commandName }}
# 方式 2：原生老版本 CLI 调取平台自升级脚本（SHA-256 验签 + 失败自动回滚）
curl -fsSL -H "Authorization: Bearer $IH_PAT" "{{ origin }}/api/v1/cli/updates/script/{{ asset.commandName }}" | bash
# 方式 3：标准版本检测端点
GET {{ origin }}/api/v1/cli/updates/check?cmd={{ asset.commandName }}&currentVersion=v2.3.0</pre>
                <div style="display:flex;gap:8px;align-items:center;flex-wrap:wrap">
                  <span style="font-size:12px;color:#065f46;font-weight:600">🧪 模拟本地老版本检测更新：</span>
                  <input v-model="simOldVer" class="form-input" style="width:120px;padding:5px 8px;font-size:12px" placeholder="如 v2.3.0" />
                  <button class="btn btn-emerald btn-sm" @click="simulateUpdateCheck">立即检测更新响应</button>
                </div>
                <pre v-if="simUpdateResult" class="code-block" style="margin:0;max-height:180px;overflow:auto;font-size:11px">{{ simUpdateResult }}</pre>
              </div>
            </template>

            <template v-else-if="!isSkill">
              <div style="display:grid;grid-template-columns:2fr 1fr 1fr;gap:10px">
                <div class="form-group" style="margin:0">
                  <label class="form-label">后端 MCP Endpoint</label>
                  <input v-model="editForm.endpoint" class="form-input" :disabled="selected.status !== 'DRAFT'" />
                </div>
                <div class="form-group" style="margin:0">
                  <label class="form-label">超时 (ms)</label>
                  <input v-model.number="editForm.timeoutMs" type="number" class="form-input" :disabled="selected.status !== 'DRAFT'" />
                </div>
                <div class="form-group" style="margin:0">
                  <label class="form-label">最大 QPS</label>
                  <input v-model.number="editForm.maxQps" type="number" class="form-input" :disabled="selected.status !== 'DRAFT'" />
                </div>
              </div>

              <div style="background:#f8fafc;border:1px solid #e2e8f0;border-radius:8px;padding:12px">
                <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px">
                  <strong style="font-size:13px">Tools 列表 ({{ editForm.tools.length }})</strong>
                  <span v-if="selected.status === 'DRAFT'" style="font-size:11.5px;color:#64748b">可在下方增删工具（新增 HIGH_RISK 工具需调用方单独授权）</span>
                </div>
                <div v-if="selected.status === 'DRAFT'" style="display:grid;grid-template-columns:1fr 1fr 120px 1.2fr auto;gap:6px;margin-bottom:10px">
                  <input v-model="newTool.toolName" class="form-input" placeholder="toolName (如 account-refund)" style="font-size:12px;padding:6px 8px" />
                  <input v-model="newTool.toolCnName" class="form-input" placeholder="中文名" style="font-size:12px;padding:6px 8px" />
                  <select v-model="newTool.riskLevel" class="form-select" style="font-size:12px;padding:6px 8px">
                    <option value="READ_ONLY">READ_ONLY</option>
                    <option value="WRITE">WRITE</option>
                    <option value="HIGH_RISK">HIGH_RISK</option>
                  </select>
                  <input v-model="newTool.desc" class="form-input" placeholder="工具说明" style="font-size:12px;padding:6px 8px" />
                  <button class="btn btn-primary btn-sm" @click="addTool">+ 添加</button>
                </div>
                <div v-for="(t, idx) in editForm.tools" :key="t.toolName + idx" style="display:flex;justify-content:space-between;align-items:center;gap:8px;padding:8px 10px;background:#fff;border:1px solid #e2e8f0;border-radius:6px;margin-bottom:6px;font-size:12px">
                  <span><strong>{{ t.toolCnName || t.toolName }}</strong> (<code>{{ t.toolName }}</code>) — {{ t.desc }}</span>
                  <div style="display:flex;align-items:center;gap:8px;flex-shrink:0">
                    <span class="badge" :class="t.riskLevel === 'HIGH_RISK' ? 'badge-red' : t.riskLevel === 'WRITE' ? 'badge-blue' : 'badge-green'">{{ t.riskLevel }}</span>
                    <button v-if="selected.status === 'DRAFT'" class="btn-link danger" @click="editForm.tools.splice(idx, 1)">移除</button>
                  </div>
                </div>
              </div>
            </template>

            <template v-else>
              <div class="form-group" style="margin:0">
                <label class="form-label">SKILL.md 正文</label>
                <textarea v-model="editForm.skillMd" class="form-textarea" rows="10" style="font-family:monospace;font-size:12px" :disabled="selected.status !== 'DRAFT'"></textarea>
              </div>
            </template>
          </template>

          <!-- Tab 2: 与线上版 Diff 对比 -->
          <template v-else>
            <div v-if="diffData" style="display:flex;flex-direction:column;gap:8px">
              <div style="font-size:12.5px;color:#334155">
                对比基准：线上运行版 <code>{{ diffData.fromVersion }}</code> → 当前查看版 <code>{{ diffData.toVersion }}</code>
                <span v-if="diffData.hasNewHighRiskTool" class="badge badge-red" style="margin-left:8px">⚠ 含新增 HIGH_RISK 工具（旧授权白名单不自动继承）</span>
              </div>
              <div v-for="(it, idx) in diffData.items" :key="idx" style="padding:8px 10px;border:1px solid #e2e8f0;border-radius:6px;background:#f8fafc;font-size:12px">
                <template v-if="it.kind === 'TOOL'">
                  <span class="badge" :class="it.change === 'ADDED' ? 'badge-green' : it.change === 'REMOVED' ? 'badge-red' : it.change === 'MODIFIED' ? 'badge-amber' : 'badge-gray'">
                    {{ it.change === 'ADDED' ? '+ 新增' : it.change === 'REMOVED' ? '- 删除' : it.change === 'MODIFIED' ? '~ 修改' : '= 不变' }}
                  </span>
                  <strong style="margin:0 8px">{{ it.toolCnName }} (<code>{{ it.toolName }}</code>)</strong>
                  <span class="badge" :class="it.riskLevel === 'HIGH_RISK' ? 'badge-red' : it.riskLevel === 'WRITE' ? 'badge-blue' : 'badge-green'">{{ it.riskLevel }}</span>
                  <span v-if="it.requireReAuth" style="color:#b91c1c;margin-left:8px;font-weight:600">需调用方单独授权</span>
                  <div style="color:#64748b;margin-top:4px">{{ it.desc }}</div>
                </template>
                <template v-else>
                  <strong>{{ it.field }}</strong>（<span class="badge" :class="it.change === 'UNCHANGED' ? 'badge-gray' : 'badge-amber'">{{ it.change }}</span>）
                  <div v-if="it.change !== 'UNCHANGED'" style="display:grid;grid-template-columns:1fr 1fr;gap:8px;margin-top:6px">
                    <pre class="code-block" style="margin:0;max-height:180px;overflow:auto;font-size:11px">{{ it.before }}</pre>
                    <pre class="code-block" style="margin:0;max-height:180px;overflow:auto;font-size:11px">{{ it.after }}</pre>
                  </div>
                </template>
              </div>
            </div>
          </template>

          <!-- 原子切换与回切规则提示 -->
          <div style="background:#f0fdf4;border:1px solid #86efac;border-radius:8px;padding:10px 14px;font-size:12px;color:#14532d">
            <strong>⚡ 原子切换与历史回切规则：</strong>
            <div>• <strong>方案 A（全量 BPMN 审批）</strong>：提交审批期间线上运行版零影响；审批通过瞬间新版本自动升为 <code>PUBLISHED</code>，原运行版自动下线归档为 <code>OFFLINE</code>。</div>
            <div>• <strong>方案 1（直接回切）</strong>：选中任意 <code>OFFLINE</code> 历史版本点击「一键直接回切」，该版本直接恢复为 <code>PUBLISHED</code>，原线上版自动 <code>OFFLINE</code> 并记录审计日志。</div>
          </div>
        </div>
      </div>
    </div>

    <!-- 新建迭代草稿弹窗 -->
    <div v-if="showDraftModal" class="backdrop" @click.self="showDraftModal = false">
      <div class="modal" style="max-width:480px">
        <h3 style="margin-bottom:10px">基于线上版迭代新版本</h3>
        <div style="font-size:12px;color:#64748b;margin-bottom:12px">
          将克隆当前运行版 <code>{{ asset?.activeVersion || 'v1.0.0' }}</code> 的全部配置生成「设计中」草稿，编辑过程不影响线上调用。
        </div>
        <div class="form-group">
          <label class="form-label">* 新版本号（SemVer，如 v1.5.0）</label>
          <input v-model="draftForm.version" class="form-input" placeholder="v1.5.0" />
        </div>
        <div class="form-group">
          <label class="form-label">* 本版本变更说明</label>
          <input v-model="draftForm.changelog" class="form-input" placeholder="简述新增能力、修改参数或修复问题..." />
        </div>
        <div style="display:flex;justify-content:flex-end;gap:10px">
          <button class="btn btn-secondary" @click="showDraftModal = false">取消</button>
          <button class="btn btn-primary" @click="createDraft">创建设计中草稿</button>
        </div>
      </div>
    </div>
  </ConsoleShell>
</template>

<script setup>
import { ref, reactive, computed, onMounted, watch } from "vue";
import { useRoute, useRouter } from "vue-router";
import ConsoleShell from "../components/ConsoleShell.vue";
import PaginationBar from "../components/PaginationBar.vue";
import { usePagination } from "../composables/usePagination.js";
import { api, toast } from "../api.js";

const route = useRoute();
const router = useRouter();
const assetType = computed(() => String(route.params.type || "MCP").toUpperCase());
const assetCode = computed(() => String(route.params.code || ""));
const isSkill = computed(() => assetType.value === "SKILL");
const isCli = computed(() => assetType.value === "CLI");
const origin = typeof window !== "undefined" ? window.location.origin : "http://127.0.0.1:8080";
const cliFleet = ref(null);
const simOldVer = ref("v2.3.0");
const simUpdateResult = ref("");

const asset = ref(null);
const versions = ref([]);
const counts = ref({ all: 0, published: 0, inProgress: 0, offline: 0 });
const filterTab = ref("ALL");
const selected = ref(null);
const subTab = ref("config");
const diffData = ref(null);
const showDraftModal = ref(false);
const draftForm = reactive({ version: "", changelog: "" });
const editForm = reactive({ changelog: "", summary: "", endpoint: "", timeoutMs: 15000, maxQps: 300, tools: [], skillMd: "", execMode: "HYBRID", minSupportedVersion: "", upgradePolicy: "RECOMMENDED" });
const newTool = reactive({ toolName: "", toolCnName: "", riskLevel: "READ_ONLY", desc: "" });

const filteredVersions = computed(() => {
  if (filterTab.value === "PUBLISHED") return versions.value.filter((v) => v.status === "PUBLISHED");
  if (filterTab.value === "IN_PROGRESS") return versions.value.filter((v) => v.status === "DRAFT" || v.status === "PUBLISHING");
  if (filterTab.value === "OFFLINE") return versions.value.filter((v) => v.status === "OFFLINE");
  return versions.value;
});
const versionsPager = usePagination(filteredVersions, { pageSize: 8, pageSizes: [8, 16, 32] });
watch(filterTab, () => versionsPager.resetPage());

function statusClass(st) {
  if (st === "PUBLISHED") return "badge-green";
  if (st === "DRAFT") return "badge-amber";
  if (st === "PUBLISHING") return "badge-violet";
  return "badge-gray";
}

function statusText(st) {
  if (st === "PUBLISHED") return "运行中";
  if (st === "DRAFT") return "设计中";
  if (st === "PUBLISHING") return "审批中";
  return "已下线";
}

function statusLongText(st) {
  if (st === "PUBLISHED") return "运行中 (PUBLISHED · 线上唯一生效)";
  if (st === "DRAFT") return "设计中 (DRAFT · 隔离编辑中)";
  if (st === "PUBLISHING") return "审批中 (PUBLISHING · BPMN 审批中)";
  return "已下线 (OFFLINE · 历史只读归档)";
}

function goBack() {
  if (isCli.value) router.push("/console/c11");
  else router.push(isSkill.value ? "/console/c08" : "/console/c02");
}

function isVersionRecalled(ver) {
  return Array.isArray(asset.value?.recalledVersions) && asset.value.recalledVersions.includes(ver);
}

async function toggleRecall(ver) {
  try {
    const r = await api(`/api/v1/console/clis/${assetCode.value}/recall`, { method: "POST", body: { version: ver } });
    toast("✓ " + r.message);
    await load(ver);
  } catch (e) { toast(e.message); }
}

async function simulateUpdateCheck() {
  if (!asset.value?.commandName) return;
  try {
    const r = await api(`/api/v1/cli/updates/check?cmd=${encodeURIComponent(asset.value.commandName)}&currentVersion=${encodeURIComponent(simOldVer.value.trim() || "v1.0.0")}`);
    simUpdateResult.value = JSON.stringify(r, null, 2);
  } catch (e) {
    simUpdateResult.value = "⛔ " + e.message;
  }
}

function syncEditForm(v) {
  const snap = v?.snapshot || {};
  editForm.changelog = v?.changelog || "";
  editForm.summary = snap.summary || "";
  editForm.endpoint = snap.endpoint || "";
  editForm.timeoutMs = Number(snap.timeoutMs || 15000);
  editForm.maxQps = Number(snap.maxQps || 300);
  editForm.tools = JSON.parse(JSON.stringify(snap.tools || []));
  editForm.skillMd = snap.skillMd || "";
  editForm.execMode = snap.execMode || asset.value?.invokeMode || "HYBRID";
  editForm.minSupportedVersion = snap.minSupportedVersion ?? asset.value?.minSupportedVersion ?? "";
  editForm.upgradePolicy = snap.upgradePolicy || asset.value?.upgradePolicy || "RECOMMENDED";
}

function selectVersion(v) {
  selected.value = v;
  subTab.value = "config";
  diffData.value = null;
  syncEditForm(v);
}

async function load(preferVer = "") {
  const res = await api(`/api/v1/console/assets/${assetType.value}/${assetCode.value}/versions`);
  asset.value = res.asset;
  versions.value = res.versions || [];
  counts.value = res.counts || { all: 0, published: 0, inProgress: 0, offline: 0 };
  if (isCli.value) {
    cliFleet.value = await api(`/api/v1/console/clis/${assetCode.value}/fleet`).catch(() => null);
  }
  const target = (preferVer && versions.value.find((x) => x.version === preferVer))
    || (selected.value && versions.value.find((x) => x.version === selected.value.version))
    || versions.value[0]
    || null;
  if (target) selectVersion(target);
}

function suggestNext(ver) {
  const m = String(ver || "v1.0.0").match(/^v?(\d+)\.(\d+)\.(\d+)$/);
  return m ? `v${m[1]}.${Number(m[2]) + 1}.0` : "v1.1.0";
}

function openCreateDraft() {
  draftForm.version = suggestNext(asset.value?.activeVersion || "v1.0.0");
  draftForm.changelog = "";
  showDraftModal.value = true;
}

async function createDraft() {
  try {
    const r = await api(`/api/v1/console/assets/${assetType.value}/${assetCode.value}/versions/draft`, {
      method: "POST",
      body: { version: draftForm.version.trim(), changelog: draftForm.changelog.trim() },
    });
    showDraftModal.value = false;
    toast("✓ " + r.message);
    await load(r.version?.version);
  } catch (e) { toast(e.message); }
}

function addTool() {
  if (!newTool.toolName.trim()) { toast("请填写 toolName"); return; }
  editForm.tools.push({
    toolName: newTool.toolName.trim(),
    toolCnName: newTool.toolCnName.trim() || newTool.toolName.trim(),
    riskLevel: newTool.riskLevel,
    desc: newTool.desc.trim() || "标准工具",
  });
  newTool.toolName = ""; newTool.toolCnName = ""; newTool.riskLevel = "READ_ONLY"; newTool.desc = "";
}

async function saveDraft() {
  try {
    const body = isCli.value
      ? { changelog: editForm.changelog, summary: editForm.summary, execMode: editForm.execMode, minSupportedVersion: editForm.minSupportedVersion, upgradePolicy: editForm.upgradePolicy }
      : (isSkill.value
          ? { changelog: editForm.changelog, summary: editForm.summary, skillMd: editForm.skillMd }
          : { changelog: editForm.changelog, summary: editForm.summary, endpoint: editForm.endpoint, timeoutMs: editForm.timeoutMs, maxQps: editForm.maxQps, tools: editForm.tools });
    const r = await api(`/api/v1/console/assets/${assetType.value}/${assetCode.value}/versions/${selected.value.version}`, {
      method: "PUT",
      body,
    });
    toast("✓ " + r.message);
    await load(selected.value.version);
  } catch (e) { toast(e.message); }
}

async function submitApproval() {
  await saveDraft();
  try {
    const r = await api(`/api/v1/console/assets/${assetType.value}/${assetCode.value}/versions/${selected.value.version}/submit`, {
      method: "POST",
    });
    toast("✓ " + r.message);
    await load(selected.value.version);
  } catch (e) { toast(e.message); }
}

async function removeDraft() {
  try {
    const r = await api(`/api/v1/console/assets/${assetType.value}/${assetCode.value}/versions/${selected.value.version}`, {
      method: "DELETE",
    });
    toast("✓ " + r.message);
    selected.value = null;
    await load();
  } catch (e) { toast(e.message); }
}

async function rollbackToSelected() {
  try {
    const r = await api(`/api/v1/console/assets/${assetType.value}/${assetCode.value}/versions/${selected.value.version}/rollback`, {
      method: "POST",
    });
    toast("✓ " + r.message);
    await load(selected.value.version);
  } catch (e) { toast(e.message); }
}

async function switchSubTab(tab) {
  subTab.value = tab;
  if (tab === "diff" && asset.value?.activeVersion && selected.value) {
    diffData.value = await api(`/api/v1/console/assets/${assetType.value}/${assetCode.value}/versions/diff?from=${encodeURIComponent(asset.value.activeVersion)}&to=${encodeURIComponent(selected.value.version)}`);
  }
}

onMounted(() => load());
watch(() => [route.params.type, route.params.code], () => load());
</script>
