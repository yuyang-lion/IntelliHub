import { watch } from "vue";
import { currentLocale } from "./i18n.js";

/**
 * Complete 6-language translation table for ALL buttons, placeholders, options,
 * and dynamic interactive controls across the entire IntelliHub Vue 3 app.
 * Tuple order: [en, ru, ja, ko, de]
 */
const DICT = {
  // === Common Buttons ===
  "取消": ["Cancel", "Отмена", "キャンセル", "취소", "Abbrechen"],
  "确定创建": ["Create", "Создать", "作成する", "생성 확인", "Erstellen"],
  "提交创建": ["Create", "Создать", "作成する", "생성 제출", "Erstellen"],
  "提交申请": ["Submit", "Отправить", "申請を送信", "신청 제출", "Absenden"],
  "提交": ["Submit", "Отправить", "送信", "제출", "Absenden"],
  "保存草稿": ["Save Draft", "Черновик", "下書き保存", "임시 저장", "Entwurf speichern"],
  "编辑": ["Edit", "Изменить", "編集", "편집", "Bearbeiten"],
  "删除": ["Delete", "Удалить", "削除", "삭제", "Löschen"],
  "关闭": ["Close", "Закрыть", "閉じる", "닫기", "Schließen"],
  "✕ 关闭": ["✕ Close", "✕ Закрыть", "✕ 閉じる", "✕ 닫기", "✕ Schließen"],
  "详情": ["Details", "Подробнее", "詳細", "상세", "Details"],
  "启用": ["Enable", "Включить", "有効化", "활성화", "Aktivieren"],
  "停用": ["Disable", "Отключить", "無効化", "비활성화", "Deaktivieren"],
  "启动": ["Enable", "Запустить", "有効化", "시작", "Aktivieren"],
  "禁用": ["Disable", "Отключить", "無効化", "비활성화", "Deaktivieren"],
  "显示": ["Show", "Показать", "表示", "표시", "Anzeigen"],
  "隐藏": ["Hide", "Скрыть", "非表示", "숨기기", "Verbergen"],
  "全选": ["Select All", "Выбрать все", "すべて選択", "전체 선택", "Alle wählen"],
  "取消全选": ["Deselect All", "Снять всё", "選択解除", "전체 해제", "Alle abwählen"],
  "数据库同步": ["DB Synced", "Синхр. с БД", "DB 同期", "DB 동기화", "DB-Sync"],
  "上一页": ["Prev", "Назад", "前へ", "이전", "Zurück"],
  "下一页": ["Next", "Далее", "次へ", "다음", "Weiter"],
  "跳至": ["Go to", "Перейти", "移動", "이동", "Gehe zu"],
  "+ 新建角色": ["+ New Role", "+ Новая роль", "+ ロール作成", "+ 역할 생성", "+ Neue Rolle"],
  "+ 新增互斥规则": ["+ Add Conflict Rule", "+ Добавить правило", "+ 競合ルール追加", "+ 충돌 규칙 추가", "+ Konfliktregel"],
  "角色管理": ["Roles", "Роли", "ロール管理", "역할 관리", "Rollen"],
  "权限互斥规则": ["Conflict Rules", "Правила конфликтов", "権限競合ルール", "권한 충돌 규칙", "Konfliktregeln"],
  "配置权限": ["Configure", "Настроить", "権限設定", "권한 설정", "Konfigurieren"],
  "重新扫描冲突": ["Rescan Conflicts", "Проверить конфликты", "競合を再スキャン", "충돌 다시 스캔", "Neu scannen"],
  "保存更改": ["Save Changes", "Сохранить", "変更を保存", "변경 저장", "Änderungen speichern"],
  "创建角色": ["Create Role", "Создать роль", "ロールを作成", "역할 생성", "Rolle erstellen"],
  "+ 加入角色": ["+ Add Member", "+ Добавить", "+ メンバー追加", "+ 멤버 추가", "+ Hinzufügen"],
  "+ 从组织架构添加成员": ["+ Add from Org Tree", "+ Из оргструктуры", "+ 組織ツリーから追加", "+ 조직도에서 추가", "+ Aus Org-Baum"],
  "⚙ 列设置": ["⚙ Columns", "⚙ Колонки", "⚙ 列設定", "⚙ 열 설정", "⚙ Spalten"],
  "恢复默认": ["Reset", "Сбросить", "リセット", "초기화", "Zurücksetzen"],
  "清空": ["Clear", "Очистить", "クリア", "지우기", "Leeren"],
  "清除": ["Clear", "Очистить", "クリア", "지우기", "Leeren"],
  "收起": ["Collapse", "Свернуть", "折りたたむ", "접기", "Einklappen"],
  "检索": ["Search", "Поиск", "検索", "검색", "Suchen"],
  "全部已读": ["Mark All Read", "Прочитать все", "すべて既読", "모두 읽음", "Alle gelesen"],

  // === RichCommentEditor ===
  "• 列表": ["• List", "• Список", "• 箇条書き", "• 목록", "• Liste"],
  "1. 编号": ["1. Numbered", "1. Нумерация", "1. 番号付き", "1. 번호", "1. Nummeriert"],

  // === LoginA01 ===
  "获取验证码": ["Send Code", "Получить код", "コード取得", "인증번호 받기", "Code senden"],
  "登录进入平台": ["Sign In", "Войти в систему", "ログイン", "로그인", "Anmelden"],
  "保存新密码并进入平台": ["Save Password & Enter", "Сохранить и войти", "パスワード保存して入場", "비밀번호 저장 후 입장", "Passwort speichern & anmelden"],
  "张伟 (超管)": ["Zhang Wei (Admin)", "Чжан Вэй (Админ)", "張偉 (管理者)", "장웨이 (관리자)", "Zhang Wei (Admin)"],
  "陈工 (审核员)": ["Chen (Reviewer)", "Чэнь (Ревьюер)", "陳 (審査官)", "천 (검토자)", "Chen (Prüfer)"],
  "李娜 (提供者)": ["Li Na (Provider)", "Ли На (Провайдер)", "李娜 (提供者)", "리나 (제공자)", "Li Na (Anbieter)"],
  "至少 8 位，包含字母和数字": ["At least 8 chars with letters & digits", "Минимум 8 символов (буквы и цифры)", "英数字を含む8文字以上", "영문·숫자 포함 8자 이상", "Mind. 8 Zeichen (Buchstaben & Zahlen)"],
  "再次输入新密码": ["Re-enter new password", "Повторите новый пароль", "新しいパスワードを再入力", "새 비밀번호 다시 입력", "Neues Passwort wiederholen"],

  // === PortalDetailP02P03 ===
  "MCP 广场": ["MCP Hub", "Каталог MCP", "MCP マーケット", "MCP 마켓", "MCP-Hub"],
  "申请自助试用": ["Self-Service Trial", "Пробный доступ", "セルフ試用申請", "셀프 체험 신청", "Testzugang anfordern"],
  "自助试用": ["Free Trial", "Пробный доступ", "試用開始", "셀프 체험", "Testzugang"],
  "申请正式授权": ["Request Formal Access", "Запросить доступ", "正式認可を申請", "정식 권한 신청", "Vollzugriff anfordern"],
  "⚡ P03 工具在线测试 (Tool Inspector)": ["⚡ P03 Tool Inspector", "⚡ P03 Инспектор инструментов", "⚡ P03 ツール検証 (Inspector)", "⚡ P03 도구 테스트 (Inspector)", "⚡ P03 Tool-Inspektor"],
  "⬇ 下载本地制品 Zip 包": ["⬇ Download Local Zip", "⬇ Скачать Zip-пакет", "⬇ ローカル Zip を取得", "⬇ 로컬 Zip 다운로드", "⬇ Lokales Zip laden"],
  "在线测试": ["Test Online", "Тест онлайн", "オンライン検証", "온라인 테스트", "Online testen"],
  "在线单测": ["Unit Test", "Тестировать", "単体テスト", "단위 테스트", "Testen"],
  "参数 Schema →": ["Schema →", "Схема →", "スキーマ →", "스키마 →", "Schema →"],
  "表单模式": ["Form Mode", "Форма", "フォーム形式", "폼 모드", "Formularmodus"],
  "✨ 一键填充示例": ["✨ Fill Example", "✨ Заполнить пример", "✨ サンプル入力", "✨ 예시 자동 입력", "✨ Beispiel füllen"],
  "▶ 执行工具调用": ["▶ Invoke Tool", "▶ Выполнить вызов", "▶ ツール実行", "▶ 도구 실행", "▶ Tool ausführen"],
  "显示明文": ["Reveal Key", "Показать ключ", "平文表示", "키 표시", "Schlüssel zeigen"],
  "隐藏凭证": ["Hide Key", "Скрыть ключ", "非表示", "키 숨기기", "Schlüssel verbergen"],
  "复制配置 JSON": ["Copy Config JSON", "Копировать JSON", "設定 JSON コピー", "설정 JSON 복사", "Config-JSON kopieren"],
  "去实验场体验 →": ["Try in Playground →", "Открыть в Полигоне →", "プレイグラウンドへ →", "플레이그라운드 체험 →", "Im Playground testen →"],
  "确认开通试用": ["Confirm Trial", "Активировать тест", "試用を開始", "체험 시작 확인", "Test aktivieren"],
  "提交授权申请": ["Submit Access Request", "Отправить заявку", "認可申請を送信", "권한 신청 제출", "Antrag senden"],
  "确认放行执行": ["Approve & Execute", "Подтвердить и выполнить", "承認して実行", "승인 및 실행", "Freigeben & ausführen"],

  // === SkillsMarketS01S02 ===
  "★ 已收藏": ["★ Starred", "★ В избранном", "★ お気に入り済", "★ 즐겨찾기됨", "★ Gemerkt"],
  "☆ 收藏": ["☆ Star", "☆ В избранное", "☆ お気に入り", "☆ 즐겨찾기", "☆ Merken"],
  "复制当前文件": ["Copy Current File", "Копировать файл", "現在のファイルをコピー", "현재 파일 복사", "Datei kopieren"],
  "复制 CLI 命令": ["Copy CLI Command", "Копировать CLI", "CLI コマンドをコピー", "CLI 명령 복사", "CLI-Befehl kopieren"],
  "复制 IDE 配置": ["Copy IDE Config", "Копировать IDE JSON", "IDE 設定をコピー", "IDE 설정 복사", "IDE-Config kopieren"],
  "复制 Git 命令": ["Copy Git Command", "Копировать Git", "Git コマンドをコピー", "Git 명령 복사", "Git-Befehl kopieren"],
  "⬇ 下载离线 Zip 技能包": ["⬇ Download Offline Zip", "⬇ Скачать Zip-пакет", "⬇ オフライン Zip を取得", "⬇ 오프라인 Zip 다운로드", "⬇ Offline-Zip laden"],
  "离线Zip": ["Zip", "Zip", "Zip", "Zip", "Zip"],
  "✓ 已安装（同步更新）": ["✓ Installed (Sync)", "✓ Установлен (Обновить)", "✓ 導入済（同期更新）", "✓ 설치됨 (동기화)", "✓ Installiert (Sync)"],
  "✓ 已安装（同步至当前客户端）": ["✓ Installed (Sync Client)", "✓ Установлен (Синхр.)", "✓ 導入済（クライアント同期）", "✓ 설치됨 (클라이언트 동기화)", "✓ Installiert (Sync)"],

  // === PlaygroundP04 & MyServicesP05 ===
  "📊 BI 洞察 Skill + 图表 MCP": ["📊 BI Insight Skill + Chart MCP", "📊 BI Skill + Графики MCP", "📊 BI 洞察 Skill + チャート MCP", "📊 BI 인사이트 Skill + 차트 MCP", "📊 BI-Skill + Diagramm-MCP"],
  "🔍 综合业务套餐查询": ["🔍 Query Service Packages", "🔍 Поиск тарифов", "🔍 業務プラン照会", "🔍 업무 요금제 조회", "🔍 Pakete abfragen"],
  "⚠ 高危调账 (触发 HITL)": ["⚠ High-Risk Refund (Trigger HITL)", "⚠ Опасный возврат (HITL)", "⚠ 高リスク返金 (HITL発火)", "⚠ 고위험 환불 (HITL 트리거)", "⚠ Hochrisiko-Erstattung (HITL)"],
  "复制新密钥并关闭": ["Copy New Key & Close", "Скопировать ключ и закрыть", "新鍵をコピーして閉じる", "새 키 복사 후 닫기", "Neuen Schlüssel kopieren"],

  // === ProcessCenterP06 ===
  "新建事项": ["New Request", "Новая заявка", "新規申請", "새 요청", "Neuer Antrag"],
  "我的待办": ["My To-Do", "К выполнению", "未処理タスク", "내 할 일", "Meine Aufgaben"],
  "抄送我的": ["CC to Me", "Копии мне", "CC 受信", "참조됨", "In Kopie"],
  "我的已办": ["Completed", "Выполненные", "処理済み", "처리 완료", "Erledigt"],
  "我发起的": ["My Requests", "Мои заявки", "自分の申請", "내가 신청함", "Meine Anträge"],
  "委托设置": ["Delegation", "Делегирование", "代理承認設定", "위임 설정", "Vertretung"],
  "收起导航": ["Collapse Nav", "Свернуть меню", "ナビを閉じる", "메뉴 접기", "Menü einklappen"],
  "展开导航": ["Expand Nav", "Развернуть меню", "ナビを開く", "메뉴 펼치기", "Menü ausklappen"],
  "+ 新建事项": ["+ New Request", "+ Новая заявка", "+ 新規申請", "+ 새 요청", "+ Neuer Antrag"],
  "+ 新建事项 +": ["+ New Request", "+ Новая заявка", "+ 新規申請", "+ 새 요청", "+ Neuer Antrag"],
  "未读": ["Unread", "Непрочит.", "未読", "읽지 않음", "Ungelesen"],
  "标题（已拼接单号）": ["Title (with Order No.)", "Заголовок (с № заявки)", "件名（申請番号付き）", "제목 (신청번호 포함)", "Titel (mit Antragsnr.)"],
  "操作类型 / 当前节点": ["Type / Current Stage", "Тип / Текущий этап", "種別 / 現在ノード", "유형 / 현재 단계", "Typ / Aktuelle Stufe"],
  "创建时间": ["Created At", "Создано", "作成日時", "생성 일시", "Erstellt am"],
  "发起人": ["Initiator", "Инициатор", "申請者", "기안자", "Antragsteller"],
  "审批人 / 快捷操作": ["Approver / Quick Actions", "Согласующий / Действия", "承認者 / クイック操作", "결재자 / 빠른 작업", "Prüfer / Schnellaktionen"],
  "抄送人 / 抄送时间": ["CC From / Time", "Копия от / Время", "CC 送信者 / 日時", "참조자 / 참조 일시", "CC von / Zeitpunkt"],
  "审批节点 / 状态": ["Stage / Status", "Этап / Статус", "承認ノード / 状態", "결재 단계 / 상태", "Stufe / Status"],
  "当前节点 / 流程状态": ["Current Stage / Status", "Текущий этап / Статус", "現在ノード / 状態", "현재 단계 / 상태", "Aktuelle Stufe / Status"],
  "处理时间": ["Processed At", "Обработано", "処理日時", "처리 일시", "Bearbeitet am"],
  "结束时间": ["Completed At", "Завершено", "終了日時", "종료 일시", "Abgeschlossen am"],
  "业务与营销支撑": ["Business & Marketing", "Бизнес и маркетинг", "業務・マーケティング", "비즈니스 및 마케팅", "Vertrieb & Marketing"],
  "运维与可观测": ["Ops & Observability", "Эксплуатация и мониторинг", "運用・オブザーバビリティ", "운영 및 관측성", "Ops & Observability"],

  // === Console C04 / C02 / Sidebar / Login / Categories ===
  "审批与自动化连通性验证工作台": ["Approval & Connectivity Verification Workbench", "Центр согласований и проверки доступности", "承認・接続性自動検証ワークベンチ", "결재 및 자동 연결성 검증 워크벤치", "Freigabe- & Konnektivitäts-Workbench"],
  "BPMN 2.0 实时审批进度": ["BPMN 2.0 Live Approval Progress", "Ход согласования BPMN 2.0", "BPMN 2.0 リアルタイム承認進捗", "BPMN 2.0 실시간 결재 진행", "BPMN 2.0 Live-Freigabestatus"],
  "已通过": ["Approved", "Одобрено", "承認済", "승인됨", "Freigegeben"],
  "当前待办": ["In Progress", "В работе", "処理中", "진행 중", "Offen"],
  "已驳回": ["Rejected", "Отклонено", "却下済", "반려됨", "Abgelehnt"],
  "■ 已通过": ["■ Approved", "■ Одобрено", "■ 承認済", "■ 승인됨", "■ Freigegeben"],
  "■ 当前待办": ["■ In Progress", "■ В работе", "■ 処理中", "■ 진행 중", "■ Offen"],
  "■ 已驳回": ["■ Rejected", "■ Отклонено", "■ 却下済", "■ 반려됨", "■ Abgelehnt"],
  "当前视图下暂无与您相关的流程记录": ["No workflow records in this view", "Нет записей в этом разделе", "このビューに該当する申請はありません", "현재 보기에 표시할 결재 내역이 없습니다", "Keine Vorgänge in dieser Ansicht"],
  "新增账户 / 4A 从账号开户（有效期 ≤ 1 年）": ["Create Account / 4A Sub-Account (Validity ≤ 1 yr)", "Новый аккаунт 4A (срок ≤ 1 года)", "新規アカウント / 4A サブ口座作成（有効期間 ≤ 1年）", "계정 추가 / 4A 계정 개설 (유효기간 ≤ 1년)", "Neues Konto / 4A-Zugang (Gültigkeit ≤ 1 Jahr)"],
  "* 姓名": ["* Full Name", "* ФИО", "* 氏名", "* 성명", "* Name"],
  "* 4A 主账号": ["* 4A Account ID", "* 4A-аккаунт", "* 4A アカウント", "* 4A 계정 ID", "* 4A-Konto"],
  "工单号：": ["Order No.: ", "Заявка №: ", "申請番号：", "신청번호: ", "Antragsnr.: "],
  "MCP编码：": ["MCP Code: ", "Код MCP: ", "MCPコード：", "MCP 코드: ", "MCP-Code: "],
  "申请人：": ["Applicant: ", "Заявитель: ", "申請者：", "신청자: ", "Antragsteller: "],
  "审批结论：": ["Decision: ", "Решение: ", "承認結果：", "결재 결론: ", "Entscheidung: "],
  "MCP 服务生命周期管理": ["MCP Service Lifecycle Management", "Управление жизненным циклом MCP", "MCP サービスライフサイクル管理", "MCP 서비스 수명 주기 관리", "MCP-Service-Lifecycle-Verwaltung"],
  "服务编码": ["Service Code", "Код сервиса", "サービスコード", "서비스 코드", "Service-Code"],
  "MCP 服务名称": ["MCP Service Name", "Название MCP-сервиса", "MCP サービス名", "MCP 서비스명", "MCP-Servicename"],
  "模式": ["Mode", "Режим", "モード", "모드", "Modus"],
  "状态": ["Status", "Статус", "状態", "상태", "Status"],
  "广场上架": ["Marketplace", "Публикация", "公開状態", "마켓 게시", "Marktplatz"],
  "操作": ["Actions", "Действия", "操作", "작업", "Aktionen"],
  "已上架": ["Listed", "Опубликован", "公開中", "게시됨", "Veröffentlicht"],
  "未上架": ["Unlisted", "Снят", "未公開", "미게시", "Nicht gelistet"],
  "企业手机号": ["Enterprise Mobile", "Корпоративный телефон", "企業携帯番号", "기업 휴대전화", "Diensttelefon"],
  "短信验证码": ["SMS Code", "SMS-код", "SMS 認証コード", "SMS 인증번호", "SMS-Code"],
  "4A 主账号 / 工号": ["4A Account / Employee ID", "Учетная запись 4A / ID", "4A アカウント / 社員番号", "4A 계정 / 사번", "4A-Konto / Personalnr."],
  "登录密码": ["Password", "Пароль", "パスワード", "비밀번호", "Passwort"],
  "快捷切换演示账号（验证多角色审批与 SOD 隔离）": ["Quick Demo Accounts (Test RBAC & SoD Isolation)", "Быстрые демо-аккаунты (проверка RBAC и SoD)", "デモアカウント切替（RBAC・SoD 検証用）", "데모 계정 빠른 전환 (RBAC 및 SoD 검증)", "Schnelle Demo-Konten (RBAC & SoD testen)"],
  "已启用连续失败 5 次锁定 15 分钟与高危操作 MFA 二次核验": ["5-attempt 15m lockout & MFA for high-risk actions enabled", "Включена блокировка после 5 ошибок (15 мин) и MFA", "5回失敗で15分ロック＆高リスク操作 MFA 有効", "5회 실패 시 15분 잠금 및 고위험 MFA 적용", "15-Min.-Sperre nach 5 Fehlversuchen & MFA aktiv"],
  "AI 智能与大模型": ["AI & LLMs", "ИИ и LLM", "AI・大規模モデル", "AI 및 LLM", "KI & LLMs"],
  "安全与风控合规": ["Security & Compliance", "Безопасность и комплаенс", "セキュリティ・統制", "보안 및 컴플라이언스", "Sicherheit & Compliance"],
  "智慧办公协同": ["Smart Office", "Умный офис", "スマートオフィス", "스마트 오피스", "Smart Office"],
  "大数据与洞察": ["Big Data & BI", "Данные и BI", "ビッグデータ・BI", "빅데이터 및 BI", "Big Data & BI"],
  "研发效能与 DevOps": ["DevOps & Engineering", "DevOps и разработка", "開発効率・DevOps", "개발 및 DevOps", "DevOps & Entwicklung"],
  "客户服务与营销": ["Customer & Marketing", "Сервис и маркетинг", "顧客対応・マーケ", "고객 서비스·마케팅", "Kundenservice & Marketing"],
  "财务与供应链": ["Finance & Supply Chain", "Финансы и логистика", "財務・サプライチェーン", "재무 및 공급망", "Finanzen & Lieferkette"],
  "研发与编程辅助": ["Coding & Dev", "Разработка и код", "開発・コーディング", "개발 및 코딩 지원", "Entwicklung & Coding"],
  "数据分析与可视化": ["Data & Visualization", "Аналитика данных", "データ分析・可視化", "데이터 분석·시각화", "Datenanalyse & BI"],
  "安全合规与审计": ["Security & Audit", "Безопасность и аудит", "セキュリティ監査", "보안 감사", "Sicherheit & Audit"],
  "企业办公与文档": ["Office & Docs", "Офис и документы", "オフィス・文書", "오피스 및 문서", "Büro & Dokumente"],
  "☰ 收起导航": ["☰ Collapse Nav", "☰ Свернуть меню", "☰ ナビを閉じる", "☰ 메뉴 접기", "☰ Menü einklappen"],
  "☰ 展开导航": ["☰ Expand Nav", "☰ Развернуть меню", "☰ ナビを開く", "☰ 메뉴 펼치기", "☰ Menü ausklappen"],
  // === ConsoleC09 Provider Names ===
  "阿里云通义千问 (DashScope)": ["Alibaba Qwen (DashScope)", "Alibaba Qwen (DashScope)", "Alibaba Qwen (DashScope)", "Alibaba Qwen (DashScope)", "Alibaba Qwen (DashScope)"],
  "智谱清言 (GLM)": ["Zhipu GLM", "Zhipu GLM", "Zhipu GLM", "Zhipu GLM", "Zhipu GLM"],
  "月之暗面 Kimi": ["Moonshot Kimi", "Moonshot Kimi", "Moonshot Kimi", "Moonshot Kimi", "Moonshot Kimi"],
  "自定义 OpenAI 兼容服务": ["Custom OpenAI-Compatible", "Свой OpenAI-совместимый", "カスタム OpenAI 互換", "사용자 정의 OpenAI 호환", "Benutzerdef. OpenAI-kompatibel"],
  "+ 新建委托": ["+ New Delegation", "+ Новое делегирование", "+ 代理承認を追加", "+ 새 위임 등록", "+ Neue Vertretung"],
  "⧨ 高级搜索": ["⧨ Advanced Filter", "⧨ Расширенный поиск", "⧨ 詳細検索", "⧨ 상세 검색", "⧨ Erweiterte Suche"],
  "批量转办": ["Batch Transfer", "Массовая передача", "一括転送", "일괄 전달", "Stapel-Weiterleitung"],
  "批量驳回": ["Batch Reject", "Массовый отказ", "一括却下", "일괄 반려", "Stapel-Ablehnung"],
  "催办": ["Nudge", "Напомнить", "催促", "독촉", "Erinnern"],
  "撤销": ["Withdraw", "Отозвать", "取り下げ", "회수", "Zurückziehen"],
  "作废": ["Void", "Аннулировать", "無効化", "무효화", "Stornieren"],
  "抄送": ["CC", "Копия", "CC", "참조", "CC"],
  "跟踪": ["Track", "Отследить", "追跡", "추적", "Verfolgen"],
  "通过": ["Approve", "Одобрить", "承認", "승인", "Genehmigen"],
  "审批通过": ["Approve", "Одобрить", "承認する", "승인 완료", "Genehmigen"],
  "驳回": ["Reject", "Отклонить", "却下", "반려", "Ablehnen"],
  "转办": ["Transfer", "Передать", "転送", "전달", "Weiterleiten"],
  "表单详情": ["Form Details", "Детали формы", "フォーム詳細", "양식 상세", "Formulardetails"],
  "重新提交": ["Resubmit", "Отправить снова", "再提出", "재제출", "Erneut senden"],
  "⤢ 全屏": ["⤢ Fullscreen", "⤢ На весь экран", "⤢ 全画面", "⤢ 전체 화면", "⤢ Vollbild"],
  "退出全屏": ["Exit Fullscreen", "Выйти из полноэкранного", "全画面終了", "전체 화면 종료", "Vollbild beenden"],
  "⇤ 展开审批记录": ["⇤ Show History", "⇤ История согласований", "⇤ 承認履歴を表示", "⇤ 결재 이력 펼치기", "⇤ Verlauf anzeigen"],
  "审批记录": ["Approval History", "История", "承認履歴", "결재 이력", "Verlauf"],
  "流程图": ["Flowchart", "Схема BPMN", "フロー図", "흐름도", "Flussdiagramm"],
  "自适应": ["Fit View", "По размеру", "画面に合わせる", "화면 맞춤", "Anpassen"],

  // === ConsoleC01–C09 ===
  "+ 新增应用": ["+ New App", "+ Новое приложение", "+ アプリ追加", "+ 앱 추가", "+ Neue App"],
  "⚡ 一键提交封装并同步至 MCP 广场 →": ["⚡ Wrap & Publish to MCP Hub →", "⚡ Обернуть и опубликовать →", "⚡ ラップして MCP 広場へ公開 →", "⚡ 래핑 후 MCP 마켓 동기화 →", "⚡ Verpacken & im MCP-Hub veröffentlichen →"],
  "+ 提交线上网络策略单": ["+ Submit Net Policy", "+ Заявка на сеть", "+ ネットワーク申請", "+ 네트워크 정책 신청", "+ Netzwerkrichtlinie beantragen"],
  // === Network & Outbound Egress (v2.1) ===
  "网络与外联安全": ["Network & Outbound Security", "Сеть и исходящая безопасность", "ネットワーク・外部連携セキュリティ", "네트워크 및 아웃바운드 보안", "Netzwerk- & Egress-Sicherheit"],
  "允许平台调用的外部系统": ["Allowed Outbound Systems", "Разрешенные внешние системы", "許可された外部呼び出し先", "허용된 외부 호출 시스템", "Zulässige externe Zielsysteme"],
  "平台域名与证书": ["Platform Domains & Certificates", "Домены и сертификаты", "ドメインと証明書", "도메인 및 인증서", "Domains & Zertifikate"],
  "网络开通申请单": ["Network Access Requests", "Заявки на доступ к сети", "ネットワーク開通申請", "네트워크 개통 신청", "Netzwerk-Freigabeanträge"],
  "外部调用控制": ["Outbound Call Control", "Контроль исходящих вызовов", "外部呼び出し制御", "외부 호출 제어", "Ausgehende Aufrufsteuerung"],
  "允许平台调用的外部地址": ["Allowed Outbound Destinations", "Разрешенные внешние адреса", "許可された外部呼び出し先アドレス", "허용된 외부 호출 주소", "Zulässige externe Zieladressen"],
  "测试外部网址能否调用": ["Test Outbound URL", "Проверить внешний URL", "外部 URL 呼び出しテスト", "외부 URL 호출 테스트", "Externe URL testen"],
  "默认安全底线": ["Default Safety Floor", "Базовые правила безопасности", "デフォルト安全下限", "기본 보안 하한선", "Standard-Sicherheitsgrenze"],
  "平台默认安全底线": ["Platform Safety Floor", "Базовые правила защиты", "プラットフォーム安全下限", "플랫폼 기본 보안 하한선", "Plattform-Sicherheitsgrenze"],
  "拦截日志": ["Blocked Logs", "Журнал блокировок", "ブロック履歴", "차단 로그", "Blockier-Protokoll"],
  "灰度提醒": ["Observe Alerts", "Предупреждения", "試行アラート", "관찰 알림", "Test-Hinweise"],
  "测试网址": ["Test URL", "Проверить URL", "URL テスト", "URL 테스트", "URL testen"],
  "安全底线": ["Safety Floor", "Базовая защита", "安全下限", "보안 하한선", "Sicherheitsgrenze"],
  "修改策略": ["Edit Policy", "Изменить политику", "ポリシー変更", "정책 수정", "Richtlinie ändern"],
  "修改外部调用策略": ["Edit Outbound Policy", "Изменить исходящую политику", "外部呼び出しポリシー変更", "외부 호출 정책 수정", "Ausgehende Richtlinie ändern"],
  "保存并生效": ["Save & Apply", "Сохранить и применить", "保存して反映", "저장 및 적용", "Speichern & anwenden"],
  "直接拦截": ["Block Immediately", "Прямая блокировка", "即時ブロック", "즉시 차단", "Sofort blockieren"],
  "默认安全（推荐）": ["Default Safe (Recommended)", "Стандартная защита (реком.)", "デフォルト安全（推奨）", "기본 안전 (권장)", "Standard-Schutz (Empfohlen)"],
  "仅限名单内地址（高安全）": ["Allowlist Only (High Security)", "Только по списку (высокая защита)", "許可リストのみ（高セキュリティ）", "허용 목록 전용 (고보안)", "Nur Zulassungsliste (Hohe Sicherheit)"],
  "直接拦截（推荐）": ["Block Immediately (Recommended)", "Блокировать сразу (реком.)", "即時ブロック（推奨）", "즉시 차단 (권장)", "Sofort blockieren (Empfohlen)"],
  "先记录提醒，不阻断业务（灰度试跑）": ["Log Warning Only (Observe Mode)", "Только запись (режим наблюдения)", "記録のみ・遮断しない（試行）", "경고만 기록 (관찰 모드)", "Nur protokollieren (Testmodus)"],
  "发现待放行数据源": ["Discover Data Sources", "Найти источники данных", "未登録データソースを検出", "미등록 데이터 소스 찾기", "Datenquellen erkennen"],
  "+ 添加外部地址": ["+ Add Destination", "+ Добавить адрес", "+ 外部アドレスを追加", "+ 외부 주소 추가", "+ Ziel hinzufügen"],
  "+ 添加域名与证书": ["+ Add Domain & Cert", "+ Добавить домен и TLS", "+ ドメイン・証明書を追加", "+ 도메인 및 인증서 추가", "+ Domain & Zertifikat hinzufügen"],
  "更换证书": ["Replace Cert", "Заменить сертификат", "証明書を更新", "인증서 교체", "Zertifikat ersetzen"],
  "前往流程中心 →": ["Open Process Center →", "В центр процессов →", "ワークフローへ →", "결재 센터 이동 →", "Zum Workflow-Center →"],
  "提交进入审批流程": ["Submit for BPMN Approval", "Отправить на BPMN", "BPMN 承認へ提出", "BPMN 결재 제출", "Zur BPMN-Freigabe senden"],
  "保存证书配置": ["Save Certificate", "Сохранить сертификат", "証明書設定を保存", "인증서 설정 저장", "Zertifikat speichern"],
  "+ 添加域名与证书": ["+ Add Domain & Cert", "+ Добавить домен и сертификат", "+ ドメイン・証明書を追加", "+ 도메인 및 인증서 추가", "+ Domain & Zertifikat hinzufügen"],
  "更换/续期证书": ["Renew Certificate", "Обновить сертификат", "証明書を更新", "인증서 갱신", "Zertifikat erneuern"],
  "上传自有证书（.pem / .crt）": ["Upload Custom Cert (.pem/.crt)", "Свой сертификат (.pem/.crt)", "独自証明書をアップロード", "자체 인증서 업로드 (.pem/.crt)", "Eigenes Zertifikat (.pem/.crt)"],
  "复用平台泛域名证书": ["Use Platform Wildcard Cert", "Сертификат платформы", "プラットフォーム共通証明書", "플랫폼 와일드카드 인증서", "Plattform-Wildcard-Zertifikat"],
  "解析证书": ["Parse Certificate", "Проверить сертификат", "証明書を解析", "인증서 분석", "Zertifikat prüfen"],
  "选择证书文件": ["Choose Cert File", "Выбрать файл сертификата", "証明書ファイルを選択", "인증서 파일 선택", "Zertifikatsdatei wählen"],
  "选择私钥文件": ["Choose Key File", "Выбрать файл ключа", "秘密鍵ファイルを選択", "개인 키 파일 선택", "Schlüsseldatei wählen"],
  "确认更换证书": ["Confirm Renewal", "Подтвердить замену", "証明書更新を確認", "인증서 교체 확인", "Erneuerung bestätigen"],
  "+ 提交网络开通申请": ["+ New Network Request", "+ Новая заявка", "+ ネットワーク開通申請", "+ 네트워크 개통 신청", "+ Neuer Netzwerkantrag"],
  "立即测试": ["Test Now", "Проверить", "今すぐテスト", "지금 테스트", "Jetzt testen"],
  "确认添加": ["Confirm Add", "Добавить", "追加を確認", "추가 확인", "Hinzufügen bestätigen"],
  "保存修改": ["Save Changes", "Сохранить", "変更を保存", "변경 사항 저장", "Änderungen speichern"],
  "搜索系统名称或地址...": ["Search system or destination...", "Поиск системы или адреса...", "システム名・アドレスを検索...", "시스템명 또는 주소 검색...", "System oder Ziel suchen..."],
  "管理允许调用名单 →": ["Manage Outbound Allowlist →", "Управление списком →", "外部呼び出し許可リスト →", "외부 호출 허용 목록 →", "Zulassungsliste verwalten →"],
  "一键加入允许调用名单 →": ["Add to Outbound Allowlist →", "Добавить в список →", "許可リストに追加 →", "호출 허용 목록에 추가 →", "Zur Zulassungsliste hinzufügen →"],
  "查看审计记录": ["View Audit Log", "Журнал аудита", "監査ログを見る", "감사 로그 보기", "Audit-Log ansehen"],
  "↓ 导出脱敏审计报告 CSV": ["↓ Export Redacted Audit CSV", "↓ Экспорт аудита CSV", "↓ 監査レポート CSV 出力", "↓ 감사 보고서 CSV 내보내기", "↓ Audit-Bericht (CSV) exportieren"],
  "链路详情": ["Trace Details", "Детали трассы", "トレース詳細", "추적 상세", "Trace-Details"],
  "+ 发布新 Skill": ["+ Publish Skill", "+ Опубликовать Skill", "+ 新規 Skill 公開", "+ 새 Skill 게시", "+ Skill veröffentlichen"],
  "设为精选": ["Feature", "В избранное", "厳選に設定", "추천 설정", "Hervorheben"],
  "取消精选": ["Unfeature", "Убрать из избр.", "厳選解除", "추천 해제", "Entfernen"],
  "上架": ["List", "Опубликовать", "公開", "게시", "Veröffentlichen"],
  "下架": ["Unlist", "Снять с публ.", "非公開", "게시 중지", "Ausblenden"],
  "发布并上架": ["Publish & List", "Опубликовать", "公開して掲載", "게시 및 등록", "Veröffentlichen"],
  "去 P04 AI 实验场使用 →": ["Open AI Playground →", "Открыть AI Полигон →", "AI プレイグラウンドへ →", "AI 플레이그라운드 이동 →", "AI-Playground öffnen →"],
  "+ 新增模型供应商": ["+ Add Provider", "+ Добавить провайдера", "+ プロバイダー追加", "+ 모델 공급사 추가", "+ Anbieter hinzufügen"],
  "取消编辑": ["Cancel Edit", "Отменить правку", "編集をキャンセル", "편집 취소", "Bearbeitung abbrechen"],
  "⚡ 获取供应商模型": ["⚡ Fetch Provider Models", "⚡ Загрузить модели", "⚡ モデル一覧を取得", "⚡ 공급사 모델 불러오기", "⚡ Modelle abrufen"],
  "拉取中...": ["Fetching...", "Загрузка...", "取得中...", "불러오는 중...", "Laden..."],
  "+ 追加": ["+ Add", "+ Добавить", "+ 追加", "+ 추가", "+ Hinzufügen"],
  "💾 保存模型配置并同步至 AI 实验场": ["💾 Save & Sync to AI Playground", "💾 Сохранить и синхронизировать", "💾 保存してプレイグラウンドへ同期", "💾 저장 후 AI 플레이그라운드 동기화", "💾 Speichern & mit Playground synchronisieren"],
  "⚡ 存量 API 零代码封装": ["⚡ Wrap Legacy API", "⚡ Обернуть REST API", "⚡ 既存 API ノーコード化", "⚡ 기존 API 노코드 래핑", "⚡ Legacy-API verpacken"],
  "⚙ 调整 BPMN 审批流": ["⚙ Configure BPMN", "⚙ Настроить BPMN", "⚙ BPMN フロー設定", "⚙ BPMN 결재선 설정", "⚙ BPMN konfigurieren"],
  "+ 新增 MCP 服务": ["+ New MCP Service", "+ Новый MCP сервис", "+ MCP サービス追加", "+ MCP 서비스 추가", "+ Neuer MCP-Dienst"],
  "调整流程 →": ["Edit Workflow →", "Изменить процесс →", "フロー編集 →", "워크플로 편집 →", "Workflow bearbeiten →"],
  "Remote 远程网关 (Streamable HTTP / SSE)": ["Remote Gateway (Streamable HTTP / SSE)", "Удаленный шлюз (HTTP / SSE)", "Remote ゲートウェイ (HTTP / SSE)", "Remote 게이트웨이 (HTTP / SSE)", "Remote-Gateway (HTTP / SSE)"],
  "Local 本地制品 (Stdio Zip 包)": ["Local Artifact (Stdio Zip)", "Локальный пакет (Stdio Zip)", "Local パッケージ (Stdio Zip)", "Local 패키지 (Stdio Zip)", "Lokales Paket (Stdio Zip)"],
  "⬆ 模拟上传 Zip 制品并触发扫描": ["⬆ Upload Zip & Run Scan", "⬆ Загрузить Zip и сканировать", "⬆ Zip アップロード＆スキャン", "⬆ Zip 업로드 및 보안 스캔", "⬆ Zip hochladen & scannen"],
  "⚡ 自动探测后端 Tools": ["⚡ Auto-Probe Backend Tools", "⚡ Автопоиск инструментов", "⚡ バックエンド Tools 自動検出", "⚡ 백엔드 도구 자동 탐지", "⚡ Backend-Tools erkennen"],
  "← 上一步": ["← Previous", "← Назад", "← 前へ", "← 이전", "← Zurück"],
  "下一步 →": ["Next →", "Далее →", "次へ →", "다음 →", "Weiter →"],
  "提交并触发 BPMN 审批 →": ["Submit & Start BPMN →", "Отправить на BPMN →", "提出して BPMN 承認開始 →", "제출 및 BPMN 결재 시작 →", "Senden & BPMN starten →"],
  "提交审批": ["Submit Approval", "На согласование", "承認申請", "결재 요청", "Zur Freigabe"],
  "⚙ 自定义 BPMN 2.0 审批流程": ["⚙ Customize BPMN 2.0", "⚙ Настроить BPMN 2.0", "⚙ BPMN 2.0 カスタマイズ", "⚙ BPMN 2.0 맞춤 설정", "⚙ BPMN 2.0 anpassen"],
  "立即探测": ["Probe Now", "Проверить", "今すぐ検証", "즉시 탐지", "Jetzt prüfen"],
  "重新探测": ["Re-probe", "Проверить снова", "再検証", "다시 탐지", "Erneut prüfen"],
  "✓ 审核通过并同步网关": ["✓ Approve & Sync Gateway", "✓ Одобрить и синхронизировать", "✓ 承認してゲートウェイ同期", "✓ 승인 및 게이트웨이 동기화", "✓ Freigeben & Gateway sync"],

  // === IAM Views ===
  "⚡ 立即同步 OA / LDAP": ["⚡ Sync OA / LDAP", "⚡ Синхр. OA / LDAP", "⚡ OA / LDAP 即時同期", "⚡ OA / LDAP 즉시 동기화", "⚡ OA / LDAP synchronisieren"],
  "+ 新增子组织": ["+ Add Sub-Org", "+ Подразделение", "+ 子組織を追加", "+ 하위 조직 추가", "+ Unterorganisation"],
  "+ 关联 5 位服务机构": ["+ Link Service Org", "+ Привязать орг.", "+ サービス機関を紐付", "+ 서비스 기관 연결", "+ Dienststelle verknüpfen"],
  "+ 新增账户 / 4A 开户": ["+ New User / 4A", "+ Новый аккаунт 4A", "+ アカウント作成 / 4A", "+ 계정 추가 / 4A", "+ Benutzer / 4A anlegen"],
  "分配角色": ["Assign Roles", "Роли", "ロール割当", "역할 할당", "Rollen zuweisen"],
  "重置密码": ["Reset Password", "Сброс пароля", "パスワード再設定", "비밀번호 초기화", "Passwort zurücksetzen"],
  "续期1年": ["Extend 1 Yr", "Продлить на год", "1年延長", "1년 연장", "+1 Jahr"],
  "冻结": ["Lock", "Блокировать", "凍結", "잠금", "Sperren"],
  "解锁": ["Unlock", "Разблокировать", "解除", "잠금 해제", "Entsperren"],
  "踢下线": ["Kick Session", "Завершить сессию", "強制ログアウト", "강제 로그아웃", "Sitzung beenden"],
  "强制踢出": ["Force Kick", "Выгнать", "強制切断", "강제 종료", "Trennen"],
  "离职销户": ["Close Account", "Закрыть аккаунт", "退職・削除", "퇴사/폐쇄", "Konto schließen"],
  "提交开户": ["Create User", "Создать аккаунт", "アカウント作成", "계정 생성", "Konto anlegen"],
  "保存角色授权": ["Save Roles", "Сохранить роли", "ロール保存", "역할 저장", "Rollen speichern"],
  "确认重置密码": ["Confirm Reset", "Подтвердить сброс", "再設定を確認", "초기화 확인", "Zurücksetzen bestätigen"],
  "确认执行离职销户": ["Confirm Closure", "Подтвердить закрытие", "アカウント削除確認", "폐쇄 실행 확인", "Schließung bestätigen"],
  "+ 新建自定义角色": ["+ New Custom Role", "+ Новая роль", "+ カスタムロール作成", "+ 맞춤 역할 추가", "+ Benutzerdefinierte Rolle"],
  "保存权限矩阵并实时下发": ["Save & Push RBAC Matrix", "Сохранить матрицу RBAC", "権限マトリクスを即時反映", "권한 매트릭스 저장 및 반영", "RBAC-Matrix speichern"],
  "⚡ 测试连通": ["⚡ Test Connection", "⚡ Тест связи", "⚡ 接続テスト", "⚡ 연결 테스트", "⚡ Verbindung testen"],
  "保存并热更新基线": ["Save & Hot-Reload Policy", "Сохранить политику", "ポリシーを即時反映", "정책 저장 및 즉시 반영", "Richtlinie speichern"],

  // === Workflow List & Designer ===
  "← 返回列表": ["← Back to List", "← К списку", "← 一覧へ戻る", "← 목록으로", "← Zur Liste"],
  "重做": ["Redo", "Повторить", "やり直し", "다시 실행", "Wiederholen"],
  "适应画布": ["Fit Canvas", "Вписать", "キャンバスに合わせる", "캔버스 맞춤", "Anpassen"],
  "导出 .bpmn": ["Export .bpmn", "Экспорт .bpmn", ".bpmn 出力", ".bpmn 내보내기", ".bpmn exportieren"],
  "XML 源码": ["XML Source", "Исходный XML", "XML ソース", "XML 소스", "XML-Quelltext"],
  "⚡ 校验流程": ["⚡ Validate Flow", "⚡ Проверить схему", "⚡ フロー検証", "⚡ 워크플로 검증", "⚡ Prüfen"],
  "发布启用": ["Publish & Enable", "Опубликовать", "公開して有効化", "게시 및 활성화", "Veröffentlichen"],
  "↑ 导入 .bpmn 文件": ["↑ Import .bpmn", "↑ Импорт .bpmn", "↑ .bpmn 読込", "↑ .bpmn 가져오기", "↑ .bpmn importieren"],
  "+ 新建审批流程": ["+ New Workflow", "+ Новый процесс", "+ 新規承認フロー", "+ 새 결재 흐름", "+ Neuer Workflow"],
  "设计流程": ["Design", "Редактор", "フロー設計", "흐름 설계", "Entwerfen"],
  "复制模板": ["Clone", "Копировать", "複製", "복제", "Duplizieren"],
  "设为默认": ["Set Default", "По умолчанию", "デフォルト設定", "기본값 설정", "Als Standard"],
  "基于此模板创建 →": ["Use Template →", "Из шаблона →", "テンプレートから作成 →", "이 템플릿으로 생성 →", "Vorlage nutzen →"],
  "创建并进入画布": ["Create & Open Canvas", "Создать и открыть", "作成して画布を開く", "생성 후 캔버스 열기", "Erstellen & öffnen"],

  // === All Input / Textarea Placeholders ===
  "如：智能客服 Agent 平台": ["e.g., Smart Support Agent Platform", "Напр.: Платформа AI-поддержки", "例：スマートカスタマー対応 Agent", "예: 스마트 고객상담 Agent 플랫폼", "z.B. Smart-Support-Agent-Plattform"],
  "按 TraceID / MCP / Tool 检索...": ["Search by TraceID / MCP / Tool...", "Поиск по TraceID / MCP / Tool...", "TraceID / MCP / Tool で検索...", "TraceID / MCP / Tool 검색...", "Nach TraceID / MCP / Tool suchen..."],
  "如：SQL 性能优化专家 Skill": ["e.g., SQL Performance Tuning Skill", "Напр.: Эксперт оптимизации SQL", "例：SQL パフォーマンス最適化 Skill", "예: SQL 성능 최적화 전문가 Skill", "z.B. SQL-Performance-Experte Skill"],
  "输入供应商 API Key，如 sk-xxxxxxxx...": ["Enter provider API Key, e.g. sk-xxxx...", "Введите API-ключ (sk-xxxx...)", "API Key を入力（例：sk-xxxx...）", "공급사 API Key 입력 (sk-xxxx...)", "Anbieter-API-Key eingeben (sk-xxxx...)"],
  "自定义模型 ID...": ["Custom model ID...", "ID модели...", "カスタムモデル ID...", "사용자 정의 모델 ID...", "Eigene Modell-ID..."],
  "如：crm-insight-mcp": ["e.g., crm-insight-mcp", "Напр.: crm-insight-mcp", "例：crm-insight-mcp", "예: crm-insight-mcp", "z.B. crm-insight-mcp"],
  "如：客户洞察分析 MCP": ["e.g., Customer Insight MCP", "Напр.: Аналитика клиентов MCP", "例：顧客インサイト分析 MCP", "예: 고객 인사이트 분석 MCP", "z.B. Kundenanalyse-MCP"],
  "简述服务能力、适用场景与安全边界...": ["Describe capabilities, use cases, and security boundaries...", "Опишите возможности, сценарии и границы безопасности...", "機能・利用シーン・セキュリティ境界を入力...", "서비스 기능, 활용 시나리오 및 보안 경계 입력...", "Fähigkeiten, Einsatzszenarien & Sicherheitsgrenzen beschreiben..."],
  "如：00604": ["e.g., 00604", "Напр.: 00604", "例：00604", "예: 00604", "z.B. 00604"],
  "如：AI 基础设施研发部": ["e.g., AI Infrastructure Dept", "Напр.: Отдел AI-инфраструктуры", "例：AI 基盤開発部", "예: AI 인프라 개발부", "z.B. KI-Infrastrukturabteilung"],
  "如：刘洋": ["e.g., Liu Yang", "Напр.: Лю Ян", "例：劉洋", "예: 류양", "z.B. Liu Yang"],
  "如：liuyang": ["e.g., liuyang", "Напр.: liuyang", "例：liuyang", "예: liuyang", "z.B. liuyang"],
  "如：省分运营专员": ["e.g., Regional Ops Specialist", "Напр.: Региональный оператор", "例：地域運用担当", "예: 지역 운영 담당자", "z.B. Betriebs-Spezialist"],
  "搜索 MCP 服务名称...": ["Search MCP service name...", "Поиск MCP-сервиса...", "MCP サービス名を検索...", "MCP 서비스명 검색...", "MCP-Dienst suchen..."],
  "🔍 搜索事项名称...": ["🔍 Search request title...", "🔍 Поиск по названию...", "🔍 案件名を検索...", "🔍 항목명 검색...", "🔍 Vorgang suchen..."],
  "🔍 搜索标题、流程、申请人": ["🔍 Search title, workflow, applicant", "🔍 Поиск по заголовку, процессу, автору", "🔍 件名・フロー・申請者を検索", "🔍 제목, 프로세스, 신청자 검색", "🔍 Titel, Workflow, Antragsteller suchen"],
  "填写审批意见（选填，支持加粗/列表/标红）...": ["Approval comment (optional, rich text supported)...", "Комментарий к согласованию (необязательно)...", "承認コメントを入力（任意・リッチテキスト対応）...", "결재 의견 입력 (선택, 서식 지원)...", "Freigabekommentar (optional, Rich-Text)..."],
  "填写修改说明后重新提交（选填）...": ["Add revision notes before resubmitting (optional)...", "Комментарий к доработке (необязательно)...", "修正内容を入力して再提出（任意）...", "수정 설명 입력 후 재제출 (선택)...", "Änderungshinweis vor erneutem Senden (optional)..."],
  "如：MAU9361936": ["e.g., MAU9361936", "Напр.: MAU9361936", "例：MAU9361936", "예: MAU9361936", "z.B. MAU9361936"],
  "如：MCP 正式授权": ["e.g., MCP Formal Grant", "Напр.: Официальный доступ MCP", "例：MCP 正式認可", "예: MCP 정식 권한", "z.B. MCP-Vollzugriff"],
  "如：张伟": ["e.g., Zhang Wei", "Напр.: Чжан Вэй", "例：張偉", "예: 장웨이", "z.B. Zhang Wei"],
  "如：信息技术中心": ["e.g., IT Center", "Напр.: ИТ-центр", "例：情報技術センター", "예: 정보기술센터", "z.B. IT-Zentrum"],
  "如：出差期间审批代理": ["e.g., Out-of-office approval proxy", "Напр.: Замещение в командировке", "例：出張中の承認代理", "예: 출장 중 결재 위임", "z.B. Urlaubsvertretung"],
  "请输入委托说明...": ["Enter delegation notes...", "Введите описание делегирования...", "委任の説明を入力...", "위임 설명을 입력하세요...", "Vertretungshinweis eingeben..."],
  "如：请协助核验该能力的接口安全规范...": ["e.g., Please help verify API security compliance...", "Напр.: Прошу проверить безопасность API...", "例：このAPIのセキュリティ準拠を確認してください...", "예: 해당 API의 보안 규격 검증을 부탁드립니다...", "z.B. Bitte API-Sicherheit prüfen..."],
  "搜索流程名称 / Key...": ["Search workflow name / Key...", "Поиск процесса / Key...", "フロー名 / Key を検索...", "워크플로 이름 / Key 검색...", "Workflow-Name / Key suchen..."],
  "如：营销插件快速审批流": ["e.g., Fast-Track Plugin Approval", "Напр.: Быстрое согласование плагина", "例：高速プラグイン承認フロー", "예: 플러그인 빠른 승인 흐름", "z.B. Schnellfreigabe-Workflow"],

  // === Select Options ===
  "全局 (~/.agents/skills)": ["Global (~/.agents/skills)", "Глобально (~/.agents/skills)", "グローバル (~/.agents/skills)", "전역 (~/.agents/skills)", "Global (~/.agents/skills)"],
  "当前项目 (.cursor/skills)": ["Project (.cursor/skills)", "Проект (.cursor/skills)", "プロジェクト (.cursor/skills)", "현재 프로젝트 (.cursor/skills)", "Projekt (.cursor/skills)"],
  "全部状态": ["All Statuses", "Все статусы", "全ステータス", "전체 상태", "Alle Status"],
  "全部类型": ["All Types", "Все типы", "全タイプ", "전체 유형", "Alle Typen"],
  "仅看已读": ["Read Only", "Только прочитанные", "既読のみ", "읽음만 보기", "Nur gelesene"],
  "仅看未读": ["Unread Only", "Только непрочитанные", "未読のみ", "안 읽음만 보기", "Nur ungelesene"],
  "默认分组": ["Default Group", "По умолчанию", "デフォルト分類", "기본 그룹", "Standardgruppe"],
  "按流程分组": ["Group by Workflow", "По процессу", "フロー別", "프로세스별 그룹", "Nach Workflow"],
  "按创建人分组": ["Group by Applicant", "По автору", "申請者別", "신청자별 그룹", "Nach Antragsteller"],
  "按申请人部门分组": ["Group by Department", "По отделу", "部門別", "부서별 그룹", "Nach Abteilung"],
  "已同意": ["Approved", "Одобрено", "承認済", "승인됨", "Genehmigt"],
  "已驳回": ["Rejected", "Отклонено", "却下済", "반려됨", "Abgelehnt"],
  "已撤回": ["Withdrawn", "Отозвано", "取下済", "회수됨", "Zurückgezogen"],
  "已转办": ["Transferred", "Передано", "転送済", "전달됨", "Weitergeleitet"],
  "内网": ["Intranet", "Интранет", "社内網", "사내망", "Intranet"],
  "IP承载网": ["IP Bearer Network", "IP-магистраль", "IP バックボーン網", "IP 백본망", "IP-Trägernetz"],
  "线上工单审批（流转至 C04 工作台）": ["Online Workflow Approval (C04)", "Онлайн-согласование (C04)", "オンライン承認（C04へ連携）", "온라인 결재 승인 (C04)", "Online-Freigabe (C04)"],
  "密钥管理员短信验证码快速核验（即时生效）": ["Key Admin SMS Fast-Track (Instant)", "SMS-подтверждение (мгновенно)", "鍵管理者 SMS 即時認証", "키 관리자 SMS 빠른 인증 (즉시)", "SMS-Schnellprüfung (sofort)"],
  "平台全局 (ALL)": ["Platform Global (ALL)", "Глобально (ALL)", "プラットフォーム全体 (ALL)", "플랫폼 전역 (ALL)", "Plattformweit (ALL)"],
  "本服务机构 (SERVICE_ORG)": ["Service Org (SERVICE_ORG)", "Организация (SERVICE_ORG)", "所属機関 (SERVICE_ORG)", "소속 기관 (SERVICE_ORG)", "Organisation (SERVICE_ORG)"],
  "不指定交接人（测试主密钥管理员拦截）": ["No Handover (Test Key-Admin Block)", "Без преемника (Тест блокировки)", "引継者なし（鍵管理者ブロック検証）", "인계자 미지정 (키 관리자 차단 테스트)", "Kein Nachfolger (Sperrtest)"],
  "+ 新建账户": ["+ New Account", "+ Новый аккаунт", "+ アカウント作成", "+ 계정 생성", "+ Neues Konto"],
  "关联组织": ["Link Org", "Привязать орг.", "組織を関連付け", "조직 연결", "Org verknüpfen"],
  "变更组织": ["Change Org", "Сменить орг.", "組織変更", "조직 변경", "Org ändern"],
  "移出": ["Remove", "Исключить", "除外", "제외", "Entfernen"],
  "DB 实时聚合": ["Live DB Count", "Реальные данные БД", "DB リアルタイム集計", "DB 실시간 집계", "Live-DB-Zählung"],
  "未关联组织": ["Unassigned Org", "Без организации", "未割当組織", "미연결 조직", "Keine Org"],
  "确认新建并关联组织": ["Create & Link Org", "Создать и привязать", "作成して組織に関連付け", "생성 및 조직 연결", "Erstellen & verknüpfen"],
  "确认关联组织": ["Confirm Org Link", "Подтвердить привязку", "組織関連付けを確定", "조직 연결 확인", "Verknüpfung bestätigen"],
  "新建账户 / 4A 开户": ["New Account / 4A Provisioning", "Новый аккаунт / 4A", "アカウント新規作成 / 4A", "계정 생성 / 4A 개설", "Neues Konto / 4A"],
  "账户与 4A 账号关联 / 变更组织": ["Link / Change Account & 4A Org", "Привязка / смена орг. 4A", "アカウント・4A組織関連付け", "계정 및 4A 조직 연결/변경", "Konto- & 4A-Org zuordnen"],
  "搜索姓名 / 工号 / 4A 主从账号...": ["Search name / emp no / 4A account...", "Поиск по имени / таб. № / 4A...", "氏名・社員番号・4Aで検索...", "이름 / 사번 / 4A 계정 검색...", "Name / Personalnr. / 4A suchen..."],
  "↓ 导出脱敏 CSV": ["↓ Export Masked CSV", "↓ Экспорт CSV", "↓ マスク済 CSV 出力", "↓ 마스킹 CSV 내보내기", "↓ CSV exportieren"],
  "↓ 导出 JSON": ["↓ Export JSON", "↓ Экспорт JSON", "↓ JSON 出力", "↓ JSON 내보내기", "↓ JSON exportieren"],
  "只读防篡改 · 自动脱敏": ["Read-Only Immutable · Masked", "Только чтение · Маскирование", "改ざん防止・自動マスク", "읽기 전용 위변조 방지 · 마스킹", "Schreibgeschützt · Maskiert"],
  "MCP 调用日志 (实时)": ["MCP Call Logs (Live)", "Логи вызовов MCP", "MCP 呼出ログ (リアルタイム)", "MCP 호출 로그 (실시간)", "MCP-Aufruflogs (Live)"],
  "管理操作日志 (全模块留痕)": ["Admin Operation Logs", "Логи операций", "管理操作ログ (全モジュール)", "관리 작업 로그", "Admin-Betriebslogs"],
  "登录、安全拦截与系统异常": ["Auth, Security & Errors", "Вход, защита и ошибки", "認証・セキュリティ・異常", "로그인·보안 차단 및 오류", "Auth, Sicherheit & Fehler"],
  "查看 Diff →": ["View Diff →", "Смотреть Diff →", "Diff を見る →", "Diff 보기 →", "Diff ansehen →"],
  "全部模块": ["All Modules", "Все модули", "全モジュール", "전체 모듈", "Alle Module"],
  "全部风险等级": ["All Risk Levels", "Все уровни риска", "全リスクレベル", "전체 위험 등급", "Alle Risikostufen"],
  "高风险": ["High Risk", "Высокий риск", "高リスク", "고위험", "Hohes Risiko"],
  "中风险": ["Medium Risk", "Средний риск", "中リスク", "중위험", "Mittleres Risiko"],
  "低风险": ["Low Risk", "Низкий риск", "低リスク", "저위험", "Geringes Risiko"],
  "托管 MCP": ["Hosted MCPs", "Размещённые MCP", "ホスト中 MCP", "호스팅 MCP", "Gehostete MCPs"],
  "已订购 MCP": ["Subscribed MCPs", "Подписки MCP", "購読中 MCP", "구독 MCP", "Abonnierte MCPs"],
  "关联详情": ["Associations", "Связи", "関連詳細", "연결 상세", "Zuordnungen"],
  "全部应用": ["All Apps", "Все приложения", "全アプリ", "전체 앱", "Alle Apps"],
  "⚙ 分类管理": ["⚙ Categories", "⚙ Категории", "⚙ カテゴリ管理", "⚙ 분류 관리", "⚙ Kategorien"],
  "调整分类/应用": ["Edit Cat/App", "Категория / Прил.", "分類・アプリ変更", "분류/앱 변경", "Kat./App ändern"],
  "+ 新增分类": ["+ Add Category", "+ Категория", "+ カテゴリ追加", "+ 분류 추가", "+ Kategorie"],
  "测试命中": ["Simulate Match", "Проверить маршрут", "ルート検証", "라우팅 테스트", "Route testen"],
  "设计画布": ["Design Canvas", "Редактор BPMN", "フロー編集", "캔버스 편집", "Canvas öffnen"],
  "启用": ["Enable", "Включить", "有効化", "활성화", "Aktivieren"],
  "停用": ["Disable", "Отключить", "無効化", "비활성화", "Deaktivieren"],
  "+ 新建例外 / 审批流程": ["+ New Exception / Workflow", "+ Новый процесс", "+ 例外・フロー作成", "+ 예외/워크플로 추가", "+ Neuer Workflow"],
  "两层极简路由 · 分类红线 > 机构特例 > 全局默认": ["2-Layer Routing · Category > Org > Global", "2-уровневая маршрутизация", "2層シンプルルーティング", "2계층 단순 라우팅", "2-Stufen-Routing"],
  "+ 新增出网白名单规则": ["+ Add Egress Whitelist Rule", "+ Добавить правило белого списка", "+ 許可ルールを追加", "+ 아웃바운드 허용 규칙 추가", "+ Egress-Regel hinzufügen"],
  "⟳ 从 C05 域名/策略一键同步白名单": ["⟳ Sync from C05 Domains/Policies", "⟳ Синхр. из доменов/политик C05", "⟳ C05ドメイン・ポリシーから同期", "⟳ C05 도메인/정책에서 동기화", "⟳ Aus C05-Domains/Regeln syncen"],
  "⚡ 执行实时预检": ["⚡ Run Pre-check", "⚡ Проверить URL", "⚡ 事前チェック実行", "⚡ 실시간 사전 검사", "⚡ URL vorprüfen"],
  "前往 C05 配置出网白名单 →": ["Configure Egress Whitelist in C05 →", "Настроить белый список в C05 →", "C05で出力ホワイトリスト設定 →", "C05에서 허용 목록 설정 →", "Egress-Whitelist in C05 öffnen →"],
  "前往 C05 申请白名单 →": ["Request Whitelist in C05 →", "Запросить в C05 →", "C05でホワイトリスト申請 →", "C05에서 허용 목록 신청 →", "Whitelist in C05 beantragen →"],
  "查看 C06 安全拦截日志 →": ["View C06 Security Block Logs →", "Логи блокировок в C06 →", "C06セキュリティログを見る →", "C06 보안 차단 로그 보기 →", "C06-Sicherheitslogs ansehen →"],
  "🛡 预检": ["🛡 Check", "🛡 Проверка", "🛡 事前検査", "🛡 사전검사", "🛡 Prüfen"],
  "保存规则": ["Save Rule", "Сохранить правило", "ルールを保存", "규칙 저장", "Regel speichern"],
  // v4.1 Network & Egress Security
  "允许平台调用的外部系统": ["Allowed External Systems", "Разрешённые внешние системы", "許可済み外部システム", "허용된 외부 시스템", "Erlaubte externe Systeme"],
  "平台域名与证书": ["Domains & HTTPS Certs", "Домены и сертификаты", "ドメイン・証明書", "도메인 및 인증서", "Domains & Zertifikate"],
  "网络开通申请单": ["Network Access Requests", "Заявки на сетевой доступ", "ネットワーク開通申請", "네트워크 개통 신청", "Netzwerk-Anträge"],
  "外部调用控制": ["Outbound Call Control", "Контроль исходящих вызовов", "外部呼出制御", "외부 호출 제어", "Egress-Kontrolle"],
  "允许调用范围": ["Allowed Scope", "Разрешённая область", "許可範囲", "허용 호출 범위", "Erlaubter Bereich"],
  "默认安全（推荐）": ["Default Safe (Recommended)", "Безопасный по умолчанию", "デフォルト安全（推奨）", "기본 안전 (권장)", "Standard-Sicher (Empfohlen)"],
  "仅限名单内地址（高安全）": ["Allowlist Only (High Security)", "Только белый список", "許可リスト限定（高セキュリティ）", "허용 목록 전용 (고보안)", "Nur Allowlist (Hochsicherheit)"],
  "直接拦截（推荐）": ["Block Immediately (Recommended)", "Блокировать сразу", "即時遮断（推奨）", "즉시 차단 (권장)", "Sofort blockieren (Empfohlen)"],
  "先记录提醒，不阻断业务（灰度试跑）": ["Log Only / Dry-Run", "Только журнал (Dry-Run)", "記録のみ（ドライラン）", "기록만 남김 (모의 실행)", "Nur protokollieren (Dry-Run)"],
  "测试外部网址能否调用": ["Test Outbound URL", "Проверить внешний URL", "外部 URL 接続テスト", "외부 URL 호출 테스트", "Externe URL testen"],
  "平台默认安全底线": ["Platform SSRF Baselines", "Базовая защита SSRF", "プラットフォーム安全基準", "플랫폼 기본 보안 기준선", "Plattform-SSRF-Baselines"],
  "发现待放行数据源": ["Discover Unlisted Sources", "Найти неразрешённые источники", "未許可データソース検出", "미허용 데이터소스 찾기", "Nicht gelistete Quellen"],
  "+ 添加外部地址": ["+ Add External Address", "+ Добавить адрес", "+ 外部アドレス追加", "+ 외부 주소 추가", "+ Externe Adresse"],
  "+ 添加平台域名": ["+ Add Platform Domain", "+ Добавить домен", "+ ドメイン追加", "+ 플랫폼 도메인 추가", "+ Domain hinzufügen"],
  "+ 提交网络开通申请": ["+ Submit Network Request", "+ Подать сетевую заявку", "+ ネットワーク開通申請", "+ 네트워크 개통 신청", "+ Netzwerkantrag"],
  "拦截日志": ["Block Logs", "Журнал блокировок", "遮断ログ", "차단 로그", "Block-Logs"],
  // v4.1 Roles, Permissions, SoD & Org-Tree Picker
  "角色与权限": ["Roles & Permissions", "Роли и права", "ロールと権限", "역할 및 권한", "Rollen & Berechtigungen"],
  "角色列表": ["Roles", "Список ролей", "ロール一覧", "역할 목록", "Rollenliste"],
  "+ 新建角色": ["+ New Role", "+ Новая роль", "+ ロール作成", "+ 역할 생성", "+ Neue Rolle"],
  "+ 新建互斥规则": ["+ New Conflict Rule", "+ Новое правило SoD", "+ 競合ルール作成", "+ 충돌 규칙 생성", "+ Neue SoD-Regel"],
  "基本信息与数据范围": ["Basic Info & Data Scope", "Основные данные и область", "基本情報・データ範囲", "기본 정보 및 데이터 범위", "Basisdaten & Datenbereich"],
  "功能权限": ["Permissions", "Права доступа", "機能権限", "기능 권한", "Berechtigungen"],
  "角色成员": ["Role Members", "Участники роли", "ロールメンバー", "역할 멤버", "Rollenmitglieder"],
  "全平台范围": ["Platform-Wide", "Вся платформа", "プラットフォーム全体", "전체 플랫폼 범위", "Plattformweit"],
  "仅本机构及下级": ["Own Org & Sub-Orgs", "Своя орг. и дочерние", "自組織および配下のみ", "소속 기관 및 하위만", "Eigene Org & Unterorgs"],
  "系统内置": ["Built-in", "Встроенная", "システム標準", "시스템 기본", "Systemstandard"],
  "自定义": ["Custom", "Пользовательская", "カスタム", "사용자 정의", "Benutzerdefiniert"],
  "只读锁定": ["Read-Only Locked", "Только чтение", "読取専用ロック", "읽기 전용 잠금", "Schreibgeschützt"],
  "配置权限": ["Configure", "Настроить права", "権限設定", "권한 설정", "Konfigurieren"],
  "管理成员": ["Members", "Участники", "メンバー管理", "멤버 관리", "Mitglieder"],
  "复制": ["Clone", "Копировать", "複製", "복제", "Duplizieren"],
  "强制拦截": ["Enforce Block", "Блокировка", "強制遮断", "강제 차단", "Blockieren"],
  "仅警告记录": ["Warn & Audit", "Предупреждение", "警告のみ記録", "경고 기록", "Warnen & Prüfen"],
  "从组织架构选择成员": ["Select Members from Org Tree", "Выбор из оргструктуры", "組織ツリーからメンバー選択", "조직도에서 멤버 선택", "Mitglieder aus Org-Baum"],
  "全部展开": ["Expand All", "Развернуть всё", "すべて展開", "모두 펼치기", "Alle aufklappen"],
  "全部收起": ["Collapse All", "Свернуть всё", "すべて折りたたむ", "모두 접기", "Alle zuklappen"],
  "清空": ["Clear", "Очистить", "クリア", "비우기", "Leeren"],
  "清空已选": ["Clear Selected", "Очистить выбор", "選択をクリア", "선택 비우기", "Auswahl leeren"],
  "确认添加": ["Confirm Add", "Подтвердить", "追加を確定", "추가 확인", "Hinzufügen"],
  "全选本部门": ["Select Dept", "Выбрать отдел", "部門全選択", "부서 전체 선택", "Abteilung wählen"],
  "取消全选": ["Deselect", "Снять выбор", "選択解除", "선택 해제", "Abwählen"],
  "已在角色中": ["Already Member", "Уже в роли", "参加済", "이미 포함됨", "Bereits Mitglied"],
  "互斥拦截": ["SoD Blocked", "Заблокировано SoD", "競合ブロック", "충돌 차단", "SoD gesperrt"],
  "告警提示": ["Warning", "Предупреждение", "警告あり", "경고 알림", "Warnung"],
  "搜索部门、成员姓名或工号...": ["Search dept, name, or emp no...", "Поиск отдела, имени или таб. №...", "部門・氏名・社員番号で検索...", "부서·이름·사번 검색...", "Abteilung, Name oder Nr. suchen..."],
  // v4.1 Global Table Enhancer (Pinning & Resizing)
  "📌 固定到左侧": ["📌 Pin Left", "📌 Закрепить слева", "📌 左側に固定", "📌 왼쪽 고정", "📌 Links fixieren"],
  "📌 固定到右侧": ["📌 Pin Right", "📌 Закрепить справа", "📌 右側に固定", "📌 오른쪽 고정", "📌 Rechts fixieren"],
  "✕ 取消固定（跟随滚动）": ["✕ Unpin Column", "✕ Открепить столбец", "✕ 固定解除", "✕ 고정 해제", "✕ Fixierung aufheben"],
  "↔ 重置本列宽度": ["↔ Reset Width", "↔ Сбросить ширину", "↔ 列幅をリセット", "↔ 열 너비 초기화", "↔ Breite zurücksetzen"],
  "↺ 恢复默认": ["↺ Reset Defaults", "↺ Сбросить всё", "↺ 初期設定に戻す", "↺ 기본값 복원", "↺ Zurücksetzen"],
  "恢复默认": ["Reset", "Сбросить", "初期値に戻す", "기본값 복원", "Zurücksetzen"],
  "固定在左侧": ["Pinned Left", "Закреплено слева", "左固定", "왼쪽 고정", "Links fixiert"],
  "中间横向滚动列": ["Scrollable Columns", "Прокручиваемые столбцы", "スクロール列", "스크롤 열", "Scrollbare Spalten"],
  "固定在右侧": ["Pinned Right", "Закреплено справа", "右固定", "오른쪽 고정", "Rechts fixiert"],
  "左固定": ["Left", "Слева", "左", "왼쪽", "Links"],
  "不固定": ["None", "Нет", "解除", "해제", "Frei"],
  "右固定": ["Right", "Справа", "右", "오른쪽", "Rechts"],
  // v4.1 API Wrapper & Multi-Version Workbench
  "存量 API 零代码封装引擎": ["Zero-Code API-to-MCP Engine", "No-Code API-в-MCP", "既存 API ノーコード MCP 化", "기존 API 노코드 MCP 래핑", "No-Code API-zu-MCP-Engine"],
  "三方 API 数据源管理": ["API Data Sources", "Источники API", "外部 API データソース", "외부 API 데이터소스", "API-Datenquellen"],
  "+ 新建 API 封装": ["+ New API Wrapper", "+ Новая обёртка API", "+ API 変換を作成", "+ API 래핑 생성", "+ Neuer API-Wrapper"],
  "版本管理 →": ["Versions →", "Версии →", "版管理 →", "버전 관리 →", "Versionen →"],
  "多版本管理工作台": ["Multi-Version Workbench", "Управление версиями", "マルチバージョン管理", "멀티버전 워크벤치", "Multi-Version-Workbench"],
  "新建在研版本": ["New Draft Version", "Новая черновая версия", "ドラフト版を作成", "새 초안 버전", "Neue Entwurfsversion"],
  "回切至该版本": ["Rollback Here", "Откатить к версии", "この版へロールバック", "이 버전으로 롤백", "Auf Version zurückrollen"],
  "离职": ["Resign", "Уволить", "退職", "퇴직 처리", "Austritt"],
  "激活": ["Activate", "Активировать", "有効化", "활성화", "Aktivieren"],
  // v4.2 Login & Security + Dynamic Login Page
  "登录与安全": ["Login & Security", "Вход и безопасность", "ログインとセキュリティ", "로그인 및 보안", "Anmeldung & Sicherheit"],
  "登录方式与单点登录": ["Login Methods & SSO", "Способы входа и SSO", "ログイン方式・SSO", "로그인 방식 및 SSO", "Anmeldung & SSO"],
  "安全与令牌策略": ["Security & Token Policies", "Политики безопасности", "セキュリティ・トークン方針", "보안 및 토큰 정책", "Sicherheitsrichtlinien"],
  "在线会话管理": ["Active Sessions", "Активные сессии", "アクティブセッション", "활성 세션 관리", "Aktive Sitzungen"],
  "+ 添加单点登录": ["+ Add SSO", "+ Добавить SSO", "+ SSO を追加", "+ SSO 추가", "+ SSO hinzufügen"],
  "保存策略更改": ["Save Policy Changes", "Сохранить политики", "ポリシーを保存", "정책 변경 저장", "Richtlinien speichern"],
  "基础登录方式与准入控制": ["Login Methods & Access Control", "Способы входа и доступ", "基本ログイン方式と制御", "기본 로그인 방식 및 접근 제어", "Anmeldemethoden & Zugriff"],
  "账号密码登录": ["Password Login", "Логин и пароль", "パスワードログイン", "비밀번호 로그인", "Passwort-Anmeldung"],
  "手机短信验证码": ["SMS Verification", "SMS-код", "SMS 認証コード", "SMS 인증 코드", "SMS-Code"],
  "手机短信验证码登录": ["SMS Verification Login", "Вход по SMS", "SMS 認証ログイン", "SMS 인증 로그인", "SMS-Anmeldung"],
  "账号登录与会话安全": ["Account Login & Session Security", "Вход и безопасность сессий", "アカウント・セッション安全", "계정 로그인 및 세션 보안", "Login- & Sitzungssicherheit"],
  "MCP 网关调用与密钥安全": ["MCP Gateway & Key Security", "Шлюз MCP и ключи", "MCP ゲートウェイ・鍵管理", "MCP 게이트웨이 및 키 보안", "MCP-Gateway & Schlüssel"],
  "● 当前会话": ["● Current Session", "● Текущая сессия", "● 現在のセッション", "● 현재 세션", "● Aktuelle Sitzung"],
  "● 活跃中": ["● Active", "● Активна", "● アクティブ", "● 활성", "● Aktiv"],
  "受保护": ["Protected", "Защищено", "保護対象", "보호됨", "Geschützt"],
  "强制下线": ["Revoke", "Завершить", "強制ログアウト", "강제 로그아웃", "Widerrufen"],
  "强制下线此会话": ["Revoke Session", "Завершить сессию", "このセッションを終了", "이 세션 강제 종료", "Sitzung widerrufen"],
  "使用企业单点登录": ["Sign in with Enterprise SSO", "Единый вход (SSO)", "企業 SSO でログイン", "기업 SSO로 로그인", "Mit Enterprise-SSO anmelden"],
  "超级管理员应急登录通道": ["Super Admin Emergency Access", "Экстренный вход админа", "特権管理者緊急ログイン", "최고 관리자 비상 로그인", "Admin-Notfallzugang"],

  // === Target Clients (C10) & Skill Market Linkage ===
  "接入客户端管理": ["Target Client Management", "Управление клиентами", "連携クライアント管理", "대상 클라이언트 관리", "Ziel-Client-Verwaltung"],
  "前往 Skill 广场预览 ↗": ["Preview in Skill Hub ↗", "Открыть Skill Hub ↗", "Skill 広場で確認 ↗", "Skill 마켓에서 미리보기 ↗", "Im Skill-Hub ansehen ↗"],
  "+ 新增自定义客户端": ["+ Add Custom Client", "+ Добавить клиент", "+ カスタムクライアント追加", "+ 사용자 클라이언트 추가", "+ Client hinzufügen"],
  "新增自定义接入客户端": ["Add Custom Target Client", "Новый целевой клиент", "カスタム連携クライアント追加", "사용자 대상 클라이언트 추가", "Neuen Ziel-Client hinzufügen"],
  "⚙ 管理客户端 →": ["⚙ Manage Clients →", "⚙ Клиенты →", "⚙ クライアント管理 →", "⚙ 클라이언트 관리 →", "⚙ Clients verwalten →"],
  "💻 客户端管理": ["💻 Target Clients", "💻 Клиенты", "💻 クライアント管理", "💻 클라이언트 관리", "💻 Ziel-Clients"],
  "目标客户端": ["Target Client", "Целевой клиент", "対象クライアント", "대상 클라이언트", "Ziel-Client"],
  "安装作用域": ["Install Scope", "Область установки", "インストール範囲", "설치 범위", "Installationsbereich"],
  "客户端名称与标识": ["Client Name & Code", "Имя и код клиента", "クライアント名・ID", "클라이언트명 및 식별자", "Client-Name & Kennung"],
  "类型": ["Type", "Тип", "種別", "유형", "Typ"],
  "适用能力": ["Capabilities", "Возможности", "対応機能", "지원 기능", "Fähigkeiten"],
  "全局 / 项目级安装路径": ["Global / Project Paths", "Глобальный / проектный путь", "グローバル / プロジェクトパス", "전역 / 프로젝트 경로", "Globale / Projekt-Pfade"],
  "排序权重": ["Sort Order", "Порядок", "並び順", "정렬 순서", "Sortierung"],
  "保存并实时生效": ["Save & Apply Live", "Сохранить и применить", "保存して即時反映", "저장 후 즉시 적용", "Speichern & sofort anwenden"],
  "清空恢复默认模板": ["Reset to Default Template", "Сбросить шаблон", "標準テンプレートに戻す", "기본 템플릿으로 초기화", "Standardvorlage wiederherstellen"],
  "桌面智能体": ["Desktop Agent", "Настольный агент", "デスクトップ Agent", "데스크톱 에이전트", "Desktop-Agent"],
  "CLI 工具": ["CLI Tool", "CLI-инструмент", "CLI ツール", "CLI 도구", "CLI-Tool"],
  "智能体平台": ["Agent Platform", "Платформа агентов", "Agent プラットフォーム", "에이전트 플랫폼", "Agent-Plattform"],
  "内置": ["Built-in", "Встроенный", "標準", "기본 내장", "Integriert"],
  "自定义": ["Custom", "Свой", "カスタム", "사용자 정의", "Benutzerdef."],
  "推荐": ["Recommended", "Рекомендуемый", "推奨", "추천", "Empfohlen"],
  "Skill 安装": ["Skill Install", "Установка Skill", "Skill 導入", "Skill 설치", "Skill-Install."],
  "MCP 接入": ["MCP Connect", "Подключение MCP", "MCP 連携", "MCP 연동", "MCP-Anbindung"],
  "搜索客户端名称、标识或目录...": ["Search client name, code, or path...", "Поиск по имени, коду или пути...", "クライアント名・ID・パスを検索...", "클라이언트명, 식별자 또는 경로 검색...", "Name, Kennung oder Pfad suchen..."],

  // === CLI Management Platform (L01 / C11 / Updates) ===
  "CLI 工具管理": ["CLI Tool Management", "Управление CLI", "CLI ツール管理", "CLI 도구 관리", "CLI-Tool-Verwaltung"],
  "检索 CLI": ["Search CLIs", "Поиск CLI", "CLI を検索", "CLI 검색", "CLI suchen"],
  "+ 新建 CLI": ["+ New CLI", "+ Создать CLI", "+ 新規 CLI", "+ 새 CLI 만들기", "+ Neue CLI"],
  "新建 CLI": ["New CLI", "Создать CLI", "新規 CLI", "새 CLI", "Neue CLI"],
  "云端沙箱镜像 (免本地安装)": ["Cloud Sandbox Image (No Local Install)", "Образ облачной песочницы", "クラウドサンドボックスイメージ", "클라우드 샌드박스 이미지", "Cloud-Sandbox-Image"],
  "云端沙箱镜像": ["Cloud Sandbox Image", "Образ облачной песочницы", "クラウドサンドボックス", "클라우드 샌드박스", "Cloud-Sandbox"],
  "前往 CLI 广场 ↗": ["Open CLI Hub ↗", "Открыть CLI Hub ↗", "CLI 広場へ ↗", "CLI 마켓 열기 ↗", "CLI-Hub öffnen ↗"],
  "⚙ ih 启动器分发配置": ["⚙ ih Launcher Config", "⚙ Настройка ih", "⚙ ih ランチャー設定", "⚙ ih 런처 배포 설정", "⚙ ih-Launcher-Config"],
  "护栏与协同": ["Guardrails & Sync", "Политики и связи", "ガードレール・連携", "가드레일 및 연계", "Guardrails & Sync"],
  "凭据托管": ["Credentials", "Секреты", "認証情報管理", "자격증명 관리", "Zugangsdaten"],
  "版本与更新 →": ["Versions & Updates →", "Версии и обн. →", "バージョン・更新 →", "버전 및 업데이트 →", "Versionen & Updates →"],
  "← 返回 CLI 广场": ["← Back to CLI Hub", "← Назад в CLI Hub", "← CLI 広場へ戻る", "← CLI 마켓으로", "← Zurück zum CLI-Hub"],
  "保存为草稿": ["Save as Draft", "Сохранить черновик", "下書き保存", "초안 저장", "Als Entwurf speichern"],
  "提交 BPMN 2.0 审批发布": ["Submit for BPMN 2.0 Approval", "Отправить на BPMN 2.0", "BPMN 2.0 承認へ提出", "BPMN 2.0 결재 제출", "Zur BPMN-2.0-Freigabe"],
  "⚡ 从 --help 自动解析": ["⚡ Parse --help Output", "⚡ Разобрать --help", "⚡ --help 自動解析", "⚡ --help 자동 파싱", "⚡ --help parsen"],
  "保存子命令护栏策略": ["Save Guardrail Policies", "Сохранить политики", "ガードレールを保存", "가드레일 정책 저장", "Guardrails speichern"],
  "✨ 一键生成并同步配套 Skill →": ["✨ Generate & Sync Skill →", "✨ Создать Skill →", "✨ 連携 Skill を生成 →", "✨ 연계 Skill 생성 →", "✨ Skill generieren →"],
  "⚡ 一键封装为 MCP 服务 →": ["⚡ Wrap as MCP Service →", "⚡ Обернуть в MCP →", "⚡ MCP へラップ →", "⚡ MCP 서비스 래핑 →", "⚡ Als MCP verpacken →"],
  "保存并 AES-256 加密托管": ["Save with AES-256 Vault", "Сохранить (AES-256)", "AES-256 暗号化保存", "AES-256 암호화 저장", "Mit AES-256 speichern"],
  "复制更新命令": ["Copy Upgrade Cmd", "Копировать команду", "更新コマンドをコピー", "업데이트 명령 복사", "Update-Befehl kopieren"],
  "标记已更新": ["Mark Updated", "Отметить обновл.", "更新済みにする", "업데이트 완료 표시", "Als aktuell markieren"],
  "立即检测更新响应": ["Check Update Now", "Проверить обн.", "更新応答を確認", "업데이트 응답 확인", "Update jetzt prüfen"],
  "CLI 执行与更新审计": ["CLI Exec & Update Audits", "Аудит CLI и обн.", "CLI 実行・更新監査", "CLI 실행 및 업데이트 감사", "CLI-Ausführungs-Audits"],
  "双模执行 · 零落盘凭据 · BPMN 审批上架": ["Dual-Mode · Zero-Disk Creds · BPMN Approved", "Двойной режим · Zero-Disk · BPMN 2.0", "二層実行 · ゼロディスク認証 · BPMN 承認済", "이중 실행 · 제로 디스크 · BPMN 승인", "Dual-Mode · Zero-Disk · BPMN-Freigabe"],
  "全部 CLI 工具": ["All CLI Tools", "Все CLI", "すべての CLI", "전체 CLI 도구", "Alle CLI-Tools"],
  "业务系统自研 CLI": ["Enterprise Internal CLIs", "Внутренние CLI", "業務システム自社 CLI", "사내 업무용 CLI", "Interne Geschäfts-CLIs"],
  "研发运维与 DevOps": ["DevOps & SRE", "DevOps и SRE", "開発運用・DevOps", "개발운영 및 DevOps", "DevOps & SRE"],
  "云厂商与基础设施": ["Cloud & Infrastructure", "Облако и инфра", "クラウド・インフラ", "클라우드 및 인프라", "Cloud & Infrastruktur"],
  "办公协同与 SaaS": ["Office & SaaS", "Офис и SaaS", "オフィス・SaaS", "오피스 및 SaaS", "Office & SaaS"],
  "已关联配套 Skill": ["With Linked Skill", "Со связанным Skill", "連携 Skill あり", "연계 Skill 보유", "Mit verknüpftem Skill"],
  "已封装为 MCP": ["Wrapped as MCP", "Обёрнутые в MCP", "MCP ラップ済", "MCP 래핑 완료", "Als MCP verpackt"],
  "执行模式：全部": ["Exec Mode: All", "Режим: Все", "実行モード：すべて", "실행 모드: 전체", "Modus: Alle"],
  "双模 (本地+云端)": ["Hybrid (Local + Cloud)", "Гибридный (ih + облако)", "ハイブリッド (ローカル+クラウド)", "하이브리드 (로컬+클라우드)", "Hybrid (Lokal + Cloud)"],
  "双模 (本地 ih + 云端沙箱)": ["Hybrid (Local ih + Cloud Sandbox)", "Гибридный (ih + песочница)", "ハイブリッド (ローカル ih + クラウド)", "하이브리드 (로컬 ih + 클라우드 샌드박스)", "Hybrid (Lokal ih + Cloud-Sandbox)"],
  "仅本地受控 (ih)": ["Local Controlled (ih) Only", "Только локальный (ih)", "ローカル制御 (ih) のみ", "로컬 제어 (ih) 전용", "Nur lokal gesteuert (ih)"],
  "仅云端沙箱托管": ["Cloud Sandbox Only", "Только облачная песочница", "クラウドサンドボックスのみ", "클라우드 샌드박스 전용", "Nur Cloud-Sandbox"],
  "云端沙箱托管": ["Cloud Sandbox", "Облачная песочница", "クラウドサンドボックス", "클라우드 샌드박스", "Cloud-Sandbox"],
  "本地受控 (ih)": ["Local Controlled (ih)", "Локальный (ih)", "ローカル制御 (ih)", "로컬 제어 (ih)", "Lokal gesteuert (ih)"],
  "⚙ 管理 CLI →": ["⚙ Manage CLIs →", "⚙ Упр. CLI →", "⚙ CLI 管理 →", "⚙ CLI 관리 →", "⚙ CLIs verwalten →"],
  "查看与接入 →": ["Inspect & Connect →", "Открыть →", "詳細・導入 →", "상세 및 연동 →", "Details & Setup →"],
  "暂无符合条件的已审批 CLI 工具": ["No BPMN-approved CLI tools match the filter", "Нет одобренных CLI по фильтру", "条件に一致する承認済み CLI はありません", "조건에 맞는 승인된 CLI 도구가 없습니다", "Keine freigegebenen CLI-Tools gefunden"],
  "搜索 CLI 名称、命令名（如 crm-cli / gh / aliyun）或子命令能力...": ["Search CLI name, command (crm-cli / gh / aliyun), or subcommand...", "Поиск по имени CLI, команде или подкоманде...", "CLI 名・コマンド名（crm-cli / gh / aliyun）・サブコマンドを検索...", "CLI 이름, 명령어(crm-cli / gh / aliyun) 또는 하위 명령 검색...", "CLI-Name, Befehl (crm-cli / gh / aliyun) oder Unterbefehl suchen..."],
  "搜索 CLI 名称或命令...": ["Search CLI name or command...", "Поиск CLI по имени или команде...", "CLI 名またはコマンドを検索...", "CLI 이름 또는 명령 검색...", "CLI-Name oder Befehl suchen..."],
  "✓ 已通过 BPMN 2.0 审批": ["✓ BPMN 2.0 Approved", "✓ Одобрено BPMN 2.0", "✓ BPMN 2.0 承認済", "✓ BPMN 2.0 승인됨", "✓ BPMN-2.0-freigegeben"],
  "🧪 去 AI 实验场体验": ["🧪 Try in AI Playground", "🧪 Открыть AI Полигон", "🧪 AI プレイグラウンドで試す", "🧪 AI 플레이그라운드에서 체험", "🧪 Im AI-Playground testen"],
  "双向协同资产：": ["Linked Assets:", "Связанные активы:", "双方向連携アセット：", "양방향 연계 자산:", "Verknüpfte Assets:"],
  "暂未生成配套 Skill": ["No Linked Skill Yet", "Skill не создан", "連携 Skill 未生成", "연계 Skill 미생성", "Kein Skill verknüpft"],
  "暂未封装 MCP": ["Not Wrapped as MCP", "MCP не создан", "MCP 未ラップ", "MCP 미래핑", "Nicht als MCP verpackt"],
  "企业自研": ["Enterprise Internal", "Внутренний", "自社開発", "사내 자체 개발", "Intern entwickelt"],
  "商业厂商": ["Commercial Vendor", "Коммерческий вендор", "商用ベンダー", "상용 벤더", "Kommerzieller Anbieter"],
  "开源生态": ["Open Source", "Open Source", "オープンソース", "오픈소스", "Open Source"],
  "内网二进制托管": ["Internal Binary Vault", "Внутр. хранилище бинарников", "社内バイナリ保管", "사내 바이너리 호스팅", "Internes Binary-Vault"],
  "私服包管理器镜像": ["Private Package Mirror", "Приватное зеркало пакетов", "社内パッケージミラー", "사설 패키지 미러", "Privater Paket-Mirror"],
  "商业/官方校验源": ["Verified Official Source", "Проверенный оф. источник", "商用・公式検証済ソース", "상용/공식 검증 소스", "Verifizierte offizielle Quelle"],
  "二进制托管": ["Binary Vault", "Бинарное хран.", "バイナリ保管", "바이너리 호스팅", "Binary-Vault"],
  "私服镜像源": ["Private Mirror", "Приват. зеркало", "社内ミラー", "사설 미러", "Privater Mirror"],
  "官方校验源": ["Official Verified", "Оф. источник", "公式検証ソース", "공식 검증 소스", "Offiziell verifiziert"],
  "已纳管 CLI 工具": ["Managed CLI Tools", "Управляемые CLI", "登録済み CLI ツール", "등록된 CLI 도구", "Verwaltete CLI-Tools"],
  "支持双模 / 云端沙箱": ["Hybrid / Cloud Sandbox", "Гибрид / Облако", "ハイブリッド / クラウド", "하이브리드 / 클라우드", "Hybrid / Cloud-Sandbox"],
  "已生成配套 Skill / 封装 MCP": ["Linked Skills / Wrapped MCPs", "Skill / MCP обёртки", "連携 Skill / ラップ MCP", "연계 Skill / 래핑 MCP", "Verknüpfte Skills / MCPs"],
  "护栏拦截 / HITL 放行": ["Guardrail Blocks / HITL", "Блокировки / HITL", "ガードレール遮断 / HITL", "가드레일 차단 / HITL", "Blockierungen / HITL"],
  "CLI 名称与命令": ["CLI Name & Command", "Имя и команда CLI", "CLI 名とコマンド", "CLI 이름 및 명령", "CLI-Name & Befehl"],
  "来源类型": ["Source Origin", "Источник", "ソース種別", "출처 유형", "Herkunft"],
  "分发方式": ["Distribution", "Дистрибуция", "配布方式", "배포 방식", "Verteilung"],
  "执行模式": ["Execution Mode", "Режим выполнения", "実行モード", "실행 모드", "Ausführungsmodus"],
  "子命令与护栏": ["Subcommands & Guardrails", "Подкоманды и политики", "サブコマンド・護欄", "하위 명령 및 가드레일", "Unterbefehle & Schutz"],
  "协同资产": ["Linked Assets", "Связанные активы", "連携アセット", "연계 자산", "Verknüpfungen"],
  "版本状态（BPMN 审批）": ["Versions (BPMN Gate)", "Версии (BPMN)", "バージョン状態 (BPMN)", "버전 상태 (BPMN)", "Versionen (BPMN)"],
  "须经 BPMN 2.0 审批后方可使用": ["Requires BPMN 2.0 Approval", "Требуется одобрение BPMN 2.0", "BPMN 2.0 承認必須", "BPMN 2.0 승인 필수", "BPMN-2.0-Freigabe erforderlich"],
  "* CLI 中文名称": ["* CLI Display Name", "* Название CLI", "* CLI 表示名", "* CLI 표시 이름", "* CLI-Anzeigename"],
  "* 命令名（小写字母/数字/连字符）": ["* Command Name (lowercase/digits/hyphen)", "* Команда (строчные/цифры/-)", "* コマンド名（小文字・数字・ハイフン）", "* 명령어명 (소문자/숫자/하이픈)", "* Befehlsname (klein/Ziffern/-)"],
  "* 初始版本号": ["* Initial Version", "* Начальная версия", "* 初期バージョン", "* 초기 버전", "* Anfangsversion"],
  "最低兼容版本（可选）": ["Min Supported Version (Optional)", "Мин. совместимая версия", "最小互換バージョン（任意）", "최소 호환 버전 (선택)", "Min. unterstützte Version"],
  "默认更新策略": ["Default Upgrade Policy", "Политика обновлений", "デフォルト更新ポリシー", "기본 업데이트 정책", "Standard-Update-Richtlinie"],
  "推荐更新": ["Recommended", "Рекомендуется", "推奨更新", "권장 업데이트", "Empfohlen"],
  "常规可选": ["Optional", "Необязательно", "任意更新", "선택 업데이트", "Optional"],
  "安全强制升级": ["Force Security Upgrade", "Принудительное обновление", "セキュリティ強制更新", "보안 강제 업그레이드", "Sicherheits-Zwangsupdate"],
  "能力简介": ["Summary", "Описание", "概要", "기능 요약", "Kurzbeschreibung"],
  "🏢 自研来源信息": ["🏢 Internal Origin Metadata", "🏢 Внутренний источник", "🏢 自社開発ソース情報", "🏢 자체 개발 출처 정보", "🏢 Interne Herkunft"],
  "🏷️ 商业厂商与采购合规信息": ["🏷️ Commercial Vendor & Compliance", "🏷️ Коммерческий вендор", "🏷️ 商用ベンダー・調達情報", "🏷️ 상용 벤더 및 조달 정보", "🏷️ Kommerzieller Anbieter"],
  "🌐 开源项目与许可证合规": ["🌐 Open Source & License Compliance", "🌐 Open Source и лицензия", "🌐 オープンソース・ライセンス", "🌐 오픈소스 및 라이선스", "🌐 Open Source & Lizenz"],
  "📦 内网二进制制品托管（多架构签名发布）": ["📦 Internal Binary Vault (Multi-Arch Signed)", "📦 Хранилище бинарных пакетов", "📦 社内バイナリ保管（マルチアーキ署名）", "📦 사내 바이너리 호스팅 (다중 아키텍처)", "📦 Internes Binary-Vault (Multi-Arch)"],
  "🪞 企业私服包管理器镜像源": ["🪞 Enterprise Private Package Mirror", "🪞 Приватное зеркало пакетов", "🪞 社内パッケージマネージャーミラー", "🪞 사내 사설 패키지 미러", "🪞 Privater Paket-Mirror"],
  "✅ 商业 / 官方校验源配置（供应链防篡改）": ["✅ Verified Official Source (Supply-Chain Guard)", "✅ Официальный проверенный источник", "✅ 商用・公式検証済みソース設定", "✅ 상용/공식 검증 소스 설정", "✅ Verifizierte offizielle Quelle"],
  "☁️ 云端沙箱容器与强隔离配置": ["☁️ Cloud Sandbox Container & Isolation", "☁️ Облачная песочница и изоляция", "☁️ クラウドサンドボックス隔離設定", "☁️ 클라우드 샌드박스 격리 설정", "☁️ Cloud-Sandbox & Isolation"],
  "随「来源类型」动态切换": ["Dynamic by Source Origin", "По типу источника", "ソース種別で動的切替", "출처 유형에 따라 전환", "Nach Herkunft dynamisch"],
  "随「分发方式」联动": ["Synced with Distribution", "По способу доставки", "配布方式と連動", "배포 방식과 연동", "Nach Verteilung dynamisch"],
  "随「仅云端沙箱」联动": ["Synced with Cloud Sandbox", "Связано с песочницей", "クラウドサンドボックス連動", "클라우드 샌드박스 연동", "Mit Cloud-Sandbox gekoppelt"],
  "归属研发机构 / 团队": ["Owner Team / Org", "Команда разработки", "担当チーム・部門", "담당 개발 조직 / 팀", "Entwicklungsteam"],
  "内部代码仓 / CI 流水线（可选）": ["Internal Repo / CI Pipeline (Optional)", "Внутренний репозиторий / CI", "社内リポジトリ / CI（任意）", "사내 코드 저장소 / CI (선택)", "Internes Repo / CI (Optional)"],
  "* 厂商名称": ["* Vendor Name", "* Название вендора", "* ベンダー名", "* 벤더명", "* Anbietername"],
  "* 官方发布页 / 文档 URL": ["* Official Release / Docs URL", "* Официальная документация URL", "* 公式リリース・ドキュメント URL", "* 공식 릴리스 / 문서 URL", "* Offizielle Doku-URL"],
  "采购 / 许可编号（可选）": ["Procurement / License ID (Optional)", "Номер лицензии / закупки", "調達・ライセンス番号（任意）", "구매 / 라이선스 번호 (선택)", "Lizenz-/Bestellnummer"],
  "* 开源仓库地址": ["* Open Source Repo URL", "* URL репозитория OSS", "* OSS リポジトリ URL", "* 오픈소스 저장소 URL", "* Open-Source-Repo-URL"],
  "开源许可证（License）": ["Open Source License", "Лицензия OSS", "オープンソースライセンス", "오픈소스 라이선스", "Open-Source-Lizenz"],
  "✓ 商用合规": ["✓ Commercial Safe", "✓ Совместимо", "✓ 商用利用可", "✓ 상용 준수", "✓ Kommerziell sicher"],
  "⚠ 强传染协议 · 需法务复核": ["⚠ Copyleft · Legal Review", "⚠ Copyleft · Нужна проверка", "⚠ 強コピーレフト・法務確認要", "⚠ 강력 카피레프트 · 법무 검토", "⚠ Copyleft · Rechtsprüfung"],
  "目标系统架构": ["Target OS / Arch", "Платформа / Архит.", "対象 OS・アーキ", "대상 OS / 아키텍처", "Ziel-OS / Architektur"],
  "制品包 URL / 上传制品路径": ["Artifact URL / Uploaded Package", "URL пакета / Загрузка", "アーティファクト URL / アップロード", "아티팩트 URL / 업로드 경로", "Artefakt-URL / Upload"],
  "SHA-256 校验和": ["SHA-256 Checksum", "Контрольная сумма SHA-256", "SHA-256 チェックサム", "SHA-256 체크섬", "SHA-256-Prüfsumme"],
  "⬆ 上传包": ["⬆ Upload", "⬆ Загрузить", "⬆ 登録", "⬆ 업로드", "⬆ Hochladen"],
  "包管理器类型": ["Package Manager", "Менеджер пакетов", "パッケージマネージャー", "패키지 관리자", "Paketmanager"],
  "* 私服包名": ["* Private Package Name", "* Имя пакета", "* 社内パッケージ名", "* 사설 패키지명", "* Privater Paketname"],
  "* 企业私服镜像源地址": ["* Enterprise Mirror URL", "* URL приватного зеркала", "* 社内ミラー URL", "* 사내 미러 저장소 URL", "* Privater Mirror-URL"],
  "* 官方下载源 / Release 基准 URL": ["* Official Download / Release URL", "* Официальный URL загрузки", "* 公式ダウンロード・リリース URL", "* 공식 다운로드 / 릴리스 URL", "* Offizielle Download-URL"],
  "* 官方安装命令模板": ["* Official Install Command", "* Шаблон команды установки", "* 公式インストールコマンド", "* 공식 설치 명령 템플릿", "* Offizieller Installationsbefehl"],
  "* 官方 SHA-256 / GPG 签名指纹": ["* Official SHA-256 / GPG Fingerprint", "* Официальный SHA-256 / GPG", "* 公式 SHA-256 / GPG 署名", "* 공식 SHA-256 / GPG 지문", "* Offizieller SHA-256 / GPG"],
  "⚡ 检测外联白名单": ["⚡ Check Egress Policy", "⚡ Проверить SSRF", "⚡ 外部接続許可を確認", "⚡ 아웃바운드 화이트리스트 확인", "⚡ Egress-Policy prüfen"],
  "去网络与外联安全加白 →": ["Add to Egress Allowlist →", "В белый список сети →", "外部接続許可へ追加 →", "네트워크 허용 목록 추가 →", "Zur Egress-Allowlist →"],
  "* 沙箱容器镜像地址": ["* Sandbox Container Image", "* Образ контейнера песочницы", "* サンドボックスコンテナイメージ", "* 샌드박스 컨테이너 이미지", "* Sandbox-Container-Image"],
  "* 镜像内命令入口路径": ["* Binary Entrypoint Path", "* Путь к исполняемому файлу", "* イメージ内実行パス", "* 이미지 내 명령 진입 경로", "* Binary-Einstiegspfad"],
  "CPU / 内存上限": ["CPU / Memory Limit", "Лимит CPU / RAM", "CPU / メモリ上限", "CPU / 메모리 한도", "CPU- / RAM-Limit"],
  "单次执行超时": ["Execution Timeout", "Таймаут выполнения", "実行タイムアウト", "단일 실행 타임아웃", "Ausführungs-Timeout"],
  "沙箱网络隔离": ["Sandbox Network Isolation", "Сетевая изоляция", "ネットワーク隔離", "샌드박스 네트워크 격리", "Netzwerkisolation"],
  "基本信息与更新策略": ["Basic Info & Policies", "Основные настройки", "基本情報・配布設定", "기본 정보 및 배포 정책", "Basisdaten & Richtlinien"],
  "双模安全自测": ["Dual-Mode Security Test", "Самопроверка", "二層セキュリティテスト", "이중 실행 보안 자가 테스트", "Dual-Mode-Sicherheitstest"],
  "保存基础配置与分发策略": ["Save Basic & Distribution Config", "Сохранить настройки", "基本・配布設定を保存", "기본 및 배포 설정 저장", "Basis- & Verteilungsdaten speichern"],
  "测试 ih 零落盘票据签发": ["Test ih Zero-Disk Ticket", "Тест тикета ih", "ih ゼロディスク発行テスト", "ih 제로 디스크 티켓 테스트", "ih Zero-Disk-Ticket testen"],
  "测试云端安全沙箱执行": ["Test Cloud Sandbox Run", "Тест облачной песочницы", "クラウドサンドボックス実行テスト", "클라우드 샌드박스 실행 테스트", "Cloud-Sandbox-Test ausführen"],
  "🔒 已自动联动": ["🔒 Auto-Linked", "🔒 Авто-связь", "🔒 自動連動済", "🔒 자동 연동됨", "🔒 Automatisch gekoppelt"],
  "BPMN 审批中": ["BPMN Pending", "На согласовании BPMN", "BPMN 承認待ち", "BPMN 결재 중", "BPMN ausstehend"],
  "草稿（不可用）": ["Draft (Blocked)", "Черновик (недоступен)", "下書き（利用不可）", "초안 (사용 불가)", "Entwurf (gesperrt)"],
  "已上架": ["Listed", "Опубликовано", "公開中", "게시됨", "Veröffentlicht"],
  "已下架": ["Unlisted", "Снято с публ.", "非公開", "게시 중지", "Deaktiviert"],
  "提交审批": ["Submit BPMN", "На согласование", "承認申請", "결재 제출", "Zur Freigabe"],
  "去审批": ["Approve", "Согласовать", "承認へ", "결재하기", "Genehmigen"],
  "只读放行": ["Read-Only", "Только чтение", "読取専用", "읽기 전용", "Nur Lesen"],
  "写操作": ["Write", "Запись", "書込操作", "쓰기 작업", "Schreiben"],
  "高危 HITL": ["High-Risk HITL", "Высокий риск HITL", "高リスク HITL", "고위험 HITL", "Hochrisiko HITL"],
  "红线禁止": ["Denied", "Запрещено", "禁止", "차단 금지", "Verboten"],
  "支持平台更新服务 & SHA-256 校验": ["Update Service & SHA-256 Verified", "Сервис обн. и SHA-256", "更新サービス・SHA-256 検証対応", "업데이트 서비스 및 SHA-256 검증", "Update-Service & SHA-256"],
  "内网隔离 · 阻断公网投毒": ["Intranet Isolated · Anti-Poisoning", "Изоляция интрасети", "社内隔離・サプライチェーン防御", "사내망 격리 · 공급망 오염 차단", "Intranet-isoliert · Manipulationsschutz"],
  "✓ 联动「网络与外联安全」白名单": ["✓ Linked to Egress Allowlist", "✓ Связь с SSRF-фильтром", "✓ 外部接続許可リスト連動", "✓ 네트워크 허용 목록 연동", "✓ Mit Egress-Allowlist gekoppelt"],
  "零本地安装 · 密钥永不出机房": ["Zero Local Install · Vault Isolated", "Без локальной установки", "ローカル導入不要・鍵の社外流出ゼロ", "로컬 설치 없음 · 키 외부 유출 차단", "Kein lokales Setup · Vault-isoliert"],
  "实时预览 · 平台受控安装与老版本更新命令": ["Live Preview · Controlled Install & Upgrade Command", "Предпросмотр · Команда установки и обновления", "リアルタイムプレビュー・導入／更新コマンド", "실시간 미리보기 · 설치 및 업그레이드 명령", "Live-Vorschau · Installations- & Update-Befehl"],
  "实时预览 · 私服安装与 ih 受控托管命令": ["Live Preview · Private Mirror & ih Install Command", "Предпросмотр · Установка из приватного зеркала", "リアルタイムプレビュー・社内ミラー導入コマンド", "실시간 미리보기 · 사설 미러 설치 명령", "Live-Vorschau · Privater Mirror-Befehl"],
  "实时预览 · 校验官方签名后的受控接入命令": ["Live Preview · SHA-256 Verified Install Command", "Предпросмотр · Установка с проверкой SHA-256", "リアルタイムプレビュー・署名検証導入コマンド", "실시간 미리보기 · 서명 검증 설치 명령", "Live-Vorschau · Signaturgeprüfter Befehl"],
  "实时预览 · 云端沙箱调用入口（无本地二进制分发）": ["Live Preview · Cloud Sandbox Endpoint (No Binary)", "Предпросмотр · API облачной песочницы", "リアルタイムプレビュー・クラウドサンドボックス API", "실시간 미리보기 · 클라우드 샌드박스 호출", "Live-Vorschau · Cloud-Sandbox-Endpunkt"],
  "vMCP 能力包（虚拟聚合 MCP）": ["vMCP Bundles (Virtual Aggregated MCP)", "Наборы vMCP (Виртуальный MCP)", "vMCP バンドル（仮想統合 MCP）", "vMCP 번들 (가상 통합 MCP)", "vMCP-Bundles (Virtuelles MCP)"],
  "+ 新建 vMCP 能力包": ["+ New vMCP Bundle", "+ Новый набор vMCP", "+ 新規 vMCP バンドル", "+ 새 vMCP 번들", "+ Neues vMCP-Bundle"],
  "👁 按员工视角预览": ["👁 Preview as User", "👁 Предпросмотр от сотрудника", "👁 従業員視点でプレビュー", "👁 직원 관점 미리보기", "👁 Als Benutzer anzeigen"],
  "已发布 vMCP 能力包": ["Published vMCP Bundles", "Опубликованные наборы vMCP", "公開済み vMCP バンドル", "게시된 vMCP 번들", "Veröffentlichte vMCP-Bundles"],
  "精选工具 / 底层总工具": ["Curated / Total Tools", "Отобранные / Всего", "厳選 / 総ツール数", "선별 / 전체 도구", "Kuratiert / Gesamt"],
  "已开启「动态工具发现」": ["Dynamic Tool Search Enabled", "Динамический поиск", "動的ツール発見有効", "동적 도구 검색 활성", "Dynamische Suche aktiv"],
  "已免配置覆盖在职员工": ["Active Employees Covered", "Охвачено сотрудников", "自動適用済み従業員", "자동 적용 재직 직원", "Abgedeckte Mitarbeiter"],
  "能力包名称与聚合入口": ["Bundle & Gateway Endpoint", "Набор и точка входа", "バンドル名と統合エンドポイント", "번들명 및 통합 엔드포인트", "Bundle & Gateway-Endpunkt"],
  "聚合来源与工具裁剪率": ["Sources & Tool Reduction", "Источники и сокращение", "統合元とツール削減率", "통합 소스 및 도구 축소율", "Quellen & Tool-Reduktion"],
  "暴露模式（防超载）": ["Exposure Mode", "Режим экспозиции", "公開モード（過負荷防止）", "노출 모드 (과부하 방지)", "Expositionsmodus"],
  "适用角色 / 覆盖人数": ["Target Roles / Coverage", "Роли / Охват", "対象ロール / 対象人数", "적용 역할 / 대상 인원", "Zielrollen / Abdeckung"],
  "⚡ 动态工具发现": ["⚡ Dynamic Tool Search", "⚡ Динамический поиск", "⚡ 動的ツール発見", "⚡ 동적 도구 검색", "⚡ Dynamische Suche"],
  "标准直接暴露": ["Direct Exposure", "Прямой доступ", "標準直接公開", "표준 직접 노출", "Direkte Freigabe"],
  "编排工具": ["Curate Tools", "Настроить", "ツール編成", "도구 편성", "Kuratieren"],
  "视角预览": ["Preview User", "Предпросмотр", "視点プレビュー", "관점 미리보기", "Vorschau"],
  "复制地址": ["Copy URL", "Копировать URL", "URL をコピー", "주소 복사", "URL kopieren"],
  "提交 BPMN 审批并热更新": ["Submit BPMN & Hot-Reload", "На BPMN и обновить", "BPMN 承認提出＆即時反映", "BPMN 결재 및 즉시 반영", "BPMN einreichen & Live-Update"],
  "保存并发布（全员热更新）": ["Save & Publish (Hot-Reload)", "Сохранить и опубликовать", "保存して即時公開", "저장 및 즉시 게시", "Speichern & Veröffentlichen"],
  "🎁 我的岗位 AI 能力包（1 条配置，全套免维护）": ["🎁 My Role AI Bundles (1 Config, Zero Maintenance)", "🎁 Мои наборы ИИ (1 конфиг, автообновление)", "🎁 マイロール AI バンドル（1設定で自動更新）", "🎁 내 직무 AI 번들 (설정 1개로 자동 유지)", "🎁 Meine KI-Bundles (1 Konfig, wartungsfrei)"],
  "去 AI 实验场直接体验 →": ["Try in AI Playground →", "Открыть AI-полигон →", "AI プレイグラウンドで試す →", "AI 실험실에서 체험 →", "Im AI-Playground testen →"],
  "前往 vMCP 能力包一键接入 →": ["Go to vMCP Bundles →", "Перейти к наборам vMCP →", "vMCP バンドルへ →", "vMCP 번들로 이동 →", "Zu den vMCP-Bundles →"],
  "🧪 模拟检索验证": ["🧪 Simulate Search", "🧪 Тест поиска", "🧪 検索シミュレーション", "🧪 검색 시뮬레이션", "🧪 Suche simulieren"],
  "运行时内容防护": ["Runtime Content Guard", "Защита контента (Runtime)", "ランタイムコンテンツ保護", "런타임 콘텐츠 보호", "Laufzeit-Inhaltsschutz"],
  "审计日志 ↗": ["Audit Logs ↗", "Журнал аудита ↗", "監査ログ ↗", "감사 로그 ↗", "Audit-Logs ↗"],
  "立即全量巡检": ["Verify All Now", "Проверить все", "一括検証を実行", "전체 즉시 점검", "Alle jetzt prüfen"],
  "纳管契约基线 MCP": ["Monitored MCP Contracts", "Контракты MCP", "監視中 MCP 契約", "감시 중인 MCP 계약", "Überwachte MCP-Verträge"],
  "契约投毒已熔断": ["Poisoning Circuit Broken", "Отключено из-за подмены", "改ざん検知・遮断", "변조 차단(서킷 브레이크)", "Manipulations-Sperre"],
  "已启用响应脱敏规则": ["Active Redaction Rules", "Активные правила DLP", "有効なマスキング規則", "활성 마스킹 규칙", "Aktive Schwärzungsregeln"],
  "累计防护敏感信息命中": ["Sensitive Data Redacted", "Защищено срабатываний", "機密保護ヒット数", "민감 정보 보호 횟수", "Geschützte Treffer"],
  "契约防篡改（防 Rug-Pull）": ["Anti-Rug-Pull Contracts", "Защита от Rug-Pull", "契約改ざん防止 (Rug-Pull)", "계약 변조 방지 (Rug-Pull)", "Anti-Rug-Pull-Verträge"],
  "响应敏感信息脱敏（PII 与密钥）": ["Response PII & Secret Redaction", "Маскирование PII и секретов", "応答 PII・機密マスキング", "응답 PII 및 비밀키 마스킹", "PII- & Geheimnis-Schwärzung"],
  "实时安全检测与脱敏演练台": ["Live Guard Simulator", "Симулятор защиты", "リアルタイム保護シミュレータ", "실시간 보안 시뮬레이터", "Live-Schutz-Simulator"],
  "自动熔断并挂起复审": ["Auto-Break & Re-Approve", "Авто-разрыв и проверка", "自動遮断・再審査", "자동 차단 및 재검토", "Auto-Sperre & Prüfung"],
  "仅告警观察": ["Observe Only", "Только наблюдение", "監視・警告のみ", "관찰 알림만", "Nur beobachten"],
  "自动掩码脱敏后返回（推荐）": ["Auto-Mask & Return (Recommended)", "Автомаскирование (реком.)", "自動マスクして返却（推奨）", "자동 마스킹 후 반환 (권장)", "Auto-Maskierung (Empfohlen)"],
  "整条阻断并告警": ["Block Entire Response", "Блокировать ответ", "応答全体を遮断", "응답 전체 차단", "Antwort blockieren"],
  "仅记录告警": ["Log Alert Only", "Только журнал", "警告ログのみ", "경고 로그만 기록", "Nur protokollieren"],
  "+ 新增自定义规则": ["+ Add Custom Rule", "+ Своё правило", "+ カスタム規則追加", "+ 사용자 규칙 추가", "+ Eigene Regel"],
  "查看 Diff": ["Inspect Diff", "Сравнить Diff", "差分を確認", "Diff 보기", "Diff prüfen"],
  "核验": ["Verify", "Проверить", "検証", "점검", "Prüfen"],
  "模拟投毒": ["Simulate Drift", "Имитация атаки", "改ざん演習", "변조 모의", "Drift simulieren"],
  "恢复基线": ["Restore Baseline", "Восстановить базу", "ベースライン復旧", "기준선 복구", "Basis wiederherstellen"],
  "▶ 立即运行安全检测与脱敏": ["▶ Run Guard & Redaction", "▶ Запустить проверку", "▶ セキュリティ検証を実行", "▶ 보안 검사 및 마스킹 실행", "▶ Schutz & Schwärzung starten"],
  "提交 BPMN 2.0 安全复审": ["Submit BPMN 2.0 Re-Approval", "Отправить в BPMN 2.0", "BPMN 2.0 再審査を申請", "BPMN 2.0 보안 재심사 제출", "BPMN 2.0 Prüfung einreichen"],
  "保存规则": ["Save Rule", "Сохранить правило", "規則を保存", "규칙 저장", "Regel speichern"],
  "SIEM 实时日志外推": ["SIEM Real-Time Export", "Экспорт в SIEM", "SIEM リアルタイム転送", "SIEM 실시간 로그 전송", "SIEM Echtzeit-Export"],
  "+ 新增 SIEM 通道": ["+ Add SIEM Sink", "+ Добавить SIEM", "+ SIEM 出力先を追加", "+ SIEM 채널 추가", "+ SIEM-Ziel hinzufügen"],
  "测试投递": ["Test Delivery", "Тест отправки", "配信テスト", "전송 테스트", "Zustellung testen"],
  "保存通道": ["Save Sink", "Сохранить канал", "出力先を保存", "채널 저장", "Ziel speichern"],
  "已加密托管凭据": ["Encrypted Token", "Токен зашифрован", "トークン暗号化済", "암호화 토큰", "Verschlüsselter Token"],
  "Registry API ↗": ["Registry API ↗", "Registry API ↗", "Registry API ↗", "Registry API ↗", "Registry API ↗"],
  "三维健康度与可信体检报告": ["3D Health & Trust Checkup Report", "Отчёт о здоровье и доверии", "3次元ヘルス・信頼診断レポート", "3차원 건전성 및 신뢰 점검 리포트", "3D-Gesundheits- & Vertrauensbericht"],
  "展开体检报告 ▾": ["Expand Checkup ▾", "Развернуть отчёт ▾", "詳細を展開 ▾", "점검 리포트 펼치기 ▾", "Bericht öffnen ▾"],
  "收起体检明细 ▴": ["Collapse Details ▴", "Свернуть детали ▴", "詳細を閉じる ▴", "상세 접기 ▴", "Details schließen ▴"],
  "近 7 日真实调用趋势": ["Real 7-Day Usage Trend", "Реальная статистика за 7 дн.", "直近7日間の実利用推移", "최근 7일 실제 호출 추이", "Echter 7-Tage-Trend"],
  "100% DB 真实日志": ["100% Real DB Logs", "100% реальные логи", "100% DB 実ログ", "100% DB 실제 로그", "100% echte DB-Logs"],
  "近7日 0次 · 待观测": ["0 calls (7d) · New", "0 вызовов (7д) · Новый", "7日 0回・観測中", "7일 0회 · 관찰 중", "0 Aufrufe (7T) · Neu"],
  "安全策略与流量链路可视化拓扑": ["Security Policy & Traffic Topology", "Топология политик безопасности", "セキュリティポリシー・経路トポロジ", "보안 정책 및 트래픽 토폴로지", "Sicherheitsrichtlinien-Topologie"],
  "零信任防护生效中": ["Zero-Trust Active", "Zero-Trust активен", "ゼロトラスト保護中", "제로 트러스트 활성", "Zero-Trust aktiv"],
  "契约异常 · 已熔断隔离": ["Contract Drift · Broken", "Дрейф контракта · Откл.", "契約異常・遮断中", "계약 이상 · 차단됨", "Vertragsdrift · Gesperrt"],
  "收起拓扑 ▴": ["Collapse Topology ▴", "Свернуть ▴", "トポロジを閉じる ▴", "토폴로지 접기 ▴", "Einklappen ▴"],
  "展开拓扑 ▾": ["Expand Topology ▾", "Развернуть ▾", "トポロジを展開 ▾", "토폴로지 펼치기 ▾", "Aufklappen ▾"],
  "密钥红线锁定": ["Secret Redline Locked", "Красная линия секретов", "秘密鍵レッドライン固定", "비밀키 레드라인 잠금", "Secret-Redline gesperrt"],
  "全链路审计 / SIEM": ["Full Audit / SIEM", "Полный аудит / SIEM", "全経路監査 / SIEM", "전구간 감사 / SIEM", "Voll-Audit / SIEM"],
  "CLI 高危命令人工确认 (HITL)": ["CLI High-Risk HITL Approval", "Подтверждение CLI (HITL)", "CLI 高リスク手動承認 (HITL)", "CLI 고위험 수동 승인 (HITL)", "CLI Hochrisiko-HITL"],
  "▎ 高危 CLI 本地终端执行确认单（HITL 异步挂起）": ["▎ High-Risk Local CLI Execution Approval (Async HITL)", "▎ Запрос на выполнение опасной CLI-команды (HITL)", "▎ 高リスク CLI ローカル実行承認（非同期 HITL）", "▎ 고위험 로컬 CLI 실행 승인 요청 (비동기 HITL)", "▎ Hochrisiko-CLI-Freigabe (Async HITL)"],
  "⇄ Nacos 双向同步": ["⇄ Nacos Bidirectional Sync", "⇄ Синхронизация Nacos", "⇄ Nacos 双方向同期", "⇄ Nacos 양방향 동기화", "⇄ Nacos Bidirektional-Sync"],
  "Nacos 服务 / OpenAPI 双向同步中心": ["Nacos Service & OpenAPI Bidirectional Sync", "Двусторонняя синхронизация Nacos", "Nacos サービス・OpenAPI 双方向同期センター", "Nacos 서비스 / OpenAPI 양방향 동기화 센터", "Nacos Service- & OpenAPI-Sync-Zentrum"],
  "+ 新增 Nacos 注册中心": ["+ Add Nacos Registry", "+ Добавить Nacos", "+ Nacos レジストリ追加", "+ Nacos 레지스트리 추가", "+ Nacos-Registry hinzufügen"],
  "↓ 拉取 Nacos 微服务与 OpenAPI": ["↓ Pull Nacos Services & OpenAPI", "↓ Импорт сервисов Nacos", "↓ Nacos サービス＆OpenAPI を取得", "↓ Nacos 서비스 및 OpenAPI 가져오기", "↓ Nacos-Services & OpenAPI abrufen"],
  "一键生成 MCP (提审)": ["1-Click Wrap MCP (BPMN)", "Создать MCP (BPMN)", "ワンクリック MCP 化 (承認申請)", "원클릭 MCP 생성 (결재)", "1-Klick MCP (BPMN)"],
  "预览 Nacos JSON": ["Preview Nacos JSON", "Просмотр JSON Nacos", "Nacos JSON プレビュー", "Nacos JSON 미리보기", "Nacos-JSON prüfen"],
  "全链路 Trace 瀑布流": ["Distributed Trace Waterfall", "Трассировка Trace", "フルチェーン Trace", "전체 체인 Trace 워터폴", "Distributed Trace-Wasserfall"],
  "全链路 Trace 检索": ["Trace Explorer", "Поиск Trace", "Trace 検索", "Trace 탐색", "Trace-Suche"],
  "性能与安全风险画像": ["Latency & Security Profile", "Профиль задержек и рисков", "性能・リスク分析", "성능 및 보안 리스크 프로필", "Latenz- & Risikoprofil"],
  "↻ 刷新追踪数据": ["↻ Refresh Traces", "↻ Обновить Trace", "↻ トレース更新", "↻ 추적 새로고침", "↻ Traces aktualisieren"],
  "仅看安全命中 / 拦截": ["Security Hits Only", "Только инциденты", "セキュリティ検知のみ", "보안 탐지/차단만", "Nur Sicherheits-Treffer"],
  "瀑布流 →": ["Waterfall →", "Водопад →", "詳細 →", "워터폴 →", "Wasserfall →"],
  "慢调用工具 P95 / P99 耗时排行": ["Slowest Tools (P95 / P99)", "Самые медленные инструменты (P95/P99)", "低速ツール P95 / P99 ランキング", "느린 도구 P95 / P99 순위", "Langsamste Tools (P95 / P99)"],
  "高频安全拦截与敏感脱敏风险画像": ["High-Frequency Security & Redaction Risks", "Высокочастотные риски и маскирование", "高頻度セキュリティ遮断・脱敏リスク", "고빈도 보안 차단 및 마스킹 리스크", "Häufige Sicherheits- & Schwärzungsrisiken"],
  "↓ 导出该 Trace": ["↓ Export Trace", "↓ Экспорт Trace", "↓ Trace 出力", "↓ Trace 내보내기", "↓ Trace exportieren"],
  "跳转关联资产 →": ["Open Linked Asset →", "Перейти к активу →", "関連アセットへ →", "연결 자산 이동 →", "Asset öffnen →"],
  "立即推送 ↑": ["Push Now ↑", "Отправить ↑", "今すぐ送信 ↑", "즉시 전송 ↑", "Jetzt senden ↑"],
  "保存注册中心": ["Save Registry", "Сохранить реестр", "レジストリを保存", "레지스트리 저장", "Registry speichern"],
  "🔔 全球 / 国内 IM Webhook 通道": ["🔔 Global & Domestic IM Webhooks", "🔔 Глобальные и локальные IM Webhook", "🔔 グローバル・国内 IM Webhook", "🔔 글로벌/국내 IM Webhook 채널", "🔔 Globale & lokale IM-Webhooks"],
  "📱 预览移动 H5 审批页 ↗": ["📱 Preview Mobile H5 Approval ↗", "📱 Мобильный H5 ↗", "📱 モバイル H5 承認を開く ↗", "📱 모바일 H5 결재 열기 ↗", "📱 Mobile H5 öffnen ↗"],
  "📱 打开移动 H5 审批页 ↗": ["📱 Open Mobile H5 Approval ↗", "📱 Открыть H5-согласование ↗", "📱 モバイル H5 承認へ ↗", "📱 모바일 H5 결재 열기 ↗", "📱 Mobile H5 öffnen ↗"],
  "📋 复制移动 H5 待办链接": ["📋 Copy Mobile H5 Link", "📋 Копировать ссылку H5", "📋 モバイル H5 URL をコピー", "📋 모바일 H5 링크 복사", "📋 H5-Link kopieren"],
  "测试卡片": ["Test Card", "Тест карточки", "テスト送信", "테스트 카드", "Testkarte"],
  "查看卡片 JSON": ["View Card JSON", "JSON карточки", "カード JSON 表示", "카드 JSON 보기", "Karten-JSON"],
  "刷新记录": ["Refresh Logs", "Обновить логи", "履歴を更新", "로그 새로고침", "Logs aktualisieren"],
  "高危 60s 加急样式": ["High-Risk 60s Urgent Style", "Срочный стиль 60с (HITL)", "高リスク 60秒緊急スタイル", "고위험 60초 긴급 스타일", "Hochrisiko 60s Eil-Stil"],
  "全部通道 (7)": ["All Channels (7)", "Все каналы (7)", "全チャネル (7)", "전체 채널 (7)", "Alle Kanäle (7)"],
  "国际主流 · Slack / MS Teams / Google Chat": ["Global · Slack / MS Teams / Google Chat", "Глобальные · Slack / Teams / GChat", "グローバル · Slack / Teams / GChat", "글로벌 · Slack / Teams / Google Chat", "Global · Slack / Teams / Google Chat"],
  "国内政企 · 飞书 / 企微 / 钉钉": ["China · Feishu / WeCom / DingTalk", "Китай · Feishu / WeCom / DingTalk", "中国主要 · Feishu / WeCom / DingTalk", "중국 주요 · Feishu / WeCom / DingTalk", "China · Feishu / WeCom / DingTalk"],
  "通用 Webhook (Discord / Mattermost)": ["Generic Webhook (Discord / Mattermost)", "Общий Webhook (Discord / Mattermost)", "汎用 Webhook (Discord / Mattermost)", "범용 Webhook (Discord / Mattermost)", "Generischer Webhook (Discord / Mattermost)"],
  "渠道连接器": ["Channel Connectors", "Коннекторы каналов", "チャネルコネクター", "채널 커넥터", "Kanal-Konnektoren"],
  "搜索连接器...": ["Search connectors...", "Поиск коннекторов...", "コネクターを検索...", "커넥터 검색...", "Konnektoren suchen..."],
  "协同通知": ["Notifications", "Уведомления", "通知連携", "협업 알림", "Benachrichtigungen"],
  "服务发现": ["Service Discovery", "Реестр сервисов", "サービス検出", "서비스 검색", "Service Discovery"],
  "审计外推": ["Audit Export", "Экспорт аудита", "監査連携", "감사 내보내기", "Audit-Export"],
  "配置": ["Configure", "Настроить", "設定", "설정", "Konfigurieren"],
  "安装": ["Install", "Установить", "導入", "설치", "Installieren"],
  "前往配置": ["Configure", "Перейти", "設定へ", "설정 이동", "Konfigurieren"],
  "企业应用（推荐）": ["Enterprise App (Recommended)", "Корп. приложение", "エンタープライズアプリ", "기업용 앱 (권장)", "Enterprise-App"],
  "群机器人 Webhook": ["Group Webhook", "Групповой Webhook", "グループ Webhook", "그룹 Webhook", "Gruppen-Webhook"],
  "测试连接": ["Test Connection", "Проверить", "接続テスト", "연결 테스트", "Verbindung testen"],
  "通知连接器": ["Notification Connectors", "Коннекторы уведомлений", "通知コネクター", "알림 커넥터", "Benachrichtigungskonnektoren"],
  "+ 去「渠道连接器」安装更多 →": ["+ Install more in Channel Connectors →", "+ Установить в Коннекторах каналов →", "+ 「チャネルコネクター」で追加導入 →", "+ '채널 커넥터'에서 더 설치 →", "+ Mehr unter Kanal-Konnektoren →"],
  "查看推送记录": ["Delivery Logs", "Журнал отправок", "送信履歴", "전송 이력", "Zustellprotokolle"],
  "卸载连接器": ["Uninstall", "Удалить", "アンインストール", "제거", "Deinstallieren"],
  "+ 新增渠道连接器": ["+ New Connector", "+ Новый коннектор", "+ コネクターを追加", "+ 채널 커넥터 추가", "+ Neuer Konnektor"],
  "新增渠道连接器": ["New Channel Connector", "Новый коннектор канала", "チャネルコネクター追加", "채널 커넥터 추가", "Neuer Kanal-Konnektor"],
  "基于已有模板（多实例）": ["From Template (Multi-Instance)", "Из шаблона", "テンプレートから作成", "템플릿 기반 (다중 인스턴스)", "Aus Vorlage (Multi-Instanz)"],
  "自定义渠道": ["Custom Channel", "Свой канал", "カスタムチャネル", "사용자 지정 채널", "Benutzerdefinierter Kanal"],
  "删除连接器": ["Delete", "Удалить", "削除", "삭제", "Löschen"],
  "创建": ["Create", "Создать", "作成", "생성", "Erstellen"],
};

