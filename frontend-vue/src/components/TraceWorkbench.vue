<template>
  <div>
    <!-- Sub-view Switcher -->
    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:14px;gap:10px;flex-wrap:wrap">
      <div style="display:inline-flex;gap:6px;background:#f1f5f9;padding:4px;border-radius:8px;border:1px solid #e2e8f0">
        <button
          class="btn btn-sm"
          :class="subView === 'list' ? 'btn-primary' : 'btn-outline'"
          style="border:none"
          @click="subView = 'list'"
        >
          全链路 Trace 检索
        </button>
        <button
          class="btn btn-sm"
          :class="subView === 'analytics' ? 'btn-primary' : 'btn-outline'"
          style="border:none"
          @click="openAnalytics"
        >
          性能与安全风险画像
        </button>
      </div>
      <div style="display:flex;gap:8px;align-items:center;flex-wrap:wrap">
        <select v-model.number="hours" class="form-select" style="width:auto;min-width:120px;padding:6px 10px;font-size:12.5px" @change="reloadActive">
          <option :value="24">近 24 小时</option>
          <option :value="168">近 7 天</option>
          <option :value="720">近 30 天</option>
          <option :value="0">全部时间</option>
        </select>
        <button class="btn btn-outline btn-sm" @click="reloadActive">↻ 刷新追踪数据</button>
      </div>
    </div>

    <!-- ==================== VIEW 1: TRACE LIST ==================== -->
    <template v-if="subView === 'list'">
      <div class="kpi-grid">
        <div class="kpi-card">
          <div style="font-size:12px;color:#6b7280">全链路 Trace 总数</div>
          <div class="kpi-val" style="color:#0f172a">{{ (kpi.totalTraces || 0).toLocaleString() }}</div>
          <div style="font-size:11px;color:#64748b">
            vMCP {{ kpi.rootTypeBreakdown?.VMCP_CALL || 0 }} · MCP {{ (kpi.rootTypeBreakdown?.MCP_CALL || 0) + (kpi.rootTypeBreakdown?.API_PROXY || 0) }} · CLI {{ kpi.rootTypeBreakdown?.CLI_EXEC || 0 }}
          </div>
        </div>
        <div class="kpi-card">
          <div style="font-size:12px;color:#6b7280">全链路 P95 端到端耗时</div>
          <div class="kpi-val" style="color:#1677ff">{{ kpi.p95DurationMs ?? 0 }} ms</div>
          <div style="font-size:11px;color:#64748b">网关纯治理平均开销 {{ kpi.avgGatewayOverheadMs ?? 0 }} ms</div>
        </div>
        <div class="kpi-card">
          <div style="font-size:12px;color:#6b7280">触发安全脱敏 / 拦截链路</div>
          <div class="kpi-val" style="color:#d97706">{{ (kpi.securityHitTraces || 0).toLocaleString() }}</div>
          <div style="font-size:11px;color:#64748b">涵盖 PII 脱敏 · 密钥红线 · SSRF · HITL</div>
        </div>
        <div class="kpi-card">
          <div style="font-size:12px;color:#6b7280">异常 / 熔断链路率</div>
          <div class="kpi-val" style="color:#059669">{{ kpi.abnormalRatePct ?? 0 }}%</div>
          <div style="font-size:11px;color:#64748b">拦截/异常 {{ kpi.abnormalTraces || 0 }} 条 · 明文零落盘</div>
        </div>
      </div>

      <div class="card">
        <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;flex-wrap:wrap;margin-bottom:12px">
          <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center">
            <input
              v-model="q"
              class="form-input"
              style="width:240px;padding:6px 10px"
              placeholder="搜索 TraceID / 工具 / 员工 / 服务..."
              @keydown.enter="loadTraces(1)"
            />
            <select v-model="rootType" class="form-select" style="width:auto;min-width:130px;padding:6px 10px;font-size:12.5px" @change="loadTraces(1)">
              <option value="ALL">全部入口类型</option>
              <option value="VMCP_CALL">vMCP 岗位能力包</option>
              <option value="MCP_CALL">单 MCP 网关</option>
              <option value="API_PROXY">存量 API 代理</option>
              <option value="CLI_EXEC">CLI 云端沙箱 / HITL</option>
            </select>
            <select v-model="statusFilter" class="form-select" style="width:auto;min-width:110px;padding:6px 10px;font-size:12.5px" @change="loadTraces(1)">
              <option value="ALL">全部状态</option>
              <option value="OK">正常 (OK)</option>
              <option value="BLOCKED">已拦截 (BLOCKED)</option>
              <option value="HITL_PENDING">待确认 (HITL)</option>
              <option value="ERROR">异常 (ERROR)</option>
            </select>
            <label style="display:inline-flex;align-items:center;gap:5px;font-size:12.5px;color:#b45309;background:#fffbeb;border:1px solid #fde68a;padding:5px 10px;border-radius:6px;cursor:pointer">
              <input v-model="securityOnly" type="checkbox" @change="loadTraces(1)" />
              <span>仅看安全命中 / 拦截</span>
            </label>
          </div>
          <button class="btn btn-primary btn-sm" @click="loadTraces(1)">检索</button>
        </div>

        <table class="data-table">
          <thead>
            <tr>
              <th>TraceID / 时间</th>
              <th>入口类型与服务</th>
              <th>调用人 / 部门</th>
              <th style="min-width:220px">阶段耗时瀑布微图</th>
              <th>安全护栏命中</th>
              <th>状态 / 操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="t in items" :key="t.traceId">
              <td>
                <a href="javascript:void(0)" style="font-weight:700;color:#1d4ed8;text-decoration:none" @click="openTraceById(t.traceId)">
                  <code>{{ t.traceId }}</code>
                </a>
                <div style="font-size:11px;color:#64748b">{{ t.startedAt }} · {{ t.spanCount }} Spans</div>
              </td>
              <td>
                <span class="badge" :class="rootTypeClass(t.rootType)" style="margin-right:6px">{{ rootTypeLabel(t.rootType) }}</span>
                <strong>{{ t.serviceName || t.serviceCode }}</strong>
                <div style="font-size:11.5px;color:#475569;margin-top:2px">{{ t.operationName }}</div>
              </td>
              <td>
                <strong>{{ t.actorName }}</strong>
                <div style="font-size:11px;color:#64748b">{{ t.orgName }}</div>
              </td>
              <td>
                <div style="display:flex;gap:2px;height:10px;width:100%;max-width:230px;background:#f1f5f9;border-radius:4px;overflow:hidden;margin-bottom:4px">
                  <div
                    v-for="(bar, idx) in (t.stageBars || [])"
                    :key="idx"
                    :title="`${spanKindLabel(bar.spanKind)}: ${bar.durationMs}ms`"
                    :style="{ width: Math.max(bar.widthPct, 5) + '%', background: bar.color, borderRadius: '2px' }"
                  ></div>
                </div>
                <div style="font-size:11px;color:#475569">
                  总耗时 <strong>{{ t.totalDurationMs }} ms</strong>
                  <span style="color:#94a3b8">（治理 {{ t.gatewayOverheadMs }} ms）</span>
                </div>
              </td>
              <td>
                <div style="display:flex;gap:4px;flex-wrap:wrap">
                  <span
                    v-for="tg in (t.securityTags || []).slice(0, 3)"
                    :key="tg"
                    class="badge"
                    :class="secTagClass(tg)"
                  >
                    {{ secTagLabel(tg) }}
                  </span>
                  <span v-if="!t.securityTags || !t.securityTags.length" style="font-size:11.5px;color:#94a3b8">正常放行</span>
                </div>
              </td>
              <td style="white-space:nowrap">
                <span class="badge" :class="statusClass(t.status)" style="margin-right:6px">{{ t.status }}</span>
                <button class="btn-link" @click="openTraceById(t.traceId)">瀑布流 →</button>
              </td>
            </tr>
            <tr v-if="!items.length && !loading">
              <td colspan="6" style="text-align:center;color:#94a3b8;padding:28px">当前筛选条件下暂无 Trace 追踪记录</td>
            </tr>
          </tbody>
        </table>

        <div style="display:flex;justify-content:space-between;align-items:center;margin-top:10px;flex-wrap:wrap;gap:8px;font-size:11.5px;color:#64748b">
          <div>图例：<span style="color:#2563eb">■ 鉴权</span> &nbsp;<span style="color:#7c3aed">■ vMCP</span> &nbsp;<span style="color:#0891b2">■ SSRF</span> &nbsp;<span style="color:#10b981">■ 上游/沙箱</span> &nbsp;<span style="color:#d97706">■ HITL/PII脱敏</span> &nbsp;<span style="color:#dc2626">■ 拦截/熔断</span></div>
          <PaginationBar
            :page="page"
            :page-size="pageSize"
            :total="total"
            :page-sizes="[10, 20, 50]"
            @update:page="(p) => loadTraces(p)"
            @update:page-size="(sz) => { pageSize = sz; loadTraces(1); }"
          />
        </div>
      </div>
    </template>

    <!-- ==================== VIEW 2: ANALYTICS DASHBOARD ==================== -->
    <template v-else>
      <div class="kpi-grid">
        <div class="kpi-card">
          <div style="font-size:12px;color:#6b7280">网关自身治理 P99 延迟</div>
          <div class="kpi-val" style="color:#059669">{{ analytics.gatewayGovernanceP99Ms ?? 0 }} ms</div>
          <div style="font-size:11px;color:#64748b">鉴权 + 契约 + SSRF + 脱敏总耗时</div>
        </div>
        <div class="kpi-card">
          <div style="font-size:12px;color:#6b7280">上游最慢工具 (P95)</div>
          <div class="kpi-val" style="color:#dc2626">{{ analytics.slowestToolP95Ms ?? 0 }} ms</div>
          <div style="font-size:11px;color:#64748b;overflow:hidden;text-overflow:ellipsis;white-space:nowrap">{{ analytics.slowestToolName || '-' }}</div>
        </div>
        <div class="kpi-card">
          <div style="font-size:12px;color:#6b7280">高频触发安全策略服务</div>
          <div class="kpi-val" style="color:#d97706">{{ analytics.highRiskServiceCount || 0 }} 个</div>
          <div style="font-size:11px;color:#64748b">命中 PII / 密钥红线 / 拦截护栏</div>
        </div>
        <div class="kpi-card">
          <div style="font-size:12px;color:#6b7280">累计阻断高危风险</div>
          <div class="kpi-val" style="color:#7c3aed">{{ analytics.blockedRiskCount || 0 }} 次</div>
          <div style="font-size:11px;color:#64748b">Rug-Pull · SSRF · 高危护栏</div>
        </div>
      </div>

      <div style="display:grid;grid-template-columns:1fr 1fr;gap:14px;margin-bottom:14px">
        <!-- Slow Tools P95/P99 -->
        <div class="card" style="margin:0">
          <strong style="font-size:15px;display:block;margin-bottom:12px">慢调用工具 P95 / P99 耗时排行</strong>
          <div v-if="(analytics.slowTools || []).length" style="display:flex;flex-direction:column;gap:12px">
            <div v-for="st in analytics.slowTools" :key="st.serviceCode + st.operationName">
              <div style="display:flex;justify-content:space-between;font-size:12.5px;margin-bottom:4px;gap:8px">
                <span style="font-weight:600;color:#0f172a;overflow:hidden;text-overflow:ellipsis;white-space:nowrap">
                  {{ st.operationName }} <span style="color:#64748b;font-weight:400">({{ st.serviceName || st.serviceCode }})</span>
                </span>
                <span style="white-space:nowrap;font-weight:700" :style="{ color: st.p95Ms >= 500 ? '#dc2626' : (st.p95Ms >= 200 ? '#d97706' : '#059669') }">
                  P95 {{ st.p95Ms }}ms · P99 {{ st.p99Ms }}ms
                </span>
              </div>
              <div style="height:8px;background:#f1f5f9;border-radius:4px;overflow:hidden">
                <div
                  :style="{
                    width: Math.min(100, Math.max(8, Math.round((st.p95Ms / maxSlowP95) * 100))) + '%',
                    height: '100%',
                    background: st.p95Ms >= 500 ? '#dc2626' : (st.p95Ms >= 200 ? '#f59e0b' : '#2563eb'),
                    borderRadius: '4px'
                  }"
                ></div>
              </div>
            </div>
          </div>
          <div v-else style="color:#94a3b8;font-size:12.5px;padding:18px 0;text-align:center">暂无上游耗时数据</div>
        </div>

        <!-- Risk Services Top -->
        <div class="card" style="margin:0">
          <strong style="font-size:15px;display:block;margin-bottom:12px">高频安全拦截与敏感脱敏风险画像</strong>
          <div v-if="(analytics.riskServices || []).length" style="display:flex;flex-direction:column;gap:10px">
            <div
              v-for="rs in analytics.riskServices"
              :key="rs.serviceCode"
              style="display:flex;justify-content:space-between;align-items:center;gap:10px;padding:10px 12px;background:#f8fafc;border:1px solid #e2e8f0;border-radius:8px"
            >
              <div>
                <div style="font-size:13px;font-weight:700;color:#0f172a">
                  {{ rs.serviceName }} <code style="font-size:11px;color:#64748b">{{ rs.serviceCode }}</code>
                </div>
                <div style="font-size:11.5px;color:#475569;margin-top:3px">
                  <span v-if="rs.piiHits">PII 脱敏 {{ rs.piiHits }} · </span>
                  <span v-if="rs.secretRedlineHits" style="color:#dc2626;font-weight:600">密钥红线 {{ rs.secretRedlineHits }} · </span>
                  <span v-if="rs.ssrfBlocks" style="color:#dc2626">SSRF 拦截 {{ rs.ssrfBlocks }} · </span>
                  <span v-if="rs.rugPullBlocks" style="color:#dc2626;font-weight:600">防投毒熔断 {{ rs.rugPullBlocks }} · </span>
                  <span v-if="rs.hitlOrGuardHits">HITL/护栏 {{ rs.hitlOrGuardHits }} · </span>
                  <span>{{ rs.orgName }}</span>
                </div>
              </div>
              <div style="display:flex;align-items:center;gap:8px;flex-shrink:0">
                <span class="badge" :class="rs.riskLevel === 'HIGH' ? 'badge-red' : (rs.riskLevel === 'MEDIUM' ? 'badge-amber' : 'badge-blue')">
                  {{ rs.riskLevel === 'HIGH' ? '高关注' : (rs.riskLevel === 'MEDIUM' ? '中关注' : '受控') }}
                </span>
                <button class="btn btn-outline btn-sm" @click="goToAsset(rs.serviceCode)">去整改 →</button>
              </div>
            </div>
          </div>
          <div v-else style="color:#94a3b8;font-size:12.5px;padding:18px 0;text-align:center">暂无安全风险命中</div>
        </div>
      </div>

      <!-- Org Risk Breakdown -->
      <div class="card">
        <strong style="font-size:15px;display:block;margin-bottom:10px">按部门 / 组织调用与风险分布</strong>
        <table class="data-table">
          <thead><tr><th>部门 / 组织</th><th>全链路 Trace 数</th><th>安全脱敏 / 策略命中</th><th>熔断 / 拦截次数</th></tr></thead>
          <tbody>
            <tr v-for="o in (analytics.orgRiskBreakdown || [])" :key="o.orgCode">
              <td><strong>{{ o.orgName }}</strong> <code style="font-size:11px;color:#94a3b8">{{ o.orgCode }}</code></td>
              <td>{{ o.traceCount }}</td>
              <td><span class="badge" :class="o.securityHits > 0 ? 'badge-amber' : 'badge-green'">{{ o.securityHits }} 次</span></td>
              <td><span class="badge" :class="o.blockedCount > 0 ? 'badge-red' : 'badge-gray'">{{ o.blockedCount }} 次</span></td>
            </tr>
          </tbody>
        </table>
      </div>
    </template>

    <!-- ==================== WATERFALL DETAIL MODAL / DRAWER ==================== -->
    <Teleport to="body">
      <div
        v-if="detail"
        style="position:fixed;inset:0;z-index:2000;background:rgba(15,23,42,0.55);backdrop-filter:blur(2px);display:flex;align-items:center;justify-content:center;padding:20px"
        @click.self="detail = null"
      >
        <div
          style="background:#ffffff;border-radius:14px;box-shadow:0 24px 60px rgba(15,23,42,0.28);padding:20px 22px;max-width:1160px;width:96vw;max-height:90vh;overflow:auto;border:1px solid #e2e8f0"
        >
        <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:12px;margin-bottom:12px">
          <div>
            <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap">
              <strong style="font-size:17px">全链路 Trace 瀑布流 · <code>{{ detail.summary?.traceId }}</code></strong>
              <span class="badge" :class="statusClass(detail.summary?.status)">{{ detail.summary?.status }}</span>
              <span class="badge" :class="rootTypeClass(detail.summary?.rootType)">{{ rootTypeLabel(detail.summary?.rootType) }}</span>
            </div>
            <div style="font-size:12px;color:#64748b;margin-top:4px">
              调用人：<strong>{{ detail.summary?.actorName }}</strong>（{{ detail.summary?.orgName }}） ·
              总耗时：<strong>{{ detail.summary?.totalDurationMs }} ms</strong>（网关纯治理 {{ detail.summary?.gatewayOverheadMs }} ms / {{ detail.summary?.gatewayOverheadPct }}%） ·
              共 {{ (detail.spans || []).length }} 个 Span
            </div>
          </div>
          <div style="display:flex;gap:8px">
            <button class="btn btn-outline btn-sm" @click="exportSingleTrace">↓ 导出该 Trace</button>
            <button class="btn btn-outline btn-sm" @click="detail = null">关闭</button>
          </div>
        </div>

        <div style="display:grid;grid-template-columns:minmax(0,1.45fr) minmax(300px,1fr);gap:14px;align-items:start">
          <!-- Left: Gantt Waterfall -->
          <div style="background:#ffffff;border:1px solid #e2e8f0;border-radius:10px;padding:12px">
            <div style="display:flex;justify-content:space-between;font-size:11.5px;color:#64748b;margin-bottom:8px;padding-bottom:6px;border-bottom:1px solid #f1f5f9">
              <span><strong>调用阶段与 Span 树</strong></span>
              <span>0 ms ───── {{ Math.round((detail.totalWindowMs || 1) / 2) }} ms ───── {{ detail.totalWindowMs }} ms</span>
            </div>
            <div style="display:flex;flex-direction:column;gap:8px">
              <div
                v-for="(sp, idx) in (detail.spans || [])"
                :key="sp.spanId"
                @click="selectedSpan = sp"
                style="cursor:pointer;padding:9px 10px;border-radius:8px;border:1px solid #e2e8f0;transition:all .15s"
                :style="{
                  marginLeft: (sp.depth * 14) + 'px',
                  background: selectedSpan && selectedSpan.spanId === sp.spanId ? '#fffbeb' : '#f8fafc',
                  borderColor: selectedSpan && selectedSpan.spanId === sp.spanId ? '#f59e0b' : '#e2e8f0'
                }"
              >
                <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;margin-bottom:6px">
                  <div style="font-size:12.5px;font-weight:700;color:#0f172a;display:flex;align-items:center;gap:6px;flex-wrap:wrap">
                    <span>{{ idx + 1 }}. {{ sp.operationName }}</span>
                    <span v-if="sp.isBottleneck" class="badge badge-amber">耗时瓶颈</span>
                    <span v-if="sp.status === 'BLOCKED'" class="badge badge-red">已拦截</span>
                  </div>
                  <span style="font-size:11.5px;font-weight:700;color:#334155;white-space:nowrap">{{ sp.durationMs }} ms</span>
                </div>
                <div style="position:relative;height:14px;background:#e2e8f0;border-radius:4px;overflow:hidden">
                  <div
                    :style="{
                      position: 'absolute',
                      left: sp.offsetPct + '%',
                      width: sp.widthPct + '%',
                      top: '0',
                      bottom: '0',
                      background: sp.color,
                      borderRadius: '4px'
                    }"
                  ></div>
                </div>
                <div style="display:flex;justify-content:space-between;align-items:center;margin-top:5px;font-size:11px;color:#64748b">
                  <span>{{ spanKindLabel(sp.spanKind) }} · +{{ sp.offsetMs }}ms</span>
                  <div style="display:flex;gap:4px;flex-wrap:wrap">
                    <span v-for="tg in (sp.securityTags || [])" :key="tg" class="badge" :class="secTagClass(tg)">{{ secTagLabel(tg) }}</span>
                  </div>
                </div>
              </div>
            </div>
          </div>

          <!-- Right: Selected Span Inspector -->
          <div v-if="selectedSpan" style="background:#ffffff;border:1.5px solid #f59e0b;border-radius:10px;padding:14px;display:flex;flex-direction:column;gap:10px">
            <div style="display:flex;align-items:center;gap:6px;flex-wrap:wrap">
              <span class="badge badge-amber">{{ spanKindLabel(selectedSpan.spanKind) }}</span>
              <span class="badge" :class="statusClass(selectedSpan.status)">{{ selectedSpan.status }}</span>
            </div>
            <div style="font-size:14px;font-weight:700;color:#0f172a">{{ selectedSpan.operationName }}</div>
            <div style="font-size:11.5px;color:#64748b">
              SpanID: <code>{{ selectedSpan.spanId }}</code> · 起始 +{{ selectedSpan.offsetMs }}ms · 耗时 <strong>{{ selectedSpan.durationMs }} ms</strong>
            </div>

            <div v-if="selectedSpan.errorCode || selectedSpan.errorMessage" style="background:#fef2f2;border:1px solid #fecaca;border-radius:8px;padding:8px 10px;font-size:12px;color:#b91c1c">
              <strong>异常 / 拦截原因：</strong><code>{{ selectedSpan.errorCode }}</code> {{ selectedSpan.errorMessage }}
            </div>

            <div style="background:#f8fafc;border:1px solid #e2e8f0;border-radius:8px;padding:8px 10px">
              <div style="font-size:11.5px;font-weight:700;color:#334155;margin-bottom:4px">脱敏入参摘要</div>
              <pre style="margin:0;font-size:11px;white-space:pre-wrap;word-break:break-all;color:#334155">{{ selectedSpan.inputPreview || '（无）' }}</pre>
            </div>

            <div style="background:#0f172a;border-radius:8px;padding:10px 12px">
              <div style="font-size:11.5px;font-weight:700;color:#93c5fd;margin-bottom:4px">脱敏出参摘要（明文永不落盘）</div>
              <pre style="margin:0;font-size:11px;white-space:pre-wrap;word-break:break-all;color:#e2e8f0">{{ selectedSpan.outputPreview || '（无）' }}</pre>
            </div>

            <div style="display:flex;gap:8px;flex-wrap:wrap">
              <button v-if="selectedSpan.serviceCode" class="btn btn-primary btn-sm" @click="goToAsset(selectedSpan.serviceCode)">
                跳转关联资产 →
              </button>
              <button class="btn btn-outline btn-sm" @click="detail = null; router.push('/console/c13')">查看运行时防护规则</button>
            </div>
          </div>
        </div>
      </div>
    </div>
    </Teleport>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from "vue";
