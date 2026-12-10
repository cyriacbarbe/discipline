package android.provider;

import android.content.ContentResolver;

/** Doublure PC : l'heure de Windows est réglée par le réseau, elle fait foi. */
public final class Settings {
    public static final class Global {
        public static final String AUTO_TIME = "auto_time";

        public static int getInt(ContentResolver r, String nom, int defaut) {
            return 1;
        }
    }
}
