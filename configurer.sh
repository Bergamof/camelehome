#!/usr/bin/env bash
# Prépare le dépôt et le poste, construit l'APK de développement et l'installe.
# Sans argument : menu. Sinon : ./configurer.sh signature|protection|poste|apk [local|ci]|installer
# Compatible avec le bash 3.2 de macOS.
set -euo pipefail
cd "$(dirname "$0")"

readonly PAQUET=fr.camelehome
readonly APK=out/camelehome-debug.apk
readonly ALIAS_CLE=camelehome
readonly REGLE=main-anti-casse
readonly SDK_PAQUETS=('platform-tools' 'platforms;android-37.2' 'build-tools;37.0.0')
# Empreintes des command-line tools pour macOS ; celle de Linux est dans le Dockerfile.
readonly SHA256_MAC_X86_64=68fff08b9029a454da85def3ecba2063853e59ec68895734ab64bee222d83bda
readonly SHA256_MAC_ARM64=ad8b5eb52d4c3138caa7cc23533d6ac2fb2768276c4c2ccf903965e89a39bb9a

info() { printf '%s\n' "$*" >&2; }
erreur() {
  info "Erreur : $*"
  exit 1
}

demander() {
  local reponse
  read -r -p "$1 " reponse || return 1
  printf '%s' "$reponse"
}

confirmer() {
  local reponse
  reponse=$(demander "$1 [oui/non]") || return 1
  [[ $reponse == oui || $reponse == o ]]
}

besoin() {
  command -v "$1" >/dev/null 2>&1 || erreur "« $1 » est introuvable. $2"
}

besoin_github() {
  besoin gh "Installer GitHub CLI : https://cli.github.com"
  gh auth status >/dev/null 2>&1 || erreur "GitHub CLI n'est pas connecté : lancer « gh auth login »."
}

depot() { gh repo view --json nameWithOwner -q .nameWithOwner; }

# --- Signature des releases -------------------------------------------------

lire_mot_de_passe() {
  local invite=$1 valeur
  read -r -s -p "$invite " valeur || erreur "Mot de passe non saisi."
  printf '\n' >&2
  printf '%s' "$valeur"
}

