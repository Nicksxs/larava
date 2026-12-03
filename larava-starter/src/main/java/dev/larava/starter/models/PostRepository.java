package dev.larava.starter.models;

import dev.larava.db.Database;
import dev.larava.db.ModelRepository;

public final class PostRepository extends ModelRepository<Post> {

    public PostRepository(Database db) {
        super(db, "posts", row -> new Post(
                row.getLong("id"),
                row.getLong("user_id"),
                row.getString("title"),
                row.getString("body"),
                Boolean.TRUE.equals(row.getBoolean("published")),
                row.getString("created_at")
        ));
    }
}
