"""End-to-end, security, recovery and light load tests against the whole running system.

Needs the Docker infrastructure up and the jars built (mvnw -DskipTests package).
Starts the eight services itself and stops them afterwards. Standard library only.
"""
import concurrent.futures as futures
import glob, hashlib, hmac, json, os, pathlib, subprocess, sys, time, uuid
import urllib.error, urllib.parse, urllib.request

ROOT = pathlib.Path(__file__).resolve().parent.parent
LOGS = ROOT / "e2e" / "logs"
GATEWAY = "http://localhost:8080"
KEYCLOAK = "http://localhost:8180"
SECRET = "e2e-webhook-secret"
PASSWORD = "E2e-Passw0rd!"
SERVICES = {"user-service": 8082, "course-service": 8081, "cart-service": 8083, "order-service": 8084,
            "payment-service": 8085, "enrollment-service": 8086, "notification-service": 8087,
            "api-gateway": 8080}
processes = {}
results = []


# ---------------------------------------------------------------- services
def start(name):
    jars = glob.glob(str(ROOT / name / "target" / "*.jar"))
    if not jars:
        sys.exit(f"No jar for {name}. Build first: mvnw -DskipTests package")
    env = dict(os.environ, EDUPAY_MOCK_CHECKOUT_ENABLED="true", EDUPAY_PAYMENT_WEBHOOK_SECRET=SECRET,
               EDUPAY_INTERNAL_TOKEN="e2e-internal-token", EDUPAY_ORDER_PAYMENT_TIMEOUT="PT60S")
    extra = ["--edupay.order.expiry-check-ms=5000"] if name == "order-service" else []
    log = open(LOGS / f"{name}.log", "a")
    processes[name] = subprocess.Popen(["java", "-Xmx256m", "-jar", jars[0], *extra],
                                       env=env, stdout=log, stderr=subprocess.STDOUT)


def stop(name):
    process = processes.pop(name, None)
    if process:
        process.terminate()
        try:
            process.wait(30)
        except subprocess.TimeoutExpired:
            process.kill()


def wait_healthy(name, timeout=180):
    def up():
        if processes[name].poll() is not None:
            sys.exit(f"{name} exited during startup, see e2e/logs/{name}.log")
        try:
            return http("GET", f"http://localhost:{SERVICES[name]}/actuator/health")[0] == 200
        except OSError:
            return False
    until(up, f"{name} to be healthy", timeout)


# ---------------------------------------------------------------- helpers
def http(method, url, body=None, headers=None, form=None):
    headers = dict(headers or {})
    data = None
    if body is not None:
        data = json.dumps(body).encode()
        headers["Content-Type"] = "application/json"
    if form is not None:
        data = urllib.parse.urlencode(form).encode()
    request = urllib.request.Request(url, data=data, headers=headers, method=method)
    try:
        with urllib.request.urlopen(request, timeout=30) as response:
            status, raw, info = response.status, response.read(), response.headers
    except urllib.error.HTTPError as error:
        status, raw, info = error.code, error.read(), error.headers
    try:
        return status, json.loads(raw) if raw else None, info
    except ValueError:
        return status, raw.decode(errors="replace"), info


def until(condition, what, timeout=90):
    deadline = time.time() + timeout
    while time.time() < deadline:
        value = condition()
        if value:
            return value
        time.sleep(2)
    raise AssertionError(f"timed out waiting for {what}")


def expect(actual, *allowed, detail=""):
    assert actual in allowed, f"got {actual!r}, expected one of {allowed} {detail}"


def check(name, test):
    try:
        test()
        results.append((name, None))
        print(f"PASS  {name}", flush=True)
    except Exception as error:  # keep going so one run reports every failure
        results.append((name, repr(error)))
        print(f"FAIL  {name}: {error!r}", flush=True)


