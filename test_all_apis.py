# -*- coding: utf-8 -*-
"""
赏金布 后端全接口测试脚本
用法：先启动所有后端服务，然后
  python test_all_apis.py [--base http://127.0.0.1:8080] [--password 123456]
"""
import argparse
import json
import os
import sys
import time
import urllib.request
import urllib.error
from typing import Optional

# ========== 配置 ==========
BASE = "http://127.0.0.1:8080"
PASSWORD = "123456"

results = []
failures = 0
passed = 0


def resolve(path: str) -> str:
    """Gateway API 路径。"""
    return f"{BASE}/api{path}"


def brief_response(resp: dict) -> str:
    status = resp.get("status")
    body = resp.get("json") or {}
    code = body.get("code") if isinstance(body, dict) else None
    message = body.get("message") if isinstance(body, dict) else None
    text = resp.get("text", "")
    if len(text) > 500:
        text = text[:500] + "..."
    return f"status={status}, code={code}, message={message}, body={text}"


def record(name: str, ok: bool, detail: str = ""):
    global passed, failures
    if ok:
        passed += 1
        tag = "PASS"
    else:
        failures += 1
        tag = "FAIL"
    results.append({"name": name, "ok": ok, "detail": detail})
    print(f"[{tag}] {name}" + (f"  ({detail})" if detail else ""))


def expect(name: str, resp: dict, statuses=(200,), predicate=None):
    ok = resp["status"] in statuses
    if ok and predicate is not None:
        try:
            ok = bool(predicate(resp))
        except Exception as e:
            ok = False
            resp = {**resp, "text": f"predicate error: {e}; original={resp.get('text', '')}"}
    record(name, ok, "" if ok else brief_response(resp))
    return ok


def data(resp: dict, default=None):
    body = resp.get("json") or {}
    if not isinstance(body, dict):
        return default
    return body.get("data", default)


def api(method: str, path: str, token: Optional[str] = None,
        body=None, raw_body: Optional[bytes] = None,
        content_type: Optional[str] = None) -> dict:
    """调用 API，返回 {status, json, text}。"""
    url = resolve(path)
    req = urllib.request.Request(url, method=method)
    if token:
        req.add_header("Authorization", f"Bearer {token}")

    if raw_body is not None:
        req.data = raw_body
        if content_type:
            req.add_header("Content-Type", content_type)
    elif body is not None:
        payload = json.dumps(body, ensure_ascii=False).encode("utf-8")
        req.data = payload
        req.add_header("Content-Type", "application/json")

    try:
        with urllib.request.urlopen(req, timeout=15) as resp:
            text = resp.read().decode("utf-8", errors="replace")
            j = json.loads(text) if text else {}
            return {"status": resp.status, "json": j, "text": text}
    except urllib.error.HTTPError as e:
        text = e.read().decode("utf-8", errors="replace")
        try:
            j = json.loads(text) if text else {}
        except json.JSONDecodeError:
            j = {}
        return {"status": e.code, "json": j, "text": text}
    except Exception as e:
        return {"status": 0, "json": {}, "text": str(e)}


def login(username: str) -> str:
    r = api("POST", "/auth/login", body={"username": username, "password": PASSWORD})
    if r["status"] != 200 or r["json"].get("code") != 200:
        raise RuntimeError(f"Login failed for {username}: {brief_response(r)}")
    return r["json"]["data"]["token"]


def health_check():
    """等待所有服务就绪。返回 True 表示成功。"""
    for _ in range(60):
        try:
            req = urllib.request.Request(f"{BASE}/actuator/health")
            with urllib.request.urlopen(req, timeout=3) as resp:
                if resp.status == 200:
                    return True
        except Exception:
            pass
        time.sleep(2)
    return False


def create_task(client_token, title_prefix="API Test Task"):
    return api("POST", "/tasks", token=client_token, body={
        "title": f"{title_prefix} {int(time.time() * 1000)}",
        "description": "Test task for API testing",
        "category": "ERRAND",
        "difficulty": "F",
        "bountyAmount": 50.0,
        "bountyType": "POINT"
    })