# Crée la clé si elle n'existe pas. Exporte KEYSTORE_PASSWORD, qui ne passe jamais en argument.
preparer_cle() {
  local cle=$1 confirmation
  if [[ -f $cle ]]; then
    info "Clé existante : $cle (elle n'est pas modifiée)."
    KEYSTORE_PASSWORD=$(lire_mot_de_passe "Mot de passe de la clé :")
    export KEYSTORE_PASSWORD
    keytool -list -keystore "$cle" -alias "$ALIAS_CLE" -storepass:env KEYSTORE_PASSWORD >/dev/null ||
      erreur "Mot de passe refusé, ou alias « $ALIAS_CLE » absent."
    return
  fi
  info "Nouvelle clé de signature : $cle"
  KEYSTORE_PASSWORD=$(lire_mot_de_passe "Choisir un mot de passe (6 caractères au moins) :")
  confirmation=$(lire_mot_de_passe "Le retaper :")
  [[ $KEYSTORE_PASSWORD == "$confirmation" ]] || erreur "Les deux saisies diffèrent."
  [[ ${#KEYSTORE_PASSWORD} -ge 6 ]] || erreur "Mot de passe trop court."
  export KEYSTORE_PASSWORD
  (
    umask 077
    keytool -genkeypair -keystore "$cle" -alias "$ALIAS_CLE" -keyalg RSA -keysize 4096 -validity 10000 \
      -dname "CN=Camelehome" -storepass:env KEYSTORE_PASSWORD -keypass:env KEYSTORE_PASSWORD
  )
}

# Environnement GitHub « release », dont les secrets ne sont lisibles que depuis main.
preparer_environnement() {
  local repo=$1 limite
  local api="repos/$repo/environments/release"
  if limite=$(gh api "$api" -q '.deployment_branch_policy.custom_branch_policies' 2>/dev/null); then
    if [[ $limite != true ]]; then
      info "L'environnement « release » existe et n'est pas limité à certaines branches."
      confirmer "Le limiter à main (ses autres règles de protection seront remplacées) ?" ||
        erreur "Environnement inchangé : aucun secret enregistré."
      limiter_environnement "$api"
    fi
  else
    limiter_environnement "$api"
  fi
  gh api "$api/deployment-branch-policies" -q '.branch_policies[].name' | grep -qx main ||
    gh api -X POST "$api/deployment-branch-policies" -f name=main >/dev/null
}

limiter_environnement() {
  printf '{"deployment_branch_policy":{"protected_branches":false,"custom_branch_policies":true}}' |
    gh api -X PUT "$1" --input - >/dev/null
}

signature() {
  besoin_github
  besoin keytool "Il vient avec Java : lancer d'abord « ./configurer.sh poste »."
  local cle=${CAMELEHOME_KEYSTORE:-$HOME/camelehome.jks} repo
  repo=$(depot)
  preparer_cle "$cle"
  preparer_environnement "$repo"
  if gh secret list --env release -R "$repo" | grep -q '^KEYSTORE_BASE64'; then
    info "Des secrets de signature existent déjà. Les remplacer par une autre clé empêcherait les mises à jour."
    confirmer "Les remplacer ?" || erreur "Secrets inchangés."
  fi
  base64 <"$cle" | tr -d '\n' | gh secret set KEYSTORE_BASE64 --env release -R "$repo"
  printf '%s' "$KEYSTORE_PASSWORD" | gh secret set KEYSTORE_PASSWORD --env release -R "$repo"
  printf '%s' "$KEYSTORE_PASSWORD" | gh secret set KEY_PASSWORD --env release -R "$repo"
  printf '%s' "$ALIAS_CLE" | gh secret set KEY_ALIAS --env release -R "$repo"
  info "Secrets enregistrés. Sauvegarder $cle et son mot de passe hors de cet ordinateur :"
  info "sans eux, les versions suivantes ne s'installeront pas par-dessus les précédentes."
}

# --- Protection de main -----------------------------------------------------

protection() {
  besoin_github
  local repo
  repo=$(depot)
  if gh api "repos/$repo/rulesets" -q '.[].name' | grep -qx "$REGLE"; then
    info "main est déjà protégée (règle « $REGLE »)."
    return
  fi
  gh api -X POST "repos/$repo/rulesets" --input - >/dev/null <<JSON
{"name":"$REGLE","target":"branch","enforcement":"active",
 "conditions":{"ref_name":{"include":["refs/heads/main"],"exclude":[]}},
 "rules":[{"type":"deletion"},{"type":"non_fast_forward"}]}
JSON
  info "main est protégée : ni force-push ni suppression."
}

# --- Poste de développement -------------------------------------------------

java_25() {
  "${JAVA_HOME:+$JAVA_HOME/bin/}java" -version 2>&1 | grep -q 'version "25'
}

# Active la version de .sdkmanrc ; les scripts de SDKMAN ne supportent pas « set -u ».
activer_sdkman() {
  local init="${SDKMAN_DIR:-$HOME/.sdkman}/bin/sdkman-init.sh"
  [[ -s $init ]] || return 1
  set +eu
  # shellcheck source=/dev/null
  source "$init"
  sdk env "${1:-}"
  set -eu
}

preparer_java() {
  java_25 && return
  if [[ ! -s ${SDKMAN_DIR:-$HOME/.sdkman}/bin/sdkman-init.sh ]]; then
    info "Java 25 s'installe avec SDKMAN (https://sdkman.io)."
    confirmer "Télécharger et lancer son installateur ?" || erreur "Installer Java 25, puis relancer."
    besoin curl "L'installer avec le gestionnaire de paquets."
    curl -fsSL https://get.sdkman.io | bash
  fi
  activer_sdkman install
  java_25 || erreur "Java 25 n'est toujours pas actif : ouvrir un nouveau terminal et relancer."
}

dossier_sdk() {
  local declare=""
  [[ -f local.properties ]] && declare=$(sed -n 's/^sdk\.dir=//p' local.properties)
  if [[ -n ${ANDROID_HOME:-} ]]; then
    printf '%s' "$ANDROID_HOME"
  elif [[ -n $declare ]]; then
    printf '%s' "$declare"
  elif [[ $(uname -s) == Darwin ]]; then
    printf '%s' "$HOME/Library/Android/sdk"
  else
    printf '%s' "$HOME/Android/Sdk"
  fi
}

sha256() {
  if command -v sha256sum >/dev/null 2>&1; then sha256sum "$1"; else shasum -a 256 "$1"; fi | cut -d' ' -f1
}

installer_outils_android() {
  local sdk=$1 version systeme attendu temporaire
  version=$(sed -n 's/^ARG CMDLINE_TOOLS=//p' Dockerfile)
  case "$(uname -s)-$(uname -m)" in
    Linux-x86_64)
      systeme=linux
      attendu=$(sed -n 's/^ARG CMDLINE_TOOLS_SHA256=//p' Dockerfile)
      ;;
    Darwin-x86_64) systeme=mac_x86_64 attendu=$SHA256_MAC_X86_64 ;;
    Darwin-arm64) systeme=mac_arm64 attendu=$SHA256_MAC_ARM64 ;;
    *) erreur "Système non pris en charge : installer le SDK avec Android Studio." ;;
  esac
  besoin curl "L'installer avec le gestionnaire de paquets."
  besoin unzip "L'installer avec le gestionnaire de paquets."
  temporaire=$(mktemp -d)
  curl -fsSL -o "$temporaire/outils.zip" \
    "https://dl.google.com/android/repository/commandlinetools-${systeme}-${version}_latest.zip"
  [[ $(sha256 "$temporaire/outils.zip") == "$attendu" ]] || erreur "Empreinte inattendue : archive refusée."
  unzip -q "$temporaire/outils.zip" -d "$temporaire"
  mkdir -p "$sdk/cmdline-tools"
  mv "$temporaire/cmdline-tools" "$sdk/cmdline-tools/latest"
  rm -rf "$temporaire"
}

