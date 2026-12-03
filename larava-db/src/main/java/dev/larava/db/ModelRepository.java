package dev.larava.db;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * Typed Eloquent-inspired repository base for mapping database {@link Row}s to Java 21 records or entities.
 */
public abstract class ModelRepository<T> {

    protected final Database db;
    protected final String table;
    private final Function<Row, T> mapper;

    protected ModelRepository(Database db, String table, Function<Row, T> mapper) {
        this.db = db;
        this.table = table;
        this.mapper = mapper;
    }

    public QueryBuilder query() {
        return db.table(table);
    }

    public List<T> all() {
        return query().get().stream().map(mapper).toList();
    }

    public Optional<T> find(long id) {
        return query().find(id).map(mapper);
    }

    public T findOrFail(long id) {
        return find(id).orElseThrow(() -> new IllegalArgumentException(table + " record not found with id: " + id));
    }

    public List<T> where(String column, Object value) {
        return query().where(column, value).get().stream().map(mapper).toList();
    }

    public Optional<T> firstWhere(String column, Object value) {
        return query().where(column, value).first().map(mapper);
    }

    public Page<T> paginate(int page, int perPage) {
        Page<Row> raw = query().latest("id").paginate(page, perPage);
        return new Page<>(raw.data().stream().map(mapper).toList(), raw.total(), raw.perPage(), raw.currentPage(), raw.lastPage());
    }

    public long create(Map<String, Object> attributes) {
        return query().insertGetId(attributes);
    }

    public int updateById(long id, Map<String, Object> attributes) {
        return query().where("id", id).update(attributes);
    }

    public int deleteById(long id) {
        return query().where("id", id).delete();
    }

    public long count() {
        return query().count();
    }
}
