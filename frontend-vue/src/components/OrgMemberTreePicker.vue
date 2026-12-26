<template>
  <div v-if="open" class="omp-backdrop" @click.self="$emit('close')">
    <div class="omp-modal">
      <div class="omp-head">
        <div>
          <h3 class="omp-title">从组织架构添加成员 · {{ roleName }}</h3>
          <p class="omp-sub">展开组织树勾选人员，或按部门一键全选（已离职账号自动隐藏）</p>
        </div>
        <button type="button" class="omp-close" @click="$emit('close')">✕</button>
      </div>

      <div class="omp-dual">
        <!-- 左栏：搜索 + 多级组织树 + 成员多选 -->
        <div class="omp-left">
          <div class="omp-search-wrap">
            <input
              v-model="keyword"
              class="omp-search"
              placeholder="搜索部门名称、成员姓名或工号..."
            />
          </div>

          <div class="omp-tree">
            <template v-for="node in visibleTreeRows" :key="node.rowKey">
              <!-- 组织节点行 -->
              <div
                v-if="node.kind === 'ORG'"
                class="omp-org-row"
                :style="{ paddingLeft: (8 + node.depth * 18) + 'px' }"
                @click="toggleExpand(node.orgId)"
              >
                <div class="omp-org-left">
                  <span class="omp-chevron">{{ isExpanded(node.orgId) ? '▾' : '▸' }}</span>
                  <span class="omp-org-ico">{{ node.icon }}</span>
                  <span class="omp-org-name">{{ node.orgName }}</span>
                  <span class="omp-org-cnt">({{ node.totalMembers }}人)</span>
                </div>
                <button
                  v-if="node.selectableIds.length > 0"
                  type="button"
                  class="omp-org-toggle"
                  @click.stop="toggleOrgSelection(node.selectableIds)"
                >
                  {{ isOrgAllSelected(node.selectableIds) ? '取消全选' : '全选' }}
                </button>
                <span v-else class="omp-org-empty-cnt">{{ node.totalMembers }}人</span>
              </div>

              <!-- 成员节点行 -->
              <label
                v-else
                class="omp-user-row"
                :class="{
                  selected: selectedSet.has(node.user.userId),
                  disabled: node.alreadyIn || Boolean(node.blockedBy),
                  blocked: Boolean(node.blockedBy)
                }"
                :style="{ paddingLeft: (26 + node.depth * 18) + 'px' }"
                :title="node.blockedBy ? node.blockedBy.message : (node.warnedBy ? node.warnedBy.message : '')"
              >
                <div class="omp-user-left">
                  <input
                    type="checkbox"
                    :checked="node.alreadyIn || selectedSet.has(node.user.userId)"
                    :disabled="node.alreadyIn || Boolean(node.blockedBy)"
                    @change="toggleUser(node.user.userId)"
                  />
                  <span class="omp-user-name">{{ node.user.name }}</span>
                  <span class="omp-user-emp">{{ node.user.empNo }}</span>
                </div>
                <span v-if="node.alreadyIn" class="omp-pill neutral">已在本角色</span>
                <span v-else-if="node.blockedBy" class="omp-pill err">⛔ 互斥：{{ node.blockedBy.ruleName }}</span>
                <span v-else-if="node.warnedBy" class="omp-pill warn">⚠ {{ node.warnedBy.ruleName }}</span>
                <span v-else-if="selectedSet.has(node.user.userId)" class="omp-pill ok">✓ 已选</span>
              </label>
            </template>

            <div v-if="!visibleTreeRows.length" class="omp-empty">
              未找到匹配的组织或成员
            </div>
          </div>
        </div>

        <!-- 右栏：已选成员预览 + 告警提醒 -->
        <div class="omp-right">
          <div class="omp-right-head">
            <strong>已选成员 ({{ selectedUsers.length }})</strong>
            <button
              v-if="selectedUsers.length"
              type="button"
              class="omp-clear-btn"
              @click="selectedIds = []"
            >
              清空
            </button>
          </div>

          <div class="omp-selected-list">
            <div v-for="u in selectedUsers" :key="u.userId" class="omp-chip">
              <div style="min-width:0">
                <div class="omp-chip-name">{{ u.name }}</div>
                <div class="omp-chip-sub">{{ u.empNo }} · {{ u.orgName || '未关联组织' }}</div>
              </div>
              <button type="button" class="omp-chip-x" @click="toggleUser(u.userId)">✕</button>
            </div>
            <div v-if="!selectedUsers.length" class="omp-empty" style="padding:36px 12px">
              请在左侧组织树中勾选要加入角色的成员
            </div>
          </div>

          <div v-if="selectedWarnings.length" class="omp-warn-box">
            <div class="omp-warn-title">⚠ 互斥告警提示（{{ selectedWarnings.length }} 人）</div>
            <div v-for="w in selectedWarnings" :key="w.userId" class="omp-warn-item">
              <strong>{{ w.name }}</strong>：{{ w.message }}
            </div>
          </div>
        </div>
      </div>

      <div class="omp-foot">
        <span class="omp-foot-tip">支持跨部门批量勾选 · 互斥拦截项已自动禁用</span>
        <div style="display:flex;gap:10px">
          <button type="button" class="omp-btn ghost" @click="$emit('close')">取消</button>
          <button
            type="button"
            class="omp-btn primary"
            :disabled="!selectedIds.length || submitting"
            @click="submit"
          >
            {{ submitting ? '正在添加...' : `确认添加 (${selectedIds.length} 人)` }}
          </button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, watch } from "vue";

