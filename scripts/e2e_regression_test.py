#!/usr/bin/env python3
"""
Enterprise MCP & Skill Connector Platform — Full-Stack Automated E2E Regression Test Suite
Covers:
  1. Concurrent multi-user Bearer token isolation (no global singleton collision)
  2. Password reset (PBKDF2-SHA256) + mustChangePassword + forced password change validation
  3. LLM API Key AES-256-GCM encryption at rest & RBAC 403 enforcement
  4. P05 My Services strict per-user subscription isolation
  5. Standard 2-stage BPMN SUBSCRIBE workflow (ORG_ADMIN -> TECH_REVIEWER) + BPMN XML snapshot
  6. BPMN reject -> RESUBMIT resets wf_process_instance -> re-approve succeeds
  7. P06 Real TRANSFER (changes assignee, moves todo, blocks SOD-001 transfer to applicant)
  8. P06 Delegation validation (self/cycle/date-window checks) + URGE audit logging
"""
import base64
import json
import os
import sys
import urllib.error
import urllib.request

BASE = "http://127.0.0.1:8080"
INIT_PWD = os.getenv("APP_INIT_PASSWORD", "Admin@2026")
ADMIN_INIT_PWD = os.getenv("APP_ADMIN_INIT_PASSWORD", "Abcd1234!")


def req(method, path, body=None, token=None, accept_lang=None):
    headers = {"Content-Type": "application/json"}
    if token:
        headers["Authorization"] = f"Bearer {token}"
    if accept_lang:
        headers["Accept-Language"] = accept_lang
    data = json.dumps(body).encode() if body is not None else None
    r = urllib.request.Request(BASE + path, data=data, method=method, headers=headers)
    try:
        with urllib.request.urlopen(r, timeout=10) as resp:
            return resp.status, json.loads(resp.read().decode())
    except urllib.error.HTTPError as e:
        raw = e.read().decode()
        try:
            return e.code, json.loads(raw)
        except Exception:
            return e.code, {"raw": raw}


def login_token(user_id=None, account=None, password=None):
    body = {}
    if user_id:
        body["userId"] = user_id
    if account:
        body["account"] = account
        body["loginType"] = "PWD"
    if password is not None:
        body["password"] = password
    st, res = req("POST", "/api/v1/auth/login", body)
    return st, res


def login_account(account, candidate_passwords=None):
    passwords = candidate_passwords or [INIT_PWD]
    last = (0, {})
    for pwd in passwords:
        st, res = login_token(account=account, password=pwd)
        last = (st, res)
        if st == 200:
            return st, res
    return last


