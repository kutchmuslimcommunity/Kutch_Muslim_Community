"""Exercises the exact V2→V3 migration SQL using host SQLite, not Android Room."""
import json, pathlib, re, sqlite3, unittest
ROOT = pathlib.Path(__file__).resolve().parents[1]
DB = ROOT / 'core/database'
SRC = DB / 'src/main/java/com/kutchmuslim/enterprise/core/database/KmcDatabase.kt'
SCHEMA = DB / 'schemas/com.kutchmuslim.enterprise.core.database.KmcDatabase/2.json'
DDL = re.findall(r'db\.execSQL\("([^"\n]+)"\)', SRC.read_text())
class FlashMigration(unittest.TestCase):
    def setUp(self):
        self.db = sqlite3.connect(':memory:')
        self.db.execute('PRAGMA foreign_keys=ON')
        schema = json.loads(SCHEMA.read_text())['database']
        for e in schema['entities']:
            self.db.execute(e['createSql'].replace('${TABLE_NAME}', e['tableName']))
            for i in e['indices']: self.db.execute(i['createSql'].replace('${TABLE_NAME}', e['tableName']))
        self.db.execute("INSERT INTO cached_directory_pages VALUES ('legacy','{}',NULL,1)")
        self.db.execute("INSERT INTO cached_public_updates VALUES ('news','title','summary',1,1)")
        self.assertEqual(len(DDL), 5)
        for sql in DDL: self.db.execute(sql)
    def tearDown(self): self.db.close()
    def seed(self, key, account, stamp=1):
        self.db.execute('INSERT INTO flash_directory_pages VALUES (?,?,?,?)',(key,account,None,stamp))
        self.db.execute('INSERT INTO flash_directory_rows VALUES (?,?,?,?)',(key,0,'id','{}'))
    def test_migration_preserves_existing_tables(self):
        self.assertEqual(self.db.execute('SELECT cacheKey FROM cached_directory_pages').fetchall(), [('legacy',)])
        self.assertEqual(self.db.execute('SELECT id FROM cached_public_updates').fetchall(), [('news',)])
    def test_delete_account_cascades_without_other_account_loss(self):
        self.seed('a','A'); self.seed('b','B')
        self.db.execute('DELETE FROM flash_directory_pages WHERE accountKey=?',('A',))
        self.assertEqual(self.db.execute('SELECT cacheKey FROM flash_directory_rows').fetchall(), [('b',)])
    def test_empty_page_and_position_order(self):
        self.seed('a','A'); self.db.execute("INSERT INTO flash_directory_rows VALUES ('a',2,'third','{}')")
        self.db.execute("INSERT INTO flash_directory_rows VALUES ('a',1,'second','{}')")
        self.assertEqual(self.db.execute("SELECT recordId FROM flash_directory_rows WHERE cacheKey='a' ORDER BY position").fetchall(), [('id',),('second',),('third',)])
        self.db.execute("DELETE FROM flash_directory_rows WHERE cacheKey='a'")
        self.assertEqual(self.db.execute("SELECT count(*) FROM flash_directory_pages WHERE cacheKey='a'").fetchone(), (1,))
    def test_orphan_rejected(self):
        with self.assertRaises(sqlite3.IntegrityError): self.db.execute("INSERT INTO flash_directory_rows VALUES ('missing',0,'id','{}')")
    def test_budget_evicts_oldest_and_cascades(self):
        for n in range(130): self.seed(str(n),'A',n)
        self.db.execute('DELETE FROM flash_directory_pages WHERE cacheKey NOT IN (SELECT cacheKey FROM flash_directory_pages ORDER BY refreshedAtMillis DESC, cacheKey ASC LIMIT 128)')
        self.assertEqual(self.db.execute('SELECT count(*) FROM flash_directory_rows').fetchone(),(128,))
        self.assertEqual(self.db.execute('SELECT min(refreshedAtMillis) FROM flash_directory_pages').fetchone(),(2,))
if __name__ == '__main__': unittest.main(verbosity=2)
