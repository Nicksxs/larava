package dev.larava.starter.migrations;

import dev.larava.db.Migration;
import dev.larava.db.Schema;

public final class CreateUsersTable implements Migration {

    @Override
    public String name() {
        return "2026_12_03_000001_create_users_table";
    }

    @Override
    public void up(Schema schema) {
        schema.create("users", table -> {
            table.id();
            table.string("name");
            table.string("email").unique();
            table.string("password_hash");
            table.string("role").defaultValue("user");
            table.timestamps();
        });
    }

    @Override
    public void down(Schema schema) {
        schema.dropIfExists("users");
    }
}
