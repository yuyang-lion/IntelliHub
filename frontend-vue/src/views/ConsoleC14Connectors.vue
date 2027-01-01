<template>
  <ConsoleShell>
    <div class="cc-page">
      <!-- Clean Header: Title + Search + Add Button -->
      <div class="cc-header">
        <div>
          <h2 class="cc-title">渠道连接器</h2>
          <p class="cc-sub">按需安装并配置外部协同工具与生态服务，启用后可在审批流程中直接调用。</p>
        </div>
        <div class="cc-header-actions">
          <input
            v-model="searchQuery"
            class="cc-search-input"
            type="text"
            placeholder="搜索连接器..."
          />
          <button type="button" class="cc-btn cc-btn-primary cc-btn-lg" @click="openCreateDrawer">
            + 新增渠道连接器
          </button>
        </div>
      </div>

      <!-- Minimal Underline Tabs -->
      <div class="cc-tabs">
        <button
          v-for="tab in tabs"
          :key="tab.key"
          type="button"
          class="cc-tab"
          :class="{ active: activeTab === tab.key }"
          @click="activeTab = tab.key"
        >
          {{ tab.label }}
        </button>
      </div>

      <!-- Clean 3-Column Card Grid -->
      <div v-if="loading" class="cc-empty">加载中...</div>
      <div v-else-if="filteredCards.length === 0" class="cc-empty">暂无匹配的渠道连接器</div>
      <div v-else class="cc-grid">
        <div v-for="item in filteredCards" :key="item.id" class="cc-card">
          <div class="cc-card-top">
            <div class="cc-card-brand">
              <span class="cc-icon" :style="{ background: iconMeta(item.platform, item.name).bg }">
                {{ iconMeta(item.platform, item.name).char }}
              </span>
              <span class="cc-card-name">{{ item.name }}</span>
            </div>
            <div v-if="item.installed" class="cc-status">
              <span class="cc-dot" :class="item.enabled ? 'dot-on' : 'dot-off'"></span>
              <span :class="item.enabled ? 'status-on' : 'status-off'">
                {{ item.enabled ? '已启用' : '已停用' }}
              </span>
            </div>
          </div>

          <p class="cc-card-desc">{{ item.description }}</p>

          <div class="cc-card-foot">
            <div v-if="item.installed && !item.externalRoute" class="cc-more-wrap">
              <button
                type="button"
                class="cc-more-btn"
                title="更多操作"
                @click.stop="toggleMenu(item.id)"
              >···</button>
              <div v-if="openMenuId === item.id" class="cc-dropdown" @click.stop>
                <button type="button" class="cc-dd-item" @click="openLogsModal(item)">查看推送记录</button>
                <button
                  v-if="item.builtin !== false"
                  type="button"
                  class="cc-dd-item danger"
                  @click="uninstallItem(item)"
                >卸载连接器</button>
                <button
                  v-else
                  type="button"
                  class="cc-dd-item danger"
                  @click="deleteCustomItem(item)"
                >删除连接器</button>
              </div>
            </div>
            <div v-else></div>

            <button
              v-if="item.externalRoute"
              type="button"
              class="cc-btn"
              :class="item.installed ? 'cc-btn-outline' : 'cc-btn-dark'"
              @click="router.push(item.externalRoute)"
            >
              {{ item.installed ? '配置' : '前往配置' }}
            </button>
            <button
              v-else-if="item.installed"
              type="button"
              class="cc-btn cc-btn-outline"
              @click="openEditDrawer(item)"
            >
              配置
            </button>
            <button
              v-else
              type="button"
              class="cc-btn cc-btn-dark"
              @click="installAndOpen(item)"
            >
              安装
            </button>
          </div>
        </div>
      </div>
    </div>

    <!-- Right Slide-Over Minimal Drawer (480px) — Unified for Create & Configure -->
    <div v-if="drawerOpen" class="cc-scrim" @click.self="closeDrawer">
      <div class="cc-drawer">
        <!-- Drawer Header -->
        <div class="cc-drawer-head">
          <div class="cc-drawer-brand">
            <span
              class="cc-icon cc-icon-sm"
              :style="{ background: drawerMode === 'create' ? '#0f172a' : iconMeta(activePlatform, form.name).bg }"
            >
              {{ drawerMode === 'create' ? '+' : iconMeta(activePlatform, form.name).char }}
            </span>
            <div>
              <div class="cc-drawer-title">
                {{ drawerMode === 'create' ? '新增渠道连接器' : (drawerItem?.name || form.name) }}
              </div>
              <div class="cc-drawer-sub">
                {{ drawerMode === 'create' ? '新建多实例渠道或接入企业自定义通知系统' : '协同通知连接器' }}
              </div>
            </div>
          </div>
          <div class="cc-drawer-head-right">
            <button
              v-if="drawerMode === 'edit'"
              type="button"
              class="cc-switch"
              :class="{ on: form.enabled }"
              role="switch"
              :aria-checked="form.enabled"
              @click="form.enabled = !form.enabled"
            >
              <span class="cc-switch-knob"></span>
            </button>
            <button type="button" class="cc-close" aria-label="关闭" @click="closeDrawer">×</button>
          </div>
        </div>

        <!-- Drawer Single-Column Form Body -->
        <div class="cc-drawer-body">
          <!-- Create Mode Switcher: Template Multi-Instance vs Custom Channel -->
          <div v-if="drawerMode === 'create'" class="cc-field">
            <label class="cc-label">创建方式</label>
            <div class="cc-seg">
              <button
                type="button"
                class="cc-seg-btn"
                :class="{ active: createKind === 'TEMPLATE' }"
                @click="switchCreateKind('TEMPLATE')"
              >
                基于已有模板（多实例）
              </button>
              <button
                type="button"
                class="cc-seg-btn"
                :class="{ active: createKind === 'CUSTOM' }"
                @click="switchCreateKind('CUSTOM')"
              >
                自定义渠道
              </button>
            </div>
          </div>

          <!-- Template Selector (when creating from existing template) -->
          <div v-if="drawerMode === 'create' && createKind === 'TEMPLATE'" class="cc-field">
            <label class="cc-label">选择平台模板 *</label>
            <select v-model="form.platform" class="cc-input" @change="onTemplatePlatformChange">
              <option value="FEISHU">飞书 / Lark</option>
              <option value="SLACK">Slack</option>
              <option value="DINGTALK">钉钉</option>
              <option value="WECOM">企业微信</option>
              <option value="MS_TEAMS">Microsoft Teams</option>
              <option value="GOOGLE_CHAT">Google Chat</option>
              <option value="GENERIC_WEBHOOK">Webhook</option>
            </select>
          </div>

          <!-- Connector Name (shown on Create OR editing non-builtin/custom) -->
          <div v-if="drawerMode === 'create' || drawerItem?.builtin === false || activePlatform === 'CUSTOM'" class="cc-field">
            <label class="cc-label">连接器名称 *</label>
            <input
              v-model="form.name"
              class="cc-input"
              type="text"
              :placeholder="activePlatform === 'CUSTOM' ? '如：内部 OA 审批通知' : '如：飞书 · 运维值班群'"
            />
          </div>

          <!-- ==================== CUSTOM CHANNEL FIELDS ==================== -->
          <template v-if="activePlatform === 'CUSTOM'">
            <div class="cc-field">
              <label class="cc-label">鉴权方式</label>
              <select v-model="form.authMode" class="cc-input">
                <option value="ENTERPRISE_APP">App ID + App Secret（企业应用）</option>
                <option value="BEARER_TOKEN">Bearer Token</option>
                <option value="WEBHOOK">HMAC-SHA256 Webhook</option>
              </select>
            </div>

            <div class="cc-field">
              <label class="cc-label">接口地址 (Endpoint URL) *</label>
              <input
                v-model="form.webhookUrl"
                class="cc-input"
                type="text"
                placeholder="https://oa.corp.internal/api/v1/notify"
              />
              <div class="cc-hint">测试与发送时均真实发起请求，并经过防 SSRF 外联安全校验</div>
            </div>

            <div v-if="form.authMode === 'ENTERPRISE_APP'" class="cc-two-col">
              <div class="cc-field">
                <label class="cc-label">App ID *</label>
                <input v-model="form.appId" class="cc-input" type="text" placeholder="输入应用 ID" />
              </div>
              <div class="cc-field">
                <label class="cc-label">App Secret *</label>
                <div class="cc-secret-wrap">
                  <input
                    v-model="form.appSecret"
                    class="cc-input cc-input-secret"
                    :type="showSecret ? 'text' : 'password'"
                    :placeholder="drawerItem?.hasAppSecret ? (drawerItem.appSecretMask || '已加密，留空不变') : '输入密钥'"
                  />
                  <button type="button" class="cc-secret-toggle" @click="showSecret = !showSecret">
                    {{ showSecret ? '隐藏' : '显示' }}
                  </button>
                </div>
              </div>
            </div>

            <div v-else-if="form.authMode === 'BEARER_TOKEN'" class="cc-field">
              <label class="cc-label">Bearer Token *</label>
              <div class="cc-secret-wrap">
                <input
                  v-model="form.appSecret"
                  class="cc-input cc-input-secret"
                  :type="showSecret ? 'text' : 'password'"
                  :placeholder="drawerItem?.hasAppSecret ? (drawerItem.appSecretMask || '已加密，留空不变') : '输入访问令牌'"
                />
                <button type="button" class="cc-secret-toggle" @click="showSecret = !showSecret">
                  {{ showSecret ? '隐藏' : '显示' }}
                </button>
              </div>
            </div>

            <div v-else class="cc-field">
              <label class="cc-label">签名密钥（可选）</label>
              <div class="cc-secret-wrap">
                <input
                  v-model="form.signingSecret"
                  class="cc-input cc-input-secret"
                  :type="showSigningSecret ? 'text' : 'password'"
                  :placeholder="drawerItem?.hasSigningSecret ? '已加密存储，留空保持不变' : 'HMAC-SHA256 签名密钥'"
                />
                <button type="button" class="cc-secret-toggle" @click="showSigningSecret = !showSigningSecret">
                  {{ showSigningSecret ? '隐藏' : '显示' }}
                </button>
              </div>
            </div>

            <div class="cc-field">
              <label class="cc-label">简介（可选）</label>
              <input
                v-model="form.description"
                class="cc-input"
                type="text"
                placeholder="一句话描述用途，如：推送高危审批单至内部 OA"
              />
            </div>
          </template>

          <!-- ==================== PLATFORM TEMPLATE FIELDS ==================== -->
          <template v-else>
            <div v-if="activePlatform !== 'GENERIC_WEBHOOK'" class="cc-field">
              <label class="cc-label">连接方式</label>
              <div class="cc-seg">
                <button
                  type="button"
                  class="cc-seg-btn"
                  :class="{ active: form.authMode === 'ENTERPRISE_APP' }"
                  @click="form.authMode = 'ENTERPRISE_APP'"
                >
                  企业应用（推荐）
                </button>
                <button
                  type="button"
                  class="cc-seg-btn"
                  :class="{ active: form.authMode === 'WEBHOOK' }"
                  @click="form.authMode = 'WEBHOOK'"
                >
                  群机器人 Webhook
                </button>
              </div>
            </div>

            <template v-if="form.authMode === 'ENTERPRISE_APP' && activePlatform !== 'GENERIC_WEBHOOK'">
              <div v-if="platformSchema.appIdLabel" class="cc-field">
                <label class="cc-label">{{ platformSchema.appIdLabel }} *</label>
                <input
                  v-model="form.appId"
                  class="cc-input"
                  type="text"
                  :placeholder="platformSchema.appIdPlaceholder"
                />
              </div>

              <div class="cc-field">
                <label class="cc-label">{{ platformSchema.secretLabel }} *</label>
                <div class="cc-secret-wrap">
                  <input
                    v-model="form.appSecret"
                    class="cc-input cc-input-secret"
                    :type="showSecret ? 'text' : 'password'"
                    :placeholder="drawerItem?.hasAppSecret ? (drawerItem.appSecretMask || '已加密存储，留空保持不变') : platformSchema.secretPlaceholder"
                  />
                  <button type="button" class="cc-secret-toggle" @click="showSecret = !showSecret">
                    {{ showSecret ? '隐藏' : '显示' }}
                  </button>
                </div>
                <div class="cc-hint">AES-256 密文存储，点击「测试连接」将真实校验凭据有效性</div>
              </div>

              <div v-if="activePlatform === 'WECOM'" class="cc-field">
                <label class="cc-label">AgentId *</label>
                <input v-model="form.agentId" class="cc-input" type="text" placeholder="如：1000002" />
              </div>

              <div v-if="activePlatform === 'MS_TEAMS'" class="cc-field">
                <label class="cc-label">Tenant ID *</label>
                <input v-model="form.tenantId" class="cc-input" type="text" placeholder="Microsoft Entra ID Tenant UUID" />
              </div>

              <div v-if="activePlatform === 'FEISHU'" class="cc-field">
                <label class="cc-label">服务区域</label>
                <select v-model="form.feishuRegion" class="cc-input">
                  <option value="CN">飞书中国版 (open.feishu.cn)</option>
                  <option value="LARK">Lark 国际版 (open.larksuite.com)</option>
                </select>
              </div>

              <div class="cc-field">
                <label class="cc-label">接收方式</label>
                <select v-model="form.deliveryMode" class="cc-input">
                  <option value="DM_AND_GROUP">优先私聊审批人，同时抄送默认群</option>
                  <option value="DM_ONLY">仅私聊当前审批节点审批人</option>
                  <option value="GROUP_ONLY">仅推送至默认通知群</option>
                </select>
              </div>

              <div class="cc-field">
                <label class="cc-label">{{ platformSchema.chatLabel }}</label>
                <input
                  v-model="form.targetChatId"
                  class="cc-input"
                  type="text"
                  :placeholder="platformSchema.chatPlaceholder"
                />
              </div>

              <a
                v-if="platformSchema.docUrl"
                :href="platformSchema.docUrl"
                target="_blank"
                rel="noopener noreferrer"
                class="cc-doc-link"
              >
                需要帮助？查看{{ platformSchema.displayName }}凭证获取指引 ↗
              </a>
            </template>

            <template v-else>
              <div class="cc-field">
                <label class="cc-label">Webhook URL *</label>
                <input
                  v-model="form.webhookUrl"
                  class="cc-input"
                  type="text"
                  :placeholder="platformSchema.webhookPlaceholder"
                />
                <div class="cc-hint">保存与测试均自动经过防 SSRF 外联安全校验并真实请求目标地址</div>
              </div>

              <div class="cc-field">
                <label class="cc-label">签名密钥（可选）</label>
                <div class="cc-secret-wrap">
                  <input
                    v-model="form.signingSecret"
                    class="cc-input cc-input-secret"
                    :type="showSigningSecret ? 'text' : 'password'"
                    :placeholder="drawerItem?.hasSigningSecret ? '已加密存储，留空保持不变' : '填写加签 Secret（HMAC-SHA256）'"
                  />
                  <button type="button" class="cc-secret-toggle" @click="showSigningSecret = !showSigningSecret">
                    {{ showSigningSecret ? '隐藏' : '显示' }}
                  </button>
                </div>
              </div>
            </template>
          </template>

          <!-- Lightweight Collapsible Advanced Options -->
          <div class="cc-adv-wrap">
            <button type="button" class="cc-adv-toggle" @click="showAdvanced = !showAdvanced">
              {{ showAdvanced ? '收起高级设置' : '高级设置（卡片语言与移动 H5 地址）' }}
            </button>
            <div v-if="showAdvanced" class="cc-adv-body">
              <div class="cc-field">
                <label class="cc-label">卡片语言</label>
                <select v-model="form.cardLocale" class="cc-input">
                  <option value="AUTO">自动（按渠道区域）</option>
                  <option value="zh-CN">简体中文</option>
                  <option value="en-US">English</option>
                  <option value="ja-JP">日本語</option>
                  <option value="ko-KR">한국어</option>
                  <option value="de-DE">Deutsch</option>
                  <option value="ru-RU">Русский</option>
                </select>
              </div>
              <div class="cc-field">
                <label class="cc-label">移动审批 H5 访问域名（可选）</label>
                <input
                  v-model="form.h5BaseUrl"
                  class="cc-input"
                  type="text"
                  placeholder="默认使用平台地址，如 https://ih.corp.internal"
                />
              </div>
            </div>
          </div>

          <!-- Inline Real Test Error / Success Banner (clear, never truncated) -->
          <div v-if="testStatus" class="cc-test-banner" :class="testStatus.ok ? 'ok' : 'err'">
            <span class="cc-dot" :class="testStatus.ok ? 'dot-on' : 'dot-err'"></span>
            <span>{{ testStatus.text }}</span>
          </div>
        </div>

        <!-- Drawer Sticky Footer -->
        <div class="cc-drawer-foot">
          <div class="cc-foot-left">
            <button
              type="button"
              class="cc-btn cc-btn-outline"
              :disabled="testing"
              @click="testConnection"
            >
              {{ testing ? '真实校验中...' : '测试连接' }}
            </button>
            <span v-if="!testStatus" class="cc-foot-hint">真实校验接口连通性</span>
          </div>
          <div class="cc-foot-right">
            <button type="button" class="cc-btn cc-btn-outline" @click="closeDrawer">取消</button>
            <button type="button" class="cc-btn cc-btn-primary" :disabled="saving" @click="submitDrawer">
              {{ saving ? '处理中...' : (drawerMode === 'create' ? '创建' : '保存') }}
            </button>
          </div>
        </div>
      </div>
    </div>

    <!-- Lightweight Push Logs Modal -->
    <div v-if="logsModalItem" class="cc-scrim" @click.self="logsModalItem = null">
      <div class="cc-modal">
        <div class="cc-drawer-head" style="padding:18px 22px">
          <strong style="font-size:15px;color:#0f172a">{{ logsModalItem.name }} · 最近推送记录</strong>
          <button type="button" class="cc-close" @click="logsModalItem = null">×</button>
        </div>
        <div style="padding:16px 22px;max-height:420px;overflow-y:auto">
          <div v-if="!logsList.length" class="cc-empty" style="padding:28px 0">暂无推送记录</div>
          <div v-for="l in logsList" :key="l.id" class="cc-log-row">
            <div style="display:flex;justify-content:space-between;align-items:center;gap:8px">
              <strong style="font-size:13px;color:#0f172a">{{ l.orderNo || '测试工单' }} · {{ l.nodeName || '审批节点' }}</strong>
              <span style="font-size:12px" :style="{ color: l.deliveryStatus === 'SENT' ? '#059669' : '#dc2626' }">
                {{ l.deliveryStatus }} · {{ l.latencyMs }}ms
              </span>
            </div>
            <div style="font-size:12px;color:#64748b;margin-top:4px">{{ l.title }}</div>
            <div v-if="l.errorMessage" style="font-size:11.5px;color:#dc2626;margin-top:3px">{{ l.errorMessage }}</div>
            <div style="font-size:11px;color:#94a3b8;margin-top:3px">{{ l.createdAt }}</div>
          </div>
        </div>
      </div>
    </div>
  </ConsoleShell>
