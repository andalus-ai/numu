#!/usr/bin/env python3
"""Validate the repository's supported Maven reactor trees and local parents."""
from __future__ import annotations
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
NS = {"m": "http://maven.apache.org/POM/4.0.0"}
REACTOR_ROOTS = ("core/pom.xml", "core/application-platform/pom.xml", "common/pom.xml", "common/quantity/pom.xml", "common/scheduling/pom.xml")
errors: list[str] = []
visited: set[Path] = set()

def parse_pom(path: Path):
    try:
        return ET.parse(path).getroot()
    except (ET.ParseError, OSError) as exc:
        errors.append(f"{path.relative_to(ROOT)}: cannot parse POM: {exc}")
        return None

def check_parent(pom: Path, model) -> None:
    parent = model.find("m:parent", NS)
    if parent is None:
        return
    relative = parent.find("m:relativePath", NS)
    if relative is None:
        relative_path = "../pom.xml"
    elif relative.text is None or not relative.text.strip():
        return
    else:
        relative_path = relative.text.strip()
    resolved = (pom.parent / relative_path).resolve()
    if not resolved.is_relative_to(ROOT):
        errors.append(f"{pom.relative_to(ROOT)}: parent relativePath escapes repository: {relative_path}")
    elif not resolved.is_file():
        errors.append(f"{pom.relative_to(ROOT)}: parent POM does not exist: {resolved.relative_to(ROOT)}")

def visit(pom: Path) -> None:
    pom = pom.resolve()
    if pom in visited:
        return
    visited.add(pom)
    model = parse_pom(pom)
    if model is None:
        return
    check_parent(pom, model)
    for module in model.findall("m:modules/m:module", NS):
        if not module.text or not module.text.strip():
            errors.append(f"{pom.relative_to(ROOT)}: empty module declaration")
            continue
        declared = module.text.strip()
        target = (pom.parent / declared).resolve()
        module_pom = target if target.is_file() else target / "pom.xml"
        if not module_pom.is_file():
            rendered = module_pom.relative_to(ROOT) if module_pom.is_relative_to(ROOT) else module_pom
            errors.append(f"{pom.relative_to(ROOT)}: module '{declared}' has no POM at {rendered}")
            continue
        if not module_pom.resolve().is_relative_to(ROOT):
            errors.append(f"{pom.relative_to(ROOT)}: module '{declared}' escapes repository")
            continue
        visit(module_pom)

def main() -> int:
    for reactor in REACTOR_ROOTS:
        path = ROOT / reactor
        if not path.is_file():
            errors.append(f"Missing supported reactor root: {reactor}")
        else:
            visit(path)
    if errors:
        print("Maven reactor topology validation failed:", file=sys.stderr)
        for error in errors:
            print(f" - {error}", file=sys.stderr)
        return 1
    print(f"Maven reactor topology validation passed: {len(REACTOR_ROOTS)} supported roots, {len(visited)} reachable POMs.")
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
