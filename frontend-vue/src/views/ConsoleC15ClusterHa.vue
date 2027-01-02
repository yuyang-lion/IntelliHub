<template>
  <ConsoleShell>
    <div class="ha-page">
      <!-- Clean Header -->
      <div class="ha-header">
        <div>
          <h2 class="ha-title">集群高可用与运行态</h2>
          <p class="ha-sub">实时观测多副本健康状态、分布式协同总线与 K8s 探针就绪情况，支持一键生成生产级 Helm / Compose HA 部署清单。</p>
        </div>
        <div class="ha-header-actions">
          <span class="ha-mode-pill" :class="isRedisMode ? 'redis' : 'memory'">
            <span class="ha-dot" :class="isRedisMode ? 'dot-green' : 'dot-blue'"></span>
            {{ isRedisMode ? 'Redis 多副本协同 (REDIS_CLUSTER)' : '单机零配置内存态 (STANDALONE_MEMORY)' }}
          </span>
          <button type="button" class="btn btn-outline btn-sm" :disabled="loading" @click="loadOverview">
            {{ loading ? '刷新中...' : '刷新状态' }}
          </button>
        </div>
      </div>

      <!-- Clean 2-Tab Navigation (Matches v5.0 Prototype Screen 1 & Screen 2) -->
      <div class="ha-tabs" role="tablist">
        <button
          type="button"
          role="tab"
          class="ha-tab"
          :class="{ active: activeTab === 'TOPOLOGY' }"
          @click="activeTab = 'TOPOLOGY'"
        >
          集群拓扑与运行态
        </button>
        <button
          type="button"
          role="tab"
          class="ha-tab"
          :class="{ active: activeTab === 'DIAGNOSTICS' }"
          @click="activeTab = 'DIAGNOSTICS'"
        >
          K8s 探针诊断与部署清单
        </button>
      </div>

      <!-- ==================== TAB 1: TOPOLOGY & RUNTIME ==================== -->
      <template v-if="activeTab === 'TOPOLOGY'">
        <!-- 4 Clean KPI Cards -->
        <div class="ha-kpi-grid">
          <div class="ha-kpi-card">
            <div class="ha-kpi-label">在线副本节点</div>
            <div class="ha-kpi-val">
              {{ summary.onlineReplicas ?? 1 }}
              <span class="ha-kpi-unit">台</span>
            </div>
            <div class="ha-kpi-meta">
              当前实例 <code>{{ summary.instanceId || '—' }}</code>
            </div>
          </div>

          <div class="ha-kpi-card">
            <div class="ha-kpi-label">MySQL 数据库探活</div>
            <div class="ha-kpi-val" :class="summary.dbOk ? 'text-green' : 'text-red'">
              {{ summary.dbOk ? '正常' : '异常' }}
              <span class="ha-kpi-unit">{{ summary.dbLatencyMs ?? 0 }} ms</span>
            </div>
            <div class="ha-kpi-meta">就绪探针强依赖 · 实时 `SELECT 1`</div>
          </div>

          <div class="ha-kpi-card">
            <div class="ha-kpi-label">状态协同与 Pub/Sub 总线</div>
            <div class="ha-kpi-val" :class="summary.redisReachable ? 'text-green' : 'text-blue'">
              {{ summary.redisReachable ? 'Redis 已连通' : (summary.redisConfigured ? '已降级内存态' : '单机内存态') }}
              <span v-if="summary.redisConfigured" class="ha-kpi-unit">{{ summary.stateStoreLatencyMs ?? 0 }} ms</span>
            </div>
            <div class="ha-kpi-meta">
              {{ summary.redisAddress ? summary.redisAddress : '配置 APP_REDIS_URL 即自动升为多副本协同' }}
            </div>
          </div>

          <div class="ha-kpi-card">
            <div class="ha-kpi-label">SIEM 异步队列水位</div>
            <div class="ha-kpi-val">
              {{ summary.siemQueueSize ?? 0 }}
              <span class="ha-kpi-unit">/ {{ summary.siemQueueCapacity ?? 256 }}</span>
            </div>
            <div class="ha-kpi-meta">
              丢弃 {{ summary.siemDroppedCount ?? 0 }} · 优雅停机自动排空
            </div>
          </div>
        </div>

        <!-- Online Replicas Table -->
        <div class="ha-card">
          <div class="ha-card-head">
            <div>
              <h3 class="ha-card-title">在线集群副本列表</h3>
              <span class="ha-card-sub">每 10 秒自动上报心跳（TTL 30s），滚动升级或优雅停机前自动注销实例</span>
            </div>
            <span class="badge badge-green">版本 v{{ summary.version || '5.0.0' }}</span>
          </div>
          <table class="data-table">
            <thead>
              <tr>
                <th>实例 ID</th>
                <th>主机 / 端口</th>
                <th>运行模式</th>
                <th>JVM 堆内存</th>
                <th>SIEM 队列</th>
                <th>运行时长</th>
                <th>状态</th>
                <th>最后心跳</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="r in replicas" :key="r.instanceId">
                <td>
                  <code>{{ r.instanceId }}</code>
                  <span v-if="r.instanceId === summary.instanceId" class="badge badge-blue" style="margin-left:6px">当前节点</span>
                </td>
                <td class="ha-muted">{{ r.host }}:{{ r.port }}</td>
                <td>
                  <span class="badge" :class="r.mode === 'REDIS_CLUSTER' ? 'badge-green' : 'badge-gray'">
                    {{ r.mode === 'REDIS_CLUSTER' ? 'Redis 协同' : '单机内存' }}
                  </span>
                </td>
                <td class="ha-mono">{{ r.jvmHeapUsedMb }} / {{ r.jvmHeapMaxMb }} MB</td>
                <td class="ha-mono">{{ r.siemQueueSize }} / {{ r.siemQueueCapacity }}</td>
                <td class="ha-muted">{{ formatUptime(r.uptimeSec) }}</td>
                <td>
                  <span class="badge" :class="r.status === 'HEALTHY' ? 'badge-green' : 'badge-amber'">
                    {{ r.status || 'HEALTHY' }}
                  </span>
                </td>
                <td class="ha-muted">{{ r.lastSeenAt }}</td>
              </tr>
            </tbody>
          </table>
        </div>

        <!-- 2-Column Lower Grid: 5-Module Matrix + Recent Pub/Sub Broadcasts -->
        <div class="ha-two-col">
          <div class="ha-card">
            <div class="ha-card-head">
              <div>
                <h3 class="ha-card-title">五大核心状态分布式协同矩阵</h3>
                <span class="ha-card-sub">无 Redis 时零配置保留单机能力；配置 Redis 后全自动切入多副本模式</span>
              </div>
            </div>
            <div class="ha-matrix-list">
              <div v-for="m in coordinationMatrix" :key="m.module" class="ha-matrix-row">
                <div>
                  <div class="ha-matrix-title">{{ m.module }}</div>
                  <div class="ha-matrix-scope">{{ m.scope }}</div>
                  <div class="ha-matrix-mech">{{ m.mechanism }}</div>
                </div>
                <span
                  class="badge"
                  :class="m.badge === 'DISTRIBUTED' || m.badge === 'READY' ? 'badge-green' : 'badge-blue'"
                >
                  {{ m.badge === 'DISTRIBUTED' ? '跨副本协同' : (m.badge === 'READY' ? '已就绪' : '单机内存') }}
                </span>
              </div>
            </div>
          </div>

          <div class="ha-card">
            <div class="ha-card-head">
              <div>
                <h3 class="ha-card-title">缓存与策略广播流水</h3>
                <span class="ha-card-sub">频道 <code>ih:cache:invalidate</code> · 已发送 {{ stats.broadcastsSent ?? 0 }} / 已接收 {{ stats.broadcastsReceived ?? 0 }}</span>
              </div>
              <button
                v-if="canOperate"
                type="button"
                class="btn btn-outline btn-sm"
                :disabled="broadcasting"
                @click="runBroadcast('HEALTH_CACHE')"
              >
                {{ broadcasting ? '广播中...' : '发送测试广播' }}
              </button>
            </div>
            <div v-if="!recentBroadcasts.length" class="ha-empty">
              暂无缓存失效广播事件，修改健康度 / SIEM / 护栏策略或点击「发送测试广播」即可实时观测
            </div>
            <div v-else class="ha-broadcast-list">
              <div v-for="ev in recentBroadcasts" :key="ev.id" class="ha-broadcast-row">
                <div style="display:flex;justify-content:space-between;align-items:center;gap:8px">
                  <div style="display:flex;align-items:center;gap:8px">
                    <span class="badge badge-blue">{{ ev.scope }}</span>
                    <span class="ha-broadcast-reason">{{ ev.reason }}</span>
                  </div>
                  <span class="ha-muted" style="font-size:11.5px">{{ ev.timestamp }}</span>
                </div>
                <div class="ha-broadcast-meta">
                  来源实例 <code>{{ ev.originInstanceId }}</code> · 通道 <code>{{ ev.transport || 'LOCAL' }}</code>
                </div>
              </div>
            </div>
          </div>
        </div>
      </template>

      <!-- ==================== TAB 2: K8S PROBES & DEPLOYMENT GENERATOR ==================== -->
      <template v-else>
        <!-- Probes Live Verification -->
        <div class="ha-two-col" style="margin-bottom:20px">
          <div class="ha-card">
            <div class="ha-card-head">
              <div>
                <h3 class="ha-card-title">K8s 探针实时诊断</h3>
                <span class="ha-card-sub">公开免鉴权健康探针，支持滚动更新优雅下线（先切 503 再排空队列）</span>
              </div>
              <button type="button" class="btn btn-outline btn-sm" :disabled="probing" @click="refreshProbes">
                {{ probing ? '探测中...' : '重新探测' }}
              </button>
            </div>

            <div class="ha-probe-list">
              <div class="ha-probe-item">
                <div style="display:flex;justify-content:space-between;align-items:center">
                  <div>
                    <strong>Liveness Probe · 存活探针</strong>
                    <div class="ha-mono-sub">GET /api/v1/health/live</div>
                  </div>
                  <span class="badge badge-green">HTTP 200 · {{ probes.liveness?.status || 'UP' }}</span>
                </div>
                <div class="ha-probe-foot">
                  实例 <code>{{ probes.liveness?.instanceId }}</code> · 运行 {{ formatUptime(probes.liveness?.uptimeSec) }}
                </div>
              </div>

              <div class="ha-probe-item">
                <div style="display:flex;justify-content:space-between;align-items:center">
                  <div>
                    <strong>Readiness Probe · 就绪探针</strong>
                    <div class="ha-mono-sub">GET /api/v1/health/ready</div>
                  </div>
                  <span class="badge" :class="probes.readiness?.ready ? 'badge-green' : 'badge-red'">
                    {{ probes.readiness?.ready ? 'HTTP 200 · READY' : 'HTTP 503 · NOT_READY' }}
                  </span>
                </div>
                <div class="ha-probe-checks" v-if="probes.readiness?.checks">
                  <span>MySQL：<strong>{{ probes.readiness.checks.database?.ok ? 'OK' : 'FAIL' }}</strong> ({{ probes.readiness.checks.database?.latencyMs }}ms)</span>
                  <span>状态总线：<strong>{{ probes.readiness.checks.stateStore?.mode }}</strong></span>
                  <span>SIEM 队列：<strong>{{ probes.readiness.checks.siemQueue?.queueSize }}/{{ probes.readiness.checks.siemQueue?.queueCapacity }}</strong></span>
                </div>
              </div>
            </div>
          </div>

          <div class="ha-card">
            <div class="ha-card-head">
              <div>
                <h3 class="ha-card-title">分布式能力一键自检</h3>
                <span class="ha-card-sub">真实触发滑动窗口限流与 Pub/Sub 失效广播（隔离测试桶，不影响线上流量）</span>
              </div>
            </div>

            <div class="ha-verify-box">
              <div class="ha-verify-row">
                <div>
                  <strong>网关滑动窗口限流压测</strong>
                  <div class="ha-muted" style="font-size:12px;margin-top:2px">突发 15 次请求对抗 10 次阈值，验证精确放行 10 次、拦截 5 次</div>
                </div>
                <button
                  type="button"
                  class="btn btn-primary btn-sm"
                  :disabled="!canOperate || rateTesting"
                  @click="runRateLimitTest"
                >
                  {{ rateTesting ? '压测中...' : '执行限流自检' }}
                </button>
              </div>
              <div v-if="rateResult" class="ha-result-banner" :class="rateResult.ok ? 'ok' : 'err'">
                {{ rateResult.message }}
              </div>

              <div class="ha-verify-row" style="margin-top:14px;padding-top:14px;border-top:1px solid #f1f5f9">
                <div>
                  <strong>缓存 / 策略失效广播验证</strong>
                  <div class="ha-muted" style="font-size:12px;margin-top:2px">向 <code>ih:cache:invalidate</code> 推送测试事件并校验本地/集群监听响应</div>
                </div>
                <button
                  type="button"
                  class="btn btn-outline btn-sm"
                  :disabled="!canOperate || broadcasting"
                  @click="runBroadcast('RUG_PULL_POLICY')"
                >
                  {{ broadcasting ? '广播中...' : '执行广播自检' }}
                </button>
              </div>
              <div v-if="broadcastResult" class="ha-result-banner" :class="broadcastResult.ok ? 'ok' : 'err'">
                {{ broadcastResult.message }}
              </div>
            </div>
          </div>
        </div>

        <!-- Helm Chart & Docker Compose HA Generator -->
        <div class="ha-card">
          <div class="ha-card-head">
            <div>
              <h3 class="ha-card-title">K8s Helm Chart 与 Docker Compose HA 生产部署生成器</h3>
              <span class="ha-card-sub">配套仓库目录 <code>deploy/helm/intellihub/</code> 与 <code>docker-compose.ha.yml</code>，按参数实时生成可落地配置</span>
            </div>
            <div style="display:flex;gap:8px">
              <button type="button" class="btn btn-outline btn-sm" @click="copyText(manifests.helmValuesYaml, 'Helm values.yaml')">
                复制 values.yaml
              </button>
              <button type="button" class="btn btn-primary btn-sm" @click="copyText(manifests.helmInstallCmd, 'Helm 安装命令')">
                复制 Helm 命令
              </button>
            </div>
          </div>

          <div class="ha-gen-form">
            <div class="ha-field">
              <label>初始副本数</label>
              <input v-model.number="genOpts.replicas" type="number" min="1" max="16" class="ha-input" />
            </div>
            <div class="ha-field">
              <label>HPA 最大副本</label>
              <input v-model.number="genOpts.maxReplicas" type="number" min="2" max="32" class="ha-input" />
            </div>
            <div class="ha-field">
              <label>状态协同模式</label>
              <select v-model="genOpts.stateMode" class="ha-input">
                <option value="REDIS">REDIS（多副本强协同）</option>
                <option value="AUTO">AUTO（有 Redis 自动切换）</option>
                <option value="MEMORY">MEMORY（单机模式）</option>
              </select>
            </div>
            <div class="ha-field">
              <label>网关 QPS 阈值</label>
              <input v-model.number="genOpts.rateLimitQps" type="number" min="10" max="10000" class="ha-input" />
            </div>
            <div class="ha-field" style="flex:1.6">
              <label>Ingress 访问域名</label>
              <input v-model="genOpts.domain" type="text" class="ha-input" placeholder="intellihub.corp.internal" />
            </div>
            <div class="ha-field" style="justify-content:flex-end">
              <label>&nbsp;</label>
              <button type="button" class="btn btn-outline btn-sm" style="height:34px" @click="generateManifests">
                重新生成
              </button>
            </div>
          </div>

          <div class="ha-gen-output">
            <div class="ha-code-col">
              <div class="ha-code-label">Helm values.yaml（可直接配合 deploy/helm/intellihub 使用）</div>
              <pre class="ha-code">{{ manifests.helmValuesYaml }}</pre>
            </div>
            <div class="ha-code-col">
              <div class="ha-code-label">Kubernetes Helm 一键发布命令</div>
              <pre class="ha-code" style="min-height:84px">{{ manifests.helmInstallCmd }}</pre>
              <div class="ha-code-label" style="margin-top:14px">本地 2 副本 + Nginx + Redis + MySQL 双活演练命令</div>
              <pre class="ha-code" style="min-height:64px">{{ manifests.dockerComposeHaCmd }}</pre>
              <div style="margin-top:10px">
                <button type="button" class="btn btn-outline btn-sm" @click="copyText(manifests.dockerComposeHaCmd, 'Docker Compose HA 命令')">
                  复制 HA 演练命令
                </button>
              </div>
            </div>
          </div>
        </div>
      </template>
    </div>
  </ConsoleShell>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from "vue";
