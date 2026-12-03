package dev.larava.starter.models;

import dev.larava.db.Database;
import dev.larava.db.ModelRepository;

import java.util.Optional;

public final class UserRepository extends ModelRepository<User> {

    public UserRepository(Database db) {
        super(db, "users", row -> new User(
                row.getLong("id"),
                row.getString("name"),
                row.getString("email"),
                row.getString("password_hash"),
                row.getString("role"),
                row.getString("created_at")
        ));
    }

    public Optional<User> findByEmail(String email) {
        return firstWhere("email", email);
    }
}
