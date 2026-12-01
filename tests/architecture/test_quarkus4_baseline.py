"""Static compatibility checks for the Quarkus 4 platform baseline."""
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
NS = {"m": "http://maven.apache.org/POM/4.0.0"}


def pom(path):
    return ET.parse(ROOT / path).getroot()


def text(node, path):
    value = node.find(path, NS)
    return value.text.strip() if value is not None and value.text else None


class Quarkus4BaselineTest(unittest.TestCase):
    def test_shared_parent_and_core_use_same_quarkus_4_bom(self):
        expected = "4.0.1"
        for path in ("core/parent/pom.xml", "core/pom.xml"):
            with self.subTest(path=path):
                root = pom(path)
                self.assertEqual(text(root, "m:properties/m:quarkus.platform.version"), expected)
                self.assertEqual(text(root, "m:properties/m:quarkus.platform.group-id"), "io.quarkus.platform")
                self.assertEqual(text(root, "m:properties/m:quarkus.platform.artifact-id"), "quarkus-bom")

    def test_shared_java_baseline_meets_quarkus_4_requirement(self):
        for path in ("core/parent/pom.xml", "core/pom.xml"):
            with self.subTest(path=path):
                root = pom(path)
                self.assertGreaterEqual(int(text(root, "m:properties/m:maven.compiler.release")), 21)

    def test_quarkus_json_customizer_uses_immutable_jackson3_builder(self):
        path = ROOT / "core/aggregate/aggregate-persistence/src/main/java/tech/kayys/numou/aggregate/persistence/MoneySafeJsonCustomizer.java"
        source = path.read_text(encoding="utf-8")
        self.assertIn("JsonMapperBuilderCustomizer", source)
        self.assertIn("JsonMapper.Builder", source)
        self.assertNotIn("ObjectMapperCustomizer", source)

    def test_shared_json_policy_uses_jackson3_builder_and_features(self):
        path = ROOT / "core/reliability/reliability-adapter/src/main/java/tech/kayys/numou/reliability/adapter/json/JsonMapperConfig.java"
        source = path.read_text(encoding="utf-8")
        self.assertIn("tools.jackson.databind", source)
        self.assertIn("JsonMapper.Builder", source)
        self.assertIn("STRIP_TRAILING_BIGDECIMAL_ZEROES", source)
        self.assertIn("WRITE_BIGDECIMAL_AS_PLAIN", source)
        self.assertIn("FAIL_ON_UNKNOWN_PROPERTIES", source)

    def test_no_legacy_jackson2_core_or_databind_imports_remain(self):
        legacy = ("com.fasterxml.jackson.core.", "com.fasterxml.jackson.databind.")
        for path in (ROOT / "core").rglob("*.java"):
            source = path.read_text(encoding="utf-8")
            with self.subTest(path=path.relative_to(ROOT)):
                self.assertFalse(any(package in source for package in legacy),
                                 "Jackson 2 core/databind import remains")

    def test_no_jackson2_databind_dependencies_remain_in_core_poms(self):
        for path in (ROOT / "core").rglob("pom.xml"):
            source = path.read_text(encoding="utf-8")
            with self.subTest(path=path.relative_to(ROOT)):
                self.assertNotIn("<groupId>com.fasterxml.jackson.core</groupId>\n            <artifactId>jackson-databind</artifactId>", source)


if __name__ == "__main__":
    unittest.main()
