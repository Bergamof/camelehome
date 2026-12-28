# Caméléhome

Launcher Android dont l'accueil s'adapte au contexte et aux habitudes. Usage personnel, pas de store.
Plan validé par le propriétaire du projet (périmètre, comportement, écrans pliables) : `docs/plans/plan-initial.md`.

## Stack
- Kotlin 2.5 (intégré à AGP 9), Jetpack Compose + Material 3, Room, DataStore. Un module `app`, package `fr.camelehome`, sans Hilt.
- Java 25 (`.sdkmanrc`, lu par la CI ; même version dans le `Dockerfile`, à changer ensemble). `minSdk 34`, compile 37.2, cible 37.
- Versions des dépendances : `gradle/libs.versions.toml`.

## Commandes
- Lint/format : `./gradlew ktlintCheck detekt lintDebug` (correction : `./gradlew ktlintFormat`)
- Tests : `./gradlew testDebugUnitTest` (un seul : `--tests 'fr.camelehome.MainActivityTest'`)
- Build : `./gradlew assembleDebug` ; release : `./gradlew assembleRelease -PappVersion=X.Y.Z`
- Installation : `./gradlew installDebug`
- Configuration, APK et ADB : `./configurer.sh` (testé par `python3 -m unittest discover -s ci`, analysé par `shellcheck` en CI)

## Contexte et outils MCP
- Connecteurs claude.ai coupés (`disableClaudeAiConnectors` dans `.claude/settings.json`).
- Serveurs MCP du projet : aucun. Un besoin s'ajoute dans `.mcp.json`, avec accord du propriétaire.

## CI
- `.github/workflows/ci.yml` : sur chaque PR → lint, test, build, emulateur (`ci/smoke.sh`), docker, securite → job `report` qui commente la PR. Toute nouvelle vérification va aussi dans les `needs` de `report`.
- Pas de Lighthouse (application native) : accessibilité vérifiée par les tests Compose.

## Équipe d'agents (`.claude/agents/`)
| Agent | Rôle | Modèle |
|---|---|---|
| Chef Bouillon (session principale) | seul développeur | celui de la session |
| `gardien-du-phare` | UX et accessibilité | `sonnet` |
| `turbo-escargot` | performances et batterie | `sonnet` |
| `cerbere-le-paranoiaque` | sécurité et vie privée | `opus` |
| `capitaine-assertion` | qualité des tests | `sonnet` |

Les spécialistes ne modifient aucun fichier.

## Méthode de travail
- Choix structurant non tranché, ou remise en cause d'un choix validé : demander au propriétaire.
- Boucle : développement → rapports des seuls spécialistes concernés → corrections, jusqu'à zéro bloquant ou majeur.
- `model:` toujours explicite, changé d'un cran seulement sur preuve et consigné ici.

## Définition de « done »
- Toutes les CI vertes sur le dernier commit poussé. Sinon : « terminé localement, CI non vérifiée ».
- Interdit sans accord du propriétaire : désactiver un test, assouplir le lint, `continue-on-error`, supprimer un job, baisser un seuil.
- Échec externe : une relance puis diagnostic ; ~3 échecs sur le même problème : s'arrêter et exposer les pistes.

## Releases et versionnement
- SemVer ; la version vit dans le tag git `vX.Y.Z` (passée au build par `-PappVersion`). `main` seule, pas de préversions.
- Job lancé à la main par le propriétaire (`release.yml` + `ci/release.py`, testé par `python3 -m unittest discover -s ci`) : version, tag, release GitHub avec l'APK signé. Secrets : voir README.
- `CHANGELOG.md` tenu à la main, section « À venir », en français simple : « Nouveautés » et « Problèmes corrigés ». Rien de technique sauf changement majeur. Toute modification visible y ajoute sa ligne.

## Architecture
- `app/src/main/kotlin/fr/camelehome/` : `domain/` (Kotlin pur), `data/`, `context/`, `widgets/`, `notifications/`, `ui/`.

## Décisions techniques
- 2026-12-28 : pas de permission INTERNET, données sur l'appareil uniquement.
- 2026-12-28 : Semgrep plutôt que CodeQL (prise en charge du Kotlin récent).
- 2026-12-28 : detekt 2.0 alpha, nécessaire avec Java 25 et Kotlin 2.5.

## Pièges et conventions
- Robolectric tourne avec `sdk=36` (`app/src/test/resources/robolectric.properties`).
- Compose 1.13 exige compileSdk ≥ 37.1.
- Fonctions pliables testées par simulation seulement : « à valider sur Fold6 ».
- Textes d'interface en français, dans `strings.xml`.
- Captures d'écran : `./gradlew testDebugUnitTest --tests 'fr.camelehome.ui.ScreenshotTest' -Proborazzi.test.record=true`.
- Sans locale UTF-8 (`LANG=C.UTF-8`), la compilation des tests échoue sur les noms accentués.
- Tests Compose : une coroutine qui reprend sur le fil principal exige `shadowOf(Looper.getMainLooper()).idle()` dans `waitUntil`.

## État du projet
- Fait : étapes 1 à 8 du plan et audits (aucun bloquant ni majeur). Reste : première version (clé de signature du propriétaire), essais sur appareil.

## Licence
GPL-3.0 : tout nouveau fichier et toute dépendance restent compatibles.

## Code et Git
- Tout nouveau code est testé.
- Conventional Commits en anglais. Dépôt public, développement initial poussé directement sur `main`, sans PR (choix du propriétaire) ; aucune donnée personnelle dans le dépôt.
- Lint et tests au vert avant chaque commit.

## Maintenance de ce fichier
- Mis à jour dans le même commit que le changement qui le concerne. Moins de ~150 lignes.