const LANG_INDEX = { en: 0, ru: 1, ja: 2, ko: 3, de: 4 };

// Dynamic pattern rules for interpolated controls
const PATTERNS = [
  {
    re: /^批量通过 \((\d+)\)$/,
    fn: (m, i) => [`Batch Approve (${m[1]})`, `Одобрить (${m[1]})`, `一括承認 (${m[1]})`, `일괄 승인 (${m[1]})`, `Alle freigeben (${m[1]})`][i],
  },
  {
    re: /^服务详情与 Tools \((\d+)\)$/,
    fn: (m, i) => [`Overview & Tools (${m[1]})`, `Обзор и Tools (${m[1]})`, `詳細と Tools (${m[1]})`, `상세 및 Tools (${m[1]})`, `Details & Tools (${m[1]})`][i],
  },
  {
    re: /^全部 CLI \((\d+)\)$/,
    fn: (m, i) => [`All CLIs (${m[1]})`, `Все CLI (${m[1]})`, `全 CLI (${m[1]})`, `전체 CLI (${m[1]})`, `Alle CLIs (${m[1]})`][i],
  },
  {
    re: /^全部来源 \((\d+)\)$/,
    fn: (m, i) => [`All Origins (${m[1]})`, `Все источники (${m[1]})`, `全ソース (${m[1]})`, `전체 출처 (${m[1]})`, `Alle Quellen (${m[1]})`][i],
  },
  {
    re: /^企业自研 \((\d+)\)$/,
    fn: (m, i) => [`Internal (${m[1]})`, `Внутренние (${m[1]})`, `自社開発 (${m[1]})`, `자체 개발 (${m[1]})`, `Intern (${m[1]})`][i],
  },
  {
    re: /^商业厂商 \((\d+)\)$/,
    fn: (m, i) => [`Vendor (${m[1]})`, `Вендоры (${m[1]})`, `商用ベンダー (${m[1]})`, `상용 벤더 (${m[1]})`, `Anbieter (${m[1]})`][i],
  },
  {
    re: /^开源生态 \((\d+)\)$/,
    fn: (m, i) => [`Open Source (${m[1]})`, `Open Source (${m[1]})`, `OSS (${m[1]})`, `오픈소스 (${m[1]})`, `Open Source (${m[1]})`][i],
  },
  {
    re: /^支持云端沙箱 \((\d+)\)$/,
    fn: (m, i) => [`Cloud Sandbox (${m[1]})`, `Облако (${m[1]})`, `クラウド対応 (${m[1]})`, `클라우드 지원 (${m[1]})`, `Cloud-Sandbox (${m[1]})`][i],
  },
  {
    re: /^子命令护栏与转换 \((\d+)\)$/,
    fn: (m, i) => [`Guardrails & Convert (${m[1]})`, `Политики и конверт. (${m[1]})`, `ガードレール・変換 (${m[1]})`, `가드레일 및 변환 (${m[1]})`, `Guardrails & Konvert. (${m[1]})`][i],
  },
  {
    re: /^凭据零落盘托管 \((\d+)\)$/,
    fn: (m, i) => [`Zero-Disk Vault (${m[1]})`, `Zero-Disk секреты (${m[1]})`, `ゼロディスク認証 (${m[1]})`, `제로 디스크 보관 (${m[1]})`, `Zero-Disk-Vault (${m[1]})`][i],
  },
  {
    re: /^历史 \((\d+)\)$/,
    fn: (m, i) => [`History (${m[1]})`, `История (${m[1]})`, `履歴 (${m[1]})`, `이력 (${m[1]})`, `Verlauf (${m[1]})`][i],
  },
  {
    re: /^全部流程 \((\d+)\)$/,
    fn: (m, i) => [`All Workflows (${m[1]})`, `Все процессы (${m[1]})`, `全フロー (${m[1]})`, `전체 워크플로 (${m[1]})`, `Alle Workflows (${m[1]})`][i],
  },
  {
    re: /^我的自定义 \((\d+)\)$/,
    fn: (m, i) => [`My Custom (${m[1]})`, `Мои шаблоны (${m[1]})`, `マイ定義 (${m[1]})`, `내 맞춤 (${m[1]})`, `Eigene (${m[1]})`][i],
  },
  {
    re: /^机构 (\d+) \((\d+)\)$/,
    fn: (m, i) => [`Org ${m[1]} (${m[2]})`, `Орг. ${m[1]} (${m[2]})`, `機関 ${m[1]} (${m[2]})`, `기관 ${m[1]} (${m[2]})`, `Org ${m[1]} (${m[2]})`][i],
  },
  {
    re: /^平台全局 \((\d+)\)$/,
    fn: (m, i) => [`Platform Global (${m[1]})`, `Глобальные (${m[1]})`, `プラットフォーム全体 (${m[1]})`, `플랫폼 전역 (${m[1]})`, `Plattformweit (${m[1]})`][i],
  },
  {
    re: /^一键安装至 (.+)$/,
    fn: (m, i) => [`1-Click Install to ${m[1]}`, `Установить в ${m[1]}`, `${m[1]} へワンクリック導入`, `${m[1]}에 원클릭 설치`, `1-Klick-Install (${m[1]})`][i],
  },
  {
    re: /^一键登记并安装至 (.+)$/,
    fn: (m, i) => [`Register & Install to ${m[1]}`, `Регистрация и установка в ${m[1]}`, `${m[1]} へ登録＆導入`, `${m[1]}에 등록 및 설치`, `Registrieren & Install (${m[1]})`][i],
  },
  {
    re: /^✓ 通过「(.+)」并推进$/,
    fn: (m, i) => [`✓ Approve "${m[1]}" & Advance`, `✓ Одобрить «${m[1]}»`, `✓ 「${m[1]}」を承認して進行`, `✓ "${m[1]}" 승인 후 진행`, `✓ "${m[1]}" freigeben`][i],
  },
  {
    re: /^(\d+)\s*个预置模型$/,
    fn: (m, i) => [`${m[1]} preset models`, `${m[1]} моделей`, `${m[1]} プリセット`, `${m[1]}개 기본 모델`, `${m[1]} Modelle`][i],
  },
  {
    re: /^(.+) (\d+) 个预置模型$/,
    fn: (m, i) => [`${m[1]} (${m[2]} preset)`, `${m[1]} (${m[2]} моделей)`, `${m[1]} (${m[2]} モデル)`, `${m[1]} (${m[2]}개 기본)`, `${m[1]} (${m[2]} Modelle)`][i],
  },
  {
    re: /^(.+) \(默认\)$/,
    fn: (m, i) => [`${m[1]} (Default)`, `${m[1]} (По умолч.)`, `${m[1]} (既定)`, `${m[1]} (기본)`, `${m[1]} (Standard)`][i],
  },
  {
    re: /^审批工单队列 \((\d+)\)$/,
    fn: (m, i) => [`Approval Queue (${m[1]})`, `Очередь заявок (${m[1]})`, `承認キュー (${m[1]})`, `결재 대기열 (${m[1]})`, `Freigabe-Warteschlange (${m[1]})`][i],
  },
  {
    re: /^审批流转轨迹 \((\d+)\)$/,
    fn: (m, i) => [`Approval Timeline (${m[1]})`, `История согласования (${m[1]})`, `承認履歴 (${m[1]})`, `결재 이력 (${m[1]})`, `Freigabeverlauf (${m[1]})`][i],
  },
  {
    re: /^每页 (\d+) 条，共 (\d+) 条（点击任意行打开流程表单详情）$/,
    fn: (m, i) => [
      `${m[1]} / page · ${m[2]} total (click any row for details)`,
      `${m[1]} на стр. · всего ${m[2]} (нажмите строку для деталей)`,
      `${m[1]}件/頁 · 全${m[2]}件（行クリックで詳細表示）`,
      `페이지당 ${m[1]}건 · 총 ${m[2]}건 (행 클릭 시 상세 보기)`,
      `${m[1]} / Seite · ${m[2]} gesamt (Zeile für Details klicken)`,
    ][i],
  },
  {
    re: /^第 (\d+) 页$/,
    fn: (m, i) => [`Page ${m[1]}`, `Стр. ${m[1]}`, `${m[1]} 頁`, `${m[1]} 페이지`, `Seite ${m[1]}`][i],
  },
  {
    re: /^每页 (\d+) 条，共 (\d+) 条（点击任意行打开流程表单详情）\s*·\s*第 (\d+) 页$/,
    fn: (m, i) => [
      `${m[1]} / page · ${m[2]} total (click any row for form details) · Page ${m[3]}`,
      `${m[1]} на стр. · всего ${m[2]} (нажмите строку для деталей) · Стр. ${m[3]}`,
      `${m[1]}件/頁 · 全${m[2]}件（行クリックで詳細表示） · ${m[3]}頁`,
      `페이지당 ${m[1]}건 · 총 ${m[2]}건 (행 클릭 시 상세 보기) · ${m[3]}페이지`,
      `${m[1]} / Seite · ${m[2]} gesamt (Zeile für Details klicken) · Seite ${m[3]}`,
    ][i],
  },
  {
    re: /^(.+)（点击切换账号）$/,
    fn: (m, i) => [`${m[1]} (Click to switch)`, `${m[1]} (Сменить аккаунт)`, `${m[1]}（アカウント切替）`, `${m[1]} (계정 전환)`, `${m[1]} (Konto wechseln)`][i],
  },
  {
    re: /^(?:(?:平台超管|机构管理员|密钥管理员|服务提供者|安全合规审核员|运维验证员|普通用户)(?:\s*·\s*)?)+$/,
    fn: (m, i) => {
      const roleMap = {
        "平台超管": ["Platform Admin", "Суперадмин", "プラットフォーム管理者", "플랫폼 관리자", "Plattform-Admin"],
        "机构管理员": ["Org Admin", "Админ орг.", "機関管理者", "기관 관리자", "Org-Admin"],
        "密钥管理员": ["Key Admin", "Админ ключей", "鍵管理者", "키 관리자", "Schlüssel-Admin"],
        "服务提供者": ["Provider", "Провайдер", "提供者", "제공자", "Anbieter"],
        "安全合规审核员": ["Security Reviewer", "Аудитор ИБ", "セキュリティ審査官", "보안 검토자", "Sicherheitsprüfer"],
        "运维验证员": ["Ops Verifier", "Инженер Ops", "運用検証者", "운영 검증자", "Ops-Prüfer"],
        "普通用户": ["User", "Пользователь", "一般ユーザー", "일반 사용자", "Benutzer"],
      };
      return m[0].split(/\s*·\s*/).map((r) => (roleMap[r] ? roleMap[r][i] : r)).join(" · ");
    },
  },
];

