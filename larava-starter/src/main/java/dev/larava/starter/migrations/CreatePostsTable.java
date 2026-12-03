package dev.larava.starter.migrations;

import dev.larava.db.Migration;
import dev.larava.db.Schema;

public final class CreatePostsTable implements Migration {

    @Override
    public String name() {
        return "2026_12_03_000002_create_posts_table";
    }

    @Override
    public void up(Schema schema) {
        schema.create("posts", table -> {
            table.id();
            table.bigInteger("user_id");
            table.string("title");
            table.text("body");
            table.bool("published").defaultValue(true);
            table.timestamps();
        });
    }

    @Override
    public void down(Schema schema) {
        schema.dropIfExists("posts");
    }
}