</template>

<script setup>
import { ref, reactive, computed, onMounted, onUnmounted } from "vue";
import { useRouter } from "vue-router";
import ConsoleShell from "../components/ConsoleShell.vue";
import { api, toast } from "../api.js";

const router = useRouter();
const loading = ref(false);
const searchQuery = ref("");
const activeTab = ref("ALL");
const imItems = ref([]);
const ecoItems = ref([]);
const openMenuId = ref("");

const drawerOpen = ref(false);
const drawerMode = ref("edit"); // 'edit' | 'create'
const createKind = ref("CUSTOM"); // 'TEMPLATE' | 'CUSTOM'
const drawerItem = ref(null);
const saving = ref(false);
const testing = ref(false);
const testStatus = ref(null);
const showSecret = ref(false);
const showSigningSecret = ref(false);
const showAdvanced = ref(false);
const logsModalItem = ref(null);
const logsList = ref([]);

const form = reactive({
  platform: "CUSTOM",
  name: "",
  description: "",
  enabled: true,
  authMode: "ENTERPRISE_APP",
  appId: "",
  appSecret: "",
  deliveryMode: "DM_AND_GROUP",
  targetChatId: "",
  agentId: "",
  tenantId: "",
  feishuRegion: "CN",
  webhookUrl: "",
  signingSecret: "",
  cardLocale: "AUTO",
  h5BaseUrl: "",
});

