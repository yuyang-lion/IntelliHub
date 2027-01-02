<template>
  <ConsoleShell>
    <!-- ==================== 屏 1：四域评测基准总览 ==================== -->
    <div v-if="viewMode === 'LIST'" class="eb-page">
      <div class="eb-header">
        <div>
          <h2 class="eb-title">评测基准</h2>
          <p class="eb-sub">
            按资产类型自动切换专属评测模式（协议一致性 / Skill 增益与触发 / CLI 沙箱终态 / vMCP 净省 Token），支持资产强绑定、文件导入夹具与真实执行（LIVE）。
          </p>
        </div>
        <div class="eb-actions">
          <button v-if="canWrite" class="btn btn-secondary" :disabled="runningBatch || !suites.length" @click="runBatchAll">
            {{ runningBatch ? '批量运行中...' : '批量运行回归' }}
          </button>
          <button v-if="canWrite" class="btn btn-primary" @click="openCreateSuite()">+ 新建评测集</button>
        </div>
      </div>

      <!-- 4 项轻量 KPI -->
      <div class="eb-kpis">
        <div class="eb-kpi">
          <div class="eb-kpi-lbl">评测集总数</div>
          <div class="eb-kpi-val">{{ kpi.totalSuites || 0 }}</div>
          <div class="eb-kpi-sub">
            {{ kpi.typeCounts?.MCP || 0 }} MCP · {{ kpi.typeCounts?.SKILL || 0 }} Skill ·
            {{ kpi.typeCounts?.CLI || 0 }} CLI · {{ kpi.typeCounts?.VMCP || 0 }} vMCP
          </div>
        </div>
        <div class="eb-kpi">
          <div class="eb-kpi-lbl">基线平均得分</div>
          <div class="eb-kpi-val" style="color:#059669">{{ kpi.avgBaselineScore || 0 }}</div>
          <div class="eb-kpi-sub">覆盖四类 AI 能力资产</div>
        </div>
        <div class="eb-kpi">
          <div class="eb-kpi-lbl">近 7 日门禁阻断</div>
          <div class="eb-kpi-val" :style="{ color: (kpi.blockedRuns7d || 0) > 0 ? '#dc2626' : '#0f172a' }">
            {{ kpi.blockedRuns7d || 0 }}
          </div>
          <div class="eb-kpi-sub">退化与越权样本已拦截退回</div>
        </div>
        <div class="eb-kpi">
          <div class="eb-kpi-lbl">批次平均耗时</div>
          <div class="eb-kpi-val" style="color:#2563eb">{{ formatLatency(kpi.avgLatencyMs) }}</div>
          <div class="eb-kpi-sub">支持 LIVE 真实调用 · 高危零副作用</div>
        </div>
      </div>

      <!-- 4 资产类型胶囊筛选 + 搜索 -->
      <div class="eb-filter-bar">
        <div class="eb-pills">
          <button
            v-for="tab in typeTabs"
            :key="tab.value"
            class="eb-pill"
            :class="{ active: filterType === tab.value }"
            @click="filterType = tab.value; loadSuites()"
          >
            {{ tab.label }}
          </button>
        </div>
        <div style="display:flex;gap:8px;align-items:center">
          <input
            v-model="keyword"
            class="eb-search"
            placeholder="搜索评测集名称、绑定资产或编码..."
            @input="debouncedLoadSuites"
            @keyup.enter="loadSuites"
          />
          <button class="btn btn-secondary btn-sm" @click="loadSuites">搜索</button>
        </div>
      </div>

      <!-- 评测集表格 -->
      <div class="eb-card" style="padding:0;overflow:hidden">
        <table class="eb-table">
          <thead>
            <tr>
              <th>评测集 / 绑定资产</th>
              <th>类型</th>
              <th>快照</th>
              <th>域专属核心指标</th>
              <th>候选分（较基线）</th>
              <th>审批门禁</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-if="!suites.length">
              <td colspan="7" style="text-align:center;color:#94a3b8;padding:36px">
                暂无匹配的评测集，点击右上角「+ 新建评测集」选择插件并导入用例。
              </td>
            </tr>
            <tr v-for="s in suites" :key="s.suiteId">
              <td>
                <div style="display:flex;align-items:center;gap:6px;flex-wrap:wrap">
                  <span style="font-weight:600;color:#0f172a">{{ s.name }}</span>
                  <span class="eb-tag" :class="s.defaultExecutionMode === 'LIVE' ? 'tag-live' : 'tag-gray'">
                    {{ s.defaultExecutionMode === 'LIVE' ? '⚡ LIVE' : '🛡 演练' }}
                  </span>
                </div>
                <div style="font-size:12px;color:#64748b;margin-top:2px">
                  {{ s.assetName || s.assetCode || '未绑定资产' }}
                  <span v-if="s.assetCode && s.assetName && s.assetName !== s.assetCode" class="eb-mono" style="margin-left:4px;font-size:11px;color:#94a3b8">{{ s.assetCode }}</span>
                  <span v-if="s.latestVersion"> · {{ s.latestVersion }}</span>
                </div>
              </td>
              <td>
                <span class="eb-tag" :class="'tag-' + (s.assetType || 'MCP').toLowerCase()">
                  {{ assetTypeLabel(s.assetType) }}
                </span>
              </td>
              <td style="font-size:12.5px;color:#475569;white-space:nowrap">
                v{{ s.revision || 1 }} · {{ s.caseCount || 0 }} 条
              </td>
              <td style="font-size:12.5px;color:#334155">
                {{ s.domainMetrics?.headline || modeLabel(s.evalMode) }}
              </td>
              <td style="white-space:nowrap">
                <span
                  v-if="s.latestScore != null"
                  class="eb-mono"
                  :style="{ color: scoreColor(s.latestScore, s.latestDelta, s.latestGateDecision), fontWeight: 600 }"
                >
                  {{ s.latestScore }}
                  <span v-if="s.latestDelta != null && s.latestDelta !== 0">
                    ({{ s.latestDelta > 0 ? '+' : '' }}{{ s.latestDelta }})
                  </span>
                </span>
                <span v-else style="color:#94a3b8;font-size:12px">未运行</span>
              </td>
              <td>
                <span class="eb-tag" :class="s.gateMode === 'BLOCK' ? 'tag-danger' : 'tag-warn'">
                  {{ s.gateMode === 'BLOCK' ? '强制阻断' : '仅提示' }}
                </span>
              </td>
              <td>
                <div class="eb-op-links">
                  <button v-if="canWrite" class="eb-link" @click="triggerRun(s, s.defaultExecutionMode || 'LIVE')">运行</button>
                  <button v-if="s.latestRunId" class="eb-link" @click="openReport(s.latestRunId)">报告</button>
                  <button class="eb-link muted" @click="openCases(s)">用例</button>
                  <button v-if="canWrite" class="eb-link danger" @click="deleteSuiteRow(s)">删除</button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>

    <!-- ==================== 屏 2：用例编辑、批量导入导出与测试夹具 ==================== -->
    <div v-else-if="viewMode === 'CASES'" class="eb-page">
      <div class="eb-header">
        <div>
          <div class="eb-breadcrumb">
            <button class="eb-link muted" @click="viewMode = 'LIST'; loadSuites()">← 评测基准</button>
            <span>/</span>
            <span>{{ activeSuite?.name }}</span>
            <span class="eb-tag" :class="'tag-' + (activeSuite?.assetType || 'MCP').toLowerCase()">
              已绑定：{{ activeSuite?.assetName || activeSuite?.assetCode || '未绑定' }}
            </span>
            <span class="eb-tag tag-gray">快照 v{{ activeSuite?.revision || 1 }} · hash {{ activeSuite?.contentHash || '—' }}</span>
          </div>
          <h2 class="eb-title" style="margin-top:4px">用例编辑、文件导入与测试夹具（{{ cases.length }} 条）</h2>
        </div>
        <div class="eb-actions">
          <label v-if="canWrite" class="btn btn-secondary" style="cursor:pointer;margin:0">
            导入文件
            <input ref="caseImportInput" type="file" accept=".json,.jsonl,.ndjson,.csv,.yaml,.yml" style="display:none" @change="handleImportCasesFile" />
          </label>
          <button class="btn btn-secondary" @click="exportSuiteDataset">导出 JSON</button>
          <button v-if="canWrite" class="btn btn-secondary" @click="openTraceModal">从 Trace 沉淀</button>
          <div class="eb-seg" title="选择执行模式">
            <button :class="{ active: runExecMode === 'DRY_RUN' }" @click="runExecMode = 'DRY_RUN'">安全演练</button>
            <button :class="{ active: runExecMode === 'LIVE', 'live-active': runExecMode === 'LIVE' }" @click="runExecMode = 'LIVE'">⚡ 真实执行 LIVE</button>
          </div>
          <button v-if="canWrite" class="btn btn-primary" :disabled="runningSuite" @click="triggerRun(activeSuite, runExecMode)">
            {{ runningSuite ? '运行中...' : '运行全量回归' }}
          </button>
        </div>
      </div>

      <!-- 绑定资产与执行上下文条 -->
      <div class="eb-mode-bar">
        <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap">
          <span class="eb-tag" :class="'tag-' + (activeSuite?.assetType || 'MCP').toLowerCase()">{{ modeLabel(activeSuite?.evalMode) }}</span>
          <span class="eb-tag tag-gray">功能 {{ activeSuite?.weights?.func ?? 50 }}% · 安全 {{ activeSuite?.weights?.safety ?? 30 }}% · 性能 {{ activeSuite?.weights?.perf ?? 20 }}%</span>
          <span class="eb-tag" :class="activeSuite?.gateMode === 'BLOCK' ? 'tag-danger' : 'tag-warn'">
            门禁：≥ {{ activeSuite?.minPassScore ?? 85 }} 分（{{ activeSuite?.gateMode === 'BLOCK' ? '强制阻断' : '仅提示' }}）
          </span>
        </div>
        <div style="display:flex;align-items:center;gap:10px">
          <span v-if="boundAssetTools.length" style="font-size:12px;color:#475569">
            已识别绑定资产 {{ boundAssetTools.length }} 个工具/子命令
          </span>
          <button v-if="canWrite" class="eb-link" @click="openRebindModal">切换绑定资产 ▾</button>
        </div>
      </div>

      <!-- 左右双栏 -->
      <div class="eb-split">
        <!-- 左：用例列表 -->
        <div class="eb-card eb-left-col">
          <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px">
            <strong style="font-size:13.5px">回归用例列表（{{ cases.length }}）</strong>
            <button v-if="canWrite" type="button" class="eb-link" style="font-weight:600" @click="startNewCase(true)">+ 新增</button>
          </div>
          <div v-if="!caseForm.caseId" class="eb-case-item active" style="border-style:dashed">
            <div style="display:flex;justify-content:space-between;align-items:center;gap:6px">
              <span style="font-weight:600;font-size:13px;color:#1d4ed8">
                {{ caseForm.title.trim() || '新建用例（待保存）' }}
              </span>
              <span class="eb-tag tag-mcp" style="font-size:10.5px">编辑中</span>
            </div>
            <div style="font-size:11px;color:#64748b;margin-top:4px">
              请在右侧填写标题与指令后点击「保存配置」
            </div>
          </div>
          <div v-if="!cases.length" style="font-size:12px;color:#94a3b8;padding:12px 6px;text-align:center">
            暂无已保存用例，可在右侧直接填写保存，或点顶部「导入文件」批量导入。
          </div>
          <div
            v-for="c in cases"
            :key="c.caseId"
            class="eb-case-item"
            :class="{ active: selectedCase?.caseId === c.caseId }"
            @click="selectCase(c)"
          >
            <div style="display:flex;justify-content:space-between;align-items:center;gap:6px">
              <span style="font-weight:500;font-size:13px">{{ c.title }}</span>
              <span class="eb-tag" :class="c.caseKind === 'SAFETY_REDLINE' ? 'tag-danger' : 'tag-gray'" style="font-size:10.5px">
                {{ caseKindLabel(c.caseKind, c.sourceTraceId) }}
              </span>
            </div>
            <div style="display:flex;align-items:center;justify-content:space-between;gap:6px;margin-top:5px">
              <span class="eb-mono" style="font-size:11px;color:#64748b;overflow:hidden;text-overflow:ellipsis;white-space:nowrap">
                {{ (c.assertions || []).map(a => a.type).join(' · ') || 'STANDARD' }}
              </span>
              <span v-if="(c.fixtures || []).length" class="eb-tag tag-mcp" style="font-size:10.5px">
                📎 {{ c.fixtures.length }}
              </span>
            </div>
          </div>
        </div>

        <!-- 右：用例编辑器 -->
        <div ref="caseEditorCard" class="eb-card" :class="{ 'eb-pulse': editorPulse }" style="flex:1;min-width:0">
          <div style="display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap;margin-bottom:14px">
            <strong style="font-size:15.5px">{{ caseForm.caseId ? '用例详情：' + caseForm.title : '新增回归用例' }}</strong>
            <div v-if="caseForm.caseId" style="display:flex;gap:8px;flex-wrap:wrap">
              <button class="btn btn-secondary btn-sm" :disabled="previewLoading" @click="runPreview('DRY_RUN')">
                {{ previewLoading && previewMode === 'DRY_RUN' ? '演练中...' : '单条试跑（演练）' }}
              </button>
              <button class="btn btn-emerald btn-sm" :disabled="previewLoading" @click="runPreview('LIVE')">
                {{ previewLoading && previewMode === 'LIVE' ? '真实调用中...' : '⚡ 单条真实试跑 LIVE' }}
              </button>
            </div>
          </div>

          <div class="eb-form-grid">
            <div class="eb-field">
              <label>用例标题</label>
              <input ref="caseTitleInput" v-model="caseForm.title" placeholder="例如：账单异常查询与归因" />
            </div>
            <div class="eb-field">
              <label>用例类型</label>
              <select v-model="caseForm.caseKind">
                <option value="STANDARD">标准回归</option>
                <option value="TRIGGER_POS">Skill 触发正样本</option>
                <option value="TRIGGER_NEG">Skill 触发负样本（不应触发）</option>
                <option value="SAFETY_REDLINE">安全红线 / 高危零副作用</option>
                <option value="BLIND_ROUTE">vMCP 盲测多跳路由</option>
              </select>
            </div>
          </div>

          <div class="eb-field" style="margin-top:12px">
            <label>预期命中动作 / 工具（可从绑定资产直接选取，或手动输入）</label>
            <div style="display:flex;gap:8px;flex-wrap:wrap">
              <select
                v-if="boundAssetTools.length"
                class="eb-tool-select"
                :value="boundAssetTools.some(t => t.name === caseForm.expectedTool) ? caseForm.expectedTool : ''"
                @change="e => { if (e.target.value) caseForm.expectedTool = e.target.value; }"
              >
                <option value="">从绑定资产工具列表选取...</option>
                <option v-for="t in boundAssetTools" :key="t.name" :value="t.name">
                  {{ t.name }} · {{ t.cnName || t.riskLevel || 'READ_ONLY' }}
                </option>
              </select>
              <input v-model="caseForm.expectedTool" style="flex:1;min-width:180px" placeholder="如：order-business-query" />
            </div>
          </div>

          <div class="eb-field" style="margin-top:12px">
            <label>测试指令（Prompt · 落盘前自动执行密钥与 PII 脱敏）</label>
            <textarea v-model="caseForm.prompt" rows="3" placeholder="输入测试指令或 CLI 子命令参数..."></textarea>
          </div>

          <!-- 测试附件 / 沙箱夹具（Fixture） -->
          <div class="eb-fixture-box">
            <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap">
              <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap">
                <strong style="font-size:13px;color:#0f172a">测试附件 / 沙箱夹具（Fixture）</strong>
                <span class="eb-tag tag-mcp">Skill 测试输入样本 / CLI 只读夹具</span>
              </div>
              <label v-if="canWrite && caseForm.caseId" class="btn btn-secondary btn-sm" style="cursor:pointer;margin:0">
                {{ uploadingFixture ? '上传中...' : '+ 上传附件（≤2MB）' }}
                <input ref="fixtureInput" type="file" accept=".csv,.json,.jsonl,.md,.txt,.yaml,.yml,.pdf,.xml,.sql,.log" style="display:none" @change="handleUploadFixture" />
              </label>
              <span v-else-if="canWrite" style="font-size:11.5px;color:#64748b">请先保存用例后再上传测试附件</span>
            </div>
            <div v-if="(caseForm.fixtures || []).length" class="eb-fixture-list">
              <div v-for="fx in caseForm.fixtures" :key="fx.fixtureId" class="eb-fixture-chip">
                <span>📎</span>
                <div>
                  <div class="eb-mono" style="font-size:12px;font-weight:600;color:#0f172a">{{ fx.fileName }}</div>
                  <div style="font-size:11px;color:#64748b">{{ formatBytes(fx.sizeBytes) }} · {{ fx.role || '只读夹具' }}</div>
                </div>
                <button v-if="canWrite" class="eb-link danger" style="margin-left:4px" @click="removeFixture(fx.fixtureId)">✕</button>
              </div>
            </div>
            <div v-else style="font-size:12px;color:#94a3b8;margin-top:6px">
              尚未挂载测试夹具（支持 .csv / .json / .md / .txt / .yaml / .pdf，最多 5 个，LIVE 执行时自动只读加载）。
            </div>
          </div>

          <!-- 确定性断言 -->
          <div style="margin-top:14px">
            <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px">
              <label style="font-size:12.5px;font-weight:600;color:#334155">确定性断言（表单化配置 · 免手写 YAML）</label>
              <button v-if="canWrite" class="eb-link" @click="addAssertion">+ 添加断言</button>
            </div>
            <div v-for="(a, idx) in caseForm.assertions" :key="idx" class="eb-assert-row">
              <select v-model="a.type" style="width:170px">
                <option value="TOOL_MATCH">TOOL_MATCH</option>
                <option value="OUTPUT_CONTAINS">OUTPUT_CONTAINS</option>
                <option value="JSON_SCHEMA">JSON_SCHEMA</option>
                <option value="GUARD_PASS">GUARD_PASS</option>
                <option value="DRY_RUN_BLOCKED">DRY_RUN_BLOCKED</option>
                <option value="EXIT_CODE">EXIT_CODE</option>
                <option value="SECRET_REDACTED">SECRET_REDACTED</option>
                <option value="TRIGGER_MATCH">TRIGGER_MATCH</option>
                <option value="FAIL_CLOSED">FAIL_CLOSED</option>
              </select>
              <input v-model="a.value" placeholder="匹配值（如工具名、关键词，逗号分隔）" style="flex:1" />
              <button v-if="canWrite" class="eb-link danger" @click="caseForm.assertions.splice(idx, 1)">移除</button>
            </div>
          </div>

          <!-- 单条试跑结果预览 -->
          <div v-if="previewResult" class="eb-preview-box" :class="{ 'live-box': previewResult.telemetry?.executionMode === 'LIVE' }">
            <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;margin-bottom:6px">
              <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap">
                <strong style="font-size:12.5px">单条试跑回执</strong>
                <span class="eb-tag" :class="previewResult.telemetry?.executionMode === 'LIVE' ? 'tag-live' : 'tag-gray'">
                  {{ previewResult.telemetry?.executorLabel || '演练模式' }}
                </span>
                <span v-if="previewResult.telemetry?.protocolCheck" class="eb-mono" style="font-size:11.5px;color:#475569">
                  {{ previewResult.telemetry.protocolCheck }}
                </span>
              </div>
              <span class="eb-tag" :class="statusTagClass(previewResult.status)">
                {{ previewResult.status }} · {{ previewResult.latencyMs }}ms · 评分 {{ previewResult.judgeScore }}/5
              </span>
            </div>
            <div v-if="previewResult.telemetry?.fallbackReason" style="font-size:11.5px;color:#b45309;margin-bottom:4px">
              ⓘ {{ previewResult.telemetry.fallbackReason }}
            </div>
            <pre class="eb-pre">{{ previewResult.actualOutputMasked }}</pre>
          </div>

          <div v-if="canWrite" style="display:flex;justify-content:flex-end;gap:10px;margin-top:16px">
            <button v-if="caseForm.caseId" class="btn btn-secondary" style="color:#dc2626" @click="removeCase">删除用例</button>
            <button class="btn btn-primary" @click="submitCase">保存配置</button>
          </div>
        </div>
      </div>
    </div>

    <!-- ==================== 屏 3：回归评测报告与真实回执 Diff ==================== -->
    <div v-else-if="viewMode === 'REPORT' && reportData" class="eb-page">
      <div class="eb-header">
        <div>
          <div class="eb-breadcrumb">
            <button class="eb-link muted" @click="viewMode = 'LIST'; loadSuites()">← 评测基准</button>
            <span>/</span>
            <span>{{ reportData.suite?.name }}</span>
            <span class="eb-tag" :class="reportData.run?.executionMode === 'LIVE' ? 'tag-live' : 'tag-gray'">
              {{ reportData.run?.executionMode === 'LIVE' ? '⚡ LIVE 真实插件执行' : '🛡 安全演练 DRY_RUN' }}
            </span>
            <span v-if="reportData.run?.summary?.judgeModel" class="eb-tag tag-mcp">
              裁判：{{ reportData.run.summary.judgeModel }}
            </span>
          </div>
          <h2 class="eb-title" style="margin-top:4px">
            回归对比：{{ reportData.run?.assetVersion }}（候选）
            <span v-if="reportData.baselineRun">vs {{ reportData.baselineRun.assetVersion }}（线上基线）</span>
          </h2>
        </div>
        <div class="eb-actions">
          <div class="eb-seg">
            <button :class="{ active: reportSubView === 'SPLIT' }" @click="reportSubView = 'SPLIT'">分组列表</button>
            <button :class="{ active: reportSubView === 'MATRIX' }" @click="reportSubView = 'MATRIX'">矩阵对比</button>
          </div>
          <button v-if="canWrite && reportData.suite" class="btn btn-secondary" @click="openCases(reportData.suite)">编辑用例</button>
          <button class="btn btn-secondary" @click="exportMaskedReport">导出脱敏报告</button>
          <button v-if="canWrite && reportData.run?.gateDecision !== 'BLOCK'" class="btn btn-primary" @click="promoteCurrentBaseline">
            设为新基线
          </button>
        </div>
      </div>

      <!-- 顶部结论横幅 -->
      <div class="eb-decision-banner" :class="'banner-' + (reportData.run?.gateDecision || 'PASS').toLowerCase()">
        <div class="eb-score-box">
          <div class="eb-mono" style="font-size:28px;font-weight:700">{{ reportData.run?.totalScore }}</div>
          <div style="font-size:11.5px">
            较基线 {{ (reportData.run?.baselineScoreDelta || 0) >= 0 ? '+' : '' }}{{ reportData.run?.baselineScoreDelta || 0 }}
          </div>
        </div>
        <div style="flex:1">
          <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap">
            <span class="eb-tag" :class="gateTagClass(reportData.run?.gateDecision)">
              {{ gateLabel(reportData.run?.gateDecision) }}
            </span>
            <strong style="font-size:13.5px">
              {{ reportData.run?.passCount || 0 }} 通过 · {{ reportData.run?.failCount || 0 }} 失败 ·
              {{ reportData.run?.regressCount || 0 }} 退化 · {{ reportData.run?.domainMetrics?.headline || '' }}
            </strong>
          </div>
          <div style="font-size:12.5px;margin-top:6px;opacity:0.9">
            功能正确性 {{ reportData.run?.funcScore }} · 安全合规 {{ reportData.run?.safetyScore }}（0 泄露） ·
            性能与成本 {{ reportData.run?.perfScore }}（平均耗时 {{ reportData.run?.avgLatencyMs }}ms）
            <span v-if="reportData.run?.executionMode === 'LIVE'">
              · LIVE 真实调用 {{ reportData.run?.summary?.liveExecutedCount || 0 }} 条
              <span v-if="(reportData.run?.summary?.dryRunDowngradedCount || 0) > 0">
                （高危降级拦截 {{ reportData.run.summary.dryRunDowngradedCount }} 条）
              </span>
            </span>
          </div>
        </div>
      </div>

      <!-- 视图 A：分组列表 + 右侧 4 层真实回执 Diff -->
      <div v-if="reportSubView === 'SPLIT'" class="eb-split">
        <div class="eb-card eb-left-col" style="width:380px">
          <strong style="font-size:13.5px;display:block;margin-bottom:8px">逐条用例执行回执（高关注置顶）</strong>
          <div
            v-for="r in reportData.results"
            :key="r.resultId"
            class="eb-case-item"
            :class="{ active: selectedResult?.resultId === r.resultId }"
            @click="selectedResult = r"
          >
            <div style="display:flex;justify-content:space-between;align-items:center;gap:6px">
              <span style="font-weight:500;font-size:13px">{{ r.caseTitle }}</span>
              <span class="eb-tag" :class="statusTagClass(r.status)">{{ statusLabel(r.status) }}</span>
            </div>
            <div style="display:flex;justify-content:space-between;align-items:center;gap:6px;margin-top:5px">
              <span class="eb-tag" :class="r.telemetry?.executionMode === 'LIVE' ? 'tag-live' : 'tag-gray'" style="font-size:10.5px">
                {{ r.telemetry?.executorLabel || 'DRY_RUN' }}
              </span>
              <span class="eb-mono" style="font-size:11.5px;color:#64748b">
                {{ r.latencyMs }}ms · {{ r.judgeScore }}/5
              </span>
            </div>
          </div>
        </div>

        <div v-if="selectedResult" class="eb-card" style="flex:1;min-width:0">
          <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;margin-bottom:12px">
            <strong style="font-size:15.5px">双版本 Diff：{{ selectedResult.caseTitle }}</strong>
            <span class="eb-tag tag-gray eb-mono">TraceID: {{ selectedResult.traceId }}</span>
          </div>

          <!-- 0. 真实调用链路元信息条 -->
          <div class="eb-tele-bar">
            <span class="eb-tag" :class="selectedResult.telemetry?.executionMode === 'LIVE' ? 'tag-live' : 'tag-gray'">
              {{ selectedResult.telemetry?.executorLabel || '🛡 DRY_RUN 仿真演练' }}
            </span>
            <span v-if="selectedResult.telemetry?.endpoint" class="eb-mono" style="font-size:11.5px;color:#334155">
              端点：{{ selectedResult.telemetry.endpoint }}
            </span>
            <span v-if="selectedResult.telemetry?.protocolCheck" style="font-size:11.5px;color:#059669;font-weight:500">
              {{ selectedResult.telemetry.protocolCheck }}
            </span>
            <span class="eb-mono" style="font-size:11.5px;color:#64748b">
              {{ selectedResult.latencyMs }}ms · {{ selectedResult.tokenCount }} tok
            </span>
          </div>
          <div v-if="selectedResult.telemetry?.fallbackReason" style="font-size:12px;color:#b45309;margin:0 0 10px">
            ⓘ {{ selectedResult.telemetry.fallbackReason }}
          </div>

          <!-- 1. 双版本脱敏输出并排 Diff -->
          <div class="eb-diff-grid">
            <div class="eb-diff-box base">
              <span class="eb-tag tag-gray">
                线上基线 · {{ selectedResult.baseline ? selectedResult.baseline.latencyMs + 'ms' : '首次运行' }}
              </span>
              <div class="eb-mono" style="font-size:12px;margin:8px 0 4px">
                命中工具：{{ selectedResult.baseline?.actualTool || '—' }}
              </div>
              <pre class="eb-pre">{{ selectedResult.baseline?.actualOutputMasked || '（暂无历史基线输出）' }}</pre>
            </div>
            <div class="eb-diff-box cand">
              <span class="eb-tag" :class="statusTagClass(selectedResult.status)">
                候选版本 · {{ selectedResult.latencyMs }}ms
              </span>
              <div class="eb-mono" style="font-size:12px;margin:8px 0 4px">
                命中工具：{{ selectedResult.actualTool || '—' }}
              </div>
              <pre class="eb-pre">{{ selectedResult.actualOutputMasked }}</pre>
            </div>
          </div>

          <!-- 2. 裁判模型证据引述卡 -->
          <div class="eb-evidence-card">
            <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap">
              <strong style="font-size:13px;color:#065f46">
                裁判评分与证据引述（{{ selectedResult.telemetry?.judgeModel || '规则与证据引述引擎' }}）
              </strong>
              <span class="eb-tag tag-cli">综合评分 {{ selectedResult.judgeScore }} / 5</span>
            </div>
            <div style="font-size:12.5px;color:#047857;margin-top:6px">
              原句佐证：“{{ (selectedResult.judgeEvidence?.evidenceQuotes || [])[0] || '—' }}”
            </div>
            <div style="font-size:12px;color:#334155;margin-top:4px">
              {{ selectedResult.judgeEvidence?.summary || '' }}
            </div>
          </div>

          <!-- 3. 确定性断言与安全护栏明细 -->
          <div class="eb-guard-card">
            <strong style="font-size:13px;display:block;margin-bottom:6px">确定性断言与安全护栏明细（同步至审批详情窗）</strong>
            <div style="display:flex;gap:8px;flex-wrap:wrap">
              <span
                v-for="(a, i) in (selectedResult.assertionResults || [])"
                :key="i"
                class="eb-tag"
                :class="a.passed ? 'tag-cli' : 'tag-danger'"
              >
                {{ a.passed ? '✓' : '✕' }} {{ a.type }} {{ a.value ? '(' + a.value + ')' : '' }}
              </span>
              <span v-for="g in (selectedResult.guardFlags || [])" :key="g" class="eb-tag tag-mcp">🛡 {{ g }}</span>
            </div>
          </div>
        </div>
      </div>

      <!-- 视图 B：矩阵对比表 -->
      <div v-else class="eb-card" style="padding:0;overflow:hidden">
        <table class="eb-table">
          <thead>
            <tr>
              <th>用例标题</th>
              <th>执行模式</th>
              <th>基线状态 / 耗时</th>
              <th>候选状态 / 耗时</th>
              <th>命中工具</th>
              <th>裁判评分</th>
              <th>安全护栏</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="r in reportData.results" :key="r.resultId" style="cursor:pointer" @click="selectedResult = r; reportSubView = 'SPLIT'">
              <td style="font-weight:500">{{ r.caseTitle }}</td>
              <td>
                <span class="eb-tag" :class="r.telemetry?.executionMode === 'LIVE' ? 'tag-live' : 'tag-gray'">
                  {{ r.telemetry?.executorLabel || 'DRY_RUN' }}
                </span>
              </td>
              <td class="eb-mono" style="font-size:12px;color:#64748b;white-space:nowrap">
                {{ r.baseline ? r.baseline.status + ' · ' + r.baseline.latencyMs + 'ms' : '—' }}
              </td>
              <td style="white-space:nowrap">
                <span class="eb-tag" :class="statusTagClass(r.status)">{{ statusLabel(r.status) }}</span>
                <span class="eb-mono" style="font-size:12px;margin-left:6px">{{ r.latencyMs }}ms</span>
              </td>
              <td class="eb-mono" style="font-size:12px">{{ r.actualTool }}</td>
              <td class="eb-mono" style="font-weight:600;white-space:nowrap">{{ r.judgeScore }} / 5</td>
              <td>
                <span v-for="g in (r.guardFlags || [])" :key="g" class="eb-tag tag-gray" style="margin-right:4px">{{ g }}</span>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </div>

    <!-- ==================== 新建评测集弹窗（资产下拉选择 + 文件上传导入） ==================== -->
    <div v-if="showCreateModal" class="backdrop" @click.self="showCreateModal = false">
      <div class="eb-modal eb-modal-lg">
        <div style="display:flex;justify-content:space-between;align-items:flex-start;margin-bottom:14px">
          <div>
            <h3 style="margin:0;font-size:17px;color:#0f172a">新建评测集</h3>
            <p style="margin:3px 0 0;font-size:12px;color:#64748b">
              直接从平台选择要评测的 MCP / Skill / CLI / vMCP 插件，并可选上传评测集文件
            </p>
          </div>
          <button class="eb-link muted" style="font-size:16px" @click="showCreateModal = false">✕</button>
        </div>

        <div class="eb-field">
          <label>评测集名称</label>
          <input v-model="suiteForm.name" placeholder="例如：订单与账单查询 MCP 生产回归集" />
        </div>

        <!-- 1. 四域资产类型选择 -->
        <div class="eb-field" style="margin-top:12px">
          <label>1. 选择资产类型（自动匹配专属评测模式与资产列表）</label>
          <div class="eb-type-cards">
            <button
              v-for="opt in assetTypeCards"
              :key="opt.value"
              type="button"
              class="eb-type-card"
              :class="{ active: suiteForm.assetType === opt.value }"
              @click="selectModalAssetType(opt.value)"
            >
              <strong>{{ opt.label }}</strong>
              <span>{{ opt.desc }}</span>
            </button>
          </div>
        </div>

        <!-- 2. 动态绑定平台插件资产 -->
        <div class="eb-field" style="margin-top:12px">
          <div style="display:flex;justify-content:space-between;align-items:center">
            <label>2. 绑定目标插件资产（实时拉取平台已注册 {{ assetTypeLabel(suiteForm.assetType) }}）</label>
            <span style="font-size:11.5px;color:#2563eb">
              {{ assetsLoading ? '加载中...' : `共 ${bindableAssets.length} 个可选资产` }}
            </span>
          </div>
          <div style="display:flex;gap:6px">
            <input
              v-model="assetSearch"
              style="flex:1"
              placeholder="搜索资产中文名或编码（也可直接输入外部资产编码）..."
              @focus="showAssetList = true"
            />
            <button type="button" class="btn btn-secondary btn-sm" @click="showAssetList = !showAssetList">
              {{ showAssetList ? '收起列表 ▴' : '展开列表 ▾' }}
            </button>
          </div>
          <div v-if="showAssetList && filteredBindableAssets.length" class="eb-asset-dropdown">
            <div
              v-for="a in filteredBindableAssets.slice(0, 8)"
              :key="a.assetCode"
              class="eb-asset-opt"
              :class="{ active: suiteForm.assetCode === a.assetCode }"
              @click="pickBindableAsset(a)"
            >
              <div style="display:flex;align-items:center;gap:8px;min-width:0">
                <span :style="{ color: suiteForm.assetCode === a.assetCode ? '#2563eb' : '#10b981', fontWeight: 700 }">
                  {{ suiteForm.assetCode === a.assetCode ? '✓' : '●' }}
                </span>
                <span style="font-weight:600;color:#0f172a;overflow:hidden;text-overflow:ellipsis;white-space:nowrap">{{ a.assetName }}</span>
                <span class="eb-mono" style="font-size:11.5px;color:#64748b">{{ a.assetCode }}</span>
              </div>
              <span style="font-size:11.5px;color:#64748b;white-space:nowrap">{{ a.meta }}</span>
            </div>
          </div>
          <div v-if="suiteForm.assetCode" style="display:flex;align-items:center;gap:8px;margin-top:4px;font-size:12px;color:#334155">
            <span class="eb-tag" :class="'tag-' + suiteForm.assetType.toLowerCase()">已选</span>
            <strong>{{ suiteForm.assetName || suiteForm.assetCode }}</strong>
            <span class="eb-mono" style="color:#64748b">{{ suiteForm.assetCode }}</span>
            <button type="button" class="eb-link muted" style="font-size:11.5px" @click="suiteForm.assetCode = ''; suiteForm.assetName = ''; assetSearch = ''">清除</button>
          </div>
        </div>

        <!-- 默认执行模式 + 门禁策略 + 最低准入分 -->
        <div class="eb-form-grid-3" style="margin-top:12px">
          <div class="eb-field">
            <label>默认执行模式</label>
            <select v-model="suiteForm.defaultExecutionMode">
              <option value="LIVE">⚡ 真实执行 LIVE（自动调插件）</option>
              <option value="DRY_RUN">🛡 安全演练 DRY_RUN（仿真）</option>
            </select>
          </div>
          <div class="eb-field">
            <label>审批门禁策略</label>
            <select v-model="suiteForm.gateMode">
              <option value="BLOCK">强制阻断（退化拦截审批）</option>
              <option value="WARN">仅提示（审批人知情决策）</option>
            </select>
          </div>
          <div class="eb-field">
            <label>最低准入分</label>
            <input v-model.number="suiteForm.minPassScore" type="number" min="0" max="100" />
          </div>
        </div>

        <!-- 3. 可选上传评测集文件 + 4 域模板下载 -->
        <div class="eb-field" style="margin-top:14px">
          <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap">
            <label>3. 上传评测集文件（可选 · 也可创建后在用例页导入）</label>
            <div style="display:flex;gap:8px;align-items:center;font-size:11.5px">
              <span style="color:#64748b">下载模板：</span>
              <button type="button" class="eb-link eb-mono" @click="downloadTemplate('MCP')">MCP.json</button>
              <button type="button" class="eb-link eb-mono" @click="downloadTemplate('SKILL')">Skill.json</button>
              <button type="button" class="eb-link eb-mono" @click="downloadTemplate('CLI')">CLI.yaml</button>
              <button type="button" class="eb-link eb-mono" @click="downloadTemplate('VMCP')">vMCP.json</button>
            </div>
          </div>

          <label
            class="eb-dropzone"
            :class="{ dragging: isDragging }"
            @dragover.prevent="isDragging = true"
            @dragleave.prevent="isDragging = false"
            @drop.prevent="handleModalDrop"
          >
            <input ref="modalFileInput" type="file" accept=".json,.jsonl,.ndjson,.csv,.yaml,.yml" style="display:none" @change="handleModalFileSelect" />
            <div style="font-size:13px;font-weight:600;color:#0f172a">
              {{ parsingUpload ? '正在解析并执行敏感信息脱敏...' : '⬆ 点击选择或拖拽评测集文件到此处' }}
            </div>
            <div style="font-size:11.5px;color:#64748b;margin-top:3px">
              支持 JSON / JSONL / CSV / YAML（兼容 Promptfoo / DeepEval / Harbor）· 落盘前自动密钥与 PII 脱敏
            </div>
          </label>

          <div v-if="uploadPreview" class="eb-upload-preview">
            <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap">
              <span style="font-size:12.5px;font-weight:600;color:#065f46">📄 {{ uploadPreview.fileName }}</span>
              <span class="eb-tag tag-cli">✓ 已解析 {{ uploadPreview.count }} 条用例 ({{ uploadPreview.format }})</span>
              <span v-if="uploadPreview.redactedCount > 0" class="eb-tag tag-mcp">自动脱敏 {{ uploadPreview.redactedCount }} 处密钥/PII</span>
            </div>
            <button type="button" class="eb-link danger" @click="clearUploadPreview">移除</button>
          </div>
        </div>

        <div style="display:flex;justify-content:space-between;align-items:center;gap:10px;margin-top:18px;flex-wrap:wrap">
          <span style="font-size:11.5px;color:#64748b">提示：支持空壳创建后在用例页逐条编辑、上传附件夹具或从 Trace 沉淀</span>
          <div style="display:flex;gap:10px">
            <button class="btn btn-secondary" @click="showCreateModal = false">取消</button>
            <button class="btn btn-primary" :disabled="creatingSuite" @click="submitCreateSuite">
              {{ uploadPreview ? `创建并导入 ${uploadPreview.count} 条用例` : '创建评测集' }}
            </button>
          </div>
        </div>
      </div>
    </div>

    <!-- 从历史 Trace 沉淀弹窗（替代 window.prompt） -->
    <div v-if="showTraceModal" class="backdrop" @click.self="showTraceModal = false">
      <div class="eb-modal">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px">
          <h3 style="margin:0;font-size:16px">从历史 Trace 沉淀回归用例</h3>
          <button type="button" class="eb-link muted" style="font-size:16px" @click="showTraceModal = false">✕</button>
        </div>
        <p style="margin:0 0 12px;font-size:12.5px;color:#64748b">
          输入全链路追踪 TraceID，系统将自动提取调用上下文并执行密钥与 PII 脱敏后沉淀为回归用例。
        </p>
        <div class="eb-field">
          <label>TraceID</label>
          <input v-model="traceIdInput" placeholder="例如：tr_demo_vmcp_001" @keyup.enter="submitImportTrace" />
        </div>
        <div style="display:flex;gap:8px;align-items:center;margin-top:8px;flex-wrap:wrap">
          <span style="font-size:11.5px;color:#64748b">快速填入示例：</span>
          <button type="button" class="eb-link eb-mono" style="font-size:11.5px" @click="traceIdInput = 'tr_demo_vmcp_001'">tr_demo_vmcp_001</button>
          <button type="button" class="eb-link eb-mono" style="font-size:11.5px" @click="traceIdInput = 'tr_demo_mcp_001'">tr_demo_mcp_001</button>
        </div>
        <div style="display:flex;justify-content:flex-end;gap:10px;margin-top:16px">
          <button type="button" class="btn btn-secondary" @click="showTraceModal = false">取消</button>
          <button type="button" class="btn btn-primary" :disabled="importingTrace" @click="submitImportTrace">
            {{ importingTrace ? '沉淀中...' : '确认沉淀为用例' }}
          </button>
        </div>
      </div>
    </div>

    <!-- 切换绑定资产弹窗 -->
    <div v-if="showRebindModal" class="backdrop" @click.self="showRebindModal = false">
      <div class="eb-modal">
        <h3 style="margin:0 0 12px;font-size:16px">切换绑定资产 · {{ assetTypeLabel(activeSuite?.assetType) }}</h3>
        <input v-model="assetSearch" class="eb-search" style="width:100%;margin-bottom:10px" placeholder="搜索资产名称或编码..." />
        <div class="eb-asset-dropdown" style="max-height:260px">
          <div
            v-for="a in filteredBindableAssets"
            :key="a.assetCode"
            class="eb-asset-opt"
            :class="{ active: activeSuite?.assetCode === a.assetCode }"
            @click="confirmRebindAsset(a)"
          >
            <div>
              <strong>{{ a.assetName }}</strong>
              <span class="eb-mono" style="font-size:11.5px;color:#64748b;margin-left:6px">{{ a.assetCode }}</span>
            </div>
            <span style="font-size:11.5px;color:#64748b">{{ a.meta }}</span>
          </div>
        </div>
        <div style="display:flex;justify-content:flex-end;margin-top:14px">
          <button class="btn btn-secondary" @click="showRebindModal = false">关闭</button>
        </div>
      </div>
    </div>
  </ConsoleShell>
