package dev.larava.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * JDBC Database facade supporting parameterized queries, transactions, fluent query building,
 * and schema operations.
 */
public final class Database implements AutoCloseable {

    private final String jdbcUrl;
    private final String username;
    private final String password;
    private final boolean keepSingleConnection;
    private Connection sharedConnection;
    private final ThreadLocal<Connection> txConnection = new ThreadLocal<>();

    public Database(String jdbcUrl, String username, String password) {
        this.jdbcUrl = jdbcUrl;
        this.username = username;
        this.password = password;
        // Keep in-memory SQLite/H2 alive on a shared connection so tables persist across calls
        this.keepSingleConnection = jdbcUrl.contains(":memory:") || jdbcUrl.contains("jdbc:h2:mem:");
    }

    public static Database sqliteMemory() {
        return new Database("jdbc:sqlite::memory:", "", "");
    }

    public static Database h2Memory(String name) {
        return new Database("jdbc:h2:mem:" + name + ";DB_CLOSE_DELAY=-1", "sa", "");
    }

    public static Database connect(String jdbcUrl, String username, String password) {
        return new Database(jdbcUrl, username, password);
    }

    public boolean isSqlite() {
        return jdbcUrl.startsWith("jdbc:sqlite:");
    }

    public QueryBuilder table(String tableName) {
        return new QueryBuilder(this, tableName);
    }

    public Schema schema() {
        return new Schema(this);
    }

    public <T> T transaction(Function<Database, T> work) {
        Connection existing = txConnection.get();
        if (existing != null) {
            return work.apply(this);
        }
        Connection conn = borrowConnection();
        boolean prevAutoCommit = true;
        try {
            prevAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            txConnection.set(conn);
            T result = work.apply(this);
            conn.commit();
            return result;
        } catch (RuntimeException | Error e) {
            rollbackQuietly(conn);
            throw e;
        } catch (Exception e) {
            rollbackQuietly(conn);
            throw new DatabaseException("Transaction failed", e);
        } finally {
            txConnection.remove();
            restoreAutoCommit(conn, prevAutoCommit);
            releaseConnection(conn);
        }
    }

    public List<Row> select(String sql, Object... params) {
        return withConnection(conn -> {
            try (PreparedStatement ps = prepare(conn, sql, params);
                 ResultSet rs = ps.executeQuery()) {
                return mapRows(rs);
            }
        });
    }

    public int execute(String sql, Object... params) {
        return withConnection(conn -> {
            try (PreparedStatement ps = prepare(conn, sql, params)) {
                return ps.executeUpdate();
            }
        });
    }

    public long insertGetId(String sql, Object... params) {
        return withConnection(conn -> {
            if (isSqlite()) {
                try (PreparedStatement ps = prepare(conn, sql, params)) {
                    ps.executeUpdate();
                }
                try (Statement st = conn.createStatement();
                     ResultSet rs = st.executeQuery("SELECT last_insert_rowid()")) {
                    return rs.next() ? rs.getLong(1) : 0L;
                }
            }
            try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                bindParams(ps, params);
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    return keys.next() ? keys.getLong(1) : 0L;
                }
            }
        });
    }

    @FunctionalInterface
    private interface SqlWork<T> {
        T run(Connection conn) throws SQLException;
    }

    private <T> T withConnection(SqlWork<T> work) {
        Connection tx = txConnection.get();
        if (tx != null) {
            try {
                return work.run(tx);
            } catch (SQLException e) {
                throw new DatabaseException("SQL execution error", e);
            }
        }
        Connection conn = borrowConnection();
        try {
            return work.run(conn);
        } catch (SQLException e) {
            throw new DatabaseException("SQL execution error: " + e.getMessage(), e);
        } finally {
            releaseConnection(conn);
        }
    }

    private synchronized Connection borrowConnection() {
        try {
            if (keepSingleConnection) {
                if (sharedConnection == null || sharedConnection.isClosed()) {
                    sharedConnection = openNewConnection();
                }
                return sharedConnection;
            }
            return openNewConnection();
        } catch (SQLException e) {
            throw new DatabaseException("Failed to open JDBC connection to " + jdbcUrl, e);
        }
    }

    private Connection openNewConnection() throws SQLException {
        if (username == null || username.isEmpty()) {
            return DriverManager.getConnection(jdbcUrl);
        }
        return DriverManager.getConnection(jdbcUrl, username, password);
    }

    private void releaseConnection(Connection conn) {
        if (keepSingleConnection || conn == null) {
            return;
        }
        try {
            conn.close();
        } catch (SQLException ignored) {
        }
    }

    private static PreparedStatement prepare(Connection conn, String sql, Object... params) throws SQLException {
        PreparedStatement ps = conn.prepareStatement(sql);
        bindParams(ps, params);
        return ps;
    }

    private static void bindParams(PreparedStatement ps, Object... params) throws SQLException {
        if (params == null) return;
        for (int i = 0; i < params.length; i++) {
            ps.setObject(i + 1, params[i]);
        }
    }

    private static List<Row> mapRows(ResultSet rs) throws SQLException {
        ResultSetMetaData meta = rs.getMetaData();
        int cols = meta.getColumnCount();
        List<Row> rows = new ArrayList<>();
        while (rs.next()) {
            Map<String, Object> map = new LinkedHashMap<>();
            for (int i = 1; i <= cols; i++) {
                String label = meta.getColumnLabel(i);
                map.put(label, rs.getObject(i));
            }
            rows.add(new Row(map));
        }
        return rows;
    }

    private static void rollbackQuietly(Connection conn) {
        try {
            conn.rollback();
        } catch (SQLException ignored) {
        }
    }

    private static void restoreAutoCommit(Connection conn, boolean prev) {
        try {
            conn.setAutoCommit(prev);
        } catch (SQLException ignored) {
        }
    }

    @Override
    public synchronized void close() {
        if (sharedConnection != null) {
            try {
                sharedConnection.close();
            } catch (SQLException ignored) {
            }
            sharedConnection = null;
        }
    }
}