const ZH_RE = /[\u4e00-\u9fff]/;

export function translateControlText(raw, locale = currentLocale.value) {
  if (!raw || locale === "zh") return raw;
  const idx = LANG_INDEX[locale];
  if (idx === undefined) return raw;
  const trimmed = raw.trim();
  if (!trimmed) return raw;

  const exact = DICT[trimmed];
  if (exact) return raw.replace(trimmed, exact[idx]);

  for (const p of PATTERNS) {
    const m = trimmed.match(p.re);
    if (m) return raw.replace(trimmed, p.fn(m, idx));
  }
  return raw;
}

const origTextNodeMap = new WeakMap();
const origPlaceholderMap = new WeakMap();
const origDataPlaceholderMap = new WeakMap();

let isApplying = false;

function processTextNode(node, locale) {
  const cur = node.nodeValue || "";
  if (!cur.trim()) return;
  let orig = origTextNodeMap.get(node);
  if (orig === undefined) {
    if (!ZH_RE.test(cur)) return;
    // Only claim nodes that we actually know how to translate (avoid overwriting Vue t() bindings)
    if (translateControlText(cur, "en") === cur) return;
    orig = cur;
    origTextNodeMap.set(node, orig);
  } else if (ZH_RE.test(cur) && cur !== orig) {
    if (translateControlText(cur, "en") === cur) return;
    orig = cur;
    origTextNodeMap.set(node, orig);
  }
  const target = locale === "zh" ? orig : translateControlText(orig, locale);
  if (node.nodeValue !== target) {
    node.nodeValue = target;
  }
}

