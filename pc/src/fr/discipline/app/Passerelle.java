package fr.discipline.app;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.PrintStream;
import java.io.Writer;
import java.io.OutputStreamWriter;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * Le lien entre Firefox et le programme. Firefox lance lui-même un « hôte
 * de messagerie native » (ce même jar, en mode « hote ») et lui parle par
 * son entrée et sa sortie standard (messages JSON précédés de leur longueur
 * sur 4 octets). L'hôte ne décide rien : il relaie, ligne par ligne, vers le
 * programme de l'icône, qui écoute sur 127.0.0.1 seulement.
 */
final class Passerelle {
    static final int PORT = 47615;

    private Passerelle() {
    }

    /** Côté programme : ouvre le port (échoue si un autre exemplaire tourne déjà). */
    static ServerSocket ouvrir() throws Exception {
        return new ServerSocket(PORT, 10, InetAddress.getLoopbackAddress());
    }

    /** Côté programme : répond aux hôtes qui se connectent, un fil par Firefox. */
    static void servir(ServerSocket serveur, Surveillant surveillant) {
        Thread t = new Thread(() -> {
            while (true) {
                try {
                    Socket s = serveur.accept();
                    Thread client = new Thread(() -> dialoguer(s, surveillant), "firefox");
                    client.setDaemon(true);
                    client.start();
                } catch (Exception e) {
                    return;
                }
            }
        }, "passerelle");
        t.setDaemon(true);
        t.start();
    }

    private static void dialoguer(Socket s, Surveillant surveillant) {
        try (Socket socket = s;
             BufferedReader entree = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
             Writer sortie = new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8)) {
            String ligne;
            while ((ligne = entree.readLine()) != null) {
                JSONObject reponse;
                try {
                    reponse = surveillant.firefox(new JSONObject(ligne));
                } catch (Exception e) {
                    reponse = new JSONObject().put("type", "erreur").put("texte", String.valueOf(e));
                }
                sortie.write(reponse.toString());
                sortie.write('\n');
                sortie.flush();
            }
        } catch (Exception ignore) {
            // Firefox fermé ou extension rechargée
        }
    }

    /** Côté hôte (lancé par Firefox) : relaie jusqu'à ce que l'un des deux côtés ferme. */
    static void hote() {
        PrintStream sortieFirefox = System.out;
        // Rien d'autre ne doit sortir sur la sortie standard : Firefox la lit comme des messages.
        System.setOut(System.err);
        Socket socket;
        try {
            socket = new Socket(InetAddress.getLoopbackAddress(), PORT);
        } catch (Exception e) {
            ecrire(sortieFirefox, new JSONObject().put("type", "absent")
                    .put("texte", "Le programme Discipline ne tourne pas sur ce PC.").toString());
            System.exit(1);
            return;
        }
        Thread retour = new Thread(() -> {
            try (BufferedReader lecteur = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))) {
                String ligne;
                while ((ligne = lecteur.readLine()) != null) {
                    ecrire(sortieFirefox, ligne);
                }
            } catch (Exception ignore) {
                // programme arrêté
            }
            System.exit(0);
        }, "retour");
        retour.setDaemon(true);
        retour.start();
        try {
            DataInputStream entree = new DataInputStream(System.in);
            OutputStream versProgramme = socket.getOutputStream();
            while (true) {
                byte[] taille = new byte[4];
                entree.readFully(taille);
                int n = (taille[0] & 0xff) | (taille[1] & 0xff) << 8 | (taille[2] & 0xff) << 16 | (taille[3] & 0xff) << 24;
                byte[] message = new byte[n];
                entree.readFully(message);
                // Une ligne par message : on repasse par JSONObject pour être sûr qu'il n'y a pas de retour à la ligne.
                String ligne = new JSONObject(new String(message, StandardCharsets.UTF_8)).toString() + "\n";
                versProgramme.write(ligne.getBytes(StandardCharsets.UTF_8));
                versProgramme.flush();
            }
        } catch (EOFException e) {
            // Firefox a fermé la connexion
        } catch (Exception ignore) {
            // message illisible ou programme arrêté
        }
        System.exit(0);
    }

    private static synchronized void ecrire(PrintStream sortie, String json) {
        byte[] octets = json.getBytes(StandardCharsets.UTF_8);
        int n = octets.length;
        sortie.write(new byte[]{(byte) n, (byte) (n >> 8), (byte) (n >> 16), (byte) (n >> 24)}, 0, 4);
        sortie.write(octets, 0, n);
        sortie.flush();
    }
}
