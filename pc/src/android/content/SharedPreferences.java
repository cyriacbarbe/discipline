package android.content;

import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

/** Doublure PC : un fichier JSON par nom, réécrit à chaque apply(). */
public class SharedPreferences {
    private final File fichier;
    private final JSONObject valeurs;

    SharedPreferences(File fichier) {
        this.fichier = fichier;
        JSONObject lu = new JSONObject();
        try {
            if (fichier.exists()) {
                lu = new JSONObject(new String(Files.readAllBytes(fichier.toPath()), StandardCharsets.UTF_8));
            }
        } catch (Exception e) {
            // fichier abîmé : on repart à vide
        }
        valeurs = lu;
    }

    public synchronized String getString(String cle, String defaut) {
        return valeurs.has(cle) ? valeurs.optString(cle, defaut) : defaut;
    }

    public synchronized long getLong(String cle, long defaut) {
        return valeurs.optLong(cle, defaut);
    }

    public synchronized int getInt(String cle, int defaut) {
        return valeurs.optInt(cle, defaut);
    }

    public synchronized boolean getBoolean(String cle, boolean defaut) {
        return valeurs.optBoolean(cle, defaut);
    }

    public synchronized boolean contains(String cle) {
        return valeurs.has(cle);
    }

    public Editor edit() {
        return new Editor();
    }

    private synchronized void ecrire() {
        try {
            File tmp = new File(fichier.getPath() + ".tmp");
            Files.write(tmp.toPath(), valeurs.toString().getBytes(StandardCharsets.UTF_8));
            Files.move(tmp.toPath(), fichier.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            // disque plein ou dossier verrouillé : on réessaiera à la prochaine écriture
        }
    }

    public final class Editor {
        private final JSONObject changes = new JSONObject();
        private final java.util.List<String> retraits = new java.util.ArrayList<>();
        private boolean vider;

        public Editor putString(String cle, String v) {
            changes.put(cle, v == null ? JSONObject.NULL : v);
            return this;
        }

        public Editor putLong(String cle, long v) {
            changes.put(cle, v);
            return this;
        }

        public Editor putInt(String cle, int v) {
            changes.put(cle, v);
            return this;
        }

        public Editor putBoolean(String cle, boolean v) {
            changes.put(cle, v);
            return this;
        }

        public Editor remove(String cle) {
            retraits.add(cle);
            return this;
        }

        public Editor clear() {
            vider = true;
            return this;
        }

        public void apply() {
            commit();
        }

        public boolean commit() {
            synchronized (SharedPreferences.this) {
                if (vider) {
                    for (String cle : new java.util.ArrayList<>(valeurs.keySet())) {
                        valeurs.remove(cle);
                    }
                }
                for (String cle : retraits) {
                    valeurs.remove(cle);
                }
                for (String cle : changes.keySet()) {
                    if (changes.get(cle) == JSONObject.NULL) {
                        valeurs.remove(cle);
                    } else {
                        valeurs.put(cle, changes.get(cle));
                    }
                }
                ecrire();
            }
            return true;
        }
    }
}
