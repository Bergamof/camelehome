# Caméléhome : launcher Android contextuel

## Contexte

Le propriétaire veut un launcher dont l'accueil, sur une seule page, s'adapte au contexte (heure, jour, lieu, casque, charge) et à ses habitudes : applications et widgets probables sont déduits, pas configurés. Un bouton ouvre la liste complète des applications, triable et groupable. L'usage est personnel, sans diffusion sur un store.

Le projet part de zéro : dossier vide, aucun dépôt GitHub. Les règles de la skill `regles-projet` s'appliquent.

## Choix validés

| Sujet | Choix |
|---|---|
| Stack | Kotlin, Jetpack Compose, Material 3 |
| Android | 14 minimum (`minSdk 34`), `targetSdk`/`compileSdk 37` |
| Widgets | Cartes intégrées + vrais widgets Android |
| Lieu | Position approximative, uniquement quand l'accueil est visible |
| Style | « Caméléon » : dégradé animé qui change selon le moment et le lieu |
| Licence | GPL-3.0 |
| Release | Job lancé à la main : version, tag, release GitHub avec APK, notes « humaines » |

**Versions relevées le 27/12/2026** : AGP 9.5.3, Kotlin 2.5.0, Compose BOM 2026.12.00, Room 2.8.5, DataStore 1.3.0, Robolectric 4.18.1, Roborazzi 1.84.0, Java 25 (LTS). À confirmer au premier build : version de KSP, compatibilité AGP / Kotlin 2.5 / Java 25, version de Gradle (9.9.4 est la dernière). En cas d'incompatibilité : version compatible la plus récente, consignée dans `CLAUDE.md`.

## Fonctionnement

### Accueil (une page, sans défilement)
Description pour un téléphone ; les grands écrans sont traités plus bas.
- Heure, date et contexte en clair (« Bonjour · Maison »).
- 1 à 3 cartes ou widgets pertinents, puis 8 applications suggérées, puis le bouton « Toutes les apps » (ou glissement vers le haut).
- Appui long sur une suggestion : menu de l'application (voir plus bas), avec en plus épingler, ne plus suggérer ici, ne jamais suggérer.
- Les suggestions sont recalculées au retour sur l'accueil, jamais sous le doigt. Une application déjà affichée garde sa place si son score reste proche.

### Déduction des applications
- Chaque lancement est enregistré avec son contexte : heure, jour, lieu, casque, charge, écran plié, déplié ou posé à moitié plié, application précédente.
- Score = somme des lancements passés, pondérée par ancienneté (demi-vie de 14 jours), proximité horaire (circulaire autour de minuit), type de jour, lieu, casque/charge, position du pli et enchaînement d'applications. Pas de modèle opaque : calcul local, testable et explicable (« souvent ouverte ici vers 8 h »).
- L'accès aux statistiques d'utilisation est facultatif. Il compte aussi les ouvertures hors launcher et importe l'historique récent, donc de bonnes suggestions dès le premier jour. Sans lui : applications usuelles par défaut, puis apprentissage.
- Historique limité à 90 jours, effaçable dans les réglages.

### Lieux
- `LocationManager`, sans Google Play Services. Les positions sont regroupées en lieux ; le lieu des nuits devient « Maison », celui des journées de semaine « Travail ». Les noms sont modifiables.
- Limite : deux lieux à moins de 2 ou 3 km peuvent être confondus.

### Cartes et widgets
- **Cartes intégrées** : prochain rendez-vous, prochaine alarme, lecture en cours, batterie faible. Chacune décide seule si elle est pertinente.
- **Vrais widgets** : ajoutés une fois via le sélecteur, puis affichés selon le score de leur application. Caméléhome propose aussi les widgets des applications très utilisées dans le contexte. Android impose un accord de l'utilisateur au premier ajout.
- Pas de carte météo intégrée : l'application n'a **pas la permission Internet**. Le widget d'une application météo joue ce rôle.

### Toutes les applications
- Recherche ; tri alphabétique, dernière utilisation, plus utilisées, date d'installation ; affichage groupé ou non, tri mémorisé.
- Par défaut, rien n'est groupé.
- Appui long = menu de l'application, dont l'entrée « Sélectionner » ouvre le mode sélection (une ou plusieurs applications, un simple appui suffit ensuite). Actions : nouveau groupe (nom obligatoire), groupe existant, groupement automatique, retirer du groupe, épingler à l'accueil, masquer. Désinstaller si une seule application est choisie.
- Une application appartient à un seul groupe à la fois. Les groupes se renomment et se suppriment ; un groupe vide disparaît.
- **Groupement automatique**, application par application : choix antérieur de l'utilisateur, sinon table embarquée des applications connues, sinon catégorie déclarée à Android, sinon mots-clés, sinon « Autres ». Le groupe est créé s'il n'existe pas. Facebook + Angry Birds donne donc « Réseaux sociaux » et « Jeux ».

