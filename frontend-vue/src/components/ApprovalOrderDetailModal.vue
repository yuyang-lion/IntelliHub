<template>
  <div v-if="orderNo" class="backdrop" style="z-index:260" @click.self="closeModal">
    <div v-if="loading && !detailRow" class="pc-form-modal" style="align-items:center;justify-content:center;height:320px;max-width:520px">
      <div style="color:#64748b;font-size:13.5px">正在加载审批单详情...</div>
    </div>

    <div v-else-if="detailRow" class="pc-form-modal" :class="{ fullscreen: formFullscreen }">
      <!-- 浅蓝渐变头部 -->
      <div class="pc-form-head">
        <div style="font-size:15px;font-weight:700;color:#111827;overflow:hidden;text-overflow:ellipsis;white-space:nowrap">
          {{ detailRow.title }}
        </div>
        <div style="display:flex;align-items:center;gap:8px;flex-shrink:0">
          <button
            v-if="detailRow.flowStatus === 'WITHDRAWN' || detailRow.flowStatus === 'DRAFT'"
            type="button"
            class="btn btn-primary btn-sm"
            @click="doAction('RESUBMIT', true)"
          >
            重新提交
          </button>
          <button type="button" class="btn btn-secondary btn-sm" @click="formFullscreen = !formFullscreen">
            {{ formFullscreen ? '退出全屏' : '⤢ 全屏' }}
          </button>
          <button type="button" class="btn btn-secondary btn-sm" @click="closeModal">✕</button>
        </div>
      </div>

      <!-- 主体双栏 -->
      <div class="pc-form-body">
        <!-- 左侧结构化双列表单区 -->
        <div class="pc-form-left">
          <div style="margin-bottom:12px;display:flex;justify-content:space-between;align-items:center">
            <span class="badge badge-gray">单号：{{ detailRow.orderNo }}</span>
            <button v-if="historyCollapsed" type="button" class="btn btn-outline btn-sm" @click="historyCollapsed = false">
              ⇤ 展开审批记录
            </button>
          </div>

          <!-- 申请人抬头 + 印章 -->
          <div style="display:flex;justify-content:space-between;align-items:center;gap:16px;margin-bottom:18px;flex-wrap:wrap">
            <div style="display:flex;align-items:center;gap:14px">
              <div style="width:50px;height:50px;border-radius:50%;background:#dbeafe;color:#1d4ed8;display:flex;align-items:center;justify-content:center;font-size:20px;font-weight:700">
                {{ (detailRow.applicantName || '张').slice(0, 1) }}
              </div>
              <div>
                <div style="font-size:16px;font-weight:700;color:#111827">{{ detailRow.applicantName }}</div>
                <div style="font-size:12px;color:#4b5563;margin:3px 0">
                  🏛 {{ detailRow.applicantDept }} &nbsp;·&nbsp; 组织编码：{{ detailRow.orgCode }}
                </div>
                <span style="display:inline-block;background:#1f2937;color:#fff;font-size:11px;padding:2px 8px;border-radius:5px">
                  集团总部 · 集团数智化部 · {{ detailRow.applicantDept }}
                </span>
              </div>
            </div>
            <div style="display:flex;align-items:center;gap:16px">
              <div
                class="pc-seal"
                :class="detailRow.status === 'APPROVED' ? 'approved' : detailRow.status === 'REJECTED' ? 'rejected' : 'pending'"
              >
                {{ detailRow.status === 'APPROVED' ? '已通过' : detailRow.status === 'REJECTED' ? '已驳回' : '审批中' }}
              </div>
            </div>
          </div>

          <!-- v5.2 评测基准准入门禁徽章（仅当该资产关联了评测集时展示） -->
          <div
            v-if="evalGate && evalGate.hasSuite && evalGate.runId"
            style="margin-bottom:14px;padding:10px 14px;border-radius:10px;display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap;font-size:12.5px"
            :style="evalGate.gateDecision === 'BLOCK'
              ? 'background:#fef2f2;border:1px solid #fecaca;color:#991b1b'
              : evalGate.gateDecision === 'WARN'
                ? 'background:#fffbeb;border:1px solid #fde68a;color:#92400e'
                : 'background:#ecfdf5;border:1px solid #a7f3d0;color:#065f46'"
          >
            <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap">
              <span
                class="badge"
                :class="evalGate.gateDecision === 'BLOCK' ? 'badge-red' : evalGate.gateDecision === 'WARN' ? 'badge-amber' : 'badge-green'"
              >
                评测门禁 {{ evalGate.gateDecision }}
              </span>
              <strong>{{ evalGate.totalScore }} 分</strong>
              <span v-if="evalGate.baselineScoreDelta != null">
                （较基线 {{ evalGate.baselineScoreDelta >= 0 ? '+' : '' }}{{ evalGate.baselineScoreDelta }}）
              </span>
              <span v-if="evalGate.regressCount > 0">· 退化 {{ evalGate.regressCount }} 条</span>
              <span style="opacity:0.85">· {{ evalGate.suiteName }}</span>
            </div>
            <button type="button" class="btn btn-outline btn-sm" @click="openEvalReport">
              查看回归报告 →
            </button>
          </div>

          <!-- 网络开通单 -->
          <template v-if="detailRow.orderType === 'NET_POLICY'">
            <div class="pc-sec-title">▎ 网络开通与外联放行申请信息</div>
            <table class="pc-kv-table">
              <tbody>
                <tr>
                  <th>目标系统名称</th><td>{{ detailRow.formInfo?.systemName || detailRow.mcpName }}</td>
                  <th>申请单号</th><td><code>{{ detailRow.formInfo?.policyNo || detailRow.mcpCode }}</code></td>
                </tr>
                <tr>
                  <th>目标地址 / 网段</th><td><code>{{ detailRow.formInfo?.targetPattern || '—' }}</code></td>
                  <th>允许协议与端口</th><td><code>{{ detailRow.formInfo?.port || detailRow.formInfo?.allowedPorts || '—' }}</code></td>
                </tr>
                <tr>
                  <th>网络流向与平面</th><td>{{ detailRow.formInfo?.route || '—' }}</td>
                  <th>流程类型</th><td>{{ detailRow.processName }}</td>
                </tr>
                <tr>
                  <th>申请理由与用途</th>
                  <td colspan="3">{{ detailRow.reason || '按企业网络安全规范申请开通外联访问通道。' }}</td>
                </tr>
              </tbody>
            </table>

            <div class="pc-sec-title" style="margin-top:16px">▎ 审批生效与安全基线</div>
            <table class="pc-kv-table">
              <tbody>
                <tr>
                  <th>审批通过后动作</th>
                  <td>
                    <span v-if="detailRow.formInfo?.egressRuleId" class="badge badge-green">
                      已自动加入外联允许名单（{{ detailRow.formInfo.egressRuleId }}）
                    </span>
                    <span v-else style="color:#1d4ed8">审批通过后将自动加入「允许平台调用的外部系统」名单</span>
                  </td>
                  <th>匹配 BPMN 流程</th><td>{{ detailRow.workflowName }}</td>
                </tr>
                <tr>
                  <th>创建时间</th><td>{{ detailRow.createdAt }}</td>
                  <th>职责分离校验</th><td><span class="badge badge-green">SOD-001 生效中</span></td>
                </tr>
              </tbody>
            </table>
          </template>

          <!-- 高危 CLI HITL -->
          <template v-else-if="detailRow.orderType === 'CLI_HITL'">
            <div class="pc-sec-title" style="color:#b91c1c">▎ 高危 CLI 本地终端执行确认单（HITL 异步挂起）</div>
            <table class="pc-kv-table">
              <tbody>
                <tr>
                  <th>CLI 工具与编码</th>
                  <td><strong>{{ detailRow.appName }}</strong> (<code>{{ detailRow.formInfo?.cliCode || detailRow.mcpCode }}</code>)</td>
                  <th>高危子命令</th>
                  <td><code style="color:#b91c1c;font-weight:700">{{ detailRow.formInfo?.commandName }} {{ detailRow.formInfo?.subcommand }}</code></td>
                </tr>
                <tr>
                  <th>脱敏参数摘要</th>
                  <td colspan="3"><code>{{ detailRow.formInfo?.maskedArgs || '（无额外参数）' }}</code></td>
                </tr>
                <tr>
                  <th>发起终端宿主</th>
                  <td>
                    {{ detailRow.formInfo?.clientHost || 'ih-wrapper' }}
                    <span v-if="detailRow.formInfo?.clientCliVersion">({{ detailRow.formInfo.clientCliVersion }})</span>
                  </td>
                  <th>追踪 TraceID</th><td><code>{{ detailRow.formInfo?.traceId || '—' }}</code></td>
                </tr>
                <tr>
                  <th>放行后安全动作</th>
                  <td colspan="3">
                    <span v-if="detailRow.formInfo?.claimed" class="badge badge-green">
                      ✓ 本地终端已一次性领取 60s 零落盘凭据并继续执行（{{ detailRow.formInfo.claimedAt }}）
                    </span>
                    <span v-else-if="detailRow.status === 'APPROVED'" class="badge badge-blue">
                      已放行 · 等待本地 ih 终端轮询领取一次性 60s 零落盘执行票据
                    </span>
                    <span v-else-if="detailRow.status === 'REJECTED'" class="badge badge-red">
                      已驳回 · 终端挂起进程将自动终止（退出码 43）
                    </span>
                    <span v-else style="color:#b45309;font-weight:600">
                      ⏳ 本地 ih 启动器正在轮询等待中；点击「同意」后将在 2 秒内自动下发一次性 60s 内存态凭据并继续执行
                    </span>
                  </td>
                </tr>
                <tr>
                  <th>职责分离与有效期</th>
                  <td><span class="badge badge-green">SOD-001 禁止自审</span> · 挂起超时 300s</td>
                  <th>触发详情</th><td>{{ detailRow.reason }}</td>
                </tr>
              </tbody>
            </table>
          </template>

          <!-- 通用 MCP / Skill / CLI 发布与授权单 -->
          <template v-else>
            <div class="pc-sec-title">▎ 申请基本信息</div>
            <table class="pc-kv-table">
              <tbody>
                <tr>
                  <th>目标能力服务</th><td>{{ detailRow.mcpName }}</td>
                  <th>服务编码</th><td><code>{{ detailRow.mcpCode }}</code></td>
                </tr>
                <tr>
                  <th>订购应用名称</th><td>{{ detailRow.appName }}</td>
                  <th>流程类型</th><td>{{ detailRow.processName }}</td>
                </tr>
                <tr>
                  <th>调用模式</th><td>{{ detailRow.formInfo?.invokeMode || 'REMOTE' }}</td>
                  <th>所属分类</th><td>{{ detailRow.formInfo?.categoryName || 'AI 智能与大模型' }}</td>
                </tr>
                <tr>
                  <th>申请理由与备注</th>
                  <td colspan="3">{{ detailRow.reason || '按企业标准规范发起申请与接入审批。' }}</td>
                </tr>
              </tbody>
            </table>

            <div class="pc-sec-title" style="margin-top:16px">▎ 授权能力与安全基线</div>
            <table class="pc-kv-table">
              <tbody>
                <tr>
                  <th>网关 Endpoint</th><td><code>{{ detailRow.formInfo?.endpoint || '—' }}</code></td>
                  <th>鉴权模式</th><td>{{ detailRow.formInfo?.authMode || 'OAUTH21_OR_BEARER' }}</td>
                </tr>
                <tr>
                  <th>令牌隔离机制</th><td>{{ detailRow.formInfo?.identityMode || 'OBO_TOKEN_EXCHANGE' }}</td>
                  <th>匹配 BPMN 流程</th><td>{{ detailRow.workflowName }}</td>
                </tr>
                <tr>
                  <th>创建时间</th><td>{{ detailRow.createdAt }}</td>
                  <th>职责分离校验</th><td><span class="badge badge-green">SOD-001 生效中</span></td>
                </tr>
              </tbody>
            </table>
          </template>

          <!-- 网关/Skill 4 步安全核验探测 -->
          <div
            v-if="['PUBLISH_VERIFY','SKILL_PUBLISH','MCP_VERSION_PUBLISH','SKILL_VERSION_PUBLISH'].includes(detailRow.orderType)"
            style="background:#f0fdf4;border:1px solid #86efac;border-radius:8px;padding:12px 14px;margin-top:16px"
          >
            <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px;gap:8px;flex-wrap:wrap">
              <strong style="color:#166534;font-size:13px">
                {{ ['SKILL_PUBLISH','SKILL_VERSION_PUBLISH'].includes(detailRow.orderType) ? '🛡️ Skill 4 步安全规范自动核验（SKILL.md 扫描）' : '⚡ 网关一键连通性自动探测（4 步协议验证）' }}
              </strong>
              <button type="button" class="btn btn-outline btn-sm" :disabled="probingOrder" @click="runOrderProbe">
                {{ probingOrder ? '核验中...' : (detailRow.probeReport ? '重新核验' : '立即核验') }}
              </button>
            </div>
            <template v-if="detailRow.probeReport?.steps?.length">
              <div v-for="s in detailRow.probeReport.steps" :key="s.step" style="font-size:12px;color:#14532d;margin-bottom:3px">
                ✓ {{ s.step }} — {{ s.detail }} ({{ s.latencyMs }}ms)
              </div>
            </template>
            <div v-else style="font-size:12px;color:#15803d">可手动探测，或由 BPMN 2.0 引擎流转至 GATEWAY_PROBE 节点时自动执行。</div>
          </div>
        </div>

        <!-- 右侧可收起审批历史侧栏（审批记录 & BPMN 2.0 流程图） -->
        <aside v-if="!historyCollapsed" class="pc-form-right" :class="{ wide: rightTab === 'bpmn' }">
          <div style="display:flex;flex-direction:column;flex:1;min-height:0">
            <div style="display:flex;justify-content:space-between;align-items:center;padding-bottom:10px;border-bottom:1px solid #e5e7eb;margin-bottom:12px">
              <div style="display:flex;gap:14px;align-items:center">
                <button type="button" class="btn-link" style="color:#6b7280;font-weight:700" title="收起右侧栏" @click="historyCollapsed = true">⇥</button>
                <button
                  type="button"
                  class="btn-link"
                  :style="{ color: rightTab === 'history' ? '#1d4ed8' : '#6b7280', fontWeight: rightTab === 'history' ? 700 : 400 }"
                  @click="switchRightTab('history')"
                >
                  审批记录
                </button>
                <button
                  type="button"
                  class="btn-link"
                  :style="{ color: rightTab === 'bpmn' ? '#1d4ed8' : '#6b7280', fontWeight: rightTab === 'bpmn' ? 700 : 400 }"
                  @click="switchRightTab('bpmn')"
                >
                  流程图
                </button>
              </div>
              <span v-if="rightTab === 'bpmn'" class="badge badge-blue" style="font-size:10.5px">BPMN 2.0</span>
            </div>

            <!-- Tab 1: 审批记录 -->
            <template v-if="rightTab === 'history'">
              <div style="margin-bottom:12px">
                <div style="display:flex;justify-content:space-between;font-size:11.5px;margin-bottom:5px">
                  <span style="color:#4b5563;font-weight:600">当前审批进度</span>
                  <strong style="color:#2563eb">{{ detailRow.progressDone }} / {{ detailRow.progressTotal }} 节点 ({{ detailRow.progressPct }}%)</strong>
                </div>
                <div style="height:6px;background:#e5e7eb;border-radius:999px;overflow:hidden">
                  <div
                    :style="{
                      width: (detailRow.progressPct || 0) + '%',
                      height: '100%',
                      background: detailRow.status === 'REJECTED' ? '#ef4444' : detailRow.status === 'APPROVED' ? '#10b981' : '#3370ff',
                      borderRadius: '999px',
                      transition: 'width 0.3s'
                    }"
                  ></div>
                </div>
              </div>

              <div
                v-if="detailRow.status === 'PENDING' && detailRow.flowStatus === 'RUNNING' && detailRow.assignees?.length"
                style="background:#eff6ff;border:1px solid #bfdbfe;border-radius:8px;padding:10px 12px;margin-bottom:14px"
              >
                <div style="font-size:11px;color:#1d4ed8;font-weight:700;margin-bottom:6px">
                  下个节点审批人 · {{ detailRow.currentNodeName }}
                </div>
                <div style="display:flex;flex-wrap:wrap;gap:6px">
                  <span
                    v-for="ap in detailRow.assignees"
                    :key="ap.userId"
                    class="pc-user-pill"
                    style="background:#fff;border:1px solid #dbeafe;cursor:pointer"
                    @click="openUserCard(ap.userId, ap.name)"
                  >
                    <span class="pc-av" style="background:#d1fae5;color:#047857">{{ (ap.name || '审').slice(0, 1) }}</span>
                    <span><strong>{{ ap.name }}</strong> · {{ ap.role }}</span>
                  </span>
                </div>
              </div>

              <div class="pc-timeline">
                <div v-for="(step, idx) in detailRow.timeline || []" :key="idx" class="pc-tl-row">
                  <div class="pc-tl-rail">
                    <span
                      class="pc-tl-ring"
                      :class="step.status === 'PENDING' ? 'blue' : (step.status === 'APPROVE' || step.status === 'AUTO_PASS') ? 'green' : step.status === 'REJECT' ? 'red' : 'gray'"
                    >
                      <span class="pc-tl-core"></span>
                    </span>
                    <span
                      v-if="idx < (detailRow.timeline || []).length - 1"
                      class="pc-tl-line"
                      :class="step.status === 'PENDING' ? 'blue' : (step.status === 'APPROVE' || step.status === 'AUTO_PASS') ? 'green' : 'gray'"
                    ></span>
                  </div>
                  <div class="pc-tl-card" :style="{ borderColor: step.status === 'PENDING' ? '#93c5fd' : '#e5e7eb' }">
                    <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:6px">
                      <span
                        class="badge"
                        :class="step.status === 'PENDING' ? 'badge-blue' : (step.status === 'APPROVE' || step.status === 'AUTO_PASS') ? 'badge-green' : step.status === 'REJECT' ? 'badge-red' : 'badge-gray'"
                      >
                        {{ step.statusLabel }}
                      </span>
                      <span style="font-size:10.5px;color:#9ca3af">{{ step.time }}</span>
                    </div>
                    <div style="display:flex;align-items:center;gap:6px;margin-bottom:4px;font-size:12px">
                      <span class="pc-av" style="width:20px;height:20px;font-size:10px">{{ (step.operator || '审').slice(0, 1) }}</span>
                      <strong>{{ step.operator }}</strong>
                      <span style="color:#6b7280;font-size:11px">· {{ step.role }}</span>
                    </div>
                    <div class="pc-tl-comment" v-html="sanitizeRichHtml(step.comment)"></div>
                  </div>
                </div>
              </div>
            </template>

            <!-- Tab 2: BPMN 2.0 流程图 -->
            <template v-else>
              <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px;flex-wrap:wrap;gap:6px">
                <div style="font-size:12px;font-weight:700;color:#111827">{{ detailRow.workflowName || 'BPMN 2.0 审批流程图' }}</div>
                <div style="display:flex;align-items:center;gap:6px">
                  <button type="button" class="btn btn-outline btn-sm" style="padding:2px 8px;font-size:11px" @click="fitBpmn">自适应</button>
                  <button type="button" class="btn btn-outline btn-sm" style="padding:2px 8px;font-size:11px" @click="zoomBpmn(0.2)">+</button>
                  <button type="button" class="btn btn-outline btn-sm" style="padding:2px 8px;font-size:11px" @click="zoomBpmn(-0.2)">-</button>
                </div>
              </div>
              <div style="display:flex;gap:10px;font-size:11px;color:#4b5563;margin-bottom:8px;flex-wrap:wrap">
                <span style="display:inline-flex;align-items:center;gap:4px"><span style="width:10px;height:10px;border-radius:3px;background:#d1fae5;border:1.5px solid #10b981;display:inline-block"></span>已完成</span>
                <span style="display:inline-flex;align-items:center;gap:4px"><span style="width:10px;height:10px;border-radius:3px;background:#dbeafe;border:1.5px solid #2563eb;display:inline-block"></span>当前节点</span>
                <span style="display:inline-flex;align-items:center;gap:4px"><span style="width:10px;height:10px;border-radius:3px;background:#fee2e2;border:1.5px solid #ef4444;display:inline-block"></span>已驳回</span>
                <span style="color:#9ca3af">· 支持拖拽与滚轮缩放</span>
              </div>
              <div ref="bpmnContainerRef" class="pc-bpmn-canvas"></div>
            </template>
          </div>

          <!-- 底部审批操作区 -->
          <div
            v-if="isInitiatedView && detailRow.status === 'PENDING' && detailRow.flowStatus === 'RUNNING'"
            style="padding-top:12px;border-top:1px solid #e5e7eb"
          >
            <div style="display:flex;gap:10px;justify-content:flex-end">
              <button type="button" class="btn btn-outline btn-sm" style="flex:1" @click="doAction('URGE', false)">催办</button>
              <button v-if="detailRow.canWithdraw" type="button" class="btn btn-danger btn-sm" style="flex:1" @click="doAction('WITHDRAW', true)">撤销</button>
            </div>
          </div>
          <div
            v-else-if="detailRow.canApprove && detailRow.status === 'PENDING' && detailRow.flowStatus === 'RUNNING'"
            style="padding-top:12px;border-top:1px solid #e5e7eb"
          >
            <RichCommentEditor v-model="actionComment" placeholder="填写审批意见（选填，支持加粗/列表/标红）..." />
            <div style="display:flex;gap:8px;justify-content:flex-end">
              <button type="button" class="btn btn-danger btn-sm" style="flex:1" @click="doAction('REJECT', true)">驳回</button>
              <button type="button" class="btn btn-secondary btn-sm" style="flex:1" @click="openTransferModal">转办</button>
              <button type="button" class="btn btn-success btn-sm" style="flex:1" @click="doAction('APPROVE', true)">审批通过</button>
            </div>
          </div>
          <div
            v-else-if="detailRow.status === 'REJECTED' && detailRow.flowStatus !== 'VOIDED' && detailRow.isSelfApplicant"
            style="padding-top:12px;border-top:1px solid #e5e7eb"
          >
            <RichCommentEditor v-model="actionComment" placeholder="填写修改说明后重新提交（选填）..." />
            <button type="button" class="btn btn-primary btn-sm" style="width:100%" @click="doAction('RESUBMIT', true)">重新提交</button>
          </div>
          <div
            v-else-if="detailRow.sodBlockedReason && detailRow.status === 'PENDING'"
            style="padding-top:10px;border-top:1px solid #e5e7eb;font-size:12px;color:#b45309"
          >
            {{ detailRow.sodBlockedReason }}
          </div>
        </aside>
      </div>
    </div>

    <!-- 转办人选择子弹窗 -->
    <div v-if="transferModal.open" class="backdrop" style="z-index:280" @click.self="transferModal.open = false">
      <div class="modal" style="max-width:440px">
        <h3 style="margin-bottom:10px">转办审批单</h3>
        <div class="form-group">
          <label class="form-label">选择转办目标审批人</label>
          <select v-model="transferModal.targetUserId" class="form-select">
            <option v-for="u in transferCandidatesFiltered" :key="u.userId" :value="u.userId">
              {{ u.name }} ({{ u.orgName }})
            </option>
          </select>
        </div>
        <div class="form-group">
          <label class="form-label">转办说明（可选）</label>
          <textarea v-model="transferModal.comment" class="form-textarea" rows="2" placeholder="说明转办原因..."></textarea>
        </div>
        <div style="display:flex;justify-content:flex-end;gap:8px">
          <button type="button" class="btn btn-outline btn-sm" @click="transferModal.open = false">取消</button>
          <button type="button" class="btn btn-primary btn-sm" @click="confirmTransfer">确认转办</button>
        </div>
      </div>
    </div>

    <!-- 人员只读名片 -->
    <div v-if="userCard" class="backdrop" style="z-index:290" @click.self="userCard = null">
      <div class="modal" style="max-width:360px">
        <div style="display:flex;align-items:center;gap:12px;margin-bottom:12px">
          <div style="width:42px;height:42px;border-radius:50%;background:#dbeafe;color:#1d4ed8;display:flex;align-items:center;justify-content:center;font-weight:700">
            {{ (userCard.name || '人').slice(0, 1) }}
          </div>
          <div>
            <strong style="font-size:15px">{{ userCard.name }}</strong>
            <div style="font-size:12px;color:#6b7280">{{ userCard.orgName }}</div>
          </div>
        </div>
        <div style="font-size:12.5px;color:#374151;display:flex;flex-direction:column;gap:8px;margin-bottom:14px">
          <div><strong>签名：</strong>{{ userCard.signature }}</div>
          <div><strong>账号：</strong><code>{{ userCard.account }}</code></div>
          <div><strong>邮箱：</strong>{{ userCard.email }}</div>
        </div>
        <div style="display:flex;justify-content:flex-end">
          <button type="button" class="btn btn-primary btn-sm" @click="userCard = null">关闭</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, computed, watch, nextTick, onBeforeUnmount } from "vue";