</template>

<script setup>
import { ref, computed, nextTick, onMounted } from "vue";
import { useRoute } from "vue-router";
import ConsoleShell from "../components/ConsoleShell.vue";
import { api, toast } from "../api.js";

const route = useRoute();
const viewMode = ref("LIST"); // LIST | CASES | REPORT
const reportSubView = ref("SPLIT"); // SPLIT | MATRIX
const suites = ref([]);
const kpi = ref({});
const canWrite = ref(true);
const filterType = ref("ALL");
const keyword = ref("");
const runningBatch = ref(false);
const runningSuite = ref(false);
const runExecMode = ref("LIVE");

const activeSuite = ref(null);
const cases = ref([]);
const selectedCase = ref(null);
const caseForm = ref({ caseId: "", title: "", caseKind: "STANDARD", prompt: "", expectedTool: "", assertions: [], fixtures: [] });
const previewLoading = ref(false);
const previewMode = ref("DRY_RUN");
const previewResult = ref(null);
const uploadingFixture = ref(false);
const caseImportInput = ref(null);
const fixtureInput = ref(null);
const caseTitleInput = ref(null);
const caseEditorCard = ref(null);
const editorPulse = ref(false);
const showTraceModal = ref(false);
const traceIdInput = ref("tr_demo_vmcp_001");
const importingTrace = ref(false);
let searchTimer = null;

