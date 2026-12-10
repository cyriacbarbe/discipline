package fr.discipline.app;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * L'appli Windows au premier plan, relevée chaque seconde par un PowerShell
 * resté ouvert (il appelle GetForegroundWindow) : Java seul ne sait pas la
 * lire, et on n'ajoute pas de bibliothèque pour si peu.
 * Les applis du Microsoft Store tournent dans « ApplicationFrameHost » : on
 * cherche alors la vraie appli parmi ses fenêtres filles.
 */
final class PremierPlan {
    static final class Fenetre {
        final long pid;
        final String processus;
        final long lueA;

        Fenetre(long pid, String processus, long lueA) {
            this.pid = pid;
            this.processus = processus;
            this.lueA = lueA;
        }

        boolean firefox() {
            return "firefox".equalsIgnoreCase(processus);
        }
    }

    private static final String SCRIPT = String.join("\r\n",
            "$ErrorActionPreference = 'SilentlyContinue'",
            "Add-Type @'",
            "using System;",
            "using System.Runtime.InteropServices;",
            "public static class DisciplineFg {",
            "  public delegate bool Rappel(IntPtr h, IntPtr p);",
            "  [DllImport(\"user32.dll\")] public static extern IntPtr GetForegroundWindow();",
            "  [DllImport(\"user32.dll\")] public static extern uint GetWindowThreadProcessId(IntPtr h, out uint pid);",
            "  [DllImport(\"user32.dll\")] public static extern bool EnumChildWindows(IntPtr h, Rappel r, IntPtr p);",
            "  public static uint Pid(IntPtr h) { uint p; GetWindowThreadProcessId(h, out p); return p; }",
            "  public static uint Enfant(IntPtr h, uint cadre) {",
            "    uint trouve = 0;",
            "    EnumChildWindows(h, (c, x) => { uint p = Pid(c); if (p != cadre) { trouve = p; return false; } return true; }, IntPtr.Zero);",
            "    return trouve;",
            "  }",
            "}",
            "'@",
            "while ($true) {",
            "  $h = [DisciplineFg]::GetForegroundWindow()",
            "  $p = [DisciplineFg]::Pid($h)",
            "  $nom = (Get-Process -Id $p).ProcessName",
            "  if ($nom -eq 'ApplicationFrameHost') { $e = [DisciplineFg]::Enfant($h, $p); if ($e -ne 0) { $p = $e; $nom = (Get-Process -Id $p).ProcessName } }",
            "  [Console]::Out.WriteLine(\"$p`t$nom\")",
            "  [Console]::Out.Flush()",
            "  Start-Sleep -Milliseconds 1000",
            "}");

    private final File dossier;
    private volatile Fenetre derniere;
    private volatile boolean marche;

    PremierPlan(File dossier) {
        this.dossier = dossier;
    }

    /** La fenêtre au premier plan, ou null si le relevé ne marche pas (ou plus depuis 5 s). */
    Fenetre actuelle() {
        Fenetre f = derniere;
        return f == null || System.currentTimeMillis() - f.lueA > 5000 ? null : f;
    }

    boolean marche() {
        return marche;
    }

    void demarrer() {
        Thread t = new Thread(this::boucle, "premier-plan");
        t.setDaemon(true);
        t.start();
    }

    private void boucle() {
        File script = new File(dossier, "premier-plan.ps1");
        long attente = 2000;
        while (true) {
            try {
                Files.write(script.toPath(), SCRIPT.getBytes(StandardCharsets.UTF_8));
                Process p = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive",
                        "-ExecutionPolicy", "Bypass", "-File", script.getAbsolutePath())
                        .redirectErrorStream(true).start();
                p.getOutputStream().close();
                try (BufferedReader lecteur = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                    String ligne;
                    while ((ligne = lecteur.readLine()) != null) {
                        String[] champs = ligne.trim().split("\t");
                        if (champs.length == 2) {
                            try {
                                derniere = new Fenetre(Long.parseLong(champs[0]), champs[1], System.currentTimeMillis());
                                marche = true;
                                attente = 2000;
                            } catch (NumberFormatException ignore) {
                                // ligne parasite
                            }
                        }
                    }
                }
                p.destroy();
            } catch (Exception ignore) {
                // PowerShell absent ou refusé : on réessaie, l'extension Firefox marche sans
            }
            marche = false;
            try {
                Thread.sleep(attente);
            } catch (InterruptedException e) {
                return;
            }
            attente = Math.min(60_000, attente * 2);
        }
    }

    /** Ferme une appli bloquée : poliment d'abord (comme la croix), de force si elle insiste. */
    static void fermer(long pid, boolean deForce) {
        try {
            if (deForce) {
                ProcessHandle.of(pid).ifPresent(ProcessHandle::destroyForcibly);
            } else {
                new ProcessBuilder("taskkill", "/PID", String.valueOf(pid)).redirectErrorStream(true)
                        .redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
            }
        } catch (Exception ignore) {
            // déjà fermée
        }
    }
}
