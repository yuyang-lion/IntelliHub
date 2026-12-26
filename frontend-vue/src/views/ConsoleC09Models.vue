<template>
  <ConsoleShell>
    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:18px;flex-wrap:wrap;gap:10px">
      <div>
        <h2 style="font-size:20px;margin:0">C09 模型管理（模型供应商 · API Key · 模型接入）</h2>
        <div style="font-size:12px;color:#6b7280;margin-top:3px">配置大模型供应商 API Key 并勾选开放的模型，保存后即可在 P04 AI 实验场对话框中直接选用</div>
      </div>
      <div style="display:flex;gap:10px">
        <button class="btn btn-outline btn-sm" @click="router.push('/portal/playground')">去 P04 AI 实验场使用 →</button>
        <button class="btn btn-primary btn-sm" @click="resetForm">+ 新增模型供应商</button>
      </div>
    </div>

    <!-- 3 步配置卡片 -->
    <div class="card" style="margin-bottom:18px;border:1px solid #bfdbfe">
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:14px">
        <strong style="font-size:15px;color:#0f3d8a">
          {{ form.id ? '编辑模型供应商配置' : '配置模型供应商与模型列表' }}
        </strong>
        <button v-if="form.id" class="btn btn-secondary btn-sm" @click="resetForm">取消编辑</button>
      </div>

      <!-- Step 1: 选择模型供应商 -->
      <div style="margin-bottom:16px">
        <div style="font-size:13px;font-weight:700;color:#1e3a8a;margin-bottom:8px">第 1 步 · 选择模型供应商</div>
        <div style="display:grid;grid-template-columns:repeat(4,1fr);gap:10px">
          <button
            v-for="p in providers"
            :key="p.id"
            type="button"
            @click="selectProvider(p)"
            style="display:flex;align-items:center;gap:10px;padding:10px 12px;border-radius:8px;cursor:pointer;text-align:left;transition:all 0.15s"
            :style="{
              background: form.providerId === p.id ? '#eff6ff' : '#ffffff',
              border: form.providerId === p.id ? '2px solid #2563eb' : '1px solid #e5e7eb'
            }"
          >
            <div style="width:32px;height:32px;border-radius:8px;display:flex;align-items:center;justify-content:center;font-weight:700;font-size:13px;flex-shrink:0"
                 :style="{ background: p.bg, color: p.color }">
              {{ p.icon }}
            </div>
            <div style="min-width:0">
              <div style="font-size:12.5px;font-weight:600;color:#111827;white-space:nowrap;overflow:hidden;text-overflow:ellipsis">{{ p.name }}</div>
              <div style="font-size:11px;color:#6b7280">{{ (p.models || []).length }} 个预置模型</div>
            </div>
          </button>
        </div>
      </div>

      <!-- Step 2: 输入 API Key 与接口地址 -->
      <div style="margin-bottom:16px;padding:14px;background:#f8fafc;border-radius:8px;border:1px solid #e5e7eb">
        <div style="font-size:13px;font-weight:700;color:#1e3a8a;margin-bottom:10px">第 2 步 · 输入 API Key 并获取供应商模型</div>
        <div style="display:grid;grid-template-columns:1.2fr 1.5fr auto;gap:10px;align-items:end">
          <div class="form-group" style="margin-bottom:0">
            <label class="form-label">* API Key（{{ currentProvider?.name || form.providerName }}）</label>
            <div style="display:flex;gap:6px">
              <input
                v-model="form.apiKey"
                :type="showKey ? 'text' : 'password'"
                class="form-input"
                placeholder="输入供应商 API Key，如 sk-xxxxxxxx..."
              />
              <button type="button" class="btn btn-secondary btn-sm" style="white-space:nowrap;padding:4px 8px" :title="showKey ? '隐藏 API Key' : '显示 API Key'" @click="showKey = !showKey">
                {{ showKey ? '🙈' : '👁' }}
              </button>
              <button type="button" class="btn btn-outline btn-sm" style="white-space:nowrap;padding:4px 8px" title="复制 API Key" @click="copyFormApiKey">
                📋
              </button>
            </div>
          </div>
          <div class="form-group" style="margin-bottom:0">
            <label class="form-label">API Base URL（OpenAI 兼容地址）</label>
            <input v-model="form.baseUrl" class="form-input" placeholder="https://api.deepseek.com/v1" />
          </div>
          <button type="button" class="btn btn-primary" :disabled="fetching" @click="fetchModels">
            {{ fetching ? '拉取中...' : '⚡ 获取供应商模型' }}
          </button>
        </div>
        <div v-if="fetchNotice" style="margin-top:8px;font-size:12px;color:#047857">✓ {{ fetchNotice }}</div>
      </div>

      <!-- Step 3: 选择供应商提供的模型 -->
      <div style="margin-bottom:14px;padding:14px;background:#ffffff;border-radius:8px;border:1px solid #e5e7eb">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;flex-wrap:wrap;gap:8px">
          <div style="font-size:13px;font-weight:700;color:#1e3a8a">
            第 3 步 · 选择供应商提供的模型（已选 {{ form.models.length }} / {{ availableModels.length }}）
          </div>
          <div style="display:flex;gap:8px;align-items:center">
            <button type="button" class="btn-link" @click="selectAllModels">全选</button>
            <button type="button" class="btn-link" @click="form.models = []">清空</button>
            <div style="display:flex;gap:6px">
              <input v-model="customModelInput" class="form-input" style="width:180px;padding:4px 8px;font-size:12px" placeholder="自定义模型 ID..." @keydown.enter.prevent="addCustomModel" />
              <button type="button" class="btn btn-outline btn-sm" @click="addCustomModel">+ 追加</button>
            </div>
          </div>
        </div>

        <div v-if="availableModels.length" style="display:grid;grid-template-columns:repeat(3,1fr);gap:8px;margin-bottom:12px">
          <label
            v-for="m in availableModels"
            :key="m"
            style="display:flex;align-items:center;gap:8px;padding:8px 10px;border-radius:6px;cursor:pointer;font-size:12.5px"
            :style="{
              background: form.models.includes(m) ? '#eff6ff' : '#f9fafb',
              border: form.models.includes(m) ? '1px solid #93c5fd' : '1px solid #e5e7eb'
            }"
          >
            <input type="checkbox" :value="m" v-model="form.models" />
            <code style="font-size:12px;word-break:break-all">{{ m }}</code>
          </label>
        </div>
        <div v-else style="font-size:12.5px;color:#9ca3af;padding:10px 0">
          请先在第 2 步输入 API Key 并点击「⚡ 获取供应商模型」加载可用模型列表。
        </div>

        <div style="display:flex;justify-content:space-between;align-items:center;gap:12px;padding-top:10px;border-top:1px solid #f3f4f6;flex-wrap:wrap">
          <div style="display:flex;align-items:center;gap:8px">
            <label class="form-label" style="margin:0;white-space:nowrap">默认模型：</label>
            <select v-model="form.defaultModel" class="form-select" style="width:240px">
              <option v-for="m in form.models" :key="m" :value="m">{{ m }}</option>
            </select>
          </div>
          <button type="button" class="btn btn-primary" :disabled="!form.models.length" @click="saveConfig">
            💾 保存模型配置并同步至 AI 实验场
          </button>
        </div>
      </div>
    </div>

    <!-- 已配置的模型供应商列表 -->
    <div class="card" style="overflow-x:auto">
      <h3 style="font-size:15px;margin-bottom:12px">已配置的模型供应商 ({{ configs.length }})</h3>
      <table class="data-table">
        <thead>
          <tr>
            <th>模型供应商</th>
            <th>API Base URL</th>
            <th>API Key（已脱敏）</th>
            <th>已启用模型</th>
            <th>状态</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="c in configsPager.pagedItems.value" :key="c.id">
            <td>
              <strong>{{ c.providerName }}</strong>
              <div style="font-size:11px;color:#9ca3af">{{ c.lastTest }}</div>
            </td>
            <td><code style="font-size:11.5px;word-break:break-all;display:inline-block;max-width:220px">{{ c.baseUrl }}</code></td>
            <td style="white-space:nowrap"><code>{{ c.apiKeyMasked }}</code></td>
            <td>
              <div style="display:flex;flex-wrap:wrap;gap:4px;max-width:240px">
                <span v-for="m in c.models || []" :key="m" class="badge" :class="m === c.defaultModel ? 'badge-blue' : 'badge-gray'">
                  {{ m }}<span v-if="m === c.defaultModel"> ★</span>
                </span>
              </div>
            </td>
            <td>
              <span class="badge" :class="c.enabled ? 'badge-green' : 'badge-gray'">{{ c.enabled ? '已启用' : '已停用' }}</span>
            </td>
            <td style="white-space:nowrap">
              <button class="btn-link" @click="editConfig(c)">编辑</button>
              <button class="btn-link" @click="toggleConfig(c.id)">{{ c.enabled ? '停用' : '启用' }}</button>
              <button class="btn-link danger" @click="removeConfig(c.id)">删除</button>
            </td>
          </tr>
          <tr v-if="!configs.length">
            <td colspan="6" style="text-align:center;color:#9ca3af;padding:24px">暂无已配置的模型供应商，请在上方选择供应商并输入 API Key 完成接入</td>
          </tr>
        </tbody>
      </table>
      <PaginationBar v-model:page="configsPager.page.value" v-model:page-size="configsPager.pageSize.value" :total="configsPager.total.value" :page-sizes="configsPager.pageSizes" />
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
const providers = ref([]);
const configs = ref([]);
const configsPager = usePagination(configs, { pageSize: 10 });
const availableModels = ref([]);
const fetching = ref(false);
const fetchNotice = ref("");
const showKey = ref(false);
const customModelInput = ref("");