function processControlElement(el, locale) {
  if (!el || el.nodeType !== 1) return;
  if (el.closest && el.closest(".ih-lang-wrap")) return;

  const tag = el.tagName;
  if (tag === "INPUT" || tag === "TEXTAREA") {
    const ph = el.getAttribute("placeholder");
    if (ph) {
      let orig = origPlaceholderMap.get(el);
      if (orig === undefined) {
        if (ZH_RE.test(ph) && translateControlText(ph, "en") !== ph) {
          orig = ph;
          origPlaceholderMap.set(el, orig);
        }
      } else if (ZH_RE.test(ph) && ph !== orig && translateControlText(ph, "en") !== ph) {
        orig = ph;
        origPlaceholderMap.set(el, orig);
      }
      if (orig !== undefined) {
        const target = locale === "zh" ? orig : translateControlText(orig, locale);
        if (ph !== target) el.setAttribute("placeholder", target);
      }
    }
    return;
  }

  if (el.hasAttribute && el.hasAttribute("data-placeholder")) {
    const dp = el.getAttribute("data-placeholder");
    if (dp) {
      let orig = origDataPlaceholderMap.get(el);
      if (orig === undefined && ZH_RE.test(dp) && translateControlText(dp, "en") !== dp) {
        orig = dp;
        origDataPlaceholderMap.set(el, orig);
      } else if (orig !== undefined && ZH_RE.test(dp) && dp !== orig && translateControlText(dp, "en") !== dp) {
        orig = dp;
        origDataPlaceholderMap.set(el, orig);
      }
      if (orig !== undefined) {
        const target = locale === "zh" ? orig : translateControlText(orig, locale);
        if (dp !== target) el.setAttribute("data-placeholder", target);
      }
    }
  }

  if (tag === "BUTTON" || tag === "OPTION" || tag === "H1" || tag === "H2" || tag === "H3" || tag === "TH" || tag === "LABEL" || tag === "STRONG" || tag === "SPAN" || tag === "DIV") {
    for (const child of el.childNodes) {
      if (child.nodeType === 3) {
        processTextNode(child, locale);
      }
    }
    if (tag === "BUTTON" || tag === "OPTION") {
      const walker = document.createTreeWalker(el, NodeFilter.SHOW_TEXT);
      let n;
      while ((n = walker.nextNode())) {
        processTextNode(n, locale);
      }
    }
  }
}

