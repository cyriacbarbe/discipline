"use strict";
const p = new URLSearchParams(location.search);
const dispoA = Number(p.get("dispoA")) || 0;

document.getElementById("titre").textContent = (p.get("nom") || "Ce site") + " est bloqué";
document.getElementById("raison").textContent =
  p.get("limite") ? "Par « " + p.get("limite") + " » : " + (p.get("raison") || "limite atteinte") : "";
document.getElementById("geste").hidden = !p.get("geste");
document.title = "🔒 " + (p.get("nom") || "Bloqué");

function duree(ms) {
  const min = Math.floor(Math.max(0, ms) / 60000);
  if (min >= 60) {
    const h = Math.floor(min / 60), m = min % 60;
    return m === 0 ? h + " h" : h + " h " + String(m).padStart(2, "0");
  }
  return min >= 1 ? min + " min" : Math.floor(Math.max(0, ms) / 1000) + " s";
}

function majDispo() {
  const reste = dispoA - Date.now();
  document.getElementById("dispo").textContent = dispoA > 0
    ? (reste > 0 ? "De nouveau disponible dans " + duree(reste) : "De nouveau disponible : réessaie.")
    : "";
}
majDispo();
setInterval(majDispo, 1000);

// Réessayer : on retourne à la page ; si c'est encore bloqué, on revient ici aussitôt.
function reessayer() {
  const url = p.get("url");
  if (url && /^https?:/.test(url)) location.replace(url);
}
document.getElementById("reessayer").addEventListener("click", reessayer);
document.addEventListener("keydown", (e) => {
  if (e.key === "Enter") reessayer();
});
