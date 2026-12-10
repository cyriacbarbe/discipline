package fr.discipline.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.lang.reflect.Field;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Pendant PC de Synchro.java : chaque minute, envoie les passages du PC
 * (appareil « pc ») et reçoit le réglage du téléphone et les passages des
 * autres appareils. Le PC n'envoie jamais de réglage et n'appelle jamais
 * /api/lier : c'est le téléphone qui a fixé le code, le PC ne fait que le
 * présenter (un code faux rend « null » à /api/recevoir).
 */
final class SynchroPc {
    static final String URL_API = "https://discipline-garant.vercel.app/api/";
    private static final String APPAREIL = "pc";
    private static final long MINUTE = 60_000L;

    /** Résultat d'un essai de code. */
    enum Essai { BON, REFUSE, HORS_LIGNE }

    private final Context contexte;
    private final Surveillant surveillant;
    private volatile String erreur = "";

    SynchroPc(Context contexte, Surveillant surveillant) {
        this.contexte = contexte;
        this.surveillant = surveillant;
    }

    /** « k7qm-2hxa… » → « K7QM2HXA… » : ce que le serveur hache (comme Synchro.normaliser). */
    static String normaliser(String code) {
        return code.toUpperCase(java.util.Locale.ROOT).replaceAll("[^A-Z0-9]", "");
    }

    private SharedPreferences prefs() {
        return contexte.getSharedPreferences("synchro", Context.MODE_PRIVATE);
    }

    String code() {
        return prefs().getString("code", null);
    }

    long derniereReussie() {
        return prefs().getLong("reussie", 0);
    }

    String erreur() {
        return erreur;
    }

    /** Vérifie un code auprès du serveur, sans rien lier : bon, refusé, ou pas de réseau. */
    Essai essayer(String code) {
        try {
            String r = appeler("recevoir", new JSONObject().put("code", normaliser(code))
                    .put("appareil", APPAREIL).put("apres", Long.MAX_VALUE));
            return r.trim().equals("null") ? Essai.REFUSE : Essai.BON;
        } catch (Exception e) {
            return Essai.HORS_LIGNE;
        }
    }

    /** Code court du téléphone (6 chiffres, 10 min) → code de liaison ; null s'il est faux ou périmé. */
    String appairer(String court) throws Exception {
        String r = appeler("appairer", new JSONObject().put("court", court.replaceAll("[^0-9]", ""))).trim();
        return r.equals("null") || r.length() < 3 ? null : new org.json.JSONTokener(r).nextValue().toString();
    }

    /** Nouveau code : tout ce qui venait de l'ancien est oublié au prochain tour. */
    void enregistrer(String code) {
        prefs().edit().putString("code", code.trim()).putLong("version", 0).putLong("reglageMaj", 0).apply();
    }

    void demarrer() {
        Thread t = new Thread(() -> {
            while (true) {
                try {
                    if (code() != null) {
                        synchroniser();
                        erreur = "";
                    }
                } catch (Exception e) {
                    erreur = e.getMessage() == null ? e.toString() : e.getMessage();
                }
                try {
                    Thread.sleep(MINUTE);
                } catch (InterruptedException e) {
                    return;
                }
            }
        }, "synchro");
        t.setDaemon(true);
        t.start();
    }

    synchronized void synchroniser() throws Exception {
        SharedPreferences p = prefs();
        String code = normaliser(code());
        Journal journal = Journal.get(contexte);
        long maintenant = Horloge.maintenant();
        long depuis = Math.max(p.getLong("envoye", 0), maintenant - 7L * 86_400_000L) - 10 * MINUTE;
        JSONArray passages = new JSONArray();
        for (Journal.Intervalle i : journal.locaux(depuis, maintenant)) {
            passages.put(new JSONObject().put("cle", i.paquet).put("debut", i.debut).put("fin", i.fin));
        }
        JSONObject envoi = new JSONObject().put("code", code).put("appareil", APPAREIL)
                .put("passages", passages).put("reglages", JSONObject.NULL);
        if (!"true".equals(appeler("envoyer", envoi).trim())) {
            throw new IllegalStateException("code refusé par le serveur");
        }
        p.edit().putLong("envoye", maintenant).apply();

        long apres = Math.max(0, p.getLong("version", 0) - 200);
        String reponse = appeler("recevoir", new JSONObject().put("code", code).put("appareil", APPAREIL).put("apres", apres));
        if (reponse.trim().equals("null")) {
            throw new IllegalStateException("code refusé par le serveur");
        }
        JSONObject r = new JSONObject(reponse);
        JSONArray recus = r.getJSONArray("passages");
        List<String[]> liste = new ArrayList<>();
        for (int k = 0; k < recus.length(); k++) {
            JSONObject x = recus.getJSONObject(k);
            liste.add(new String[]{x.getString("appareil"), x.getString("cle"),
                    String.valueOf(x.getLong("debut")), String.valueOf(x.getLong("fin"))});
        }
        if (!liste.isEmpty()) {
            journal.recevoirDistants(liste);
        }
        JSONObject reglages = r.optJSONObject("reglages");
        long maj = r.optLong("reglagesMaj");
        if (reglages != null && maj != p.getLong("reglageMaj", 0)) {
            installerReglage(reglages);
            p.edit().putLong("reglageMaj", maj).apply();
        }
        p.edit().putLong("version", r.optLong("version")).putLong("reussie", System.currentTimeMillis()).apply();
    }

    /** Le réglage du téléphone devient celui du PC : écrit là où Donnees le lit, puis relu. */
    private void installerReglage(JSONObject reglages) throws Exception {
        contexte.getSharedPreferences("discipline_v1", Context.MODE_PRIVATE).edit()
                .putString("donnees", reglages.toString()).commit();
        Field instance = Donnees.class.getDeclaredField("instance");
        instance.setAccessible(true);
        synchronized (surveillant) {
            synchronized (Donnees.class) {
                instance.set(null, null);
            }
            Donnees.get(contexte);
            surveillant.reglageChange();
        }
    }

    private static String appeler(String fonction, JSONObject corps) throws Exception {
        HttpURLConnection connexion = (HttpURLConnection) new URL(URL_API + fonction).openConnection();
        connexion.setConnectTimeout(10_000);
        connexion.setReadTimeout(15_000);
        connexion.setRequestMethod("POST");
        connexion.setDoOutput(true);
        connexion.setRequestProperty("Content-Type", "application/json");
        try {
            try (OutputStream sortie = connexion.getOutputStream()) {
                sortie.write(corps.toString().getBytes(StandardCharsets.UTF_8));
            }
            if (connexion.getResponseCode() / 100 != 2) {
                throw new IllegalStateException("serveur : erreur " + connexion.getResponseCode());
            }
            StringBuilder s = new StringBuilder();
            try (BufferedReader lecteur = new BufferedReader(new InputStreamReader(connexion.getInputStream(), StandardCharsets.UTF_8))) {
                String ligne;
                while ((ligne = lecteur.readLine()) != null) {
                    s.append(ligne);
                }
            }
            return s.toString();
        } finally {
            connexion.disconnect();
        }
    }
}
