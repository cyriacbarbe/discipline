package fr.discipline.app;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Version PC : les garants ne servent que sur le téléphone (le PC ne règle
 * rien). Seuls les deux gestes dont {@link Donnees} a besoin sont repris,
 * à l'identique de la version Android.
 */
final class Garant {
    private Garant() {
    }

    static JSONArray tableau(Donnees d, String cle) {
        JSONArray a = d.garant.optJSONArray(cle);
        if (a == null) {
            a = new JSONArray();
            d.garant.put(cle, a);
        }
        return a;
    }

    static void retirer(Donnees d, String cle, String id) {
        JSONArray a = tableau(d, cle);
        for (int i = a.length() - 1; i >= 0; i--) {
            JSONObject o = a.optJSONObject(i);
            if (o != null && o.optString("id").equals(id)) {
                a.remove(i);
            }
        }
    }

    static void ajouter(Donnees d, String cle, JSONObject o) {
        retirer(d, cle, o.optString("id"));
        tableau(d, cle).put(o);
    }
}