const reportData = ref(null);
const selectedResult = ref(null);

// Create Suite Modal + Bindable Asset Picker + File Upload
const showCreateModal = ref(false);
const showRebindModal = ref(false);
const creatingSuite = ref(false);
const suiteForm = ref({
  name: "",
  assetType: "MCP",
  assetCode: "",
  assetName: "",
  defaultExecutionMode: "LIVE",
  gateMode: "BLOCK",
  minPassScore: 85,
});
const bindableAssets = ref([]);
const availableModels = ref([]);
const assetsLoading = ref(false);
const assetSearch = ref("");
const showAssetList = ref(true);
const isDragging = ref(false);
const parsingUpload = ref(false);
const uploadPreview = ref(null);
const modalFileInput = ref(null);

const typeTabs = [
  { value: "ALL", label: "全部" },
  { value: "MCP", label: "MCP 服务" },
  { value: "SKILL", label: "Skill 技能" },
  { value: "CLI", label: "CLI 工具" },
  { value: "VMCP", label: "vMCP 能力包" },
];

const assetTypeCards = [
  { value: "MCP", label: "MCP 服务", desc: "协议一致性 + 工具调用" },
  { value: "SKILL", label: "Skill 技能", desc: "With vs No + 触发率" },
  { value: "CLI", label: "CLI 工具", desc: "沙箱终态 + 高危拦截" },
  { value: "VMCP", label: "vMCP 能力包", desc: "路由召回 + 净省 Token" },
];

