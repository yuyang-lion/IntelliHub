<template>
  <div v-if="total > 0" class="ih-pager" :class="{ 'ih-pager-compact': compact }">
    <div class="ih-pager-info">
      <span>共 <strong>{{ total }}</strong> 条</span>
      <span class="ih-pager-dot">·</span>
      <span>第 {{ currentPage }} / {{ totalPages }} 页</span>
    </div>

    <div class="ih-pager-controls">
      <select
        class="ih-pager-size"
        :value="pageSize"
        aria-label="每页显示条数"
        @change="onSizeChange($event)"
      >
        <option v-for="sz in pageSizes" :key="sz" :value="sz">{{ sz }} 条/页</option>
      </select>

      <div class="ih-pager-nav">
        <button
          type="button"
          class="ih-pager-btn"
          :disabled="currentPage <= 1"
          @click="goTo(currentPage - 1)"
        >
          上一页
        </button>

        <template v-for="(item, idx) in pageButtons" :key="idx">
          <span v-if="item === '...'" class="ih-pager-ellipsis">…</span>
          <button
            v-else
            type="button"
            class="ih-pager-btn ih-pager-num"
            :class="{ active: item === currentPage }"
            @click="goTo(item)"
          >
            {{ item }}
          </button>
        </template>

        <button
          type="button"
          class="ih-pager-btn"
          :disabled="currentPage >= totalPages"
          @click="goTo(currentPage + 1)"
        >
          下一页
        </button>
      </div>

      <div v-if="totalPages > 1" class="ih-pager-jump">
        <span>跳至</span>
        <input
          v-model="jumpInput"
          type="number"
          min="1"
          :max="totalPages"
          class="ih-pager-input"
          @keydown.enter="submitJump"
          @blur="submitJump"
        />
        <span>页</span>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed } from "vue";

const props = defineProps({
  total: { type: Number, default: 0 },
  page: { type: Number, default: 1 },
  pageSize: { type: Number, default: 10 },
  pageSizes: { type: Array, default: () => [10, 20, 50, 100] },
  compact: { type: Boolean, default: false },
});

const emit = defineEmits(["update:page", "update:pageSize"]);
const jumpInput = ref("");

const totalPages = computed(() => Math.max(1, Math.ceil((props.total || 0) / Math.max(1, props.pageSize || 10))));
const currentPage = computed(() => Math.min(Math.max(1, props.page || 1), totalPages.value));

const pageButtons = computed(() => {
  const tp = totalPages.value;
  const cp = currentPage.value;
  if (tp <= 7) {
    return Array.from({ length: tp }, (_, i) => i + 1);
  }
  const out = [1];
  if (cp > 3) out.push("...");
  const start = Math.max(2, cp - 1);
  const end = Math.min(tp - 1, cp + 1);
  for (let i = start; i <= end; i++) out.push(i);
  if (cp < tp - 2) out.push("...");
  out.push(tp);
  return out;
});

function goTo(p) {
  const next = Math.min(Math.max(1, Number(p) || 1), totalPages.value);
  if (next !== props.page) {
    emit("update:page", next);
  }
}

function onSizeChange(e) {
  const nextSize = Number(e.target.value) || 10;
  emit("update:pageSize", nextSize);
  emit("update:page", 1);
}

function submitJump() {
  if (!jumpInput.value && jumpInput.value !== 0) return;
  const val = parseInt(String(jumpInput.value), 10);
  if (!Number.isNaN(val)) {
    goTo(val);
  }
  jumpInput.value = "";
}
</script>

<style scoped>
.ih-pager {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px 14px;
  margin-top: 14px;
  padding-top: 12px;
  border-top: 1px solid #f1f5f9;
  font-size: 12.5px;
  color: #64748b;
}
.ih-pager-compact {
  margin-top: 10px;
  padding-top: 10px;
  font-size: 12px;
}
.ih-pager-info {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}
.ih-pager-info strong {
  color: #0f172a;
  font-weight: 600;
}
.ih-pager-dot {
  color: #cbd5e1;
}
.ih-pager-controls {
  display: inline-flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}
.ih-pager-size {
  height: 30px;
  padding: 0 8px;
  border: 1px solid #e2e8f0;
  border-radius: 6px;
  background: #ffffff;
  color: #334155;
  font-size: 12px;
  cursor: pointer;
}
.ih-pager-size:focus {
  outline: none;
  border-color: #2563eb;
}
.ih-pager-nav {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}
.ih-pager-btn {
  min-width: 30px;
  height: 30px;
  padding: 0 10px;
  border: 1px solid #e2e8f0;
  border-radius: 6px;
  background: #ffffff;
  color: #334155;
  font-size: 12px;
  font-weight: 500;
  cursor: pointer;
  transition: all 0.12s ease;
}
.ih-pager-num {
  padding: 0 8px;
}
.ih-pager-btn:hover:not(:disabled):not(.active) {
  border-color: #cbd5e1;
  background: #f8fafc;
  color: #0f172a;
}
.ih-pager-btn.active {
  border-color: #2563eb;
  background: #2563eb;
  color: #ffffff;
  font-weight: 600;
}
.ih-pager-btn:disabled {
  opacity: 0.45;
  cursor: not-allowed;
  background: #f8fafc;
}
.ih-pager-ellipsis {
  padding: 0 4px;
  color: #94a3b8;
}
.ih-pager-jump {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  margin-left: 2px;
}
.ih-pager-input {
  width: 46px;
  height: 30px;
  padding: 0 6px;
  border: 1px solid #e2e8f0;
  border-radius: 6px;
  text-align: center;
  font-size: 12px;
  color: #0f172a;
}
.ih-pager-input:focus {
  outline: none;
  border-color: #2563eb;
}
</style>