import { useRouter } from "vue-router";
import PaginationBar from "./PaginationBar.vue";
import { api, toast } from "../api.js";

const router = useRouter();

const subView = ref("list");
const hours = ref(168);
const q = ref("");
const rootType = ref("ALL");
const statusFilter = ref("ALL");
const securityOnly = ref(false);
const page = ref(1);
const pageSize = ref(10);
const total = ref(0);
const loading = ref(false);
const kpi = ref({});
const items = ref([]);
const analytics = ref({});
const detail = ref(null);
const selectedSpan = ref(null);

const maxSlowP95 = computed(() => {
  const arr = analytics.value?.slowTools || [];
  return Math.max(100, ...arr.map((x) => Number(x.p95Ms || 0)));
});

function rootTypeLabel(rt) {
  return { VMCP_CALL: "vMCP 岗位包", MCP_CALL: "单 MCP", API_PROXY: "API 代理", CLI_EXEC: "CLI 沙箱" }[rt] || rt;
}
function rootTypeClass(rt) {
  return { VMCP_CALL: "badge-purple", MCP_CALL: "badge-blue", API_PROXY: "badge-blue", CLI_EXEC: "badge-green" }[rt] || "badge-gray";
}
function spanKindLabel(k) {
  return {
    GATEWAY_AUTH: "网关鉴权",
    BUNDLE_DISPATCH: "vMCP 路由分发",
    CONTRACT_GUARD: "防 Rug-Pull 契约校验",
    SSRF_GUARD: "SSRF 出网护栏",
    UPSTREAM_PROXY: "上游服务代理",
    CLI_SANDBOX: "CLI 云端沙箱",
    HITL_WAIT: "高危 HITL 确认",
    PII_REDACT: "PII / 密钥脱敏",
  }[k] || k;
}
function statusClass(s) {
  if (s === "OK") return "badge-green";
  if (s === "BLOCKED" || s === "ERROR") return "badge-red";
  return "badge-amber";
}
function secTagLabel(t) {
  if (t.startsWith("PII_REDACTED:")) return `PII 脱敏 ×${t.split(":")[1]}`;
  if (t.startsWith("SECRET_REDLINE:")) return `密钥红线 ×${t.split(":")[1]}`;
  return {
    CONTRACT_OK: "契约正常",
    SSRF_PASS: "SSRF 放行",
    SSRF_BLOCKED: "SSRF 拦截",
    RUG_PULL_BLOCKED: "防投毒熔断",
    LOCAL_ISOLATION: "局部隔离",
    HITL_APPROVED: "HITL 已放行",
    HITL_PENDING: "HITL 待确认",
    CLI_GUARD_BLOCKED: "CLI 护栏拦截",
    DYNAMIC_SEARCH: "动态工具发现",
    SANDBOX_ISOLATED: "沙箱隔离",
    SLOW_UPSTREAM: "上游慢调用",
  }[t] || t;
}
function secTagClass(t) {
  if (t.includes("BLOCKED") || t.startsWith("SECRET_REDLINE")) return "badge-red";
  if (t.startsWith("PII_REDACTED") || t.includes("HITL") || t.includes("SLOW") || t.includes("ISOLATION")) return "badge-amber";
  return "badge-green";
}