const activePlatform = computed(() =>
  drawerMode.value === "create"
    ? (createKind.value === "CUSTOM" ? "CUSTOM" : form.platform)
    : (drawerItem.value?.platform || "FEISHU")
);

const allCards = computed(() => [...imItems.value, ...ecoItems.value]);
const installedCount = computed(() => allCards.value.filter((c) => c.installed).length);

const tabs = computed(() => [
  { key: "ALL", label: "全部" },
  { key: "INSTALLED", label: `已安装 (${installedCount.value})` },
  { key: "IM", label: "协同通知" },
  { key: "REGISTRY", label: "服务发现" },
  { key: "SIEM", label: "审计外推" },
]);

const filteredCards = computed(() => {
  const q = searchQuery.value.trim().toLowerCase();
  return allCards.value.filter((c) => {
    if (activeTab.value === "INSTALLED" && !c.installed) return false;
    if (activeTab.value === "IM" && c.category !== "IM") return false;
    if (activeTab.value === "REGISTRY" && c.category !== "REGISTRY") return false;
    if (activeTab.value === "SIEM" && c.category !== "SIEM") return false;
    if (q) {
      const hay = `${c.name || ""} ${c.platform || ""} ${c.description || ""}`.toLowerCase();
      if (!hay.includes(q)) return false;
    }
    return true;
  });
});