def approve_task(admin_token, task_id):
    return api("PUT", f"/admin/tasks/{task_id}/review", token=admin_token,
               body={"approved": True, "comment": "通过"})


# ============================================================
#  测试用例
# ============================================================


def test_iam(admin_token, client_token, hunter_token, jury_token, newbie_token):
    """IAM 用户服务 (8081)"""
    print("\n===== IAM 用户服务 =====")

    record("登录 admin", True)
    record("登录 client01", True)
    record("登录 hunter01", True)

    r = api("GET", "/auth/me", token=admin_token)
    expect("当前用户 admin", r, predicate=lambda x: data(x, {}).get("username") == "admin")

    r = api("GET", "/auth/me", token=client_token)
    expect("当前用户 client01", r, predicate=lambda x: data(x, {}).get("username") == "client01")

    r = api("GET", "/auth/me")
    expect("未登录访问 /auth/me", r, statuses=(401,))

    r = api("POST", "/auth/logout", token=client_token)
    expect("登出", r, statuses=(200, 204))

    r = api("GET", "/users/2", token=client_token)
    expect("获取用户公开信息", r)

    r = api("GET", "/users/profile", token=client_token)
    expect("获取当前用户资料", r)

    r = api("PUT", "/users/profile", token=client_token, body={"nickname": "TestClient"})
    expect("修改用户昵称", r)

    r = api("POST", "/auth/register", body={
        "username": "test_" + str(int(time.time() * 1000)),
        "password": "123456",
        "nickname": "Tester"
    })
    expect("注册新用户", r, statuses=(200, 400, 409))

    r = api("POST", "/certifications", token=client_token, body={
        "realName": "张同学", "studentNo": "20240001", "school": "测试大学"
    })
    expect("提交实名认证", r, statuses=(200, 400, 409))

    r = api("GET", "/certifications/me", token=client_token)
    expect("查看我的认证", r)

    r = api("GET", "/admin/users", token=admin_token)
    expect("管理端用户列表", r)

    r = api("GET", "/admin/certifications", token=admin_token)
    expect("管理端认证列表", r)

    r = api("PUT", "/admin/certifications/1/review", token=admin_token,
            body={"approved": True, "comment": "通过"})
    expect("管理端审核认证", r, statuses=(200, 400, 404, 409))

    r = api("PUT", "/admin/users/6/ban", token=admin_token, body={"reason": "测试封禁"})
    expect("封禁用户", r, statuses=(200, 400, 404))

    r = api("PUT", "/admin/users/6/unban", token=admin_token)
    expect("解封用户", r, statuses=(200, 400, 404))

    r = api("GET", "/admin/users", token=client_token)
    expect("普通用户访问管理端", r, statuses=(401, 403))


def test_files(client_token):
    """文件服务 (8085)"""
    print("\n===== 文件服务 =====")

    png_header = (
        b'\x89PNG\r\n\x1a\n\x00\x00\x00\rIHDR\x00\x00\x00\x01\x00\x00\x00\x01'
        b'\x08\x02\x00\x00\x00\x90wS\xde\x00\x00\x00\x0cIDATx\x9cc\xf8\x0f\x00\x00\x01\x01\x00\x05\x18\xd8N\x00\x00\x00\x00IEND\xaeB`\x82'
    )
    r = api("POST", "/files/upload", token=client_token,
            raw_body=b'--boundary\r\nContent-Disposition: form-data; name="file"; filename="test.png"\r\nContent-Type: image/png\r\n\r\n' + png_header + b'\r\n--boundary--\r\n',
            content_type="multipart/form-data; boundary=boundary")
    expect("上传文件", r)


