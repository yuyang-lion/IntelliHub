<template>
  <ConsoleShell>
    <!-- 页头 -->
    <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:14px;flex-wrap:wrap;margin-bottom:18px">
      <div>
        <h2 style="font-size:20px;margin:0;color:#0f172a">接入客户端管理</h2>
        <div style="font-size:12.5px;color:#64748b;margin-top:4px">
          统一维护企业支持的 AI IDE、桌面智能体与 CLI 客户端及其安装路径与命令模板，变更即时同步至 Skill 广场与 MCP 接入指引
        </div>
      </div>
      <div style="display:flex;gap:10px;align-items:center;flex-wrap:wrap">
        <button class="btn btn-outline btn-sm" @click="router.push('/portal/skills')">前往 Skill 广场预览 ↗</button>
        <button v-if="canManage" class="btn btn-primary btn-sm" @click="openCreate">+ 新增自定义客户端</button>
      </div>
    </div>

    <!-- 筛选条 -->
    <div class="card" style="padding:12px 16px;margin-bottom:14px;display:flex;justify-content:space-between;align-items:center;gap:12px;flex-wrap:wrap">
      <div class="pill-group">
        <button class="pill" :class="{ active: typeFilter === 'ALL' }" @click="typeFilter = 'ALL'">
          全部客户端 ({{ counts.ALL || items.length }})
        </button>
        <button class="pill" :class="{ active: typeFilter === 'IDE' }" @click="typeFilter = 'IDE'">
          AI IDE ({{ counts.IDE || 0 }})
        </button>
        <button class="pill" :class="{ active: typeFilter === 'DESKTOP' }" @click="typeFilter = 'DESKTOP'">
          桌面智能体 ({{ counts.DESKTOP || 0 }})
        </button>
        <button class="pill" :class="{ active: typeFilter === 'CLI' }" @click="typeFilter = 'CLI'">
          CLI 工具 ({{ counts.CLI || 0 }})
        </button>
        <button class="pill" :class="{ active: typeFilter === 'PLATFORM' }" @click="typeFilter = 'PLATFORM'">
          智能体平台 ({{ counts.PLATFORM || 0 }})
        </button>
      </div>
      <div style="display:flex;gap:8px;align-items:center">
        <input
          v-model="keyword"
          class="form-input"
          style="width:240px;height:32px;padding:4px 10px;font-size:12.5px"
          placeholder="搜索客户端名称、标识或目录..."
        />
      </div>
    </div>

    <!-- 客户端主表 -->
    <div class="card" style="overflow-x:auto">
      <table class="data-table">
        <thead>
          <tr>
            <th>客户端名称与标识</th>
            <th>类型</th>
            <th>适用能力</th>
            <th>全局 / 项目级安装路径</th>
            <th>排序权重</th>
            <th>状态</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="c in pager.pagedItems.value" :key="c.clientCode">
            <td>
              <div style="display:flex;align-items:center;gap:6px;flex-wrap:wrap">
                <strong style="color:#0f172a">{{ c.name }}</strong>
                <span class="badge" :class="c.builtin ? 'badge-gray' : 'badge-violet'">
                  {{ c.builtin ? '内置' : '自定义' }}
                </span>
                <span v-if="c.recommended" class="badge badge-blue">推荐</span>
              </div>
              <div style="font-size:11.5px;color:#64748b;margin-top:2px">
                <code>{{ c.clientCode }}</code>
              </div>
            </td>
            <td style="white-space:nowrap">
              <span class="badge badge-gray">{{ clientTypeLabel(c.clientType) }}</span>
            </td>
            <td style="white-space:nowrap">
              <div style="display:flex;gap:4px;flex-wrap:wrap">
                <span v-if="c.supportsSkill" class="badge badge-violet">Skill</span>
                <span v-if="c.supportsMcp" class="badge badge-blue">MCP</span>
              </div>
            </td>
            <td style="font-size:12px;color:#334155">
              <div>
                <span style="color:#64748b">全局：</span>
                <code>{{ c.globalPath || '—' }}</code>
              </div>
              <div style="margin-top:2px">
                <span style="color:#64748b">项目：</span>
                <code v-if="c.projectPath">{{ c.projectPath }}</code>
                <span v-else style="color:#94a3b8">—（仅全局）</span>
              </div>
              <div v-if="c.mcpConfigHint" style="font-size:11px;color:#64748b;margin-top:3px">
                MCP 指引：{{ c.mcpConfigHint }}
              </div>
            </td>
            <td style="white-space:nowrap">
              <span style="font-weight:600;color:#334155">{{ c.sortOrder }}</span>
            </td>
            <td style="white-space:nowrap">
              <div style="display:inline-flex;align-items:center;gap:8px">
                <button
                  type="button"
                  class="c10-switch"
                  :class="{ on: c.enabled }"
                  :disabled="!canManage"
                  :title="c.enabled ? '点击停用' : '点击启用'"
                  @click="toggleClient(c)"
                >
                  <span class="c10-switch-knob"></span>
                </button>
                <span style="font-size:12px" :style="{ color: c.enabled ? '#047857' : '#94a3b8' }">
                  {{ c.enabled ? '已启用' : '已停用' }}
                </span>
              </div>
            </td>
            <td style="white-space:nowrap">
              <button v-if="canManage" class="btn-link" @click="openEdit(c)">编辑</button>
              <button v-else class="btn-link" @click="openEdit(c)">查看</button>
              <button
                v-if="canManage && !c.builtin"
                class="btn-link danger"
                style="margin-left:8px"
                @click="removeClient(c)"
              >
                删除
              </button>
              <span v-else-if="c.builtin" style="font-size:11.5px;color:#94a3b8;margin-left:8px">受保护</span>
            </td>
          </tr>
          <tr v-if="!filteredItems.length">
            <td colspan="7" style="text-align:center;color:#94a3b8;padding:28px">
              暂无匹配的接入客户端，点击右上角「+ 新增自定义客户端」立即添加
            </td>
          </tr>
        </tbody>
      </table>
      <PaginationBar
        v-model:page="pager.page.value"
        v-model:page-size="pager.pageSize.value"
        :total="pager.total.value"
        :page-sizes="pager.pageSizes"
      />
    </div>

    <!-- 实时同步提示 -->
    <div style="margin-top:14px;padding:11px 14px;border-radius:8px;background:#eff6ff;border:1px solid #bfdbfe;font-size:12.5px;color:#1e40af;display:flex;align-items:center;gap:8px">
      <span>💡</span>
      <span>
        <strong>实时生效说明：</strong>启用、排序或修改任意客户端的安装目录与 CLI 模板后，门户「Skill 广场」的目标客户端下拉选项、安装作用域路径及 CLI / IDE / Git 命令片段将即时同步更新；内置客户端受保护不可删除，支持编辑路径或按需停用（系统至少保留 1 个启用中的 Skill 客户端）。
      </span>
    </div>

    <!-- 右侧 640px 新增 / 编辑抽屉 -->
    <div v-if="showDrawer" class="c10-backdrop" @click.self="showDrawer = false">
      <div class="c10-drawer">
        <div class="c10-drawer-header">
          <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap">
            <h3 style="margin:0;font-size:16px;color:#0f172a">
              {{ drawerMode === 'create' ? '新增自定义接入客户端' : '编辑接入客户端 · ' + form.name }}
            </h3>
            <span v-if="drawerMode === 'edit'" class="badge" :class="form.builtin ? 'badge-blue' : 'badge-violet'">
              {{ form.builtin ? '内置 · 可编辑' : '自定义' }}
            </span>
          </div>
          <button class="btn-link" style="font-size:16px;color:#64748b" @click="showDrawer = false">✕</button>
        </div>

        <div class="c10-drawer-body">
          <!-- 1. 基本信息与适用能力 -->
          <div class="c10-section-title">1. 基本信息与适用能力</div>
          <div style="display:grid;grid-template-columns:1fr 1fr;gap:12px">
            <div class="form-group">
              <label class="form-label">* 客户端名称</label>
              <input
                v-model="form.name"
                class="form-input"
                :disabled="!canManage"
                placeholder="如：WorkBuddy / 企业自研编码助手"
              />
            </div>
            <div class="form-group">
              <label class="form-label">* 客户端标识（CLI 参数）</label>
              <input
                v-model="form.clientCode"
                class="form-input"
                :disabled="!canManage || drawerMode === 'edit'"
                placeholder="仅小写字母/数字/连字符，如 corp-coder"
              />
            </div>
          </div>

          <div style="display:grid;grid-template-columns:1.25fr 0.7fr 1.35fr;gap:12px;align-items:end">
            <div class="form-group">
              <label class="form-label">* 客户端类型</label>
              <select v-model="form.clientType" class="form-select" :disabled="!canManage">
                <option v-for="opt in CLIENT_TYPE_OPTIONS" :key="opt.value" :value="opt.value">
                  {{ opt.drawerLabel }}
                </option>
              </select>
            </div>
            <div class="form-group">
              <label class="form-label">排序权重</label>
              <input
                v-model.number="form.sortOrder"
                type="number"
                min="0"
                max="9999"
                class="form-input"
                :disabled="!canManage"
              />
            </div>
            <div class="form-group">
              <label class="form-label">适用能力</label>
              <div style="display:flex;gap:8px;align-items:center;height:36px">
                <label class="c10-cap-chip" :class="{ active: form.supportsSkill, violet: true }">
                  <input v-model="form.supportsSkill" type="checkbox" :disabled="!canManage" />
                  <span>Skill 安装</span>
                </label>
                <label class="c10-cap-chip" :class="{ active: form.supportsMcp }">
                  <input v-model="form.supportsMcp" type="checkbox" :disabled="!canManage" />
                  <span>MCP 接入</span>
                </label>
              </div>
            </div>
          </div>

          <div style="display:flex;gap:18px;align-items:center;margin-bottom:14px;font-size:12.5px;color:#334155">
            <label style="display:inline-flex;align-items:center;gap:6px;cursor:pointer">
              <input v-model="form.recommended" type="checkbox" :disabled="!canManage" />
              <span>标记为「推荐」客户端</span>
            </label>
            <label style="display:inline-flex;align-items:center;gap:6px;cursor:pointer">
              <input v-model="form.enabled" type="checkbox" :disabled="!canManage" />
              <span>保存后立即启用</span>
            </label>
          </div>

          <!-- 2. 安装目录与 MCP 配置路径 -->
          <div class="c10-section-title" style="margin-top:6px">2. Skill 安装目录与 MCP 配置文件路径</div>
          <div style="display:grid;grid-template-columns:1fr 1fr;gap:12px">
            <div class="form-group">
              <label class="form-label">* 全局安装目录 (GLOBAL)</label>
              <input
                v-model="form.globalPath"
                class="form-input"
                :disabled="!canManage"
                placeholder="如：~/.workbuddy/skills"
              />
            </div>
            <div class="form-group">
              <label class="form-label">项目级安装目录 (PROJECT)</label>
              <input
                v-model="form.projectPath"
                class="form-input"
                :disabled="!canManage"
                placeholder="留空表示仅支持全局安装，如 .workbuddy/skills"
              />
            </div>
          </div>
          <div class="form-group">
            <label class="form-label">MCP 接入配置文件 / 指引提示（可选）</label>
            <input
              v-model="form.mcpConfigHint"
              class="form-input"
              :disabled="!canManage"
              placeholder="如：WorkBuddy → MCP 服务管理 → 添加 MCP（导入 JSON）"
            />
          </div>

          <!-- 3. CLI 安装命令模板 -->
          <div style="display:flex;justify-content:space-between;align-items:center;margin-top:6px;margin-bottom:8px">
            <div class="c10-section-title" style="margin:0">3. CLI 安装命令模板（支持动态占位符）</div>
            <button
              v-if="canManage && form.cliTemplate"
              type="button"
              class="btn-link"
              @click="form.cliTemplate = ''"
            >
              清空恢复默认模板
            </button>
            <span v-else style="font-size:11.5px;color:#64748b">留空则使用平台标准模板</span>
          </div>

          <div style="display:flex;align-items:center;gap:6px;flex-wrap:wrap;margin-bottom:8px">
            <span style="font-size:11.5px;color:#64748b">点击插入变量：</span>
            <button
              v-for="v in TEMPLATE_VARS"
              :key="v"
              type="button"
              class="c10-var-chip"
              :disabled="!canManage"
              @click="insertVar(v)"
            >
              {{ v }}
            </button>
          </div>

          <div class="form-group" style="margin-bottom:12px">
            <textarea
              ref="tplRef"
              v-model="form.cliTemplate"
              class="form-textarea"
              rows="4"
              :disabled="!canManage"
              style="font-family:ui-monospace,SFMono-Regular,Menlo,Consolas,monospace;font-size:12px;line-height:1.5"
              :placeholder="DEFAULT_CLI_TEMPLATE"
            ></textarea>
          </div>

          <!-- 实时预览卡片 -->
          <div class="c10-preview-card">
            <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;margin-bottom:8px;flex-wrap:wrap">
              <span style="font-size:12px;font-weight:600;color:#93c5fd">
                ⚡ 实时预览（示例：@corp/contract-risk-auditor v2.1.0 · {{ previewMode === 'GLOBAL' ? '全局模式' : '项目模式' }}）
              </span>
              <div style="display:flex;gap:6px;align-items:center">
                <button
                  type="button"
                  class="c10-preview-tab"
                  :class="{ active: previewMode === 'GLOBAL' }"
                  @click="previewMode = 'GLOBAL'"
                >
                  全局
                </button>
                <button
                  v-if="form.projectPath && form.projectPath.trim()"
                  type="button"
                  class="c10-preview-tab"
                  :class="{ active: previewMode === 'PROJECT' }"
                  @click="previewMode = 'PROJECT'"
                >
                  项目级
                </button>
                <span style="font-size:10.5px;padding:2px 7px;border-radius:999px;background:rgba(59,130,246,0.22);color:#93c5fd">
                  CLI / Git 联动生效
                </span>
              </div>
            </div>
            <pre class="c10-preview-code">{{ previewCli }}</pre>
            <div style="margin-top:8px;padding-top:8px;border-top:1px solid rgba(148,163,184,0.2);font-family:ui-monospace,SFMono-Regular,Menlo,Consolas,monospace;font-size:11.5px;color:#34d399;white-space:pre-wrap;word-break:break-all">
              # Git 拉取目录自动切换为：{{ previewDir }}
              {{ "\n" + previewGit }}
            </div>
          </div>
        </div>

        <div class="c10-drawer-footer">
          <span style="font-size:12px;color:#64748b">保存后将自动写入系统审计日志并即时同步至 Skill 广场</span>
          <div style="display:flex;gap:8px">
            <button class="btn btn-secondary btn-sm" @click="showDrawer = false">取消</button>
            <button v-if="canManage" class="btn btn-primary btn-sm" :disabled="saving" @click="saveClient">
              {{ saving ? '保存中...' : '保存并实时生效' }}
            </button>
          </div>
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
import {
  CLIENT_TYPE_OPTIONS,
  DEFAULT_CLI_TEMPLATE,
  TEMPLATE_VARS,
  clientTypeLabel,
  resolveClientInstallDir,
  renderClientCliSnippet,
  renderClientGitSnippet,
} from "../utils/clientTemplate.js";

