package fr.discipline.app;

import android.content.pm.PackageManager;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Version PC : les applis Windows connues, chacune rattachée au paquet
 * Android de la même appli (une limite posée sur Facebook vise aussi
 * Facebook pour Windows). On complète la table dans « applis.txt » du
 * dossier de données : une ligne « processus.exe = paquet.android = Nom ».
 */
final class Applications {
    private Applications() {
    }

    /** Processus Windows (en minuscules) → paquet Android. */
    private static final Map<String, String> PROCESSUS = new LinkedHashMap<>();
    /** Paquet Android → nom lisible. */
    private static final Map<String, String> NOMS = new HashMap<>();

    static {
        String[][] table = {
                {"facebook.exe", "com.facebook.katana", "Facebook"},
                {"messenger.exe", "com.facebook.orca", "Messenger"},
                {"instagram.exe", "com.instagram.android", "Instagram"},
                {"whatsapp.exe", "com.whatsapp", "WhatsApp"},
                {"whatsapp.root.exe", "com.whatsapp", "WhatsApp"},
                {"telegram.exe", "org.telegram.messenger", "Telegram"},
                {"discord.exe", "com.discord", "Discord"},
                {"spotify.exe", "com.spotify.music", "Spotify"},
                {"netflix.exe", "com.netflix.mediaclient", "Netflix"},
                {"tiktok.exe", "com.zhiliaoapp.musically", "TikTok"},
                {"x.exe", "com.twitter.android", "X"},
                {"snapchat.exe", "com.snapchat.android", "Snapchat"},
                {"linkedin.exe", "com.linkedin.android", "LinkedIn"},
                {"primevideo.exe", "com.amazon.avod.thirdpartyclient", "Prime Video"},
                {"disneyplus.exe", "com.disney.disneyplus", "Disney+"},
                {"youtube.exe", "com.google.android.youtube", "YouTube"},
        };
        for (String[] l : table) {
            PROCESSUS.put(l[0], l[1]);
            NOMS.put(l[1], l[2]);
        }
    }

    /** Lit « applis.txt » s'il existe (lignes « processus.exe = paquet = Nom », # pour commenter). */
    static synchronized void lireTable(File dossier) {
        File f = new File(dossier, "applis.txt");
        if (!f.exists()) {
            return;
        }
        try {
            for (String ligne : Files.readAllLines(f.toPath(), StandardCharsets.UTF_8)) {
                String l = ligne.trim();
                if (l.isEmpty() || l.startsWith("#")) {
                    continue;
                }
                String[] champs = l.split("=");
                if (champs.length >= 2) {
                    String paquet = champs[1].trim();
                    PROCESSUS.put(champs[0].trim().toLowerCase(Locale.ROOT), paquet);
                    if (champs.length >= 3) {
                        NOMS.put(paquet, champs[2].trim());
                    }
                }
            }
        } catch (Exception ignore) {
            // fichier illisible : la table par défaut suffit
        }
    }

    /** Paquet Android d'un processus Windows (« Messenger.exe » → « com.facebook.orca »), null si inconnu. */
    static synchronized String paquetDuProcessus(String processus) {
        return processus == null ? null : PROCESSUS.get(processus.toLowerCase(Locale.ROOT));
    }

    static Set<String> lanceurs(PackageManager pm) {
        return Collections.emptySet();
    }

    static String nom(android.content.Context c, String paquet) {
        if (paquet == null) {
            return "";
        }
        if (paquet.startsWith("site:") || paquet.contains("#")) {
            return Sites.nom(paquet, paquet.startsWith("site:") ? "" : nom(c, Cibles.base(paquet)));
        }
        synchronized (Applications.class) {
            String connu = NOMS.get(paquet);
            if (connu != null) {
                return connu;
            }
        }
        // « com.facebook.katana » → « katana » : mieux que rien.
        return paquet.substring(paquet.lastIndexOf('.') + 1);
    }
}
