import { login, logout, userinfo } from "./authhub.js";
const cfg = window.AUTHHUB;
document.getElementById("login").onclick = () => login(cfg);
document.getElementById("logout").onclick = () => logout(cfg);
const me = await userinfo(cfg).catch(() => null);
if (me) {
  const pre = document.createElement("pre"); pre.id = "userinfo"; pre.textContent = JSON.stringify(me, null, 2);
  document.getElementById("out").append(pre);
  document.getElementById("login").hidden = true; document.getElementById("logout").hidden = false;
}