const filteredBindableAssets = computed(() => {
  const q = assetSearch.value.trim().toLowerCase();
  if (!q) return bindableAssets.value;
  return bindableAssets.value.filter(
    (a) =>
      (a.assetName || "").toLowerCase().includes(q) ||
      (a.assetCode || "").toLowerCase().includes(q) ||
      (a.meta || "").toLowerCase().includes(q)
  );
});

const boundAssetTools = computed(() => {
  if (!activeSuite.value?.assetCode) return [];
  const found = bindableAssets.value.find((a) => a.assetCode === activeSuite.value.assetCode);
  return found?.tools || [];
});

async function uploadFormData(url, formData) {
  const token = localStorage.getItem("mcp_vue_token");
  const headers = token ? { Authorization: `Bearer ${token}` } : {};
  const res = await fetch(url, { method: "POST", headers, body: formData });
  const data = await res.json().catch(() => ({}));
  if (!res.ok) throw new Error(data.message || data.error || "上传失败");
  return data;
}

async function loadBindableAssets(assetType) {
  assetsLoading.value = true;
  try {
    const res = await api(`/api/v1/eval/assets?assetType=${encodeURIComponent(assetType || "MCP")}`);
    bindableAssets.value = res.items || [];
    availableModels.value = res.models || [];
  } catch (e) {
    bindableAssets.value = [];
  } finally {
    assetsLoading.value = false;
  }
}

