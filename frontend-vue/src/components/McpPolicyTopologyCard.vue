<template>
  <div v-if="topology" class="card mpt-card">
    <div class="mpt-head">
      <div class="mpt-head-left">
        <span class="mpt-icon">🛡</span>
        <strong style="font-size:14.5px;color:#0f172a">安全策略与流量链路可视化拓扑</strong>
        <span class="badge" :class="topology.contractBroken ? 'badge-red' : 'badge-green'">
          {{ topology.contractBroken ? '契约异常 · 已熔断隔离' : '零信任防护生效中' }}
        </span>
      </div>
      <button type="button" class="btn-link" style="font-size:12px" @click="expanded = !expanded">
        {{ expanded ? '收起拓扑 ▴' : '展开拓扑 ▾' }}
      </button>
    </div>

    <div v-if="expanded" class="mpt-flow">
      <!-- Stage 1: Caller & Identity -->
      <div class="mpt-node mpt-node-client">
        <div class="mpt-stage">01 · 调用端鉴权</div>
        <div class="mpt-title">{{ topology.invokeMode === 'LOCAL' ? '本机 IDE / Agent' : 'AI IDE / 企业智能体' }}</div>
        <div class="mpt-pills">
          <span class="mpt-chip">{{ topology.invokeMode === 'LOCAL' ? 'Local Stdio' : 'PAT / App Key' }}</span>
          <span v-if="topology.invokeMode !== 'LOCAL'" class="mpt-chip mpt-chip-blue">{{ identityLabel }}</span>
        </div>
      </div>

      <div class="mpt-arrow" aria-hidden="true">→</div>

      <!-- Stage 2: Zero-Trust Gateway & Contract Guard -->
      <div class="mpt-node" :class="topology.contractBroken ? 'mpt-node-danger' : 'mpt-node-gw'">
        <div class="mpt-stage">02 · 零信任接入网关</div>
        <div class="mpt-title"><code>{{ topology.gatewayPath }}</code></div>
        <div class="mpt-pills">
          <span class="mpt-chip" :class="topology.contractBroken ? 'mpt-chip-red' : 'mpt-chip-green'">
            {{ topology.contractBroken ? '✕ 契约漂移已熔断' : '✓ SHA-256 契约锁定' }}
          </span>
          <span class="mpt-chip" :class="topology.hitlRequired ? 'mpt-chip-amber' : 'mpt-chip-green'">
            {{ topology.hitlRequired ? `高危 HITL (${topology.highRiskCount})` : '低敏免挂起' }}
          </span>
        </div>
      </div>

      <div class="mpt-arrow" aria-hidden="true">→</div>

      <!-- Stage 3: Runtime Content Guard & Audit -->
      <div class="mpt-node mpt-node-guard">
        <div class="mpt-stage">03 · 运行时内容护栏</div>
        <div class="mpt-title">{{ piiActionLabel }}</div>
        <div class="mpt-pills">
          <span class="mpt-chip mpt-chip-red">密钥红线锁定</span>
          <span class="mpt-chip mpt-chip-blue">全链路审计 / SIEM</span>
        </div>
      </div>

      <div class="mpt-arrow" aria-hidden="true">→</div>

      <!-- Stage 4: Execution & Egress Boundary -->
      <div class="mpt-node mpt-node-up">
        <div class="mpt-stage">04 · 目标执行与出网边界</div>
        <div class="mpt-title">{{ topology.upstreamLabel }}</div>
        <div class="mpt-pills">
          <span v-if="topology.ssrfProtected" class="mpt-chip mpt-chip-green">✓ SSRF 4 底线</span>
          <span class="mpt-chip">只读 {{ topology.readOnlyCount || 0 }} · 写 {{ topology.writeCount || 0 }} · 高危 {{ topology.highRiskCount || 0 }}</span>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed } from "vue";

const props = defineProps({
  topology: { type: Object, default: null },
});

const expanded = ref(true);

const identityLabel = computed(() => {
  const mode = String(props.topology?.identityMode || "");
  if (mode.includes("OBO")) return "OBO 令牌隔离";
  return "Bearer 鉴权";
});

const piiActionLabel = computed(() => {
  const act = String(props.topology?.piiAction || "MASK").toUpperCase();
  if (act === "BLOCK") return "响应敏感内容整条阻断";
  if (act === "OBSERVE") return "PII 告警观察（密钥仍强制脱敏）";
  return "响应 PII / 密钥实时脱敏";
});
</script>

<style scoped>
.mpt-card {
  margin-bottom: 16px;
  padding: 14px 16px;
  border: 1px solid #e2e8f0;
  background: linear-gradient(180deg, #ffffff 0%, #f8fafc 100%);
}
.mpt-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
}
.mpt-head-left {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.mpt-icon {
  font-size: 15px;
}
.mpt-flow {
  margin-top: 12px;
  display: grid;
  grid-template-columns: minmax(0, 1fr) 18px minmax(0, 1.15fr) 18px minmax(0, 1fr) 18px minmax(0, 1.15fr);
  align-items: stretch;
  gap: 6px;
}
@media (max-width: 1120px) {
  .mpt-flow {
    grid-template-columns: 1fr;
    gap: 8px;
  }
  .mpt-arrow {
    display: none;
  }
}
.mpt-node {
  border-radius: 10px;
  padding: 10px 11px;
  background: #ffffff;
  border: 1px solid #e2e8f0;
  display: flex;
  flex-direction: column;
  gap: 6px;
  min-width: 0;
}
.mpt-node-client {
  border-top: 3px solid #64748b;
}
.mpt-node-gw {
  border-top: 3px solid #2563eb;
  background: #f8fbff;
}
.mpt-node-danger {
  border-top: 3px solid #dc2626;
  background: #fef2f2;
  border-color: #fecaca;
}
.mpt-node-guard {
  border-top: 3px solid #7c3aed;
}
.mpt-node-up {
  border-top: 3px solid #059669;
}
.mpt-stage {
  font-size: 11px;
  font-weight: 700;
  color: #64748b;
  letter-spacing: 0.02em;
}
.mpt-title {
  font-size: 12.5px;
  font-weight: 700;
  color: #0f172a;
  line-height: 1.4;
  word-break: break-all;
}
.mpt-pills {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
  margin-top: auto;
}
.mpt-chip {
  font-size: 10.5px;
  font-weight: 600;
  padding: 2px 7px;
  border-radius: 999px;
  background: #f1f5f9;
  color: #475569;
  border: 1px solid #e2e8f0;
}
.mpt-chip-blue {
  background: #eff6ff;
  color: #1d4ed8;
  border-color: #bfdbfe;
}
.mpt-chip-green {
  background: #ecfdf5;
  color: #047857;
  border-color: #a7f3d0;
}
.mpt-chip-amber {
  background: #fffbeb;
  color: #b45309;
  border-color: #fde68a;
}
.mpt-chip-red {
  background: #fef2f2;
  color: #b91c1c;
  border-color: #fecaca;
}
.mpt-arrow {
  display: flex;
  align-items: center;
  justify-content: center;
  font-weight: 800;
  font-size: 15px;
  color: #94a3b8;
}
</style>
