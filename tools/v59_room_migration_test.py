"""Execute the existing migration SQL against exported Room v1-v4 schemas in host SQLite.
No Android Room runtime, Firebase, or real member data is involved.
"""
import json
from pathlib import Path
import re
import sqlite3
import unittest

ROOT = Path(__file__).resolve().parents[1]
CORE = ROOT / 'core/database'
SCHEMAS = CORE / 'schemas/com.kutchmuslim.enterprise.core.database.KmcDatabase'
SOURCE = (CORE / 'src/main/java/com/kutchmuslim/enterprise/core/database/KmcDatabase.kt').read_text(encoding='utf-8')
DDL = re.findall(r'db\.execSQL\("""(.*?)"""\.trimIndent\(\)\)', SOURCE, re.S)


def new_db(version):
    db = sqlite3.connect(':memory:')
    db.execute('PRAGMA foreign_keys=ON')
    for entity in json.loads((SCHEMAS / f'{version}.json').read_text())['database']['entities']:
        table = entity['tableName']
        db.execute(entity['createSql'].replace('${TABLE_NAME}', table))
        for index in entity['indices']:
            db.execute(index['createSql'].replace('${TABLE_NAME}', table))
    return db


def table_names(db):
    return [r[0] for r in db.execute("SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' ORDER BY name")]


def schema(db):
    result = {}
    for t in table_names(db):
        cols = db.execute(f'PRAGMA table_info({t})').fetchall()
        fks = sorted(db.execute(f'PRAGMA foreign_key_list({t})').fetchall())
        indexes = {}
        for _, name, unique, origin, partial in db.execute(f'PRAGMA index_list({t})'):
            indexes[name] = (unique, origin, partial, db.execute(f'PRAGMA index_info({name})').fetchall())
        result[t] = (cols, fks, indexes)
    return result


def seed(db):
    tables = table_names(db)
    db.execute("INSERT INTO cached_public_updates VALUES ('news','title','summary',1,1)")
    if 'cached_directory_pages' in tables:
        db.execute("INSERT INTO cached_directory_pages VALUES ('legacy','[]','next',10)")
    if 'flash_directory_pages' in tables:
        for key, account in [('a', 'account_A'), ('b', 'account_B')]:
            db.execute('INSERT INTO flash_directory_pages VALUES (?,?,?,?)', (key, account, 'cursor', 20))
            db.execute('INSERT INTO flash_directory_rows VALUES (?,?,?,?)', (key, 0, 'record', '{}'))
    return {t: db.execute(f'SELECT * FROM {t} ORDER BY 1').fetchall() for t in tables}


def migrate(db, version):
    if version == 1:
        for sql in DDL[:2]:
            db.execute(sql)
    if version in (1, 2, 3):
        for sql in DDL[2:]:
            db.execute(sql)


class CurrentRoomMigration(unittest.TestCase):
    def setUp(self):
        self.assertEqual(len(DDL), 7, 'Migration source changed; review the test extraction.')
        self.assertIn('.addMigrations(MIGRATION_1_2, MIGRATION_2_4, MIGRATION_3_4)', SOURCE)
        self.assertIn('version = 4', SOURCE)

    def verify_route(self, version):
        with new_db(version) as old, new_db(4) as expected:
            before = seed(old)
            migrate(old, version)
            self.assertEqual(schema(old), schema(expected))
            for table, rows in before.items():
                self.assertEqual(old.execute(f'SELECT * FROM {table} ORDER BY 1').fetchall(), rows)
            self.assertEqual(old.execute('PRAGMA foreign_key_check').fetchall(), [])

    def test_v1_to_v4(self):
        self.verify_route(1)

    def test_v2_to_v4(self):
        self.verify_route(2)

    def test_v3_to_v4(self):
        self.verify_route(3)

    def test_existing_v3_rows_survive_idempotent_ddl(self):
        with new_db(3) as old:
            before = seed(old)
            migrate(old, 3)
            migrate(old, 3)
            for table, rows in before.items():
                self.assertEqual(old.execute(f'SELECT * FROM {table} ORDER BY 1').fetchall(), rows)

    def test_foreign_key_rejects_orphan_and_cascades_scoped_delete(self):
        with new_db(3) as old:
            seed(old)
            migrate(old, 3)
            with self.assertRaises(sqlite3.IntegrityError):
                old.execute("INSERT INTO flash_directory_rows VALUES ('orphan',0,'record','{}')")
            old.execute("DELETE FROM flash_directory_pages WHERE accountKey='account_A'")
            self.assertEqual(old.execute('SELECT cacheKey FROM flash_directory_rows').fetchall(), [('b',)])


if __name__ == '__main__':
    unittest.main(verbosity=2)