const props = defineProps({
  open: { type: Boolean, default: false },
  roleCode: { type: String, default: "" },
  roleName: { type: String, default: "" },
  existingMemberIds: { type: Array, default: () => [] },
  orgUnits: { type: Array, default: () => [] },
  users: { type: Array, default: () => [] },
  sodRules: { type: Array, default: () => [] },
  submitting: { type: Boolean, default: false },
});

const emit = defineEmits(["close", "confirm"]);

const keyword = ref("");
const selectedIds = ref([]);
const expandedMap = ref({});

watch(
  () => props.open,
  (val) => {
    if (val) {
      keyword.value = "";
      selectedIds.value = [];
      const init = {};
      for (const o of props.orgUnits) {
        const depth = orgDepth(o);
        init[o.orgId] = depth <= 1; // expand top 2 levels by default
      }
      init.__UNASSIGNED__ = false;
      expandedMap.value = init;
    }
  }
);

const existingSet = computed(() => new Set(props.existingMemberIds || []));
const selectedSet = computed(() => new Set(selectedIds.value));

const activeUsers = computed(() =>
  (props.users || []).filter((u) => u.status !== "RESIGNED" && u.status !== "CLOSED")
);

function orgDepth(o) {
  const parts = String(o.orgPath || "").split("/").filter(Boolean);
  return Math.max(0, parts.length - 1);
}

function evaluateUserSod(u) {
  const nextRoles = Array.from(new Set([...(u.roles || []), props.roleCode]));
  let blockedBy = null;
  let warnedBy = null;
  for (const s of props.sodRules || []) {
    if (!s.enabled || s.ruleType !== "ROLE_CONFLICT") continue;
    const left = s.leftRoles || [];
    const right = s.rightRoles || [];
    if (!left.length || !right.length) continue;
    const hitLeft = left.some((c) => nextRoles.includes(c));
    const hitRight = right.some((c) => nextRoles.includes(c));
    if (hitLeft && hitRight) {
      const info = {
        ruleId: s.id,
        ruleName: s.name,
        message: `命中规则「${s.name}」：与已有角色互斥`,
      };
      if (s.action === "BLOCK" && !blockedBy) blockedBy = info;
      else if (s.action !== "BLOCK" && !warnedBy) warnedBy = info;
    }
  }
  return { blockedBy, warnedBy };
}

