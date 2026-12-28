# Caméléhome

Un launcher Android qui change avec toi : sur une seule page, les applications et widgets utiles ici et maintenant. Android 14 minimum.

Aucune permission Internet : habitudes, lieux et notifications restent sur l'appareil.

## Prérequis
- Java 25 via [SDKMAN!](https://sdkman.io/install)
- [Android SDK](https://developer.android.com/studio#command-tools) : `platforms;android-37.2`, `build-tools;37.0.0`, `platform-tools`

Gradle est fourni par `./gradlew`.

## Environnement
Installer la version épinglée dans `.sdkmanrc` :

```bash
sdk env install
```

Activer à la main :

```bash
sdk env
```

Bascule automatique : mettre `sdkman_auto_env=true` dans `~/.sdkman/etc/config`.

Vérifier (attendu : `openjdk version "25…`) :

```bash
java -version
```

Indiquer le SDK Android par la variable `ANDROID_HOME`, ou par `sdk.dir=…` dans `local.properties`.

## Script de configuration
Sous Linux ou macOS (WSL sous Windows), un menu regroupe les réglages courants :

```bash
./configurer.sh
```

Chaque choix s'appelle aussi directement : `poste` (Java 25 et SDK Android), `apk` (APK de développement dans `out/`, construit ici ou repris de la CI), `installer` (envoi sur un appareil par ADB), `signature` (clé et secrets des releases), `protection` (ni force-push ni suppression de `main`).

## Lancement, tests, build

```bash
./gradlew installDebug
```

```bash
./gradlew ktlintCheck detekt lintDebug testDebugUnitTest
```

```bash
./gradlew assembleDebug
```

Sans SDK local, construire l'APK avec Docker (il est écrit dans `out/`) :

```bash
docker build --output out .
```

## Installer
Télécharger l'APK de la [dernière version](https://github.com/Bergamof/camelehome/releases/latest) sur l'appareil et l'ouvrir. Au premier lancement, Caméléhome propose ses autorisations, toutes facultatives. Si Android en refuse une, ouvrir la fiche de l'application, menu ⋮, « Autoriser les paramètres restreints ».

## Publier une version
Une seule fois, avec GitHub CLI connecté (`gh auth login`) :

```bash
./configurer.sh signature
```

Le script crée `~/camelehome.jks` s'il n'existe pas et enregistre les secrets dans l'environnement GitHub `release`, limité à `main`. **Sauvegarder la clé et son mot de passe** : sans eux, les versions suivantes ne s'installeront pas par-dessus les précédentes.

Ensuite, pour chaque version : onglet « Actions » → « Release » → « Run workflow », choisir corrective, mineure ou majeure. Les notes viennent de la section « À venir » de `CHANGELOG.md`.

## À vérifier sur un appareil réel
- Caméléhome s'ouvre avec le bouton accueil, y compris après un redémarrage.
- Un widget s'ajoute, se configure, se redimensionne.
- Répondre à un message depuis l'appui long sur son icône.
- Après quelques jours, « Maison » et « Travail » sont reconnus et les suggestions collent au moment.
- Plier, déplier et poser à moitié plié gardent l'écran en cours (à valider sur un pliable).
- Batterie : pas de consommation inhabituelle dans les réglages Android.

## Intégration continue
Chaque envoi sur `main` et chaque pull request passent lint, tests, build, parcours sur émulateur (téléphone et pliable), image Docker et contrôles de sécurité. Les pull requests reçoivent un commentaire récapitulatif.
La publication d'une version exige que ces vérifications aient réussi sur le commit publié.

## Licence
[GPL-3.0](LICENSE).
