package dev.larava.db;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Fluent Laravel-style SQL Query Builder using parameterized queries exclusively.
 */
public final class QueryBuilder {

    private record WhereClause(String booleanOp, String sql, List<Object> bindings) {}

    private final Database db;
    private final String table;
    private final List<String> columns = new ArrayList<>();
    private final List<String> joins = new ArrayList<>();
    private final List<WhereClause> wheres = new ArrayList<>();
    private final List<String> orders = new ArrayList<>();
    private Integer limit;
    private Integer offset;

    public QueryBuilder(Database db, String table) {
        this.db = db;
        this.table = table;
    }

    public QueryBuilder select(String... cols) {
        columns.addAll(List.of(cols));
        return this;
    }

    public QueryBuilder join(String joinTable, String first, String operator, String second) {
        joins.add("INNER JOIN " + joinTable + " ON " + first + " " + operator + " " + second);
        return this;
    }

    public QueryBuilder leftJoin(String joinTable, String first, String operator, String second) {
        joins.add("LEFT JOIN " + joinTable + " ON " + first + " " + operator + " " + second);
        return this;
    }

    public QueryBuilder where(String column, Object value) {
        return where(column, "=", value);
    }

    public QueryBuilder where(String column, String operator, Object value) {
        wheres.add(new WhereClause("AND", column + " " + operator + " ?", List.of(value)));
        return this;
    }

    public QueryBuilder orWhere(String column, String operator, Object value) {
        wheres.add(new WhereClause("OR", column + " " + operator + " ?", List.of(value)));
        return this;
    }

    public QueryBuilder whereNull(String column) {
        wheres.add(new WhereClause("AND", column + " IS NULL", List.of()));
        return this;
    }

    public QueryBuilder whereNotNull(String column) {
        wheres.add(new WhereClause("AND", column + " IS NOT NULL", List.of()));
        return this;
    }

    public QueryBuilder whereIn(String column, Collection<?> values) {
        if (values == null || values.isEmpty()) {
            wheres.add(new WhereClause("AND", "1 = 0", List.of()));
            return this;
        }
        String placeholders = values.stream().map(v -> "?").collect(Collectors.joining(", "));
        wheres.add(new WhereClause("AND", column + " IN (" + placeholders + ")", new ArrayList<>(values)));
        return this;
    }

    public QueryBuilder orderBy(String column, String direction) {
        String dir = "desc".equalsIgnoreCase(direction) ? "DESC" : "ASC";
        orders.add(column + " " + dir);
        return this;
    }

    public QueryBuilder orderBy(String column) {
        return orderBy(column, "ASC");
    }

    public QueryBuilder latest(String column) {
        return orderBy(column, "DESC");
    }

    public QueryBuilder limit(int limit) {
        this.limit = limit;
        return this;
    }

    public QueryBuilder offset(int offset) {
        this.offset = offset;
        return this;
    }

    public List<Row> get() {
        List<Object> params = new ArrayList<>();
        String sql = buildSelectSql(params);
        return db.select(sql, params.toArray());
    }

    public Optional<Row> first() {
        this.limit = 1;
        List<Row> rows = get();
        return rows.isEmpty() ? Optional.empty() : Optional.of(rows.getFirst());
    }

    public Optional<Row> find(long id) {
        return where("id", id).first();
    }

    public long count() {
        List<Object> params = new ArrayList<>();
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) AS aggregate FROM ").append(table);
        appendJoins(sql);
        appendWheres(sql, params);
        List<Row> rows = db.select(sql.toString(), params.toArray());
        return rows.isEmpty() ? 0L : rows.getFirst().getLong("aggregate");
    }

    public boolean exists() {
        return count() > 0;
    }

    public Page<Row> paginate(int page, int perPage) {
        int safePage = Math.max(1, page);
        int safePerPage = Math.max(1, perPage);
        long total = count();
        this.limit = safePerPage;
        this.offset = (safePage - 1) * safePerPage;
        List<Row> items = get();
        return Page.of(items, total, safePage, safePerPage);
    }

    public int insert(Map<String, Object> values) {
        List<String> keys = new ArrayList<>(values.keySet());
        String colList = String.join(", ", keys);
        String placeholders = keys.stream().map(k -> "?").collect(Collectors.joining(", "));
        Object[] params = keys.stream().map(values::get).toArray();
        String sql = "INSERT INTO " + table + " (" + colList + ") VALUES (" + placeholders + ")";
        return db.execute(sql, params);
    }

    public long insertGetId(Map<String, Object> values) {
        List<String> keys = new ArrayList<>(values.keySet());
        String colList = String.join(", ", keys);
        String placeholders = keys.stream().map(k -> "?").collect(Collectors.joining(", "));
        Object[] params = keys.stream().map(values::get).toArray();
        String sql = "INSERT INTO " + table + " (" + colList + ") VALUES (" + placeholders + ")";
        return db.insertGetId(sql, params);
    }

    public int update(Map<String, Object> values) {
        List<Object> params = new ArrayList<>();
        String setClause = values.entrySet().stream()
                .map(e -> {
                    params.add(e.getValue());
                    return e.getKey() + " = ?";
                })
                .collect(Collectors.joining(", "));
        StringBuilder sql = new StringBuilder("UPDATE ").append(table).append(" SET ").append(setClause);
        appendWheres(sql, params);
        return db.execute(sql.toString(), params.toArray());
    }

    public int delete() {
        List<Object> params = new ArrayList<>();
        StringBuilder sql = new StringBuilder("DELETE FROM ").append(table);
        appendWheres(sql, params);
        return db.execute(sql.toString(), params.toArray());
    }

    private String buildSelectSql(List<Object> params) {
        String cols = columns.isEmpty() ? "*" : String.join(", ", columns);
        StringBuilder sql = new StringBuilder("SELECT ").append(cols).append(" FROM ").append(table);
        appendJoins(sql);
        appendWheres(sql, params);
        if (!orders.isEmpty()) {
            sql.append(" ORDER BY ").append(String.join(", ", orders));
        }
        if (limit != null) {
            sql.append(" LIMIT ").append(limit);
        }
        if (offset != null) {
            sql.append(" OFFSET ").append(offset);
        }
        return sql.toString();
    }

    private void appendJoins(StringBuilder sql) {
        for (String join : joins) {
            sql.append(" ").append(join);
        }
    }

    private void appendWheres(StringBuilder sql, List<Object> params) {
        if (wheres.isEmpty()) return;
        sql.append(" WHERE ");
        for (int i = 0; i < wheres.size(); i++) {
            WhereClause w = wheres.get(i);
            if (i > 0) {
                sql.append(" ").append(w.booleanOp()).append(" ");
            }
            sql.append(w.sql());
            params.addAll(w.bindings());
        }
    }
}
