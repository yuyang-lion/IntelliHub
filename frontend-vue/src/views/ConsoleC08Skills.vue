<template>
  <ConsoleShell>
    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:18px">
      <h2 style="font-size:20px">C08 Skill 连接器管控管理（SKILL.md 标准规范）</h2>
      <button class="btn btn-violet" @click="showAdd = true">+ 发布新 Skill</button>
    </div>
    <div class="card">
      <table class="data-table">
        <thead><tr><th>Skill 编码</th><th>名称与 Slug</th><th>分类</th><th>版本</th><th>安装 / 收藏</th><th>状态</th><th>操作</th></tr></thead>
        <tbody>
          <tr v-for="s in items" :key="s.skillCode">
            <td><code>{{ s.skillCode }}</code></td>
            <td><strong>{{ s.nameCn }}</strong><div style="font-size:11px;color:#6d28d9"><code>{{ s.slug }}</code></div></td>
            <td>{{ s.categoryName }}</td>
            <td><code>{{ s.version }}</code></td>
            <td>⬇ {{ s.installs }} / ★ {{ s.stars }}</td>
            <td><span class="badge" :class="s.marketStatus === 'LISTED' ? 'badge-green' : 'badge-gray'">{{ s.marketStatus === 'LISTED' ? '已上架' : '未上架' }}</span></td>
            <td>
              <button class="btn-link" @click="act(s.skillCode, 'toggle-featured')">{{ s.featured ? '取消精选' : '设为精选' }}</button>
              <button class="btn-link" @click="act(s.skillCode, s.marketStatus === 'LISTED' ? 'unlist' : 'list')">{{ s.marketStatus === 'LISTED' ? '下架' : '上架' }}</button>
            </td>
          </tr>
        </tbody>
      </table>
    </div>

    <div v-if="showAdd" class="backdrop" @click.self="showAdd = false">
      <div class="modal">
        <h3 style="margin-bottom:12px">发布企业级 Skill 连接器</h3>
        <div class="form-group"><label class="form-label">* Skill 名称</label><input v-model="form.nameCn" class="form-input" placeholder="如：SQL 性能优化专家 Skill" /></div>
        <div class="form-group"><label class="form-label">* Slug (@org/name)</label><input v-model="form.slug" class="form-input" placeholder="@data/sql-optimizer" /></div>
        <div class="form-group"><label class="form-label">* 能力摘要</label><input v-model="form.summary" class="form-input" /></div>
        <div class="form-group"><label class="form-label">SKILL.md 正文</label><textarea v-model="form.skillMd" class="form-textarea" rows="4"></textarea></div>
        <div style="display:flex;justify-content:flex-end;gap:10px">
          <button class="btn btn-secondary" @click="showAdd = false">取消</button>
          <button class="btn btn-violet" @click="submitSkill">发布并上架</button>
        </div>
      </div>
    </div>
  </ConsoleShell>
</template>

<script setup>
import { ref, reactive, onMounted } from "vue";
import ConsoleShell from "../components/ConsoleShell.vue";
import { api, toast } from "../api.js";

const items = ref([]);
const showAdd = ref(false);
const form = reactive({ nameCn: "", slug: "", summary: "企业级标准 Agent Skill 技能包", skillMd: "---\nname: new-skill\n---\n# 执行步骤\n1. 分析需求并遵循企业规范。" });

async function load() {
  const r = await api("/api/v1/console/skills");
  items.value = r.items || [];
}
async function submitSkill() {
  const r = await api("/api/v1/console/skills", { method: "POST", body: form });
  showAdd.value = false;
  toast(r.message);
  await load();
}
async function act(code, a) {
  const r = await api(`/api/v1/console/skills/${code}/${a}`, { method: "POST" });
  toast(r.message);
  await load();
}
onMounted(load);
</script>
