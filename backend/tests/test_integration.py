"""End-to-end checks against a running AUTH HUB Keycloak. Stdlib only.
Env: KC_URL, KC_ADMIN, KC_ADMIN_PASSWORD, optional MAILPIT_URL (enables email OTP test), MAILPIT_SMTP_HOST."""
import base64, hashlib, hmac, html, json, os, re, secrets, struct, time, unittest
import urllib.error, urllib.parse, urllib.request
from http.cookiejar import CookieJar

KC = os.environ.get("KC_URL", "http://127.0.0.1:8080").rstrip("/")
REALM = "authhub"
ISS = f"{KC}/realms/{REALM}"
ANDROID = "authhub-android"
REDIRECT = "com.authhub.app:/oauth2redirect"
MAILPIT = os.environ.get("MAILPIT_URL")


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *a, **k):
        return None


def http(method, url, data=None, headers=None, opener=None, form=True):
    headers = dict(headers or {})
    body = None
    if data is not None:
        if form:
            body = urllib.parse.urlencode(data).encode(); headers.setdefault("Content-Type", "application/x-www-form-urlencoded")
        else:
            body = json.dumps(data).encode(); headers.setdefault("Content-Type", "application/json")
    op = opener or urllib.request.build_opener(NoRedirect)
    try:
        r = op.open(urllib.request.Request(url, data=body, headers=headers, method=method))
        return r.status, dict(r.headers), r.read().decode()
    except urllib.error.HTTPError as e:
        return e.code, dict(e.headers), e.read().decode()


def admin_token():
    s, _, b = http("POST", f"{KC}/realms/master/protocol/openid-connect/token", {
        "client_id": "admin-cli", "grant_type": "password",
        "username": os.environ["KC_ADMIN"], "password": os.environ["KC_ADMIN_PASSWORD"]})
    assert s == 200, b
    return json.loads(b)["access_token"]


def admin(method, path, body=None):
    s, h, b = http(method, f"{KC}/admin/realms/{REALM}{path}", body,
                   {"Authorization": "Bearer " + admin_token()}, form=False)
    return s, h, (json.loads(b) if b.strip().startswith(("{", "[")) else b)


def totp(secret_b32, t=None, step=30, digits=6):
    key = base64.b32decode(secret_b32.replace(" ", "").upper() + "=" * (-len(secret_b32.replace(" ", "")) % 8))
    counter = int((t or time.time()) // step)
    h = hmac.new(key, struct.pack(">Q", counter), hashlib.sha1).digest()
    o = h[-1] & 0x0F
    return str((struct.unpack(">I", h[o:o + 4])[0] & 0x7FFFFFFF) % 10 ** digits).zfill(digits)


def pkce():
    v = base64.urlsafe_b64encode(secrets.token_bytes(32)).rstrip(b"=").decode()
    c = base64.urlsafe_b64encode(hashlib.sha256(v.encode()).digest()).rstrip(b"=").decode()
    return v, c


def form_action(page):
    m = re.search(r'<form[^>]*action="([^"]+)"', page)
    assert m, page[:2000]
    return html.unescape(m.group(1))


class LocalJar(CookieJar):
    """Keycloak marks cookies Secure. Production is HTTPS; for plain-HTTP localhost tests we relax the flag."""
    def extract_cookies(self, response, request):
        super().extract_cookies(response, request)
        if urllib.parse.urlparse(KC).scheme == "http":
            for c in self:
                c.secure = False


class Browser:
    def __init__(self):
        self.op = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(LocalJar()), NoRedirect)

    def get(self, url):
        return http("GET", url, opener=self.op)

    def post(self, url, data):
        return http("POST", url, data, opener=self.op)

    def follow(self, status, headers, body):
        while status in (302, 303) and not headers["Location"].startswith(REDIRECT):
            status, headers, body = self.get(urllib.parse.urljoin(KC, headers["Location"]))
        return status, headers, body


