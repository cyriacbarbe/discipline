# Téléphone, PC et Firefox reliés

Décidé le 09/12/2026. But : une règle posée sur le téléphone vaut aussi sur le
PC (applis Windows) et dans Firefox, avec **un seul compte de temps** : 20 min
de Facebook sur le téléphone + 10 min sur Firefox = 30 min partout.

## Principes

- **Le téléphone reste le seul endroit où l'on règle** (anti-triche et garants
  inchangés). Le PC et Firefox ne font qu'appliquer.
- **Pas de verrou sur le PC** (choix de l'utilisateur) : le programme et
  l'extension s'installent normalement ; les désinstaller relève de sa
  responsabilité, comme désinstaller l'appli sur le téléphone.
- Même vocabulaire partout : une clé du journal est un paquet Android
  (`com.facebook.katana`), une partie (`…#reels`) ou un site
  (`site:facebook.com`). `Sites.java` relie déjà site et appli.

## Serveur : Vercel + Neon (comme portiers, billings, marché de Noël)

- Supabase écarté : le plan gratuit n'a que deux projets actifs, déjà pris.
- Projet Vercel `site` (`discipline-garant.vercel.app`, celui des garants) :
  `site/api/[fonction].js` répond à `POST /api/lier`, `/api/envoyer`,
  `/api/recevoir` et passe chaque appel à la fonction SQL du même nom.
- Base Neon branchée par l'intégration Vercel (`DATABASE_URL`).
  `site/schema.sql` fait foi : les fonctions exigent le **code de liaison**
  (secret tiré au hasard par le téléphone, haché côté serveur, saisi une fois
  sur le PC). Déploiement à la main : `cd site && vercel --prod`.
- `reglages` : le réglage du téléphone (`Donnees` sans confiance, garants,
  motifs, applis connues), envoyé quand il change.
- `passages` : les intervalles (appareil, clé, début, fin) de chaque appareil.
  Le passage en cours est renvoyé chaque minute avec sa fin mise à jour.
- Chaque appareil envoie les siens et lit ceux des autres : dans `Journal`, les
  passages distants s'ajoutent aux comptes (retard ≤ 1 min).

## Étapes

1. Serveur + téléphone qui envoie réglage et passages, et reçoit ceux des
   autres (`Synchro.java`, code de liaison dans les Paramètres).
2. Programme PC (Java, reprend `Moteur`, `Limite`, `Condition`, `Periode`,
   `Cibles`, `Sites`) + extension Firefox, reliée au programme par la
   « messagerie native » de Firefox : sites comptés et bloqués.
3. Le programme PC surveille aussi les applis Windows (table processus →
   paquet Android, ex. Facebook pour Windows → `com.facebook.katana`).

Firefox n'installe durablement qu'une extension signée par Mozilla (gratuit,
sans publication : `web-ext sign`, compte Mozilla et clé à créer par
l'utilisateur).

## Étapes 2 et 3 : le programme PC et l'extension Firefox (`pc/`)

Fait le 10/12/2026.

- **Programme** (`pc/src/`, Java 17) : `pc/construire.sh` compile **les fichiers
  du téléphone tels quels** (`Moteur`, `Limite`, `Condition`, `Periode`,
  `Cibles`, `Sites`, `Journal`, `Donnees`, `Horloge`) avec des doublures
  d'Android (`pc/src/android/…` : `Context` = un dossier, `SharedPreferences`
  = un JSON) et des versions PC réduites de `Applications`, `Garant`,
  `Declencheurs`, `Ui`. Une correction du moteur côté Android vaut donc
  aussitôt pour le PC (il suffit de reconstruire). org.json est dans
  `pc/lib/` (jar Maven, vérifié par sha1).
- Liaison du PC : le téléphone propose un code de 6 chiffres (`/api/proposer`, 10 min, effacé une fois servi, 5 essais faux l’annulent) ; le PC l’échange par `/api/appairer` contre le code de liaison, qu’il garde. Le code long est encore accepté.
- `SynchroPc` : appareil `pc`, chaque minute. **N'appelle jamais `/api/lier`**
  et n'envoie jamais de réglage : le code se vérifie par `/api/recevoir`
  (« null » = code faux). Le réglage reçu est écrit dans
  `discipline_v1.json` puis `Donnees` est relu.
- `Surveillant` (toutes les 2 s) : clé au premier plan = l'onglet de Firefox
  (`Sites.cleDeLAdresse`, signalé par l'extension) ou l'appli Windows
  (`PremierPlan` : un PowerShell resté ouvert qui lit GetForegroundWindow ;
  table processus → paquet dans `Applications`, complétable par
  `%USERPROFILE%\.discipline\applis.txt`). Appli bloquée : fermée (taskkill,
  puis de force si elle revient) et bulle près de l'horloge.
- **Extension** (`pc/firefox/`, Manifest V2) : `fond.js` envoie l'adresse de
  l'onglet actif et le focus ; le programme répond (`decision`) ; page
  `bloque.html` ou bulle dans la page. Lien par la messagerie native :
  Firefox lance `hote.bat` (= le jar en mode `hote`), qui relaie vers le
  programme sur `127.0.0.1:47615`.
- Données : `%USERPROFILE%\.discipline` (journal, réglage reçu, code).

Écarts voulus avec le téléphone :
- les listes blanches « tout sauf » ne s'appliquent pas au PC (elles
  bloqueraient tout Firefox) ;
- badge, friction, durée choisie, session à lancer : à faire sur le
  téléphone, le PC bloque en attendant et suit à la synchro suivante ;
- pas de page d'accueil à l'ouverture ni de rallonge sur le PC.

Installer ou mettre à jour (PowerShell, hors de l'appli Claude, car il écrit
dans le registre et le dossier Démarrage) :
`bash pc/construire.sh` puis `powershell -ExecutionPolicy Bypass -File pc\installer.ps1`.
`pc\desinstaller.ps1` fait l'inverse.

Extension : pour essayer, `about:debugging` → « Ce Firefox » → « Charger un
module temporaire » → `pc/firefox/manifest.json` (perdue à la fermeture de
Firefox). Pour de bon : la faire signer par Mozilla, sans publication. Soit
envoyer `pc/build/discipline-firefox.zip` sur addons.mozilla.org → Developer
Hub → « Soumettre un module » → « Sur votre propre site » (aucun outil à
installer), soit `npx web-ext sign --channel=unlisted` avec la clé d'API du
compte. Le compte Mozilla et la clé sont à créer par l'utilisateur.

Fait le 11/12/2026 : version 1.0 signée (module privé `eb6bf90dc30d461aad98`
sur le compte Mozilla de l'utilisateur), installée dans Firefox ;
l'`.xpi` signé est gardé dans `%USERPROFILE%\.discipline\extension\`. Une
nouvelle version : monter `version` dans le manifeste, « Envoyer une nouvelle
version » sur la même fiche, télécharger le fichier signé (connecté, sinon 404).
Mozilla exige `data_collection_permissions` dans le manifeste.