function iconMeta(platform, name = "") {
  const p = String(platform || "").toUpperCase();
  const map = {
    FEISHU: { char: "飞", bg: "#3272F6" },
    SLACK: { char: "S", bg: "#611F69" },
    DINGTALK: { char: "钉", bg: "#0089FF" },
    WECOM: { char: "微", bg: "#0C85F2" },
    MS_TEAMS: { char: "T", bg: "#6264A7" },
    GOOGLE_CHAT: { char: "G", bg: "#00AC47" },
    GENERIC_WEBHOOK: { char: "W", bg: "#475569" },
    NACOS: { char: "N", bg: "#2563EB" },
    SIEM: { char: "O", bg: "#7C3AED" },
    CUSTOM: { char: (name || "自").trim().slice(0, 1).toUpperCase(), bg: "#0F172A" },
  };
  return map[p] || { char: "C", bg: "#334155" };
}

const platformSchema = computed(() => {
  const p = activePlatform.value || "FEISHU";
  const schemas = {
    FEISHU: {
      displayName: "飞书",
      appIdLabel: "App ID",
      appIdPlaceholder: "cli_xxxxxxxxxxxxxxxx",
      secretLabel: "App Secret",
      secretPlaceholder: "填写飞书开放平台应用 App Secret",
      chatLabel: "默认通知群（可选）",
      chatPlaceholder: "飞书群 chat_id，如 oc_xxxxxxxx",
      webhookPlaceholder: "https://open.feishu.cn/open-apis/bot/v2/hook/...",
      docUrl: "https://open.feishu.cn/document/home/index",
    },
    SLACK: {
      displayName: "Slack",
      appIdLabel: "App ID（可选）",
      appIdPlaceholder: "Slack App ID",
      secretLabel: "Bot User OAuth Token",
      secretPlaceholder: "xoxb-...",
      chatLabel: "默认通知频道",
      chatPlaceholder: "#ai-security-approvals",
      webhookPlaceholder: "https://hooks.slack.com/services/...",
      docUrl: "https://api.slack.com/apps",
    },
    DINGTALK: {
      displayName: "钉钉",
      appIdLabel: "Client ID (AppKey)",
      appIdPlaceholder: "dingxxxxxxxx",
      secretLabel: "Client Secret (AppSecret)",
      secretPlaceholder: "填写钉钉开放平台应用 AppSecret",
      chatLabel: "默认通知群（可选）",
      chatPlaceholder: "钉钉群 openConversationId",
      webhookPlaceholder: "https://oapi.dingtalk.com/robot/send?access_token=...",
      docUrl: "https://open.dingtalk.com/document/",
    },
    WECOM: {
      displayName: "企业微信",
      appIdLabel: "CorpID（企业 ID）",
      appIdPlaceholder: "wwxxxxxxxxxxxxxxxx",
      secretLabel: "应用 Secret",
      secretPlaceholder: "填写企微自建应用 Secret",
      chatLabel: "默认通知部门 / 群（可选）",
      chatPlaceholder: "部门 ID 或群聊 ID",
      webhookPlaceholder: "https://qyapi.weixin.qq.com/cgi-bin/webhook/send?key=...",
      docUrl: "https://developer.work.weixin.qq.com/document/",
    },
    MS_TEAMS: {
      displayName: "Microsoft Teams",
      appIdLabel: "App ID",
      appIdPlaceholder: "Azure Bot / Entra App ID",
      secretLabel: "Client Secret",
      secretPlaceholder: "填写应用 Client Secret",
      chatLabel: "默认频道 ID（可选）",
      chatPlaceholder: "Teams Channel ID",
      webhookPlaceholder: "https://prod-xx.westus.logic.azure.com/workflows/...",
      docUrl: "https://learn.microsoft.com/en-us/microsoftteams/platform/",
    },
    GOOGLE_CHAT: {
      displayName: "Google Chat",
      appIdLabel: "Project ID（可选）",
      appIdPlaceholder: "my-gcp-project",
      secretLabel: "Service Account 凭证 / Token",
      secretPlaceholder: "粘贴访问令牌或凭据",
      chatLabel: "默认 Space（可选）",
      chatPlaceholder: "spaces/AAAA...",
      webhookPlaceholder: "https://chat.googleapis.com/v1/spaces/...",
      docUrl: "https://developers.google.com/workspace/chat",
    },
    GENERIC_WEBHOOK: {
      displayName: "Webhook",
      appIdLabel: "",
      appIdPlaceholder: "",
      secretLabel: "",
      secretPlaceholder: "",
      chatLabel: "",
      chatPlaceholder: "",
      webhookPlaceholder: "https://oa.corp.internal/webhook/intellihub",
      docUrl: "",
    },
  };
  return schemas[p] || schemas.FEISHU;
});