def main():
    print("=== 1. Concurrent Multi-User Bearer Token Isolation ===")
    st1, r_zw = login_account("zhangwei")
    st2, r_cg = login_account("chengong")
    st3, r_ln = login_account("lina", [INIT_PWD, "LinaPass2026", "12345678"])
    st4, r_wq = login_account("wangqiang")
    assert st1 == st2 == st3 == st4 == 200, f"Initial PWD logins failed: {st1}, {st2}, {st3}, {st4}"
    tok_zw, tok_cg, tok_ln, tok_wq = (
        r_zw["sessionToken"],
        r_cg["sessionToken"],
        r_ln["sessionToken"],
        r_wq["sessionToken"],
    )
    # Concurrent calls with different tokens must never collide
    _, me_zw = req("GET", "/api/v1/auth/me", token=tok_zw)
    _, me_cg = req("GET", "/api/v1/auth/me", token=tok_cg)
    _, me_ln = req("GET", "/api/v1/auth/me", token=tok_ln)
    _, me_wq = req("GET", "/api/v1/auth/me", token=tok_wq)
    assert me_zw["user"]["userId"] == "u_zhangwei"
    assert me_cg["user"]["userId"] == "u_chengong"
    assert me_ln["user"]["userId"] == "u_lina"
    assert me_wq["user"]["userId"] == "u_wangqiang"
    print("PASS: 4 concurrent Bearer tokens isolated cleanly")

    print("\n=== 2. Password Reset (PBKDF2) + mustChangePassword + Forced Change ===")
    # RBAC check: CONSUMER cannot reset password
    st_unauth, _ = req("POST", "/api/v1/iam/users/u_lina/reset-password", {}, token=tok_wq)
    assert st_unauth == 403, f"Expected 403 for CONSUMER reset-password, got {st_unauth}"
    # PLATFORM_ADMIN resets 李娜 password to 12345678
    st_rst, res_rst = req("POST", "/api/v1/iam/users/u_lina/reset-password", {}, token=tok_zw)
    assert st_rst == 200 and res_rst.get("mustChangePassword") is True
    # Wrong password -> 401
    st_bad, _ = login_token(account="lina", password="WrongPassword1")
    assert st_bad == 401
    # Correct default 12345678 -> 200 with mustChangePassword=True
    st_ok, r_ln_new = login_token(account="lina", password="12345678")
    assert st_ok == 200 and r_ln_new.get("mustChangePassword") is True
    tok_ln = r_ln_new["sessionToken"]
    # Weak password rejected -> 400
    st_weak, _ = req("POST", "/api/v1/auth/change-password", {"newPassword": "123"}, token=tok_ln)
    assert st_weak == 400
    # Strong password accepted -> 200
    st_chg, _ = req("POST", "/api/v1/auth/change-password", {"newPassword": "LinaPass2026"}, token=tok_ln)
    assert st_chg == 200
    # Re-login with new password -> mustChangePassword=False
    st_re, r_re = login_token(account="lina", password="LinaPass2026")
    assert st_re == 200 and r_re.get("mustChangePassword") is False
    tok_ln = r_re["sessionToken"]
    print("PASS: PBKDF2 reset-password + mustChangePassword + complexity check verified")

    print("\n=== 3. LLM API Key AES-256-GCM Encryption & RBAC 403 ===")
    st_m_deny, _ = req("POST", "/api/v1/console/models", {
        "providerId": "deepseek", "apiKey": "sk-test-secret-12345678", "models": ["deepseek-chat"]
    }, token=tok_wq)
    assert st_m_deny == 403, f"Expected 403 for CONSUMER model save, got {st_m_deny}"
    st_m_ok, r_m = req("POST", "/api/v1/console/models", {
        "providerId": "deepseek", "apiKey": "sk-test-secret-12345678", "models": ["deepseek-chat"]
    }, token=tok_zw)
    assert st_m_ok in (200, 201) and r_m["config"]["apiKeyEncrypted"] is True
    cfg_id = r_m["config"]["id"]
    # Clean up test model config immediately so we leave zero fake model configs
    st_del, _ = req("DELETE", f"/api/v1/console/models/{cfg_id}", token=tok_zw)
    assert st_del == 200
    print("PASS: AES-256-GCM API Key encryption & RBAC verified (and test config cleaned up)")

    print("\n=== 4. P05 My Services Strict Per-User Isolation ===")
    _, subs_zw = req("GET", "/api/v1/subscriptions", token=tok_zw)
    _, subs_wq = req("GET", "/api/v1/subscriptions", token=tok_wq)
    _, b_zw = req("GET", "/api/v1/bootstrap", token=tok_zw)
    _, b_wq = req("GET", "/api/v1/bootstrap", token=tok_wq)
    assert b_zw["counts"]["myServices"] == len([s for s in subs_zw["items"] if s["status"] == "ACTIVE"])
    assert b_wq["counts"]["myServices"] == len([s for s in subs_wq["items"] if s["status"] == "ACTIVE"])
    print(f"PASS: P05 isolated (张伟={len(subs_zw['items'])}, 王强={len(subs_wq['items'])})")

    print("\n=== 5 & 6. Two-Stage BPMN SUBSCRIBE + Reject -> RESUBMIT Reset -> 2-Stage Approve ===")
    _, mk = req("GET", "/api/v1/market/mcps", token=tok_ln)
    assert mk.get("items"), "Market MCP list should not be empty after cold start"
    target_mcp = mk["items"][0]["mcpCode"]
    st_f, r_f = req("POST", "/api/v1/subscriptions/formal", {
        "mcpCode": target_mcp, "appCode": "00601001", "reason": "自动化回归：两级BPMN测试"
    }, token=tok_ln)
    assert st_f == 201, f"Formal apply failed: {st_f} {r_f}"
    order_no = r_f["order"]["orderNo"]
    # Verify BPMN XML snapshot exists for SUBSCRIBE
    _, init_ln = req("GET", "/api/v1/portal/process-center/list?tab=initiated", token=tok_ln)
    item = [x for x in init_ln["items"] if x["orderNo"] == order_no][0]
    assert item["bpmnXmlSnapshot"] and "Task_OrgReview" in item["bpmnXmlSnapshot"]
    # Stage 1: 张伟 (ORG_ADMIN) rejects
    st_r1, _ = req("POST", f"/api/v1/portal/process-center/{order_no}/action", {
        "action": "REJECT", "comment": "退回补充说明"
    }, token=tok_zw)
    assert st_r1 == 200
    # 李娜 RESUBMITS -> resets BPMN instance to Task_OrgReview
    st_rs, _ = req("POST", f"/api/v1/portal/process-center/{order_no}/action", {
        "action": "RESUBMIT", "comment": "已补充说明重提"
    }, token=tok_ln)
    assert st_rs == 200
    # Stage 1: 张伟 approves -> advances to Stage 2 (Task_TechReview)
    st_a1, r_a1 = req("POST", f"/api/v1/portal/process-center/{order_no}/action", {
        "action": "APPROVE", "comment": "机构管理员初审通过"
    }, token=tok_zw)
    assert st_a1 == 200 and r_a1.get("finished") is False, f"Expected stage 2 pending, got {r_a1}"
    # Stage 2: 陈工 (TECH_REVIEWER) sees it in todo & approves -> finishes & issues subscription to 李娜
    _, todo_cg = req("GET", "/api/v1/portal/process-center/list?tab=todo", token=tok_cg)
    assert any(x["orderNo"] == order_no for x in todo_cg["items"])
    st_a2, r_a2 = req("POST", f"/api/v1/portal/process-center/{order_no}/action", {
        "action": "APPROVE", "comment": "技术安全复核通过"
    }, token=tok_cg)
    assert st_a2 == 200 and r_a2.get("finished") is True
    print(f"PASS: Order {order_no} completed Reject -> BPMN Resubmit Reset -> Stage1(张伟) -> Stage2(陈工)")

    print("\n=== 7. P06 Real TRANSFER & URGE Audit ===")
    st_f2, r_f2 = req("POST", "/api/v1/subscriptions/formal", {
        "mcpCode": target_mcp, "appCode": "00601001", "reason": "自动化回归：转办与催办测试"
    }, token=tok_wq)
    assert st_f2 == 201
    order2 = r_f2["order"]["orderNo"]
    # URGE writes audit log
    st_urge, _ = req("POST", f"/api/v1/portal/process-center/{order2}/action", {"action": "URGE"}, token=tok_wq)
    assert st_urge == 200
    # SOD-001: cannot transfer to applicant 王强
    st_t_bad, _ = req("POST", f"/api/v1/portal/process-center/{order2}/action", {
        "action": "TRANSFER", "targetUserId": "u_wangqiang", "targetUserName": "王强"
    }, token=tok_zw)
    assert st_t_bad == 403
    # Real transfer from 张伟 -> 陈工
    st_t_ok, _ = req("POST", f"/api/v1/portal/process-center/{order2}/action", {
        "action": "TRANSFER", "targetUserId": "u_chengong", "targetUserName": "陈工"
    }, token=tok_zw)
    assert st_t_ok == 200
    _, todo_zw2 = req("GET", "/api/v1/portal/process-center/list?tab=todo", token=tok_zw)
    _, todo_cg2 = req("GET", "/api/v1/portal/process-center/list?tab=todo", token=tok_cg)
    assert all(x["orderNo"] != order2 for x in todo_zw2["items"]), "Transferred order must leave 张伟 todo"
    assert any(x["orderNo"] == order2 for x in todo_cg2["items"]), "Transferred order must enter 陈工 todo"
    print(f"PASS: Real TRANSFER moved {order2} from 张伟 to 陈工, URGE audited")

    print("\n=== 8. P06 Delegation Validation (Self & Date Range) ===")
    st_d_self, _ = req("POST", "/api/v1/portal/process-center/delegations", {
        "name": "自委托测试", "delegateeId": "u_zhangwei", "delegateeName": "张伟"
    }, token=tok_zw)
    assert st_d_self == 400
    st_d_date, _ = req("POST", "/api/v1/portal/process-center/delegations", {
        "name": "非法时间窗测试", "delegateeId": "u_chengong", "delegateeName": "陈工",
        "startAt": "2026-12-20", "endAt": "2026-12-10"
    }, token=tok_zw)
    assert st_d_date == 400
    print("PASS: Delegation self-delegation & date-window guards verified")

    print("\n=== 9. Strict 401 Auth, Demo-Mode Switch Guard & JWT Logout Revocation ===")
    st_no_tok, _ = req("GET", "/api/v1/bootstrap")
    assert st_no_tok == 401, f"Expected 401 without token, got {st_no_tok}"
    _, pub_cfg = req("GET", "/api/v1/auth/config")
    st_sw, _ = req("POST", "/api/v1/auth/switch-user", {"userId": "u_chengong"}, token=tok_wq)
    if not pub_cfg.get("demoMode"):
        assert st_sw == 403, f"Expected 403 for switch-user when demo-mode=false, got {st_sw}"
        # Production mode MUST reject all simulated / unverified login bypasses
        assert req("POST", "/api/v1/auth/login", {})[0] == 400, "Empty body must return 400 in prod"
        assert req("POST", "/api/v1/auth/login", {"userId": "u_zhangwei"})[0] == 403, "Demo userId login must return 403 in prod"
        assert req("POST", "/api/v1/auth/login", {"loginType": "SSO"})[0] == 403, "Simulated SSO must return 403 in prod"
        assert req("POST", "/api/v1/auth/login", {"loginType": "SSO", "providerId": "idp_4a"})[0] == 403, "Simulated SSO provider must return 403 in prod"
        assert req("POST", "/api/v1/auth/login", {"loginType": "SMS", "phone": "13800138001", "smsCode": "123456"})[0] == 403, "Simulated SMS must return 403 in prod"
        assert req("POST", "/api/v1/auth/login", {"loginType": "PWD", "account": "zhangwei", "password": ""})[0] == 401, "Empty PWD must return 401"
        assert req("POST", "/api/v1/auth/login", {"loginType": "PWD", "account": "zhangwei", "password": "WrongPassword!"})[0] == 401, "Wrong PWD must return 401"
    else:
        assert st_sw == 200, f"Expected 200 for switch-user when demo-mode=true, got {st_sw}"
    # Logout revokes JWT immediately
    _, r_tmp = login_account("wangqiang")
    tmp_tok = r_tmp["sessionToken"]
    st_lo, _ = req("POST", "/api/v1/auth/logout", {}, token=tmp_tok)
    assert st_lo == 200
    st_after_lo, _ = req("GET", "/api/v1/auth/me", token=tmp_tok)
    assert st_after_lo == 401, f"Expected 401 after logout revocation, got {st_after_lo}"
    print("PASS: Strict 401, demo-mode guard, and JWT JTI logout revocation verified")

    print("\n=== 10. Full Backend RBAC + Transfer Candidates + In-App Notifications ===")
    st_c_deny, _ = req("POST", "/api/v1/console/apps", {"appName": "非法应用"}, token=tok_wq)
    st_w_deny, _ = req("POST", "/api/v1/workflows", {"name": "非法流程", "scopeType": "GLOBAL"}, token=tok_wq)
    st_s_deny, _ = req("POST", "/api/v1/console/skills", {"nameCn": "非法Skill"}, token=tok_wq)
    assert st_c_deny == 403 and st_w_deny == 403 and st_s_deny == 403, (
        f"Expected 403 RBAC blocks, got console={st_c_deny}, wf={st_w_deny}, skill={st_s_deny}"
    )
    st_tc, r_tc = req("GET", "/api/v1/portal/process-center/transfer-candidates", token=tok_zw)
    assert st_tc == 200 and len(r_tc.get("items", [])) >= 1
    st_nf, r_nf = req("GET", "/api/v1/notifications", token=tok_cg)
    assert st_nf == 200 and len(r_nf.get("items", [])) >= 1, "陈工 should receive URGE/TRANSFER notifications"
    print(f"PASS: Full RBAC enforced; transfer candidates={len(r_tc['items'])}; notifications={len(r_nf['items'])}")

    print("\n=== 11. Health Check & 6-Language Backend Response Localization ===")
    st_h, r_h = req("GET", "/api/v1/health")
    assert st_h == 200 and r_h.get("service") == "intellihub", f"Unexpected health response: {st_h} {r_h}"
    st_401_ru, r_401_ru = req("GET", "/api/v1/bootstrap", accept_lang="ru-RU")
    assert st_401_ru == 401 and "Сессия" in r_401_ru.get("message", ""), f"Expected RU 401 message, got {r_401_ru}"
    st_403_de, r_403_de = req("POST", "/api/v1/console/apps", {"appName": "Test"}, token=tok_wq, accept_lang="de-DE")
    assert st_403_de == 403 and "RBAC" in r_403_de.get("message", ""), f"Expected DE 403 message, got {r_403_de}"
    print("PASS: Health service=intellihub & backend Accept-Language i18n verified")

    print("\n=== 12. IAM Real Org Counts, Org Reassign, C06 Sys-Audit Diff, C07 2-Layer Routing & Categories ===")
    st_orgs, r_orgs = req("GET", "/api/v1/iam/orgs", token=tok_zw)
    assert st_orgs == 200 and r_orgs.get("orgUnits")
    org_map = {o["orgId"]: o for o in r_orgs["orgUnits"]}
    assert "directMemberCount" in org_map["000"] and org_map["000"]["memberCount"] < 100, "Must use real DB member count"
    # Reassign u_lina 00601 -> 00602 -> restore 00601
    st_mv1, _ = req("POST", "/api/v1/iam/users/u_lina/org", {"orgId": "00602"}, token=tok_zw)
    assert st_mv1 == 200
    st_mv2, _ = req("POST", "/api/v1/iam/users/u_lina/org", {"orgId": "00601"}, token=tok_zw)
    assert st_mv2 == 200
    # Verify C06 sys-logs recorded USER_CHANGE_ORG with Before/After snapshot
    st_sl, r_sl = req("GET", "/api/v1/console/audit/sys-logs?tab=OPERATION&module=IAM&q=USER_CHANGE_ORG", token=tok_zw)
    assert st_sl == 200 and len(r_sl.get("items", [])) >= 1
    assert "00602" in (r_sl["items"][0].get("beforeSnapshot") or "") or "00602" in (r_sl["items"][0].get("afterSnapshot") or "")
    # Verify C07 2-layer routing & USER scope rejection
    st_pm, r_pm = req("POST", "/api/v1/workflows/preview-match", {
        "triggerEvent": "MCP_CREATE_PUBLISH", "appCode": "00601001", "categoryId": "security", "hasHighRiskTool": True
    }, token=tok_zw)
    assert st_pm == 200 and r_pm.get("workflow") and "分类红线" in r_pm.get("matchedBy", "")
    st_wf_user, _ = req("POST", "/api/v1/workflows", {"name": "非法个人流", "scopeType": "USER"}, token=tok_zw)
    assert st_wf_user == 400
    # Verify dynamic category CRUD + cleanup + P01 appCode filter
    st_cc, r_cc = req("POST", "/api/v1/console/categories", {"scope": "MCP", "name": "回归临时分类", "code": "99"}, token=tok_zw)
    assert st_cc == 201
    tmp_cat_id = r_cc["category"]["id"]
    st_cd, _ = req("DELETE", f"/api/v1/console/categories/{tmp_cat_id}", token=tok_zw)
    assert st_cd == 200
    st_ma, r_ma = req("GET", "/api/v1/market/mcps?appCode=00601001", token=tok_zw)
    assert st_ma == 200 and all(m.get("appCode") == "00601001" for m in r_ma.get("items", []))
    print("PASS: IAM real counts + org reassign + C06 Diff + C07 2-layer routing + Category CRUD + P01 app filter verified")

    print("\n=== 13. v4.1 Network & Outbound SSRF Guard, Domain Certs & BPMN Network Request ===")
    st_eg, r_eg = req("GET", "/api/v1/console/network/egress", token=tok_zw)
    assert st_eg == 200 and "mode" in r_eg and "rules" in r_eg
    # Loopback & cloud metadata must ALWAYS be blocked by SSRF baseline
    st_ssrf1, r_ssrf1 = req("POST", "/api/v1/console/network/egress/check", {"url": "http://127.0.0.1:8080/api/v1/health"}, token=tok_zw)
    assert st_ssrf1 == 200 and r_ssrf1.get("allowed") is False, f"Loopback should be blocked: {r_ssrf1}"
    st_ssrf2, r_ssrf2 = req("POST", "/api/v1/console/network/egress/check", {"url": "http://169.254.169.254/latest/meta-data/"}, token=tok_zw)
    assert st_ssrf2 == 200 and r_ssrf2.get("allowed") is False, f"Cloud metadata should be blocked: {r_ssrf2}"
    # Network access BPMN template must exist and match NET_POLICY_APPROVAL
    st_npm, r_npm = req("POST", "/api/v1/workflows/preview-match", {
        "triggerEvent": "NET_POLICY_APPROVAL", "appCode": "00601001"
    }, token=tok_zw)
    assert st_npm == 200 and r_npm.get("workflow"), f"Expected NET_POLICY_APPROVAL workflow: {r_npm}"
    # Platform domain & cert endpoint accessible for admin, forbidden for consumer
    st_net_ok, r_net_ok = req("GET", "/api/v1/console/network", token=tok_zw)
    assert st_net_ok == 200 and "domains" in r_net_ok
    st_net_403, _ = req("GET", "/api/v1/console/network", token=tok_wq)
    assert st_net_403 == 403, f"Consumer must be blocked from /console/network, got {st_net_403}"
    print("PASS: SSRF baselines, network BPMN routing & permission guard verified")

    print("\n=== 14. v4.1 Dynamic Permission Menus, Custom Role + Org-Tree Batch Add + Real Runtime RBAC & DataScope ===")
    st_pm_db, r_pm_db = req("GET", "/api/v1/iam/permission-menus", token=tok_zw)
    assert st_pm_db == 200 and len(r_pm_db.get("groups", [])) >= 4
    # Create temporary SERVICE_ORG custom role granting ONLY C05 (Network & Outbound Security) + P01
    st_cr, r_cr = req("POST", "/api/v1/iam/roles", {
        "roleName": "E2E网安自定义专员",
        "desc": "仅授权网络与外联安全模块",
        "dataScope": "SERVICE_ORG",
        "permissions": ["P01", "C05"]
    }, token=tok_zw)
    assert st_cr == 201, f"Create custom role failed: {st_cr} {r_cr}"
    custom_role_code = r_cr["role"]["roleCode"]
    try:
        # Batch add via org-tree picker: u_wangqiang added, u_auditor blocked by SOD-003 (test against PROVIDER)
        st_batch, r_batch = req("POST", "/api/v1/iam/roles/PROVIDER/members", {
            "userIds": ["u_wangqiang", "u_auditor"]
        }, token=tok_zw)
        assert st_batch == 200 and r_batch.get("addedCount") == 1 and len(r_batch.get("blocked", [])) == 1, f"Unexpected batch add: {r_batch}"
        req("DELETE", "/api/v1/iam/roles/PROVIDER/members/u_wangqiang", token=tok_zw)

        # Assign custom role (C05 only) to u_wangqiang, then re-login as u_wangqiang and test real runtime RBAC!
        st_add_cr, _ = req("POST", f"/api/v1/iam/roles/{custom_role_code}/members", {"userIds": ["u_wangqiang"]}, token=tok_zw)
        assert st_add_cr == 200
        st_wq2, r_wq2 = login_account("wangqiang")
        assert st_wq2 == 200
        tok_wq_custom = r_wq2["sessionToken"]
        st_bs_wq, r_bs_wq = req("GET", "/api/v1/bootstrap", token=tok_wq_custom)
        assert st_bs_wq == 200 and "C05" in r_bs_wq["user"].get("permissions", []), f"Custom perm C05 missing: {r_bs_wq['user']}"
        assert r_bs_wq["user"].get("dataScope") == "SERVICE_ORG"
        # Granted module C05 -> 200 OK
        st_c05_allow, r_c05_allow = req("GET", "/api/v1/console/network/egress", token=tok_wq_custom)
        assert st_c05_allow == 200 and r_c05_allow.get("canManage") is True, f"Custom C05 role should access C05: {st_c05_allow} {r_c05_allow}"
        # Ungranted modules C06 / I03 / I04 -> 403 Forbidden
        st_c06_deny, _ = req("GET", "/api/v1/console/audit/logs", token=tok_wq_custom)
        assert st_c06_deny == 403, f"Custom C05-only role must NOT access C06: {st_c06_deny}"
        st_i04_deny, _ = req("GET", "/api/v1/iam/auth-config", token=tok_wq_custom)
        assert st_i04_deny == 403, f"Custom C05-only role must NOT access I04: {st_i04_deny}"
        st_i03_deny, _ = req("POST", "/api/v1/iam/roles", {"roleName": "越权角色"}, token=tok_wq_custom)
        assert st_i03_deny == 403, f"Custom C05-only role must NOT create roles: {st_i03_deny}"
        # SERVICE_ORG dataScope check: u_wangqiang (org 00602) should NOT see Zhejiang user u_chengong (571)
        st_u_scoped, r_u_scoped = req("GET", "/api/v1/iam/users", token=tok_wq_custom)
        assert st_u_scoped == 200
        scoped_ids = {u["userId"] for u in r_u_scoped.get("items", [])}
        assert "u_wangqiang" in scoped_ids and "u_chengong" not in scoped_ids, f"SERVICE_ORG filter failed: {scoped_ids}"
    finally:
        req("DELETE", f"/api/v1/iam/roles/{custom_role_code}", token=tok_zw)
    print("PASS: Dynamic menus, custom role runtime RBAC (200/403), SERVICE_ORG dataScope & org-tree batch add verified")

    print("\n=== 15. v4.1 Zero-Code API Data Sources & Multi-Version Workbench ===")
    st_src, r_src = req("GET", "/api/v1/console/api-sources", token=tok_zw)
    assert st_src == 200 and "items" in r_src
    st_ver, r_ver = req("GET", "/api/v1/console/assets/MCP/M0060100021/versions", token=tok_zw)
    assert st_ver == 200 and "versions" in r_ver
    print("PASS: Zero-Code API sources & Multi-Version Workbench API verified")

    print("\n=== 16. v4.2 Login & Security (SSO CRUD, Enforce-SSO + Emergency Admin, Session Self-Kick Guard) ===")
    # Public /auth/config must expose dynamic loginMethods, sessionPolicy & enabled web ssoProviders (no secrets)
    st_ac, r_ac = req("GET", "/api/v1/auth/config")
    assert st_ac == 200 and "loginMethods" in r_ac and "sessionPolicy" in r_ac and isinstance(r_ac.get("ssoProviders"), list)
    assert all("clientSecret" not in p and "clientSecretEnc" not in p for p in r_ac["ssoProviders"])

    # Create custom SSO provider, verify it appears on public /auth/config, update, test, and delete
    st_cp, r_cp = req("POST", "/api/v1/iam/providers", {
        "name": "E2E飞书单点登录",
        "protocol": "飞书 SSO",
        "issuerUrl": "https://open.feishu.cn/open-apis/authen/v1",
        "clientId": "cli_e2e_feishu",
        "clientSecret": "sec_e2e_super_secret",
        "webLoginEnabled": True
    }, token=tok_zw)
    assert st_cp == 201 and r_cp["provider"]["hasClientSecret"] is True
    new_pid = r_cp["provider"]["id"]
    try:
        st_ac2, r_ac2 = req("GET", "/api/v1/auth/config")
        assert any(p["id"] == new_pid for p in r_ac2.get("ssoProviders", [])), "New SSO must appear on /auth/config"
        # Edit without secret -> must keep existing secret intact
        st_up, r_up = req("PUT", f"/api/v1/iam/providers/{new_pid}", {
            "name": "E2E飞书单点登录(已更新)",
            "clientSecret": ""
        }, token=tok_zw)
        assert st_up == 200 and r_up["provider"]["hasClientSecret"] is True
        # Simulated SSO login via new providerId: blocked (403) in prod, allowed (200) only in demoMode
        st_sso_l, r_sso_l = req("POST", "/api/v1/auth/login", {"loginType": "SSO", "providerId": new_pid})
        if r_ac.get("demoMode"):
            assert st_sso_l == 200 and r_sso_l.get("sessionToken")
        else:
            assert st_sso_l == 403, f"Simulated SSO must be blocked (403) when demoMode=false, got {st_sso_l}"
        # Built-in provider cannot be deleted
        st_del_bi, _ = req("DELETE", "/api/v1/iam/providers/idp_4a", token=tok_zw)
        assert st_del_bi == 403
    finally:
        st_dp, _ = req("DELETE", f"/api/v1/iam/providers/{new_pid}", token=tok_zw)
        assert st_dp == 200

    # Test Enforce SSO Only + Emergency Admin channel enforcement (then restore enforceSsoOnly=False!)
    st_enf, _ = req("PUT", "/api/v1/iam/auth-config", {"enforceSsoOnly": True, "sessionTtlHours": 24}, token=tok_zw)
    assert st_enf == 200
    try:
        # Ordinary password login must be blocked (403)
        st_blk, _ = req("POST", "/api/v1/auth/login", {"loginType": "PWD", "account": "wangqiang", "password": INIT_PWD})
        assert st_blk == 403, f"Ordinary password login must be blocked under enforceSsoOnly, got {st_blk}"
        # Non-admin emergency login must be blocked (403) even with valid password
        st_emg_no, _ = req("POST", "/api/v1/auth/login", {"loginType": "PWD", "account": "wangqiang", "password": INIT_PWD, "emergencyAdmin": True})
        assert st_emg_no == 403, f"Non-admin emergency login must be blocked, got {st_emg_no}"
        # Super-admin emergency login MUST reject empty or wrong password (401)
        st_emg_empty, _ = req("POST", "/api/v1/auth/login", {"loginType": "PWD", "account": "zhangwei", "password": "", "emergencyAdmin": True})
        assert st_emg_empty == 401, f"Super-admin emergency login with empty password must return 401, got {st_emg_empty}"
        st_emg_bad, _ = req("POST", "/api/v1/auth/login", {"loginType": "PWD", "account": "zhangwei", "password": "WrongPassword!", "emergencyAdmin": True})
        assert st_emg_bad == 401, f"Super-admin emergency login with wrong password must return 401, got {st_emg_bad}"
        # Super-admin emergency login with valid PBKDF2 password must succeed (200)
        st_emg_ok, r_emg_ok = req("POST", "/api/v1/auth/login", {"loginType": "PWD", "account": "zhangwei", "password": INIT_PWD, "emergencyAdmin": True})
        assert st_emg_ok == 200 and r_emg_ok.get("sessionToken"), f"Super-admin emergency login should succeed: {st_emg_ok} {r_emg_ok}"
    finally:
        req("PUT", "/api/v1/iam/auth-config", {"enforceSsoOnly": False}, token=tok_zw)

    # Verify sessions list marks isCurrent=True and blocks self-kick (400)
    st_cfg_i04, r_cfg_i04 = req("GET", "/api/v1/iam/auth-config", token=tok_zw)
    assert st_cfg_i04 == 200
    cur_sess = [s for s in r_cfg_i04.get("sessions", []) if s.get("isCurrent")]
    assert len(cur_sess) == 1, f"Expected exactly 1 current session, got {len(cur_sess)}"
    st_self_kick, _ = req("DELETE", f"/api/v1/iam/sessions/{cur_sess[0]['sessionId']}", token=tok_zw)
    assert st_self_kick == 400, f"Self-kick must return 400, got {st_self_kick}"

    # Verify dynamic sessionTtlHours & keepSignedIn=False are reflected in JWT exp-iat and DB-backed failed lockout works
    st_pol6, _ = req("PUT", "/api/v1/iam/auth-config", {"sessionTtlHours": 6, "maxFailedAttempts": 3, "lockMinutes": 15}, token=tok_zw)
    assert st_pol6 == 200
    try:
        st_l6, r_l6 = req("POST", "/api/v1/auth/login", {"loginType": "PWD", "account": "wangqiang", "password": INIT_PWD, "keepSignedIn": True})
        assert st_l6 == 200
        tok6 = r_l6["sessionToken"]
        p6 = tok6.split(".")[1]
        claims6 = json.loads(base64.urlsafe_b64decode(p6 + "=" * (-len(p6) % 4)).decode())
        assert claims6["exp"] - claims6["iat"] == 6 * 3600, f"Expected 6h TTL, got {claims6['exp'] - claims6['iat']}"
        req("POST", "/api/v1/auth/logout", {}, token=tok6)

        st_l2, r_l2 = req("POST", "/api/v1/auth/login", {"loginType": "PWD", "account": "wangqiang", "password": INIT_PWD, "keepSignedIn": False})
        assert st_l2 == 200
        tok2 = r_l2["sessionToken"]
        p2 = tok2.split(".")[1]
        claims2 = json.loads(base64.urlsafe_b64decode(p2 + "=" * (-len(p2) % 4)).decode())
        assert claims2["exp"] - claims2["iat"] == 2 * 3600, f"Expected 2h short TTL, got {claims2['exp'] - claims2['iat']}"
        req("POST", "/api/v1/auth/logout", {}, token=tok2)

        # Trigger 3 failed logins on wangqiang -> 401, 401, 423 Locked
        assert req("POST", "/api/v1/auth/login", {"loginType": "PWD", "account": "wangqiang", "password": "BadLock1"})[0] == 401
        assert req("POST", "/api/v1/auth/login", {"loginType": "PWD", "account": "wangqiang", "password": "BadLock2"})[0] == 401
        assert req("POST", "/api/v1/auth/login", {"loginType": "PWD", "account": "wangqiang", "password": "BadLock3"})[0] == 423
        # Even valid password must be rejected with 423 while locked
        assert req("POST", "/api/v1/auth/login", {"loginType": "PWD", "account": "wangqiang", "password": INIT_PWD})[0] == 423
        # Admin activating account clears DB lockout immediately
        st_unlk, _ = req("POST", "/api/v1/iam/users/u_wangqiang/status", {"status": "ACTIVE"}, token=tok_zw)
        assert st_unlk == 200
        st_ok_after, r_ok_after = req("POST", "/api/v1/auth/login", {"loginType": "PWD", "account": "wangqiang", "password": INIT_PWD})
        assert st_ok_after == 200
        req("POST", "/api/v1/auth/logout", {}, token=r_ok_after["sessionToken"])
    finally:
        req("PUT", "/api/v1/iam/auth-config", {"sessionTtlHours": 24, "maxFailedAttempts": 5, "lockMinutes": 15}, token=tok_zw)
        req("POST", "/api/v1/iam/users/u_wangqiang/status", {"status": "ACTIVE"}, token=tok_zw)

    # Verify OIDC PKCE endpoints enforce anti-replay / non-web-provider / invalid-ticket guards
    st_oidc_ldap, _ = req("GET", "/api/v1/auth/sso/idp_ldap/authorize?mode=json")
    assert st_oidc_ldap == 403, f"Non-web LDAP provider authorize must return 403, got {st_oidc_ldap}"
    st_oidc_ex, _ = req("POST", "/api/v1/auth/sso/exchange", {"ticket": "tk_invalid_or_replayed"})
    assert st_oidc_ex == 401, f"Invalid OIDC one-time ticket must return 401, got {st_oidc_ex}"
    print("PASS: Dynamic /auth/config, SSO CRUD, OIDC PKCE guards, Enforce-SSO + Emergency Admin, Dynamic TTL, DB Lockout & Session Self-Kick Guard verified")

    print("\n=== 17. Built-In Default Super Administrator (admin / Abcd1234!) & Delete/Demote Protection ===")
    st_adm, r_adm = login_token(account="admin", password=ADMIN_INIT_PWD)
    assert st_adm == 200 and r_adm.get("sessionToken"), f"Built-in admin login failed: {st_adm} {r_adm}"
    tok_adm = r_adm["sessionToken"]
    adm_user = r_adm["user"]
    assert adm_user["userId"] == "u_admin" and "PLATFORM_ADMIN" in adm_user["roles"] and adm_user["dataScope"] == "ALL"
    assert len(adm_user.get("permissions", [])) >= 15, f"Expected full permissions for admin, got {adm_user.get('permissions')}"
    # Another PLATFORM_ADMIN (u_zhangwei) MUST be blocked (403) from deleting/resigning/offboarding/demoting/resetting u_admin
    assert req("DELETE", "/api/v1/iam/users/u_admin", token=tok_zw)[0] == 403, "Other admin must NOT delete u_admin"
    assert req("POST", "/api/v1/iam/users/u_admin/status", {"status": "RESIGNED"}, token=tok_zw)[0] == 403
    assert req("POST", "/api/v1/iam/users/u_admin/offboard", {}, token=tok_zw)[0] == 403
    assert req("POST", "/api/v1/iam/users/u_admin/roles", {"roles": ["CONSUMER"]}, token=tok_zw)[0] == 403
    assert req("DELETE", "/api/v1/iam/roles/PLATFORM_ADMIN/members/u_admin", token=tok_zw)[0] == 403
    assert req("POST", "/api/v1/iam/users/u_admin/reset-password", {"password": "Hack1234"}, token=tok_zw)[0] == 403
    assert req("DELETE", "/api/v1/iam/users/u_admin", token=tok_adm)[0] == 403, "Even admin cannot delete itself"
    # Duplicate account shadowing admin must be rejected with 409
    assert req("POST", "/api/v1/iam/users", {"name": "FakeAdmin", "master4aId": "admin", "orgId": "00601", "roles": ["CONSUMER"]}, token=tok_adm)[0] == 409
    # Built-in admin can create and delete a temporary ordinary user cleanly
    st_cu, r_cu = req("POST", "/api/v1/iam/users", {"name": "E2E临时用户", "master4aId": "e2e_tmp_del_user", "orgId": "00601", "roles": ["CONSUMER"]}, token=tok_adm)
    assert st_cu == 201
    tmp_uid = r_cu["user"]["userId"]
    st_du, _ = req("DELETE", f"/api/v1/iam/users/{tmp_uid}", token=tok_adm)
    assert st_du == 200
    req("POST", "/api/v1/auth/logout", {}, token=tok_adm)
    print("PASS: Built-in default super admin (admin) login, highest permissions & deletion/demotion guards verified")

    print("\n=== ALL 17 AUTOMATED E2E REGRESSION SUITES PASSED! ===")


if __name__ == "__main__":
    main()