const form = reactive({
  id: "",
  providerId: "deepseek",
  providerName: "DeepSeek",
  baseUrl: "https://api.deepseek.com/v1",
  apiKey: "",
  models: [],
  defaultModel: "",
  enabled: true,
});

const currentProvider = computed(() => providers.value.find((p) => p.id === form.providerId) || null);

watch(
  () => form.models,
  (list) => {
    if (list.length && !list.includes(form.defaultModel)) {
      form.defaultModel = list[0];
    } else if (!list.length) {
      form.defaultModel = "";
    }
  },
  { deep: true }
);

function selectProvider(p) {
  form.id = "";
  form.providerId = p.id;
  form.providerName = p.name;
  form.baseUrl = p.defaultBaseUrl;
  form.apiKey = "";
  form.models = [];
  form.defaultModel = "";
  availableModels.value = [];
  fetchNotice.value = "";
}

function resetForm() {
  const first = providers.value.find((p) => p.id === "deepseek") || providers.value[0];
  if (first) selectProvider(first);
}

function copyFormApiKey() {
  if (!form.apiKey.trim()) { toast("当前未输入 API Key"); return; }
  navigator.clipboard?.writeText(form.apiKey.trim());
  toast("✓ API Key 已复制到剪贴板");
}

async function fetchModels() {
  if (!form.apiKey.trim()) {
    toast("请先输入该供应商的 API Key");
    return;
  }
  fetching.value = true;
  fetchNotice.value = "";
  try {
    const r = await api("/api/v1/console/models/fetch-models", {
      method: "POST",
      body: { providerId: form.providerId, baseUrl: form.baseUrl, apiKey: form.apiKey },
    });
    availableModels.value = [...(r.models || [])];
    if (!form.models.length && availableModels.value.length) {
      form.models = availableModels.value.slice(0, Math.min(2, availableModels.value.length));
    }
    fetchNotice.value = r.message;
    toast("✓ " + r.message);
  } catch (e) {
    toast(e.message);
  } finally {
    fetching.value = false;
  }
}

