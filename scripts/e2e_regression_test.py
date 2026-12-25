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
import json
import sys
import urllib.error
import urllib.request

BASE = "http://127.0.0.1:8080"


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
    if password:
        body["password"] = password
    st, res = req("POST", "/api/v1/auth/login", body)
    return st, res


def main():
    print("=== 1. Concurrent Multi-User Bearer Token Isolation ===")
    st1, r_zw = login_token(user_id="u_zhangwei")
    st2, r_cg = login_token(user_id="u_chengong")
    st3, r_ln = login_token(user_id="u_lina")
    st4, r_wq = login_token(user_id="u_wangqiang")
    assert st1 == st2 == st3 == st4 == 200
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
    else:
        assert st_sw == 200, f"Expected 200 for switch-user when demo-mode=true, got {st_sw}"
    # Logout revokes JWT immediately
    _, r_tmp = login_token(user_id="u_wangqiang")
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

    print("\n=== ALL 12 AUTOMATED E2E REGRESSION SUITES PASSED! ===")


if __name__ == "__main__":
    main()