import ConsoleShell from "../components/ConsoleShell.vue";
import { api, toast } from "../api.js";

const activeTab = ref("TOPOLOGY");
const loading = ref(false);
const probing = ref(false);
const rateTesting = ref(false);
const broadcasting = ref(false);
const canOperate = ref(true);

const summary = ref({});
const replicas = ref([]);
const coordinationMatrix = ref([]);
const recentBroadcasts = ref([]);
const stats = ref({});
const probes = ref({ liveness: {}, readiness: {} });

const rateResult = ref(null);
const broadcastResult = ref(null);

const genOpts = reactive({
  replicas: 2,
  maxReplicas: 6,
  hpaCpuPercent: 70,
  rateLimitQps: 120,
  stateMode: "REDIS",
  domain: "intellihub.corp.internal",
});

const manifests = ref({
  helmValuesYaml: "",
  helmInstallCmd: "",
  dockerComposeHaCmd: "",
});

const isRedisMode = computed(() => summary.value.activeMode === "REDIS_CLUSTER");

function formatUptime(sec) {
  const s = Number(sec || 0);
  if (s < 60) return `${s}s`;
  if (s < 3600) return `${Math.floor(s / 60)}m ${s % 60}s`;
  const h = Math.floor(s / 3600);
  const m = Math.floor((s % 3600) / 60);
  return `${h}h ${m}m`;
}

