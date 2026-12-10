package fr.discipline.app;

import android.content.Context;

import org.json.JSONObject;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Le pendant PC du service d'accessibilité : toutes les 2 s, regarde ce qui
 * est au premier plan (un onglet de Firefox, signalé par l'extension, ou une
 * appli Windows connue), le tient dans le {@link Journal} et demande au
 * {@link Moteur} s'il faut bloquer. Le moteur et le journal sont ceux du
 * téléphone, compilés tels quels.
 *
 * Écarts voulus avec le téléphone :
 * - les listes blanches (« tout sauf ») ne s'appliquent pas au PC : elles
 *   bloqueraient tout Firefox et toutes les applis Windows ;
 * - ce qui demande un geste (badge NFC, friction, durée choisie, session à
 *   lancer) se fait sur le téléphone ; le PC bloque en attendant et suit dès
 *   la synchro suivante (une minute au plus).
 */
final class Surveillant {
    /** Ce que le PC répond pour une clé : bloquée ou non, et pourquoi. */
    static final class Decision {
        String cle;
        String nom;
        boolean bloque;
        String limite;
        String raison;
        long dispoA;
        /** La limite attend un geste sur le téléphone (badge, friction, durée à choisir, session). */
        boolean geste;
        String bulle;

        JSONObject json() {
            return new JSONObject().put("cle", cle).put("nom", nom).put("bloque", bloque)
                    .put("limite", limite == null ? "" : limite).put("raison", raison == null ? "" : raison)
                    .put("dispoA", dispoA).put("geste", geste).put("bulle", bulle == null ? "" : bulle);
        }
    }

    interface Annonce {
        void dire(String titre, String texte);
    }

    private final Context contexte;
    private final PremierPlan premierPlan;
    private final Annonce annonce;
    private final Journal journal;
    private Moteur moteur;

    private String courante;
    private long dernierTic;
    private final Map<String, Long> restantsPrecedents = new HashMap<>();

    /** Dernier état envoyé par l'extension Firefox. */
    private String adresseFirefox = "";
    private boolean focusFirefox;
    private long firefoxA;
    private String bulleFirefox;

    /** Appli Windows fermée récemment : on ne le redit pas à chaque tic. */
    private String dernierBloque;
    private long dernierBlocage;
    private int insistances;

    Surveillant(Context contexte, PremierPlan premierPlan, Annonce annonce) {
        this.contexte = contexte;
        this.premierPlan = premierPlan;
        this.annonce = annonce;
        journal = Journal.get(contexte);
        moteur = new Moteur(contexte);
    }

    /** Le réglage du téléphone vient d'être relu : le moteur repart sur le nouveau. */
    synchronized void reglageChange() {
        moteur = new Moteur(contexte);
        restantsPrecedents.clear();
    }

    synchronized boolean firefoxRelie() {
        return System.currentTimeMillis() - firefoxA < 10_000L;
    }

    synchronized String courante() {
        return courante;
    }

    /** Message de l'extension : l'adresse de l'onglet actif et si Firefox a la main. Rend la décision pour cet onglet. */
    synchronized JSONObject firefox(JSONObject message) {
        adresseFirefox = message.optString("url");
        focusFirefox = message.optBoolean("focus");
        firefoxA = System.currentTimeMillis();
        tic();
        String cle = cleFirefox();
        JSONObject r = new JSONObject().put("type", "decision");
        if (cle != null) {
            Decision d = decider(cle, Horloge.maintenant(), false);
            if (d != null) {
                d.bulle = bulleFirefox;
                r = d.json().put("type", "decision");
            }
        }
        bulleFirefox = null;
        // L'extension retrouve l'onglet et l'adresse dont il s'agit, même s'il a changé entre-temps.
        return r.put("onglet", message.optInt("onglet", -1)).put("url", adresseFirefox);
    }

    private String cleFirefox() {
        String u = adresseFirefox;
        if (u == null || !(u.startsWith("http://") || u.startsWith("https://"))) {
            return null;
        }
        return Sites.cleDeLAdresse(u, Donnees.get(contexte).motsCles());
    }

