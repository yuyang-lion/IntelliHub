<template>
  <ConsoleShell>
    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:16px;gap:12px;flex-wrap:wrap">
      <div>
        <h2 style="font-size:20px;margin:0">C05 域名证书、网络策略与 C03 代理出网安全中心（SSRF Guard）</h2>
        <div style="font-size:12px;color:#64748b;margin-top:4px">
          统一管控 C03 零代码代理出网白名单、防 SSRF 纵深阻断策略、TLS 证书到期预警与线上网络策略单
        </div>
      </div>
      <div style="display:flex;gap:8px;flex-wrap:wrap">
        <button v-if="egress.canManage" class="btn btn-outline" style="color:#6d28d9;border-color:#ddd6fe" @click="syncFromC05">
          ⟳ 从 C05 域名/策略一键同步白名单
        </button>
        <button v-if="egress.canManage" class="btn btn-primary" @click="openRuleModal(null)">+ 新增出网白名单规则</button>
        <button class="btn btn-secondary" @click="showNet = true">+ 提交线上网络策略单</button>
      </div>
    </div>

    <!-- ===================== 模块 1：全局出网安全模式与红线 KPI ===================== -->
    <div class="card" style="margin-bottom:16px;border:1.5px solid #bfdbfe">
      <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:12px;flex-wrap:wrap;margin-bottom:12px">
        <div>
          <strong style="font-size:15px">🛡 C03 代理全局出网安全模式（OutboundUrlGuard · 覆盖配置保存 / OpenAPI 拉取 / 试调 / 运行时代理）</strong>
          <div style="font-size:12px;color:#b91c1c;margin-top:4px">
            L0 绝对红线永久拦截：云元数据 <code>169.254.169.254</code> · <code>100.100.100.200</code> · <code>metadata.google.internal</code> · <code>0.0.0.0</code> · HTTP 3xx 重定向绕过（白名单亦不可覆盖）
          </div>
        </div>
        <span class="badge badge-green">● 实时生效 · Redirect.NEVER</span>
      </div>

      <div style="display:grid;grid-template-columns:1fr 1fr;gap:12px;margin-bottom:14px">
        <div
          @click="egress.canManage && switchMode('BLOCK_PRIVATE_ALLOW_WHITELIST')"
          style="padding:12px 14px;border-radius:10px;transition:all .15s"
          :style="{
            cursor: egress.canManage ? 'pointer' : 'default',
            border: egress.mode === 'BLOCK_PRIVATE_ALLOW_WHITELIST' ? '2px solid #2563eb' : '1px solid #cbd5e1',
            background: egress.mode === 'BLOCK_PRIVATE_ALLOW_WHITELIST' ? '#eff6ff' : '#f8fafc'
          }"
        >
          <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap">
            <strong :style="{ color: egress.mode === 'BLOCK_PRIVATE_ALLOW_WHITELIST' ? '#1d4ed8' : '#334155', fontSize: '13.5px' }">
              {{ egress.mode === 'BLOCK_PRIVATE_ALLOW_WHITELIST' ? '●' : '○' }} 模式 A · 标准安全模式（推荐）
            </strong>
            <span class="badge badge-blue" style="font-size:10.5px">BLOCK_PRIVATE_ALLOW_WHITELIST</span>
          </div>
          <div style="font-size:12px;color:#475569;margin-top:6px;line-height:1.5">
            默认阻断回环（127.0.0.1/::1）、云元数据及 RFC1918 私网段；合法公网默认可达，企业内网须命中下方 C05 白名单或环境变量 CIDR 放行。
          </div>
        </div>

        <div
          @click="egress.canManage && switchMode('STRICT_WHITELIST_ONLY')"
          style="padding:12px 14px;border-radius:10px;transition:all .15s"
          :style="{
            cursor: egress.canManage ? 'pointer' : 'default',
            border: egress.mode === 'STRICT_WHITELIST_ONLY' ? '2px solid #6d28d9' : '1px solid #cbd5e1',
            background: egress.mode === 'STRICT_WHITELIST_ONLY' ? '#f5f3ff' : '#f8fafc'
          }"
        >
          <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap">
            <strong :style="{ color: egress.mode === 'STRICT_WHITELIST_ONLY' ? '#6d28d9' : '#334155', fontSize: '13.5px' }">
              {{ egress.mode === 'STRICT_WHITELIST_ONLY' ? '●' : '○' }} 模式 B · 严格零信任白名单模式
            </strong>
            <span class="badge badge-violet" style="font-size:10.5px">STRICT_WHITELIST_ONLY</span>
          </div>
          <div style="font-size:12px;color:#475569;margin-top:6px;line-height:1.5">
            无论公网还是内网，C03 所有代理请求与 OpenAPI 远程拉取一律只允许命中下方已启用白名单的目标域名/CIDR 与端口，未登记直接 403 拦截。
          </div>
        </div>
      </div>

      <div style="display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:12px">
        <div style="background:#fef2f2;border:1px solid #fecaca;border-radius:9px;padding:10px 12px">
          <div style="font-size:11.5px;color:#64748b">累计 SSRF 安全拦截</div>
          <div style="font-size:18px;font-weight:800;color:#dc2626;margin-top:2px">{{ egress.blockedCount }} 次</div>
          <div style="font-size:11px;color:#64748b;margin-top:2px">100% 落库 C06 高危安全审计</div>
        </div>
        <div style="background:#f8fafc;border:1px solid #e2e8f0;border-radius:9px;padding:10px 12px">
          <div style="font-size:11.5px;color:#64748b">已启用 C05 白名单规则</div>
          <div style="font-size:18px;font-weight:800;color:#1677ff;margin-top:2px">{{ egress.enabledRuleCount }} / {{ egress.totalRuleCount }} 条</div>
          <div style="font-size:11px;color:#64748b;margin-top:2px">修改/启停对 C03 实时生效</div>
        </div>
        <div style="background:#ecfdf5;border:1px solid #a7f3d0;border-radius:9px;padding:10px 12px">
          <div style="font-size:11.5px;color:#64748b">HTTP 3xx 重定向策略</div>
          <div style="font-size:16px;font-weight:800;color:#047857;margin-top:4px">禁止自动跟随</div>
          <div style="font-size:11px;color:#64748b;margin-top:2px">Redirect.NEVER · 杜绝跨源泄密</div>
        </div>
        <div style="background:#f5f3ff;border:1px solid #ddd6fe;border-radius:9px;padding:10px 12px">
          <div style="font-size:11.5px;color:#64748b">响应体与超时硬限制</div>
          <div style="font-size:16px;font-weight:800;color:#6d28d9;margin-top:4px">≤ {{ Math.round((egress.envBaseline?.maxProxyBytes || 2097152) / 1048576) }}MB / 20s</div>
          <div style="font-size:11px;color:#64748b;margin-top:2px">OpenAPI 上限 {{ Math.round((egress.envBaseline?.maxOpenApiBytes || 5242880) / 1048576) }}MB · 防 OOM</div>
        </div>
      </div>
    </div>

    <!-- ===================== 模块 2：C05 代理出网目标白名单表 ===================== -->
    <div class="card" style="margin-bottom:16px">
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;gap:10px;flex-wrap:wrap">
        <strong style="font-size:15px">C05 代理出网目标白名单（<code>net_egress_rule</code>）</strong>
        <span class="badge" style="background:#f8fafc;color:#475569;border:1px solid #e2e8f0;font-size:11px">
          环境变量放行：{{ envWhitelistLabel }} · 回环调试：{{ egress.envBaseline?.allowLoopback ? 'ON' : 'OFF (安全)' }}
        </span>
      </div>
      <div style="overflow-x:auto">
        <table class="data-table">
          <thead>
            <tr>
              <th>规则编码与名称</th>
              <th>匹配类型</th>
              <th>目标域名 / CIDR</th>
              <th>允许协议与端口</th>
              <th>归属应用 / 来源</th>
              <th>状态</th>
              <th v-if="egress.canManage">操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="r in egress.rules" :key="r.id">
              <td>
                <code>{{ r.id }}</code> · <strong>{{ r.ruleName }}</strong>
                <div v-if="r.remark" style="font-size:11px;color:#64748b;margin-top:2px">{{ r.remark }}</div>
              </td>
              <td>
                <span class="badge" :class="r.matchType === 'WILDCARD_HOST' ? 'badge-blue' : r.matchType === 'CIDR' ? 'badge-violet' : 'badge-gray'">
                  {{ r.matchType }}
                </span>
              </td>
              <td><code>{{ r.targetPattern }}</code></td>
              <td><code>{{ r.protocol }} : {{ r.allowedPorts }}</code></td>
              <td style="font-size:12px">
                <div>{{ r.scopeApp || '—' }}</div>
                <span class="badge badge-gray" style="font-size:10px;margin-top:2px">{{ r.sourceRef || 'MANUAL' }}</span>
              </td>
              <td>
                <span class="badge" :class="r.status === 'ENABLED' ? 'badge-green' : 'badge-amber'">
                  {{ r.status === 'ENABLED' ? '● ENABLED' : '⏸ DISABLED' }}
                </span>
              </td>
              <td v-if="egress.canManage" style="white-space:nowrap">
                <button class="btn-link" @click="openRuleModal(r)">编辑</button>
                <button class="btn-link" style="margin-left:8px" @click="toggleRule(r)">{{ r.status === 'ENABLED' ? '停用' : '启用' }}</button>
                <button class="btn-link danger" style="margin-left:8px" @click="deleteRule(r)">删除</button>
              </td>
            </tr>
            <tr v-if="!egress.rules.length">
              <td :colspan="egress.canManage ? 7 : 6" style="text-align:center;color:#94a3b8;padding:22px">
                暂无出网白名单规则，请点击右上角「+ 新增出网白名单规则」或「一键同步白名单」
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>

    <!-- ===================== 模块 3：URL 出网安全实时预检测试器 ===================== -->
    <div class="card" style="margin-bottom:18px;border:1.5px solid #ddd6fe;background:#faf8ff">
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;flex-wrap:wrap;gap:8px">
        <strong style="font-size:14.5px;color:#5b21b6">⚡ URL 出网安全实时预检测试器（<code>POST /api/v1/console/network/egress/check</code>）</strong>
        <button class="btn-link" style="color:#6d28d9;font-size:12px" @click="router.push('/console/c06')">前往 C06 查看安全拦截审计 →</button>
      </div>
      <div style="display:flex;gap:8px;flex-wrap:wrap">
        <input v-model="checkUrl" class="form-input" style="flex:1;min-width:260px;font-family:monospace;font-size:12.5px" placeholder="输入待校验的目标 URL，如 http://127.0.0.1:8080/api/v1/auth/users" />
        <button class="btn btn-primary" @click="runPrecheck(false)">⚡ 执行实时预检</button>
      </div>
      <div style="display:flex;gap:6px;flex-wrap:wrap;margin-top:8px;align-items:center;font-size:11.5px">
        <span style="color:#64748b">快捷样例：</span>
        <button type="button" class="pill" @click="quickCheck('http://127.0.0.1:8080/api/v1/auth/users')">127.0.0.1 回环</button>
        <button type="button" class="pill" @click="quickCheck('http://169.254.169.254/latest/meta-data/')">169.254 云元数据</button>
        <button type="button" class="pill" @click="quickCheck('http://10.248.52.88:8443/api/health')">未加白私网 10.248.52.88</button>
        <button type="button" class="pill" @click="quickCheck('https://10.248.51.129:8443/api/v1/orders')">已加白网段 10.248.51.129</button>
        <button type="button" class="pill" @click="quickCheck('https://api.github.com/repos')">公网 api.github.com</button>
      </div>
      <div v-if="checkResult" style="margin-top:10px;padding:10px 12px;border-radius:8px;font-size:12.5px"
        :style="checkResult.allowed
          ? { background: '#ecfdf5', border: '1px solid #86efac', color: '#166534' }
          : { background: '#fef2f2', border: '1px solid #fca5a5', color: '#991b1b' }"
      >
        <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap">
          <strong>
            {{ checkResult.allowed ? '✓ 预检放行' : '⛔ SSRF_EGRESS_BLOCKED (HTTP 403)' }}
            · {{ checkResult.allowed ? checkResult.code : checkResult.blockCategory }}
          </strong>
          <span style="font-size:11.5px">DNS 解析：<code>{{ (checkResult.resolvedIps || []).join(', ') || '未解析' }}</code></span>
        </div>
        <div style="margin-top:4px">{{ checkResult.message }}</div>
      </div>
    </div>

    <!-- ===================== 模块 4：原有域名证书与线上网络策略单 ===================== -->
    <div style="display:grid;grid-template-columns:1fr 1fr;gap:16px;margin-bottom:18px">
      <div v-for="d in domains" :key="d.id" class="card">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px">
          <strong>{{ d.domain }}</strong>
          <span class="badge" :class="d.daysLeft <= 30 ? 'badge-amber' : 'badge-green'">
            {{ d.daysLeft <= 30 ? `⚠ ${d.daysLeft} 天后到期` : `有效 · 剩 ${d.daysLeft} 天` }}
          </span>
        </div>
        <div style="font-size:12px;color:#6b7280;margin-bottom:4px">绑定应用：{{ d.appCode }} · {{ d.appName }} &nbsp;|&nbsp; 后端 IP：{{ d.ip }}</div>
        <div style="font-size:12px;color:#4b5563">证书类型：{{ d.certType }} ({{ d.algo }} · 至 {{ d.expireAt }})</div>
      </div>
    </div>

    <div class="card">
      <h3 style="font-size:15px;margin-bottom:12px">线上网络策略申请单（替代原线下 Excel 邮件流程）</h3>
      <table class="data-table">
        <thead><tr><th>策略单号</th><th>所属机构</th><th>网络流向与平面</th><th>协议端口</th><th>状态</th><th>提交日期</th></tr></thead>
        <tbody>
          <tr v-for="n in policies" :key="n.policyNo">
            <td><code>{{ n.policyNo }}</code></td><td>{{ n.orgName }}</td><td>{{ n.route }}</td><td><code>{{ n.port }}</code></td>
            <td><span class="badge" :class="n.status === 'APPROVED' ? 'badge-green' : 'badge-amber'">{{ n.status }}</span></td>
            <td>{{ n.createdAt }}</td>
          </tr>
        </tbody>
      </table>
    </div>

    <!-- 新增/编辑白名单规则弹窗 -->
    <div v-if="showRuleModal" class="backdrop" @click.self="showRuleModal = false">
      <div class="modal" style="max-width:540px">
        <h3 style="margin-bottom:12px">{{ ruleForm.id ? '编辑代理出网白名单规则' : '新增代理出网白名单规则' }}</h3>
        <div class="form-group"><label class="form-label">* 规则名称</label><input v-model="ruleForm.ruleName" class="form-input" placeholder="如：CRM 客户中心内网域名" /></div>
        <div style="display:grid;grid-template-columns:1fr 1.4fr;gap:10px">
          <div class="form-group">
            <label class="form-label">* 匹配类型</label>
            <select v-model="ruleForm.matchType" class="form-select">
              <option value="EXACT_HOST">精确域名 (EXACT_HOST)</option>
              <option value="WILDCARD_HOST">泛域名 (WILDCARD_HOST)</option>
              <option value="CIDR">IP / CIDR 网段 (CIDR)</option>
            </select>
          </div>
          <div class="form-group">
            <label class="form-label">* 目标域名或 CIDR</label>
            <input v-model="ruleForm.targetPattern" class="form-input" style="font-family:monospace" placeholder="如 *.corp.internal 或 10.248.51.0/24" />
          </div>
        </div>
        <div style="display:grid;grid-template-columns:1fr 1fr 1fr;gap:10px">
          <div class="form-group">
            <label class="form-label">* 允许协议</label>
            <select v-model="ruleForm.protocol" class="form-select">
              <option value="HTTPS_ONLY">仅 HTTPS</option>
              <option value="HTTP_AND_HTTPS">HTTP + HTTPS</option>
            </select>
          </div>
          <div class="form-group">
            <label class="form-label">* 允许端口</label>
            <input v-model="ruleForm.allowedPorts" class="form-input" style="font-family:monospace" placeholder="443,8443" />
          </div>
          <div class="form-group">
            <label class="form-label">状态</label>
            <select v-model="ruleForm.status" class="form-select">
              <option value="ENABLED">启用 (ENABLED)</option>
              <option value="DISABLED">停用 (DISABLED)</option>
            </select>
          </div>
        </div>
        <div class="form-group"><label class="form-label">归属应用 / 业务范围</label><input v-model="ruleForm.scopeApp" class="form-input" placeholder="如：00601001 能力交付中心" /></div>
        <div class="form-group"><label class="form-label">备注说明</label><input v-model="ruleForm.remark" class="form-input" placeholder="简述放行用途与安全边界" /></div>
        <div style="font-size:11.5px;color:#b91c1c;margin-bottom:12px">
          ⚠ 禁止将云元数据（169.254.169.254 / 100.100.100.200）、0.0.0.0/0 或本机回环地址加入白名单。
        </div>
        <div style="display:flex;justify-content:flex-end;gap:10px">
          <button class="btn btn-secondary" @click="showRuleModal = false">取消</button>
          <button class="btn btn-primary" @click="saveRule">保存规则</button>
        </div>
      </div>
    </div>

    <!-- 提交线上网络策略单弹窗 -->
    <div v-if="showNet" class="backdrop" @click.self="showNet = false">
      <div class="modal">
        <h3 style="margin-bottom:14px">提交线上网络策略申请单</h3>
        <div class="form-group"><label class="form-label">* 目的服务器 IP</label><input v-model="form.targetIp" class="form-input" /></div>
        <div class="form-group"><label class="form-label">* 端口 (HTTPS)</label><input v-model="form.port" class="form-input" /></div>
        <div class="form-group"><label class="form-label">* 网络平面</label><select v-model="form.plane" class="form-select"><option>内网</option><option>IP承载网</option></select></div>
        <div style="display:flex;justify-content:flex-end;gap:10px">
          <button class="btn btn-secondary" @click="showNet = false">取消</button>
          <button class="btn btn-primary" @click="submitPolicy">提交申请</button>
        </div>
      </div>
    </div>
  </ConsoleShell>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from "vue";
