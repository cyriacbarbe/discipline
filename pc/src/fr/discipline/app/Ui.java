package fr.discipline.app;

import java.util.Locale;

/** Version PC : seulement les mises en forme de durées et d'heures, reprises d'Android. */
final class Ui {
    private Ui() {
    }

    static String duree(long ms) {
        if (ms < 0) {
            ms = 0;
        }
        long minutes = ms / 60_000L;
        if (minutes >= 60) {
            long h = minutes / 60;
            long m = minutes % 60;
            return m == 0 ? h + " h" : h + " h " + String.format(Locale.FRANCE, "%02d", m);
        }
        if (minutes >= 1) {
            return minutes + " min";
        }
        return (ms / 1000) + " s";
    }

    static String heure(int minutes) {
        return String.format(Locale.FRANCE, "%02d:%02d", minutes / 60, minutes % 60);
    }
}
