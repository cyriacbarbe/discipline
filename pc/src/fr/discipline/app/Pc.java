package fr.discipline.app;

import android.content.Context;

import java.awt.AWTException;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Desktop;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.MenuItem;
import java.awt.PopupMenu;
import java.awt.RenderingHints;
import java.awt.SystemTray;
import java.awt.TrayIcon;
import java.awt.image.BufferedImage;
import java.io.File;
import java.net.ServerSocket;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.UIManager;

/**
 * Discipline sur le PC : applique les limites réglées sur le téléphone à
 * Firefox (par l'extension) et aux applis Windows connues, avec le même
 * compte de temps. Une icône près de l'horloge ; rien ne se règle ici.
 *
 * java -jar discipline-pc.jar        le programme (lancé avec Windows)
 * java -jar discipline-pc.jar hote   l'hôte de messagerie native (lancé par Firefox)
 */
public final class Pc {
    private Pc() {
    }

    /** Dossier de données : %USERPROFILE%\.discipline (journal, réglage reçu, code). */
    static File dossier() {
        String d = System.getenv("DISCIPLINE_DOSSIER");
        return d != null && !d.isEmpty() ? new File(d) : new File(System.getProperty("user.home"), ".discipline");
    }

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && args[0].equals("hote")) {
            Passerelle.hote();
            return;
        }
        boolean sansIcone = args.length > 0 && args[0].equals("console");
        ServerSocket serveur;
        try {
            serveur = Passerelle.ouvrir();
        } catch (Exception e) {
            if (!sansIcone) {
                JOptionPane.showMessageDialog(null, "Discipline tourne déjà sur ce PC (icône près de l'horloge).",
                        "Discipline", JOptionPane.INFORMATION_MESSAGE);
            }
            System.exit(0);
            return;
        }
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignore) {
            // apparence Java par défaut
        }
        File dossier = dossier();
        Context contexte = new Context(dossier);
        Applications.lireTable(dossier);
        PremierPlan premierPlan = new PremierPlan(dossier);
        TrayIcon[] icone = new TrayIcon[1];
        Surveillant surveillant = new Surveillant(contexte, premierPlan, (titre, texte) -> {
            if (icone[0] != null) {
                icone[0].displayMessage(titre, texte, TrayIcon.MessageType.INFO);
            } else {
                System.out.println(titre + " — " + texte);
            }
        });
        SynchroPc synchro = new SynchroPc(contexte, surveillant);

        if (synchro.code() == null && !sansIcone) {
            demanderCode(synchro);
        }
        premierPlan.demarrer();
        Passerelle.servir(serveur, surveillant);
        synchro.demarrer();
        Thread tic = new Thread(() -> {
            while (true) {
                try {
                    surveillant.tic();
                } catch (Exception e) {
                    e.printStackTrace();
                }
                try {
                    Thread.sleep(2000);
                } catch (InterruptedException e) {
                    return;
                }
            }
        }, "tic");
        tic.setDaemon(true);
        tic.start();

        if (sansIcone || !SystemTray.isSupported()) {
            tic.join();
            return;
        }
        SwingUtilities.invokeAndWait(() -> icone[0] = poserIcone(dossier, synchro, surveillant, premierPlan));
    }

    /** Demande le code de liaison jusqu'à ce qu'il soit bon (ou qu'on renonce : on quitte). */
    static void demanderCode(SynchroPc synchro) {
        String message = "Code à 6 chiffres affiché par le téléphone :\n"
                + "Discipline sur le téléphone → Paramètres → « 💻 Relier un PC ».";
        while (true) {
            String code = JOptionPane.showInputDialog(null, message, "Discipline — relier ce PC", JOptionPane.QUESTION_MESSAGE);
            if (code == null || code.trim().isEmpty()) {
                if (synchro.code() == null) {
                    System.exit(0);
                }
                return;
            }
            if (code.replaceAll("[\\s-]", "").matches("[0-9]{6}")) {
                // Code court : le serveur le change en code de liaison (une seule fois, 10 min).
                try {
                    String long_ = synchro.appairer(code);
                    if (long_ == null) {
                        message = "Ce code est faux ou périmé (10 min). Affiches-en un nouveau sur le téléphone :";
                        continue;
                    }
                    code = long_;
                } catch (Exception e) {
                    message = "Pas de réseau ou serveur injoignable. Réessaie :";
                    continue;
                }
            }
            SynchroPc.Essai essai = synchro.essayer(code);
            if (essai == SynchroPc.Essai.BON) {
                synchro.enregistrer(code);
                new Thread(() -> {
                    try {
                        synchro.synchroniser();
                    } catch (Exception ignore) {
                        // le tour suivant réessaiera
                    }
                }).start();
                JOptionPane.showMessageDialog(null, "Ce PC est relié au téléphone.", "Discipline", JOptionPane.INFORMATION_MESSAGE);
                return;
            }
            message = essai == SynchroPc.Essai.REFUSE
                    ? "Ce code n'est pas le bon. Recopie celui du téléphone\n(Paramètres → « 💻 Code pour le PC ») :"
                    : "Pas de réseau ou serveur injoignable. Réessaie :";
        }
    }

    private static TrayIcon poserIcone(File dossier, SynchroPc synchro, Surveillant surveillant, PremierPlan premierPlan) {
        PopupMenu menu = new PopupMenu();
        MenuItem etat = new MenuItem("…");
        etat.setEnabled(false);
        MenuItem firefox = new MenuItem("…");
        firefox.setEnabled(false);
        MenuItem windows = new MenuItem("…");
        windows.setEnabled(false);
        MenuItem code = new MenuItem("Changer le code de liaison…");
        code.addActionListener(e -> demanderCode(synchro));
        MenuItem ouvrir = new MenuItem("Ouvrir le dossier de Discipline");
        ouvrir.addActionListener(e -> {
            try {
                Desktop.getDesktop().open(dossier);
            } catch (Exception ignore) {
                // pas d'explorateur
            }
        });
        MenuItem quitter = new MenuItem("Quitter");
        quitter.addActionListener(e -> System.exit(0));
        menu.add(etat);
        menu.add(firefox);
        menu.add(windows);
        menu.addSeparator();
        menu.add(code);
        menu.add(ouvrir);
        menu.addSeparator();
        menu.add(quitter);

        TrayIcon icone = new TrayIcon(image(), "Discipline", menu);
        icone.setImageAutoSize(true);
        try {
            SystemTray.getSystemTray().add(icone);
        } catch (AWTException e) {
            return null;
        }
        Runnable maj = () -> {
            long reussie = synchro.derniereReussie();
            String erreur = synchro.erreur();
            String s;
            if (synchro.code() == null) {
                s = "Pas encore relié au téléphone";
            } else if (!erreur.isEmpty()) {
                s = "Synchro en échec : " + erreur;
            } else if (reussie == 0) {
                s = "Synchro en cours…";
            } else {
                s = "Synchro à " + new SimpleDateFormat("HH:mm", Locale.FRANCE).format(new Date(reussie));
            }
            etat.setLabel(s);
            firefox.setLabel(surveillant.firefoxRelie() ? "Firefox : relié" : "Firefox : extension absente");
            windows.setLabel(premierPlan.marche() ? "Applis Windows : surveillées" : "Applis Windows : relevé arrêté");
            String c = surveillant.courante();
            icone.setToolTip("Discipline — " + s + (c == null ? "" : "\n" + Applications.nom(null, c)));
        };
        maj.run();
        new Timer(5000, e -> maj.run()).start();
        return icone;
    }

    /** Un cadenas blanc sur pastille verte, dessiné ici (pas de fichier d'image à livrer). */
    private static Image image() {
        int t = 64;
        BufferedImage img = new BufferedImage(t, t, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(0x2E7D32));
        g.fillOval(0, 0, t, t);
        g.setColor(Color.WHITE);
        g.setStroke(new BasicStroke(6f));
        g.drawArc(20, 12, 24, 26, 0, 180);
        g.drawLine(20, 25, 20, 30);
        g.drawLine(44, 25, 44, 30);
        g.fillRoundRect(14, 29, 36, 24, 6, 6);
        g.dispose();
        return img;
    }
}
