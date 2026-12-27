#!/usr/bin/env python3
"""Validate the canonical Numou capability registry and its schema."""

from __future__ import annotations

import json
import sys
from pathlib import Path

from jsonschema import Draft202012Validator, FormatChecker


ROOT = Path(__file__).resolve().parents[1]
CATALOG_PATH = ROOT / "docs/catalog/capabilities.json"
SCHEMA_PATH = ROOT / "docs/catalog/capabilities.schema.json"


def main() -> int:
    try:
        catalog = json.loads(CATALOG_PATH.read_text(encoding="utf-8"))
        schema = json.loads(SCHEMA_PATH.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as exc:
        print(f"Capability catalog input error: {exc}", file=sys.stderr)
        return 2

    Draft202012Validator.check_schema(schema)
    validator = Draft202012Validator(schema, format_checker=FormatChecker())
    errors = sorted(validator.iter_errors(catalog), key=lambda error: list(error.path))
    if errors:
        for error in errors:
            location = ".".join(str(part) for part in error.absolute_path) or "<root>"
            print(f"{location}: {error.message}", file=sys.stderr)
        return 1

    entries = catalog["entries"]
    ids = [entry["id"] for entry in entries]
    repositories = [entry["repository"] for entry in entries]
    if len(ids) != len(set(ids)):
        print("Capability IDs must be globally unique in this registry.", file=sys.stderr)
        return 1
    if len(repositories) != len(set(repositories)):
        print("Each registered capability must have one canonical repository.", file=sys.stderr)
        return 1

    known_ids = set(ids)
    for entry in entries:
        if entry["id"] in entry["dependencies"]:
            print(f"{entry['id']} cannot depend on itself.", file=sys.stderr)
            return 1
        if entry["id"] == "numou-core" and entry["dependencies"]:
            print("Numou Core must not depend on business capabilities.", file=sys.stderr)
            return 1
        for dependency in entry["dependencies"]:
            if dependency in known_ids and dependency == entry["id"]:
                print(f"Invalid self-dependency for {entry['id']}.", file=sys.stderr)
                return 1

    print(
        f"Capability catalog valid: {len(entries)} entries, "
        f"schema {catalog['schemaVersion']}, catalog {catalog['catalogVersion']}."
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