async function loadTraces(targetPage = page.value) {
  page.value = targetPage;
  loading.value = true;
  try {
    const qs = new URLSearchParams({
      q: q.value,
      rootType: rootType.value,
      status: statusFilter.value,
      securityOnly: String(securityOnly.value),
      hours: String(hours.value),
      page: String(page.value),
      pageSize: String(pageSize.value),
    });
    const r = await api(`/api/v1/console/traces?${qs.toString()}`);
    kpi.value = r.kpi || {};
    items.value = r.items || [];
    total.value = r.total || 0;
  } catch (e) {
    toast(e?.message || "加载全链路 Trace 失败");
  } finally {
    loading.value = false;
  }
}

async function loadAnalytics() {
  try {
    analytics.value = await api(`/api/v1/console/traces/analytics?hours=${hours.value}`);
  } catch (e) {
    toast(e?.message || "加载风险与耗时画像失败");
  }
}

function openAnalytics() {
  subView.value = "analytics";
  loadAnalytics();
}

function reloadActive() {
  if (subView.value === "analytics") loadAnalytics();
  else loadTraces(page.value);
}

async function openTraceById(traceId) {
  if (!traceId) return;
  try {
    const r = await api(`/api/v1/console/traces/${encodeURIComponent(traceId)}`);
    detail.value = r;
    const spans = r.spans || [];
    selectedSpan.value = spans.find((s) => s.status === "BLOCKED" || s.spanKind === "PII_REDACT")
      || spans.find((s) => s.isBottleneck)
      || spans[0]
      || null;
  } catch (e) {
    toast(e?.message || "未找到该 TraceID 的详细 Span 瀑布流");
  }
}

function exportSingleTrace() {
  if (!detail.value) return;
  const blob = new Blob([JSON.stringify(detail.value, null, 2)], { type: "application/json;charset=utf-8;" });
  const a = document.createElement("a");
  a.href = URL.createObjectURL(blob);
  a.download = `trace_${detail.value.summary?.traceId || "detail"}.json`;
  a.click();
  toast("✓ 已导出脱敏 Trace JSON");
}

function goToAsset(code) {
  detail.value = null;
  if (!code) return;
  if (code.startsWith("M")) router.push(`/portal/mcp/${encodeURIComponent(code)}`);
  else if (code.startsWith("CLI")) router.push("/console/c11");
  else if (code.startsWith("B") || code.startsWith("vmcp-")) router.push("/console/c12");
  else if (code.startsWith("S")) router.push("/portal/skills");
  else router.push("/console/c13");
}

defineExpose({ openTraceById, loadTraces });

onMounted(() => {
  loadTraces(1);
});
</script>
