<template>
  <div v-if="score" class="hr-card" :class="'border-' + gradeLower">
    <!-- Compact Single-Row Summary Strip (Always Visible) -->
    <div class="hr-strip" @click="expanded = !expanded">
      <div class="hr-strip-left">
        <span class="hr-pill" :class="'pill-' + gradeLower">
          {{ score.overallGrade }} 级 · {{ score.overallScore }} / 100
        </span>
        <strong class="hr-title">三维健康度与可信体检报告</strong>
        <span class="hr-dims-inline">
          安全合规 <strong>{{ score.securityScore }}</strong> · 运行稳定 <strong>{{ score.reliabilityScore }}</strong> · 维护活跃 <strong>{{ score.maintenanceScore }}</strong>
        </span>
        <span class="hr-real-tag">
          近 7 日真实调用 {{ score.calls7d ?? 0 }} 次（{{ score.errorCalls7d ?? 0 }} 异常）
        </span>
      </div>
      <button type="button" class="hr-toggle-btn">
        {{ expanded ? "收起体检明细 ▴" : "展开体检报告 ▾" }}
      </button>
    </div>

    <!-- Expanded Transparent Checkup Report -->
    <div v-if="expanded" class="hr-body">
      <div class="hr-formula">
        {{ score.formula || "综合分 = 安全合规 × 40% + 运行稳定 × 35% + 维护活跃 × 25%" }}（透明累计计分 · 若触发运行时契约投毒熔断直接降为 C 级）
      </div>

      <div class="hr-grid">
        <!-- Left: 3 Progress Bars + Itemized Checks -->
        <div class="hr-left">
          <div class="hr-bars">
            <div class="hr-bar-card">
              <div class="hr-bar-top">
                <span>安全合规 (40%)</span>
                <strong style="color: #059669">{{ score.securityGrade }} · {{ score.securityScore }}分</strong>
              </div>
              <div class="hr-track"><div class="hr-fill" :style="{ width: score.securityScore + '%', background: '#059669' }"></div></div>
            </div>
            <div class="hr-bar-card">
              <div class="hr-bar-top">
                <span>运行稳定 (35%)</span>
                <strong style="color: #2563eb">{{ score.reliabilityGrade }} · {{ score.reliabilityScore }}分</strong>
              </div>
              <div class="hr-track"><div class="hr-fill" :style="{ width: score.reliabilityScore + '%', background: '#2563eb' }"></div></div>
            </div>
            <div class="hr-bar-card">
              <div class="hr-bar-top">
                <span>维护活跃 (25%)</span>
                <strong style="color: #7c3aed">{{ score.maintenanceGrade }} · {{ score.maintenanceScore }}分</strong>
              </div>
              <div class="hr-track"><div class="hr-fill" :style="{ width: score.maintenanceScore + '%', background: '#7c3aed' }"></div></div>
            </div>
          </div>

          <div class="hr-checks-wrap">
            <div class="hr-checks-head">分项核验明细（每一分均可溯源，无模糊底分）</div>
            <div v-for="(ck, idx) in score.checks || []" :key="idx" class="hr-check-row">
              <div class="hr-check-left">
                <span class="hr-ck-status" :class="'st-' + (ck.status || 'PASS').toLowerCase()">
                  {{ ck.status === "FAIL" ? "✕ 异常" : ck.status === "WARN" ? "⚠ 建议" : "✓ 通过" }}
                </span>
                <span class="hr-ck-dim">{{ ck.dimension }}</span>
                <div>
                  <div class="hr-ck-label">{{ ck.label }}</div>
                  <div class="hr-ck-detail">{{ ck.detail }}</div>
                </div>
              </div>
              <strong class="hr-ck-pts" :class="'pts-' + (ck.status || 'PASS').toLowerCase()">
                +{{ ck.earned }} / {{ ck.max }} 分
              </strong>
            </div>
          </div>
        </div>

        <!-- Right: 100% Real 7-Day Bar Chart -->
        <div class="hr-right">
          <div class="hr-right-head">
            <strong>近 7 日真实调用趋势</strong>
            <span class="hr-db-badge">100% DB 真实日志</span>
          </div>
          <div class="hr-right-sub">仅聚合数据库真实审计与安装记录，不含任何模拟底数。</div>

          <div v-if="hasRealTrend" class="hr-chart">
            <div v-for="day in trendDays" :key="day.date" class="hr-bar-col">
              <span class="hr-bar-num">{{ day.count }}</span>
              <div
                class="hr-bar-rect"
                :class="{ today: day.date === trendDays[trendDays.length - 1]?.date }"
                :style="{ height: barHeight(day.count) + 'px' }"
              ></div>
              <span class="hr-bar-date">{{ day.date }}</span>
            </div>
          </div>
          <div v-else class="hr-chart-empty">
            近 7 日真实调用为 0 次（新上架 / 待观测状态，不渲染模拟波动曲线）
          </div>

          <div class="hr-mini-kpis">
            <div class="hr-mini-kpi">
              <div class="mk-lbl">7日真实调用</div>
              <div class="mk-val">{{ score.calls7d ?? 0 }} 次</div>
            </div>
            <div class="hr-mini-kpi">
              <div class="mk-lbl">服务异常/超时</div>
              <div class="mk-val" :style="{ color: (score.errorCalls7d || 0) > 0 ? '#dc2626' : '#059669' }">
                {{ score.errorCalls7d ?? 0 }} 次
              </div>
            </div>
            <div class="hr-mini-kpi">
              <div class="mk-lbl">护栏安全拦截</div>
              <div class="mk-val" style="color: #d97706">{{ score.blockedCalls7d ?? 0 }} 次</div>
            </div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed } from "vue";