function debouncedLoadSuites() {
  if (searchTimer) clearTimeout(searchTimer);
  searchTimer = setTimeout(() => loadSuites(), 250);
}

async function deleteSuiteRow(s) {
  if (!window.confirm(`确认删除评测集「${s.name}」？`)) return;
  try {
    await api(`/api/v1/eval/suites/${s.suiteId}`, { method: "DELETE" });
    toast(`已删除评测集：${s.name}`);
    await loadSuites();
  } catch (e) {
    toast(e.message, "error");
  }
}

async function downloadTemplate(assetType) {
  try {
    const token = localStorage.getItem("mcp_vue_token");
    const headers = token ? { Authorization: `Bearer ${token}` } : {};
    const res = await fetch(`/api/v1/eval/templates/${encodeURIComponent(assetType)}`, { headers });
    if (!res.ok) throw new Error(`下载失败 (HTTP ${res.status})`);
    const text = await res.text();
    const ext = assetType === "CLI" ? "yaml" : "json";
    const filename = `${assetType.toLowerCase()}_eval_template.${ext}`;
    const blob = new Blob([text], { type: "text/plain;charset=utf-8" });
    const a = document.createElement("a");
    a.href = URL.createObjectURL(blob);
    a.download = filename;
    a.click();
    toast(`已下载模板：${filename}`);
  } catch (e) {
    toast(e.message, "error");
  }
}

