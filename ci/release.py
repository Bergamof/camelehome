#!/usr/bin/env python3
"""Calcule la version suivante et découpe les notes dans CHANGELOG.md."""
import argparse
import datetime
import re
import sys

PENDING = "## À venir"


def next_version(last_tag, bump):
    """`last_tag` est vide pour la première version."""
    major, minor, patch = map(int, (last_tag or "v0.0.0").removeprefix("v").split("."))
    if bump == "majeure":
        return f"{major + 1}.0.0"
    if bump == "mineure":
        return f"{major}.{minor + 1}.0"
    if bump == "corrective":
        return f"{major}.{minor}.{patch + 1}"
    raise ValueError(f"type de version inconnu : {bump}")


def cut(changelog, version, date):
    """Retourne les notes de la version et le CHANGELOG mis à jour."""
    match = re.search(rf"^{PENDING}\n(.*?)(?=^## |\Z)", changelog, re.MULTILINE | re.DOTALL)
    notes = match.group(1).strip() if match else ""
    if not notes:
        raise ValueError(f"la section « {PENDING} » est vide : rien à publier")
    released = f"{PENDING}\n\n## {version} ({date})\n\n{notes}\n\n"
    updated = changelog[: match.start()] + released + changelog[match.end() :]
    return notes + "\n", updated.rstrip() + "\n"


def main(argv=None):
    parser = argparse.ArgumentParser()
    parser.add_argument("bump", choices=["corrective", "mineure", "majeure"])
    parser.add_argument("--last-tag", default="")
    parser.add_argument("--notes", default="notes.md")
    args = parser.parse_args(argv)
    version = next_version(args.last_tag, args.bump)
    with open("CHANGELOG.md", encoding="utf-8") as file:
        changelog = file.read()
    try:
        notes, updated = cut(changelog, version, datetime.date.today().isoformat())
    except ValueError as error:
        sys.exit(str(error))
    with open(args.notes, "w", encoding="utf-8") as file:
        file.write(notes)
    with open("CHANGELOG.md", "w", encoding="utf-8") as file:
        file.write(updated)
    print(version)


if __name__ == "__main__":
    main()
