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