import { useRouter } from "vue-router";
import BpmnViewer from "bpmn-js/lib/NavigatedViewer";
import RichCommentEditor from "./RichCommentEditor.vue";
import { api, toast } from "../api.js";

const router = useRouter();

const props = defineProps({
  orderNo: { type: String, default: "" },
  mode: { type: String, default: "" }, // 'todo' | 'initiated' | ''
});

const emit = defineEmits(["close", "acted"]);

const loading = ref(false);
const detailRow = ref(null);
const evalGate = ref(null);
const formFullscreen = ref(false);
const historyCollapsed = ref(false);
const rightTab = ref("history");
const actionComment = ref("");
const probingOrder = ref(false);
const userCard = ref(null);
const bpmnContainerRef = ref(null);
let bpmnViewer = null;

const transferCandidates = ref([]);
const transferModal = reactive({ open: false, targetUserId: "", comment: "" });

const isInitiatedView = computed(() =>
  props.mode === "initiated" || Boolean(detailRow.value?.isSelfApplicant)
);

const transferCandidatesFiltered = computed(() =>
  transferCandidates.value.filter((u) => !detailRow.value?.applicantId || u.userId !== detailRow.value.applicantId)
);

function closeModal() {
  destroyBpmnViewer();
  detailRow.value = null;
  formFullscreen.value = false;
  historyCollapsed.value = false;
  rightTab.value = "history";
  emit("close");
}