async function loadOverview() {
  loading.value = true;
  try {
    const r = await api("/api/v1/console/ha/overview");
    summary.value = r.summary || {};
    replicas.value = r.replicas || [];
    coordinationMatrix.value = r.coordinationMatrix || [];
    recentBroadcasts.value = r.recentBroadcasts || [];
    stats.value = r.stats || {};
    probes.value = r.probes || { liveness: {}, readiness: {} };
    canOperate.value = r.canOperate !== false;
    if (r.summary?.gatewayRateLimitQps) {
      genOpts.rateLimitQps = r.summary.gatewayRateLimitQps;
    }
  } catch (e) {
    toast(e.message || "加载集群高可用状态失败");
  } finally {
    loading.value = false;
  }
}

async function refreshProbes() {
  probing.value = true;
  try {
    const r = await api("/api/v1/console/ha/probes");
    probes.value = r || { liveness: {}, readiness: {} };
    toast("已完成 Liveness & Readiness 探针实时检测");
  } catch (e) {
    toast(e.message || "探针检测失败");
  } finally {
    probing.value = false;
  }
}

async function runRateLimitTest() {
  rateTesting.value = true;
  rateResult.value = null;
  try {
    const r = await api("/api/v1/console/ha/verify-ratelimit", {
      method: "POST",
      body: { burstCount: 15, limitPerWindow: 10 },
    });
    rateResult.value = r;
    await loadOverview();
  } catch (e) {
    rateResult.value = { ok: false, message: e.message || "限流自检失败" };
  } finally {
    rateTesting.value = false;
  }
}

