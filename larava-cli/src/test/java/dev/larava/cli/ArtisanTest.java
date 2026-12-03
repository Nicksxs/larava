package dev.larava.cli;

import dev.larava.http.Response;
import dev.larava.http.Router;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ArtisanTest {

    @Test
    void scaffoldsFilesListsRoutesAndGeneratesKeys(@TempDir Path tempDir) {
        Router router = new Router();
        router.get("/health", req -> Response.text("ok")).name("health");

        Artisan artisan = Artisan.create(tempDir, "com.example.app").withRouter(router);

        String keyOut = exec(artisan, "key:generate");
        assertTrue(keyOut.contains("APP_KEY=base64:"));

        String routesOut = exec(artisan, "route:list");
        assertTrue(routesOut.contains("/health"));
        assertTrue(routesOut.contains("health"));

        String ctrlOut = exec(artisan, "make:controller", "PostController");
        assertTrue(ctrlOut.contains("PostController.java"));
        assertTrue(Files.exists(tempDir.resolve("src/main/java/com/example/app/controllers/PostController.java")));

        String modelOut = exec(artisan, "make:model", "Post");
        assertTrue(modelOut.contains("Post.java"));
        assertTrue(Files.exists(tempDir.resolve("src/main/java/com/example/app/models/Post.java")));
    }

    private static String exec(Artisan artisan, String... args) {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        int code = artisan.run(new PrintStream(baos, true, StandardCharsets.UTF_8), args);
        assertEquals(0, code);
        return baos.toString(StandardCharsets.UTF_8);
    }
}
