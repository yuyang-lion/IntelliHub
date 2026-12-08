import { ref, computed } from "vue";

export const SUPPORTED_LOCALES = [
  { code: "zh", label: "简体中文", short: "中文" },
  { code: "en", label: "English", short: "EN" },
  { code: "ru", label: "Русский", short: "RU" },
  { code: "ja", label: "日本語", short: "JA" },
  { code: "ko", label: "한국어", short: "KO" },
  { code: "de", label: "Deutsch", short: "DE" },
];

const STORAGE_KEY = "intellihub_locale";

function detectLocale() {
  const saved = localStorage.getItem(STORAGE_KEY);
  if (saved && SUPPORTED_LOCALES.some((l) => l.code === saved)) return saved;
  const nav = (navigator.language || "zh").toLowerCase();
  if (nav.startsWith("en")) return "en";
  if (nav.startsWith("ru")) return "ru";
  if (nav.startsWith("ja")) return "ja";
  if (nav.startsWith("ko")) return "ko";
  if (nav.startsWith("de")) return "de";
  return "zh";
}

export const currentLocale = ref(detectLocale());

export function setLocale(code) {
  if (!SUPPORTED_LOCALES.some((l) => l.code === code)) return;
  currentLocale.value = code;
  localStorage.setItem(STORAGE_KEY, code);
  document.documentElement.lang = code === "zh" ? "zh-CN" : code;
  document.title = t("pageTitle");
}

