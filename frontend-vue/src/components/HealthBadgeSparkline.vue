<template>
  <div v-if="score" class="hb-wrap" :class="'wrap-' + gradeLower" :title="tooltipText" @click.stop>
    <span class="hb-grade" :class="'grade-' + gradeLower">
      健康度 {{ score.overallGrade || "A" }} · {{ score.overallScore ?? 90 }}分
    </span>
    <template v-if="hasRealTrend">
      <svg v-if="points" class="hb-spark" viewBox="0 0 54 16" width="54" height="16" aria-label="近7日真实调用趋势">
        <polyline
          fill="none"
          :stroke="strokeColor"
          stroke-width="1.8"
          stroke-linecap="round"
          stroke-linejoin="round"
          :points="points"
        />
      </svg>
      <span class="hb-meta">7日 {{ score.calls7d }}次</span>
    </template>
    <span v-else class="hb-meta">近7日 0次 · 待观测</span>
  </div>
</template>

<script setup>
import { computed } from "vue";

const props = defineProps({
  score: { type: Object, default: null },
});

const gradeLower = computed(() => (props.score?.overallGrade || "A").toLowerCase());
const hasRealTrend = computed(() => Boolean(props.score?.hasRealTrend) && Number(props.score?.calls7d || 0) > 0);

const strokeColor = computed(() => {
  const g = props.score?.overallGrade || "A";
  if (g === "C") return "#dc2626";
  if (g === "B") return "#2563eb";
  return "#059669";
});

const points = computed(() => {
  const arr = props.score?.trend7d;
  if (!Array.isArray(arr) || arr.length < 2) return "";
  const min = Math.min(...arr);
  const max = Math.max(...arr);
  const span = Math.max(1, max - min);
  const stepX = 50 / (arr.length - 1);
  return arr
    .map((v, i) => {
      const x = 2 + i * stepX;
      const y = 13.5 - ((v - min) / span) * 11;
      return `${x.toFixed(1)},${y.toFixed(1)}`;
    })
    .join(" ");
});

const tooltipText = computed(() => {
  const s = props.score;
  if (!s) return "";
  return `综合健康度 ${s.overallGrade} (${s.overallScore}分)｜安全合规 ${s.securityScore} · 运行稳定 ${s.reliabilityScore} · 维护活跃 ${s.maintenanceScore}｜点击进入详情查看完整体检报告`;
});
</script>

<style scoped>
.hb-wrap {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  background: #f8fafc;
  border: 1px solid #e2e8f0;
  border-radius: 999px;
  padding: 3px 9px 3px 5px;
  font-size: 11px;
  line-height: 1;
}
.hb-wrap.wrap-a { background: #ecfdf5; border-color: #a7f3d0; }
.hb-wrap.wrap-b { background: #eff6ff; border-color: #bfdbfe; }
.hb-wrap.wrap-c { background: #fef2f2; border-color: #fecaca; }

.hb-grade {
  font-weight: 700;
  padding: 2px 6px;
  border-radius: 999px;
}
.hb-grade.grade-a { color: #059669; }
.hb-grade.grade-b { color: #2563eb; }
.hb-grade.grade-c { color: #dc2626; }
.hb-meta {
  color: #64748b;
  font-size: 11px;
  font-weight: 500;
  white-space: nowrap;
}
.hb-spark { display: block; flex-shrink: 0; }
</style>