import { useRouter } from "vue-router";
import ConsoleShell from "../components/ConsoleShell.vue";
import { api, toast } from "../api.js";

const router = useRouter();
const domains = ref([]);
const policies = ref([]);
const showNet = ref(false);
const form = reactive({ targetIp: "10.248.55.102", port: "8443", plane: "内网" });

const egress = reactive({
  mode: "BLOCK_PRIVATE_ALLOW_WHITELIST",
  rules: [],
  enabledRuleCount: 0,
  totalRuleCount: 0,
  blockedCount: 0,
  envBaseline: {},
  canManage: false,
});

const showRuleModal = ref(false);
const ruleForm = reactive({
  id: "", ruleName: "", matchType: "EXACT_HOST", targetPattern: "",
  protocol: "HTTPS_ONLY", allowedPorts: "443,8443", scopeApp: "", status: "ENABLED", remark: ""
});

const checkUrl = ref("http://169.254.169.254/latest/meta-data/");
const checkResult = ref(null);

const envWhitelistLabel = computed(() => {
  const hosts = egress.envBaseline?.allowedHosts || [];
  const cidrs = egress.envBaseline?.allowedCidrs || [];
  const all = [...hosts, ...cidrs];
  return all.length ? all.join(", ") : "未配置";
});

async function load() {
  const [netRes, egRes] = await Promise.all([
    api("/api/v1/console/network"),
    api("/api/v1/console/network/egress"),
  ]);
  domains.value = netRes.domains || [];
  policies.value = netRes.netPolicies || [];
  egress.mode = egRes.mode || "BLOCK_PRIVATE_ALLOW_WHITELIST";
  egress.rules = egRes.rules || [];
  egress.enabledRuleCount = egRes.enabledRuleCount || 0;
  egress.totalRuleCount = egRes.totalRuleCount || 0;
  egress.blockedCount = egRes.blockedCount || 0;
  egress.envBaseline = egRes.envBaseline || {};
  egress.canManage = Boolean(egRes.canManage);
}

