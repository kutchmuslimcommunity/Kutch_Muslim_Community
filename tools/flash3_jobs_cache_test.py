"""Execute current DirectoryPageDao SQL against synthetic host SQLite data.

This validates query behavior, not Android Room migrations or device performance.
No Firebase connection, production records, or filesystem database is used.
"""

import json
from pathlib import Path
import re
import sqlite3
import unittest


ROOT = Path(__file__).resolve().parents[1]
DATABASE = ROOT / "core/database"
DAO = DATABASE / "src/main/java/com/kutchmuslim/enterprise/core/database/DirectoryPageDao.kt"
SCHEMA = DATABASE / "schemas/com.kutchmuslim.enterprise.core.database.KmcDatabase/4.json"


def dao_queries():
    """Read the exact @Query text associated with each DAO function."""
    source = DAO.read_text(encoding="utf-8")
    pattern = r'@Query\(("""[\s\S]*?"""|"(?:\\.|[^"\\])*")\)\s*suspend\s+fun\s+(\w+)'
    queries = {}
    for literal, method in re.findall(pattern, source):
        queries[method] = literal[3:-3] if literal.startswith('"""') else json.loads(literal)
    for required in ("trimToBudget", "deleteObserved", "clear", "purgeBefore"):
        if required not in queries:
            raise AssertionError(f"Cannot find actual DAO SQL for {required}")
    return queries


class JobsDirectoryCacheSqlTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.queries = dao_queries()
        cls.schema = json.loads(SCHEMA.read_text(encoding="utf-8"))["database"]

    def setUp(self):
        self.db = sqlite3.connect(":memory:")
        self.db.execute("PRAGMA foreign_keys=ON")
        for entity in self.schema["entities"]:
            name = entity["tableName"]
            self.db.execute(entity["createSql"].replace("${TABLE_NAME}", name))
            for index in entity["indices"]:
                self.db.execute(index["createSql"].replace("${TABLE_NAME}", name))
        self.db.execute(
            "INSERT INTO cached_public_updates VALUES (?,?,?,?,?)",
            ("synthetic-news", "Synthetic title", "Synthetic summary", 10, 20),
        )

    def tearDown(self):
        self.db.close()

    def seed(self, key, timestamp):
        self.db.execute(
            "INSERT INTO cached_directory_pages(cacheKey,recordsJson,nextCursor,refreshedAtMillis) VALUES (?,?,?,?)",
            (key, '{"records":[]}', None, timestamp),
        )

    def keys(self):
        return [row[0] for row in self.db.execute(
            "SELECT cacheKey FROM cached_directory_pages ORDER BY cacheKey"
        )]

    def execute_dao(self, method, **parameters):
        return self.db.execute(self.queries[method], parameters)

    def assert_news_untouched(self):
        self.assertEqual(
            self.db.execute("SELECT * FROM cached_public_updates").fetchall(),
            [("synthetic-news", "Synthetic title", "Synthetic summary", 10, 20)],
        )

    def test_130_pages_keep_newest_128_and_trimming_is_idempotent(self):
        for number in reversed(range(130)):
            self.seed(f"page{number:03d}", number + 1)
        self.execute_dao("trimToBudget")
        expected = [f"page{number:03d}" for number in range(2, 130)]
        self.assertEqual(self.keys(), expected)
        self.execute_dao("trimToBudget")
        self.assertEqual(self.keys(), expected)
        self.assert_news_untouched()

    def test_equal_timestamps_use_stable_key_order_for_eviction(self):
        for number in reversed(range(130)):
            self.seed(f"page{number:03d}", 100)
        self.execute_dao("trimToBudget")
        self.assertEqual(self.keys(), [f"page{number:03d}" for number in range(128)])

    def test_stale_expiry_observation_cannot_delete_a_refreshed_page(self):
        self.seed("page", 100)
        self.db.execute(
            "UPDATE cached_directory_pages SET refreshedAtMillis=:fresh WHERE cacheKey=:key",
            {"fresh": 200, "key": "page"},
        )
        removed = self.execute_dao("deleteObserved", key="page", observedAt=100).rowcount
        self.assertEqual(removed, 0)
        self.assertEqual(self.db.execute(
            "SELECT refreshedAtMillis FROM cached_directory_pages WHERE cacheKey='page'"
        ).fetchone(), (200,))

    def test_matching_expired_observation_deletes_only_that_page(self):
        self.seed("expired", 100)
        self.seed("current", 200)
        removed = self.execute_dao("deleteObserved", key="expired", observedAt=100).rowcount
        self.assertEqual(removed, 1)
        self.assertEqual(self.keys(), ["current"])
        self.assert_news_untouched()

    def test_age_purge_has_exact_boundary_and_preserves_unrelated_data(self):
        self.seed("expired", 99)
        self.seed("boundary", 100)
        self.seed("current", 101)
        self.execute_dao("purgeBefore", before=100)
        self.assertEqual(self.keys(), ["boundary", "current"])
        self.assert_news_untouched()

    def test_clear_removes_directory_pages_without_touching_news(self):
        self.seed("page-a", 100)
        self.seed("page-b", 200)
        self.execute_dao("clear")
        self.assertEqual(self.keys(), [])
        self.assert_news_untouched()


if __name__ == "__main__":
    unittest.main(verbosity=2)
