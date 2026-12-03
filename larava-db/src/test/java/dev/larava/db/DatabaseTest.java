package dev.larava.db;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class DatabaseTest {

    @Test
    void runsMigrationsQueryBuilderPaginationAndTransactionsOnSqlite() {
        try (Database db = Database.sqliteMemory()) {
            Migrator migrator = new Migrator(db).register(new Migration() {
                @Override
                public String name() {
                    return "2026_12_03_000001_create_posts_table";
                }

                @Override
                public void up(Schema schema) {
                    schema.create("posts", table -> {
                        table.id();
                        table.string("title");
                        table.text("body");
                        table.bool("published").defaultValue(false);
                        table.timestamps();
                    });
                }

                @Override
                public void down(Schema schema) {
                    schema.dropIfExists("posts");
                }
            });

            List<String> ran = migrator.migrate();
            assertEquals(1, ran.size());
            assertTrue(migrator.status().get("2026_12_03_000001_create_posts_table"));

            long id1 = db.table("posts").insertGetId(Map.of("title", "Hello Larava", "body", "Java 21 FTW", "published", 1));
            long id2 = db.table("posts").insertGetId(Map.of("title", "Draft Post", "body", "WIP", "published", 0));
            assertTrue(id1 > 0 && id2 > id1);

            assertEquals(2, db.table("posts").count());
            assertEquals(1, db.table("posts").where("published", 1).count());
            assertEquals("Hello Larava", db.table("posts").find(id1).orElseThrow().getString("title"));

            Page<Row> page = db.table("posts").orderBy("id", "asc").paginate(1, 1);
            assertEquals(2, page.total());
            assertEquals(2, page.lastPage());
            assertEquals(1, page.data().size());

            // Transaction rollback test
            assertThrows(IllegalStateException.class, () -> db.transaction(tx -> {
                tx.table("posts").insert(Map.of("title", "Rolled back", "body", "nope", "published", 0));
                throw new IllegalStateException("force rollback");
            }));
            assertEquals(2, db.table("posts").count());

            // Rollback migration
            List<String> rolledBack = migrator.rollback();
            assertEquals(1, rolledBack.size());
            assertFalse(migrator.status().get("2026_12_03_000001_create_posts_table"));
        }
    }

    @Test
    void worksIdenticallyOnH2InMemoryDatabase() {
        try (Database db = Database.h2Memory("larava_test")) {
            db.schema().create("tags", table -> {
                table.id();
                table.string("name").unique();
            });
            long id = db.table("tags").insertGetId(Map.of("name", "java21"));
            assertTrue(id > 0);
            assertEquals("java21", db.table("tags").whereIn("name", List.of("java21", "rust")).first().orElseThrow().getString("name"));
        }
    }
}
