<template>
  <div class="container">
    <!-- Hero Banner for Normal Employees -->
    <div class="card" style="background:linear-gradient(135deg,#eff6ff,#f5f3ff);border:1px solid #bfdbfe;margin-bottom:20px;display:flex;justify-content:space-between;align-items:center;gap:16px;flex-wrap:wrap">
      <div>
        <div style="display:flex;align-items:center;gap:10px;flex-wrap:wrap">
          <h1 style="font-size:21px;font-weight:800;margin:0;color:#0f172a">🎁 我的 vMCP 能力包（1 条配置，全套免维护）</h1>
          <span class="badge badge-blue">已按你的岗位自动分配 {{ bundles.length }} 个能力包</span>
        </div>
        <p style="font-size:13px;color:#334155;margin:8px 0 0;line-height:1.6">
          不用再挨个去广场复制十段 JSON！选择一个为你开通的 vMCP 能力包，粘贴 <strong>1 条配置</strong> 到 WorkBuddy / Cursor 即可立刻开用，公司后续升级包内工具会自动热更新生效。
        </p>
      </div>
      <button class="btn btn-primary" @click="router.push('/portal/playground')">去 AI 实验场直接体验 →</button>
    </div>

    <div v-if="!bundles.length" class="card" style="text-align:center;padding:48px 20px;color:#64748b">
      <div style="font-size:32px;margin-bottom:10px">🎁</div>
      <div style="font-size:15px;font-weight:600;color:#0f172a">暂未分配到已发布的 vMCP 能力包</div>
      <p style="font-size:13px;margin:8px 0 16px">你可以前往「MCP 广场」按需单独申请服务，或联系管理员为你所在岗位发布聚合能力包。</p>
      <button class="btn btn-outline" @click="router.push('/portal/mcp')">前往 MCP 广场 →</button>
    </div>

    <div v-else style="display:grid;grid-template-columns:360px minmax(0,1fr);gap:20px;align-items:start">
      <!-- Left: Assigned Bundles List + Friendly FAQ -->
      <div style="display:flex;flex-direction:column;gap:12px">
        <div style="font-size:13px;font-weight:700;color:#334155">已为你自动开通的岗位包（{{ bundles.length }}）</div>
        <div v-for="b in bundles" :key="b.bundleCode"
             class="card"
             style="cursor:pointer;padding:16px 18px;transition:all 0.15s ease"
             :style="{ borderColor: active?.bundleCode === b.bundleCode ? '#1677ff' : '#e2e8f0', borderWidth: active?.bundleCode === b.bundleCode ? '2px' : '1px' }"
             @click="selectBundle(b)">
          <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;margin-bottom:6px">
            <strong style="font-size:15px;color:#0f172a">{{ b.name }}</strong>
            <span class="badge badge-green">已开通</span>
          </div>
          <p style="font-size:12px;color:#64748b;margin:0 0 10px;line-height:1.5">{{ b.description }}</p>
          <div style="display:flex;flex-wrap:wrap;gap:6px">
            <span class="badge badge-blue">{{ b.sourceCount }} 个系统能力</span>
            <span v-if="b.exposureMode === 'DYNAMIC_SEARCH'" class="badge badge-violet">⚡ 智能省流（仅占 2 工具位）</span>
            <span v-else class="badge badge-gray">{{ b.selectedToolCount }} 个精选工具</span>
          </div>
        </div>

        <div class="card" style="background:#fffbeb;border-color:#fde68a;padding:14px 16px">
          <div style="font-size:12.5px;font-weight:700;color:#92400e;margin-bottom:4px">💡 为什么客户端不再报「超过 80 个工具」了？</div>
          <div style="font-size:12px;color:#78350f;line-height:1.6">
            管理员已按岗位裁剪掉冗余和高危命令，并可开启「动态工具发现」——客户端只占 2 个极简元工具位，AI 干活时按需自动拉出对应能力，回复更快更准、Token 更省。
          </div>
        </div>
      </div>

      <!-- Right: 1-Click Client Setup Panel -->
      <div v-if="active" class="card" style="display:flex;flex-direction:column;gap:16px;padding:22px 24px">
        <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:12px;flex-wrap:wrap">
          <div>
            <h2 style="font-size:18px;font-weight:700;margin:0 0 4px">{{ active.name }} · 30 秒极速接入</h2>
            <div style="font-size:12px;color:#64748b">
              版本 <code>{{ active.version }}</code> · 统一聚合地址自动热更新 · 已自动绑定你的个人凭证（PAT）
            </div>
          </div>
          <span class="badge" :class="active.exposureMode === 'DYNAMIC_SEARCH' ? 'badge-violet' : 'badge-blue'">
            {{ active.exposureMode === 'DYNAMIC_SEARCH' ? '⚡ 动态工具发现 · 仅占 2 工具位' : `标准直接暴露 · ${active.selectedToolCount} 工具` }}
          </span>
        </div>

        <!-- Plain-language capabilities -->
        <div style="padding:14px 16px;border-radius:10px;background:#f8fafc;border:1px solid #e2e8f0">
          <div style="font-size:12.5px;font-weight:700;color:#334155;margin-bottom:10px">接入后，你的 AI 助手立刻会做这些事：</div>
          <div style="display:grid;grid-template-columns:repeat(auto-fill,minmax(190px,1fr));gap:10px">
            <div v-for="c in active.capabilityCards || []" :key="c.mcpCode"
                 style="padding:10px 12px;border-radius:8px;background:#fff;border:1px solid #e2e8f0">
              <div style="font-size:12.5px;font-weight:700;color:#0f172a">
                {{ c.sourceType === 'CLI_WRAPPER' ? '🖥️' : (c.sourceType === 'API_WRAPPER' ? '🔌' : '⚡') }} {{ c.name }}
              </div>
              <div style="font-size:11px;color:#64748b;margin-top:3px">精选 {{ c.toolCount }} 个工具 · {{ c.sampleDesc }}</div>
            </div>
            <div v-for="sk in active.linkedSkills || []" :key="sk.skillCode"
                 style="padding:10px 12px;border-radius:8px;background:#faf5ff;border:1px solid #e9d5ff">
              <div style="font-size:12.5px;font-weight:700;color:#6b21a8">🧩 {{ sk.nameCn }}</div>
              <div style="font-size:11px;color:#7c3aed;margin-top:3px">随包配套 Skill · <code>{{ sk.slug }}</code></div>
            </div>
          </div>
        </div>

        <!-- Step 1: Pick Target Client (Synced with C10) -->
        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px">
          <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap">
            <span style="font-size:12.5px;font-weight:700;color:#334155">第 1 步 · 选择你用的客户端：</span>
            <button v-for="cli in clientList" :key="cli.clientCode"
                    class="btn btn-sm"
                    :class="selectedClientCode === cli.clientCode ? 'btn-primary' : 'btn-outline'"
                    @click="selectedClientCode = cli.clientCode">
              {{ cli.name || cli.clientCode }}{{ selectedClientCode === cli.clientCode ? ' ✓' : '' }}
            </button>
          </div>
          <div style="display:flex;gap:10px;align-items:center">
            <button class="btn-link" @click="revealSecret = !revealSecret">
              {{ revealSecret ? '🙈 隐藏密钥' : '👁 显示明文密钥' }}
            </button>
            <button class="btn-link" @click="copyJson">📋 复制 JSON</button>
          </div>
        </div>

        <!-- 1-URL Config JSON -->
        <pre style="margin:0;padding:16px 18px;border-radius:10px;background:#0f172a;color:#e2e8f0;font-size:12.5px;line-height:1.65;overflow-x:auto">{{ displayConfigJson }}</pre>

        <!-- Action Bar -->
        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px">
          <div style="display:flex;gap:10px;flex-wrap:wrap">
            <button class="btn btn-primary" @click="copyJson">📋 复制这 1 条配置到 {{ selectedClientName }}</button>
            <button v-if="(active.linkedSkills || []).length" class="btn btn-outline" style="color:#6d28d9;border-color:#ddd6fe;background:#f5f3ff" @click="syncLinkedSkills">
              🧩 一键同步安装配套 {{ active.linkedSkills.length }} 个 Skill
            </button>
          </div>
          <span style="font-size:12px;color:#059669;font-weight:500">✓ 一次配置，后续包内工具升级自动热更新，无需重配</span>
        </div>

        <!-- Collapsible Detail Tool List -->
        <details style="margin-top:4px;border-top:1px solid #f1f5f9;padding-top:12px">
          <summary style="cursor:pointer;font-size:12.5px;font-weight:600;color:#475569">
            查看本能力包包含的 {{ (active.tools || []).length }} 个精选工具清单
          </summary>
          <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px;margin-top:10px">
            <div v-for="t in active.tools || []" :key="t.id"
                 style="padding:8px 10px;border-radius:8px;background:#f8fafc;border:1px solid #e2e8f0;font-size:12px">
              <div style="display:flex;justify-content:space-between;align-items:center;gap:6px">
                <code>{{ t.exposedToolName }}</code>
                <span class="badge" :class="t.riskLevel === 'HIGH_RISK' ? 'badge-red' : (t.riskLevel === 'WRITE' ? 'badge-blue' : 'badge-green')">
                  {{ t.riskLevel === 'HIGH_RISK' ? '高危·HITL' : (t.riskLevel === 'WRITE' ? '写操作' : '只读') }}
                </span>
              </div>
              <div style="font-size:11px;color:#64748b;margin-top:3px">{{ t.toolDescription }}</div>
            </div>
          </div>
        </details>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from "vue";
