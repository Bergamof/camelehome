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

## Installer
Télécharger l'APK de la [dernière version](https://github.com/Bergamof/camelehome/releases/latest) sur l'appareil et l'ouvrir. Au premier lancement, Caméléhome propose ses autorisations, toutes facultatives. Si Android en refuse une, ouvrir la fiche de l'application, menu ⋮, « Autoriser les paramètres restreints ».

## Publier une version
Une seule fois, créer la clé de signature et **la sauvegarder** : sans elle, les versions suivantes ne s'installeront pas par-dessus les précédentes.

```bash
keytool -genkeypair -v -keystore ~/camelehome.jks -alias camelehome -keyalg RSA -keysize 4096 -validity 10000
```

Puis l'enregistrer dans les secrets du dépôt (`gh` demandera les mots de passe) :

```bash
base64 -w0 ~/camelehome.jks | gh secret set KEYSTORE_BASE64 -R Bergamof/camelehome
```

```bash
gh secret set KEYSTORE_PASSWORD -R Bergamof/camelehome
```

```bash
gh secret set KEY_ALIAS -R Bergamof/camelehome --body camelehome
```

```bash
gh secret set KEY_PASSWORD -R Bergamof/camelehome
```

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
Protéger `main` en rendant ces vérifications obligatoires.

## Licence
[GPL-3.0](LICENSE).
