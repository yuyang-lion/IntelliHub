<template>
  <div ref="rootRef" class="ih-lang-wrap">
    <button
      type="button"
      class="ih-lang-trigger"
      :class="{ open }"
      :aria-expanded="open"
      aria-haspopup="listbox"
      title="选择界面语言 / Language"
      @click.stop="open = !open"
    >
      <svg class="ih-lang-globe" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round">
        <circle cx="12" cy="12" r="9.5" />
        <path d="M2.5 12h19" />
        <path d="M12 2.5c2.6 2.6 4 6 4 9.5s-1.4 6.9-4 9.5c-2.6-2.6-4-6-4-9.5s1.4-6.9 4-9.5Z" />
      </svg>
      <span class="ih-lang-current">{{ currentItem.navShort }}</span>
      <svg class="ih-lang-chev" :class="{ rotated: open }" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
        <path d="m6 9 6 6 6-6" />
      </svg>
    </button>

    <Transition name="ih-pop">
      <div v-if="open" class="ih-lang-popover" role="listbox">
        <div class="ih-lang-header">选择界面语言 / Language</div>
        <button
          type="button"
          class="ih-lang-item"
          :class="{ active: localeMode === 'auto' }"
          role="option"
          :aria-selected="localeMode === 'auto'"
          @click="pick('auto')"
        >
          <div class="ih-lang-item-left">
            <span class="ih-lang-badge" :class="{ active: localeMode === 'auto' }">AUTO</span>
            <div class="ih-lang-names">
              <span class="ih-lang-native">自动跟随系统 / Auto</span>
              <span class="ih-lang-en">OS · Browser · Server</span>
            </div>
          </div>
          <svg
            v-if="localeMode === 'auto'"
            class="ih-lang-check"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            stroke-width="2.5"
            stroke-linecap="round"
            stroke-linejoin="round"
          >
            <path d="M20 6 9 17l-5-5" />
          </svg>
        </button>
        <div class="ih-lang-divider"></div>
        <button
          v-for="loc in SUPPORTED_LOCALES"
          :key="loc.code"
          type="button"
          class="ih-lang-item"
          :class="{ active: localeMode === 'manual' && loc.code === currentLocale }"
          role="option"
          :aria-selected="localeMode === 'manual' && loc.code === currentLocale"
          @click="pick(loc.code)"
        >
          <div class="ih-lang-item-left">
            <span class="ih-lang-badge" :class="{ active: localeMode === 'manual' && loc.code === currentLocale }">{{ loc.short }}</span>
            <div class="ih-lang-names">
              <span class="ih-lang-native">{{ loc.label }}</span>
              <span class="ih-lang-en">{{ loc.enName }}</span>
            </div>
          </div>
          <svg
            v-if="localeMode === 'manual' && loc.code === currentLocale"
            class="ih-lang-check"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            stroke-width="2.5"
            stroke-linecap="round"
            stroke-linejoin="round"
          >
            <path d="M20 6 9 17l-5-5" />
          </svg>
        </button>
      </div>
    </Transition>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onBeforeUnmount } from "vue";
import { currentLocale, localeMode, setLocale, SUPPORTED_LOCALES } from "../i18n.js";

const open = ref(false);
const rootRef = ref(null);

const currentItem = computed(
  () => SUPPORTED_LOCALES.find((l) => l.code === currentLocale.value) || SUPPORTED_LOCALES[0]
);

function pick(code) {
  setLocale(code);
  open.value = false;
}

function onDocClick(e) {
  if (open.value && rootRef.value && !rootRef.value.contains(e.target)) {
    open.value = false;
  }
}

function onKeyDown(e) {
  if (e.key === "Escape" && open.value) {
    open.value = false;
  }
}

onMounted(() => {
  document.addEventListener("click", onDocClick);
  document.addEventListener("keydown", onKeyDown);
});

onBeforeUnmount(() => {
  document.removeEventListener("click", onDocClick);
  document.removeEventListener("keydown", onKeyDown);
});
</script>

<style scoped>
.ih-lang-wrap {
  position: relative;
  display: inline-flex;
  align-items: center;
}

.ih-lang-trigger {
  height: 30px;
  padding: 0 10px;
  border-radius: 8px;
  border: 1px solid #e2e8f0;
  background: #ffffff;
  color: #334155;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 12.5px;
  font-weight: 500;
  cursor: pointer;
  white-space: nowrap;
  transition: border-color 0.15s ease, background-color 0.15s ease, color 0.15s ease, box-shadow 0.15s ease;
}

.ih-lang-trigger:hover,
.ih-lang-trigger.open {
  border-color: #1677ff;
  background: #eff6ff;
  color: #1d4ed8;
}

.ih-lang-globe {
  width: 14px;
  height: 14px;
  flex-shrink: 0;
  opacity: 0.85;
}

.ih-lang-current {
  line-height: 1;
}

.ih-lang-chev {
  width: 12px;
  height: 12px;
  flex-shrink: 0;
  color: #64748b;
  transition: transform 0.16s ease;
}

.ih-lang-chev.rotated {
  transform: rotate(180deg);
  color: #1677ff;
}

.ih-lang-popover {
  position: absolute;
  right: 0;
  top: 38px;
  width: 228px;
  background: #ffffff;
  border: 1px solid #e2e8f0;
  border-radius: 12px;
  box-shadow: 0 12px 32px rgba(15, 23, 42, 0.14), 0 2px 6px rgba(15, 23, 42, 0.05);
  padding: 6px;
  z-index: 260;
}

.ih-lang-header {
  font-size: 11px;
  font-weight: 600;
  color: #94a3b8;
  padding: 5px 9px 7px;
  border-bottom: 1px solid #f1f5f9;
  margin-bottom: 4px;
}

.ih-lang-divider {
  height: 1px;
  background: #f1f5f9;
  margin: 4px 6px;
}

.ih-lang-item {
  width: 100%;
  border: none;
  background: transparent;
  border-radius: 8px;
  padding: 7px 9px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  cursor: pointer;
  text-align: left;
  transition: background-color 0.12s ease;
}

.ih-lang-item:hover {
  background: #f8fafc;
}

.ih-lang-item.active {
  background: #eff6ff;
}

.ih-lang-item-left {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.ih-lang-badge {
  min-width: 34px;
  padding: 0 5px;
  height: 20px;
  border-radius: 5px;
  background: #f1f5f9;
  border: 1px solid #e2e8f0;
  color: #64748b;
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 10.5px;
  font-weight: 700;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.ih-lang-badge.active {
  background: #1677ff;
  border-color: #1677ff;
  color: #ffffff;
}

.ih-lang-names {
  display: flex;
  flex-direction: column;
  min-width: 0;
}

.ih-lang-native {
  font-size: 12.5px;
  font-weight: 500;
  color: #0f172a;
  line-height: 1.25;
}

.ih-lang-item.active .ih-lang-native {
  color: #1d4ed8;
  font-weight: 700;
}

.ih-lang-en {
  font-size: 10.5px;
  color: #94a3b8;
  line-height: 1.2;
}

.ih-lang-check {
  width: 14px;
  height: 14px;
  color: #1677ff;
  flex-shrink: 0;
}

.ih-pop-enter-active,
.ih-pop-leave-active {
  transition: opacity 0.14s ease, transform 0.14s cubic-bezier(0.16, 1, 0.3, 1);
  transform-origin: top right;
}

.ih-pop-enter-from,
.ih-pop-leave-to {
  opacity: 0;
  transform: translateY(-4px) scale(0.97);
}
</style>