ecrire_local_properties() {
  local autres=""
  [[ -f local.properties ]] && autres=$(grep -v '^sdk\.dir=' local.properties || true)
  {
    [[ -n $autres ]] && printf '%s\n' "$autres"
    printf 'sdk.dir=%s\n' "$1"
  } >local.properties
}

poste() {
  preparer_java
  local sdk
  sdk=$(dossier_sdk)
  info "SDK Android : $sdk"
  local manager="$sdk/cmdline-tools/latest/bin/sdkmanager"
  [[ -x $manager ]] || installer_outils_android "$sdk"
  info "Lire et accepter les licences Android :"
  "$manager" --licenses
  "$manager" "${SDK_PAQUETS[@]}"
  ecrire_local_properties "$sdk"
  info "Poste prêt."
}

# --- APK de développement ---------------------------------------------------

peut_construire() {
  java_25 || activer_sdkman >/dev/null 2>&1 || true
  java_25 && [[ -d $(dossier_sdk)/platforms ]]
}

construire() {
  local mode=${1:-}
  if [[ -z $mode ]]; then
    if peut_construire; then mode=local; else mode=ci; fi
  fi
  mkdir -p out
  case $mode in
    local)
      peut_construire || erreur "Java 25 ou SDK Android absent : lancer « ./configurer.sh poste »."
      ANDROID_HOME=$(dossier_sdk) ./gradlew assembleDebug
      cp app/build/outputs/apk/debug/app-debug.apk "$APK"
      ;;
    ci) telecharger ;;
    *) erreur "Mode inconnu : $mode (local ou ci)." ;;
  esac
  info "APK : $(pwd)/$APK"
}

telecharger() {
  besoin_github
  local repo execution temporaire
  repo=$(depot)
  # « --event push » écarte les pull requests, dont celles d'un fork depuis sa propre branche main.
  execution=$(gh run list -R "$repo" -w ci.yml -b main --event push --status success -L 1 --json databaseId -q '.[0].databaseId')
  [[ -n $execution ]] || erreur "Aucune CI réussie sur main."
  temporaire=$(mktemp -d)
  info "Téléchargement de l'APK de la dernière CI réussie sur main…"
  gh run download "$execution" -R "$repo" -n apk-debug -D "$temporaire"
  mv "$temporaire/app-debug.apk" "$APK"
  rm -rf "$temporaire"
}