const router = useRouter();
const items = ref([]);
const counts = ref({ ALL: 0, IDE: 0, DESKTOP: 0, CLI: 0, PLATFORM: 0 });
const canManage = ref(true);
const typeFilter = ref("ALL");
const keyword = ref("");
const showDrawer = ref(false);
const drawerMode = ref("create");
const saving = ref(false);
const previewMode = ref("GLOBAL");
const tplRef = ref(null);

const form = reactive({
  clientCode: "",
  name: "",
  clientType: "IDE",
  supportsSkill: true,
  supportsMcp: true,
  globalPath: "",
  projectPath: "",
  mcpConfigHint: "",
  cliTemplate: "",
  recommended: false,
  builtin: false,
  enabled: true,
  sortOrder: 60,
});

const SAMPLE_SKILL = {
  slug: "@corp/contract-risk-auditor",
  skillCode: "S0060100002",
  version: "v2.1.0",
};

const filteredItems = computed(() => {
  const kw = keyword.value.trim().toLowerCase();
  return items.value.filter((c) => {
    if (typeFilter.value !== "ALL" && String(c.clientType || "").toUpperCase() !== typeFilter.value) {
      return false;
    }
    if (!kw) return true;
    return (
      String(c.name || "").toLowerCase().includes(kw) ||
      String(c.clientCode || "").toLowerCase().includes(kw) ||
      String(c.globalPath || "").toLowerCase().includes(kw) ||
      String(c.projectPath || "").toLowerCase().includes(kw)
    );
  });
});