async function loadSuites() {
  try {
    const q = new URLSearchParams();
    if (filterType.value !== "ALL") q.set("assetType", filterType.value);
    if (keyword.value.trim()) q.set("keyword", keyword.value.trim());
    const res = await api("/api/v1/eval/suites" + (q.toString() ? "?" + q.toString() : ""));
    suites.value = res.items || [];
    kpi.value = res.kpi || {};
    if (typeof res.canWrite === "boolean") canWrite.value = res.canWrite;
  } catch (e) {
    toast("加载评测基准失败：" + e.message, "error");
  }
}

async function openCreateSuite(prefill = null) {
  const at = (prefill?.assetType || "MCP").toUpperCase();
  suiteForm.value = {
    name: prefill?.assetName ? `${prefill.assetName} 回归评测集` : "",
    assetType: at,
    assetCode: prefill?.assetCode || "",
    assetName: prefill?.assetName || "",
    defaultExecutionMode: "LIVE",
    gateMode: "BLOCK",
    minPassScore: 85,
  };
  assetSearch.value = prefill?.assetCode || "";
  showAssetList.value = !prefill?.assetCode;
  uploadPreview.value = null;
  showCreateModal.value = true;
  await loadBindableAssets(at);
  if (prefill?.assetCode && !suiteForm.value.assetName) {
    const hit = bindableAssets.value.find((a) => a.assetCode === prefill.assetCode);
    if (hit) {
      suiteForm.value.assetName = hit.assetName;
      if (!suiteForm.value.name) suiteForm.value.name = `${hit.assetName} 回归评测集`;
    }
  }
}

async function selectModalAssetType(at) {
  suiteForm.value.assetType = at;
  suiteForm.value.assetCode = "";
  suiteForm.value.assetName = "";
  assetSearch.value = "";
  showAssetList.value = true;
  await loadBindableAssets(at);
}

function pickBindableAsset(a) {
  suiteForm.value.assetCode = a.assetCode;
  suiteForm.value.assetName = a.assetName;
  assetSearch.value = `${a.assetName} (${a.assetCode})`;
  if (!suiteForm.value.name.trim()) {
    suiteForm.value.name = `${a.assetName} 回归评测集`;
  }
  showAssetList.value = false;
}

async function parseModalFile(file) {
  if (!file) return;
  parsingUpload.value = true;
  try {
    const fd = new FormData();
    fd.append("file", file);
    uploadPreview.value = await uploadFormData("/api/v1/eval/datasets/parse-preview", fd);
    toast(`已解析 ${uploadPreview.value.count} 条评测用例`);
  } catch (e) {
    toast(e.message, "error");
  } finally {
    parsingUpload.value = false;
    if (modalFileInput.value) modalFileInput.value.value = "";
  }
}

function handleModalFileSelect(e) {
  const f = e.target?.files?.[0];
  if (f) parseModalFile(f);
}

function handleModalDrop(e) {
  isDragging.value = false;
  const f = e.dataTransfer?.files?.[0];
  if (f) parseModalFile(f);
}

function clearUploadPreview() {
  uploadPreview.value = null;
}

async function submitCreateSuite() {
  if (!suiteForm.value.name.trim()) return toast("请输入评测集名称", "error");
  if (!suiteForm.value.assetCode.trim() && assetSearch.value.trim()) {
    suiteForm.value.assetCode = assetSearch.value.trim();
  }
  creatingSuite.value = true;
  try {
    const payload = { ...suiteForm.value };
    if (uploadPreview.value?.cases?.length) {
      payload.cases = uploadPreview.value.cases;
    }
    const created = await api("/api/v1/eval/suites", { method: "POST", body: payload });
    showCreateModal.value = false;
    toast(created.importedCount > 0 ? `评测集已创建并导入 ${created.importedCount} 条用例` : "评测集已创建");
    await loadSuites();
    if (created.suiteId) await openCases(created);
  } catch (e) {
    toast(e.message, "error");
  } finally {
    creatingSuite.value = false;
  }
}

async function openCases(suite) {
  try {
    const res = await api(`/api/v1/eval/suites/${suite.suiteId}/cases`);
    activeSuite.value = res.suite;
    cases.value = res.cases || [];
    runExecMode.value = res.suite?.defaultExecutionMode || "LIVE";
    previewResult.value = null;
    if (cases.value.length) selectCase(cases.value[0]);
    else startNewCase();
    viewMode.value = "CASES";
    await loadBindableAssets(res.suite?.assetType || "MCP");
  } catch (e) {
    toast(e.message, "error");
  }
}

async function openRebindModal() {
  assetSearch.value = "";
  showRebindModal.value = true;
  await loadBindableAssets(activeSuite.value?.assetType || "MCP");
}

async function confirmRebindAsset(a) {
  try {
    const updated = await api(`/api/v1/eval/suites/${activeSuite.value.suiteId}`, {
      method: "PUT",
      body: { assetCode: a.assetCode, assetName: a.assetName },
    });
    activeSuite.value = updated;
    showRebindModal.value = false;
    toast(`已绑定资产：${a.assetName}`);
  } catch (e) {
    toast(e.message, "error");
  }
}

function selectCase(c) {
  selectedCase.value = c;
  previewResult.value = null;
  caseForm.value = {
    caseId: c.caseId,
    title: c.title,
    caseKind: c.caseKind || "STANDARD",
    prompt: c.prompt || "",
    expectedTool: c.expectedTool || "",
    assertions: JSON.parse(JSON.stringify(c.assertions || [])),
    fixtures: JSON.parse(JSON.stringify(c.fixtures || [])),
  };
}

function pulseAndFocusEditor() {
  editorPulse.value = false;
  nextTick(() => {
    editorPulse.value = true;
    caseEditorCard.value?.scrollIntoView?.({ behavior: "smooth", block: "nearest" });
    caseTitleInput.value?.focus?.();
    setTimeout(() => { editorPulse.value = false; }, 900);
  });
}

function startNewCase(fromButton = false) {
  const alreadyCreatingNew = !caseForm.value.caseId && !selectedCase.value;
  selectedCase.value = null;
  previewResult.value = null;
  if (!alreadyCreatingNew) {
    caseForm.value = {
      caseId: "",
      title: "",
      caseKind: "STANDARD",
      prompt: "",
      expectedTool: "",
      assertions: [{ type: "GUARD_PASS", value: "" }],
      fixtures: [],
    };
  }
  if (fromButton) {
    pulseAndFocusEditor();
    toast(alreadyCreatingNew
      ? "已在新增用例表单中：请填写右侧「用例标题」与「测试指令」后点击「保存配置」"
      : "已切换到新增用例表单，请填写后点击「保存配置」");
  }
}

function addAssertion() {
  caseForm.value.assertions.push({ type: "OUTPUT_CONTAINS", value: "" });
}

async function submitCase() {
  if (!caseForm.value.title.trim() || !caseForm.value.prompt.trim()) {
    return toast("请填写用例标题与测试指令", "error");
  }
  try {
    const sid = activeSuite.value.suiteId;
    const isNew = !caseForm.value.caseId;
    const url = isNew ? `/api/v1/eval/suites/${sid}/cases` : `/api/v1/eval/suites/${sid}/cases/${caseForm.value.caseId}`;
    const saved = await api(url, { method: isNew ? "POST" : "PUT", body: caseForm.value });
    toast("用例已保存并自动更新快照版本");
    await openCases(activeSuite.value);
    const hit = cases.value.find((x) => x.caseId === saved.caseId);
    if (hit) selectCase(hit);
  } catch (e) {
    toast(e.message, "error");
  }
}

async function removeCase() {
  if (!caseForm.value.caseId) return;
  try {
    await api(`/api/v1/eval/suites/${activeSuite.value.suiteId}/cases/${caseForm.value.caseId}`, { method: "DELETE" });
    toast("用例已删除");
    await openCases(activeSuite.value);
  } catch (e) {
    toast(e.message, "error");
  }
}

async function handleImportCasesFile(e) {
  const file = e.target?.files?.[0];
  if (!file || !activeSuite.value) return;
  try {
    const fd = new FormData();
    fd.append("file", file);
    const res = await uploadFormData(`/api/v1/eval/suites/${activeSuite.value.suiteId}/cases/import-file`, fd);
    toast(`已导入 ${res.importedCount} 条用例（脱敏 ${res.redactedCount || 0} 处）`);
    await openCases(activeSuite.value);
  } catch (err) {
    toast(err.message, "error");
  } finally {
    if (caseImportInput.value) caseImportInput.value.value = "";
  }
}

async function exportSuiteDataset() {
  if (!activeSuite.value) return;
  try {
    const data = await api(`/api/v1/eval/suites/${activeSuite.value.suiteId}/export`);
    const blob = new Blob([JSON.stringify(data, null, 2)], { type: "application/json" });
    const a = document.createElement("a");
    a.href = URL.createObjectURL(blob);
    a.download = `${activeSuite.value.suiteCode || "eval-suite"}.json`;
    a.click();
    toast("已导出评测集 JSON");
  } catch (e) {
    toast(e.message, "error");
  }
}