def make_user(username, password="Correct-Horse-9-Battery", email=None, verified=False, actions=()):
    s, h, b = admin("GET", f"/users?exact=true&username={username}")
    for u in b:
        admin("DELETE", f"/users/{u['id']}")
    s, h, b = admin("POST", "/users", {"username": username, "enabled": True, "email": email,
                                       "emailVerified": verified, "firstName": "Test", "lastName": "User",
                                       "requiredActions": list(actions),
                                       "credentials": [{"type": "password", "value": password, "temporary": False}]})
    assert s == 201, b
    return h["Location"].rsplit("/", 1)[1]


def start_login(browser, challenge, state="st"):
    q = urllib.parse.urlencode({"client_id": ANDROID, "redirect_uri": REDIRECT, "response_type": "code",
                                "scope": "openid profile email", "state": state,
                                "code_challenge": challenge, "code_challenge_method": "S256"})
    s, h, b = browser.get(f"{ISS}/protocol/openid-connect/auth?{q}")
    assert s == 200, (s, b[:500])
    return b


def code_from(headers):
    loc = headers["Location"]
    assert loc.startswith(REDIRECT), loc
    return urllib.parse.parse_qs(urllib.parse.urlparse(loc).query)["code"][0]


def exchange(code, verifier):
    return http("POST", f"{ISS}/protocol/openid-connect/token", {
        "grant_type": "authorization_code", "client_id": ANDROID, "code": code,
        "redirect_uri": REDIRECT, "code_verifier": verifier})