const pager = usePagination(filteredItems, { pageSize: 10 });
watch([typeFilter, keyword], () => pager.resetPage());
watch(
  () => form.projectPath,
  (val) => {
    if (!val || !val.trim()) previewMode.value = "GLOBAL";
  }
);

const previewClientObj = computed(() => ({
  clientCode: form.clientCode.trim() || "my-client",
  name: form.name.trim() || "自定义客户端",
  globalPath: form.globalPath.trim() || "~/.agents/skills",
  projectPath: form.projectPath.trim(),
  cliTemplate: form.cliTemplate,
}));

const previewDir = computed(() =>
  resolveClientInstallDir(previewClientObj.value, previewMode.value, SAMPLE_SKILL.skillCode)
);
const previewCli = computed(() =>
  renderClientCliSnippet(previewClientObj.value, SAMPLE_SKILL, previewMode.value)
);
const previewGit = computed(() =>
  renderClientGitSnippet(previewClientObj.value, SAMPLE_SKILL, previewMode.value)
);

async function load() {
  try {
    const r = await api("/api/v1/console/clients");
    items.value = r.items || [];
    counts.value = r.counts || { ALL: items.value.length };
    canManage.value = r.canManage !== false;
  } catch (e) {
    toast(e.message || "加载接入客户端失败");
  }
}