### Menu d'une application et notifications
Même menu sur l'accueil et dans la liste complète, à la manière de Samsung :
- **Notifications en cours** de l'application : titre, texte, heure. Un appui ouvre la notification, un glissement la supprime (sauf celles qu'Android interdit de supprimer).
- **Réponse directe** : si la notification le permet (messageries surtout), un champ « Répondre » s'ouvre dans le menu et envoie sans ouvrir l'application. Les autres actions de la notification (« Marquer comme lu »…) sont aussi proposées. Un échec d'envoi est signalé et le texte saisi conservé.
- **Raccourcis** de l'application (« Nouveau message »…), puis Sélectionner, Infos, Désinstaller.
- **Badge** sur l'icône : pastille avec le nombre, ou simple point, ou rien (réglage). Un groupe replié affiche le total.
- Une notification en attente augmente un peu le score de l'application, sauf notifications permanentes ou silencieuses.
- Le contenu reste en mémoire vive, n'est jamais enregistré. Android 15 et plus peut masquer les notifications sensibles (codes à usage unique).
- Sans l'accès aux notifications, le menu fonctionne, sans badge ni notifications.

### Pliables et tablettes
La mise en page suit la **taille de la fenêtre**, pas le modèle d'appareil. Elle couvre donc aussi l'écran partagé et la rotation.

| Écran | Accueil | Toutes les apps |
|---|---|---|
| Fold6 fermé (étroit) | Une colonne, 1 à 3 cartes, 8 suggestions sur 4 colonnes | Plein écran |
| Fold6 ouvert (presque carré) | Deux volets de part et d'autre du pli : contexte et cartes à gauche (jusqu'à 4), 12 suggestions à droite | Groupes à gauche, applications à droite |
| Tablette en paysage | Deux volets, jusqu'à 6 cartes ou widgets en grille, 15 suggestions | Groupes à gauche, applications à droite |
| Tablette en portrait | Une colonne large, cartes sur 2 colonnes, 15 suggestions | Plein écran, grille plus dense |

- **Fold ouvert ou fermé = élément de contexte** : Caméléhome apprend que tu ouvres plutôt une liseuse ou une vidéo déplié, la messagerie plié.
- **Mode « posé à moitié plié »**, détecté automatiquement :
  - Posé comme un petit ordinateur (pli horizontal) : moitié haute à regarder de loin (grande horloge, prochain rendez-vous, lecture en cours), moitié basse à toucher (commandes de lecture, 8 suggestions, bouton « Toutes les apps »).
  - Tenu comme un livre (pli vertical) : les deux volets de l'écran ouvert, sans rien sur le pli.
  - Cette position compte aussi comme élément de contexte (vidéo, minuteur, appel visio…).
- Plier, déplier ou poser l'appareil conserve l'écran en cours, la recherche et la sélection. Aucun élément n'est coupé par le pli.
- Chaque widget garde une taille par format d'écran.
- Chaque appareil apprend ses propres habitudes : rien n'est partagé entre le téléphone et la tablette.

### Permissions
Localisation approximative, agenda, statistiques d'utilisation et accès aux notifications (badges, menu, lecture en cours) sont **toutes facultatives**, expliquées au premier lancement et activables plus tard. Pour un APK installé à la main, Android peut exiger « Autoriser les paramètres restreints » : l'écran d'accueil l'explique.

## Architecture

Un module `app`, package `fr.camelehome`, injection manuelle (`AppContainer`), sans Hilt.

- `domain/` : Kotlin pur, sans Android. `SuggestionEngine`, `PlaceClusterer`, `AutoGrouper`, `WidgetRanker`, modèles.
- `data/` : Room (`LaunchEvent`, `Place`, `AppGroup`, `AppGroupMember`, `AppPreference`, `HostedWidget`), DataStore pour les réglages, `AppRepository` (`LauncherApps`, profil professionnel compris).
- `context/` : lecture de l'heure, du lieu, du casque, de la charge et de l'état du pli (`androidx.window`), combinés en un `ContextSnapshot`.
- `widgets/` : `AppWidgetHost`, association, configuration, affichage via `AndroidView` ; cartes intégrées.
- `notifications/` : `NotificationListenerService`, état en mémoire par application et profil.
- `ui/` : `adaptive/` (classes de taille, position du pli), `appmenu/`, `home/`, `drawer/`, `settings/`, `onboarding/`, `theme/` (palettes et dégradé animé, figé si les animations sont désactivées).
- `MainActivity` : catégories `HOME` et `DEFAULT`, `singleTask`, demande du rôle launcher par `RoleManager`.

