package tech.kood.marquee;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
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
import tech.kood.marquee.infrastructure.Database;
import tech.kood.marquee.repository.FilmRepository;
import tech.kood.marquee.repository.GenreRepository;
import tech.kood.marquee.repository.ScreeningRepository;
import tech.kood.marquee.service.FilmService;
import tech.kood.marquee.service.GenreService;
import tech.kood.marquee.service.ScreeningService;

import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

// Proves that hostile input is treated as plain data, never as SQL.
// Each test sends an attack through the real API, then checks that the
// API still answers normally and that no table was dropped.
class SqlInjectionTest {

    @TempDir
    static Path tempDir;

    private static HttpServer server;
    private static HttpClient client;
    private static String baseUrl;
    private static Database database;

    // The attack from the project brief
    private static final String ATTACK = "'; DROP TABLE films;--";

    @BeforeAll
    static void startServer() throws Exception {
        database = new Database(tempDir.resolve("injection-test.db").toString());
        database.initialize(Path.of("sql/schema.sql"));

        // Seed one film, one genre, one link and one screening,
        // so we can tell if any table gets dropped or emptied
        try (Connection connection = database.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("""
                    INSERT INTO films (film_id, title, year, description, created_at)
                    VALUES (1, 'Dune', 2021, 'Seed film', '2025-01-01T10:00:00Z')
                    """);
            statement.executeUpdate("INSERT INTO genres (genre_id, name) VALUES (1, 'Drama')");
            statement.executeUpdate("INSERT INTO film_genres (film_id, genre_id) VALUES (1, 1)");
            statement.executeUpdate("""
                    INSERT INTO screenings (screening_id, film_id, venue, screening_time)
                    VALUES (1, 1, 'Main Hall', '2025-12-01T19:30:00Z')
                    """);
        }

        // Same wiring as MarqueeApiIntegrationTest
        FilmHandler filmHandler = new FilmHandler(
                new FilmService(new FilmRepository(database)));
        GenreHandler genreHandler = new GenreHandler(
                new GenreService(new GenreRepository(database)));
        ScreeningHandler screeningHandler = new ScreeningHandler(
                new ScreeningService(new ScreeningRepository(database)));

        RouterHandler.ResourceHandler filmResourceHandler =
                new RouterHandler.ResourceHandler() {
                    @Override
                    public void handle(HttpExchange exchange, Long id) throws Exception {
                        if (id == null) {
                            filmHandler.handleCollection(exchange);
                        } else {
                            filmHandler.handleItem(exchange, id);
                        }
                    }

                    @Override
                    public void handleFilmGenres(HttpExchange exchange, long filmId)
                            throws Exception {
                        filmHandler.handleFilmGenres(exchange, filmId);
                    }

                    @Override
                    public void handleFilmGenreItem(HttpExchange exchange,
                                                    long filmId, long genreId)
                            throws Exception {
                        filmHandler.handleFilmGenreItem(exchange, filmId, genreId);
                    }
                };

        RouterHandler router = new RouterHandler(
                filmResourceHandler,
                (exchange, id) -> {
                    if (id == null) {
                        genreHandler.handleCollection(exchange);
                    } else {
                        genreHandler.handleItem(exchange, id);
                    }
                },
                (exchange, id) -> {
                    if (id == null) {
                        screeningHandler.handleCollection(exchange);
                    } else {
                        screeningHandler.handleItem(exchange, id);
                    }
                });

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

    // ATTACKS THROUGH SEARCH FILTERS

    @Test
    void titleFilterTreatsSqlAsData() throws Exception {
        HttpResponse<String> response = get("/films?title=" + encode(ATTACK));

        assertEquals(200, response.statusCode());
        // No film has this text in its title, so nothing matches
        assertEquals(0, total(response));
        assertTablesStillExist();
    }

    @Test
    void genreFilterTreatsSqlAsData() throws Exception {
        HttpResponse<String> response = get("/films?genre=" + encode(ATTACK));

        assertEquals(200, response.statusCode());
        assertEquals(0, total(response));
        assertTablesStillExist();
    }

    @Test
    void screeningVenueFilterTreatsSqlAsData() throws Exception {
        // Assumes the filter is called "venue". Check API.md if it is named differently.
        HttpResponse<String> response = get("/screenings?venue=" + encode(ATTACK));

        assertEquals(200, response.statusCode());
        assertTablesStillExist();
    }

    @Test
    void numericFilterWithSqlIsRejectedNotExecuted() throws Exception {
        HttpResponse<String> response = get("/films?year=" + encode("2021; DROP TABLE films;--"));

        // A bad year is the client's mistake (4xx), never a server crash (5xx)
        assertTrue(response.statusCode() >= 400 && response.statusCode() < 500,
                "expected a 4xx but got " + response.statusCode());
        assertTablesStillExist();
    }

    // ATTACK THROUGH A REQUEST BODY

    @Test
    void sqlInTitleIsStoredAsPlainText() throws Exception {
        String hostileTitle = "Little Bobby'); DROP TABLE genres;--";

        JsonObject body = new JsonObject();
        body.addProperty("title", hostileTitle);
        body.addProperty("year", 2026);
        body.addProperty("description", "Body injection test");

        HttpResponse<String> response = post("/films", body.toString());

        assertEquals(201, response.statusCode());
        // The text is saved exactly as typed. It was data, not a command.
        String savedTitle = JsonParser.parseString(response.body())
                .getAsJsonObject().get("title").getAsString();
        assertEquals(hostileTitle, savedTitle);
        assertTablesStillExist();
    }

    // HELPERS

    private static String encode(String value) {
        // %20 instead of + for spaces, so it is a plain URL-encoded query value
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static HttpResponse<String> get(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + path))
                .GET()
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static HttpResponse<String> post(String path, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static int total(HttpResponse<String> response) {
        return JsonParser.parseString(response.body())
                .getAsJsonObject().get("total").getAsInt();
    }

    // If an attack had dropped or emptied a table, this fails.
    // (Counting a dropped table throws an error.)
    private static void assertTablesStillExist() throws Exception {
        for (String table : List.of("films", "genres", "film_genres", "screenings")) {
            assertTrue(countRows(table) >= 1, table + " lost its seeded data");
        }
    }

    private static int countRows(String table) throws Exception {
        // Only fixed table names from the list above are passed in.
        try (Connection connection = database.getConnection();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM " + table)) {
            result.next();
            return result.getInt(1);
        }
    }
}