function openCreate() {
  drawerMode.value = "create";
  previewMode.value = "GLOBAL";
  Object.assign(form, {
    clientCode: "",
    name: "",
    clientType: "IDE",
    supportsSkill: true,
    supportsMcp: true,
    globalPath: "~/.corp-coder/skills",
    projectPath: ".corp/skills",
    mcpConfigHint: "",
    cliTemplate: "",
    recommended: false,
    builtin: false,
    enabled: true,
    sortOrder: (items.value.length + 1) * 10,
  });
  showDrawer.value = true;
}

function openEdit(c) {
  drawerMode.value = "edit";
  previewMode.value = "GLOBAL";
  Object.assign(form, {
    clientCode: c.clientCode || "",
    name: c.name || "",
    clientType: c.clientType || "IDE",
    supportsSkill: c.supportsSkill !== false,
    supportsMcp: c.supportsMcp !== false,
    globalPath: c.globalPath || "",
    projectPath: c.projectPath || "",
    mcpConfigHint: c.mcpConfigHint || "",
    cliTemplate: c.cliTemplate || "",
    recommended: Boolean(c.recommended),
    builtin: Boolean(c.builtin),
    enabled: c.enabled !== false,
    sortOrder: typeof c.sortOrder === "number" ? c.sortOrder : 100,
  });
  showDrawer.value = true;
}

