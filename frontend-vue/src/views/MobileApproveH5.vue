<template>
  <div class="mh5-page">
    <div class="mh5-shell">
      <!-- Top Mobile Nav Bar -->
      <header class="mh5-nav">
        <button class="mh5-back" @click="goBack">← {{ orderNo ? t('back') : t('portal') }}</button>
        <strong class="mh5-title">{{ isHitl ? t('hitlTitle') : t('pageTitle') }}</strong>
        <div style="display:flex;align-items:center;gap:6px">
          <select :value="lang" class="mh5-lang" @change="onLangChange">
            <option value="zh">中文</option>
            <option value="en">EN</option>
            <option value="ja">日本語</option>
            <option value="ko">한국어</option>
            <option value="de">DE</option>
            <option value="ru">RU</option>
          </select>
          <span class="mh5-sso">SSO ✓</span>
        </div>
      </header>

      <!-- Mode 1: Mobile Pending Todo List (/m/approve) -->
      <main v-if="!orderNo" class="mh5-body">
        <div class="mh5-hero">
          <div style="font-size:15px;font-weight:700;color:#0f172a">{{ t('myTodos') }} ({{ todos.length }})</div>
          <div style="font-size:12px;color:#64748b;margin-top:2px">{{ t('todoSubtitle') }}</div>
        </div>

        <div v-if="loading" class="mh5-empty">{{ t('loading') }}</div>
        <div v-else-if="!todos.length" class="mh5-empty">🎉 {{ t('noTodos') }}</div>
        <div v-else style="display:flex;flex-direction:column;gap:10px">
          <div v-for="item in todos" :key="item.orderNo" class="mh5-card mh5-clickable" @click="router.push(`/m/approve/${item.orderNo}`)">
            <div style="display:flex;justify-content:space-between;align-items:center;gap:8px;margin-bottom:6px">
              <span class="mh5-pill" :class="item.orderType === 'CLI_HITL' ? 'danger' : 'blue'">{{ item.processName }}</span>
              <span style="font-size:11px;font-family:monospace;color:#64748b">{{ item.orderNo }}</span>
            </div>
            <div style="font-size:14px;font-weight:700;color:#0f172a;margin-bottom:4px">{{ item.title }}</div>
            <div style="font-size:12px;color:#64748b;display:flex;justify-content:space-between">
              <span>{{ item.applicantName }} · {{ item.currentNodeName }}</span>
              <span style="color:#2563eb;font-weight:600">{{ t('handle') }} →</span>
            </div>
          </div>
        </div>
      </main>

      <!-- Mode 2: Single Order Quick Approval (/m/approve/:orderNo) -->
      <main v-else class="mh5-body" style="padding-bottom:96px">
        <div v-if="loading" class="mh5-empty">{{ t('loading') }}</div>
        <div v-else-if="loadError" class="mh5-card" style="border-color:#fecaca;background:#fef2f2;color:#991b1b">
          {{ loadError }}
        </div>
        <template v-else-if="order">
          <!-- BPMN Stepper -->
          <div v-if="order.bpmnSteps && order.bpmnSteps.length" class="mh5-stepper">
            <template v-for="(st, idx) in order.bpmnSteps" :key="st.id">
              <span class="mh5-step" :class="st.status.toLowerCase()">
                {{ st.status === 'DONE' ? '✓ ' : st.status === 'CURRENT' ? '● ' : st.status === 'REJECTED' ? '✕ ' : '' }}{{ st.name }}
              </span>
              <span v-if="idx < order.bpmnSteps.length - 1" style="color:#94a3b8;font-size:11px">→</span>
            </template>
          </div>

          <!-- High-Risk CLI HITL Countdown Banner -->
          <div v-if="isHitl && order.status === 'PENDING'" class="mh5-hitl-alert">
            <div style="display:flex;justify-content:space-between;align-items:center">
              <strong>⚠ {{ t('hitlPending') }}</strong>
              <span class="mh5-pill danger">⏱ {{ countdown }}s</span>
            </div>
            <div style="font-size:11.5px;margin-top:4px">{{ t('hitlHint') }}</div>
          </div>

          <!-- Title & Status -->
          <div style="margin-bottom:10px">
            <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;margin-bottom:4px">
              <span class="mh5-pill" :class="statusClass(order.status)">{{ statusText(order.status) }}</span>
              <span style="font-size:12px;font-family:monospace;color:#64748b">{{ order.orderNo }}</span>
            </div>
            <h1 style="font-size:17px;margin:0;color:#0f172a;line-height:1.35">{{ order.title }}</h1>
          </div>

          <!-- CLI HITL Masked Command Terminal Block -->
          <div v-if="isHitl && order.formInfo" class="mh5-term">
            <div style="font-size:11px;color:#94a3b8;margin-bottom:4px">{{ t('maskedCmd') }}</div>
            <code>$ ih run {{ order.formInfo.commandName || order.formInfo.cliCode }} {{ order.formInfo.subcommand }} {{ order.formInfo.maskedArgs }}</code>
          </div>

          <!-- Key Metadata Card -->
          <div class="mh5-card">
            <div class="mh5-kv"><span>{{ t('processType') }}</span><strong>{{ order.processName }}</strong></div>
            <div class="mh5-kv"><span>{{ t('applicant') }}</span><strong>{{ order.applicantName }} ({{ order.applicantDept }})</strong></div>
            <div class="mh5-kv"><span>{{ t('currentNode') }}</span><strong>{{ order.currentNodeName }}</strong></div>
            <div class="mh5-kv"><span>{{ t('createdAt') }}</span><span>{{ order.createdAt }}</span></div>
            <div v-if="order.reason" style="margin-top:8px;padding-top:8px;border-top:1px solid #f1f5f9;font-size:12.5px;color:#334155">
              <div style="font-size:11px;color:#64748b;margin-bottom:3px">{{ t('reason') }}</div>
              {{ order.reason }}
            </div>
          </div>

          <!-- 4-Step Probe Report Summary (if available) -->
          <div v-if="order.probeReport && order.probeReport.steps" class="mh5-card">
            <div style="font-size:12.5px;font-weight:700;color:#047857;margin-bottom:6px">✓ {{ t('probePass') }}</div>
            <div v-for="(ps, i) in order.probeReport.steps" :key="i" style="font-size:11.5px;color:#334155;padding:3px 0">
              {{ ps.ok ? '✓' : '✕' }} {{ ps.step }} ({{ ps.latencyMs }}ms)
            </div>
          </div>

          <!-- SOD-001 Self-Approval Redline Warning -->
          <div v-if="order.sodBlockedReason && order.status === 'PENDING'" class="mh5-sod-warn">
            <strong>🛡 {{ t('sodTitle') }}</strong>
            <div style="font-size:12px;margin-top:4px">{{ order.sodBlockedReason }}</div>
          </div>

          <!-- Already Completed Notice -->
          <div v-if="order.status !== 'PENDING'" class="mh5-card" style="background:#f8fafc">
            <div style="font-size:13px;font-weight:700;color:#0f172a">{{ statusText(order.status) }}</div>
            <div v-if="order.comment" style="font-size:12px;color:#475569;margin-top:4px">{{ order.comment }}</div>
          </div>

          <!-- Approval Comment Input -->
          <div v-if="order.canApprove" class="mh5-card">
            <label style="display:block;font-size:11.5px;font-weight:600;color:#475569;margin-bottom:6px">{{ t('commentLabel') }}</label>
            <textarea v-model="comment" rows="3" class="mh5-textarea" :placeholder="t('commentPlaceholder')"></textarea>
          </div>

          <!-- Action Result Banner -->
          <div v-if="resultMsg" class="mh5-card" style="background:#ecfdf5;border-color:#10b981;color:#065f46;font-size:12.5px;font-weight:600">
            ✓ {{ resultMsg }}
          </div>
        </template>
      </main>

      <!-- Sticky Bottom Action Bar -->
      <footer v-if="orderNo && order && order.status === 'PENDING'" class="mh5-footer">
        <button class="mh5-btn-reject" :disabled="!order.canApprove || submitting" @click="submitAction('REJECT')">
          {{ isHitl ? t('rejectHitl') : t('reject') }}
        </button>
        <button class="mh5-btn-approve" :disabled="!order.canApprove || submitting" @click="submitAction('APPROVE')">
          {{ submitting ? t('submitting') : (isHitl ? t('approveHitl') : t('approve')) }}
        </button>
      </footer>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, watch, onMounted, onBeforeUnmount } from "vue";