## Étapes

1. **Initialisation** selon `regles-projet` : Gradle et wrapper, `.sdkmanrc`, ktlint, detekt, Android Lint, `CLAUDE.md`, `README`, `LICENSE`, `CHANGELOG.md`, `Dockerfile` de build, `.claude/settings.json`, CI. Agents : `gardien-du-phare`, `turbo-escargot`, `cerbere-le-paranoiaque`, `capitaine-assertion`. Lighthouse ne s'applique pas à une application native : remplacé par des tests d'accessibilité Compose (libellés, cibles de 48 dp, contrastes).
2. **Launcher utilisable** : rôle HOME, liste des applications, lancement, installations et suppressions suivies en direct.
3. **Liste complète** : recherche, tris, sélection multiple, groupes, groupement automatique, mise en page adaptative dès cette étape.
4. **Contexte et suggestions** : collecte, lieux, moteur, accueil dynamique.
5. **Notifications** : badges, menu d'application, réponse directe.
6. **Cartes et widgets**.
7. **Finitions** : thème caméléon, icône, transitions, premier lancement, réglages, accessibilité.
8. **Release** et audits des agents, jusqu'à zéro constat bloquant ou majeur.

L'étape 1 est le commit initial sur `main` ; les étapes 2 à 8 vont sur une branche, un commit ou plus par étape, dans une seule PR.

### Release (`.github/workflows/release.yml`)
- `workflow_dispatch` avec un choix : correctif, mineure ou majeure (SemVer).
- Le job lance les tests, calcule la version depuis le dernier tag, construit et signe l'APK, date la section du `CHANGELOG.md`, pose le tag et crée la release.
- Les notes viennent de la section « À venir » du `CHANGELOG.md`, rédigée en français simple avec chaque changement : « Nouveautés » et « Problèmes corrigés ». Le technique n'y figure que pour un changement majeur. Si la section est vide, le job s'arrête.

## Ce qu'il faudra du propriétaire

- **Créer le dépôt GitHub** `camelehome` via le formulaire que je proposerai au début. Sans lui, le travail reste local et la CI n'est pas vérifiée.
- **Créer la clé de signature** et l'ajouter aux secrets GitHub (commandes dans le README). La même clé doit servir à chaque version, sinon les mises à jour ne s'installent pas. À sauvegarder.

## Vérification

- **Tests unitaires** : suggestions (matin à la maison / journée au travail, passage de minuit, démarrage sans historique, stabilité), regroupement des lieux, groupement automatique (cas Facebook + Angry Birds, réutilisation d'un groupe existant).
- **Tests d'interface** Robolectric : sélection multiple, création d'un groupe, nom vide refusé, tris, refus de chaque permission, badges et suppression d'une notification, réponse directe (envoi et échec), conservation de l'état au dépliage. Les positions du pli sont simulées avec `androidx.window:window-testing`.
- **Captures** Roborazzi de l'accueil (matin, travail, soir) et de la liste, clair et sombre, aux formats Fold6 fermé, Fold6 ouvert, Fold6 à moitié plié, tablette portrait et paysage, relues et envoyées au propriétaire.
- **Commande unique** : `./gradlew ktlintCheck detekt lint test assembleDebug`, puis `verifier-init.sh`.
- **Émulateur** : impossible ici (pas de KVM) ; un job de CI, sur un profil téléphone et un profil pliable, installe l'APK sur Android 14, le définit comme launcher et vérifie accueil, liste et lancement.
- **Sur les appareils réels** : vrais widgets, notifications, lieux, passage plié/déplié, batterie et fluidité ne peuvent être validés que là. Une courte liste de contrôle accompagnera l'APK. Les fonctions pliables sont livrées testées par simulation seulement, et signalées « à valider sur Fold6 » dans `CLAUDE.md`.

## Hors périmètre

Store, synchronisation ou sauvegarde en ligne, packs d'icônes, Android 13 et antérieurs.
