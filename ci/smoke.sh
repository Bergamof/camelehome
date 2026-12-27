#!/usr/bin/env bash
# Sur un émulateur démarré : installe l'APK, en fait le launcher et parcourt accueil, liste et lancement.
set -euo pipefail
apk=${1:?usage: smoke.sh fichier.apk}

screen() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null
  adb shell cat /sdcard/ui.xml
}

# Attend un texte puis retourne le centre de son nœud.
find_text() {
  for _ in $(seq 30); do
    bounds=$(screen | tr '>' '\n' | grep -F "text=\"$1\"" | grep -oE 'bounds="[^"]+"' | head -1 || true)
    if [[ -n "$bounds" ]]; then
      read -r x1 y1 x2 y2 <<<"$(grep -oE '[0-9]+' <<<"$bounds" | tr '\n' ' ')"
      echo "$(((x1 + x2) / 2)) $(((y1 + y2) / 2))"
      return
    fi
    sleep 2
  done
  echo "Texte introuvable : $1" >&2
  screen >&2
  return 1
}

tap() {
  local point
  point=$(find_text "$1")
  # shellcheck disable=SC2086
  adb shell input tap $point
}

adb install -r "$apk"
adb logcat -c
adb shell cmd package set-home-activity fr.camelehome/.MainActivity
adb shell input keyevent KEYCODE_HOME

# Le premier écran peut demander à faire défiler jusqu'au bouton.
find_text "Bienvenue dans Caméléhome" >/dev/null
for _ in 1 2 3 4; do adb shell input swipe 500 1500 500 300 200; done
tap "Commencer"
tap "Toutes les apps"
tap "Rechercher"
adb shell input text "Sett"
sleep 2
tap "Settings"
sleep 3
adb shell dumpsys activity activities | grep -E 'ResumedActivity' | grep -q settings
adb shell input keyevent KEYCODE_HOME
find_text "Toutes les apps" >/dev/null

if adb logcat -d -b crash | grep -q fr.camelehome; then
  adb logcat -d -b crash
  exit 1
fi
echo "Parcours réussi"