class IntegrationTest(unittest.TestCase):
    def test_01_discovery_advertises_pkce_s256(self):
        s, _, b = http("GET", f"{ISS}/.well-known/openid-configuration")
        self.assertEqual(s, 200)
        d = json.loads(b)
        self.assertEqual(d["issuer"], ISS)
        self.assertIn("S256", d["code_challenge_methods_supported"])

    def test_02_security_headers(self):
        _, c = pkce()
        s, h, _ = http("GET", f"{ISS}/protocol/openid-connect/auth?client_id={ANDROID}&redirect_uri={urllib.parse.quote(REDIRECT)}&response_type=code&code_challenge={c}&code_challenge_method=S256")
        self.assertEqual(h.get("X-Content-Type-Options"), "nosniff")
        self.assertIn("frame-ancestors 'self'", h.get("Content-Security-Policy", ""))

    def test_03_unregistered_redirect_uri_rejected(self):
        v, c = pkce()
        q = urllib.parse.urlencode({"client_id": ANDROID, "redirect_uri": "https://evil.example/cb",
                                    "response_type": "code", "code_challenge": c, "code_challenge_method": "S256"})
        s, h, b = http("GET", f"{ISS}/protocol/openid-connect/auth?{q}")
        self.assertEqual(s, 400)
        self.assertIn("redirect_uri", b)

    def test_04_pkce_required(self):
        q = urllib.parse.urlencode({"client_id": ANDROID, "redirect_uri": REDIRECT, "response_type": "code", "scope": "openid"})
        s, h, b = http("GET", f"{ISS}/protocol/openid-connect/auth?{q}")
        self.assertIn(s, (302, 303))
        self.assertIn("error=invalid_request", h["Location"])
        self.assertIn("code_challenge", urllib.parse.unquote(h["Location"]))

    def test_05_password_grant_disabled(self):
        make_user("it-pw")
        s, _, b = http("POST", f"{ISS}/protocol/openid-connect/token", {
            "grant_type": "password", "client_id": ANDROID, "username": "it-pw", "password": "Correct-Horse-9-Battery"})
        self.assertEqual(s, 400)
        self.assertIn("unauthorized_client", b)

    def test_06_code_flow_pkce_rotation_sessions_and_revocation(self):
        make_user("it-flow")
        br = Browser(); v, c = pkce()
        page = start_login(br, c)
        s, h, b = br.follow(*br.post(form_action(page), {"username": "it-flow", "password": "Correct-Horse-9-Battery"}))
        # wrong verifier is rejected
        s2, _, b2 = exchange(code_from(h), pkce()[0])
        self.assertEqual(s2, 400); self.assertIn("invalid_grant", b2)
        # fresh login in a new browser, correct verifier
        br = Browser(); v, c = pkce()
        page = start_login(br, c)
        s, h, b = br.follow(*br.post(form_action(page), {"username": "it-flow", "password": "Correct-Horse-9-Battery"}))
        code = code_from(h)
        s, _, b = exchange(code, v)
        self.assertEqual(s, 200, b)
        tok = json.loads(b)
        # authorization code replay is rejected AND revokes what the code produced (RFC 6749 s4.1.2)
        s, _, b = exchange(code, v)
        self.assertEqual(s, 400)
        s, _, b = http("POST", f"{ISS}/protocol/openid-connect/token", {"grant_type": "refresh_token", "client_id": ANDROID, "refresh_token": tok["refresh_token"]})
        self.assertEqual(s, 400, "tokens from a replayed code must be revoked")
        br = Browser(); v, c = pkce()
        page = start_login(br, c)
        s, h, b = br.follow(*br.post(form_action(page), {"username": "it-flow", "password": "Correct-Horse-9-Battery"}))
        s, _, b = exchange(code_from(h), v)
        self.assertEqual(s, 200, b)
        tok = json.loads(b)
        # refresh token rotation: first use OK, reuse of old token fails
        s, _, b = http("POST", f"{ISS}/protocol/openid-connect/token", {"grant_type": "refresh_token", "client_id": ANDROID, "refresh_token": tok["refresh_token"]})
        self.assertEqual(s, 200, b)
        new = json.loads(b)
        s, _, b = http("POST", f"{ISS}/protocol/openid-connect/token", {"grant_type": "refresh_token", "client_id": ANDROID, "refresh_token": tok["refresh_token"]})
        self.assertEqual(s, 400); self.assertIn("invalid_grant", b)
        # reuse detection kills the session: even the newest refresh token is now dead
        s, _, b = http("POST", f"{ISS}/protocol/openid-connect/token", {"grant_type": "refresh_token", "client_id": ANDROID, "refresh_token": new["refresh_token"]})
        self.assertEqual(s, 400, "refresh-token reuse must revoke the session")
        br = Browser(); v, c = pkce()
        page = start_login(br, c)
        s, h, b = br.follow(*br.post(form_action(page), {"username": "it-flow", "password": "Correct-Horse-9-Battery"}))
        s, _, b = exchange(code_from(h), v)
        new = json.loads(b)
        # account API (device / session management) with the app's access token
        auth = {"Authorization": "Bearer " + new["access_token"], "Accept": "application/json"}
        s, _, b = http("GET", f"{ISS}/account/sessions/devices", headers=auth)
        self.assertEqual(s, 200, b)
        devices = json.loads(b)
        sessions = [ss for d in devices for ss in d["sessions"]]
        self.assertTrue(sessions)
        p = new["access_token"].split(".")[1]; sid = json.loads(base64.urlsafe_b64decode(p + "=" * (-len(p) % 4)))["sid"]
        self.assertIn(sid, [x["id"] for x in sessions])
        s, _, b = http("DELETE", f"{ISS}/account/sessions/{sid}", headers=auth)
        self.assertIn(s, (200, 204), b)
        s, _, b = http("POST", f"{ISS}/protocol/openid-connect/token", {"grant_type": "refresh_token", "client_id": ANDROID, "refresh_token": new["refresh_token"]})
        self.assertEqual(s, 400, "refresh must fail after session revocation")

    def test_07_brute_force_lockout(self):
        uid = make_user("it-brute")
        for _ in range(6):
            br = Browser(); _, c = pkce()
            page = start_login(br, c)
            br.post(form_action(page), {"username": "it-brute", "password": "wrong-password-123"})
        # even the correct password is now refused while the account is temporarily locked
        br = Browser(); _, c = pkce()
        page = start_login(br, c)
        s, h, _ = br.post(form_action(page), {"username": "it-brute", "password": "Correct-Horse-9-Battery"})
        self.assertFalse(h.get("Location", "").startswith(REDIRECT), "locked account must not log in")
        s, _, b = admin("GET", f"/attack-detection/brute-force/users/{uid}")
        self.assertTrue(b["disabled"], b)
        admin("DELETE", f"/attack-detection/brute-force/users/{uid}")

    def test_08_totp_enrolment_login_and_replay_prevention(self):
        make_user("it-totp", actions=["CONFIGURE_TOTP"])
        br = Browser(); v, c = pkce()
        page = start_login(br, c)
        s, h, page = br.follow(*br.post(form_action(page), {"username": "it-totp", "password": "Correct-Horse-9-Battery"}))
        manual = re.search(r'href="([^"]*mode=manual[^"]*)"', page)
        if manual:
            s, h, page = br.get(html.unescape(manual.group(1)))
        m = re.search(r'id="kc-totp-secret-key"[^>]*>\s*([A-Z2-7 ]+)<', page)
        self.assertTrue(m, page[:3000])
        secret = m.group(1).replace(" ", "")
        hidden = html.unescape(re.search(r'name="totpSecret"[^>]*value="([^"]*)"', page).group(1))
        s, h, page = br.follow(*br.post(form_action(page), {"totp": totp(secret), "totpSecret": hidden, "userLabel": "test", "mode": "manual"}))
        if s == 200 and "recovery" in page.lower():   # recovery codes setup follows OTP setup
            act = form_action(page)
            gen = re.search(r'name="generatedRecoveryAuthnCodes"\s+value="([^"]+)"', page)
            at = re.search(r'name="generatedAt"\s+value="([^"]+)"', page)
            data = {"generatedRecoveryAuthnCodes": gen.group(1) if gen else "", "generatedAt": at.group(1) if at else "", "userLabel": "", "kcRecoveryCodesConfirmation": "on"}
            s, h, page = br.follow(*br.post(act, data))
        self.assertTrue(h.get("Location", "").startswith(REDIRECT), page[:1500])
        # Second login in a new browser requires TOTP; a code already used in this step is rejected
        used = totp(secret)
        br2 = Browser(); v, c = pkce()
        page = start_login(br2, c)
        s, h, page = br2.follow(*br2.post(form_action(page), {"username": "it-totp", "password": "Correct-Horse-9-Battery"}))
        self.assertIn("otp", page.lower())
        s, h, page = br2.follow(*br2.post(form_action(page), {"otp": used}))
        self.assertFalse(h.get("Location", "").startswith(REDIRECT), "reused TOTP must be rejected")
        nxt = int(time.time() // 30 + 1) * 30
        time.sleep(max(0, nxt - time.time()) + 1)
        s, h, page = br2.follow(*br2.post(form_action(page), {"otp": totp(secret)}))
        self.assertTrue(h.get("Location", "").startswith(REDIRECT), page[:1500])

    @unittest.skipUnless(MAILPIT, "MAILPIT_URL not set")
    def test_09_email_otp(self):
        admin("PUT", "", {"smtpServer": {"host": os.environ.get("MAILPIT_SMTP_HOST", "mailpit"), "port": "1025", "from": "noreply@authhub.local", "fromDisplayName": "AUTH HUB"}})
        http("DELETE", f"{MAILPIT}/api/v1/messages")
        make_user("it-email", email="it-email@example.com", verified=True)
        br = Browser(); v, c = pkce()
        page = start_login(br, c)
        s, h, page = br.follow(*br.post(form_action(page), {"username": "it-email", "password": "Correct-Horse-9-Battery"}))
        self.assertIn("code", page.lower())
        time.sleep(2)
        _, _, msgs = http("GET", f"{MAILPIT}/api/v1/messages")
        mid = json.loads(msgs)["messages"][0]["ID"]
        _, _, msg = http("GET", f"{MAILPIT}/api/v1/message/{mid}")
        code = re.search(r"\b(\d{6})\b", json.loads(msg)["Text"]).group(1)
        s, h, page2 = br.follow(*br.post(form_action(page), {"code": "000000" if code != "000000" else "111111"}))
        self.assertFalse(h.get("Location", "").startswith(REDIRECT))
        s, h, _ = br.follow(*br.post(form_action(page2), {"code": code}))
        self.assertTrue(h.get("Location", "").startswith(REDIRECT))
        admin("PUT", "", {"smtpServer": {}})


if __name__ == "__main__":
    unittest.main(verbosity=2)