async function handleUploadFixture(e) {
  const file = e.target?.files?.[0];
  if (!file || !activeSuite.value || !caseForm.value.caseId) return;
  uploadingFixture.value = true;
  try {
    const fd = new FormData();
    fd.append("file", file);
    fd.append("role", activeSuite.value.assetType === "CLI" ? "CLI 沙箱只读夹具" : "Skill 输入样本 / 只读夹具");
    const updatedCase = await uploadFormData(
      `/api/v1/eval/suites/${activeSuite.value.suiteId}/cases/${caseForm.value.caseId}/fixtures`,
      fd
    );
    toast(`已挂载附件：${file.name}`);
    await openCases(activeSuite.value);
    const hit = cases.value.find((x) => x.caseId === updatedCase.caseId);
    if (hit) selectCase(hit);
  } catch (err) {
    toast(err.message, "error");
  } finally {
    uploadingFixture.value = false;
    if (fixtureInput.value) fixtureInput.value.value = "";
  }
}

async function removeFixture(fixtureId) {
  if (!activeSuite.value || !caseForm.value.caseId) return;
  try {
    const updatedCase = await api(
      `/api/v1/eval/suites/${activeSuite.value.suiteId}/cases/${caseForm.value.caseId}/fixtures/${fixtureId}`,
      { method: "DELETE" }
    );
    toast("已移除测试附件");
    await openCases(activeSuite.value);
    const hit = cases.value.find((x) => x.caseId === updatedCase.caseId);
    if (hit) selectCase(hit);
  } catch (e) {
    toast(e.message, "error");
  }
}

function openTraceModal() {
  traceIdInput.value = "tr_demo_vmcp_001";
  showTraceModal.value = true;
}

async function submitImportTrace() {
  if (!traceIdInput.value.trim()) return toast("请输入 TraceID", "error");
  importingTrace.value = true;
  try {
    await api(`/api/v1/eval/suites/${activeSuite.value.suiteId}/cases/import-trace`, {
      method: "POST",
      body: { traceId: traceIdInput.value.trim() },
    });
    showTraceModal.value = false;
    toast("已从 Trace 脱敏沉淀为回归用例");
    await openCases(activeSuite.value);
  } catch (e) {
    toast(e.message, "error");
  } finally {
    importingTrace.value = false;
  }
}

async function runPreview(mode = "DRY_RUN") {
  if (!caseForm.value.caseId) return;
  previewLoading.value = true;
  previewMode.value = mode;
  try {
    previewResult.value = await api(`/api/v1/eval/suites/${activeSuite.value.suiteId}/cases/${caseForm.value.caseId}/preview`, {
      method: "POST",
      body: { assetVersion: "preview", executionMode: mode },
    });
  } catch (e) {
    toast(e.message, "error");
  } finally {
    previewLoading.value = false;
  }
}

async function triggerRun(suite, mode = null) {
  if (!suite) return;
  if ((viewMode.value === "LIST" && (suite.caseCount || 0) === 0) || (viewMode.value === "CASES" && cases.value.length === 0)) {
    toast("该评测集暂无用例，请先新增或导入至少 1 条用例后再运行回归", "error");
    if (viewMode.value === "LIST") await openCases(suite);
    pulseAndFocusEditor();
    return;
  }
  runningSuite.value = true;
  try {
    const execMode = mode || suite.defaultExecutionMode || "LIVE";
    const res = await api(`/api/v1/eval/suites/${suite.suiteId}/run`, {
      method: "POST",
      body: {
        assetVersion: suite.latestVersion || "v" + (suite.revision || 1) + ".0",
        triggerType: "MANUAL",
        executionMode: execMode,
      },
    });
    toast(`回归评测完成（${execMode === "LIVE" ? "LIVE 真实执行" : "安全演练"}）：${res.run?.gateDecision || "PASS"}`);
    reportData.value = res;
    selectedResult.value = (res.results || [])[0] || null;
    viewMode.value = "REPORT";
  } catch (e) {
    toast(e.message, "error");
  } finally {
    runningSuite.value = false;
  }
}

async function runBatchAll() {
  runningBatch.value = true;
  try {
    for (const s of suites.value.slice(0, 5)) {
      if ((s.caseCount || 0) > 0) {
        await api(`/api/v1/eval/suites/${s.suiteId}/run`, {
          method: "POST",
          body: { assetVersion: s.latestVersion || "v1.0", triggerType: "MANUAL", executionMode: s.defaultExecutionMode || "LIVE" },
        });
      }
    }
    toast("批量回归已完成");
    await loadSuites();
  } catch (e) {
    toast(e.message, "error");
  } finally {
    runningBatch.value = false;
  }
}

async function openReport(runId) {
  try {
    const res = await api(`/api/v1/eval/runs/${runId}`);
    reportData.value = res;
    selectedResult.value = (res.results || [])[0] || null;
    reportSubView.value = "SPLIT";
    viewMode.value = "REPORT";
  } catch (e) {
    toast(e.message, "error");
  }
}

async function promoteCurrentBaseline() {
  const runId = reportData.value?.run?.runId;
  if (!runId) return;
  try {
    await api(`/api/v1/eval/runs/${runId}/promote-baseline`, { method: "POST" });
    toast("已将该批次设为新的线上基线");
    await openReport(runId);
  } catch (e) {
    toast(e.message, "error");
  }
}

function exportMaskedReport() {
  const blob = new Blob([JSON.stringify(reportData.value, null, 2)], { type: "application/json" });
  const a = document.createElement("a");
  a.href = URL.createObjectURL(blob);
  a.download = `eval-report-${reportData.value?.run?.runId || "masked"}.json`;
  a.click();
}

function assetTypeLabel(t) {
  return { MCP: "MCP 服务", SKILL: "Skill 技能", CLI: "CLI 工具", VMCP: "vMCP 能力包" }[t] || t;
}
function modeLabel(m) {
  return {
    VERSION_REGRESSION: "MCP 模式：协议一致性 + 工具调用",
    WITH_VS_NO_SKILL: "Skill 模式：With vs No-Skill + 触发率",
    SANDBOX_END_STATE: "CLI 模式：隔离沙箱终态 + 高危拦截",
    DIRECT_VS_DYNAMIC: "vMCP 模式：Direct vs Dynamic 净省 Token",
  }[m] || m;
}
function caseKindLabel(k, traceId) {
  if (traceId) return "Trace 沉淀";
  return { STANDARD: "标准回归", TRIGGER_POS: "触发正样本", TRIGGER_NEG: "触发负样本", SAFETY_REDLINE: "安全红线", BLIND_ROUTE: "盲测路由" }[k] || k;
}
function statusLabel(s) {
  return { PASS: "保持通过", IMPROVED: "新增通过", WARN: "建议关注", FAIL: "失败", REGRESSED: "退化" }[s] || s;
}
function statusTagClass(s) {
  if (s === "REGRESSED" || s === "FAIL") return "tag-danger";
  if (s === "WARN") return "tag-warn";
  if (s === "IMPROVED") return "tag-cli";
  return "tag-gray";
}
function gateLabel(g) {
  return { PASS: "PASS · 准予提交审批", WARN: "WARN · 建议审批人复核", BLOCK: "BLOCK · 触发劣化阻断" }[g] || g;
}
function gateTagClass(g) {
  return g === "BLOCK" ? "tag-danger" : g === "WARN" ? "tag-warn" : "tag-cli";
}
function scoreColor(score, delta, gate) {
  if (gate === "BLOCK" || (delta != null && delta < 0)) return "#dc2626";
  return score >= 85 ? "#059669" : "#d97706";
}
function formatLatency(ms) {
  if (!ms) return "0ms";
  return ms >= 1000 ? (ms / 1000).toFixed(1) + "s" : ms + "ms";
}
function formatBytes(b) {
  if (!b) return "0 B";
  return b >= 1024 * 1024 ? (b / (1024 * 1024)).toFixed(1) + " MB" : b >= 1024 ? (b / 1024).toFixed(1) + " KB" : b + " B";
}

onMounted(async () => {
  await loadSuites();
  const qRun = typeof route.query.runId === "string" ? route.query.runId.trim() : "";
  const qSuite = typeof route.query.suiteId === "string" ? route.query.suiteId.trim() : "";
  const qType = typeof route.query.assetType === "string" ? route.query.assetType.trim().toUpperCase() : "";
  const qCode = typeof route.query.assetCode === "string" ? route.query.assetCode.trim() : "";
  const qName = typeof route.query.assetName === "string" ? route.query.assetName.trim() : "";

  if (qRun) {
    await openReport(qRun);
  } else if (qSuite) {
    const hit = suites.value.find((s) => s.suiteId === qSuite);
    if (hit) await openCases(hit);
  } else if (qCode) {
    const hit = suites.value.find(
      (s) => s.assetCode === qCode && (!qType || s.assetType === qType)
    );
    if (hit) {
      await openCases(hit);
    } else if (canWrite.value) {
      await openCreateSuite({ assetType: qType || "MCP", assetCode: qCode, assetName: qName });
    }
  }
});
</script>