async function runBroadcast(scope) {
  broadcasting.value = true;
  broadcastResult.value = null;
  try {
    const r = await api("/api/v1/console/ha/verify-broadcast", {
      method: "POST",
      body: { scope },
    });
    broadcastResult.value = r;
    if (Array.isArray(r.recentBroadcasts)) {
      recentBroadcasts.value = r.recentBroadcasts;
    }
    toast(r.message || "已发送缓存失效广播");
    await loadOverview();
  } catch (e) {
    broadcastResult.value = { ok: false, message: e.message || "广播验证失败" };
  } finally {
    broadcasting.value = false;
  }
}

async function generateManifests() {
  try {
    const r = await api("/api/v1/console/ha/generate-manifests", {
      method: "POST",
      body: { ...genOpts },
    });
    manifests.value = r || {};
  } catch (e) {
    toast(e.message || "生成部署清单失败");
  }
}

function copyText(text, label) {
  if (!text) return;
  navigator.clipboard?.writeText(text);
  toast(`✓ 已复制 ${label}`);
}

onMounted(async () => {
  await loadOverview();
  await generateManifests();
});
</script>

<style scoped>
.ha-page {
  max-width: 1200px;
  margin: 0 auto;
  padding: 8px 6px 36px;
}

.ha-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-end;
  gap: 16px;
  flex-wrap: wrap;
  margin-bottom: 18px;
}