function insertVar(token) {
  const el = tplRef.value;
  const cur = form.cliTemplate || "";
  if (el && typeof el.selectionStart === "number") {
    const start = el.selectionStart;
    const end = el.selectionEnd;
    form.cliTemplate = cur.slice(0, start) + token + cur.slice(end);
    requestAnimationFrame(() => {
      el.focus();
      el.setSelectionRange(start + token.length, start + token.length);
    });
  } else {
    form.cliTemplate = cur ? `${cur} ${token}` : token;
  }
}

async function saveClient() {
  if (!form.name.trim()) {
    toast("请填写客户端名称");
    return;
  }
  if (drawerMode.value === "create" && !form.clientCode.trim()) {
    toast("请填写客户端标识（仅小写字母/数字/连字符）");
    return;
  }
  if (!form.supportsSkill && !form.supportsMcp) {
    toast("至少需勾选一种适用能力（Skill 安装 或 MCP 接入）");
    return;
  }
  if (form.supportsSkill && !form.globalPath.trim()) {
    toast("支持 Skill 安装时，请填写全局安装目录");
    return;
  }
  saving.value = true;
  try {
    const payload = {
      clientCode: form.clientCode.trim().toLowerCase(),
      name: form.name.trim(),
      clientType: form.clientType,
      supportsSkill: form.supportsSkill,
      supportsMcp: form.supportsMcp,
      globalPath: form.globalPath.trim(),
      projectPath: form.projectPath.trim(),
      mcpConfigHint: form.mcpConfigHint.trim(),
      cliTemplate: form.cliTemplate.trim(),
      recommended: form.recommended,
      enabled: form.enabled,
      sortOrder: Number(form.sortOrder) || 100,
    };
    const r =
      drawerMode.value === "create"
        ? await api("/api/v1/console/clients", { method: "POST", body: payload })
        : await api(`/api/v1/console/clients/${encodeURIComponent(form.clientCode)}`, {
            method: "PUT",
            body: payload,
          });
    toast("✓ " + (r.message || "已保存"));
    showDrawer.value = false;
    await load();
  } catch (e) {
    toast(e.message);
  } finally {
    saving.value = false;
  }
}