    synchronized void tic() {
        long maintenant = Horloge.maintenant();
        if (dernierTic > 0 && maintenant - dernierTic > 15_000L && courante != null) {
            // Veille ou PC figé : le passage s'arrête au dernier relevé, pas maintenant.
            journal.fermer(dernierTic);
            courante = null;
        }
        dernierTic = maintenant;

        PremierPlan.Fenetre fenetre = premierPlan.actuelle();
        boolean extension = System.currentTimeMillis() - firefoxA < 6000L && focusFirefox;
        String cle;
        boolean dansFirefox;
        if (fenetre == null) {
            dansFirefox = true; // relevé Windows en panne : on se fie à l'extension seule
            cle = extension ? cleFirefox() : null;
        } else if (fenetre.firefox()) {
            dansFirefox = true;
            cle = System.currentTimeMillis() - firefoxA < 6000L ? cleFirefox() : null;
        } else {
            dansFirefox = false;
            cle = Applications.paquetDuProcessus(fenetre.processus);
        }

        boolean changement = !Objects.equals(cle, courante);
        if (changement) {
            if (cle == null) {
                journal.fermer(maintenant);
            } else {
                journal.ouvrir(cle, maintenant);
            }
            courante = cle;
        }
        if (cle == null) {
            return;
        }
        Decision d = decider(cle, maintenant, true);
        if (d == null) {
            return;
        }
        if (d.bulle != null) {
            if (dansFirefox) {
                bulleFirefox = d.bulle;
            } else {
                annonce.dire("Discipline", d.bulle);
            }
        }
        if (!d.bloque) {
            return;
        }
        journal.fermer(maintenant);
        courante = null;
        if (dansFirefox) {
            return; // l'extension reçoit la décision et pose la page de blocage
        }
        boolean meme = cle.equals(dernierBloque) && maintenant - dernierBlocage < 30_000L;
        insistances = meme ? insistances + 1 : 0;
        PremierPlan.fermer(fenetre.pid, insistances >= 3);
        if (!meme) {
            String dispo = d.dispoA > maintenant ? ", de nouveau dans " + Ui.duree(d.dispoA - maintenant) : "";
            annonce.dire("🔒 " + d.nom + " est bloquée", "« " + d.limite + " » : " + d.raison + dispo);
            dernierBlocage = maintenant;
        }
        dernierBloque = cle;
    }

    /**
     * Même ordre que le service du téléphone : une session en cours libère
     * tout ; sinon la première limite qui bloque l'emporte, et les autres
     * donnent leurs bulles. avecBulles = false pour une simple question.
     */
    private Decision decider(String cle, long maintenant, boolean avecBulles) {
        Donnees donnees = Donnees.get(contexte);
        Decision d = new Decision();
        d.cle = cle;
        d.nom = Applications.nom(contexte, cle);
        Limite session = moteur.sessionEnCours(cle, maintenant);
        if (session != null && !session.toutSauf) {
            long restant = moteur.finSession(session, maintenant) - maintenant;
            Long avant = avecBulles ? restantsPrecedents.put(session.id, restant) : null;
            if (avant != null && avant > 30_000L && restant <= 30_000L && restant > 0) {
                d.bulle = "⏳ Session « " + session.nomAffiche(donnees) + " » : plus que 30 s";
            }
            return d;
        }
        List<Limite> limites = moteur.limitesPour(cle, maintenant);
        for (Limite l : limites) {
            if (l.toutSauf) {
                continue;
            }
            Moteur.Resultat r = moteur.evaluer(l, maintenant);
            if (r.bloque) {
                if (!d.bloque) {
                    d.bloque = true;
                    d.limite = l.nomAffiche(donnees);
                    d.raison = r.cause == null ? "limite atteinte" : r.cause.resume();
                    d.dispoA = r.dispoA;
                    int type = r.cause == null ? 0 : r.cause.type;
                    d.geste = type == Condition.FRICTION || type == Condition.NFC || type == Condition.DUREE_CHOISIE
                            || moteur.sessionPossible(cle, maintenant) != null;
                }
            } else if (avecBulles && d.bulle == null) {
                d.bulle = bulle(l, d.nom, r.restant);
            }
        }
        return d;
    }

    /** Reprise de BlocageAccessibilityService.bulles : un seuil franchi depuis le dernier tic. */
    private String bulle(Limite l, String nom, long restant) {
        Long precedent = restantsPrecedents.put(l.id, restant);
        if (l.bulles.isEmpty() || restant == Long.MAX_VALUE || restant <= 0) {
            return null;
        }
        long avant = precedent == null ? Long.MAX_VALUE : precedent;
        for (int seuil : l.bulles) {
            long ms = seuil * 60_000L;
            if (avant > ms && restant <= ms) {
                long minutes = Math.max(1, (restant + 59_999L) / 60_000L);
                return "⏳ " + nom + " : plus que " + minutes + " min";
            }
        }
        return null;
    }
}
