package com.corp.mcp.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.corp.mcp.entity.*;
import com.corp.mcp.mapper.*;
import com.corp.mcp.service.BpmnWorkflowEngine;
import com.corp.mcp.service.IamMemoryStore;
import com.corp.mcp.service.NotificationService;
import com.corp.mcp.service.UserSessionContext;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@RestController
@RequestMapping("/api/v1/portal")
public class ProcessCenterController {
    private static final DateTimeFormatter DT_MIN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final DateTimeFormatter DT_SEC = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm:ss");

    private final McpOrderMapper orderMapper;
    private final McpServiceMapper mcpMapper;
    private final McpSubscriptionMapper subMapper;
    private final WfTaskLogMapper taskLogMapper;
    private final WfCcRecordMapper ccMapper;
    private final WfApprovalDelegationMapper delegationMapper;
    private final McpAuditLogMapper auditMapper;
    private final BpmnWorkflowEngine workflowEngine;
    private final IamMemoryStore iam;
    private final UserSessionContext sessionContext;
    private final NotificationService notificationService;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.corp.mcp.service.ImWebhookService imWebhookService;

    public ProcessCenterController(McpOrderMapper orderMapper,
                                   McpServiceMapper mcpMapper,
                                   McpSubscriptionMapper subMapper,
                                   WfTaskLogMapper taskLogMapper,
                                   WfCcRecordMapper ccMapper,
                                   WfApprovalDelegationMapper delegationMapper,
                                   McpAuditLogMapper auditMapper,
                                   BpmnWorkflowEngine workflowEngine,
                                   IamMemoryStore iam,
                                   UserSessionContext sessionContext,
                                   NotificationService notificationService) {
        this.orderMapper = orderMapper;
        this.mcpMapper = mcpMapper;
        this.subMapper = subMapper;
        this.taskLogMapper = taskLogMapper;
        this.ccMapper = ccMapper;
        this.delegationMapper = delegationMapper;
        this.auditMapper = auditMapper;
        this.workflowEngine = workflowEngine;
        this.iam = iam;
        this.sessionContext = sessionContext;
        this.notificationService = notificationService;
    }