.ha-title {
  margin: 0;
  font-size: 22px;
  font-weight: 700;
  color: #0f172a;
}

.ha-sub {
  margin: 5px 0 0;
  font-size: 13px;
  color: #64748b;
}

.ha-header-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.ha-mode-pill {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 5px 12px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 600;
  border: 1px solid #e2e8f0;
  background: #ffffff;
  color: #334155;
}

.ha-mode-pill.redis {
  background: #ecfdf5;
  border-color: #a7f3d0;
  color: #047857;
}

.ha-mode-pill.memory {
  background: #eff6ff;
  border-color: #bfdbfe;
  color: #1d4ed8;
}

.ha-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
}

.dot-green { background: #10b981; }
.dot-blue { background: #2563eb; }

.ha-tabs {
  display: flex;
  gap: 24px;
  border-bottom: 1px solid #e2e8f0;
  margin-bottom: 20px;
}

.ha-tab {
  padding: 10px 2px 11px;
  background: transparent;
  border: none;
  border-bottom: 2px solid transparent;
  margin-bottom: -1px;
  font-size: 14px;
  font-weight: 500;
  color: #64748b;
  cursor: pointer;
}

.ha-tab.active {
  color: #2563eb;
  font-weight: 700;
  border-bottom-color: #2563eb;
}

.ha-kpi-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
  margin-bottom: 18px;
}

@media (max-width: 1024px) {
  .ha-kpi-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}

.ha-kpi-card {
  background: #ffffff;
  border: 1px solid #e2e8f0;
  border-radius: 12px;
  padding: 18px 20px;
}

.ha-kpi-label {
  font-size: 12.5px;
  color: #64748b;
  font-weight: 500;
}

.ha-kpi-val {
  font-size: 22px;
  font-weight: 700;
  color: #0f172a;
  margin-top: 6px;
}

.ha-kpi-unit {
  font-size: 12.5px;
  font-weight: 500;
  color: #64748b;
  margin-left: 4px;
}

.ha-kpi-meta {
  font-size: 11.5px;
  color: #94a3b8;
  margin-top: 6px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.text-green { color: #059669; }
.text-blue { color: #2563eb; }
.text-red { color: #dc2626; }

.ha-card {
  background: #ffffff;
  border: 1px solid #e2e8f0;
  border-radius: 12px;
  margin-bottom: 18px;
  overflow: hidden;
}

.ha-card-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  padding: 16px 20px;
  border-bottom: 1px solid #f1f5f9;
}

.ha-card-title {
  margin: 0;
  font-size: 15px;
  font-weight: 700;
  color: #0f172a;
}

.ha-card-sub {
  font-size: 12px;
  color: #64748b;
  display: block;
  margin-top: 2px;
}

.ha-two-col {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 18px;
}

@media (max-width: 960px) {
  .ha-two-col { grid-template-columns: 1fr; }
}

.ha-matrix-list, .ha-broadcast-list, .ha-probe-list, .ha-verify-box {
  padding: 14px 20px 18px;
}

.ha-matrix-row {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 12px;
  padding: 11px 0;
  border-bottom: 1px solid #f1f5f9;
}

.ha-matrix-row:last-child { border-bottom: none; }

.ha-matrix-title {
  font-size: 13.5px;
  font-weight: 600;
  color: #0f172a;
}

.ha-matrix-scope {
  font-size: 11.5px;
  color: #64748b;
  margin-top: 2px;
}

.ha-matrix-mech {
  font-size: 12px;
  color: #334155;
  margin-top: 3px;
}

.ha-broadcast-row {
  padding: 10px 0;
  border-bottom: 1px solid #f1f5f9;
}

.ha-broadcast-row:last-child { border-bottom: none; }

.ha-broadcast-reason {
  font-size: 12.5px;
  font-weight: 500;
  color: #334155;
}

.ha-broadcast-meta {
  font-size: 11.5px;
  color: #94a3b8;
  margin-top: 4px;
}

.ha-empty {
  padding: 36px 20px;
  text-align: center;
  font-size: 12.5px;
  color: #94a3b8;
}

.ha-probe-item {
  padding: 14px 16px;
  border-radius: 10px;
  background: #f8fafc;
  border: 1px solid #e2e8f0;
  margin-bottom: 12px;
}

.ha-probe-item:last-child { margin-bottom: 0; }

.ha-mono-sub {
  font-size: 12px;
  color: #64748b;
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  margin-top: 2px;
}

.ha-probe-foot, .ha-probe-checks {
  margin-top: 10px;
  padding-top: 8px;
  border-top: 1px solid #e2e8f0;
  font-size: 12px;
  color: #475569;
  display: flex;
  gap: 14px;
  flex-wrap: wrap;
}

.ha-verify-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
}

.ha-result-banner {
  margin-top: 10px;
  padding: 9px 12px;
  border-radius: 8px;
  font-size: 12.5px;
}

.ha-result-banner.ok {
  background: #ecfdf5;
  border: 1px solid #a7f3d0;
  color: #065f46;
}

.ha-result-banner.err {
  background: #fef2f2;
  border: 1px solid #fecaca;
  color: #b91c1c;
}

.ha-gen-form {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
  padding: 16px 20px;
  background: #f8fafc;
  border-bottom: 1px solid #f1f5f9;
}

.ha-field {
  display: flex;
  flex-direction: column;
  gap: 5px;
  flex: 1;
  min-width: 130px;
}

.ha-field label {
  font-size: 12px;
  font-weight: 500;
  color: #475569;
}

.ha-input {
  height: 34px;
  padding: 0 10px;
  border-radius: 8px;
  border: 1px solid #cbd5e1;
  background: #ffffff;
  font-size: 12.5px;
  color: #0f172a;
}

.ha-gen-output {
  display: grid;
  grid-template-columns: 1.25fr 1fr;
  gap: 18px;
  padding: 18px 20px;
}

@media (max-width: 960px) {
  .ha-gen-output { grid-template-columns: 1fr; }
}

.ha-code-label {
  font-size: 12px;
  font-weight: 600;
  color: #475569;
  margin-bottom: 6px;
}

.ha-code {
  margin: 0;
  padding: 14px 16px;
  border-radius: 10px;
  background: #0f172a;
  color: #e2e8f0;
  font-size: 12px;
  line-height: 1.6;
  overflow-x: auto;
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
}

.ha-muted { color: #64748b; font-size: 12.5px; }
.ha-mono { font-family: ui-monospace, SFMono-Regular, Menlo, monospace; font-size: 12.5px; }
</style>
