// Discipline pour Firefox : signale l'onglet actif au programme du PC (par la
// messagerie native) toutes les 2 s et à chaque changement ; le programme compte
// le temps, demande au moteur du téléphone, et répond s'il faut bloquer.
"use strict";

const HOTE = "discipline";
let port = null;
let focus = true;
let veille = "active";

function connecter() {
  try {
    port = browser.runtime.connectNative(HOTE);
  } catch (e) {
    port = null;
    setTimeout(connecter, 10000);
    return;
  }
  port.onMessage.addListener(recevoir);
  port.onDisconnect.addListener(() => {
    port = null;
    setTimeout(connecter, 10000);
  });
  signaler();
}

async function signaler() {
  if (!port) return;
  let onglet = null;
  try {
    [onglet] = await browser.tabs.query({ active: true, lastFocusedWindow: true });
  } catch (e) {
    // fenêtre en train de se fermer
  }
  const verrouille = veille === "locked";
  const url = onglet && /^https?:/.test(onglet.url) && !verrouille ? onglet.url : "";
  try {
    port.postMessage({ url, focus: focus && !verrouille, onglet: onglet ? onglet.id : -1 });
  } catch (e) {
    port = null;
  }
}

function recevoir(m) {
  if (m.type !== "decision" || m.onglet < 0 || !m.cle) return;
  if (m.bloque) {
    const p = new URLSearchParams({
      nom: m.nom, limite: m.limite, raison: m.raison,
      dispoA: String(m.dispoA), geste: m.geste ? "1" : "", url: m.url,
    });
    browser.tabs.update(m.onglet, { url: browser.runtime.getURL("bloque.html") + "?" + p });
  } else if (m.bulle) {
    bulle(m.onglet, m.bulle);
  }
}

// Une bulle en haut de la page, 3 s, qui ne gêne pas les clics.
function bulle(onglet, texte) {
  const code = `(() => {
    const b = document.createElement("div");
    b.textContent = ${JSON.stringify(texte)};
    b.style.cssText = "position:fixed;top:56px;left:50%;transform:translateX(-50%);z-index:2147483647;" +
      "background:rgba(28,31,36,.94);color:#fff;font:15px system-ui,sans-serif;padding:14px 21px;" +
      "border-radius:20px;pointer-events:none;box-shadow:0 4px 16px rgba(0,0,0,.4)";
    document.documentElement.appendChild(b);
    setTimeout(() => b.remove(), 3000);
  })();`;
  browser.tabs.executeScript(onglet, { code }).catch(() => {
    // page protégée (about:, addons.mozilla.org) : une notification à la place
    browser.notifications && browser.notifications.create({ type: "basic", title: "Discipline", message: texte });
  });
}

browser.tabs.onActivated.addListener(signaler);
browser.tabs.onUpdated.addListener((id, change, onglet) => {
  if (onglet.active && change.url) signaler();
});
browser.windows.onFocusChanged.addListener((fenetre) => {
  focus = fenetre !== browser.windows.WINDOW_ID_NONE;
  signaler();
});
browser.idle.onStateChanged.addListener((etat) => {
  veille = etat;
  signaler();
});
setInterval(signaler, 2000);
connecter();