async function load() {
  loading.value = true;
  try {
    const r = await api("/api/v1/channel-connectors?includeEcosystem=true");
    imItems.value = r.items || [];
    ecoItems.value = r.ecosystem || [];
  } catch (e) {
    toast(e.message || "加载渠道连接器失败");
  } finally {
    loading.value = false;
  }
}

function toggleMenu(id) {
  openMenuId.value = openMenuId.value === id ? "" : id;
}

function closeMenus() {
  openMenuId.value = "";
}

function resetForm() {
  form.platform = "CUSTOM";
  form.name = "";
  form.description = "";
  form.enabled = true;
  form.authMode = "ENTERPRISE_APP";
  form.appId = "";
  form.appSecret = "";
  form.deliveryMode = "DM_AND_GROUP";
  form.targetChatId = "";
  form.agentId = "";
  form.tenantId = "";
  form.feishuRegion = "CN";
  form.webhookUrl = "";
  form.signingSecret = "";
  form.cardLocale = "AUTO";
  form.h5BaseUrl = "";
  showSecret.value = false;
  showSigningSecret.value = false;
  showAdvanced.value = false;
  testStatus.value = null;
}

function openCreateDrawer() {
  openMenuId.value = "";
  drawerMode.value = "create";
  drawerItem.value = null;
  createKind.value = "CUSTOM";
  resetForm();
  drawerOpen.value = true;
}