function selectAllModels() {
  form.models = [...availableModels.value];
}

function addCustomModel() {
  const m = customModelInput.value.trim();
  if (!m) return;
  if (!availableModels.value.includes(m)) availableModels.value.push(m);
  if (!form.models.includes(m)) form.models.push(m);
  customModelInput.value = "";
}

async function saveConfig() {
  try {
    const r = await api("/api/v1/console/models", { method: "POST", body: { ...form } });
    toast("✓ " + r.message);
    await load();
    resetForm();
  } catch (e) {
    toast(e.message);
  }
}

function editConfig(c) {
  const meta = providers.value.find((p) => p.id === c.providerId);
  form.id = c.id;
  form.providerId = c.providerId;
  form.providerName = c.providerName;
  form.baseUrl = c.baseUrl;
  form.apiKey = c.apiKeyMasked;
  form.models = [...(c.models || [])];
  form.defaultModel = c.defaultModel || form.models[0] || "";
  form.enabled = c.enabled;
  const merged = new Set([...(meta?.models || []), ...(c.models || [])]);
  availableModels.value = Array.from(merged);
  fetchNotice.value = "已加载当前配置，如需更换 API Key 请重新输入，否则保留原密钥不变";
}

async function toggleConfig(id) {
  const r = await api(`/api/v1/console/models/${id}/toggle`, { method: "POST" });
  toast(r.message);
  await load();
}

async function removeConfig(id) {
  const r = await api(`/api/v1/console/models/${id}`, { method: "DELETE" });
  toast(r.message);
  await load();
}

async function load() {
  const r = await api("/api/v1/console/models");
  providers.value = r.providers || [];
  configs.value = r.configs || [];
  if (!form.providerId && providers.value.length) {
    selectProvider(providers.value[0]);
  }
}

onMounted(load);
</script>
