# Discipline — blocage d'applications Android

Appli Android perso (pas destinée à être vendue) pour se limiter soi-même sur
son téléphone : bloquer des applications, des créneaux horaires, des sessions
limitées par jour, un déblocage par puce NFC. Java natif, même stack que
`cyranss/android` (Gradle, pas d'AndroidX au-delà du strict nécessaire).

## Dépôt et fabrication

- Dépôt Git propre à ce projet, indépendant de `cyranss/` ; remote `origin` =
  https://github.com/cyriacbarbe/discipline (public, branche `master`).
- Outils de compilation : les mêmes que Cyranss, dans
  `C:\Users\user\android-outils` (JDK 17, SDK Android 34, Gradle 8.7).
  ```bash
  cd android
  JAVA_HOME="C:\Users\user\android-outils\jdk-17.0.20.1+1" ./gradlew assembleDebug
  ```
  L'APK sort dans `app/build/outputs/apk/debug/app-debug.apk` — à copier sur
  le téléphone et installer (sources inconnues) pour tester.

## Mises à jour (bouton « Télécharger la mise à jour »)

- `MiseAJour.java` lit la dernière Release de `cyriacbarbe/discipline` sur
  GitHub : balise `v<versionCode>` + APK signé en pièce jointe. À chaque
  version : monter `versionCode`/`versionName` dans `app/build.gradle`,
  `./gradlew assembleRelease`, puis publier une Release `v<versionCode>` avec
  `app-release.apk`. Commiter toujours après chaque changement.
- À l'ouverture, une popup « Mise à jour disponible » (+ gros bouton vert en
  haut) propose le téléchargement ; l'APK et la Release portent la version dans
  leur nom (`discipline-0.4.apk`, « Discipline 0.4 »), jamais un nom fixe.
- Clé : `android/discipline.jks` + `signature.properties`, hors Git — à
  sauvegarder ailleurs, la perdre oblige à désinstaller l'appli.

## Comment ça bloque

- `BlocageAccessibilityService` (à activer à la main dans Accessibilité) :
  suit l'appli au premier plan, tient le `Journal` (temps réel par appli),
  demande toutes les 2 s au `Moteur` si une `Limite` bloque, puis ferme,
  ouvre une autre appli ou montre `BlocageActivity` ; affiche les bulles.
- `Donnees` : tout le réglage en un JSON (SharedPreferences `discipline_v1`).
  Un changement qui assouplit passe par `Ecran.garde` (anti-triche).
- Interface construite en Java (`Ui`, `Ecran`, `Choix`), pas de XML de mise
  en page ; thème sombre.

## À lire avant d'y toucher

- [docs/CAHIER_DES_CHARGES.md](docs/CAHIER_DES_CHARGES.md) — refonte v1
  (moteur de limites, accueil, stats) et, en fin de fichier, ses écarts.
- [docs/SYNCHRO_PC.md](docs/SYNCHRO_PC.md) — téléphone, PC et Firefox reliés
  par Vercel + Neon (en cours).

## Fait (codé, tests sur téléphone en cours)

- v1.0 : refonte complète du cahier des charges (9 types de limites, ET/OU,
  exceptions, groupes, profils, vacances, anti-triche, stats).
- v1.1 : icônes dans les choix (carrousel pour les groupes, ✎ pour les modifier),
  journal gardé sans limite, historique repris d'Android (`Historique`,
  « Accès aux données d'utilisation » : détail ≈ 10 j dans le journal, totaux
  plus anciens dans `historique.txt`, importés une seule fois).
- v1.2 : se bloquer mieux (strict, frictions, sites, noir et blanc…),
  déclencheurs de profil, personne de confiance, bilan hebdo, widget — détail
  en fin de `docs/CAHIER_DES_CHARGES.md`.
- v1.3 : limites plus naturelles (intentions, réglettes, jauges), zéro permis,
  écran de blocage détaillé, remise à zéro, réglage du widget.
- v1.4 : widget réglé widget par widget (contenus, profil, concentration choisie,
  appuis, fond, opacité, taille, mode compact).
- v1.5 : alerte qui nomme la limite, sessions
  = pauses d’horloge par-dessus les autres limites, rien ne compte écran verrouillé.
- v1.6 : garants qui valident chaque assouplissement par SMS + page web signée
  (`Garant`, `site/public/g/`, Vercel `discipline-garant.vercel.app`).
- v1.7 : fin de session sans retours en boucle (Reels), bulle 30 s avant la fin.
- v1.8 : le temps passé pendant une session accordée est décompté du total (quota, écran de blocage, avec ligne à part et répartition par appli).
- v1.9 : le décompte des sessions vient de toutes les règles « Sessions » (ex. Toilettes) qui libèrent les mêmes applis, pas seulement de la règle évaluée.
- v1.10 : page d’accueil à chaque ouverture d’une appli limitée (temps pris, reste, Ouvrir / session / fermer, sans compter), écran de blocage « dont X sur l’appli et Y sur les autres » hors sessions, détail dépliable « Tes passages ».
- v1.11 : le temps en session des parties d’appli (Reels…) et des sites est enfin décompté (`Cibles.communes`), détail par appli qui les range sous leur appli.
- v1.12 : réactiver une limite reprend le compte de la période (le temps passé limite coupée compte), nom de la limite modifiable en haut de l’écran d’édition.
- v1.13 : règle « Durée choisie à l’ouverture » (on dit pour combien de temps à chaque lancement, puis l’appli se ferme et, case cochée, reste bloquée aussi longtemps).
- v1.14 : synchro avec le PC et Firefox (`Synchro`, API `site/api/` + base Neon) : le téléphone envoie réglage et passages chaque minute et compte le temps des autres appareils pour les limites qui les visent ; code de liaison dans les Paramètres.
- PC (`pc/`) : programme Java (moteur du téléphone compilé tel quel) + extension Firefox, voir fin de `docs/SYNCHRO_PC.md`.
- v1.15 : « 💻 Relier un PC » affiche un code de 6 chiffres (10 min, une fois) ; le PC l’échange contre le code de liaison (`/api/proposer`, `/api/appairer`, table `appairage`).
- v1.16 : le premier plan est recalé toutes les 2 s sur la fenêtre réellement active (une appli ouverte depuis l’écran verrouillé ou les récents ne passe plus sans contrôle).