# --- Installation par ADB ---------------------------------------------------

trouver_adb() {
  if command -v adb >/dev/null 2>&1; then
    command -v adb
  else
    local adb
    adb="$(dossier_sdk)/platform-tools/adb"
    [[ -x $adb ]] || erreur "« adb » est introuvable : lancer « ./configurer.sh poste »."
    printf '%s' "$adb"
  fi
}

aide_appareil() {
  info "Aucun appareil prêt. Sur le téléphone :"
  info "  1. Réglages > À propos > Informations sur le logiciel : toucher 7 fois « Numéro de version »."
  info "  2. Options pour les développeurs : activer « Débogage USB » (câble) ou « Débogage sans fil »."
  info "  3. Accepter la demande d'autorisation affichée par le téléphone."
  info "Sans fil : « adb pair adresse:port », puis « adb connect adresse:port »."
}

# Affiche le numéro de série de l'appareil choisi.
choisir_appareil() {
  local adb=$1 liste nombre rang
  liste=$("$adb" devices | awk 'NR > 1 && $2 == "device" { print $1 }')
  if [[ -z $liste ]]; then
    aide_appareil
    exit 1
  fi
  nombre=$(printf '%s\n' "$liste" | wc -l | tr -d ' ')
  if [[ $nombre -eq 1 ]]; then
    printf '%s' "$liste"
    return
  fi
  info "Plusieurs appareils :"
  printf '%s\n' "$liste" | awk '{ print "  " NR ". " $0 }' >&2
  rang=$(demander "Lequel (1 à $nombre) ?")
  if ! [[ $rang =~ ^[0-9]+$ ]] || ((rang < 1 || rang > nombre)); then erreur "Choix invalide."; fi
  printf '%s\n' "$liste" | sed -n "${rang}p"
}

installer() {
  local adb appareil sortie
  adb=$(trouver_adb)
  appareil=$(choisir_appareil "$adb")
  if ! { [[ -f $APK ]] && confirmer "Réutiliser l'APK du $(date -r "$APK" '+%d/%m à %H:%M') ?"; }; then
    construire
  fi
  if sortie=$("$adb" -s "$appareil" install -r "$APK" 2>&1); then
    info "Installé sur $appareil."
    return
  fi
  info "$sortie"
  [[ $sortie == *INSTALL_FAILED_UPDATE_INCOMPATIBLE* ]] || erreur "Installation refusée."
  info "Une version signée avec une autre clé est installée. La désinstaller efface ses données"
  info "(habitudes apprises, groupes, widgets)."
  confirmer "Désinstaller Caméléhome de $appareil ?" || erreur "Rien n'a été désinstallé."
  "$adb" -s "$appareil" uninstall "$PAQUET"
  "$adb" -s "$appareil" install "$APK"
  info "Installé sur $appareil."
}

# --- Menu -------------------------------------------------------------------

executer() {
  case $1 in
    signature) signature ;;
    protection) protection ;;
    poste) poste ;;
    apk) construire "${2:-}" ;;
    installer) installer ;;
    *) erreur "Commande inconnue : $1 (signature, protection, poste, apk, installer)." ;;
  esac
}

menu() {
  local choix commande statut
  while true; do
    printf '\nCaméléhome\n' >&2
    printf '  1. Préparer la signature des releases\n  2. Protéger main\n  3. Préparer ce poste\n' >&2
    printf "  4. Construire l'APK de développement\n  5. L'installer sur un appareil\n  q. Quitter\n" >&2
    choix=$(demander "Choix :") || return 0
    case $choix in
      1) commande=signature ;;
      2) commande=protection ;;
      3) commande=poste ;;
      4) commande=apk ;;
      5) commande=installer ;;
      q) return 0 ;;
      *) continue ;;
    esac
    # Un échec ramène au menu ; « set -e » reste actif dans le sous-shell.
    set +e
    (
      set -e
      executer "$commande"
    )
    statut=$?
    set -e
    [[ $statut -eq 0 ]] || info "L'opération n'a pas abouti."
  done
}

if [[ $# -eq 0 ]]; then
  menu
else
  executer "$@"
fi