def test_messages(client_token, hunter_token, admin_token):
    """消息服务 (8084)"""
    print("\n===== 消息服务 =====")

    r = api("GET", "/messages", token=client_token)
    expect("消息列表", r)

    r = api("GET", "/messages/unread-count", token=client_token)
    expect("未读消息数", r)

    list_r = api("GET", "/messages", token=client_token)
    page_data = data(list_r, {})
    items = page_data.get("content") or page_data.get("list") or []
    if list_r["status"] == 200 and items:
        msg_id = items[0]["id"]
        r2 = api("PUT", f"/messages/{msg_id}/read", token=client_token)
        expect("标记单条已读", r2, statuses=(200, 400, 404))

    r = api("PUT", "/messages/read-all", token=client_token)
    expect("全部已读", r)

    r = api("GET", "/messages")
    expect("未登录访问消息", r, statuses=(401,))


def test_court(admin_token, client_token, hunter_token, jury_token):
    """小法庭服务 (8086)"""
    print("\n===== 小法庭服务 =====")

    r = api("GET", "/court-cases", token=client_token)
    expect("案件列表", r)

    r = api("GET", "/court-cases/401", token=client_token)
    expect("案件 401 详情", r)

    r = api("POST", "/court-cases/401/statements", token=client_token,
            body={"content": "Test statement from client"})
    expect("添加陈述", r, statuses=(200, 400, 409))

    r = api("POST", "/court-cases/401/evidences", token=client_token,
            body={"type": "TEXT", "content": "Test evidence"})
    expect("添加证据", r, statuses=(200, 400, 409))

    r = api("GET", "/court-cases/401/votes/stats", token=client_token)
    expect("投票统计", r)

    r = api("POST", "/court-cases/401/votes", token=jury_token,
            body={"option": "SUPPORT_PUBLISHER", "reason": "Test vote"})
    expect("陪审投票", r, statuses=(200, 201, 400, 403, 409))

    r = api("POST", "/court-cases/401/votes", token=client_token,
            body={"option": "SUPPORT_PUBLISHER", "reason": "Should fail"})
    expect("案件方不能投票", r, statuses=(403, 409))

    r = api("GET", "/court-precedents", token=client_token)
    expect("公开判例", r)

    r = api("GET", "/admin/court-cases", token=admin_token)
    expect("管理端案件列表", r)

    r = api("GET", "/admin/court-cases/401", token=admin_token)
    expect("管理端案件详情", r)

    r = api("PUT", "/admin/court-cases/401/rule", token=admin_token, body={
        "result": "SUPPORT_PUBLISHER",
        "bountyReleaseRate": 0.5,
        "publisherCreditDelta": 10,
        "hunterCreditDelta": -5,
        "reason": "Test ruling"
    })
    expect("管理端裁决案件", r, statuses=(200, 400, 409))

    r = api("POST", "/court-cases", token=client_token, body={
        "contractId": 302,
        "type": "PERFORMANCE_DISPUTE",
        "caseTitle": "API Test Court Case",
        "content": "API test dispute content",
        "contact": "api-test"
    })
    expect("发起小法庭", r, statuses=(200, 400, 409))


def test_admin_ops(admin_token, client_token):
    """管理运营服务 (8088)"""
    print("\n===== 管理运营服务 =====")

    r = api("GET", "/admin/dashboard", token=admin_token)
    expect("管理看板", r)

    r = api("GET", "/admin/ops-config", token=admin_token)
    expect("获取运营配置", r)

    r = api("PUT", "/admin/ops-config", token=admin_token, body={"taskReviewMode": "AUTO"})
    expect("更新运营配置", r)

    r = api("GET", "/admin/audit-logs", token=admin_token)
    expect("审计日志", r)

    r = api("GET", "/admin/dashboard", token=client_token)
    expect("普通用户访问管理看板", r, statuses=(401, 403))


