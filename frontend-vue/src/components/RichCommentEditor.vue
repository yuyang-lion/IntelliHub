<template>
  <div class="rc-wrap" :class="{ focused }">
    <div class="rc-toolbar">
      <div class="rc-tools">
        <button type="button" class="rc-btn" title="加粗" @mousedown.prevent="exec('bold')"><b>B</b></button>
        <button type="button" class="rc-btn" title="斜体" @mousedown.prevent="exec('italic')"><i>I</i></button>
        <button type="button" class="rc-btn" title="下划线" @mousedown.prevent="exec('underline')"><u>U</u></button>
        <span class="rc-sep"></span>
        <button type="button" class="rc-btn" title="无序列表" @mousedown.prevent="exec('insertUnorderedList')">• 列表</button>
        <button type="button" class="rc-btn" title="有序列表" @mousedown.prevent="exec('insertOrderedList')">1. 编号</button>
        <span class="rc-sep"></span>
        <button type="button" class="rc-btn" title="重点标红" style="color:#dc2626" @mousedown.prevent="exec('foreColor', '#dc2626')">A</button>
        <button type="button" class="rc-btn" title="蓝色标注" style="color:#2563eb" @mousedown.prevent="exec('foreColor', '#2563eb')">A</button>
        <button type="button" class="rc-btn" title="清除格式" @mousedown.prevent="exec('removeFormat')">清除</button>
      </div>
    </div>
    <div
      ref="editorRef"
      class="rc-editor"
      contenteditable="true"
      :data-placeholder="placeholder"
      @focus="focused = true"
      @blur="focused = false"
      @input="onInput"
    ></div>
    <div class="rc-footer">
      <div class="rc-quick">
        <button v-for="q in quickPhrases" :key="q" type="button" class="rc-chip" @mousedown.prevent="insertPhrase(q)">+ {{ q }}</button>
      </div>
      <span class="rc-count">{{ plainLength }} 字</span>
    </div>
  </div>
</template>

<script setup>
import { ref, watch, onMounted } from "vue";

const props = defineProps({
  modelValue: { type: String, default: "" },
  placeholder: { type: String, default: "填写审批意见（支持加粗、列表、标红等富文本格式）..." },
});
const emit = defineEmits(["update:modelValue"]);

const editorRef = ref(null);
const focused = ref(false);
const plainLength = ref(0);
const quickPhrases = ["同意，符合规范", "请补充安全说明", "请核对权限范围"];

function syncFromModel(val) {
  if (!editorRef.value) return;
  if (editorRef.value.innerHTML !== (val || "")) {
    editorRef.value.innerHTML = val || "";
  }
  plainLength.value = (editorRef.value.innerText || "").trim().length;
}

function onInput() {
  if (!editorRef.value) return;
  const text = (editorRef.value.innerText || "").trim();
  plainLength.value = text.length;
  emit("update:modelValue", text ? editorRef.value.innerHTML : "");
}

function exec(cmd, value = null) {
  editorRef.value?.focus();
  document.execCommand(cmd, false, value);
  onInput();
}

function insertPhrase(text) {
  editorRef.value?.focus();
  document.execCommand("insertText", false, text);
  onInput();
}

watch(() => props.modelValue, (v) => syncFromModel(v));
onMounted(() => syncFromModel(props.modelValue));
</script>

<style scoped>
.rc-wrap { border:1px solid #d1d5db; border-radius:8px; background:#fff; overflow:hidden; margin-bottom:10px; transition:border-color 0.15s, box-shadow 0.15s; }
.rc-wrap.focused { border-color:#3b82f6; box-shadow:0 0 0 2px rgba(59,130,246,0.16); }
.rc-toolbar { display:flex; align-items:center; justify-content:space-between; padding:5px 8px; background:#f8fafc; border-bottom:1px solid #e5e7eb; }
.rc-tools { display:flex; align-items:center; gap:3px; flex-wrap:wrap; }
.rc-btn { border:none; background:transparent; color:#374151; font-size:11.5px; padding:3px 6px; border-radius:4px; cursor:pointer; line-height:1.2; }
.rc-btn:hover { background:#e5e7eb; color:#111827; }
.rc-sep { width:1px; height:14px; background:#d1d5db; margin:0 3px; }
.rc-editor { min-height:76px; max-height:150px; overflow-y:auto; padding:8px 10px; font-size:12px; line-height:1.55; color:#111827; outline:none; word-break:break-word; }
.rc-editor:empty::before { content:attr(data-placeholder); color:#9ca3af; pointer-events:none; }
.rc-editor :deep(ul), .rc-editor :deep(ol) { padding-left:18px; margin:4px 0; }
.rc-footer { display:flex; align-items:center; justify-content:space-between; gap:6px; padding:5px 8px; background:#fafafa; border-top:1px solid #f1f5f9; flex-wrap:wrap; }
.rc-quick { display:flex; gap:4px; flex-wrap:wrap; }
.rc-chip { border:1px solid #e5e7eb; background:#fff; color:#4b5563; font-size:10.5px; padding:2px 6px; border-radius:999px; cursor:pointer; }
.rc-chip:hover { border-color:#93c5fd; color:#1d4ed8; background:#eff6ff; }
.rc-count { font-size:10.5px; color:#9ca3af; white-space:nowrap; }
</style>