const treeRoots = computed(() => {
  const byId = new Map();
  const orgList = [...(props.orgUnits || [])].sort((a, b) =>
    String(a.orgPath || a.orgCode || "").localeCompare(String(b.orgPath || b.orgCode || ""))
  );
  for (const o of orgList) {
    byId.set(o.orgId, {
      orgId: o.orgId,
      orgName: o.orgName,
      orgCode: o.orgCode,
      parentId: o.parentId || "",
      depth: orgDepth(o),
      children: [],
      directUsers: [],
    });
  }
  const roots = [];
  for (const node of byId.values()) {
    if (node.parentId && byId.has(node.parentId)) {
      byId.get(node.parentId).children.push(node);
    } else {
      roots.push(node);
    }
  }
  const unassigned = [];
  for (const u of activeUsers.value) {
    if (u.orgId && byId.has(u.orgId)) {
      byId.get(u.orgId).directUsers.push(u);
    } else {
      unassigned.push(u);
    }
  }
  if (unassigned.length > 0) {
    roots.push({
      orgId: "__UNASSIGNED__",
      orgName: "未关联组织",
      orgCode: "",
      parentId: "",
      depth: 0,
      children: [],
      directUsers: unassigned,
    });
  }
  return roots;
});

function collectSubtreeInfo(node) {
  let totalMembers = node.directUsers.length;
  const selectableIds = [];
  for (const u of node.directUsers) {
    if (!existingSet.value.has(u.userId) && !evaluateUserSod(u).blockedBy) {
      selectableIds.push(u.userId);
    }
  }
  for (const ch of node.children) {
    const sub = collectSubtreeInfo(ch);
    totalMembers += sub.totalMembers;
    selectableIds.push(...sub.selectableIds);
  }
  return { totalMembers, selectableIds };
}

function isExpanded(orgId) {
  if (keyword.value.trim()) return true;
  return Boolean(expandedMap.value[orgId]);
}

function toggleExpand(orgId) {
  expandedMap.value = { ...expandedMap.value, [orgId]: !expandedMap.value[orgId] };
}

const visibleTreeRows = computed(() => {
  const kw = keyword.value.trim().toLowerCase();
  const rows = [];

  function walk(node, ancestorMatched = false) {
    const orgMatches =
      !kw ||
      ancestorMatched ||
      String(node.orgName || "").toLowerCase().includes(kw) ||
      String(node.orgCode || "").toLowerCase().includes(kw);

    const matchedUsers = node.directUsers.filter((u) => {
      if (!kw || orgMatches) return true;
      return (
        String(u.name || "").toLowerCase().includes(kw) ||
        String(u.empNo || "").toLowerCase().includes(kw) ||
        String(u.master4aId || "").toLowerCase().includes(kw)
      );
    });

    const childRows = [];
    for (const ch of node.children) {
      const subRows = [];
      const prevLen = rows.length;
      // Collect child rows via recursive helper
      subRows.push(...collectRows(ch, orgMatches));
      if (subRows.length) childRows.push(...subRows);
      void prevLen;
    }

    if (kw && !orgMatches && !matchedUsers.length && !childRows.length) {
      return [];
    }

    const subInfo = collectSubtreeInfo(node);
    const out = [
      {
        kind: "ORG",
        rowKey: "org_" + node.orgId,
        orgId: node.orgId,
        orgName: node.orgName,
        depth: node.depth,
        icon: node.orgId === "__UNASSIGNED__" ? "📂" : node.depth === 0 ? "🏢" : node.depth === 1 ? "🏛" : "👥",
        totalMembers: subInfo.totalMembers,
        selectableIds: subInfo.selectableIds,
      },
    ];

    if (isExpanded(node.orgId)) {
      for (const u of matchedUsers) {
        const { blockedBy, warnedBy } = evaluateUserSod(u);
        out.push({
          kind: "USER",
          rowKey: "u_" + u.userId,
          depth: node.depth,
          user: u,
          alreadyIn: existingSet.value.has(u.userId),
          blockedBy,
          warnedBy,
        });
      }
      out.push(...childRows);
    }
    return out;
  }

  function collectRows(node, ancestorMatched) {
    return walk(node, ancestorMatched);
  }

  for (const r of treeRoots.value) {
    rows.push(...collectRows(r, false));
  }
  return rows;
});