def test_marketplace(admin_token, client_token, hunter_token):
    """Marketplace 任务服务 (8082)"""
    print("\n===== Marketplace 任务服务 =====")

    r = api("GET", "/tasks")
    expect("公开任务列表", r)

    r = api("GET", "/tasks/recommendations", token=client_token)
    expect("推荐任务", r)

    r = create_task(client_token)
    task_id = data(r, {}).get("id") if r["status"] in (200, 201) else None
    expect("创建任务", r, statuses=(200, 201), predicate=lambda x: data(x, {}).get("publisherId") == 2)

    r = api("GET", "/tasks/my-published", token=client_token)
    expect("我发布的任务", r)

    r = api("GET", "/tasks/my-accepted", token=hunter_token)
    expect("我承接的任务", r)

    contract_id = None
    if task_id:
        r = api("PUT", f"/tasks/{task_id}", token=client_token, body={
            "title": "Updated API Test Task",
            "description": "Updated description",
            "category": "ERRAND",
            "difficulty": "F",
            "bountyAmount": 60.0,
            "bountyType": "POINT"
        })
        expect("更新任务", r, statuses=(200, 201))

        r = approve_task(admin_token, task_id)
        expect("管理端审核新任务", r, statuses=(200, 400, 409))

        r = api("GET", f"/tasks/{task_id}", token=hunter_token)
        expect("任务详情", r)

        r = api("POST", f"/tasks/{task_id}/applications", token=hunter_token,
                body={"applyMessage": "I can do this"})
        app_id = data(r, {}).get("id") if r["status"] in (200, 201) else None
        expect("申请任务", r, statuses=(200, 201))

        if app_id:
            r = api("PUT", f"/applications/{app_id}", token=hunter_token,
                    body={"applyMessage": "Updated apply message"})
            expect("修改申请", r)

        r = api("GET", f"/tasks/{task_id}/applications", token=client_token)
        expect("查看任务申请列表", r)

        r = api("GET", "/applications/my", token=hunter_token)
        expect("我的申请列表", r)

        if app_id:
            r = api("PUT", f"/applications/{app_id}/accept", token=client_token)
            contract_id = data(r, {}).get("id") if r["status"] in (200, 201) else None
            expect("接受申请", r, statuses=(200, 201))

        if contract_id:
            r = api("GET", f"/contracts/{contract_id}", token=client_token)
            expect("合同详情", r)

            r = api("GET", "/contracts/my-published", token=client_token)
            expect("我发布的契约", r)

            r = api("GET", "/contracts/my-accepted", token=hunter_token)
            expect("我承接的契约", r)

            r = api("POST", f"/contracts/{contract_id}/evidences", token=hunter_token,
                    body={"type": "TEXT", "content": "Task completed evidence"})
            expect("提交履约证据", r, statuses=(200, 201))

            r = api("GET", f"/contracts/{contract_id}/evidences", token=client_token)
            expect("查看履约证据", r)

            r = api("PUT", f"/contracts/{contract_id}/submit-completion", token=hunter_token)
            expect("提交任务完成", r, statuses=(200, 400, 409))

            r = api("PUT", f"/contracts/{contract_id}/confirm-completion", token=client_token)
            expect("确认任务完成", r, statuses=(200, 400, 409))

    r = create_task(client_token, "API Cancel Task")
    cancel_task_id = data(r, {}).get("id") if r["status"] in (200, 201) else None
    if cancel_task_id:
        r = api("PUT", f"/tasks/{cancel_task_id}/cancel", token=client_token,
                body={"reason": "API test cancel"})
        expect("取消任务", r, statuses=(200, 400, 409))
    else:
        expect("取消任务前置创建", r, statuses=(200, 201))

    r = create_task(client_token, "API Reject Task")
    reject_task_id = data(r, {}).get("id") if r["status"] in (200, 201) else None
    if reject_task_id:
        expect("拒绝申请前置创建任务", r, statuses=(200, 201))
        r = approve_task(admin_token, reject_task_id)
        expect("拒绝申请前置审核任务", r, statuses=(200, 400, 409))
        r = api("POST", f"/tasks/{reject_task_id}/applications", token=hunter_token,
                body={"applyMessage": "Please reject me"})
        reject_app_id = data(r, {}).get("id") if r["status"] in (200, 201) else None
        expect("拒绝申请前置提交申请", r, statuses=(200, 201))
        if reject_app_id:
            r = api("PUT", f"/applications/{reject_app_id}/reject", token=client_token)
            expect("拒绝申请", r)

    r = create_task(client_token, "API Contract Cancel Task")
    contract_cancel_task_id = data(r, {}).get("id") if r["status"] in (200, 201) else None
    if contract_cancel_task_id:
        expect("取消契约前置创建任务", r, statuses=(200, 201))
        r = approve_task(admin_token, contract_cancel_task_id)
        expect("取消契约前置审核任务", r, statuses=(200, 400, 409))
        r = api("POST", f"/tasks/{contract_cancel_task_id}/applications", token=hunter_token,
                body={"applyMessage": "Create a contract to cancel"})
        cancel_app_id = data(r, {}).get("id") if r["status"] in (200, 201) else None
        expect("取消契约前置提交申请", r, statuses=(200, 201))
        if cancel_app_id:
            r = api("PUT", f"/applications/{cancel_app_id}/accept", token=client_token)
            cancel_contract_id = data(r, {}).get("id") if r["status"] in (200, 201) else None
            expect("取消契约前置接受申请", r, statuses=(200, 201))
            if cancel_contract_id:
                r = api("PUT", f"/contracts/{cancel_contract_id}/cancel", token=client_token,
                        body={"cancelReason": "API test contract cancel"})
                expect("取消契约", r, statuses=(200, 400, 409))

    r = api("POST", "/task-favorites/101", token=client_token)
    expect("收藏任务", r, statuses=(200, 201))

    r = api("GET", "/task-favorites", token=client_token)
    expect("收藏列表", r)

    r = api("DELETE", "/task-favorites/101", token=client_token)
    expect("取消收藏", r, statuses=(200, 204))

    r = api("GET", "/task-history", token=client_token)
    expect("浏览历史", r)

    r = api("GET", "/admin/tasks", token=admin_token)
    expect("管理端任务列表", r)

    r = api("PUT", "/admin/tasks/101/review", token=admin_token,
            body={"approved": True, "comment": "通过"})
    expect("管理端审核任务", r, statuses=(200, 400, 404, 409))

    return contract_id