class User:
    def __init__(self, role):
        self.name = f"{role.lower()}-{uuid.uuid4().hex[:8]}"
        self.token, self.issued = None, 0
        _, admin, _ = http("POST", f"{KEYCLOAK}/realms/master/protocol/openid-connect/token",
                           form={"grant_type": "password", "client_id": "admin-cli",
                                 "username": "admin", "password": "admin"})
        auth = {"Authorization": f"Bearer {admin['access_token']}"}
        base = f"{KEYCLOAK}/admin/realms/edupay"
        status, body, info = http("POST", f"{base}/users", headers=auth, body={
            "username": self.name, "enabled": True, "emailVerified": True,
            "email": f"{self.name}@example.com", "firstName": "E2e", "lastName": role.title(),
            "credentials": [{"type": "password", "value": PASSWORD, "temporary": False}]})
        expect(status, 201, detail=body)
        _, realm_role, _ = http("GET", f"{base}/roles/{role}", headers=auth)
        status, body, _ = http("POST", f"{info['Location']}/role-mappings/realm", [realm_role], auth)
        expect(status, 204, detail=body)

    def auth(self):
        if time.time() - self.issued > 200:  # access tokens are short lived
            status, body, _ = http("POST", f"{KEYCLOAK}/realms/edupay/protocol/openid-connect/token",
                                   form={"grant_type": "password", "client_id": "edupay-api",
                                         "username": self.name, "password": PASSWORD})
            expect(status, 200, detail=body)
            self.token, self.issued = body["access_token"], time.time()
        return {"Authorization": f"Bearer {self.token}"}


def call(user, method, path, body=None, headers=None):
    """Request through the gateway, backing off if the rate limiter answers 429."""
    for _ in range(6):
        status, response, _ = http(method, GATEWAY + path, body,
                                   {**(user.auth() if user else {}), **(headers or {})})
        if status != 429:
            break
        time.sleep(1)
    return status, response


def new_course(teacher, price, publish=True):
    status, body = call(teacher, "POST", "/api/v1/courses",
                        {"title": f"Course {uuid.uuid4().hex[:6]}", "description": "e2e", "price": price})
    expect(status, 201, detail=body)
    course_id = body["data"]["id"]
    if publish:
        status, body = call(teacher, "POST", f"/api/v1/courses/{course_id}/publish")
        expect(status, 200, detail=body)
    return course_id


def new_order(student, course_id, **item):
    status, body = call(student, "POST", "/api/v1/orders",
                        {"items": [{"courseId": course_id, "quantity": 1, **item}]})
    expect(status, 200, 201, detail=body)
    return body


def order_status(student, order_id):
    status, body = call(student, "GET", f"/api/v1/orders/{order_id}")
    expect(status, 200, detail=body)
    return body["status"]


def pay(student, order, key=None):
    status, body = call(student, "POST", "/api/v1/payments",
                        {"orderId": order["id"], "amount": order["totalAmount"], "currency": "USD"},
                        {"Idempotency-Key": key or uuid.uuid4().hex})
    expect(status, 200, detail=body)
    return body


def webhook(payment, result, secret=SECRET):
    provider_id = payment["providerPaymentId"]
    signature = hmac.new(secret.encode(), f"{provider_id}:{result}".encode(), hashlib.sha256).hexdigest()
    return call(None, "POST", "/api/v1/payments/webhooks/mock",
                {"eventId": uuid.uuid4().hex, "providerPaymentId": provider_id,
                 "status": result, "signature": signature})


def enrollments(student, course_id):
    status, body = call(student, "GET", "/api/v1/enrollments/me")
    expect(status, 200, detail=body)
    return [e for e in body if e["courseId"] == course_id]


def notifications(student, course_id):
    status, body = call(student, "GET", "/api/v1/notifications/me")
    expect(status, 200, detail=body)
    return [n for n in body if f"course {course_id}." in n["message"]]