function switchCreateKind(kind) {
  createKind.value = kind;
  testStatus.value = null;
  if (kind === "CUSTOM") {
    form.platform = "CUSTOM";
    form.authMode = "ENTERPRISE_APP";
  } else {
    form.platform = "FEISHU";
    form.authMode = "ENTERPRISE_APP";
  }
}

function onTemplatePlatformChange() {
  testStatus.value = null;
  form.authMode = form.platform === "GENERIC_WEBHOOK" ? "WEBHOOK" : "ENTERPRISE_APP";
}

async function installAndOpen(item) {
  try {
    const r = await api(`/api/v1/channel-connectors/${item.id}/install`, { method: "POST" });
    await load();
    const updated = imItems.value.find((x) => x.id === item.id) || r.channel;
    openEditDrawer(updated, true);
  } catch (e) {
    toast(e.message || "安装失败");
  }
}

function openEditDrawer(item, defaultEnable = false) {
  openMenuId.value = "";
  drawerMode.value = "edit";
  drawerItem.value = item;
  resetForm();
  const extra = item.extraConfig || {};
  form.platform = item.platform || "FEISHU";
  form.name = item.name || "";
  form.description = item.description || "";
  form.enabled = defaultEnable ? true : Boolean(item.enabled);
  form.authMode = item.platform === "GENERIC_WEBHOOK" ? "WEBHOOK" : (item.authMode || "ENTERPRISE_APP");
  form.appId = item.appId || "";
  form.deliveryMode = item.deliveryMode || "DM_AND_GROUP";
  form.targetChatId = item.targetChatId || "";
  form.agentId = extra.agentId || "";
  form.tenantId = extra.tenantId || "";
  form.feishuRegion = extra.feishuRegion || "CN";
  form.webhookUrl = item.webhookUrl || "";
  form.cardLocale = item.cardLocale || "AUTO";
  form.h5BaseUrl = item.h5BaseUrl || "";
  // Only show historical green status if a REAL SENT test previously succeeded
  if (item.lastTestedAt && item.lastStatus === "SENT") {
    testStatus.value = { ok: true, text: `上次真实校验通过 · ${item.lastLatencyMs}ms` };
  }
  drawerOpen.value = true;
}

function closeDrawer() {
  drawerOpen.value = false;
  drawerItem.value = null;
  testStatus.value = null;
}

function buildPayload() {
  const plat = activePlatform.value;
  const extraConfig = {};
  if (plat === "WECOM") extraConfig.agentId = form.agentId.trim();
  if (plat === "MS_TEAMS") extraConfig.tenantId = form.tenantId.trim();
  if (plat === "FEISHU") extraConfig.feishuRegion = form.feishuRegion || "CN";

  const payload = {
    platform: plat,
    name: form.name.trim(),
    description: form.description.trim(),
    installed: true,
    enabled: drawerMode.value === "create" ? true : form.enabled,
    authMode: plat === "GENERIC_WEBHOOK" ? "WEBHOOK" : form.authMode,
    appId: form.appId.trim(),
    deliveryMode: form.deliveryMode,
    targetChatId: form.targetChatId.trim(),
    extraConfig,
    webhookUrl: form.webhookUrl.trim(),
    cardLocale: form.cardLocale,
    h5BaseUrl: form.h5BaseUrl.trim(),
  };
  if (drawerMode.value === "edit" && drawerItem.value?.id) {
    payload.id = drawerItem.value.id;
  }
  if (form.appSecret.trim()) payload.appSecret = form.appSecret.trim();
  if (form.signingSecret.trim()) payload.signingSecret = form.signingSecret.trim();
  return payload;
}

async function submitDrawer() {
  if (drawerMode.value === "create" && !form.name.trim()) {
    toast("请填写连接器名称");
    return;
  }
  saving.value = true;
  try {
    if (drawerMode.value === "create") {
      await api("/api/v1/channel-connectors", {
        method: "POST",
        body: buildPayload(),
      });
      toast(`已创建渠道连接器「${form.name.trim()}」`);
    } else {
      await api(`/api/v1/channel-connectors/${drawerItem.value.id}`, {
        method: "PUT",
        body: buildPayload(),
      });
      toast(`已保存「${form.name.trim() || drawerItem.value.name}」配置`);
    }
    await load();
    closeDrawer();
  } catch (e) {
    toast(e.message || "保存失败");
  } finally {
    saving.value = false;
  }
}

async function testConnection() {
  testing.value = true;
  testStatus.value = null;
  try {
    // Always execute a REAL connectivity test (dryRun: false) without mutating saved DB state
    const r = await api("/api/v1/channel-connectors/test-draft", {
      method: "POST",
      body: { ...buildPayload(), dryRun: false },
    });
    if (r.ok) {
      testStatus.value = { ok: true, text: r.message || `已连通 · ${r.log?.latencyMs || 0}ms` };
    } else {
      testStatus.value = { ok: false, text: r.message || "连接失败，请核对凭证与网络" };
    }
  } catch (e) {
    testStatus.value = { ok: false, text: e.message || "连接校验失败" };
  } finally {
    testing.value = false;
  }
}

async function uninstallItem(item) {
  openMenuId.value = "";
  try {
    await api(`/api/v1/channel-connectors/${item.id}/uninstall`, { method: "POST" });
    toast(`已卸载「${item.name}」`);
    await load();
  } catch (e) {
    toast(e.message || "卸载失败");
  }
}

async function deleteCustomItem(item) {
  openMenuId.value = "";
  try {
    await api(`/api/v1/channel-connectors/${item.id}`, { method: "DELETE" });
    toast(`已删除「${item.name}」`);
    await load();
  } catch (e) {
    toast(e.message || "删除失败");
  }
}

