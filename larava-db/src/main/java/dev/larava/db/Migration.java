package dev.larava.db;

/**
 * Reversible database schema migration.
 */
public interface Migration {

    String name();

    void up(Schema schema);

    void down(Schema schema);
}
