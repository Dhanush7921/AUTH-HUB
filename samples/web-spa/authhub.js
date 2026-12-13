// Minimal, dependency-free OpenID Connect client for browser apps: Authorization Code + PKCE (S256).
// Tokens are kept in memory/sessionStorage only for this demo; production SPAs should prefer a backend-for-frontend.
const b64url = (buf) => btoa(String.fromCharCode(...new Uint8Array(buf))).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
const random = (n = 32) => b64url(crypto.getRandomValues(new Uint8Array(n)));

export async function discover(issuer) {
  const r = await fetch(`${issuer}/.well-known/openid-configuration`);
  if (!r.ok) throw new Error(`Discovery failed: ${r.status}`);
  const d = await r.json();
  if (d.issuer !== issuer) throw new Error("Issuer mismatch");
  return d;
}

export async function login(cfg) {
  const meta = await discover(cfg.issuer);
  const verifier = random(48);
  const challenge = b64url(await crypto.subtle.digest("SHA-256", new TextEncoder().encode(verifier)));
  const state = random(16), nonce = random(16);
  sessionStorage.setItem("authhub.pkce", JSON.stringify({ verifier, state, nonce }));
  const u = new URL(meta.authorization_endpoint);
  Object.entries({ client_id: cfg.clientId, redirect_uri: cfg.redirectUri, response_type: "code", scope: cfg.scope,
    state, nonce, code_challenge: challenge, code_challenge_method: "S256" }).forEach(([k, v]) => u.searchParams.set(k, v));
  window.location.assign(u.toString());
}

export async function handleCallback(cfg) {
  const p = new URLSearchParams(window.location.search);
  const saved = JSON.parse(sessionStorage.getItem("authhub.pkce") || "null");
  sessionStorage.removeItem("authhub.pkce");
  if (p.get("error")) throw new Error(p.get("error_description") || p.get("error"));
  if (!saved || p.get("state") !== saved.state) throw new Error("State mismatch (possible CSRF)");
  const meta = await discover(cfg.issuer);
  const r = await fetch(meta.token_endpoint, { method: "POST", headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({ grant_type: "authorization_code", client_id: cfg.clientId, code: p.get("code"),
      redirect_uri: cfg.redirectUri, code_verifier: saved.verifier }) });
  const tokens = await r.json();
  if (!r.ok) throw new Error(tokens.error_description || tokens.error);
  const claims = JSON.parse(atob(tokens.id_token.split(".")[1].replace(/-/g, "+").replace(/_/g, "/")));
  if (claims.nonce !== saved.nonce) throw new Error("Nonce mismatch");
  // NOTE: the ID token signature should be verified against the JWKS by your backend before trusting claims.
  sessionStorage.setItem("authhub.tokens", JSON.stringify(tokens));
  return { tokens, claims };
}

export async function userinfo(cfg) {
  const t = JSON.parse(sessionStorage.getItem("authhub.tokens") || "null");
  if (!t) return null;
  const meta = await discover(cfg.issuer);
  const r = await fetch(meta.userinfo_endpoint, { headers: { Authorization: `Bearer ${t.access_token}` } });
  return r.ok ? r.json() : null;
}

export async function logout(cfg) {
  const t = JSON.parse(sessionStorage.getItem("authhub.tokens") || "null");
  sessionStorage.removeItem("authhub.tokens");
  const meta = await discover(cfg.issuer);
  const u = new URL(meta.end_session_endpoint);
  u.searchParams.set("client_id", cfg.clientId);
  u.searchParams.set("post_logout_redirect_uri", cfg.postLogoutRedirectUri);
  if (t?.id_token) u.searchParams.set("id_token_hint", t.id_token);
  window.location.assign(u.toString());
}