async function openLogsModal(item) {
  openMenuId.value = "";
  logsModalItem.value = item;
  logsList.value = [];
  try {
    const r = await api(`/api/v1/channel-connectors/logs?platform=${encodeURIComponent(item.platform)}&limit=20`);
    logsList.value = r.items || [];
  } catch {}
}

onMounted(() => {
  load();
  window.addEventListener("click", closeMenus);
});
onUnmounted(() => {
  window.removeEventListener("click", closeMenus);
});
</script>

<style scoped>
.cc-page {
  max-width: 1180px;
  margin: 0 auto;
  padding: 10px 8px 36px;
}
.cc-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-end;
  gap: 16px;
  flex-wrap: wrap;
  margin-bottom: 22px;
}
.cc-header-actions {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}
.cc-title {
  margin: 0;
  font-size: 22px;
  font-weight: 700;
  color: #0f172a;
  letter-spacing: -0.01em;
}
.cc-sub {
  margin: 6px 0 0;
  font-size: 13px;
  color: #64748b;
}
.cc-search-input {
  width: 240px;
  height: 38px;
  padding: 0 14px;
  border: 1px solid #cbd5e1;
  border-radius: 8px;
  background: #ffffff;
  font-size: 13px;
  color: #0f172a;
  outline: none;
  transition: border-color 0.15s;
}
.cc-search-input:focus {
  border-color: #2563eb;
}
.cc-tabs {
  display: flex;
  gap: 26px;
  border-bottom: 1px solid #e4e9f0;
  margin-bottom: 24px;
}
.cc-tab {
  background: transparent;
  border: none;
  border-bottom: 2px solid transparent;
  padding: 0 0 11px;
  font-size: 13.5px;
  color: #64748b;
  cursor: pointer;
  margin-bottom: -1px;
  transition: color 0.15s, border-color 0.15s;
}
.cc-tab:hover { color: #0f172a; }
.cc-tab.active {
  color: #2563eb;
  font-weight: 600;
  border-bottom-color: #2563eb;
}
.cc-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 20px;
}
@media (max-width: 1024px) {
  .cc-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
@media (max-width: 680px) {
  .cc-grid { grid-template-columns: 1fr; }
}
.cc-card {
  background: #ffffff;
  border: 1px solid #e4e9f0;
  border-radius: 12px;
  padding: 22px 24px 20px;
  display: flex;
  flex-direction: column;
  gap: 14px;
  transition: border-color 0.15s, box-shadow 0.15s;
}
.cc-card:hover {
  border-color: #cbd5e1;
  box-shadow: 0 4px 14px rgba(15, 23, 42, 0.04);
}
.cc-card-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
}
.cc-card-brand {
  display: flex;
  align-items: center;
  gap: 12px;
  min-width: 0;
}
.cc-icon {
  width: 36px;
  height: 36px;
  border-radius: 9px;
  color: #ffffff;
  font-size: 15px;
  font-weight: 700;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.cc-icon-sm {
  width: 34px;
  height: 34px;
  font-size: 14px;
}
.cc-card-name {
  font-size: 15px;
  font-weight: 700;
  color: #0f172a;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.cc-status {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 12px;
  font-weight: 500;
  white-space: nowrap;
}
.cc-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  display: inline-block;
  flex-shrink: 0;
}
.dot-on { background: #10b981; }
.dot-off { background: #94a3b8; }
.dot-err { background: #ef4444; }
.status-on { color: #059669; }
.status-off { color: #64748b; }
.cc-card-desc {
  margin: 0;
  font-size: 13px;
  line-height: 1.55;
  color: #64748b;
  min-height: 40px;
}
.cc-card-foot {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-top: auto;
  padding-top: 2px;
}
.cc-more-wrap { position: relative; }
.cc-more-btn {
  border: none;
  background: transparent;
  color: #94a3b8;
  font-size: 15px;
  font-weight: 700;
  padding: 4px 8px;
  border-radius: 6px;
  cursor: pointer;
}
.cc-more-btn:hover { background: #f1f5f9; color: #475569; }
.cc-dropdown {
  position: absolute;
  left: 0;
  bottom: 34px;
  min-width: 132px;
  background: #ffffff;
  border: 1px solid #e4e9f0;
  border-radius: 10px;
  box-shadow: 0 10px 24px rgba(15, 23, 42, 0.1);
  padding: 5px;
  z-index: 40;
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.cc-dd-item {
  border: none;
  background: transparent;
  text-align: left;
  padding: 8px 10px;
  border-radius: 6px;
  font-size: 12.5px;
  color: #0f172a;
  cursor: pointer;
}
.cc-dd-item:hover { background: #f8fafc; }
.cc-dd-item.danger { color: #dc2626; }
.cc-dd-item.danger:hover { background: #fef2f2; }

.cc-btn {
  height: 32px;
  padding: 0 16px;
  border-radius: 8px;
  font-size: 12.5px;
  font-weight: 500;
  cursor: pointer;
  border: 1px solid transparent;
  transition: background 0.15s, border-color 0.15s;
  white-space: nowrap;
}
.cc-btn-lg {
  height: 38px;
  padding: 0 16px;
  font-size: 13px;
}
.cc-btn:disabled { opacity: 0.6; cursor: not-allowed; }
.cc-btn-outline {
  background: #ffffff;
  border-color: #cbd5e1;
  color: #0f172a;
}
.cc-btn-outline:hover { background: #f8fafc; border-color: #94a3b8; }
.cc-btn-dark { background: #0f172a; color: #ffffff; }
.cc-btn-dark:hover { background: #1e293b; }
.cc-btn-primary { background: #2563eb; color: #ffffff; }
.cc-btn-primary:hover { background: #1d4ed8; }

.cc-empty {
  text-align: center;
  color: #94a3b8;
  font-size: 13px;
  padding: 48px 0;
}

/* Right Slide-Over Drawer */
.cc-scrim {
  position: fixed;
  inset: 0;
  background: rgba(15, 23, 42, 0.34);
  z-index: 500;
  display: flex;
  justify-content: flex-end;
}
.cc-drawer {
  width: 480px;
  max-width: 100vw;
  height: 100vh;
  background: #ffffff;
  border-left: 1px solid #e4e9f0;
  display: flex;
  flex-direction: column;
  box-shadow: -8px 0 32px rgba(15, 23, 42, 0.1);
}
.cc-drawer-head {
  padding: 20px 24px 18px 28px;
  border-bottom: 1px solid #e4e9f0;
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
}
.cc-drawer-brand {
  display: flex;
  align-items: center;
  gap: 12px;
}
.cc-drawer-title {
  font-size: 16.5px;
  font-weight: 700;
  color: #0f172a;
}
.cc-drawer-sub {
  font-size: 12px;
  color: #64748b;
  margin-top: 2px;
}
.cc-drawer-head-right {
  display: flex;
  align-items: center;
  gap: 12px;
}
.cc-switch {
  width: 38px;
  height: 22px;
  border-radius: 999px;
  border: none;
  background: #cbd5e1;
  padding: 2px;
  cursor: pointer;
  display: flex;
  align-items: center;
  transition: background 0.15s;
}
.cc-switch.on {
  background: #2563eb;
  justify-content: flex-end;
}
.cc-switch-knob {
  width: 18px;
  height: 18px;
  border-radius: 50%;
  background: #ffffff;
}
.cc-close {
  width: 28px;
  height: 28px;
  border: none;
  background: transparent;
  border-radius: 6px;
  font-size: 20px;
  line-height: 1;
  color: #64748b;
  cursor: pointer;
}
.cc-close:hover { background: #f1f5f9; color: #0f172a; }

.cc-drawer-body {
  flex: 1;
  overflow-y: auto;
  padding: 24px 28px;
  display: flex;
  flex-direction: column;
  gap: 18px;
}
.cc-two-col {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}
.cc-field {
  display: flex;
  flex-direction: column;
  gap: 7px;
}
.cc-label {
  font-size: 13px;
  font-weight: 500;
  color: #0f172a;
}
.cc-seg {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 4px;
  padding: 4px;
  background: #f1f5f9;
  border-radius: 9px;
}
.cc-seg-btn {
  border: 1px solid transparent;
  background: transparent;
  padding: 7px 10px;
  border-radius: 7px;
  font-size: 12.5px;
  color: #64748b;
  cursor: pointer;
}
.cc-seg-btn.active {
  background: #ffffff;
  color: #0f172a;
  font-weight: 600;
  border-color: #e4e9f0;
  box-shadow: 0 1px 2px rgba(15, 23, 42, 0.05);
}
.cc-input {
  width: 100%;
  height: 40px;
  padding: 0 12px;
  border: 1px solid #cbd5e1;
  border-radius: 8px;
  background: #ffffff;
  font-size: 13px;
  color: #0f172a;
  outline: none;
  box-sizing: border-box;
}
.cc-input:focus { border-color: #2563eb; }
.cc-secret-wrap {
  position: relative;
  display: flex;
  align-items: center;
}
.cc-input-secret { padding-right: 52px; }
.cc-secret-toggle {
  position: absolute;
  right: 8px;
  border: none;
  background: transparent;
  font-size: 12px;
  color: #64748b;
  cursor: pointer;
  padding: 4px 6px;
}
.cc-secret-toggle:hover { color: #0f172a; }
.cc-hint {
  font-size: 11.5px;
  color: #94a3b8;
}
.cc-doc-link {
  font-size: 12px;
  color: #2563eb;
  text-decoration: none;
}
.cc-doc-link:hover { text-decoration: underline; }
.cc-adv-wrap { padding-top: 2px; }
.cc-adv-toggle {
  border: none;
  background: transparent;
  padding: 0;
  font-size: 12px;
  color: #64748b;
  cursor: pointer;
}
.cc-adv-toggle:hover { color: #0f172a; }
.cc-adv-body {
  margin-top: 14px;
  padding-top: 14px;
  border-top: 1px solid #f1f5f9;
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.cc-test-banner {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  padding: 10px 12px;
  border-radius: 8px;
  font-size: 12px;
  line-height: 1.5;
  word-break: break-word;
}
.cc-test-banner .cc-dot { margin-top: 6px; }
.cc-test-banner.ok {
  background: #ecfdf5;
  border: 1px solid #a7f3d0;
  color: #065f46;
}
.cc-test-banner.err {
  background: #fef2f2;
  border: 1px solid #fecaca;
  color: #b91c1c;
}

.cc-drawer-foot {
  padding: 16px 28px;
  border-top: 1px solid #e4e9f0;
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
  background: #ffffff;
}
.cc-foot-left {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}
.cc-foot-hint {
  font-size: 11.5px;
  color: #94a3b8;
  white-space: nowrap;
}
.cc-foot-right {
  display: flex;
  align-items: center;
  gap: 8px;
}

.cc-modal {
  margin: auto;
  width: 560px;
  max-width: 92vw;
  background: #ffffff;
  border-radius: 12px;
  border: 1px solid #e4e9f0;
  box-shadow: 0 20px 50px rgba(15, 23, 42, 0.16);
}
.cc-log-row {
  padding: 11px 0;
  border-bottom: 1px solid #f1f5f9;
}
.cc-log-row:last-child { border-bottom: none; }
</style>