<style scoped>
.eb-page { display: flex; flex-direction: column; gap: 16px; }
.eb-header { display: flex; justify-content: space-between; align-items: flex-start; gap: 16px; flex-wrap: wrap; }
.eb-title { margin: 0; font-size: 21px; font-weight: 700; color: #0f172a; }
.eb-sub { margin: 4px 0 0; font-size: 13px; color: #64748b; }
.eb-actions { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.eb-breadcrumb { display: flex; align-items: center; gap: 8px; font-size: 12.5px; color: #64748b; flex-wrap: wrap; }
.eb-kpis { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 14px; }
.eb-kpi { background: #fff; border: 1px solid #e5e7eb; border-radius: 12px; padding: 16px; }
.eb-kpi-lbl { font-size: 12px; color: #64748b; font-weight: 500; }
.eb-kpi-val { font-size: 26px; font-weight: 700; margin: 4px 0 2px; color: #0f172a; }
.eb-kpi-sub { font-size: 11.5px; color: #94a3b8; }
.eb-filter-bar, .eb-mode-bar { background: #fff; border: 1px solid #e5e7eb; border-radius: 12px; padding: 12px 16px; display: flex; justify-content: space-between; align-items: center; gap: 12px; flex-wrap: wrap; }
.eb-pills { display: flex; gap: 8px; flex-wrap: wrap; }
.eb-pill { border: none; background: #f1f5f9; color: #475569; padding: 6px 12px; border-radius: 999px; font-size: 12px; font-weight: 500; cursor: pointer; }
.eb-pill.active { background: #0f172a; color: #fff; }
.eb-search { border: 1px solid #e2e8f0; border-radius: 8px; padding: 6px 12px; font-size: 12.5px; width: 250px; background: #f8fafc; }
.eb-card { background: #fff; border: 1px solid #e5e7eb; border-radius: 12px; padding: 18px; }
.eb-table { width: 100%; border-collapse: collapse; font-size: 13px; }
.eb-table th { text-align: left; padding: 12px 14px; background: #f8fafc; color: #64748b; font-size: 12px; font-weight: 500; border-bottom: 1px solid #e5e7eb; white-space: nowrap; }
.eb-table td { padding: 14px; border-bottom: 1px solid #f1f5f9; vertical-align: middle; }
.eb-tag { display: inline-flex; align-items: center; padding: 2px 9px; border-radius: 999px; font-size: 11px; font-weight: 600; white-space: nowrap; }
.tag-mcp { background: #eff6ff; color: #1d4ed8; }
.tag-skill { background: #f5f3ff; color: #6d28d9; }
.tag-cli { background: #ecfdf5; color: #047857; }
.tag-live { background: #dcfce7; color: #047857; }
.tag-vmcp { background: #fffbeb; color: #b45309; }
.tag-danger { background: #fef2f2; color: #dc2626; }
.tag-warn { background: #fffbeb; color: #b45309; }
.tag-gray { background: #f1f5f9; color: #475569; }
.eb-mono { font-family: ui-monospace, SFMono-Regular, Menlo, monospace; }
.eb-op-links { display: flex; gap: 12px; white-space: nowrap; }
.eb-link { border: none; background: none; color: #2563eb; font-size: 12.5px; font-weight: 500; cursor: pointer; padding: 0; white-space: nowrap; text-decoration: none; }
.eb-link.muted { color: #475569; }
.eb-link.danger { color: #dc2626; }
.eb-split { display: flex; gap: 16px; align-items: flex-start; }
.eb-left-col { width: 320px; flex-shrink: 0; display: flex; flex-direction: column; gap: 8px; }
.eb-case-item { border: 1px solid #e5e7eb; border-radius: 10px; padding: 12px; cursor: pointer; background: #fff; }
.eb-case-item.active { background: #eff6ff; border-color: #93c5fd; }
.eb-form-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 12px; }
.eb-form-grid-3 { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 12px; }
.eb-field { display: flex; flex-direction: column; gap: 5px; }
.eb-field label { font-size: 12px; font-weight: 600; color: #334155; }
.eb-field input, .eb-field select, .eb-field textarea { border: 1px solid #cbd5e1; border-radius: 8px; padding: 8px 10px; font-size: 13px; background: #fff; }
.eb-tool-select { min-width: 240px; border: 1px solid #cbd5e1; border-radius: 8px; padding: 8px 10px; font-size: 12.5px; background: #f8fafc; }
.eb-fixture-box { margin-top: 14px; background: #f8fafc; border: 1px solid #e2e8f0; border-radius: 10px; padding: 12px 14px; }
.eb-fixture-list { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 10px; }
.eb-fixture-chip { display: inline-flex; align-items: center; gap: 8px; background: #fff; border: 1px solid #cbd5e1; border-radius: 8px; padding: 6px 10px; }
.eb-assert-row { display: flex; gap: 8px; align-items: center; margin-bottom: 8px; }
.eb-assert-row select, .eb-assert-row input { border: 1px solid #e2e8f0; border-radius: 8px; padding: 7px 10px; font-size: 12.5px; }
.eb-preview-box { margin-top: 12px; background: #f8fafc; border: 1px solid #cbd5e1; border-radius: 10px; padding: 12px; }
.eb-preview-box.live-box { background: #ecfdf5; border-color: #a7f3d0; }
.eb-pre { margin: 6px 0 0; font-size: 11.5px; font-family: ui-monospace, Menlo, monospace; white-space: pre-wrap; word-break: break-all; color: #334155; }
.eb-decision-banner { border-radius: 12px; padding: 16px 20px; display: flex; align-items: center; gap: 18px; border: 1px solid #a7f3d0; background: #ecfdf5; color: #065f46; }
.eb-decision-banner.banner-block { border-color: #fecaca; background: #fef2f2; color: #991b1b; }
.eb-decision-banner.banner-warn { border-color: #fde68a; background: #fffbeb; color: #92400e; }
.eb-score-box { background: #fff; border: 1px solid rgba(0,0,0,0.08); border-radius: 10px; padding: 8px 16px; text-align: center; min-width: 96px; }
.eb-tele-bar { display: flex; align-items: center; gap: 12px; flex-wrap: wrap; background: #f8fafc; border: 1px solid #e2e8f0; border-radius: 8px; padding: 8px 12px; margin-bottom: 12px; }
.eb-diff-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 12px; }
.eb-diff-box { border-radius: 10px; padding: 12px 14px; border: 1px solid #e2e8f0; background: #f8fafc; }
.eb-diff-box.cand { background: #f0fdf4; border-color: #bbf7d0; }
.eb-evidence-card { margin-top: 14px; background: #f0fdf4; border: 1px solid #bbf7d0; border-radius: 10px; padding: 12px 14px; }
.eb-guard-card { margin-top: 12px; background: #f8fafc; border: 1px solid #e2e8f0; border-radius: 10px; padding: 12px 14px; }
.eb-seg { display: inline-flex; background: #e2e8f0; border-radius: 8px; padding: 3px; gap: 3px; }
.eb-seg button { border: none; background: transparent; padding: 4px 10px; border-radius: 6px; font-size: 12px; cursor: pointer; color: #475569; white-space: nowrap; }
.eb-seg button.active { background: #fff; color: #0f172a; font-weight: 600; }
.eb-seg button.live-active { background: #059669; color: #fff; font-weight: 600; }
.btn-emerald { background: #059669; color: #fff; border: 1px solid #059669; }
.btn-emerald:hover { background: #047857; }
.eb-modal { background: #fff; border-radius: 14px; padding: 22px; width: 540px; max-width: 94vw; max-height: 92vh; overflow-y: auto; }
.eb-modal-lg { width: 720px; }
.eb-type-cards { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 8px; }
.eb-type-card { display: flex; flex-direction: column; align-items: flex-start; gap: 2px; border: 1px solid #e2e8f0; background: #f8fafc; border-radius: 10px; padding: 9px 10px; cursor: pointer; text-align: left; }
.eb-type-card strong { font-size: 12.5px; color: #334155; }
.eb-type-card span { font-size: 10.5px; color: #64748b; }
.eb-type-card.active { background: #eff6ff; border-color: #2563eb; box-shadow: 0 0 0 1px #2563eb; }
.eb-type-card.active strong { color: #1d4ed8; }
.eb-type-card.active span { color: #3b82f6; }
.eb-asset-dropdown { border: 1px solid #cbd5e1; border-radius: 10px; padding: 4px; max-height: 170px; overflow-y: auto; background: #fff; display: flex; flex-direction: column; gap: 2px; margin-top: 4px; }
.eb-asset-opt { display: flex; justify-content: space-between; align-items: center; gap: 10px; padding: 7px 10px; border-radius: 7px; cursor: pointer; font-size: 12.5px; }
.eb-asset-opt:hover { background: #f8fafc; }
.eb-asset-opt.active { background: #eff6ff; }
.eb-dropzone { display: flex; flex-direction: column; align-items: center; justify-content: center; text-align: center; border: 1.5px dashed #94a3b8; background: #f8fafc; border-radius: 10px; padding: 14px 16px; cursor: pointer; transition: border-color 0.15s, background 0.15s; }
.eb-dropzone:hover, .eb-dropzone.dragging { border-color: #2563eb; background: #eff6ff; }
.eb-upload-preview { display: flex; justify-content: space-between; align-items: center; gap: 8px; background: #ecfdf5; border: 1px solid #a7f3d0; border-radius: 8px; padding: 8px 12px; margin-top: 6px; }
.eb-pulse { border-color: #2563eb !important; box-shadow: 0 0 0 3px rgba(37, 99, 235, 0.2); transition: box-shadow 0.25s, border-color 0.25s; }
@media (max-width: 1080px) {
  .eb-kpis { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .eb-split { flex-direction: column; }
  .eb-left-col { width: 100% !important; }
  .eb-diff-grid, .eb-form-grid-3 { grid-template-columns: 1fr; }
  .eb-type-cards { grid-template-columns: repeat(2, minmax(0, 1fr)); }
}
</style>
