package android.view.accessibility;

import java.util.Collections;
import java.util.List;

/** Doublure PC : il n'y a pas d'arbre d'accessibilité à lire, l'extension Firefox donne l'adresse. */
public class AccessibilityNodeInfo {
    public List<AccessibilityNodeInfo> findAccessibilityNodeInfosByViewId(String id) {
        return Collections.emptyList();
    }

    public CharSequence getText() {
        return null;
    }
}