import { useRouter } from "vue-router";
import { api, toast } from "../api.js";

const router = useRouter();
const bundles = ref([]);
const active = ref(null);
const revealSecret = ref(false);
const clientList = ref([
  { clientCode: "workbuddy", name: "WorkBuddy" },
  { clientCode: "cursor", name: "Cursor" },
  { clientCode: "claude-code", name: "Claude Code" },
  { clientCode: "antigravity", name: "Antigravity" },
]);
const selectedClientCode = ref("workbuddy");

const selectedClientName = computed(() => {
  const c = clientList.value.find((x) => x.clientCode === selectedClientCode.value);
  return c ? (c.name || c.clientCode) : "WorkBuddy";
});

const displayConfigJson = computed(() => {
  if (!active.value) return "";
  return revealSecret.value ? active.value.configJson : active.value.configJsonMasked;
});

function selectBundle(b) {
  active.value = b;
}

function copyJson() {
  if (!active.value) return;
  navigator.clipboard?.writeText(active.value.configJson);
  toast(`✓ 已复制「${active.value.name}」的 1 条聚合配置（含你的个人 PAT），直接粘贴至 ${selectedClientName.value} 即可`);
}

async function syncLinkedSkills() {
  if (!active.value?.linkedSkills?.length) return;
  let ok = 0;
  for (const sk of active.value.linkedSkills) {
    try {
      await api(`/api/v1/skills/${sk.skillCode}/install`, {
        method: "POST",
        body: { agent: selectedClientName.value, scope: "GLOBAL", mode: "CLI" },
      });
      ok++;
    } catch {}
  }
  toast(`✓ 已同步登记安装 ${ok} 个配套 Skill 至 ${selectedClientName.value}`);
}

async function load() {
  const [res, clientsRes] = await Promise.all([
    api("/api/v1/portal/bundles"),
    api("/api/v1/clients?capability=MCP").catch(() => null),
  ]);
  bundles.value = res?.items || [];
  if (bundles.value.length) active.value = bundles.value[0];
  if (Array.isArray(clientsRes?.items) && clientsRes.items.length) {
    const enabled = clientsRes.items.filter((c) => c.enabled !== false);
    if (enabled.length) {
      clientList.value = enabled;
      const wb = enabled.find((c) => c.clientCode === "workbuddy");
      selectedClientCode.value = wb ? wb.clientCode : enabled[0].clientCode;
    }
  }
}

onMounted(load);
</script>