async function toggleClient(c) {
  if (!canManage.value) return;
  try {
    const r = await api(`/api/v1/console/clients/${encodeURIComponent(c.clientCode)}/toggle`, {
      method: "POST",
    });
    toast("✓ " + r.message);
    await load();
  } catch (e) {
    toast(e.message);
  }
}

async function removeClient(c) {
  if (!window.confirm(`确认删除自定义接入客户端「${c.name}」（${c.clientCode}）？删除后将同步从 Skill 广场下线。`)) {
    return;
  }
  try {
    const r = await api(`/api/v1/console/clients/${encodeURIComponent(c.clientCode)}`, {
      method: "DELETE",
    });
    toast("✓ " + r.message);
    await load();
  } catch (e) {
    toast(e.message);
  }
}

onMounted(load);
</script>

<style scoped>
.c10-switch {
  width: 36px;
  height: 20px;
  border-radius: 999px;
  border: none;
  background: #cbd5e1;
  padding: 2px;
  display: inline-flex;
  align-items: center;
  transition: background 0.18s;
}
.c10-switch.on {
  background: #10b981;
}
.c10-switch:disabled {
  opacity: 0.55;
  cursor: not-allowed;
}
.c10-switch-knob {
  width: 16px;
  height: 16px;
  border-radius: 50%;
  background: #ffffff;
  box-shadow: 0 1px 2px rgba(15, 23, 42, 0.25);
  transform: translateX(0);
  transition: transform 0.18s;
}
.c10-switch.on .c10-switch-knob {
  transform: translateX(16px);
}

.c10-backdrop {
  position: fixed;
  inset: 0;
  background: rgba(15, 23, 42, 0.45);
  z-index: 180;
  display: flex;
  justify-content: flex-end;
}
.c10-drawer {
  width: min(640px, 100vw);
  height: 100vh;
  background: #ffffff;
  box-shadow: -12px 0 36px rgba(15, 23, 42, 0.22);
  display: flex;
  flex-direction: column;
}
.c10-drawer-header {
  padding: 16px 22px;
  border-bottom: 1px solid #e5e7eb;
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-shrink: 0;
}
.c10-drawer-body {
  padding: 18px 22px;
  overflow-y: auto;
  flex: 1;
}
.c10-drawer-footer {
  padding: 14px 22px;
  border-top: 1px solid #e5e7eb;
  background: #f8fafc;
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}
.c10-section-title {
  font-size: 13px;
  font-weight: 700;
  color: #0f172a;
  margin-bottom: 10px;
}
.c10-cap-chip {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 5px 10px;
  border-radius: 6px;
  border: 1px solid #e2e8f0;
  background: #f8fafc;
  color: #475569;
  font-size: 12px;
  cursor: pointer;
  white-space: nowrap;
}
.c10-cap-chip.active {
  background: #eff6ff;
  border-color: #93c5fd;
  color: #1d4ed8;
  font-weight: 600;
}
.c10-cap-chip.violet.active {
  background: #f5f3ff;
  border-color: #c4b5fd;
  color: #6d28d9;
}
.c10-var-chip {
  border: 1px solid #cbd5e1;
  background: #f8fafc;
  color: #334155;
  border-radius: 5px;
  padding: 2px 7px;
  font-size: 11.5px;
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
}
.c10-var-chip:hover:not(:disabled) {
  background: #eff6ff;
  border-color: #93c5fd;
  color: #1d4ed8;
}
.c10-preview-card {
  background: #0f172a;
  border-radius: 10px;
  padding: 13px 15px;
  color: #e2e8f0;
}
.c10-preview-code {
  margin: 0;
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 11.5px;
  line-height: 1.55;
  color: #e2e8f0;
  white-space: pre-wrap;
  word-break: break-all;
}
.c10-preview-tab {
  border: 1px solid rgba(148, 163, 184, 0.35);
  background: transparent;
  color: #cbd5e1;
  font-size: 11px;
  padding: 2px 8px;
  border-radius: 4px;
}
.c10-preview-tab.active {
  background: #2563eb;
  border-color: #3b82f6;
  color: #ffffff;
  font-weight: 600;
}
</style>
