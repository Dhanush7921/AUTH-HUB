import { handleCallback } from "./authhub.js";
try { await handleCallback(window.AUTHHUB); window.location.replace("/"); }
catch (e) { const m = document.getElementById("msg"); m.className = "error"; m.textContent = e.message; }
