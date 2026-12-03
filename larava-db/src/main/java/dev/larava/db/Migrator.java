package dev.larava.db;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Tracks and executes {@link Migration} batches in a {@code larava_migrations} table.
 */
public final class Migrator {

    private static final String TABLE = "larava_migrations";
    private final Database db;
    private final List<Migration> migrations = new ArrayList<>();

    public Migrator(Database db) {
        this.db = db;
    }

    public Migrator register(Migration migration) {
        migrations.add(migration);
        return this;
    }

    public Migrator registerAll(List<Migration> list) {
        migrations.addAll(list);
        return this;
    }

    public List<String> migrate() {
        ensureTable();
        Set<String> applied = appliedNames();
        int nextBatch = lastBatch() + 1;
        List<String> ran = new ArrayList<>();

        for (Migration m : migrations) {
            if (!applied.contains(m.name())) {
                m.up(db.schema());
                Map<String, Object> record = new LinkedHashMap<>();
                record.put("migration", m.name());
                record.put("batch", nextBatch);
                record.put("applied_at", Instant.now().toString());
                db.table(TABLE).insert(record);
                ran.add(m.name());
            }
        }
        return ran;
    }

    public List<String> rollback() {
        ensureTable();
        int batch = lastBatch();
        if (batch == 0) {
            return List.of();
        }
        List<Row> rows = db.table(TABLE).where("batch", batch).orderBy("id", "desc").get();
        List<String> rolledBack = new ArrayList<>();
        for (Row row : rows) {
            String name = row.getString("migration");
            migrations.stream()
                    .filter(m -> m.name().equals(name))
                    .findFirst()
                    .ifPresent(m -> {
                        m.down(db.schema());
                        db.table(TABLE).where("migration", name).delete();
                        rolledBack.add(name);
                    });
        }
        return rolledBack;
    }

    public Map<String, Boolean> status() {
        ensureTable();
        Set<String> applied = appliedNames();
        Map<String, Boolean> result = new LinkedHashMap<>();
        for (Migration m : migrations) {
            result.put(m.name(), applied.contains(m.name()));
        }
        return result;
    }

    private void ensureTable() {
        db.schema().create(TABLE, table -> {
            table.id();
            table.string("migration").unique();
            table.integer("batch");
            table.timestamp("applied_at");
        });
    }

    private Set<String> appliedNames() {
        return db.table(TABLE).get().stream()
                .map(r -> r.getString("migration"))
                .collect(Collectors.toSet());
    }

    private int lastBatch() {
        List<Row> rows = db.select("SELECT MAX(batch) AS max_batch FROM " + TABLE);
        if (rows.isEmpty() || rows.getFirst().getInt("max_batch") == null) {
            return 0;
        }
        return rows.getFirst().getInt("max_batch");
    }
}
