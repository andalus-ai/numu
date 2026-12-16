"""Architecture checks for the Application Platform PostgreSQL migration catalog."""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[2]
MIGRATIONS = (
    ROOT / "core/application-platform/application-platform-postgres-adapter/src/main/resources/db/migration"
)


class ApplicationPlatformMigrationCatalogTest(unittest.TestCase):
    def test_migration_versions_are_unique_and_contiguous(self):
        migrations = sorted(path.name for path in MIGRATIONS.glob("V*__*.sql"))
        versions = [int(re.match(r"V(\\d+)__", name).group(1)) for name in migrations]
        self.assertTrue(migrations, "Application Platform migration catalog must not be empty")
        self.assertEqual(len(versions), len(set(versions)), f"duplicate Flyway versions: {migrations}")
        self.assertEqual(versions, list(range(1, len(versions) + 1)), f"migration gaps: {migrations}")

    def test_single_v2_contains_both_existing_schema_extensions(self):
        migrations = sorted(path.name for path in MIGRATIONS.glob("V2__*.sql"))
        self.assertEqual(migrations, ["V2__application_platform_extensions.sql"])
        sql = (MIGRATIONS / migrations[0]).read_text(encoding="utf-8")
        self.assertIn("CREATE TABLE application_installation_redrive_audit", sql)
        self.assertIn("CREATE TABLE application_configurations", sql)
        self.assertIn("CREATE TABLE application_configuration_revisions", sql)


if __name__ == "__main__":
    unittest.main()