const CONTROL_SELECTOR = "button, input[placeholder], textarea[placeholder], option, [data-placeholder], h1, h2, h3, th, label, strong, span, div";
const SKIP_ANCESTOR_SELECTOR = "pre, code, script, style, .ih-lang-wrap";

function sweepSubtree(root, locale) {
  if (!root || isApplying) return;
  isApplying = true;
  try {
    if (root.nodeType === 1) {
      if (root.closest && root.closest(SKIP_ANCESTOR_SELECTOR)) return;
      processControlElement(root, locale);
      const controls = root.querySelectorAll(CONTROL_SELECTOR);
      for (const el of controls) {
        if (el.closest(SKIP_ANCESTOR_SELECTOR)) continue;
        processControlElement(el, locale);
      }
    } else if (root.nodeType === 3 && root.parentElement) {
      if (!root.parentElement.closest(SKIP_ANCESTOR_SELECTOR)) {
        processTextNode(root, locale);
      }
    }
  } finally {
    isApplying = false;
  }
}

let installed = false;

export function installControlI18n() {
  if (installed || typeof document === "undefined") return;
  installed = true;

  const start = () => {
    const appRoot = document.getElementById("app") || document.body;
    sweepSubtree(appRoot, currentLocale.value);

    const pendingNodes = new Set();
    let flushScheduled = false;

    const flushPending = () => {
      flushScheduled = false;
      const loc = currentLocale.value;
      const batch = Array.from(pendingNodes);
      pendingNodes.clear();
      if (batch.includes(appRoot)) {
        sweepSubtree(appRoot, loc);
        return;
      }
      for (const node of batch) {
        if (!node.isConnected) continue;
        sweepSubtree(node, loc);
      }
    };

    const enqueue = (node) => {
      if (!node || !node.isConnected) return;
      pendingNodes.add(node);
      if (!flushScheduled) {
        flushScheduled = true;
        requestAnimationFrame(flushPending);
      }
    };

    const observer = new MutationObserver((mutations) => {
      if (isApplying) return;
      for (const m of mutations) {
        if (m.type === "characterData" || m.type === "attributes") {
          enqueue(m.target);
        } else if (m.type === "childList") {
          for (const added of m.addedNodes) {
            enqueue(added);
          }
        }
      }
    });

    observer.observe(appRoot, {
      childList: true,
      subtree: true,
      characterData: true,
      attributes: true,
      attributeFilter: ["placeholder", "data-placeholder"],
    });

    watch(currentLocale, (newLoc) => {
      pendingNodes.clear();
      requestAnimationFrame(() => sweepSubtree(appRoot, newLoc));
    });
  };

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", start, { once: true });
  } else {
    setTimeout(start, 0);
  }
}