const props = defineProps({
  score: { type: Object, default: null },
  defaultExpanded: { type: Boolean, default: false },
});

const expanded = ref(props.defaultExpanded);
const gradeLower = computed(() => (props.score?.overallGrade || "A").toLowerCase());
const hasRealTrend = computed(() => Boolean(props.score?.hasRealTrend) && Number(props.score?.calls7d || 0) > 0);
const trendDays = computed(() => props.score?.trendDays || []);

const maxCount = computed(() => {
  const counts = trendDays.value.map((d) => Number(d.count || 0));
  return Math.max(1, ...counts);
});

function barHeight(count) {
  if (!count || count <= 0) return 4;
  return Math.max(10, Math.round((count / maxCount.value) * 96));
}
</script>

<style scoped>
.hr-card {
  background: #ffffff;
  border: 1px solid #e2e8f0;
  border-radius: 12px;
  margin-bottom: 16px;
  overflow: hidden;
}
.hr-card.border-a { border-color: #a7f3d0; }
.hr-card.border-b { border-color: #bfdbfe; }
.hr-card.border-c { border-color: #fecaca; }

.hr-strip {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  padding: 11px 16px;
  cursor: pointer;
  flex-wrap: wrap;
}
.hr-strip:hover { background: #f8fafc; }
.hr-strip-left {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}
.hr-pill {
  font-size: 12px;
  font-weight: 700;
  padding: 3px 10px;
  border-radius: 999px;
}
.hr-pill.pill-a { background: #dcfce7; color: #166534; }
.hr-pill.pill-b { background: #dbeafe; color: #1d4ed8; }
.hr-pill.pill-c { background: #fee2e2; color: #b91c1c; }
.hr-title { font-size: 13.5px; color: #0f172a; }
.hr-dims-inline { font-size: 12px; color: #475569; }
.hr-real-tag {
  font-size: 11.5px;
  color: #64748b;
  background: #f1f5f9;
  padding: 2px 8px;
  border-radius: 999px;
}
.hr-toggle-btn {
  background: #f8fafc;
  border: 1px solid #cbd5e1;
  color: #1d4ed8;
  border-radius: 8px;
  padding: 5px 12px;
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
}

.hr-body {
  border-top: 1px solid #f1f5f9;
  padding: 14px 16px 16px;
}
.hr-formula {
  font-size: 11.5px;
  color: #64748b;
  margin-bottom: 12px;
}
.hr-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.85fr) minmax(280px, 1fr);
  gap: 16px;
}
@media (max-width: 960px) {
  .hr-grid { grid-template-columns: 1fr; }
}
.hr-bars {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
  margin-bottom: 12px;
}
.hr-bar-card {
  background: #f8fafc;
  border: 1px solid #e2e8f0;
  border-radius: 8px;
  padding: 10px 12px;
}
.hr-bar-top {
  display: flex;
  justify-content: space-between;
  font-size: 12px;
  color: #475569;
  margin-bottom: 6px;
}
.hr-track {
  height: 7px;
  background: #e2e8f0;
  border-radius: 999px;
  overflow: hidden;
}
.hr-fill {
  height: 100%;
  border-radius: 999px;
  transition: width 0.25s ease;
}

.hr-checks-wrap {
  background: #f8fafc;
  border: 1px solid #e2e8f0;
  border-radius: 10px;
  padding: 10px 12px;
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.hr-checks-head { font-size: 12px; font-weight: 700; color: #0f172a; margin-bottom: 2px; }
.hr-check-row {
  background: #ffffff;
  border-radius: 8px;
  padding: 7px 10px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
}
.hr-check-left { display: flex; align-items: flex-start; gap: 8px; }
.hr-ck-status {
  font-size: 11px;
  font-weight: 700;
  padding: 2px 7px;
  border-radius: 999px;
  white-space: nowrap;
}
.hr-ck-status.st-pass { background: #dcfce7; color: #166534; }
.hr-ck-status.st-warn { background: #fef3c7; color: #92400e; }
.hr-ck-status.st-fail { background: #fee2e2; color: #b91c1c; }
.hr-ck-dim {
  font-size: 11px;
  background: #f1f5f9;
  color: #475569;
  padding: 2px 6px;
  border-radius: 6px;
  white-space: nowrap;
}
.hr-ck-label { font-size: 12px; font-weight: 600; color: #0f172a; }
.hr-ck-detail { font-size: 11.5px; color: #64748b; margin-top: 1px; }
.hr-ck-pts { font-size: 12px; white-space: nowrap; }
.hr-ck-pts.pts-pass { color: #059669; }
.hr-ck-pts.pts-warn { color: #d97706; }
.hr-ck-pts.pts-fail { color: #dc2626; }

.hr-right {
  background: #f8fafc;
  border: 1px solid #e2e8f0;
  border-radius: 10px;
  padding: 12px 14px;
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.hr-right-head { display: flex; justify-content: space-between; align-items: center; font-size: 13px; }
.hr-db-badge {
  font-size: 11px;
  font-weight: 600;
  background: #dbeafe;
  color: #1d4ed8;
  padding: 2px 8px;
  border-radius: 999px;
}
.hr-right-sub { font-size: 11px; color: #64748b; }
.hr-chart {
  background: #ffffff;
  border: 1px solid #e2e8f0;
  border-radius: 8px;
  padding: 14px 10px 8px;
  height: 150px;
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 8px;
}
.hr-bar-col {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
}
.hr-bar-num { font-size: 10.5px; font-weight: 700; color: #059669; }
.hr-bar-rect {
  width: 22px;
  background: #34d399;
  border-radius: 4px 4px 2px 2px;
}
.hr-bar-rect.today { background: #059669; }
.hr-bar-date { font-size: 10px; color: #64748b; }
.hr-chart-empty {
  background: #ffffff;
  border: 1px dashed #cbd5e1;
  border-radius: 8px;
  padding: 36px 14px;
  text-align: center;
  font-size: 12px;
  color: #94a3b8;
}
.hr-mini-kpis {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px;
}
.hr-mini-kpi {
  background: #ffffff;
  border: 1px solid #e2e8f0;
  border-radius: 8px;
  padding: 7px 9px;
}
.mk-lbl { font-size: 10.5px; color: #64748b; }
.mk-val { font-size: 13px; font-weight: 700; color: #0f172a; margin-top: 2px; }
</style>
