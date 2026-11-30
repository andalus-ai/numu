"""Architecture tests for unique and capability-scoped Maven BOMs."""
import xml.etree.ElementTree as ET
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
NS = {"m": "http://maven.apache.org/POM/4.0.0"}
EXPECTED_BOMS = {
    "core/bom/pom.xml": ("numou-bom", None, {
        "numou-foundation", "numou-foundation-application",
    }),
    "common/bom/pom.xml": ("numou-common-bom", "numou-common", {
        "numou-analytics-domain", "numou-communication-domain",
    }),
    "common/tenancy/bom/pom.xml": ("numou-tenancy-bom", "numou-tenancy", {
        "numou-tenancy-domain", "numou-tenancy-spi",
        "numou-tenancy-application", "numou-tenancy-adapter",
    }),
    "common/quantity/bom/pom.xml": ("numou-quantity-bom", "numou-quantity", {
        "numou-quantity-domain",
    }),
    "common/scheduling/bom/pom.xml": ("numou-scheduling-bom", "numou-scheduling", {
        "numou-scheduling-domain", "numou-scheduling-spi",
        "numou-scheduling-application", "numou-scheduling-adapter",
    }),
}


def parse(path):
    return ET.parse(ROOT / path).getroot()


def child_text(node, path):
    found = node.find(path, NS)
    return found.text.strip() if found is not None and found.text else None


class MavenBomOwnershipTest(unittest.TestCase):
    def test_bom_coordinates_are_unique(self):
        coordinates = {}
        for relative in EXPECTED_BOMS:
            root = parse(relative)
            parent = root.find("m:parent", NS)
            group = child_text(root, "m:groupId") or child_text(parent, "m:groupId")
            artifact = child_text(root, "m:artifactId")
            version = child_text(root, "m:version") or child_text(parent, "m:version")
            coordinate = (group, artifact, version)
            self.assertNotIn(coordinate, coordinates, f"{relative} collides with {coordinates.get(coordinate)}")
            coordinates[coordinate] = relative

    def test_each_bom_manages_only_its_owned_artifacts(self):
        for relative, (expected_artifact, expected_parent, expected_managed) in EXPECTED_BOMS.items():
            with self.subTest(bom=relative):
                root = parse(relative)
                self.assertEqual(child_text(root, "m:artifactId"), expected_artifact)
                parent = root.find("m:parent", NS)
                if expected_parent:
                    self.assertEqual(child_text(parent, "m:artifactId"), expected_parent)
                managed = {
                    child_text(dep, "m:artifactId")
                    for dep in root.findall("m:dependencyManagement/m:dependencies/m:dependency", NS)
                }
                self.assertEqual(managed, expected_managed)

    def test_capability_boms_are_reactor_modules(self):
        aggregators = {
            "common/pom.xml": {"bom"},
            "common/tenancy/pom.xml": {"bom"},
            "common/quantity/pom.xml": {"bom"},
            "common/scheduling/pom.xml": {"bom"},
        }
        for relative, expected in aggregators.items():
            with self.subTest(aggregator=relative):
                root = parse(relative)
                modules = {node.text.strip() for node in root.findall("m:modules/m:module", NS) if node.text}
                self.assertTrue(expected.issubset(modules), f"{relative} missing {expected - modules}")

    def test_quantity_and_scheduling_use_shared_parent(self):
        for relative in ("common/quantity/pom.xml", "common/scheduling/pom.xml"):
            with self.subTest(aggregator=relative):
                root = parse(relative)
                parent = root.find("m:parent", NS)
                self.assertEqual(child_text(parent, "m:artifactId"), "numou-parent")
                self.assertEqual(child_text(parent, "m:relativePath"), "../../core/parent/pom.xml")


if __name__ == "__main__":
    unittest.main()
