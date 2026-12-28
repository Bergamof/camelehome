"""Exécute configurer.sh avec de faux outils : rien ne sort de la machine."""

import os
import re
import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path

RACINE = Path(__file__).resolve().parent.parent
MOT_DE_PASSE = "tres-secret-42"

STUBS = {
    "gh": """
case "$*" in
  "repo view"*) echo moi/depot ;;
  "run list"*) echo 123 ;;
  "run download"*) for dossier; do :; done; echo apk >"$dossier/app-debug.apk" ;;
  "secret set"*) cat >/dev/null ;;
  "secret list"*) echo "$SECRETS_EXISTANTS" ;;
  *"environments/release -q"*) exit 1 ;;
  *"rulesets -q"*) echo "$REGLES_EXISTANTES" ;;
  *"--input -"*) cat >/dev/null ;;
esac
""",
    "keytool": """
while [ $# -gt 0 ]; do
  if [ "$1" = -keystore ] && [ ! -f "$2" ]; then echo nouvelle >"$2"; fi
  shift
done
""",
    "adb": """
case "$*" in
  devices) printf 'List of devices attached\\n%b' "$APPAREILS" ;;
  *"install -r"*)
    if [ -n "$AUTRE_SIGNATURE" ]; then echo INSTALL_FAILED_UPDATE_INCOMPATIBLE; exit 1; fi ;;
esac
""",
}


class ConfigurerTest(unittest.TestCase):
    def setUp(self):
        temporaire = tempfile.TemporaryDirectory()
        self.addCleanup(temporaire.cleanup)
        self.dossier = Path(temporaire.name)
        for fichier in ("configurer.sh", "Dockerfile"):
            shutil.copy(RACINE / fichier, self.dossier / fichier)
        (self.dossier / "bin").mkdir()
        self.journal = self.dossier / "journal"
        for nom, corps in STUBS.items():
            stub = self.dossier / "bin" / nom
            stub.write_text(f'#!/bin/sh\necho "{nom} $*" >>"$JOURNAL"\n{corps}')
            stub.chmod(0o755)
        self.cle = self.dossier / "cle.jks"

    def lancer(self, *arguments, saisie="", **variables):
        environnement = {
            "PATH": f"{self.dossier / 'bin'}:{os.environ['PATH']}",
            "HOME": str(self.dossier),
            "JOURNAL": str(self.journal),
            "CAMELEHOME_KEYSTORE": str(self.cle),
            "SECRETS_EXISTANTS": "",
            "REGLES_EXISTANTES": "",
            "APPAREILS": "serie1\\tdevice\\n",
            "AUTRE_SIGNATURE": "",
            "LANG": "C.UTF-8",
            **variables,
        }
        return subprocess.run(
            ["bash", str(self.dossier / "configurer.sh"), *arguments],
            input=saisie,
            env=environnement,
            capture_output=True,
            text=True,
            timeout=30,
        )

    def appels(self):
        return self.journal.read_text() if self.journal.exists() else ""

    def preparer_apk(self):
        (self.dossier / "out").mkdir()
        (self.dossier / "out" / "camelehome-debug.apk").write_text("apk")

    def test_signature_cree_la_cle_et_les_secrets_sans_exposer_le_mot_de_passe(self):
        resultat = self.lancer("signature", saisie=f"{MOT_DE_PASSE}\n{MOT_DE_PASSE}\n")

        self.assertEqual(0, resultat.returncode, resultat.stderr)
        self.assertIn("-genkeypair", self.appels())
        for secret in ("KEYSTORE_BASE64", "KEYSTORE_PASSWORD", "KEY_ALIAS", "KEY_PASSWORD"):
            self.assertIn(f"secret set {secret} --env release -R moi/depot", self.appels())
        self.assertIn("deployment-branch-policies -f name=main", self.appels())
        self.assertNotIn(MOT_DE_PASSE, self.appels())

    def test_signature_ne_touche_pas_une_cle_existante(self):
        self.cle.write_text("ancienne")

        resultat = self.lancer("signature", saisie=f"{MOT_DE_PASSE}\n")

        self.assertEqual(0, resultat.returncode, resultat.stderr)
        self.assertNotIn("-genkeypair", self.appels())
        self.assertEqual("ancienne", self.cle.read_text())

    def test_signature_ne_remplace_pas_des_secrets_sans_accord(self):
        self.cle.write_text("ancienne")

        resultat = self.lancer(
            "signature", saisie=f"{MOT_DE_PASSE}\nnon\n", SECRETS_EXISTANTS="KEYSTORE_BASE64"
        )

        self.assertNotEqual(0, resultat.returncode)
        self.assertNotIn("secret set", self.appels())

    def test_saisies_differentes_refusees(self):
        resultat = self.lancer("signature", saisie="premier-essai\nautre-essai\n")

        self.assertNotEqual(0, resultat.returncode)
        self.assertFalse(self.cle.exists())

    def test_protection_creee_une_seule_fois(self):
        self.assertEqual(0, self.lancer("protection").returncode)
        self.assertIn("-X POST repos/moi/depot/rulesets", self.appels())

        self.journal.unlink()
        self.lancer("protection", REGLES_EXISTANTES="main-anti-casse")
        self.assertNotIn("-X POST", self.appels())

    def test_installer_ne_desinstalle_pas_sans_accord(self):
        self.preparer_apk()

        resultat = self.lancer("installer", saisie="oui\nnon\n", AUTRE_SIGNATURE="1")

        self.assertNotEqual(0, resultat.returncode)
        self.assertNotIn("uninstall", self.appels())

    def test_installer_desinstalle_apres_accord(self):
        self.preparer_apk()

        resultat = self.lancer("installer", saisie="oui\noui\n", AUTRE_SIGNATURE="1")

        self.assertEqual(0, resultat.returncode, resultat.stderr)
        self.assertIn("-s serie1 uninstall fr.camelehome", self.appels())

    def test_installer_fait_choisir_parmi_plusieurs_appareils(self):
        self.preparer_apk()

        resultat = self.lancer(
            "installer", saisie="2\noui\n", APPAREILS="serie1\\tdevice\\nserie2\\tdevice\\n"
        )

        self.assertEqual(0, resultat.returncode, resultat.stderr)
        self.assertIn("-s serie2 install -r", self.appels())

    def test_installer_explique_quand_aucun_appareil(self):
        resultat = self.lancer("installer", APPAREILS="serie1\\tunauthorized\\n")

        self.assertNotEqual(0, resultat.returncode)
        self.assertIn("Débogage USB", resultat.stderr)

    def test_menu_revient_apres_un_echec(self):
        resultat = self.lancer(saisie="5\nq\n", APPAREILS="")

        self.assertEqual(0, resultat.returncode, resultat.stderr)
        self.assertIn("L'opération n'a pas abouti.", resultat.stderr)

    def test_apk_de_ci_vient_seulement_d_un_push_sur_main(self):
        resultat = self.lancer("apk", "ci")

        self.assertEqual(0, resultat.returncode, resultat.stderr)
        self.assertIn("run list -R moi/depot -w ci.yml -b main --event push --status success", self.appels())
        self.assertTrue((self.dossier / "out" / "camelehome-debug.apk").exists())

    def test_paquets_du_sdk_identiques_au_dockerfile(self):
        script = (RACINE / "configurer.sh").read_text()
        dockerfile = (RACINE / "Dockerfile").read_text()
        for paquet in re.findall(r"'((?:platforms|build-tools);[^']+)'", dockerfile):
            self.assertIn(f"'{paquet}'", script)


if __name__ == "__main__":
    unittest.main()
