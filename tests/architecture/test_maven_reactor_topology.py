"""Tests for the supported Maven reactor topology validator."""
import importlib.util
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SPEC = importlib.util.spec_from_file_location("verify_maven_reactors", ROOT / "tools" / "verify-maven-reactors.py")
MODULE = importlib.util.module_from_spec(SPEC)
assert SPEC.loader is not None
SPEC.loader.exec_module(MODULE)

class MavenReactorTopologyTest(unittest.TestCase):
    def test_supported_reactor_roots_exist(self):
        for relative in MODULE.REACTOR_ROOTS:
            with self.subTest(reactor=relative):
                self.assertTrue((ROOT / relative).is_file())

    def test_reactor_graph_has_no_missing_modules_or_local_parents(self):
        MODULE.errors.clear()
        MODULE.visited.clear()
        for relative in MODULE.REACTOR_ROOTS:
            MODULE.visit(ROOT / relative)
        self.assertEqual(MODULE.errors, [])
        self.assertIn((ROOT / "core/tenancy/pom.xml").resolve(), MODULE.visited)

    def test_reactor_roots_are_explicit_and_do_not_assume_root_pom(self):
        self.assertEqual(MODULE.REACTOR_ROOTS, (
            "core/pom.xml", "common/pom.xml",
            "common/quantity/pom.xml", "common/scheduling/pom.xml",
        ))
        self.assertFalse((ROOT / "pom.xml").exists())

if __name__ == "__main__":
    unittest.main()
