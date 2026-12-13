"""Browser end-to-end test of the sample SPA against a running AUTH HUB (Playwright, Chromium).
Env: KC_URL, KC_ADMIN, KC_ADMIN_PASSWORD. Serves the sample on http://localhost:5173."""
import os, subprocess, sys, time, json, urllib.request, urllib.parse
sys.path.insert(0, os.path.join(os.path.dirname(__file__), "../../../backend/tests"))
from test_integration import make_user, admin, http  # reuse admin helpers
import re
from playwright.sync_api import sync_playwright

here = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
srv = subprocess.Popen([sys.executable, "-m", "http.server", "5173", "--bind", "127.0.0.1"], cwd=here, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
try:
    time.sleep(1)
    MAILPIT = os.environ["MAILPIT_URL"]
    admin("PUT", "", {"smtpServer": {"host": os.environ.get("MAILPIT_SMTP_HOST", "mailpit"), "port": "1025", "from": "noreply@authhub.local", "fromDisplayName": "AUTH HUB"}})
    http("DELETE", f"{MAILPIT}/api/v1/messages")
    make_user("sample-user", email="sample@example.com", verified=True)
    with sync_playwright() as p:
        b = p.chromium.launch()
        page = b.new_page()
        page.goto("http://localhost:5173/")
        page.click("#login")
        page.wait_for_url("**/realms/authhub/**")
        page.fill("#username", "sample-user"); page.fill("#password", "Correct-Horse-9-Battery")
        page.click("#kc-login")
        page.wait_for_selector("#code", timeout=20000)          # email OTP second factor
        time.sleep(2)
        mid = json.loads(http("GET", f"{MAILPIT}/api/v1/messages")[2])["messages"][0]["ID"]
        code = re.search(r"\b(\d{6})\b", json.loads(http("GET", f"{MAILPIT}/api/v1/message/{mid}")[2])["Text"]).group(1)
        page.fill("#code", code); page.click("#kc-email-otp-form input[type=submit]")
        page.wait_for_selector("#userinfo", timeout=20000)
        info = json.loads(page.inner_text("#userinfo"))
        assert info["preferred_username"] == "sample-user", info
        page.screenshot(path=os.path.join(here, "tests", "signed-in.png"))
        page.click("#logout"); page.wait_for_selector("#login:not([hidden])", timeout=20000)
        print("SAMPLE E2E OK:", info["preferred_username"])
        b.close()
finally:
    srv.terminate()
    try: admin("PUT", "", {"smtpServer": {}})
    except Exception: pass
