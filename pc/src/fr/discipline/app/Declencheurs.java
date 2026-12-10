package fr.discipline.app;

import org.json.JSONObject;

/**
 * Version PC : les déclencheurs de profil (lieu, Wi-Fi, Bluetooth…) ne se
 * vérifient que sur le téléphone, qui envoie le résultat (limites allumées)
 * dans son réglage. Ici, on sait seulement les relire et les réécrire.
 */
final class Declencheurs {
    private Declencheurs() {
    }

    static final class Declencheur {
        private JSONObject brut = new JSONObject();

        JSONObject json() {
            return new JSONObject(brut.toString());
        }

        static Declencheur de(JSONObject o) {
            Declencheur d = new Declencheur();
            if (o != null) {
                d.brut = new JSONObject(o.toString());
            }
            return d;
        }
    }
}