import { useRoute, useRouter } from "vue-router";
import { api, toast } from "../api.js";
import { currentLocale, setLocale } from "../i18n.js";

const route = useRoute();
const router = useRouter();
const orderNo = computed(() => route.params.orderNo || "");
const lang = computed(() => currentLocale.value || "zh");

const loading = ref(false);
const loadError = ref("");
const todos = ref([]);
const order = ref(null);
const comment = ref("");
const submitting = ref(false);
const resultMsg = ref("");
const countdown = ref(60);
let timer = null;

const isHitl = computed(() => order.value?.orderType === "CLI_HITL");

const DICT = {
  zh: {
    back: "待办列表", portal: "流程中心", pageTitle: "智枢 · 移动快捷审批", hitlTitle: "高危 HITL 放行",
    myTodos: "我的待审批工单", todoSubtitle: "复用企业 SSO 免登 · 与 PC 流程中心实时同步",
    loading: "正在加载...", noTodos: "当前没有待您审批的工单", handle: "去审批",
    hitlPending: "开发者本机终端挂起等待人工确认", hitlHint: "批准后 2 秒内本机 ih 自动领取 60s 一次性零落盘凭据继续执行",
    maskedCmd: "待放行脱敏命令行", processType: "审批类型", applicant: "申请人", currentNode: "当前节点",
    createdAt: "发起时间", reason: "申请说明", probePass: "4 步网关探测全部通过",
    sodTitle: "职责分离红线已锁定", commentLabel: "审批意见（选填，驳回时必填）",
    commentPlaceholder: "输入复核意见...", reject: "驳回退回", approve: "✓ 同意通过",
    rejectHitl: "拒绝拦截", approveHitl: "✓ 立即放行 (60s)", submitting: "提交中...",
    pending: "待审批", approved: "已通过", rejected: "已驳回",
  },
  en: {
    back: "Todos", portal: "Portal", pageTitle: "IntelliHub · Mobile Approval", hitlTitle: "High-Risk HITL",
    myTodos: "My Pending Approvals", todoSubtitle: "Enterprise SSO · Real-time sync with Process Center",
    loading: "Loading...", noTodos: "No pending approvals right now", handle: "Review",
    hitlPending: "Developer terminal paused awaiting confirmation", hitlHint: "Once approved, local ih CLI auto-claims a single-use 60s zero-disk token within 2s",
    maskedCmd: "Masked Command to Release", processType: "Workflow Type", applicant: "Requester", currentNode: "Current Stage",
    createdAt: "Submitted", reason: "Reason", probePass: "4-Step Gateway Probe Passed",
    sodTitle: "SOD-001 Self-Approval Blocked", commentLabel: "Comment (optional; required on reject)",
    commentPlaceholder: "Enter review comment...", reject: "Reject", approve: "✓ Approve",
    rejectHitl: "Block", approveHitl: "✓ Release Now (60s)", submitting: "Submitting...",
    pending: "PENDING", approved: "APPROVED", rejected: "REJECTED",
  },
  ja: {
    back: "一覧", portal: "ポータル", pageTitle: "IntelliHub · モバイル承認", hitlTitle: "高リスク HITL 承認",
    myTodos: "承認待ち一覧", todoSubtitle: "SSO 認証済み · リアルタイム同期",
    loading: "読み込み中...", noTodos: "承認待ちの申請はありません", handle: "承認へ",
    hitlPending: "高リスク CLI コマンドが承認待ちです", hitlHint: "承認後 2 秒以内に 60 秒限定トークンが発行されます",
    maskedCmd: "実行コマンド（マスク済み）", processType: "種別", applicant: "申請者", currentNode: "現在ノード",
    createdAt: "申請日時", reason: "申請理由", probePass: "4 ステップ疎通検証に合格",
    sodTitle: "SOD-001 自己承認ブロック", commentLabel: "コメント（却下時は必須）",
    commentPlaceholder: "承認コメントを入力...", reject: "却下", approve: "✓ 承認する",
    rejectHitl: "拒否", approveHitl: "✓ 許可 (60s)", submitting: "処理中...",
    pending: "承認待ち", approved: "承認済み", rejected: "却下済み",
  },
  ko: {
    back: "목록", portal: "포털", pageTitle: "IntelliHub · 모바일 결재", hitlTitle: "고위험 HITL 승인",
    myTodos: "내 결재 대기 목록", todoSubtitle: "기업 SSO 인증 · 실시간 동기화",
    loading: "불러오는 중...", noTodos: "대기 중인 결재가 없습니다", handle: "결재하기",
    hitlPending: "고위험 CLI 명령이 확인 대기 중입니다", hitlHint: "승인 후 2초 내 60초 일회용 토큰이 발급됩니다",
    maskedCmd: "실행 명령(마스킹됨)", processType: "결재 유형", applicant: "신청자", currentNode: "현재 단계",
    createdAt: "요청 시각", reason: "신청 사유", probePass: "4단계 게이트웨이 점검 통과",
    sodTitle: "SOD-001 자가 승인 차단", commentLabel: "결재 의견(반려 시 필수)",
    commentPlaceholder: "검토 의견 입력...", reject: "반려", approve: "✓ 승인",
    rejectHitl: "차단", approveHitl: "✓ 즉시 허용 (60s)", submitting: "처리 중...",
    pending: "대기중", approved: "승인됨", rejected: "반려됨",
  },
  de: {
    back: "Liste", portal: "Portal", pageTitle: "IntelliHub · Mobile Freigabe", hitlTitle: "High-Risk HITL",
    myTodos: "Offene Freigaben", todoSubtitle: "Enterprise SSO · Echtzeit-Sync",
    loading: "Wird geladen...", noTodos: "Keine offenen Freigaben", handle: "Prüfen",
    hitlPending: "Terminal wartet auf manuelle Freigabe", hitlHint: "Nach Freigabe erhält ih binnen 2s ein 60s-Einmaltoken",
    maskedCmd: "Maskierter Befehl", processType: "Prozesstyp", applicant: "Antragsteller", currentNode: "Aktueller Schritt",
    createdAt: "Erstellt", reason: "Begründung", probePass: "4-Schritte-Gateway-Check OK",
    sodTitle: "SOD-001 Selbstfreigabe gesperrt", commentLabel: "Kommentar (bei Ablehnung Pflicht)",
    commentPlaceholder: "Kommentar eingeben...", reject: "Ablehnen", approve: "✓ Freigeben",
    rejectHitl: "Blockieren", approveHitl: "✓ Freigeben (60s)", submitting: "Sende...",
    pending: "OFFEN", approved: "FREIGEGEBEN", rejected: "ABGELEHNT",
  },
  ru: {
    back: "Список", portal: "Портал", pageTitle: "IntelliHub · Мобильное согласование", hitlTitle: "HITL-подтверждение",
    myTodos: "Мои заявки на согласование", todoSubtitle: "Корпоративный SSO · Синхронизация в реальном времени",
    loading: "Загрузка...", noTodos: "Нет заявок на согласование", handle: "Открыть",
    hitlPending: "Терминал ожидает ручного подтверждения", hitlHint: "После одобрения ih за 2 сек получит одноразовый 60с токен",
    maskedCmd: "Команда (маскирована)", processType: "Тип", applicant: "Инициатор", currentNode: "Текущий шаг",
    createdAt: "Создано", reason: "Обоснование", probePass: "4-шаговая проверка шлюза пройдена",
    sodTitle: "SOD-001: самосогласование запрещено", commentLabel: "Комментарий (обязателен при отказе)",
    commentPlaceholder: "Введите комментарий...", reject: "Отклонить", approve: "✓ Одобрить",
    rejectHitl: "Заблокировать", approveHitl: "✓ Разрешить (60с)", submitting: "Отправка...",
    pending: "ОЖИДАЕТ", approved: "ОДОБРЕНО", rejected: "ОТКЛОНЕНО",
  },
};

