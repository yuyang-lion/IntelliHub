<template>
  <span class="secret-field" :class="{ compact }">
    <code class="secret-code" :style="codeStyle">{{ shownValue }}</code>
    <button
      v-if="raw"
      type="button"
      class="secret-icon-btn"
      :title="revealed ? '隐藏明文' : '显示明文'"
      :aria-label="revealed ? '隐藏明文' : '显示明文'"
      @click.stop="revealed = !revealed"
    >
      <!-- Eye Off -->
      <svg v-if="revealed" width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
        <path d="M17.94 17.94A10.07 10.07 0 0 1 12 20c-7 0-11-8-11-8a18.45 18.45 0 0 1 5.06-5.94" />
        <path d="M9.9 4.24A9.12 9.12 0 0 1 12 4c7 0 11 8 11 8a18.5 18.5 0 0 1-2.16 3.19" />
        <line x1="1" y1="1" x2="23" y2="23" />
      </svg>
      <!-- Eye On -->
      <svg v-else width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
        <path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z" />
        <circle cx="12" cy="12" r="3" />
      </svg>
    </button>
    <button
      v-if="copyValue"
      type="button"
      class="secret-icon-btn"
      :class="{ copied }"
      :title="copied ? '已复制' : '复制密钥'"
      :aria-label="copied ? '已复制' : '复制密钥'"
      @click.stop="doCopy"
    >
      <!-- Check -->
      <svg v-if="copied" width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round">
        <polyline points="20 6 9 17 4 12" />
      </svg>
      <!-- Copy -->
      <svg v-else width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
        <rect x="9" y="9" width="13" height="13" rx="2" ry="2" />
        <path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1" />
      </svg>
    </button>
  </span>
</template>

<script setup>
import { ref, computed } from "vue";
import { toast } from "../api.js";

const props = defineProps({
  masked: { type: String, default: "" },
  raw: { type: String, default: "" },
  compact: { type: Boolean, default: false },
  color: { type: String, default: "" },
});

const revealed = ref(false);
const copied = ref(false);

const shownValue = computed(() => (revealed.value && props.raw ? props.raw : props.masked || props.raw || "-"));
const copyValue = computed(() => props.raw || props.masked || "");
const codeStyle = computed(() => (props.color ? { color: props.color } : {}));

function doCopy() {
  if (!copyValue.value) return;
  navigator.clipboard?.writeText(copyValue.value);
  copied.value = true;
  toast("✓ 密钥已复制到剪贴板");
  setTimeout(() => {
    copied.value = false;
  }, 1500);
}
</script>

<style scoped>
.secret-field {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  max-width: 100%;
  vertical-align: middle;
}
.secret-code {
  word-break: break-all;
}
.secret-field.compact .secret-code {
  font-size: 11px;
}
.secret-icon-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 24px;
  height: 24px;
  padding: 0;
  border-radius: 6px;
  border: 1px solid #e2e8f0;
  background: #ffffff;
  color: #475569;
  cursor: pointer;
  flex-shrink: 0;
  transition: all 0.14s ease;
}
.secret-field.compact .secret-icon-btn {
  width: 20px;
  height: 20px;
}
.secret-icon-btn:hover {
  border-color: #1677ff;
  color: #1677ff;
  background: #eff6ff;
}
.secret-icon-btn.copied {
  border-color: #10b981;
  color: #059669;
  background: #ecfdf5;
}
</style>
