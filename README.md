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

## Intégration continue
Chaque pull request passe lint, tests, build, image Docker et contrôles de sécurité, puis reçoit un commentaire récapitulatif.
Protéger `main` en rendant ces vérifications obligatoires.

## Licence
[GPL-3.0](LICENSE).
