package android.content;

import android.content.pm.PackageManager;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

/** Doublure PC : tout ce que le moteur demande à Android vit dans un dossier. */
public class Context {
    public static final int MODE_PRIVATE = 0;
    private final File dossier;
    private final Map<String, SharedPreferences> prefs = new HashMap<>();

    public Context(File dossier) {
        this.dossier = dossier;
        dossier.mkdirs();
    }

    public Context getApplicationContext() {
        return this;
    }

    public File getFilesDir() {
        return dossier;
    }

    public synchronized SharedPreferences getSharedPreferences(String nom, int mode) {
        return prefs.computeIfAbsent(nom, n -> new SharedPreferences(new File(dossier, n + ".json")));
    }

    public PackageManager getPackageManager() {
        return new PackageManager();
    }

    public String getPackageName() {
        return "fr.discipline.app";
    }

    public ContentResolver getContentResolver() {
        return null;
    }

    public <T> T getSystemService(Class<T> classe) {
        return null;
    }
}