function t(k) {
  return (DICT[lang.value] || DICT.zh)[k] || DICT.zh[k] || k;
}

function onLangChange(e) {
  setLocale(e.target.value);
}

function statusClass(st) {
  if (st === "APPROVED") return "green";
  if (st === "REJECTED") return "danger";
  return "blue";
}

function statusText(st) {
  if (st === "APPROVED") return t("approved");
  if (st === "REJECTED") return t("rejected");
  return t("pending");
}

function goBack() {
  if (orderNo.value) router.push("/m/approve");
  else router.push("/portal/process-center");
}

async function loadData() {
  loading.value = true;
  loadError.value = "";
  resultMsg.value = "";
  try {
    if (!orderNo.value) {
      const res = await api("/api/v1/portal/process-center/list?tab=todo");
      todos.value = res.items || [];
      order.value = null;
    } else {
      const res = await api(`/api/v1/portal/process-center/order/${encodeURIComponent(orderNo.value)}`);
      order.value = res.order || null;
      countdown.value = Number(order.value?.formInfo?.ttlSeconds || 60);
    }
  } catch (e) {
    loadError.value = e.message || "加载失败";
  } finally {
    loading.value = false;
  }
}

async function submitAction(action) {
  if (action === "REJECT" && !comment.value.trim()) {
    toast("驳回时请填写简要审批意见");
    return;
  }
  submitting.value = true;
  try {
    const res = await api(`/api/v1/portal/process-center/${encodeURIComponent(orderNo.value)}/action`, {
      method: "POST",
      body: { action, comment: comment.value.trim() },
    });
    resultMsg.value = res.message || (action === "APPROVE" ? "审批已通过" : "已驳回");
    toast("✓ " + resultMsg.value);
    comment.value = "";
    await loadData();
  } catch (e) {
    toast("操作失败：" + e.message);
  } finally {
    submitting.value = false;
  }
}

