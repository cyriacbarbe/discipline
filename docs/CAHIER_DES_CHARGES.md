# Cahier des charges — Discipline v1 (refonte)

Décidé le 24/09/2026. Refonte complète livrée **d'un coup** (pas par étapes),
**on repart de zéro** : les règles et badges de la v0.5 ne sont pas convertis.
Style **sombre et sobre** : grosses cartes arrondies, vert = ok, rouge = bloqué.

## Modèle

**Limite = cibles + conditions (combinées ET/OU) + exceptions + action.**

- **Cibles** : des applis et/ou des groupes.
- **Groupes** : une appli peut être dans plusieurs groupes, et c'est **affiché**
  (pastilles sur l'appli). Une limite sur un groupe compte le **temps cumulé**
  du groupe. À l'installation d'une appli, on propose de l'ajouter à un groupe.
- **Combiner** : un bouton « Combiner avec une autre règle » demande **ET ou
  OU**, avec un petit curseur entre les deux conditions pour basculer.
- **Interrupteur** par limite, **mode vacances** global (jusqu'à une date),
  **profils** (ensembles de limites activés d'un coup : Travail, Weekend…).

## Types de limites (chacun est un type distinct)

1. **Temps par période** : pas plus de X min par heure, jour ou semaine.
2. **Ouvertures par période** : pas plus de N ouvertures par heure, jour ou
   semaine.
3. **Durée de session** : jamais plus de X min d'affilée.
4. **Sessions autorisées** : N sessions par heure, jour ou semaine, avec une
   durée maximale par session.
5. **Pause après usage** : après avoir fermé l'appli, attendre X min.
6. **Pause proportionnelle** : attente = temps passé × coefficient.
7. **Friction à l'ouverture** : compte à rebours de X s avant d'accéder à
   l'appli.
8. **Blocage immédiat** : « bloque-moi ça pendant X », lancé à la main.
9. **Badge NFC** : l'appli reste fermée tant que la puce n'est pas bipée. La
   **durée du déblocage est choisie dans la règle** : une session, X min ou
   jusqu'à la fin de la période.

**Périodes**
- **Heure** : heure pile **ou** fenêtre glissante de 60 min, au choix dans la
  règle.
- **Jour** : l'heure de début des 24 h se choisit dans la règle.
- **Semaine** : le jour et l'heure de début se choisissent dans la règle.

**Exceptions et variantes** : jours de la semaine, plages horaires,
dates/périodes, **valeur différente par jour** (1 h en semaine, 3 h le
dimanche). Imbriquer, par exemple 1 h par jour **et** 10 min par heure, se
fait avec ET.

## Quand la limite est atteinte

- **Action** : fermer l'appli (retour à l'accueil), **ou** ouvrir une autre
  appli choisie, **ou** afficher un écran de blocage.
- **Écran de blocage vraiment libre** : texte libre (nouveau ou pris dans la
  bibliothèque des anciens messages), image, variables du jour (`{temps}`,
  `{ouvertures}`…), message tiré au hasard dans une sélection, « de nouveau
  disponible dans 2 h 14 ».
- **Rallonge réglable par règle** : aucune, ou +X min N fois par période,
  éventuellement après une attente ou un bip NFC. Les rallonges sont comptées
  dans les stats.
- **Bulles de temps restant** : un petit bandeau superposé qui disparaît après
  3 s. Les seuils se choisissent dans la règle (ex. 15, 5 et 1 min). Demande
  la permission « afficher par-dessus les autres applis ».

## Accueil

1. **Carré** : temps passé sur le téléphone aujourd'hui, puis le temps sur le
   groupe **« Suivies »** (applis ou groupes choisis, qu'ils aient une règle ou
   non) et le détail des applis les plus utilisées, avec la comparaison à la
   semaine précédente.
2. **Lignes des limites en vigueur**, avec leur interrupteur. Un clic ouvre le
   détail : compteurs du jour (ouvertures bloquées ou autorisées, temps
   utilisé et restant, rallonges), graphe sur 7 et 30 jours.
3. Bouton **« Ajouter une limite »**, qui ouvre la page de choix du type.

## Paramètres globaux

- Tolérance de session : si on revient dans l'appli en moins de X s, c'est la
  même session. **5 s par défaut.**
- Heure de début de la journée pour l'accueil.
- Gestion des groupes, de la bibliothèque de messages et des profils.
- **Onglet anti-triche, fonctionnel, réglé sur « Libre » par défaut.** Options :
  délai avant d'assouplir ou de supprimer une règle (durcir reste immédiat),
  NFC exigé pour modifier, alerte si l'accessibilité est coupée, et plus tard
  un administrateur de l'appareil contre la désinstallation.

## Hors périmètre (plus tard)

- Blocage des sites web dans les navigateurs, à faire avec la connexion au PC.

## Livré en v1.0 (24/09/2026) — écarts et simplifications

- **Mesure du temps** : l'appli tient son propre journal (`files/journal.txt`,
  35 jours) à partir du service d'accessibilité ; la permission « accès à
  l'utilisation » n'est plus demandée.
- **Bulles** : affichées par le service d'accessibilité
  (`TYPE_ACCESSIBILITY_OVERLAY`), sans permission de superposition.
- **Anti-triche** : toute modification, désactivation ou suppression d'une
  limite *active* compte comme un assouplissement (pas de comparaison fine
  des réglages) ; créer ou activer est immédiat. Idem pour retirer des applis
  d'un groupe utilisé, passer à un profil qui éteint des limites, partir en
  vacances, relâcher l'anti-triche. Administrateur de l'appareil : pas encore.
- **NFC** : n'importe quel badge enregistré débloque toutes les règles
  « badge NFC » (pas de badge attitré par règle).
- **Rallonge** : suspend toute la limite pendant X min.
- **Nouvelle appli installée** : proposée dans une carte de l'accueil
  (« Ajouter à un groupe »), au prochain passage sur l'accueil.
- **Comparaison de l'accueil** : aujourd'hui face à la moyenne par jour des
  7 jours précédents.
- **Friction et badge** passent toujours par l'écran de blocage, quelle que
  soit l'action choisie.

## Livré en v1.2 (24/09/2026) — ajouts et limites connues

- **Corrigé depuis la v1.0** : chaque badge n'ouvre que les règles qui le
  citent (aucun coché = tous) ; la rallonge ne sert qu'une fois la limite
  atteinte ; une ouverture compte pour une session (tolérance réglable) ;
  administrateur de l'appareil disponible ; bloquer une appli bloque son site.
- **Se bloquer mieux** : mode strict (pages des Réglages qui arrêteraient
  Discipline refermées), frictions (phrase à recopier, motif écrit, calcul,
  attente qui double), rallonge progressive ou justifiée, Shorts/Reels, sites et
  mots-clés, notifications en sourdine, « tout le téléphone sauf… », noir et
  blanc (exige `adb shell pm grant fr.discipline.app
  android.permission.WRITE_SECURE_SETTINGS`), dupliquer une limite.
- **Déclencheurs de profil** (lieu, Wi-Fi, Bluetooth, en charge, agenda, Ne pas
  déranger) : vérifiés toutes les 30 s depuis le service ; ils allument les
  limites du profil *en plus* des autres, puis les rendent, sans jamais rien
  éteindre. Le Bluetooth ne voit que les appareils connectés après le
  démarrage du service. Lieu : position réseau toutes les 5 min au plus.
- **Personne de confiance** : dix codes à usage unique (hachés), affichés une
  seule fois ; un code passe le délai d'assouplissement, sans rien changer au
  badge NFC. Honnêteté requise : on voit les codes en les créant.
- **Bilan hebdomadaire** : notification le lundi dès 9 h (semaine lundi →
  dimanche), écran « Bilan » depuis l'historique, envoi par SMS ou partage.
  Les compteurs de blocages ne sont gardés que 40 jours.
- **Widget** : temps du jour, limites qui bloquent ou comptent (5 lignes),
  bouton « Concentration » qui lance la limite à blocage immédiat (l'accueil
  s'il y en a plusieurs). Rafraîchi chaque minute par le service.

## v1.3 — plus naturel

- **Ajouter une limite** part d'une intention (« Limiter mon temps », « Quelques
  sessions par jour », « Bloquer complètement », « Bloquer à certaines heures »
  = temps 0 de 22:00 à 07:00…), puis ouvre tout de suite le choix des applis.
- **Édition** : une phrase en tête dit ce que fera la limite ; sections Sur quoi
  / Règle / Quand ; réglettes − / + (pas de 1 sous 10 min, 5 jusqu'à 2 h, 15
  au-delà ; toucher la valeur pour la taper) ; période et jours en pastilles ;
  nom, sites, combinaisons ET/OU, dates exclues, action, messages, rallonge,
  bulles et options rangés dans « Plus de réglages ».
- **Zéro autorisé** pour temps, ouvertures, sessions, durées, pauses, friction,
  rallonges ; 0 = bloquée tant que la limite s'applique.
- **Accueil** : chaque carte dit sa règle en phrase et montre une jauge du
  premier quota (vert, orange à 80 %, rouge) ; roue ⚙ agrandie.
- **Écran de blocage** : la raison chiffrée (« Tu as déjà utilisé tes 3
  sessions aujourd'hui »), la règle en clair et la liste des sessions de la
  période (HH:MM → HH:MM, durée, total). Les messages perso restent en tête.
- **Remise à zéro** (⚙) de l'heure, de la journée ou de la semaine : un
  horodatage par unité (`etats.remise`) sert de début de comptage ; jour efface
  aussi l'heure, semaine tout. C'est un assouplissement : passe par l'anti-triche.
- **⚙ > Widget d'accueil** : l'ajouter (`requestPinAppWidget`), choisir ce qu'il
  montre (temps, limites, concentration) et quelles limites.

## v1.4 — le widget se règle widget par widget

- **Un réglage par widget** (`Donnees.ReglageWidget`, rangé par identifiant
  Android dans `widgets`) ; l'ancien réglage unique devient le « réglage de
  départ » des prochains. Le réglage s'ouvre à la pose (`android:configure`),
  par appui long > Réglages (Android 12+, `reconfigurable`) ou ⚙ > Widget
  d'accueil, qui liste les widgets posés. Retiré de l'écran, son réglage part
  (`onDeleted`) ; restauré, il suit la renumérotation (`onRestored`).
- **Contenus** : temps du jour + hier à la même heure, profil actif, limites
  (1 à 10 lignes) avec sessions / ouvertures restantes, 0 à 5 applis les plus
  utilisées, bouton Concentration.
- **Actions** : le profil touché ouvre `WidgetChoixActivity` pour en changer
  (même anti-triche qu'à l'écran Profils : `Ecran.activerProfil`) ; le bouton
  lance une concentration choisie, ou demande laquelle ; toucher le temps ou
  les limites ouvre Historique, Accueil, Bilan ou rien.
- **Apparence** : fond (sombre, noir, bleu nuit, vert) teinté sur une image
  (`widget_fond`) avec opacité 0–100 %, trois tailles de texte, mode compact
  sur une ligne (`widget_compact.xml`, mêmes identifiants).

## v1.5 — sessions, alerte nommée, veille

- **Réactiver une limite la remet à zéro** — *annulé en v1.12* : réactiver
  reprend le compte de la période (jour, semaine…), temps passé limite coupée
  compris. Seule la remise à zéro des Paramètres (`Donnees.remise`) fait
  repartir de 0 ; `Moteur.depuis` ne lit plus `activee`.
- **Alerte qui nomme la limite** : « X est bloquée par « limite » : raison »,
  en bulle 5 s (aussi quand l'action ouvre une autre appli) ; l'écran de
  blocage le dit en orange.
- **Sessions = pauses par-dessus les autres limites** : une condition
  « Sessions » ne bloque jamais (ignorée dans le ET/OU). Quand une autre limite
  bloque une appli qu'elle couvre et qu'il en reste, l'écran de blocage propose
  « Lancer une session de N min » : c'est compté (`debuts`), et jusqu'à `fin`
  (minutes d'horloge, pas d'usage) toutes les applis de la limite sont libres
  (`Moteur.sessionEnCours`, son et image dans l'image compris). Compte à rebours
  en notification + bulles de la limite ; à la fin, écran « Session terminée »
  si une autre limite bloque, bulle sinon.
- **Écran éteint ou verrouillé : rien ne compte** (`enUsage` dans le service).
  Un événement de fenêtre écran éteint rouvrait le journal jusqu'au matin
  (appli de sommeil comptée 7 h).

## v1.6 — garants

Des proches qui valident chaque assouplissement, par SMS, sans serveur ni
compte. Code : `Garant.java` (état, liens, vérification), `GarantActivity`
(Anti-triche → Garants), page `site/public/g/index.html` (Vercel).

- **Règle** : tant qu'un garant est actif, tout ce qui passe par `Ecran.garde`
  (donc tout assouplissement) demande son accord ; le délai et les codes de
  confiance ne servent plus. Durcir reste libre. Plusieurs garants : un seul
  oui suffit. Sans réponse, rien ne s'assouplit (demande oubliée après 48 h).
- **Invitation** : SMS avec `…/g/#i=<base64 {g, n, p}>`. La page crée une clé
  ECDSA P-256 **non exportable** (IndexedDB du navigateur du garant) et renvoie
  par SMS `…/g/#r=g.<id>.<clé publique brute>`.
- **Demande** : SMS avec `…/g/#d=<base64 {g, d, t, n, p}>` ; « J'accepte »
  signe `ok.<garant>.<demande>` et renvoie `…/g/#r=a.<garant>.<demande>.<r‖s>`.
  Sur Android, la page ouvre `discipline://garant?r=…` (`GarantActivity`),
  qui vérifie (`SHA256withECDSA`, r‖s converti en DER) puis applique le
  changement gardé dans la demande. Secours : coller le SMS dans l'appli.
  Pas de lecture des SMS (marche aussi en RCS/iMessage, zéro permission).
- **Protections** : le premier garant s'ajoute librement ; les suivants, le
  retrait d'un garant et la pause demandent toujours l'accord d'un garant (même
  en pause) — sinon s'ajouter soi-même comme garant ouvrirait tout. Une
  nouvelle clé pour un garant existant (« Clé perdue ») n'entre en service
  qu'après 72 h. Un import de réglages ne touche pas aux garants.
- **Pause** (1 h à 1 semaine) : accordée par le garant ; pendant ce temps,
  l'anti-triche redevient celui d'avant (délai, badge, codes).
- **Limite connue** : Safari (iPhone) peut effacer la clé d'un site peu visité
  (~7 jours d'usage sans visite). Le garant voit alors « clé introuvable » et
  on lui renvoie une invitation (clé active 72 h plus tard).
- Honnêteté restante : l'invitation du premier garant passe par ton téléphone,
  tu pourrais y répondre toi-même. Le reste est infalsifiable sans sa clé.

## v1.13 — durée choisie à l'ouverture

- **Dixième type de règle** (`Condition.DUREE_CHOISIE`, « ⏳ Choisir ma durée à
  chaque ouverture ») : à l'ouverture d'une appli de la limite, l'écran de
  blocage demande « Pour combien de temps ? » (5, 10, 15… jusqu'au maximum
  réglé dans la règle, `valeur`), avec la case « Ensuite, la bloquer aussi
  longtemps », cochée d'office.
- **État** (`etat(c.id)`) : `fin` = fin du temps choisi, `pause` = fin du
  blocage qui suit (0 si la case est décochée) ; posés par
  `Moteur.choisirDuree`. Le temps court **à l'horloge** et vaut pour toutes
  les applis de la limite, comme une session.
- À la fin : bulle 30 s avant, puis l'écran revient — compte à rebours du
  blocage si la case était cochée, sinon un nouveau choix de durée.
- Se combine en ET/OU avec les autres règles (un temps par jour continue de
  compter) ; la page d'accueil v1.10 ne s'ajoute pas par-dessus, ses jauges
  sont reprises sous le choix de durée (`BlocageActivity.jauges`).
- Baisser le maximum durcit ; le monter passe par l'anti-triche. Décocher la
  case est libre, c'est voulu.
