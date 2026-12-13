// Edit for your deployment. The client must exist in the authhub realm with this exact redirect URI.
window.AUTHHUB = {
  issuer: "http://localhost:8080/realms/authhub",
  clientId: "authhub-sample-web",
  redirectUri: window.location.origin + "/callback.html",
  postLogoutRedirectUri: window.location.origin + "/",
  scope: "openid profile email",
};