def test_reputation(admin_token, client_token, hunter_token, completed_contract_id=None):
    """Reputation 评价服务 (8083)"""
    print("\n===== Reputation 评价服务 =====")

    r = api("GET", "/hunters/me", token=hunter_token)
    expect("当前猎人资料", r)

    r = api("GET", "/hunters/leaderboard")
    expect("猎人排行榜", r)

    r = api("GET", "/hunters/3", token=client_token)
    expect("猎人主页", r)

    r = api("GET", "/hunters/3/badges", token=client_token)
    expect("猎人徽章", r)

    r = api("GET", "/hunters/3/credit-logs", token=client_token)
    expect("信誉流水", r)

    review_contract_id = completed_contract_id or 302
    r = api("POST", "/reviews", token=client_token, body={
        "contractId": review_contract_id, "rating": 5, "tags": ["PROFESSIONAL"], "content": "Great work"
    })
    expect("创建评价", r, statuses=(200, 201, 400, 409))

    r = api("GET", "/reviews/user/3", token=client_token)
    expect("用户收到的评价", r)

    r = api("GET", "/reviews/contract/301", token=client_token)
    expect("契约评价汇总", r)

    r = api("GET", "/reviews/task/201", token=client_token)
    expect("任务评价", r, statuses=(200, 403, 404))


