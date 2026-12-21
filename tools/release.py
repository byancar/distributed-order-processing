"""Check the release tag against Maven and extract its changelog entry."""

import argparse
import re
from pathlib import Path
from xml.etree import ElementTree

ROOT = Path(__file__).resolve().parents[1]
NS = {"m": "http://maven.apache.org/POM/4.0.0"}


def validate(tag: str) -> str:
    if not re.fullmatch(r"v(0|[1-9]\d*)\.(0|[1-9]\d*)\.(0|[1-9]\d*)", tag):
        raise ValueError("Expected a stable semantic version tag such as v0.1.0")
    version = tag[1:]
    pom = ElementTree.parse(ROOT / "pom.xml")
    if pom.findtext("m:version", namespaces=NS) != version:
        raise ValueError("The tag must match the root Maven version")
    for module in pom.findall("m:modules/m:module", NS):
        module_pom = ElementTree.parse(ROOT / module.text / "pom.xml")
        if module_pom.findtext("m:parent/m:version", namespaces=NS) != version:
            raise ValueError(f"Maven version mismatch in {module.text}")

    changelog = (ROOT / "CHANGELOG.md").read_text(encoding="utf-8")
    entry = re.search(
        rf"^## {re.escape(version)}\s*\n(.*?)(?=^## |\Z)",
        changelog,
        re.MULTILINE | re.DOTALL,
    )
    if entry is None or not entry.group(1).strip():
        raise ValueError(f"Missing release notes for {version}")
    return entry.group(1).strip()


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("tag")
    parser.add_argument("--notes", type=Path)
    args = parser.parse_args()

    try:
        notes = validate(args.tag)
    except ValueError as exc:
        parser.exit(1, f"{exc}\n")
    if args.notes:
        args.notes.parent.mkdir(parents=True, exist_ok=True)
        args.notes.write_text(notes + "\n", encoding="utf-8")
    print(f"Validated release {args.tag}")
