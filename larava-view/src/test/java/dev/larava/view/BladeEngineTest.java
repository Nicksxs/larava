package dev.larava.view;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class BladeEngineTest {

    record Post(String title) {}

    @Test
    void rendersEscapedExpressionsLoopsConditionsAndLayouts(@TempDir Path dir) throws Exception {
        Files.writeString(dir.resolve("layout.blade.html"),
                "<html><head><title>@yield('title')</title></head><body>@yield('content')</body></html>");
        Files.writeString(dir.resolve("home.blade.html"), """
                @extends('layout')
                @section('title'){{ appName }}@endsection
                @section('content')
                <h1>Hello {{ user.name }}</h1>
                @if(showList)<ul>@foreach(posts as post)<li>{{ post.title }}</li>@endforeach</ul>@else<p>Empty</p>@endif
                <div>{!! rawHtml !!}</div>
                @endsection
                """);

        BladeEngine blade = new BladeEngine(dir);
        String rendered = blade.render("home", Map.of(
                "appName", "Larava",
                "user", Map.of("name", "<script>alert(1)</script>"),
                "showList", true,
                "posts", List.of(new Post("First"), new Post("Second")),
                "rawHtml", "<strong>Bold</strong>"
        ));

        assertTrue(rendered.contains("<title>Larava</title>"));
        assertTrue(rendered.contains("&lt;script&gt;alert(1)&lt;/script&gt;"));
        assertTrue(rendered.contains("<li>First</li><li>Second</li>"));
        assertTrue(rendered.contains("<div><strong>Bold</strong></div>"));
    }

    @Test
    void generatesInertiaPageObjectAndShell() {
        Map<String, Object> page = Inertia.pageObject("Dashboard", Map.of("count", 42), "/dashboard", "v1");
        assertEquals("Dashboard", page.get("component"));
        String shell = Inertia.htmlShell("App", page);
        assertTrue(shell.contains("data-page="));
        assertTrue(shell.contains("Dashboard"));
    }
}