async function switchMode(nextMode) {
  if (egress.mode === nextMode) return;
  try {
    const r = await api("/api/v1/console/network/egress/mode", { method: "PUT", body: { mode: nextMode } });
    toast("✓ " + r.message);
    await load();
    if (checkResult.value) await runPrecheck(false);
  } catch (e) { toast(e.message); }
}

function openRuleModal(r) {
  if (r) {
    ruleForm.id = r.id;
    ruleForm.ruleName = r.ruleName || "";
    ruleForm.matchType = r.matchType || "EXACT_HOST";
    ruleForm.targetPattern = r.targetPattern || "";
    ruleForm.protocol = r.protocol || "HTTPS_ONLY";
    ruleForm.allowedPorts = r.allowedPorts || "443,8443";
    ruleForm.scopeApp = r.scopeApp || "";
    ruleForm.status = r.status || "ENABLED";
    ruleForm.remark = r.remark || "";
  } else {
    ruleForm.id = "";
    ruleForm.ruleName = "";
    ruleForm.matchType = "EXACT_HOST";
    ruleForm.targetPattern = "";
    ruleForm.protocol = "HTTPS_ONLY";
    ruleForm.allowedPorts = "443,8443";
    ruleForm.scopeApp = "";
    ruleForm.status = "ENABLED";
    ruleForm.remark = "";
  }
  showRuleModal.value = true;
}