function sanitizeRichHtml(raw) {
  if (!raw) return "";
  const doc = new DOMParser().parseFromString(String(raw), "text/html");
  const allowedTags = new Set(["B", "STRONG", "I", "EM", "U", "BR", "P", "DIV", "UL", "OL", "LI", "SPAN", "FONT"]);
  const walk = (node) => {
    if (node.nodeType === Node.TEXT_NODE) {
      return node.textContent.replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;");
    }
    if (node.nodeType !== Node.ELEMENT_NODE) return "";
    const tag = node.tagName.toUpperCase();
    const inner = Array.from(node.childNodes).map(walk).join("");
    if (!allowedTags.has(tag)) return inner;
    if (tag === "BR") return "<br>";
    let styleAttr = "";
    const color = node.getAttribute("color") || node.style?.color || "";
    if (/^(#[0-9a-fA-F]{3,6}|rgb\(\s*\d+\s*,\s*\d+\s*,\s*\d+\s*\))$/.test(color.trim())) {
      styleAttr = ` style="color:${color.trim()}"`;
    }
    const outTag = tag === "FONT" ? "span" : tag.toLowerCase();
    return `<${outTag}${styleAttr}>${inner}</${outTag}>`;
  };
  return Array.from(doc.body.childNodes).map(walk).join("");
}

function destroyBpmnViewer() {
  if (bpmnViewer) {
    try { bpmnViewer.destroy(); } catch {}
    bpmnViewer = null;
  }
}

async function renderBpmnDiagram() {
  destroyBpmnViewer();
  await nextTick();
  if (!bpmnContainerRef.value || !detailRow.value?.bpmnXmlSnapshot) return;
  bpmnViewer = new BpmnViewer({ container: bpmnContainerRef.value });
  try {
    await bpmnViewer.importXML(detailRow.value.bpmnXmlSnapshot);
    const canvas = bpmnViewer.get("canvas");
    canvas.zoom("fit-viewport", "auto");
    (detailRow.value.completedNodeIds || []).forEach((id) => {
      try { canvas.addMarker(id, "bpmn-node-done"); } catch {}
    });
    (detailRow.value.currentNodeIds || []).forEach((id) => {
      try { canvas.addMarker(id, "bpmn-node-active"); } catch {}
    });
    (detailRow.value.rejectedNodeIds || []).forEach((id) => {
      try { canvas.addMarker(id, "bpmn-node-rejected"); } catch {}
    });
  } catch (e) {
    toast("BPMN 流程图渲染失败：" + e.message);
  }
}

function fitBpmn() {
  if (!bpmnViewer) return;
  try { bpmnViewer.get("canvas").zoom("fit-viewport", "auto"); } catch {}
}

function zoomBpmn(delta) {
  if (!bpmnViewer) return;
  try {
    const canvas = bpmnViewer.get("canvas");
    canvas.zoom(Math.max(0.3, Math.min(2.5, canvas.zoom() + delta)));
  } catch {}
}

async function switchRightTab(tab) {
  rightTab.value = tab;
  if (tab === "bpmn") await renderBpmnDiagram();
  else destroyBpmnViewer();
}

watch(formFullscreen, async () => {
  if (rightTab.value === "bpmn" && bpmnViewer) {
    await nextTick();
    setTimeout(fitBpmn, 60);
  }
});

function openEvalReport() {
  const rid = evalGate.value?.runId;
  closeModal();
  if (rid) router.push({ path: "/console/c16", query: { runId: rid } });
}

async function loadOrder(no) {
  if (!no) {
    destroyBpmnViewer();
    detailRow.value = null;
    evalGate.value = null;
    return;
  }
  loading.value = true;
  evalGate.value = null;
  actionComment.value = "";
  rightTab.value = "history";
  try {
    const r = await api(`/api/v1/portal/process-center/order/${encodeURIComponent(no)}`);
    detailRow.value = r?.order || null;
    if (detailRow.value?.mcpCode) {
      api(`/api/v1/eval/gate-status?assetCode=${encodeURIComponent(detailRow.value.mcpCode)}`)
        .then((g) => { evalGate.value = g; })
        .catch(() => {});
    }
    if (detailRow.value?.isUnread) {
      await api(`/api/v1/portal/process-center/${encodeURIComponent(no)}/read`, { method: "POST" }).catch(() => {});
      window.dispatchEvent(new Event("intellihub:refresh-counts"));
    }
  } catch (e) {
    toast(e.message || "加载审批单详情失败");
    closeModal();
  } finally {
    loading.value = false;
  }
}

watch(() => props.orderNo, (val) => loadOrder(val), { immediate: true });

async function doAction(action, shouldClose = false) {
  if (!detailRow.value?.orderNo) return;
  try {
    const r = await api(`/api/v1/portal/process-center/${detailRow.value.orderNo}/action`, {
      method: "POST",
      body: { action, comment: actionComment.value },
    });
    toast(r?.message || "操作成功");
    window.dispatchEvent(new Event("intellihub:refresh-counts"));
    emit("acted");
    if (shouldClose) closeModal();
    else await loadOrder(detailRow.value.orderNo);
  } catch (e) {
    toast(e.message || "操作失败");
  }
}

async function runOrderProbe() {
  if (!detailRow.value?.orderNo) return;
  probingOrder.value = true;
  try {
    const r = await api(`/api/v1/console/orders/${detailRow.value.orderNo}/verify`, { method: "POST" });
    detailRow.value = { ...detailRow.value, probeReport: r.probeReport };
    toast(r?.message || "4 步核验探测通过");
  } catch (e) {
    toast(e.message || "核验探测失败");
  } finally {
    probingOrder.value = false;
  }
}

async function openTransferModal() {
  if (!transferCandidates.value.length) {
    try {
      const r = await api("/api/v1/portal/process-center/transfer-candidates");
      transferCandidates.value = r?.items || [];
    } catch {}
  }
  const first = transferCandidatesFiltered.value[0];
  transferModal.targetUserId = first ? first.userId : "";
  transferModal.comment = actionComment.value || "";
  transferModal.open = true;
}

async function confirmTransfer() {
  const picked = transferCandidates.value.find((u) => u.userId === transferModal.targetUserId);
  if (!picked || !detailRow.value?.orderNo) {
    toast("请选择目标审批人");
    return;
  }
  try {
    const r = await api(`/api/v1/portal/process-center/${detailRow.value.orderNo}/action`, {
      method: "POST",
      body: {
        action: "TRANSFER",
        targetUserId: picked.userId,
        targetUserName: picked.name,
        comment: transferModal.comment,
      },
    });
    toast(r?.message || "转办成功");
    transferModal.open = false;
    window.dispatchEvent(new Event("intellihub:refresh-counts"));
    emit("acted");
    closeModal();
  } catch (e) {
    toast(e.message || "转办失败");
  }
}

async function openUserCard(uid, fallbackName) {
  try {
    userCard.value = await api(`/api/v1/portal/users/${uid}/card`);
  } catch {
    userCard.value = { name: fallbackName, orgName: "信息技术中心", account: uid, email: `${uid}@corp.internal`, signature: "只读名片" };
  }
}

onBeforeUnmount(destroyBpmnViewer);
</script>

<style scoped>
.pc-user-pill { display:inline-flex; align-items:center; gap:6px; background:#f3f4f6; padding:3px 10px 3px 4px; border-radius:999px; font-size:12px; color:#374151; }
.pc-av { width:20px; height:20px; border-radius:50%; background:#dbeafe; color:#1d4ed8; font-size:10px; font-weight:700; display:inline-flex; align-items:center; justify-content:center; flex-shrink:0; }
.pc-form-modal { background:#fff; width:92vw; max-width:1280px; height:86vh; border-radius:12px; overflow:hidden; display:flex; flex-direction:column; box-shadow:0 20px 60px rgba(15,23,42,0.22); }
.pc-form-modal.fullscreen { width:100vw; max-width:100vw; height:100vh; border-radius:0; }
.pc-form-head { padding:12px 20px; background:linear-gradient(90deg,#e8f0fe,#f0f7ff); border-bottom:1px solid #e5e7eb; display:flex; justify-content:space-between; align-items:center; gap:12px; }
.pc-form-body { flex:1; display:flex; min-height:0; overflow:hidden; }
.pc-form-left { flex:1; padding:20px 26px; overflow-y:auto; }
.pc-form-right { width:330px; flex-shrink:0; background:#fafbfc; border-left:1px solid #e5e7eb; padding:16px; display:flex; flex-direction:column; justify-content:space-between; overflow-y:auto; transition:width 0.2s; }
.pc-form-right.wide { width:540px; }
.pc-bpmn-canvas { flex:1; min-height:380px; background:#fff; border:1px solid #e5e7eb; border-radius:8px; overflow:hidden; position:relative; }
.pc-bpmn-canvas :deep(.bjs-powered-by) { display:none; }
.pc-seal { width:62px; height:62px; border-radius:50%; display:flex; align-items:center; justify-content:center; font-size:13px; font-weight:700; transform:rotate(-14deg); }
.pc-seal.pending { background:#fffbeb; border:2px solid #f59e0b; color:#d97706; }
.pc-seal.approved { background:#ecfdf5; border:2px solid #10b981; color:#047857; }
.pc-seal.rejected { background:#fef2f2; border:2px solid #ef4444; color:#dc2626; }
.pc-sec-title { font-size:14px; font-weight:700; color:#1d4ed8; margin-bottom:8px; }
.pc-kv-table { width:100%; table-layout:fixed; border-collapse:collapse; font-size:12.5px; border:1px solid #e5e7eb; }
.pc-kv-table th { width:130px; background:#f8fafc; color:#4b5563; font-weight:600; text-align:left; padding:10px 12px; border:1px solid #e5e7eb; }
.pc-kv-table td { padding:10px 12px; color:#111827; border:1px solid #e5e7eb; background:#fff; word-break:break-all; }
.pc-timeline { display:flex; flex-direction:column; }
.pc-tl-row { display:flex; gap:10px; align-items:stretch; }
.pc-tl-rail { width:18px; display:flex; flex-direction:column; align-items:center; padding-top:10px; flex-shrink:0; }
.pc-tl-ring { width:16px; height:16px; border-radius:50%; display:flex; align-items:center; justify-content:center; flex-shrink:0; }
.pc-tl-core { width:8px; height:8px; border-radius:50%; display:block; }
.pc-tl-ring.blue { background:#dbeafe; } .pc-tl-ring.blue .pc-tl-core { background:#3370ff; }
.pc-tl-ring.green { background:#d1fae5; } .pc-tl-ring.green .pc-tl-core { background:#10b981; }
.pc-tl-ring.red { background:#fee2e2; } .pc-tl-ring.red .pc-tl-core { background:#ef4444; }
.pc-tl-ring.gray { background:#e5e7eb; } .pc-tl-ring.gray .pc-tl-core { background:#9ca3af; }
.pc-tl-line { width:2px; flex:1; min-height:24px; margin-top:2px; }
.pc-tl-line.blue { background:#bfdbfe; }
.pc-tl-line.green { background:#a7f3d0; }
.pc-tl-line.gray { background:#e5e7eb; }
.pc-tl-card { flex:1; background:#fff; border:1px solid #e5e7eb; border-radius:8px; padding:10px 12px; margin-bottom:12px; }
.pc-tl-comment { font-size:11.5px; color:#4b5563; line-height:1.55; word-break:break-word; }
.pc-tl-comment :deep(ul), .pc-tl-comment :deep(ol) { padding-left:16px; margin:4px 0; }
</style>
