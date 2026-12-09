package fr.discipline.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;

/**
 * Relie le téléphone au PC et à Firefox par Supabase (voir docs/SYNCHRO_PC.md) :
 * chaque minute, envoie le réglage (s'il a changé) et les passages récents du
 * téléphone, puis reçoit ceux des autres appareils dans le {@link Journal}.
 * Le code de liaison, tiré ici au premier lancement, se saisit une fois sur le PC.
 */
final class Synchro {
    static final String URL_SUPABASE = "";
    static final String CLE_PUBLIQUE = "";
    private static final String APPAREIL = "telephone";
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final long MINUTE = 60_000L;

    private static volatile boolean enCours;
    private static long derniere;

    private Synchro() {
    }

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("synchro", Context.MODE_PRIVATE);
    }

    static boolean configuree() {
        return !URL_SUPABASE.isEmpty();
    }

    /** Le code de liaison, en groupes de 4 (« K7QM-2HXA-… ») ; tiré au premier appel. */
    static String code(Context c) {
        SharedPreferences p = prefs(c);
        String code = p.getString("code", null);
        if (code == null) {
            SecureRandom hasard = new SecureRandom();
            StringBuilder s = new StringBuilder();
            for (int i = 0; i < 20; i++) {
                if (i > 0 && i % 4 == 0) {
                    s.append('-');
                }
                s.append(ALPHABET.charAt(hasard.nextInt(ALPHABET.length())));
            }
            code = s.toString();
            p.edit().putString("code", code).apply();
        }
        return code;
    }

    /** « k7qm-2hxa… » → « K7QM2HXA… » : ce que le serveur hache. */
    static String normaliser(String code) {
        return code.toUpperCase(java.util.Locale.ROOT).replaceAll("[^A-Z0-9]", "");
    }

    /** Dernière synchro réussie (ms), 0 si jamais. */
    static long derniereReussie(Context c) {
        return prefs(c).getLong("reussie", 0);
    }

    /** À appeler souvent (tic du service) : lance une synchro par minute au plus, hors du fil principal. */
    static void peutEtre(Context c) {
        long maintenant = System.currentTimeMillis();
        if (!configuree() || enCours || maintenant - derniere < MINUTE) {
            return;
        }
        derniere = maintenant;
        enCours = true;
        Context app = c.getApplicationContext();
        new Thread(() -> {
            try {
                synchroniser(app);
            } catch (Exception ignore) {
                // pas de réseau, serveur en pause : on réessaiera dans une minute
            } finally {
                enCours = false;
            }
        }, "synchro").start();
    }

    private static void synchroniser(Context c) throws Exception {
        SharedPreferences p = prefs(c);
        String code = normaliser(code(c));
        if (!p.getBoolean("lie", false)) {
            if (!"true".equals(appeler("lier", new JSONObject().put("code", code)).trim())) {
                return;
            }
            p.edit().putBoolean("lie", true).apply();
        }
        long maintenant = Horloge.maintenant();
        // On renvoie les passages des 10 dernières minutes : ceux qui ont fini entre deux envois,
        // et celui en cours avec sa fin mise à jour (le serveur garde la plus tardive).
        long depuis = Math.max(p.getLong("envoye", 0), maintenant - 7L * 86_400_000L) - 10 * MINUTE;
        JSONArray passages = new JSONArray();
        for (Journal.Intervalle i : Journal.get(c).locaux(depuis, maintenant)) {
            passages.put(new JSONObject().put("cle", i.paquet).put("debut", i.debut).put("fin", i.fin));
        }
        String reglage = Donnees.get(c).pourSynchro().toString();
        boolean reglageChange = reglage.hashCode() != p.getInt("reglage", 0) || !p.contains("reglage");
        JSONObject envoi = new JSONObject().put("code", code).put("appareil", APPAREIL)
                .put("passages", passages).put("reglages", reglageChange ? new JSONObject(reglage) : JSONObject.NULL);
        if (!"true".equals(appeler("envoyer", envoi).trim())) {
            return;
        }
        p.edit().putLong("envoye", maintenant).putInt("reglage", reglage.hashCode()).apply();

        // Marge de 200 versions : une écriture validée en retard n'est pas perdue (les doublons se fondent).
        long apres = Math.max(0, p.getLong("version", 0) - 200);
        String reponse = appeler("recevoir", new JSONObject().put("code", code).put("appareil", APPAREIL).put("apres", apres));
        if (reponse.trim().equals("null")) {
            return;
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
            Journal.get(c).recevoirDistants(liste);
        }
        p.edit().putLong("version", r.optLong("version")).putLong("reussie", System.currentTimeMillis()).apply();
    }

    /** Appelle une fonction Supabase (POST /rest/v1/rpc/…) et rend le corps de la réponse. */
    private static String appeler(String fonction, JSONObject corps) throws Exception {
        HttpURLConnection connexion = (HttpURLConnection) new URL(URL_SUPABASE + "/rest/v1/rpc/" + fonction).openConnection();
        connexion.setConnectTimeout(10_000);
        connexion.setReadTimeout(15_000);
        connexion.setRequestMethod("POST");
        connexion.setDoOutput(true);
        connexion.setRequestProperty("apikey", CLE_PUBLIQUE);
        connexion.setRequestProperty("Authorization", "Bearer " + CLE_PUBLIQUE);
        connexion.setRequestProperty("Content-Type", "application/json");
        try {
            try (OutputStream sortie = connexion.getOutputStream()) {
                sortie.write(corps.toString().getBytes(StandardCharsets.UTF_8));
            }
            if (connexion.getResponseCode() / 100 != 2) {
                throw new IllegalStateException("Supabase " + connexion.getResponseCode());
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