# ---------------------------------------------------------------- tests
def run_tests():
    teacher, student, other = User("INSTRUCTOR"), User("STUDENT"), User("STUDENT")
    state = {}

    def concurrent_first_login():
        newcomer = User("STUDENT")
        headers = newcomer.auth()
        with futures.ThreadPoolExecutor(5) as pool:
            replies = list(pool.map(lambda _: http("GET", GATEWAY + "/api/v1/users/me", headers=headers), range(5)))
        assert all(r[0] == 200 for r in replies), [r[0] for r in replies]
        assert len({r[1]["data"]["id"] for r in replies}) == 1

    def protected_routes_need_a_token():
        for path in ("/api/v1/users/me", "/api/v1/cart", "/api/v1/enrollments/me", "/api/v1/notifications/me"):
            expect(call(None, "GET", path)[0], 401, detail=path)
        status, _, _ = http("GET", GATEWAY + "/api/v1/cart", headers={"Authorization": "Bearer not-a-token"})
        expect(status, 401)

    def internal_and_metrics_endpoints_are_closed():
        expect(call(student, "GET", "/api/v1/orders/internal/1")[0], 401, 403)
        expect(http("GET", "http://localhost:8084/api/v1/orders/internal/1")[0], 401, 403)
        expect(http("GET", "http://localhost:8084/actuator/prometheus")[0], 401)

    def student_cannot_create_a_course():
        status, body = call(student, "POST", "/api/v1/courses",
                            {"title": "x", "description": "x", "price": 1})
        expect(status, 403, detail=body)

    def draft_stays_hidden_after_update():
        course_id = new_course(teacher, 10, publish=False)
        expect(call(None, "GET", f"/api/v1/courses/{course_id}")[0], 404)
        status, body = call(teacher, "PUT", f"/api/v1/courses/{course_id}",
                            {"title": "Still a draft", "description": "e2e", "price": 11})
        expect(status, 200, detail=body)
        expect(call(None, "GET", f"/api/v1/courses/{course_id}")[0], 404)

    def cart_checkout_and_idempotent_payment():
        course_id = state["course"] = new_course(teacher, 50)
        status, body = call(student, "POST", "/api/v1/cart/items", {"courseId": course_id})
        expect(status, 200, detail=body)
        status, checkout = call(student, "POST", "/api/v1/cart/checkout")
        expect(status, 200, detail=checkout)
        order = state["order"] = {"id": checkout["orderId"], "totalAmount": checkout["totalAmount"]}
        key = uuid.uuid4().hex
        payment = state["payment"] = pay(student, order, key)
        assert pay(student, order, key)["id"] == payment["id"], "same key created a second payment"
        status, body = call(student, "GET", "/api/v1/cart")
        assert body["items"] == [], "cart was not emptied"

    def forged_webhook_is_rejected():
        expect(webhook(state["payment"], "SUCCEEDED", secret="wrong")[0], 401)
        assert order_status(student, state["order"]["id"]) == "PENDING_PAYMENT"

    def concurrent_webhooks_enroll_exactly_once():
        with futures.ThreadPoolExecutor(5) as pool:
            statuses = list(pool.map(lambda _: webhook(state["payment"], "SUCCEEDED")[0], range(5)))
        assert 200 in statuses and set(statuses) <= {200, 409}, statuses
        until(lambda: order_status(student, state["order"]["id"]) == "PAID", "order to be PAID")
        until(lambda: notifications(student, state["course"]), "enrollment notification")
        expect(webhook(state["payment"], "SUCCEEDED")[0], 200)
        time.sleep(8)
        assert len(enrollments(student, state["course"])) == 1
        assert len(notifications(student, state["course"])) == 1

    def other_users_cannot_read_my_data():
        expect(call(other, "GET", f"/api/v1/orders/{state['order']['id']}")[0], 400, 403, 404)
        expect(call(other, "GET", f"/api/v1/payments/{state['payment']['id']}")[0], 403, 404)
        enrollment = enrollments(student, state["course"])[0]
        expect(call(other, "GET", f"/api/v1/enrollments/{enrollment['id']}")[0], 400, 403, 404)
        note = notifications(student, state["course"])[0]
        expect(call(other, "PATCH", f"/api/v1/notifications/{note['id']}/read")[0], 403, 404)

    def client_cannot_choose_price_or_quantity():
        course_id = new_course(teacher, 75)
        order = new_order(student, course_id, unitPrice=0, courseTitle="free")
        assert float(order["totalAmount"]) == 75, order
        status, _ = call(student, "POST", "/api/v1/orders", {"items": [{"courseId": course_id, "quantity": 2}]})
        expect(status, 400)
        status, _ = call(student, "POST", "/api/v1/payments",
                         {"orderId": order["id"], "amount": 1, "currency": "USD"},
                         {"Idempotency-Key": uuid.uuid4().hex})
        expect(status, 400)

    def failed_payment_can_be_retried():
        course_id = new_course(teacher, 20)
        order = new_order(student, course_id)
        first = pay(student, order)
        expect(webhook(first, "FAILED")[0], 200)
        time.sleep(5)
        assert order_status(student, order["id"]) == "PENDING_PAYMENT"
        second = pay(student, order)
        assert second["providerPaymentId"] != first["providerPaymentId"]
        expect(webhook(second, "SUCCEEDED")[0], 200)
        until(lambda: enrollments(student, course_id), "enrollment after retry")

    def unpaid_order_expires_and_late_money_does_not_enroll():
        course_id = new_course(teacher, 30)
        order = new_order(student, course_id)
        payment = pay(student, order)
        until(lambda: order_status(student, order["id"]) == "CANCELLED", "order to expire", 150)
        expect(webhook(payment, "SUCCEEDED")[0], 200)
        time.sleep(10)
        assert order_status(student, order["id"]) == "CANCELLED"
        assert enrollments(student, course_id) == []

    def enrollment_recovers_after_an_outage():
        course_id = new_course(teacher, 40)
        order = new_order(student, course_id)
        payment = pay(student, order)
        stop("enrollment-service")
        try:
            expect(webhook(payment, "SUCCEEDED")[0], 200)
            until(lambda: order_status(student, order["id"]) == "PAID", "order to be PAID")
        finally:
            start("enrollment-service")
            wait_healthy("enrollment-service")
        until(lambda: enrollments(student, course_id), "enrollment after restart", 150)

    def catalogue_under_load():
        def one(_):
            began = time.time()
            status = http("GET", "http://localhost:8081/api/v1/courses?size=20")[0]
            return status, time.time() - began
        with futures.ThreadPoolExecutor(20) as pool:
            samples = list(pool.map(one, range(500)))
        assert all(s == 200 for s, _ in samples), {s for s, _ in samples}
        p95 = sorted(t for _, t in samples)[int(len(samples) * 0.95)]
        print(f"      500 requests, 20 concurrent, p95 = {p95 * 1000:.0f} ms")
        assert p95 < 2, f"p95 {p95:.2f}s"

    def gateway_rate_limit_applies():  # last: it uses up the request budget
        with futures.ThreadPoolExecutor(30) as pool:
            statuses = list(pool.map(lambda _: http("GET", GATEWAY + "/api/v1/courses")[0], range(150)))
        assert 429 in statuses, set(statuses)

    for test in (concurrent_first_login, protected_routes_need_a_token,
                 internal_and_metrics_endpoints_are_closed, student_cannot_create_a_course,
                 draft_stays_hidden_after_update, cart_checkout_and_idempotent_payment,
                 forged_webhook_is_rejected, concurrent_webhooks_enroll_exactly_once,
                 other_users_cannot_read_my_data, client_cannot_choose_price_or_quantity,
                 failed_payment_can_be_retried, unpaid_order_expires_and_late_money_does_not_enroll,
                 enrollment_recovers_after_an_outage, catalogue_under_load, gateway_rate_limit_applies):
        check(test.__name__.replace("_", " "), test)


def main():
    LOGS.mkdir(parents=True, exist_ok=True)
    try:
        for name in SERVICES:
            start(name)
        for name in SERVICES:
            wait_healthy(name)
        run_tests()
    finally:
        for name in list(processes):
            stop(name)
    failed = [name for name, error in results if error]
    print(f"\n{len(results) - len(failed)} passed, {len(failed)} failed")
    sys.exit(1 if failed or not results else 0)


if __name__ == "__main__":
    main()