watch(orderNo, loadData);
onMounted(() => {
  loadData();
  timer = setInterval(() => {
    if (isHitl.value && order.value?.status === "PENDING" && countdown.value > 0) {
      countdown.value -= 1;
    }
  }, 1000);
});
onBeforeUnmount(() => { if (timer) clearInterval(timer); });
</script>

<style scoped>
.mh5-page { min-height: 100vh; background: #f1f5f9; display: flex; justify-content: center; }
.mh5-shell { width: 100%; max-width: 520px; min-height: 100vh; background: #f8fafc; display: flex; flex-direction: column; position: relative; box-shadow: 0 0 32px rgba(15,23,42,0.08); }
.mh5-nav { position: sticky; top: 0; z-index: 20; background: #fff; border-bottom: 1px solid #e2e8f0; padding: 12px 14px; display: flex; align-items: center; justify-content: space-between; gap: 8px; }
.mh5-back { background: none; border: none; color: #475569; font-size: 13px; cursor: pointer; padding: 4px 6px; }
.mh5-title { font-size: 14.5px; color: #0f172a; }
.mh5-lang { font-size: 11px; border: 1px solid #cbd5e1; border-radius: 6px; padding: 2px 5px; background: #f8fafc; color: #334155; }
.mh5-sso { font-size: 11px; font-weight: 700; color: #047857; background: #ecfdf5; padding: 2px 8px; border-radius: 99px; }
.mh5-body { padding: 14px; flex: 1; display: flex; flex-direction: column; gap: 12px; }
.mh5-hero { background: #fff; border: 1px solid #e2e8f0; border-radius: 12px; padding: 14px; }
.mh5-card { background: #fff; border: 1px solid #e2e8f0; border-radius: 12px; padding: 14px; }
.mh5-clickable { cursor: pointer; transition: border-color .15s; }
.mh5-clickable:hover { border-color: #2563eb; }
.mh5-empty { text-align: center; color: #64748b; padding: 40px 16px; font-size: 13px; }
.mh5-pill { display: inline-block; font-size: 11px; font-weight: 700; padding: 2px 9px; border-radius: 99px; }
.mh5-pill.blue { background: #dbeafe; color: #1d4ed8; }
.mh5-pill.green { background: #ecfdf5; color: #047857; }
.mh5-pill.danger { background: #fee2e2; color: #dc2626; }
.mh5-stepper { background: #f5f3ff; border: 1px solid #ddd6fe; border-radius: 10px; padding: 9px 10px; display: flex; align-items: center; gap: 6px; flex-wrap: wrap; }
.mh5-step { font-size: 11px; padding: 2px 8px; border-radius: 99px; font-weight: 600; color: #64748b; background: #fff; }
.mh5-step.done { background: #ecfdf5; color: #047857; }
.mh5-step.current { background: #7c3aed; color: #fff; }
.mh5-step.rejected { background: #fee2e2; color: #dc2626; }
.mh5-hitl-alert { background: #fef2f2; border: 1px solid #fecaca; border-radius: 12px; padding: 12px; color: #991b1b; font-size: 13px; }
.mh5-term { background: #0f172a; color: #34d399; border-radius: 10px; padding: 12px; font-family: monospace; font-size: 12px; word-break: break-all; }
.mh5-kv { display: flex; justify-content: space-between; gap: 12px; padding: 5px 0; font-size: 12.5px; color: #334155; }
.mh5-kv span:first-child { color: #64748b; flex-shrink: 0; }
.mh5-sod-warn { background: #fff7ed; border: 1.5px solid #fb923c; border-radius: 12px; padding: 12px; color: #9a3412; font-size: 12.5px; }
.mh5-textarea { width: 100%; border: 1px solid #cbd5e1; border-radius: 8px; padding: 9px; font-size: 13px; resize: vertical; box-sizing: border-box; }
.mh5-footer { position: sticky; bottom: 0; background: #fff; border-top: 1px solid #e2e8f0; padding: 12px 14px; display: flex; gap: 10px; }
.mh5-btn-reject { flex: 1; padding: 11px; border-radius: 10px; font-size: 14px; font-weight: 700; border: 1px solid #fecaca; background: #fef2f2; color: #dc2626; cursor: pointer; }
.mh5-btn-approve { flex: 1.3; padding: 11px; border-radius: 10px; font-size: 14px; font-weight: 700; border: none; background: #059669; color: #fff; cursor: pointer; }
.mh5-btn-reject:disabled, .mh5-btn-approve:disabled { opacity: 0.45; cursor: not-allowed; }
</style>
