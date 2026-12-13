#!/usr/bin/env python3
"""Idempotently create the 'authhub browser' flow (password + TOTP / passkey / recovery code / email OTP)
and bind it as the realm browser flow. Usage: KC_URL=... KC_ADMIN=... KC_ADMIN_PASSWORD=... configure_flows.py"""
import json, os, urllib.request, urllib.parse

KC = os.environ.get("KC_URL", "http://127.0.0.1:8080").rstrip("/")
REALM = os.environ.get("KC_REALM", "authhub")
FLOW = "authhub browser"

def req(method, path, body=None, token=None, form=None):
    data, headers = None, {}
    if form is not None:
        data = urllib.parse.urlencode(form).encode(); headers["Content-Type"] = "application/x-www-form-urlencoded"
    elif body is not None:
        data = json.dumps(body).encode(); headers["Content-Type"] = "application/json"
    if token: headers["Authorization"] = "Bearer " + token
    r = urllib.request.urlopen(urllib.request.Request(KC + path, data=data, headers=headers, method=method))
    raw = r.read()
    return json.loads(raw) if raw else None

tok = req("POST", "/realms/master/protocol/openid-connect/token", form={
    "client_id": "admin-cli", "grant_type": "password",
    "username": os.environ["KC_ADMIN"], "password": os.environ["KC_ADMIN_PASSWORD"]})["access_token"]
A = f"/admin/realms/{REALM}"
flows = {f["alias"]: f for f in req("GET", A + "/authentication/flows", token=tok)}
if FLOW not in flows:
    req("POST", A + "/authentication/flows/browser/copy", {"newName": FLOW}, tok)
q = urllib.parse.quote(FLOW)
execs = req("GET", f"{A}/authentication/flows/{q}/executions", token=tok)
sub = next(e for e in execs if e.get("authenticationFlow") and "2FA" in e["displayName"])
if not any(e.get("providerId") == "authhub-email-otp" for e in execs):
    req("POST", f"{A}/authentication/flows/{urllib.parse.quote(sub['displayName'])}/executions/execution",
        {"provider": "authhub-email-otp"}, tok)
    execs = req("GET", f"{A}/authentication/flows/{q}/executions", token=tok)
want = {"auth-otp-form": "ALTERNATIVE", "webauthn-authenticator": "ALTERNATIVE",
        "auth-recovery-authn-code-form": "ALTERNATIVE", "authhub-email-otp": "ALTERNATIVE"}
for e in execs:
    p = e.get("providerId")
    if p in want and e["requirement"] != want[p]:
        e["requirement"] = want[p]
        req("PUT", f"{A}/authentication/flows/{q}/executions", e, tok)
realm = req("GET", A, token=tok)
if realm.get("browserFlow") != FLOW:
    req("PUT", A, {"browserFlow": FLOW}, tok)
for e in req("GET", f"{A}/authentication/flows/{q}/executions", token=tok):
    print(e["level"], e["displayName"], e["requirement"])