async function saveRule() {
  if (!ruleForm.ruleName.trim() || !ruleForm.targetPattern.trim()) {
    toast("请填写规则名称与目标域名/CIDR");
    return;
  }
  try {
    const r = ruleForm.id
      ? await api(`/api/v1/console/network/egress/rules/${ruleForm.id}`, { method: "PUT", body: { ...ruleForm } })
      : await api("/api/v1/console/network/egress/rules", { method: "POST", body: { ...ruleForm } });
    showRuleModal.value = false;
    toast("✓ " + r.message);
    await load();
  } catch (e) { toast(e.message); }
}

async function toggleRule(r) {
  const next = r.status === "ENABLED" ? "DISABLED" : "ENABLED";
  try {
    const res = await api(`/api/v1/console/network/egress/rules/${r.id}`, { method: "PUT", body: { status: next } });
    toast("✓ " + res.message);
    await load();
    if (checkResult.value) await runPrecheck(false);
  } catch (e) { toast(e.message); }
}

async function deleteRule(r) {
  try {
    const res = await api(`/api/v1/console/network/egress/rules/${r.id}`, { method: "DELETE" });
    toast("✓ " + res.message);
    await load();
  } catch (e) { toast(e.message); }
}

async function syncFromC05() {
  try {
    const res = await api("/api/v1/console/network/egress/sync-from-c05", { method: "POST" });
    toast("✓ " + res.message);
    await load();
  } catch (e) { toast(e.message); }
}

async function runPrecheck(recordAudit = false) {
  if (!checkUrl.value.trim()) { toast("请输入待校验 URL"); return; }
  try {
    checkResult.value = await api("/api/v1/console/network/egress/check", {
      method: "POST",
      body: { url: checkUrl.value.trim(), recordAudit },
    });
  } catch (e) { toast(e.message); }
}

async function quickCheck(url) {
  checkUrl.value = url;
  await runPrecheck(false);
}

async function submitPolicy() {
  const r = await api("/api/v1/console/net-policies", { method: "POST", body: form });
  showNet.value = false;
  toast(r.message);
  await load();
}

onMounted(load);
</script>