function toggleUser(uid) {
  if (selectedSet.value.has(uid)) {
    selectedIds.value = selectedIds.value.filter((x) => x !== uid);
  } else {
    selectedIds.value = [...selectedIds.value, uid];
  }
}

function isOrgAllSelected(ids) {
  return ids.length > 0 && ids.every((id) => selectedSet.value.has(id));
}

function toggleOrgSelection(ids) {
  const set = new Set(selectedIds.value);
  if (isOrgAllSelected(ids)) {
    ids.forEach((id) => set.delete(id));
  } else {
    ids.forEach((id) => set.add(id));
  }
  selectedIds.value = Array.from(set);
}

const selectedUsers = computed(() =>
  selectedIds.value
    .map((id) => activeUsers.value.find((u) => u.userId === id))
    .filter(Boolean)
);

const selectedWarnings = computed(() => {
  const out = [];
  for (const u of selectedUsers.value) {
    const { warnedBy } = evaluateUserSod(u);
    if (warnedBy) {
      out.push({ userId: u.userId, name: u.name, message: warnedBy.message });
    }
  }
  return out;
});

function submit() {
  if (!selectedIds.value.length) return;
  emit("confirm", [...selectedIds.value]);
}
</script>

<style scoped>
.omp-backdrop {
  position: fixed;
  inset: 0;
  background: rgba(15, 23, 42, 0.45);
  z-index: 260;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 16px;
}
.omp-modal {
  width: 840px;
  max-width: 96vw;
  max-height: 90dvh;
  background: #ffffff;
  border-radius: 12px;
  box-shadow: 0 20px 48px rgba(15, 23, 42, 0.22);
  display: flex;
  flex-direction: column;
  overflow: hidden;
}
.omp-head {
  padding: 18px 22px 14px;
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  border-bottom: 1px solid #f1f5f9;
}
.omp-title {
  margin: 0;
  font-size: 16px;
  font-weight: 700;
  color: #0f172a;
}
.omp-sub {
  margin: 3px 0 0;
  font-size: 12px;
  color: #64748b;
}
.omp-close {
  border: none;
  background: none;
  font-size: 16px;
  color: #64748b;
  cursor: pointer;
  padding: 4px 6px;
  border-radius: 6px;
}
.omp-close:hover {
  background: #f1f5f9;
  color: #0f172a;
}
.omp-dual {
  display: grid;
  grid-template-columns: 1.55fr 1fr;
  flex: 1;
  min-height: 360px;
  max-height: 520px;
  overflow: hidden;
}
.omp-left {
  display: flex;
  flex-direction: column;
  border-right: 1px solid #e2e8f0;
  overflow: hidden;
}
.omp-search-wrap {
  padding: 12px 14px 8px;
}
.omp-search {
  width: 100%;
  box-sizing: border-box;
  border: 1px solid #cbd5e1;
  border-radius: 8px;
  padding: 7px 11px;
  font-size: 12.5px;
  background: #f8fafc;
  color: #0f172a;
}
.omp-search:focus {
  outline: none;
  background: #ffffff;
  border-color: #2563eb;
}
.omp-tree {
  flex: 1;
  overflow-y: auto;
  padding: 4px 10px 14px;
}
.omp-org-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
  padding: 6px 8px;
  border-radius: 6px;
  cursor: pointer;
  font-size: 12.5px;
  color: #0f172a;
  background: #f8fafc;
  margin-bottom: 3px;
}
.omp-org-row:hover {
  background: #f1f5f9;
}
.omp-org-left {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
}
.omp-chevron {
  width: 12px;
  font-size: 11px;
  color: #64748b;
}
.omp-org-name {
  font-weight: 600;
}
.omp-org-cnt {
  font-size: 11.5px;
  color: #64748b;
}
.omp-org-toggle {
  border: none;
  background: none;
  color: #2563eb;
  font-size: 11.5px;
  font-weight: 500;
  cursor: pointer;
  padding: 0 4px;
  flex-shrink: 0;
}
.omp-org-toggle:hover {
  text-decoration: underline;
}
.omp-org-empty-cnt {
  font-size: 11px;
  color: #94a3b8;
}
.omp-user-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
  padding: 6px 8px;
  border-radius: 6px;
  cursor: pointer;
  margin-bottom: 2px;
  font-size: 12.5px;
  border: 1px solid transparent;
}
.omp-user-row:hover:not(.disabled) {
  background: #f8fafc;
}
.omp-user-row.selected {
  background: #eff6ff;
  border-color: #bfdbfe;
}
.omp-user-row.disabled {
  cursor: not-allowed;
  opacity: 0.72;
}
.omp-user-row.blocked {
  background: #fff5f5;
}
.omp-user-left {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  min-width: 0;
}
.omp-user-name {
  font-weight: 600;
  color: #0f172a;
}
.omp-user-emp {
  font-size: 11.5px;
  color: #64748b;
}
.omp-pill {
  font-size: 11px;
  font-weight: 600;
  padding: 1px 7px;
  border-radius: 999px;
  white-space: nowrap;
  flex-shrink: 0;
}
.omp-pill.neutral {
  background: #f1f5f9;
  color: #64748b;
}
.omp-pill.err {
  background: #fef2f2;
  color: #dc2626;
}
.omp-pill.warn {
  background: #fef3c7;
  color: #b45309;
}
.omp-pill.ok {
  background: #ecfdf5;
  color: #047857;
}
.omp-right {
  display: flex;
  flex-direction: column;
  background: #fafbfd;
  overflow: hidden;
}
.omp-right-head {
  padding: 12px 14px 8px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-size: 12.5px;
  color: #0f172a;
}
.omp-clear-btn {
  border: none;
  background: none;
  color: #64748b;
  font-size: 12px;
  cursor: pointer;
}
.omp-clear-btn:hover {
  color: #dc2626;
}
.omp-selected-list {
  flex: 1;
  overflow-y: auto;
  padding: 4px 14px 12px;
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.omp-chip {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 8px;
  padding: 8px 10px;
  background: #ffffff;
  border: 1px solid #e2e8f0;
  border-radius: 8px;
}
.omp-chip-name {
  font-size: 12.5px;
  font-weight: 600;
  color: #0f172a;
}
.omp-chip-sub {
  font-size: 11px;
  color: #64748b;
  margin-top: 2px;
}
.omp-chip-x {
  border: none;
  background: none;
  color: #94a3b8;
  cursor: pointer;
  font-size: 12px;
  padding: 2px 4px;
}
.omp-chip-x:hover {
  color: #dc2626;
}
.omp-warn-box {
  margin: 0 14px 12px;
  padding: 9px 11px;
  background: #fffbeb;
  border: 1px solid #fde68a;
  border-radius: 8px;
  font-size: 11.5px;
  color: #92400e;
}
.omp-warn-title {
  font-weight: 700;
  color: #b45309;
  margin-bottom: 4px;
}
.omp-warn-item {
  line-height: 1.45;
}
.omp-empty {
  text-align: center;
  padding: 24px 12px;
  font-size: 12.5px;
  color: #94a3b8;
}
.omp-foot {
  padding: 12px 22px;
  border-top: 1px solid #e2e8f0;
  background: #ffffff;
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
}
.omp-foot-tip {
  font-size: 12px;
  color: #64748b;
}
.omp-btn {
  height: 34px;
  padding: 0 16px;
  border-radius: 8px;
  font-size: 12.5px;
  font-weight: 600;
  cursor: pointer;
  border: 1px solid transparent;
}
.omp-btn.ghost {
  background: #ffffff;
  border-color: #cbd5e1;
  color: #334155;
}
.omp-btn.primary {
  background: #2563eb;
  color: #ffffff;
}
.omp-btn.primary:disabled {
  opacity: 0.45;
  cursor: not-allowed;
}
</style>