const MESSAGES = {
  zh: {
    pageTitle: "智枢 IntelliHub · 企业级 MCP 与技能管理平台",
    brandName: "智枢",
    brandSub: "IntelliHub",
    navMcp: "MCP 广场",
    navSkill: "Skill 广场",
    navPlayground: "AI 实验场",
    navMine: "我的服务与凭证",
    navProcess: "流程中心",
    enterConsole: "进入管控台",
    backPortal: "← 返回智枢广场",
    notifications: "站内消息通知",
    notifTitle: "消息通知",
    unread: "未读",
    markAllRead: "全部已读",
    noNotif: "暂无站内消息",
    logout: "退出登录",
    logoutToast: "已安全退出登录",
    demoModeTip: "演示模式 · 快捷切换账号",
    prodModeTip: "生产认证模式已启用，请通过退出登录切换账号",
    consoleTitle: "智枢管控运营中心",
    consoleSub: "IntelliHub Control Plane · v2.3",
    loginTagline: "企业级 MCP 与技能管理平台 · MCP & Skills · BPMN 2.0",
    loginHero: "统一发现、零信任鉴权与可视编排的企业级 MCP 与技能中枢",
    loginWelcome: "欢迎登录",
    loginPrompt: "请选择企业统一身份认证方式进入智枢门户与管控台",
    loginSso: "🔐 企业 4A / SSO 一键单点登录（推荐）",
    loginSms: "短信验证码登录",
    loginPwd: "账号密码登录",
  },
  en: {
    pageTitle: "IntelliHub · Enterprise MCP & Skill Platform",
    brandName: "IntelliHub",
    brandSub: "智枢",
    navMcp: "MCP Hub",
    navSkill: "Skill Hub",
    navPlayground: "AI Playground",
    navMine: "My Services & Keys",
    navProcess: "Workflows",
    enterConsole: "Console",
    backPortal: "← Back to Hub",
    notifications: "Notifications",
    notifTitle: "Notifications",
    unread: "unread",
    markAllRead: "Mark all read",
    noNotif: "No notifications yet",
    logout: "Sign out",
    logoutToast: "Signed out safely",
    demoModeTip: "Demo Mode · Quick Switch Account",
    prodModeTip: "Production auth enabled. Sign out to switch accounts.",
    consoleTitle: "IntelliHub Console",
    consoleSub: "Control Plane · v2.3",
    loginTagline: "Enterprise MCP & Skill Management Platform · BPMN 2.0",
    loginHero: "Unified Discovery, Zero-Trust Gateway & Visual Orchestration for Enterprise AI",
    loginWelcome: "Welcome Back",
    loginPrompt: "Choose an enterprise authentication method to enter IntelliHub",
    loginSso: "🔐 Enterprise 4A / SSO Sign-In (Recommended)",
    loginSms: "SMS OTP Login",
    loginPwd: "Password Login",
  },
  ru: {
    pageTitle: "IntelliHub · Корпоративная платформа MCP и навыков",
    brandName: "IntelliHub",
    brandSub: "智枢",
    navMcp: "Каталог MCP",
    navSkill: "Каталог Skill",
    navPlayground: "AI Полигон",
    navMine: "Мои сервисы",
    navProcess: "Процессы",
    enterConsole: "Консоль",
    backPortal: "← На портал",
    notifications: "Уведомления",
    notifTitle: "Уведомления",
    unread: "непроч.",
    markAllRead: "Прочитать все",
    noNotif: "Нет уведомлений",
    logout: "Выйти",
    logoutToast: "Вы успешно вышли",
    demoModeTip: "Демо-режим · Быстрая смена аккаунта",
    prodModeTip: "Включена строгая авторизация. Выйдите для смены аккаунта.",
    consoleTitle: "Консоль IntelliHub",
    consoleSub: "Control Plane · v2.3",
    loginTagline: "Корпоративная платформа управления MCP и Skill · BPMN 2.0",
    loginHero: "Единый каталог, Zero-Trust шлюз и оркестрация корпоративных AI-навыков",
    loginWelcome: "Добро пожаловать",
    loginPrompt: "Выберите способ корпоративной аутентификации для входа в IntelliHub",
    loginSso: "🔐 Единый вход 4A / SSO (Рекомендуется)",
    loginSms: "Вход по SMS",
    loginPwd: "Логин и пароль",
  },
  ja: {
    pageTitle: "IntelliHub · エンタープライズ MCP & スキル管理プラットフォーム",
    brandName: "IntelliHub",
    brandSub: "智枢",
    navMcp: "MCP マーケット",
    navSkill: "Skill マーケット",
    navPlayground: "AI プレイグラウンド",
    navMine: "マイサービス・認証",
    navProcess: "ワークフロー",
    enterConsole: "管理コンソール",
    backPortal: "← ポータルへ戻る",
    notifications: "お知らせ通知",
    notifTitle: "通知センター",
    unread: "未読",
    markAllRead: "すべて既読",
    noNotif: "通知はありません",
    logout: "ログアウト",
    logoutToast: "ログアウトしました",
    demoModeTip: "デモモード · アカウント切替",
    prodModeTip: "本番認証モード有効中。ログアウトして切替えてください。",
    consoleTitle: "IntelliHub 管理センター",
    consoleSub: "Control Plane · v2.3",
    loginTagline: "エンタープライズ MCP & スキル管理プラットフォーム · BPMN 2.0",
    loginHero: "統一発見・ゼロトラスト認証・可視化オーケストレーションの AI 中枢",
    loginWelcome: "ログイン",
    loginPrompt: "企業認証方式を選択して IntelliHub にアクセスしてください",
    loginSso: "🔐 企業 4A / SSO シングルサインオン（推奨）",
    loginSms: "SMS 認証コード",
    loginPwd: "ID・パスワード",
  },
  ko: {
    pageTitle: "IntelliHub · 엔터프라이즈 MCP 및 스킬 관리 플랫폼",
    brandName: "IntelliHub",
    brandSub: "智枢",
    navMcp: "MCP 마켓",
    navSkill: "Skill 마켓",
    navPlayground: "AI 플레이그라운드",
    navMine: "내 서비스 및 키",
    navProcess: "워크플로 센터",
    enterConsole: "관리 콘솔",
    backPortal: "← 포털로 돌아가기",
    notifications: "알림",
    notifTitle: "알림 센터",
    unread: "읽지 않음",
    markAllRead: "모두 읽음",
    noNotif: "새 알림이 없습니다",
    logout: "로그아웃",
    logoutToast: "안전하게 로그아웃되었습니다",
    demoModeTip: "데모 모드 · 계정 빠른 전환",
    prodModeTip: "운영 인증 모드 활성화됨. 로그아웃 후 계정을 전환하세요.",
    consoleTitle: "IntelliHub 운영 콘솔",
    consoleSub: "Control Plane · v2.3",
    loginTagline: "엔터프라이즈 MCP 및 스킬 관리 플랫폼 · BPMN 2.0",
    loginHero: "통합 탐색·제로 트러스트 인증·시각적 오케스트레이션 AI 허브",
    loginWelcome: "로그인",
    loginPrompt: "기업 통합 인증 방식을 선택하여 IntelliHub에 접속하세요",
    loginSso: "🔐 기업 4A / SSO 원클릭 로그인 (권장)",
    loginSms: "SMS 인증 로그인",
    loginPwd: "아이디/비밀번호",
  },
  de: {
    pageTitle: "IntelliHub · Enterprise MCP- & Skill-Plattform",
    brandName: "IntelliHub",
    brandSub: "智枢",
    navMcp: "MCP-Hub",
    navSkill: "Skill-Hub",
    navPlayground: "AI-Playground",
    navMine: "Meine Dienste",
    navProcess: "Workflows",
    enterConsole: "Konsole",
    backPortal: "← Zum Portal",
    notifications: "Benachrichtigungen",
    notifTitle: "Benachrichtigungen",
    unread: "ungelesen",
    markAllRead: "Alle gelesen",
    noNotif: "Keine Benachrichtigungen",
    logout: "Abmelden",
    logoutToast: "Erfolgreich abgemeldet",
    demoModeTip: "Demo-Modus · Konto wechseln",
    prodModeTip: "Produktions-Auth aktiv. Bitte abmelden zum Kontowechsel.",
    consoleTitle: "IntelliHub Konsole",
    consoleSub: "Control Plane · v2.3",
    loginTagline: "Enterprise MCP- & Skill-Management-Plattform · BPMN 2.0",
    loginHero: "Zentrale Erkennung, Zero-Trust-Gateway & visuelle KI-Orchestrierung",
    loginWelcome: "Anmelden",
    loginPrompt: "Wählen Sie eine Unternehmens-Anmeldemethode für IntelliHub",
    loginSso: "🔐 Enterprise 4A / SSO-Anmeldung (Empfohlen)",
    loginSms: "SMS-Code-Login",
    loginPwd: "Passwort-Login",
  },
};

export function t(key) {
  const dict = MESSAGES[currentLocale.value] || MESSAGES.zh;
  return dict[key] || MESSAGES.zh[key] || key;
}

export const localeLabel = computed(
  () => SUPPORTED_LOCALES.find((l) => l.code === currentLocale.value)?.short || "中文"
);
