"""Local documentation checks and static build."""
import argparse
from pathlib import Path
import re
import subprocess
import sys
import tempfile

parser = argparse.ArgumentParser()
parser.add_argument("task", choices=["check", "build", "links"])
task = parser.parse_args().task
if task != "build":
    required = ["README.md", "AGENTS.md", "CLAUDE.md", "docs/index.md",
                "tools/update-docs.md", "mkdocs.yml", "compose.yaml"]
    for name in required:
        if not Path(name).is_file():
            sys.exit(f"Missing {name}")
    for page in [Path("README.md"), *Path("docs").rglob("*.md")]:
        for dest in re.findall(r"\]\(([^)]+)\)", page.read_text(encoding="utf8")):
            path = dest.split("#")[0]
            if path and "://" not in path and not (page.parent / path).exists():
                sys.exit(f"{page}: missing {path}")
if task != "links":
    with tempfile.TemporaryDirectory() as tmp:
        target = "site/generated" if task == "build" else tmp
        subprocess.run([sys.executable, "-m", "mkdocs", "build", "--strict",
                        "--site-dir", target], check=True)
