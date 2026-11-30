#!/usr/bin/env python3
"""Audit declared Maven POM topology without requiring Maven or network access.

Run from the repository root:
  python3 scripts/architecture/audit_maven_reactors.py
  python3 scripts/architecture/audit_maven_reactors.py --output docs/architecture/CORE-MAVEN-DEPENDENCY-GRAPH.md

This is a declared-POM audit, not an effective-POM resolver. Property expressions
are intentionally preserved.
"""
from __future__ import annotations

import argparse
import xml.etree.ElementTree as ET
from pathlib import Path
from typing import Optional

NS = {"m": "http://maven.apache.org/POM/4.0.0"}
ROOT = Path(__file__).resolve().parents[2]


def value(node: Optional[ET.Element], path: str) -> Optional[str]:
    if node is None:
        return None
    found = node.find(path, NS)
    return found.text.strip() if found is not None and found.text else None


def parse_pom(path: Path) -> dict:
    try:
        root = ET.parse(path).getroot()
    except (ET.ParseError, OSError) as exc:
        return {"path": path.relative_to(ROOT).as_posix(), "error": str(exc)}

    parent = root.find("m:parent", NS)
    relative_path_node = parent.find("m:relativePath", NS) if parent is not None else None
    if parent is None:
        parent_rel = None
    elif relative_path_node is None:
        parent_rel = "../pom.xml"
    else:
        parent_rel = (relative_path_node.text or "").strip() or None
    modules = [x.text.strip() for x in root.findall("m:modules/m:module", NS) if x.text]
    deps = []
    for dep in root.findall("m:dependencies/m:dependency", NS):
        deps.append((
            value(dep, "m:groupId") or "",
            value(dep, "m:artifactId") or "",
            value(dep, "m:version") or "",
            value(dep, "m:scope") or "compile",
            "declared",
        ))
    for dep in root.findall("m:dependencyManagement/m:dependencies/m:dependency", NS):
        deps.append((
            value(dep, "m:groupId") or "",
            value(dep, "m:artifactId") or "",
            value(dep, "m:version") or "",
            value(dep, "m:scope") or "compile",
            "managed",
        ))

    return {
        "path": path.relative_to(ROOT).as_posix(),
        "group": value(root, "m:groupId") or (value(parent, "m:groupId") if parent is not None else "") or "",
        "artifact": value(root, "m:artifactId") or "",
        "version": value(root, "m:version") or (value(parent, "m:version") if parent is not None else "") or "",
        "packaging": value(root, "m:packaging") or "jar",
        "parent": {
            "group": value(parent, "m:groupId") or "",
            "artifact": value(parent, "m:artifactId") or "",
            "version": value(parent, "m:version") or "",
            "relative_path": parent_rel,
        } if parent is not None else None,
        "modules": modules,
        "dependencies": sorted(set(deps)),
    }


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=Path, help="write Markdown report instead of stdout")
    args = parser.parse_args()

    poms = sorted(ROOT.rglob("pom.xml"))
    records = [parse_pom(p) for p in poms]
    referenced = set()
    module_edges = []
    anomalies = []
    records_by_path = {r["path"]: r for r in records}

    for record in records:
        if "error" in record:
            anomalies.append("- Could not parse " + record["path"] + ": " + record["error"])
            continue
        base = (ROOT / record["path"]).parent
        for module in record["modules"]:
            target = (base / module).resolve()
            try:
                rel = target.relative_to(ROOT).as_posix()
            except ValueError:
                anomalies.append("- " + record["path"] + " module " + module + " resolves outside the repository.")
                continue
            referenced.add(rel)
            module_pom = rel + "/pom.xml"
            if not (target / "pom.xml").is_file():
                anomalies.append("- " + record["path"] + " declares module " + module + ", but " + module_pom + " does not exist.")
            module_edges.append((record["path"], module_pom))

        if record["parent"] and record["parent"]["relative_path"] is not None:
            parent_path = (base / record["parent"]["relative_path"]).resolve()
            try:
                parent_rel = parent_path.relative_to(ROOT).as_posix()
            except ValueError:
                anomalies.append("- " + record["path"] + " parent relativePath resolves outside the repository.")
            else:
                if not parent_path.is_file():
                    anomalies.append("- " + record["path"] + " parent relativePath points to missing " + parent_rel + ".")
                else:
                    local_parent = records_by_path.get(parent_rel)
                    if local_parent and "error" not in local_parent:
                        expected = (record["parent"]["group"], record["parent"]["artifact"], record["parent"]["version"])
                        actual = (local_parent["group"], local_parent["artifact"], local_parent["version"])
                        if all(expected) and expected != actual:
                            anomalies.append(
                                "- " + record["path"] + " parent GAV mismatch: expects " +
                                ":".join(expected) + " but " + parent_rel + " declares " + ":".join(actual) + "."
                            )

    # Dependency-management is a version catalog, not a runtime dependency.
    # Report managed coordinates separately and compare them with local POM GAVs;
    # absence locally is informational because extracted capabilities may be published
    # from independent repositories.
    local_gavs = {
        (r["group"], r["artifact"])
        for r in records
        if "error" not in r and r["group"] and r["artifact"]
    }
    bom_records = [
        r for r in records
        if "error" not in r and (
            r["artifact"].endswith("-bom") or "/bom/" in r["path"]
        )
    ]
    bom_coordinates = {}
    for bom in bom_records:
        coordinate = (bom["group"], bom["artifact"], bom["version"])
        bom_coordinates.setdefault(coordinate, []).append(bom["path"])
    duplicate_boms = {
        coordinate: paths for coordinate, paths in bom_coordinates.items()
        if len(paths) > 1
    }
    for coordinate, paths in sorted(duplicate_boms.items()):
        anomalies.append(
            "- Duplicate BOM GAV " + ":".join(coordinate) + " is declared by " + ", ".join(paths) + "."
        )
    managed_rows = []
    for bom in bom_records:
        for group, artifact, version, scope, kind in bom["dependencies"]:
            if kind == "managed":
                locality = "declared in repository" if (group, artifact) in local_gavs else "not declared in this repository"
                managed_rows.append((bom["path"], group, artifact, version, locality))

    aggregators = [r for r in records if "error" not in r and r["modules"]]
    roots = [r for r in aggregators if r["path"] not in referenced]
    lines = [
        "# Declared Maven Reactor and Dependency Audit", "",
        "- Generated by: scripts/architecture/audit_maven_reactors.py",
        "- Scope: static repository POM scan; no Maven model building, profile activation or dependency resolution",
        "- POM files found: " + str(len(records)),
        "- POMs declaring modules: " + str(len(aggregators)),
        "- Candidate top-level aggregators: " + str(len(roots)), "",
        "## Candidate reactor entry points", "",
    ]
    for r in roots:
        lines.append("- " + r["path"] + " — " + r["group"] + ":" + r["artifact"] + ":" + r["version"])
    lines += ["", "## Declared aggregator module edges", ""]
    for source, target in module_edges:
        lines.append("- " + source + " -> " + target)
    lines += ["", "## POM inventory", "", "| POM | Coordinates | Packaging | Parent |", "|---|---|---|---|"]
    for r in records:
        if "error" in r:
            lines.append("| " + r["path"] + " | parse error | — | — |")
            continue
        parent = r["parent"]
        parent_text = (parent["group"] + ":" + parent["artifact"] + ":" + parent["version"] +
                       " (" + str(parent["relative_path"]) + ")") if parent else "—"
        lines.append("| " + r["path"] + " | " + r["group"] + ":" + r["artifact"] + ":" + r["version"] +
                     " | " + r["packaging"] + " | " + parent_text + " |")
    lines += ["", "## Declared dependencies and managed coordinates", ""]
    for r in records:
        if "error" in r:
            continue
        for group, artifact, version, scope, kind in r["dependencies"]:
            lines.append("- " + r["path"] + ": " + group + ":" + artifact +
                         ":" + version + " [" + scope + "; " + kind + "]")
    lines += ["", "## BOM inventory and managed-coordinate audit", ""]
    lines += [
        "Dependency-management entries align versions for consumers; they do not create runtime dependencies.",
        "A coordinate absent from this repository may be published by an extracted capability repository and is therefore informational, not automatically stale.",
        "",
        "| BOM POM | Managed coordinate | Version | Local POM evidence |",
        "|---|---|---|---|",
    ]
    for bom_path, group, artifact, version, locality in managed_rows:
        lines.append("| " + bom_path + " | " + group + ":" + artifact + " | " + version + " | " + locality + " |")
    lines += ["", "### Duplicate BOM coordinates", ""]
    for coordinate, paths in sorted(duplicate_boms.items()):
        lines.append("- " + ":".join(coordinate) + " is declared by " + ", ".join(paths) + ".")
    if not duplicate_boms:
        lines.append("- None detected.")

    lines += ["", "## Topology anomalies", ""]
    lines += anomalies or ["- None detected by the static path checks."]
    lines += [
        "", "## Interpretation and verification limits", "",
        "This report records declared POM structure only. It does not claim that Maven can build any candidate reactor. It does not resolve inherited dependency management, profiles, property interpolation, dependency mediation, repository publication, or source-level imports.",
        "", "Next verification in a full checkout:", "",
        "1. Run mvn -f core/pom.xml -N validate and mvn -f common/pom.xml -N validate to confirm the observed topology.",
        "2. Run help:effective-pom for each valid reactor and preserve the output as CI artifacts.",
        "3. Build a resolved dependency graph from effective POMs, distinguishing compile/runtime/test and dependency-management-only edges.",
        "4. Verify every cross-repository artifact is published and resolvable from a clean local Maven repository.", "",
    ]
    report = "\n".join(lines)
    if args.output:
        destination = args.output if args.output.is_absolute() else ROOT / args.output
        destination.parent.mkdir(parents=True, exist_ok=True)
        destination.write_text(report, encoding="utf-8")
    else:
        print(report)
    return 1 if anomalies else 0


if __name__ == "__main__":
    raise SystemExit(main())