def test_ai(client_token, admin_token):
    """AI 服务 (8087)"""
    print("\n===== AI 服务 =====")

    r = api("POST", "/ai/chat", token=client_token,
            body={"message": "帮我分析一个跑腿任务"})
    expect("AI 对话", r)

    r = api("POST", "/ai/tasks/breakdown", token=client_token,
            body={"rawText": "帮我取一个快递，在菜鸟驿站，取完后送到宿舍楼下"})
    expect("AI 任务拆解", r)

    r = api("POST", "/ai/tasks/bounty-suggestion", token=client_token,
            body={"category": "ERRAND", "description": "取快递"})
    expect("AI 赏金建议", r)

    r = api("POST", "/ai/tasks/risk-assessment", token=client_token,
            body={"description": "代拿快递任务"})
    expect("AI 风险评估", r)

    r = api("POST", "/ai/tasks/smart-search", token=client_token,
            body={"query": "帮我找跑腿代拿的任务"})
    expect("AI 智能搜索", r)

    r = api("POST", "/ai/court/summary", token=client_token,
            body={"caseId": 401, "style": "OBJECTIVE"})
    expect("AI 小法庭摘要", r)

    r = api("POST", "/ai/court/roast", token=client_token,
            body={"caseId": 401, "style": "ROAST"})
    expect("AI 小法庭点评", r)

    r = api("POST", "/ai/chat", body={"message": "hello"})
    expect("未登录访问 AI", r, statuses=(401,))


def test_security():
    """安全测试"""
    print("\n===== 安全测试 =====")

    r = api("GET", "/messages")
    expect("未登录访问消息 (401)", r, statuses=(401,))

    r = api("POST", "/ai/chat", body={"message": "hello"})
    expect("未登录访问 AI (401)", r, statuses=(401,))

    r = api("GET", "/internal/users/1/brief")
    expect("内部接口不可访问", r, statuses=(401, 403, 404))

    r = api("POST", "/auth/login", body={"username": "client01", "password": "wrong"})
    expect("错误密码登录 (401)", r, statuses=(400, 401, 403))


# ============================================================
#  主流程
# ============================================================


def main():
    parser = argparse.ArgumentParser(description="赏金布 API 全接口测试")
    parser.add_argument("--base", default="http://127.0.0.1:8080", help="Gateway 地址")
    parser.add_argument("--password", default="123456", help="测试用户密码")
    args = parser.parse_args()

    global BASE, PASSWORD
    BASE = args.base.rstrip("/")
    PASSWORD = args.password

    print(f"Gateway: {BASE}")
    print(f"密码: {PASSWORD}")
    print("=" * 50)

    ok = health_check()
    if not ok:
        record("健康检查: gateway", False, "超时，请确认所有服务已启动")
        print("\nGateway 未就绪，请先启动所有服务！")
        sys.exit(1)
    record("健康检查: gateway", True)

    print("\n===== 登录 =====")
    try:
        admin_token = login("admin")
        client_token = login("client01")
        hunter_token = login("hunter01")
        jury_token = login("jury01")
        newbie_token = login("newbie")
    except RuntimeError as e:
        record("登录", False, str(e))
        print("\n登录失败，请确认测试用户已创建")
        sys.exit(1)

    test_iam(admin_token, client_token, hunter_token, jury_token, newbie_token)
    test_files(client_token)
    test_messages(client_token, hunter_token, admin_token)
    test_court(admin_token, client_token, hunter_token, jury_token)
    test_admin_ops(admin_token, client_token)
    completed_contract_id = test_marketplace(admin_token, client_token, hunter_token)
    test_reputation(admin_token, client_token, hunter_token, completed_contract_id)
    test_ai(client_token, admin_token)
    test_security()

    total = passed + failures
    print("\n" + "=" * 50)
    print(f"总计: {total}  |  通过: {passed}  |  失败: {failures}")
    if failures == 0:
        print("全部通过!")
    else:
        print("失败项:")
        for r in results:
            if not r["ok"]:
                print(f"  FAIL  {r['name']}  {r.get('detail', '')}")

    report = {
        "total": total, "passed": passed, "failed": failures,
        "results": results,
        "base": BASE, "password": PASSWORD
    }
    report_path = os.path.join(os.path.dirname(__file__), "api_test_result.json")
    with open(report_path, "w", encoding="utf-8") as f:
        json.dump(report, f, ensure_ascii=False, indent=2)
    print(f"\n报告已保存: {report_path}")

    sys.exit(0 if failures == 0 else 1)


if __name__ == "__main__":
    main()
