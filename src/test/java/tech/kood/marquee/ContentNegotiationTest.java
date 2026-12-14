package tech.kood.marquee;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tech.kood.marquee.http.FilmHandler;
import tech.kood.marquee.http.GenreHandler;
import tech.kood.marquee.http.RouterHandler;
import tech.kood.marquee.http.ScreeningHandler;
import tech.kood.marquee.http.TemplateRenderer;
import tech.kood.marquee.infrastructure.Database;
import tech.kood.marquee.repository.FilmRepository;
import tech.kood.marquee.repository.GenreRepository;
import tech.kood.marquee.repository.ScreeningRepository;
import tech.kood.marquee.service.FilmService;
import tech.kood.marquee.service.GenreService;
import tech.kood.marquee.service.ScreeningService;

import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ContentNegotiationTest {

    @TempDir
    static Path tempDir;

    private static HttpServer server;
    private static HttpClient client;
    private static String baseUrl;

    @BeforeAll
    static void startServer() throws Exception {
        Database database = new Database(tempDir.resolve("encore-test.db").toString());
        database.initialize(Path.of("migrations"));

        try (Connection conn = database.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.executeUpdate("INSERT INTO genres (genre_id, name) VALUES (1, 'Action')");
            stmt.executeUpdate("""
                    INSERT INTO films (film_id, title, year, description, created_at)
                    VALUES (1, 'The Invisible Fight', 2023, 'Heavy metal kung fu.', '2025-09-15T10:30:00Z')
                    """);
            stmt.executeUpdate("INSERT INTO film_genres (film_id, genre_id) VALUES (1, 1)");
            stmt.executeUpdate("""
                    INSERT INTO screenings (screening_id, film_id, venue, screening_time)
                    VALUES (1, 1, 'Main Hall', '2025-10-03T19:30:00Z')
                    """);
        }

        FilmService filmService = new FilmService(new FilmRepository(database));
        GenreService genreService = new GenreService(new GenreRepository(database));
        ScreeningService screeningService = new ScreeningService(new ScreeningRepository(database));
        TemplateRenderer renderer = new TemplateRenderer();

        FilmHandler filmHandler = new FilmHandler(filmService, genreService, screeningService, renderer);
        GenreHandler genreHandler = new GenreHandler(genreService);
        ScreeningHandler screeningHandler = new ScreeningHandler(screeningService, filmService, renderer);
        RouterHandler router = new RouterHandler(
                new RouterHandler.ResourceHandler() {
                    @Override
                    public void handle(HttpExchange ex, Long id) throws Exception {
                        if (id == null) {
                            filmHandler.handleCollection(ex);
                        } else {
                            filmHandler.handleItem(ex, id);
                        }
                    }

                    @Override
                    public void handleFilmGenres(HttpExchange ex, long filmId) throws Exception {
                        filmHandler.handleFilmGenres(ex, filmId);
                    }

                    @Override
                    public void handleFilmGenreItem(HttpExchange ex, long filmId, long genreId) throws Exception {
                        filmHandler.handleFilmGenreItem(ex, filmId, genreId);
                    }
                },
                (ex, id) -> {
                    if (id == null) {
                        genreHandler.handleCollection(ex);
                    } else {
                        genreHandler.handleItem(ex, id);
                    }
                },
                (ex, id) -> {
                    if (id == null) {
                        screeningHandler.handleCollection(ex);
                    } else {
                        screeningHandler.handleItem(ex, id);
                    }
                },
                renderer
        );

        server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/", router);
        server.start();

        baseUrl = "http://localhost:" + server.getAddress().getPort();
        client = HttpClient.newHttpClient();
    }

    @AfterAll
    static void stopServer() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void filmsCollectionNegotiatesHtmlAndJson() throws Exception {
        HttpResponse<String> htmlResp = sendGet("/films", "text/html,application/xhtml+xml");
        assertEquals(200, htmlResp.statusCode());
        assertTrue(htmlResp.headers().firstValue("Content-Type").orElse("").contains("text/html"));
        assertTrue(htmlResp.body().contains("The Invisible Fight"));

        HttpResponse<String> jsonResp = sendGet("/films", "application/json");
        assertEquals(200, jsonResp.statusCode());
        assertTrue(jsonResp.headers().firstValue("Content-Type").orElse("").contains("application/json"));
        assertTrue(jsonResp.body().contains("\"films\""));
    }

    @Test
    void filmDetailNegotiatesHtmlAndJson() throws Exception {
        HttpResponse<String> htmlResp = sendGet("/films/1", "text/html");
        assertEquals(200, htmlResp.statusCode());
        assertTrue(htmlResp.body().contains("Heavy metal kung fu."));
        assertTrue(htmlResp.body().contains("Main Hall"));

        HttpResponse<String> jsonResp = sendGet("/films/1", "application/json");
        assertEquals(200, jsonResp.statusCode());
        assertTrue(jsonResp.body().contains("\"film_id\":1"));
    }

    @Test
    void screeningsAndHtmlFiltersWork() throws Exception {
        HttpResponse<String> filtered = sendGet("/films?title=Invisible", "text/html");
        assertEquals(200, filtered.statusCode());
        assertTrue(filtered.body().contains("The Invisible Fight"));

        HttpResponse<String> screenings = sendGet("/screenings", "text/html");
        assertEquals(200, screenings.statusCode());
        assertTrue(screenings.body().contains("Main Hall"));
    }

    @Test
    void staticStylesheetAndHtml404Work() throws Exception {
        HttpResponse<String> css = sendGet("/static/style.css", "text/css");
        assertEquals(200, css.statusCode());
        assertTrue(css.body().contains("--accent"));

        HttpResponse<String> notFound = sendGet("/films/999", "text/html");
        assertEquals(404, notFound.statusCode());
        assertTrue(notFound.body().contains("404"));
    }

    private HttpResponse<String> sendGet(String path, String acceptHeader) throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + path))
                .header("Accept", acceptHeader)
                .GET()
                .build();
        return client.send(req, HttpResponse.BodyHandlers.ofString());
    }
}