    @GetMapping("/process-center/transfer-candidates")
    public Map<String, Object> transferCandidates() {
        String me = currentUserId();
        List<Map<String, Object>> items = iam.listUsers().stream()
                .filter(u -> !me.equals(u.get("userId")))
                .filter(u -> "ACTIVE".equalsIgnoreCase(String.valueOf(u.getOrDefault("status", "ACTIVE"))))
                .map(u -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("userId", u.get("userId"));
                    m.put("name", u.get("name"));
                    m.put("empNo", u.get("empNo"));
                    m.put("orgName", u.get("orgName"));
                    m.put("roles", u.get("roles"));
                    return m;
                })
                .toList();
        return Map.of("items", items);
    }

    private String currentUserId() {
        return sessionContext.getCurrentUserId(iam);
    }

    private String currentUserName() {
        return sessionContext.getCurrentUserName(iam);
    }

    private boolean isInitiatedByMe(McpOrder o, String uid, String uname) {
        if (uid.equals(o.getApplicantId())) return true;
        return o.getApplicantName() != null && o.getApplicantName().startsWith(uname);
    }

    private Set<String> currentUserRoles() {
        return sessionContext.getCurrentUserRoles(iam);
    }

    private boolean isDelegationActiveToday(WfApprovalDelegation d) {
        if (!Boolean.TRUE.equals(d.getEnabled())) return false;
        String today = LocalDate.now().toString();
        if (d.getStartAt() != null && !d.getStartAt().isBlank() && today.compareTo(d.getStartAt()) < 0) return false;
        if (d.getEndAt() != null && !d.getEndAt().isBlank() && today.compareTo(d.getEndAt()) > 0) return false;
        return true;
    }

    private boolean isAssignedToMe(McpOrder o, String uid) {
        // 1. Check active delegations granted TO current user within valid date window
        Set<String> effectiveUserIds = new HashSet<>();
        effectiveUserIds.add(uid);
        List<WfApprovalDelegation> received = delegationMapper.selectList(
                new LambdaQueryWrapper<WfApprovalDelegation>()
                        .eq(WfApprovalDelegation::getDelegateeId, uid)
                        .eq(WfApprovalDelegation::getEnabled, true));
        for (WfApprovalDelegation d : received) {
            if (isDelegationActiveToday(d)) {
                effectiveUserIds.add(d.getDelegatorId());
            }
        }

        // 1.5 If explicitly transferred to a specific user, ONLY that user (or their active delegatee) handles it
        if (o.getTransferredToId() != null && !o.getTransferredToId().isBlank()) {
            return effectiveUserIds.contains(o.getTransferredToId());
        }

        // 2. Check BPMN active node assignee (USER or ROLE)
        Map<String, Object> trace = workflowEngine.getTrace(o.getOrderNo());
        Set<String> myRoles = currentUserRoles();
        if (trace != null) {
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> cn = (List<Map<String, Object>>) trace.get("currentNodes");
            if (cn != null && !cn.isEmpty()) {
                for (Map<String, Object> node : cn) {
                    String aType = String.valueOf(node.getOrDefault("assigneeType", "ROLE"));
                    String aVal = String.valueOf(node.getOrDefault("assigneeValue", ""));
                    List<String> targets = Arrays.stream(aVal.split(",")).map(String::trim).filter(s -> !s.isBlank()).toList();
                    if ("USER".equalsIgnoreCase(aType)) {
                        for (String t : targets) if (effectiveUserIds.contains(t)) return true;
                    } else {
                        if (IamMemoryStore.DEFAULT_ADMIN_USER_ID.equals(uid) || myRoles.contains("PLATFORM_ADMIN")) return true;
                        for (String t : targets) if (myRoles.contains(t)) return true;
                    }
                }
                return false;
            }
        }
        // 3. Default non-BPMN orders (e.g. SUBSCRIBE / CHANGE): require ORG_ADMIN or TECH_REVIEWER or PLATFORM_ADMIN role
        return myRoles.contains("ORG_ADMIN") || myRoles.contains("TECH_REVIEWER") || myRoles.contains("PLATFORM_ADMIN");
    }

    private boolean isMyTodo(McpOrder o, String uid, String uname) {
        if (!"PENDING".equals(o.getStatus())) return false;
        String fs = effectiveFlowStatus(o);
        if ("WITHDRAWN".equals(fs) || "VOIDED".equals(fs) || "DRAFT".equals(fs)) return false;
        // Strict SOD-001: own initiated orders NEVER appear in own todo
        if (isInitiatedByMe(o, uid, uname)) return false;
        // Strict approver match: only orders whose current node needs me (or delegated to me)
        return isAssignedToMe(o, uid);
    }

    private String effectiveFlowStatus(McpOrder o) {
        if (o.getFlowStatus() != null && !o.getFlowStatus().isBlank()) return o.getFlowStatus();
        if ("APPROVED".equals(o.getStatus()) || "REJECTED".equals(o.getStatus())) return "COMPLETED";
        return "RUNNING";
    }

    private String flowStatusLabel(String fs) {
        return switch (fs) {
            case "DRAFT" -> "草稿";
            case "WITHDRAWN" -> "撤回";
            case "VOIDED" -> "作废";
            case "COMPLETED" -> "完成";
            default -> "进行中";
        };
    }

    private String processNameOf(String orderType) {
        return switch (String.valueOf(orderType)) {
            case "SUBSCRIBE" -> "MCP 正式授权申请";
            case "PUBLISH_VERIFY" -> "MCP 发布与连通性验证";
            case "MCP_VERSION_PUBLISH" -> "MCP 新版本发布审批";
            case "CHANGE" -> "MCP 服务变更审核";
            case "SKILL_PUBLISH" -> "Skill 上架审批";
            case "SKILL_VERSION_PUBLISH" -> "Skill 新版本发布审批";
            case "CLI_PUBLISH" -> "CLI 工具上架审批";
            case "CLI_VERSION_PUBLISH" -> "CLI 新版本发布审批";
            case "CLI_HITL" -> "CLI 高危命令人工确认 (HITL)";
            case "BUNDLE_PUBLISH" -> "岗位能力包 (vMCP) 发布审批";
            case "CONTRACT_REAPPROVE" -> "MCP 契约变更安全复审";
            case "NET_POLICY" -> "网络开通与外联放行申请";
            default -> "企业能力审批流程";
        };
    }

    private String deptOf(String orgCode) {
        if ("57101".equals(orgCode)) return "浙江中台";
        return "信息技术中心";
    }

    private List<String> readUsers(McpOrder o) {
        return iam.fromJsonStringList(o.getReadUserIdsJson());
    }

    private Map<String, Object> enrichOrder(McpOrder o, String uid, WfCcRecord ccRec, WfTaskLog myLog) {
        McpService mcp = o.getMcpCode() != null ? mcpMapper.selectById(o.getMcpCode()) : null;
        Map<String, Object> trace = workflowEngine.getTrace(o.getOrderNo());
        List<WfTaskLog> logs = taskLogMapper.selectList(
                new LambdaQueryWrapper<WfTaskLog>().eq(WfTaskLog::getOrderNo, o.getOrderNo())
                        .orderByDesc(WfTaskLog::getCreatedAt));

        String procName = processNameOf(o.getOrderType());
        String dept = deptOf(o.getOrgCode());
        String fs = effectiveFlowStatus(o);
        String curNode = "APPROVED".equals(o.getStatus()) ? "已归档结束"
                : "REJECTED".equals(o.getStatus()) ? "已驳回结束"
                : "机构管理员初审";
        List<Map<String, Object>> assignees = new ArrayList<>();
        String targetRole = "TECH_REVIEWER";
        if (trace != null) {
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> cn = (List<Map<String, Object>>) trace.get("currentNodes");
            if (cn != null && !cn.isEmpty()) {
                curNode = String.valueOf(cn.get(0).get("name"));
                String aVal = String.valueOf(cn.get(0).getOrDefault("assigneeValue", "TECH_REVIEWER"));
                targetRole = aVal.split(",")[0].trim();
            }
        }
        if ("PENDING".equals(o.getStatus())) {
            if (o.getTransferredToId() != null && !o.getTransferredToId().isBlank()) {
                assignees.add(Map.of(
                        "userId", o.getTransferredToId(),
                        "name", o.getTransferredToName() != null ? o.getTransferredToName() : o.getTransferredToId(),
                        "role", "转办指定审批人",
                        "dept", ""
                ));
            } else {
                // Resolve real approvers from IAM users, strictly excluding the applicant (SOD-001)
                for (Map<String, Object> u : iam.listUsers()) {
                    String uId = String.valueOf(u.get("userId"));
                    String uName = String.valueOf(u.get("name"));
                    if (uId.equals(o.getApplicantId()) || (o.getApplicantName() != null && o.getApplicantName().startsWith(uName))) {
                        continue;
                    }
                    @SuppressWarnings("unchecked")
                    List<String> uRoles = (List<String>) u.getOrDefault("roles", List.of());
                    boolean matchesNode = trace != null ? uRoles.contains(targetRole)
                            : (uRoles.contains(targetRole) || uRoles.contains("TECH_REVIEWER") || uRoles.contains("ORG_ADMIN") || uRoles.contains("PLATFORM_ADMIN"));
                    if (matchesNode) {
                        String roleLabel = uRoles.contains("TECH_REVIEWER") ? "技术安全审核员"
                                : uRoles.contains("ORG_ADMIN") ? "机构管理员"
                                : uRoles.contains("PLATFORM_ADMIN") ? "平台管理员" : "审批人";
                        assignees.add(Map.of(
                                "userId", uId,
                                "name", uName,
                                "role", roleLabel,
                                "dept", String.valueOf(u.getOrDefault("orgName", ""))
                        ));
                    }
                }
            }
            if (assignees.isEmpty()) {
                assignees.add(Map.of("userId", "u_chengong", "name", "陈工", "role", "技术安全审核员", "dept", "57101 · 浙江中台"));
            }
        } else {
            assignees.add(Map.of("userId", "u_chengong", "name", "陈工", "role", "技术安全审核员", "dept", "57101 · 浙江中台"));
        }

        // Action type label (4.1.3.4 mapping)
        String actionCode = myLog != null ? myLog.getDecision() : o.getStatus();
        String actionLabel = switch (String.valueOf(actionCode)) {
            case "APPROVE", "APPROVED" -> myLog != null ? "已同意" : "通过";
            case "REJECT", "REJECTED" -> myLog != null ? "已驳回" : "驳回";
            case "WITHDRAW" -> "已撤回";
            case "TRANSFER" -> "已转办";
            case "ADD_SIGN" -> "已加签";
            case "COMMUNICATE" -> "已沟通";
            case "VOID" -> "已作废";
            default -> "待审批";
        };

        // Build vertical timeline steps (newest first) + progress %
        List<Map<String, Object>> timeline = new ArrayList<>();
        int totalSteps = 3;
        int doneSteps = 1; // Initiated
        if ("PENDING".equals(o.getStatus()) && "RUNNING".equals(fs)) {
            timeline.add(new LinkedHashMap<>(Map.of(
                    "status", "PENDING",
                    "statusLabel", "待审批",
                    "time", o.getCreatedAt(),
                    "operator", assignees.get(0).get("name"),
                    "role", curNode + " · 待办理",
                    "comment", "等待审批人核验业务场景与安全基线"
            )));
        }
        for (WfTaskLog lg : logs) {
            if ("AUTO_PASS".equals(lg.getDecision()) || "APPROVE".equals(lg.getDecision())) doneSteps++;
            String stLbl = switch (lg.getDecision()) {
                case "APPROVE", "AUTO_PASS" -> "通过";
                case "REJECT", "AUTO_FAIL" -> "驳回";
                case "RESUBMIT" -> "重新提交";
                default -> lg.getDecision();
            };
            timeline.add(new LinkedHashMap<>(Map.of(
                    "status", lg.getDecision(),
                    "statusLabel", stLbl,
                    "time", lg.getCreatedAt() != null ? lg.getCreatedAt().format(DT_SEC) : o.getCreatedAt(),
                    "operator", lg.getAssigneeName() != null ? lg.getAssigneeName() : "系统引擎",
                    "role", lg.getNodeName(),
                    "comment", lg.getComment() != null ? lg.getComment() : ""
            )));
        }
        timeline.add(new LinkedHashMap<>(Map.of(
                "status", "INIT",
                "statusLabel", "发起",
                "time", o.getCreatedAt(),
                "operator", o.getApplicantName(),
                "role", "发起人 · " + dept,
                "comment", o.getReason() != null && !o.getReason().isBlank() ? o.getReason() : ("提交" + procName + " " + o.getOrderNo())
        )));

        if ("APPROVED".equals(o.getStatus())) {
            doneSteps = totalSteps;
        } else if ("PENDING".equals(o.getStatus())) {
            if (doneSteps >= totalSteps) totalSteps = doneSteps + 1;
            doneSteps = Math.min(doneSteps, Math.max(1, totalSteps - 1));
        }
        int pct = "APPROVED".equals(o.getStatus())
                ? 100
                : Math.min(95, Math.round((doneSteps * 100.0f) / totalSteps));

        boolean isUnread = ccRec != null
                ? !Boolean.TRUE.equals(ccRec.getIsRead())
                : !readUsers(o).contains(uid);

        String displayTitle = o.getTitle().contains(o.getOrderNo())
                ? o.getTitle()
                : o.getApplicantName() + "-" + o.getTitle() + "-" + dept + "-" + o.getOrderNo();

        boolean hasApproverAction = logs.stream().anyMatch(l -> "APPROVE".equals(l.getDecision()) || "AUTO_PASS".equals(l.getDecision()));
        boolean firstApproved = Boolean.TRUE.equals(o.getFirstNodeApproved()) || hasApproverAction;
        boolean canWithdraw = "PENDING".equals(o.getStatus()) && "RUNNING".equals(fs) && !firstApproved;
        boolean canVoid = "DRAFT".equals(fs) || "WITHDRAWN".equals(fs);

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("orderNo", o.getOrderNo());
        m.put("orderType", o.getOrderType());
        m.put("processName", procName);
        m.put("title", displayTitle);
        m.put("rawTitle", o.getTitle());
        NetPolicy netPolicy = "NET_POLICY".equals(o.getOrderType()) ? iam.findNetPolicy(o.getMcpCode()) : null;
        m.put("mcpCode", o.getMcpCode());
        m.put("mcpName", netPolicy != null
                ? ((netPolicy.getSystemName() != null && !netPolicy.getSystemName().isBlank() ? netPolicy.getSystemName() : netPolicy.getPolicyNo())
                    + " (" + netPolicy.getTargetPattern() + ")")
                : (mcp != null ? mcp.getNameCn() : o.getMcpCode()));
        if (o.getProbeReportJson() != null) m.put("probeReport", workflowEngine.fromJsonMap(o.getProbeReportJson()));
        m.put("appCode", o.getAppCode());
        m.put("appName", o.getAppCode() != null ? iam.findAppName(o.getAppCode()) : "—");
        m.put("applicantId", o.getApplicantId());
        m.put("applicantName", o.getApplicantName());
        m.put("applicantDept", dept);
        m.put("orgCode", o.getOrgCode());
        m.put("currentNodeName", curNode);
        m.put("assignees", assignees);
        m.put("status", o.getStatus());
        m.put("flowStatus", fs);
        m.put("flowStatusLabel", flowStatusLabel(fs));
        m.put("actionCode", actionCode);
        m.put("actionLabel", actionLabel);
        m.put("reason", o.getReason() != null ? o.getReason() : "");
        m.put("comment", o.getComment() != null ? o.getComment() : "");
        m.put("createdAt", o.getCreatedAt());
        m.put("endedAt", o.getEndedAt() != null ? o.getEndedAt() : ("APPROVED".equals(o.getStatus()) || "REJECTED".equals(o.getStatus()) ? o.getCreatedAt() : "—"));
        m.put("securityLevel", o.getSecurityLevel() != null ? o.getSecurityLevel() : "PUBLIC");
        m.put("isUnread", isUnread);
        m.put("canWithdraw", canWithdraw);
        m.put("canVoid", canVoid);
        m.put("progressDone", doneSteps);
        m.put("progressTotal", totalSteps);
        m.put("progressPct", pct);
        m.put("timeline", timeline);
        m.put("workflowName", trace != null ? trace.get("processName")
                : ("NET_POLICY".equals(o.getOrderType()) ? "网络开通与外联放行审批流"
                : ("CLI_HITL".equals(o.getOrderType()) ? "CLI 高危子命令人工确认 (HITL) 审批流"
                : ("BUNDLE_PUBLISH".equals(o.getOrderType()) ? "平台标准岗位能力包（vMCP）发布审批流"
                : (("CLI_PUBLISH".equals(o.getOrderType()) || "CLI_VERSION_PUBLISH".equals(o.getOrderType()))
                        ? "平台标准 CLI 发布与版本升级审批流" : "正式授权标准两级审批流")))));
        m.put("bpmnXmlSnapshot", trace != null ? trace.get("bpmnXmlSnapshot")
                : ("NET_POLICY".equals(o.getOrderType()) ? BpmnWorkflowEngine.STANDARD_NET_POLICY_BPMN_XML
                : ("CLI_HITL".equals(o.getOrderType()) ? BpmnWorkflowEngine.STANDARD_CLI_HITL_BPMN_XML
                : ("BUNDLE_PUBLISH".equals(o.getOrderType()) ? BpmnWorkflowEngine.STANDARD_BUNDLE_PUBLISH_BPMN_XML
                : (("CLI_PUBLISH".equals(o.getOrderType()) || "CLI_VERSION_PUBLISH".equals(o.getOrderType()))
                        ? BpmnWorkflowEngine.STANDARD_CLI_PUBLISH_BPMN_XML : BpmnWorkflowEngine.STANDARD_SUBSCRIBE_BPMN_XML)))));
        m.put("completedNodeIds", trace != null ? trace.get("completedNodeIds")
                : ("APPROVED".equals(o.getStatus()) ? List.of("StartEvent_1", "Task_OrgReview", "Task_TechReview", "EndEvent_1") : List.of("StartEvent_1")));
        m.put("currentNodeIds", trace != null ? trace.get("currentNodeIds")
                : ("PENDING".equals(o.getStatus()) ? List.of("Task_OrgReview") : List.of()));
        m.put("rejectedNodeIds", trace != null && trace.get("rejectedNodeIds") != null ? trace.get("rejectedNodeIds")
                : ("REJECTED".equals(o.getStatus()) ? List.of("Task_OrgReview") : List.of()));
        if (ccRec != null) {
            m.put("ccId", ccRec.getId());
            m.put("ccFromName", ccRec.getCcFromName());
            m.put("ccAt", ccRec.getCcAt());
        }
        if (myLog != null) {
            m.put("handledNode", myLog.getNodeName());
            m.put("handledBy", myLog.getAssigneeName());
            m.put("handledAt", myLog.getCreatedAt() != null ? myLog.getCreatedAt().format(DT_MIN) : o.getCreatedAt());
        }
        // Structured form sections for P06-C
        if (netPolicy != null) {
            Map<String, Object> npForm = new LinkedHashMap<>();
            npForm.put("policyNo", netPolicy.getPolicyNo());
            npForm.put("systemName", netPolicy.getSystemName());
            npForm.put("targetPattern", netPolicy.getTargetPattern());
            npForm.put("matchType", netPolicy.getMatchType());
            npForm.put("protocol", netPolicy.getProtocol());
            npForm.put("allowedPorts", netPolicy.getAllowedPorts());
            npForm.put("plane", netPolicy.getPlane());
            npForm.put("route", netPolicy.getRoute());
            npForm.put("port", netPolicy.getPort());
            npForm.put("egressRuleId", netPolicy.getEgressRuleId() != null ? netPolicy.getEgressRuleId() : "");
            m.put("formInfo", npForm);
        } else if ("CLI_HITL".equals(o.getOrderType())) {
            Map<String, Object> ctx = workflowEngine.getOrderContext(o.getOrderNo());
            Map<String, Object> hitlForm = new LinkedHashMap<>();
            hitlForm.put("cliCode", ctx.getOrDefault("cliCode", o.getMcpCode()));
            hitlForm.put("commandName", ctx.getOrDefault("commandName", ""));
            hitlForm.put("subcommand", ctx.getOrDefault("subcommand", ""));
            hitlForm.put("maskedArgs", ctx.getOrDefault("maskedArgs", ""));
            hitlForm.put("clientHost", ctx.getOrDefault("clientHost", "ih-wrapper"));
            hitlForm.put("clientCliVersion", ctx.getOrDefault("clientCliVersion", ""));
            hitlForm.put("traceId", ctx.getOrDefault("traceId", ""));
            hitlForm.put("ttlSeconds", ctx.getOrDefault("ttlSeconds", 60));
            hitlForm.put("claimed", Boolean.TRUE.equals(ctx.get("claimed")));
            hitlForm.put("claimedAt", ctx.getOrDefault("claimedAt", ""));
            m.put("formInfo", hitlForm);
        } else {
            m.put("formInfo", Map.of(
                    "invokeMode", mcp != null ? mcp.getInvokeMode() : "REMOTE",
                    "endpoint", mcp != null && mcp.getEndpoint() != null ? mcp.getEndpoint() : "—",
                    "authMode", mcp != null && mcp.getAuthMode() != null ? mcp.getAuthMode() : "OAUTH21_OR_BEARER",
                    "identityMode", mcp != null && mcp.getIdentityMode() != null ? mcp.getIdentityMode() : "OBO_TOKEN_EXCHANGE",
                    "categoryName", mcp != null && mcp.getCategoryName() != null ? mcp.getCategoryName() : "AI 智能与大模型"
            ));
        }
        return m;
    }

    @GetMapping("/process-center/counts")
    public Map<String, Object> counts() {
        String uid = currentUserId();
        String uname = currentUserName();
        List<McpOrder> all = orderMapper.selectList(null);
        long todo = all.stream().filter(o -> isMyTodo(o, uid, uname)).count();
        long todoUnread = all.stream().filter(o -> isMyTodo(o, uid, uname) && !readUsers(o).contains(uid)).count();
        long ccUnread = ccMapper.selectCount(new LambdaQueryWrapper<WfCcRecord>()
                .eq(WfCcRecord::getCcToId, uid).eq(WfCcRecord::getIsRead, false));
        long done = taskLogMapper.selectCount(new LambdaQueryWrapper<WfTaskLog>()
                .eq(WfTaskLog::getAssigneeId, uid)
                .ne(WfTaskLog::getDecision, "RESUBMIT"));
        long initiated = all.stream().filter(o -> isInitiatedByMe(o, uid, uname)).count();
        long delegations = delegationMapper.selectCount(new LambdaQueryWrapper<WfApprovalDelegation>()
                .eq(WfApprovalDelegation::getDelegatorId, uid));
        return Map.of(
                "todo", todo,
                "todoUnread", todoUnread,
                "ccUnread", ccUnread,
                "done", done,
                "initiated", initiated,
                "delegations", delegations
        );
    }

    @GetMapping("/process-center/list")
    public Map<String, Object> list(@RequestParam(defaultValue = "todo") String tab,
                                    @RequestParam(required = false) String readStatus,
                                    @RequestParam(required = false) String q,
                                    @RequestParam(required = false) String orderNo,
                                    @RequestParam(required = false) String processName,
                                    @RequestParam(required = false) String applicant,
                                    @RequestParam(required = false) String dept) {
        String uid = currentUserId();
        String uname = currentUserName();
        List<Map<String, Object>> items = new ArrayList<>();

        if ("cc".equals(tab)) {
            List<WfCcRecord> ccs = ccMapper.selectList(new LambdaQueryWrapper<WfCcRecord>()
                    .eq(WfCcRecord::getCcToId, uid).orderByDesc(WfCcRecord::getCcAt));
            for (WfCcRecord cc : ccs) {
                McpOrder o = orderMapper.selectById(cc.getOrderNo());
                if (o != null) items.add(enrichOrder(o, uid, cc, null));
            }
        } else if ("done".equals(tab)) {
            List<WfTaskLog> logs = taskLogMapper.selectList(new LambdaQueryWrapper<WfTaskLog>()
                    .eq(WfTaskLog::getAssigneeId, uid)
                    .ne(WfTaskLog::getDecision, "RESUBMIT")
                    .orderByDesc(WfTaskLog::getCreatedAt));
            for (WfTaskLog lg : logs) {
                McpOrder o = orderMapper.selectById(lg.getOrderNo());
                if (o != null) items.add(enrichOrder(o, uid, null, lg));
            }
        } else {
            List<McpOrder> all = orderMapper.selectList(new LambdaQueryWrapper<McpOrder>().orderByDesc(McpOrder::getCreatedAt));
            for (McpOrder o : all) {
                if ("todo".equals(tab) && isMyTodo(o, uid, uname)) {
                    items.add(enrichOrder(o, uid, null, null));
                } else if ("initiated".equals(tab) && isInitiatedByMe(o, uid, uname)) {
                    items.add(enrichOrder(o, uid, null, null));
                }
            }
        }

        // Apply filters
        List<Map<String, Object>> filtered = items.stream()
                .filter(it -> {
                    if ("unread".equals(readStatus)) return Boolean.TRUE.equals(it.get("isUnread"));
                    if ("read".equals(readStatus)) return !Boolean.TRUE.equals(it.get("isUnread"));
                    return true;
                })
                .filter(it -> orderNo == null || orderNo.isBlank() || String.valueOf(it.get("orderNo")).toLowerCase().contains(orderNo.toLowerCase()))
                .filter(it -> processName == null || processName.isBlank() || String.valueOf(it.get("processName")).toLowerCase().contains(processName.toLowerCase()))
                .filter(it -> applicant == null || applicant.isBlank() || String.valueOf(it.get("applicantName")).toLowerCase().contains(applicant.toLowerCase()))
                .filter(it -> dept == null || dept.isBlank() || String.valueOf(it.get("applicantDept")).toLowerCase().contains(dept.toLowerCase()))
                .filter(it -> {
                    if (q == null || q.isBlank()) return true;
                    String kw = q.toLowerCase();
                    return String.valueOf(it.get("title")).toLowerCase().contains(kw)
                            || String.valueOf(it.get("orderNo")).toLowerCase().contains(kw)
                            || String.valueOf(it.get("processName")).toLowerCase().contains(kw)
                            || String.valueOf(it.get("applicantName")).toLowerCase().contains(kw);
                })
                .toList();

        return Map.of("items", filtered, "total", filtered.size());
    }

    @PostMapping("/process-center/{orderNo}/read")
    public Map<String, Object> markRead(@PathVariable String orderNo) {
        String uid = currentUserId();
        McpOrder o = orderMapper.selectById(orderNo);
        if (o != null) {
            List<String> readers = readUsers(o);
            if (!readers.contains(uid)) {
                readers.add(uid);
                o.setReadUserIdsJson(iam.toJson(readers));
                orderMapper.updateById(o);
            }
        }
        List<WfCcRecord> ccs = ccMapper.selectList(new LambdaQueryWrapper<WfCcRecord>()
                .eq(WfCcRecord::getOrderNo, orderNo).eq(WfCcRecord::getCcToId, uid));
        for (WfCcRecord c : ccs) {
            c.setIsRead(true);
            ccMapper.updateById(c);
        }
        return Map.of("ok", true);
    }

    @PostMapping("/process-center/{orderNo}/action")
    public ResponseEntity<?> orderAction(@PathVariable String orderNo, @RequestBody Map<String, Object> body) {
        McpOrder o = orderMapper.selectById(orderNo);
        if (o == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "流程单不存在"));
        String action = String.valueOf(body.getOrDefault("action", "APPROVE"));
        String comment = String.valueOf(body.getOrDefault("comment", ""));
        String uid = currentUserId();
        String uname = currentUserName();

        switch (action) {
            case "APPROVE", "REJECT" -> {
                if (isInitiatedByMe(o, uid, uname)) {
                    return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "触发 SOD-001 职责分离：不可审批本人发起的流程单"));
                }
                if (!isAssignedToMe(o, uid)) {
                    return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "当前账号不在该节点的审批人/角色范围内，无权审批"));
                }
                McpService mcp = o.getMcpCode() != null ? mcpMapper.selectById(o.getMcpCode()) : null;
                try {
                    Map<String, Object> wfRes = workflowEngine.advanceUserTask(o, mcp, action, comment, uid, uname, false);
                    if (wfRes != null) {
                        o.setFirstNodeApproved(true);
                        o.setTransferredToId(null);
                        o.setTransferredToName(null);
                        if ("APPROVED".equals(o.getStatus()) || "REJECTED".equals(o.getStatus())) {
                            o.setFlowStatus("COMPLETED");
                            o.setEndedAt(LocalDateTime.now().format(DT_MIN));
                            if ("APPROVED".equals(o.getStatus()) && "SUBSCRIBE".equals(o.getOrderType())) {
                                issueFormalSubscription(o, uid);
                            }
                        }
                        orderMapper.updateById(o);
                        return ResponseEntity.ok(wfRes);
                    }
                } catch (IllegalStateException ex) {
                    return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", ex.getMessage()));
                }

                o.setStatus("APPROVE".equals(action) ? "APPROVED" : "REJECTED");
                o.setFlowStatus("COMPLETED");
                o.setFirstNodeApproved(true);
                o.setEndedAt(LocalDateTime.now().format(DT_MIN));
                o.setComment(comment.isBlank() ? ("APPROVE".equals(action) ? "审核通过" : "已驳回") : comment);
                orderMapper.updateById(o);

                WfTaskLog log = new WfTaskLog();
                log.setTaskId("TSK" + System.currentTimeMillis() % 100000000);
                log.setInstanceId("INST_" + orderNo);
                log.setOrderNo(orderNo);
                log.setNodeId("Task_PortalReview");
                log.setNodeName("流程中心审批");
                log.setNodeType("userTask");
                log.setAssigneeId(uid);
                log.setAssigneeName(uname);
                log.setDecision(action);
                log.setComment(o.getComment());
                log.setCreatedAt(LocalDateTime.now());
                taskLogMapper.insert(log);

                if ("APPROVE".equals(action) && "SUBSCRIBE".equals(o.getOrderType())) {
                    String appCode = o.getAppCode() != null ? o.getAppCode() : "00601001";
                    McpSubscription sub = new McpSubscription();
                    sub.setId("SUB" + System.currentTimeMillis() % 100000000);
                    sub.setMcpCode(o.getMcpCode());
                    sub.setGrantType("FORMAL");
                    sub.setAppCode(appCode);
                    sub.setAppName(iam.findAppName(appCode));
                    sub.setUserId(o.getApplicantId() != null ? o.getApplicantId() : uid);
                    sub.setAllowedToolsJson(o.getAllowedToolsJson());
                    sub.setToken("mcp_live_" + UUID.randomUUID().toString().replace("-", "").substring(0, 20));
                    sub.setExpireAt(LocalDate.now().plusYears(1).toString());
                    sub.setStatus("ACTIVE");
                    subMapper.insert(sub);
                    return ResponseEntity.ok(Map.of("message", "已审批通过，正式访问凭证已自动签发并同步至「我的服务与凭证」"));
                }
                return ResponseEntity.ok(Map.of("message", "APPROVE".equals(action) ? "审批已通过" : "已驳回该流程"));
            }
            case "WITHDRAW" -> {
                if ("REJECTED".equals(o.getStatus())) {
                    return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "已驳回的流程单不可撤销，请修改后直接点击「提交」"));
                }
                long approvedLogCnt = taskLogMapper.selectCount(new LambdaQueryWrapper<WfTaskLog>()
                        .eq(WfTaskLog::getOrderNo, orderNo)
                        .in(WfTaskLog::getDecision, List.of("APPROVE", "AUTO_PASS")));
                if (Boolean.TRUE.equals(o.getFirstNodeApproved()) || approvedLogCnt > 0) {
                    return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "该流程已有节点审批通过，根据规范不可撤销"));
                }
                o.setFlowStatus("WITHDRAWN");
                o.setStatus("PENDING");
                o.setComment(comment.isBlank() ? "申请人已撤销流程单" : comment);
                orderMapper.updateById(o);
                return ResponseEntity.ok(Map.of("message", "流程已撤销，可随时重新提交或作废"));
            }
            case "VOID" -> {
                String fs = effectiveFlowStatus(o);
                if (!"DRAFT".equals(fs) && !"WITHDRAWN".equals(fs)) {
                    return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "仅流程状态为「草稿」或「撤回」时允许作废"));
                }
                o.setFlowStatus("VOIDED");
                o.setStatus("REJECTED");
                o.setEndedAt(LocalDateTime.now().format(DT_MIN));
                orderMapper.updateById(o);
                return ResponseEntity.ok(Map.of("message", "该流程已作废"));
            }
            case "RESUBMIT" -> {
                o.setFlowStatus("RUNNING");
                o.setStatus("PENDING");
                o.setEndedAt(null);
                o.setFirstNodeApproved(false);
                o.setTransferredToId(null);
                o.setTransferredToName(null);
                String note = comment.isBlank() ? "已按驳回意见修改并重新提交" : comment;
                o.setComment(note);
                orderMapper.updateById(o);
                McpService mcp = o.getMcpCode() != null ? mcpMapper.selectById(o.getMcpCode()) : null;
                workflowEngine.resetForResubmit(o, mcp);
                WfTaskLog log = new WfTaskLog();
                log.setTaskId("TSK" + System.currentTimeMillis() % 100000000);
                log.setInstanceId("INST_" + orderNo);
                log.setOrderNo(orderNo);
                log.setNodeId("Task_Resubmit");
                log.setNodeName("重新提交审批");
                log.setNodeType("userTask");
                log.setAssigneeId(uid);
                log.setAssigneeName(uname);
                log.setDecision("RESUBMIT");
                log.setComment(note);
                log.setCreatedAt(LocalDateTime.now());
                taskLogMapper.insert(log);
                return ResponseEntity.ok(Map.of("message", "已重新提交审批，BPMN 流程实例已重置并重新进入待办队列"));
            }
            case "URGE" -> {
                McpAuditLog al = new McpAuditLog();
                al.setTraceId("tr-" + UUID.randomUUID().toString().substring(0, 12));
                al.setMessageId(UUID.randomUUID().toString().replace("-", "").substring(0, 20));
                al.setTime(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
                al.setMcpCode(o.getMcpCode() != null ? o.getMcpCode() : orderNo);
                al.setMcpName(o.getTitle());
                al.setToolName("process:urge");
                al.setCaller(uname);
                al.setAgent("流程中心催办通知");
                al.setLatencyMs(12);
                al.setStatus("200 OK");
                al.setReqSummary("{\"orderNo\":\"" + orderNo + "\"}");
                al.setRespSummary("{\"notified\":true}");
                auditMapper.insert(al);
                String urgeTarget = o.getTransferredToId() != null && !o.getTransferredToId().isBlank()
                        ? o.getTransferredToId() : "u_chengong";
                notificationService.notifyUser(
                        urgeTarget,
                        "审批催办提醒 · " + orderNo,
                        uname + " 催办了流程单「" + o.getTitle() + "」，请尽快处理。",
                        "URGE",
                        orderNo
                );
                return ResponseEntity.ok(Map.of("message", "已向当前节点处理人发送站内信/Webhook 催办提醒，并写入 C06 审计记录"));
            }
            case "TRANSFER" -> {
                String targetId = String.valueOf(body.getOrDefault("targetUserId", "u_chengong"));
                String targetName = String.valueOf(body.getOrDefault("targetUserName", ""));
                if (targetName.isBlank()) {
                    IamUser tu = iam.findUserEntity(targetId);
                    targetName = tu != null ? tu.getName() : targetId;
                }
                if (targetId.equals(o.getApplicantId())) {
                    return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "触发 SOD-001：不可将审批单转办给发起人本人"));
                }
                o.setTransferredToId(targetId);
                o.setTransferredToName(targetName);
                orderMapper.updateById(o);
                WfTaskLog log = new WfTaskLog();
                log.setTaskId("TSK" + System.currentTimeMillis() % 100000000);
                log.setInstanceId("INST_" + orderNo);
                log.setOrderNo(orderNo);
                log.setNodeId("Task_Transfer");
                log.setNodeName("待办转办");
                log.setNodeType("userTask");
                log.setAssigneeId(uid);
                log.setAssigneeName(uname);
                log.setDecision("TRANSFER");
                log.setComment(comment.isBlank() ? ("已转办给 " + targetName) : comment);
                log.setCreatedAt(LocalDateTime.now());
                taskLogMapper.insert(log);
                notificationService.notifyUser(
                        targetId,
                        "收到转办待办 · " + orderNo,
                        uname + " 将流程单「" + o.getTitle() + "」转办给您处理。" + (comment.isBlank() ? "" : (" 说明：" + comment)),
                        "TRANSFER",
                        orderNo
                );
                return ResponseEntity.ok(Map.of("message", "已将该待办真实转办给 " + targetName + "，已从您的待办移出并通知对方"));
            }
            case "CC" -> {
                String targetId = String.valueOf(body.getOrDefault("targetUserId", "u_chengong"));
                String targetName = String.valueOf(body.getOrDefault("targetUserName", "陈工"));
                WfCcRecord cc = new WfCcRecord();
                cc.setId("CC" + System.currentTimeMillis() % 100000000);
                cc.setOrderNo(orderNo);
                cc.setCcFromId(uid);
                cc.setCcFromName(uname);
                cc.setCcToId(targetId);
                cc.setCcToName(targetName);
                cc.setIsRead(false);
                cc.setCcAt(LocalDateTime.now().format(DT_MIN));
                ccMapper.insert(cc);
                notificationService.notifyUser(
                        targetId,
                        "收到流程抄送 · " + orderNo,
                        uname + " 向您抄送了流程单「" + o.getTitle() + "」。",
                        "CC",
                        orderNo
                );
                return ResponseEntity.ok(Map.of("message", "已抄送给 " + targetName));
            }
            case "SET_SECURITY_LEVEL" -> {
                String lvl = String.valueOf(body.getOrDefault("securityLevel", "PUBLIC"));
                o.setSecurityLevel(lvl);
                orderMapper.updateById(o);
                return ResponseEntity.ok(Map.of("message", "单据密级已更新为 " + lvl));
            }
            default -> {
                return ResponseEntity.badRequest().body(Map.of("message", "不支持的操作类型: " + action));
            }
        }
    }

    @PostMapping("/process-center/batch-action")
    public Map<String, Object> batchAction(@RequestBody Map<String, Object> body) {
        @SuppressWarnings("unchecked")
        List<String> orderNos = (List<String>) body.getOrDefault("orderNos", List.of());
        String action = String.valueOf(body.getOrDefault("action", "APPROVE"));
        String customComment = body.get("comment") != null ? String.valueOf(body.get("comment")).trim() : "";
        int ok = 0;
        for (String no : orderNos) {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("action", action);
            payload.put("comment", !customComment.isBlank() ? customComment
                    : ("批量" + ("APPROVE".equals(action) ? "通过" : "REJECT".equals(action) ? "驳回" : "转办")));
            if (body.get("targetUserId") != null) payload.put("targetUserId", body.get("targetUserId"));
            if (body.get("targetUserName") != null) payload.put("targetUserName", body.get("targetUserName"));
            ResponseEntity<?> r = orderAction(no, payload);
            if (r.getStatusCode().is2xxSuccessful()) ok++;
        }
        return Map.of("processed", ok, "message", "已批量处理 " + ok + " 条审批事项");
    }

    @GetMapping("/process-center/delegations")
    public Map<String, Object> listDelegations() {
        List<WfApprovalDelegation> list = delegationMapper.selectList(
                new LambdaQueryWrapper<WfApprovalDelegation>()
                        .eq(WfApprovalDelegation::getDelegatorId, currentUserId())
                        .orderByDesc(WfApprovalDelegation::getCreatedAt));
        return Map.of("items", list);
    }

    @PostMapping("/process-center/delegations")
    public ResponseEntity<?> createDelegation(@RequestBody Map<String, Object> body) {
        String delegatorId = currentUserId();
        String delegateeId = String.valueOf(body.getOrDefault("delegateeId", "u_chengong"));
        if (delegatorId.equals(delegateeId)) {
            return ResponseEntity.badRequest().body(Map.of("message", "不可将审批权限委托给本人"));
        }
        long reverseCnt = delegationMapper.selectCount(new LambdaQueryWrapper<WfApprovalDelegation>()
                .eq(WfApprovalDelegation::getDelegatorId, delegateeId)
                .eq(WfApprovalDelegation::getDelegateeId, delegatorId)
                .eq(WfApprovalDelegation::getEnabled, true));
        if (reverseCnt > 0) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "检测到环形委托冲突：对方已将审批委托给您，不可互为委托人"));
        }
        String startAt = String.valueOf(body.getOrDefault("startAt", LocalDate.now().toString()));
        String endAt = String.valueOf(body.getOrDefault("endAt", LocalDate.now().plusDays(7).toString()));
        if (startAt.compareTo(endAt) > 0) {
            return ResponseEntity.badRequest().body(Map.of("message", "委托结束日期不能早于开始日期"));
        }
        WfApprovalDelegation d = new WfApprovalDelegation();
        d.setId("DLG" + System.currentTimeMillis() % 100000000);
        d.setName(String.valueOf(body.getOrDefault("name", "临时审批代理")));
        d.setDelegatorId(delegatorId);
        d.setDelegatorName(currentUserName());
        d.setDelegateeId(delegateeId);
        d.setDelegateeName(String.valueOf(body.getOrDefault("delegateeName", "陈工")));
        d.setDelegateType(String.valueOf(body.getOrDefault("delegateType", "ALL")));
        d.setScopeTypesJson(iam.toJson(body.getOrDefault("scopeTypes", List.of("ALL"))));
        d.setStartAt(startAt);
        d.setEndAt(endAt);
        d.setEnabled(body.get("enabled") == null || Boolean.TRUE.equals(body.get("enabled")));
        d.setDescription(String.valueOf(body.getOrDefault("description", "")));
        d.setCreatedAt(LocalDateTime.now().format(DT_MIN));
        delegationMapper.insert(d);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("delegation", d, "message", "审批委托「" + d.getName() + "」已创建并生效"));
    }

    private void issueFormalSubscription(McpOrder o, String fallbackUid) {
        String appCode = o.getAppCode() != null ? o.getAppCode() : "00601001";
        McpSubscription sub = new McpSubscription();
        sub.setId("SUB" + System.currentTimeMillis() % 100000000);
        sub.setMcpCode(o.getMcpCode());
        sub.setGrantType("FORMAL");
        sub.setAppCode(appCode);
        sub.setAppName(iam.findAppName(appCode));
        sub.setUserId(o.getApplicantId() != null ? o.getApplicantId() : fallbackUid);
        sub.setAllowedToolsJson(o.getAllowedToolsJson());
        sub.setToken("mcp_live_" + UUID.randomUUID().toString().replace("-", "").substring(0, 20));
        sub.setExpireAt(LocalDate.now().plusYears(1).toString());
        sub.setStatus("ACTIVE");
        subMapper.insert(sub);
    }

    @PostMapping("/process-center/delegations/{id}/toggle")
    public ResponseEntity<?> toggleDelegation(@PathVariable String id) {
        WfApprovalDelegation d = delegationMapper.selectById(id);
        if (d == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "委托规则不存在"));
        boolean next = !Boolean.TRUE.equals(d.getEnabled());
        d.setEnabled(next);
        delegationMapper.updateById(d);
        return ResponseEntity.ok(Map.of("delegation", d, "message", "委托规则已" + (next ? "启动" : "禁用")));
    }

    @DeleteMapping("/process-center/delegations/{id}")
    public Map<String, Object> deleteDelegation(@PathVariable String id) {
        delegationMapper.deleteById(id);
        return Map.of("message", "已删除委托规则");
    }

    @GetMapping("/process-center/order/{orderNo}")
    public ResponseEntity<?> getOrderDetail(@PathVariable String orderNo) {
        McpOrder o = orderMapper.selectById(orderNo);
        if (o == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "审批工单不存在: " + orderNo));
        }
        String uid = currentUserId();
        String uname = currentUserName();
        Map<String, Object> enriched = new LinkedHashMap<>(enrichOrder(o, uid, null, null));
        boolean selfApplicant = isInitiatedByMe(o, uid, uname);
        boolean assigned = isAssignedToMe(o, uid);
        boolean isPending = "PENDING".equals(o.getStatus())
                && !"WITHDRAWN".equals(effectiveFlowStatus(o))
                && !"VOIDED".equals(effectiveFlowStatus(o));
        boolean canApprove = isPending && !selfApplicant && assigned;

        enriched.put("currentUserId", uid);
        enriched.put("currentUserName", uname);
        enriched.put("isSelfApplicant", selfApplicant);
        enriched.put("isAssignedToMe", assigned);
        enriched.put("canApprove", canApprove);
        if (isPending && selfApplicant) {
            enriched.put("sodBlockedReason", "触发 SOD-001 职责分离红线：禁止申请人自批本人发起的工单");
        } else if (isPending && !assigned) {
            enriched.put("sodBlockedReason", "当前账号不在该 BPMN 节点的审批角色/候选人范围内");
        } else {
            enriched.put("sodBlockedReason", "");
        }

        // Build clean ordered BPMN UserTask steps for Mobile H5 Stepper
        List<Map<String, Object>> steps = new ArrayList<>();
        String xml = String.valueOf(enriched.getOrDefault("bpmnXmlSnapshot", ""));
        BpmnWorkflowEngine.BpmnGraph graph = workflowEngine.parseXml(xml);
        @SuppressWarnings("unchecked")
        List<String> doneIds = (List<String>) enriched.getOrDefault("completedNodeIds", List.of());
        @SuppressWarnings("unchecked")
        List<String> curIds = (List<String>) enriched.getOrDefault("currentNodeIds", List.of());
        @SuppressWarnings("unchecked")
        List<String> rejIds = (List<String>) enriched.getOrDefault("rejectedNodeIds", List.of());
        for (BpmnWorkflowEngine.BpmnNode n : graph.nodes.values()) {
            if ("UserTask".equals(n.type) || "EndEvent".equals(n.type)) {
                String st = rejIds.contains(n.id) ? "REJECTED"
                        : curIds.contains(n.id) ? "CURRENT"
                        : doneIds.contains(n.id) ? "DONE" : "PENDING";
                steps.add(Map.of(
                        "id", n.id,
                        "name", n.name != null ? n.name : n.id,
                        "type", n.type,
                        "status", st
                ));
            }
        }
        enriched.put("bpmnSteps", steps);
        if (imWebhookService != null) {
            enriched.put("imNotifyLogs", imWebhookService.listLogs(null, orderNo, 10));
        } else {
            enriched.put("imNotifyLogs", List.of());
        }
        return ResponseEntity.ok(Map.of("order", enriched));
    }

    @GetMapping("/users/{userId}/card")
    public Map<String, Object> userCard(@PathVariable String userId) {
        IamUser u = iam.findUserEntity(userId);
        if (u != null) {
            return Map.of(
                    "userId", u.getUserId(),
                    "name", u.getName(),
                    "account", u.getMaster4aId(),
                    "email", u.getEmail(),
                    "orgName", u.getOrgName(),
                    "phoneMasked", u.getPhoneMasked(),
                    "signature", "专注企业级 MCP 与 Skill 能力治理（只读）"
            );
        }
        return Map.of(
                "userId", userId,
                "name", currentUserName(),
                "account", "zhangwei",
                "email", "zhangwei@corp.internal",
                "orgName", "00601 · 信息技术中心",
                "phoneMasked", "138****8001",
                "signature", "专注企业级 MCP 与 Skill 能力治理（只读）"
        );
    }
}
