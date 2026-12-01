package tech.kood.marquee;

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
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertEquals;

// Tests POST /films with the optional "genre_ids" list, through the real API.
class FilmWithGenresApiTest {

    @TempDir
    static Path tempDir;

    private static HttpServer server;
    private static HttpClient client;
    private static String baseUrl;

    @BeforeAll
    static void startServer() throws Exception {
        Database database = new Database(tempDir.resolve("film-genres-test.db").toString());
        database.initialize(Path.of("sql/schema.sql"));

        // Two genres to attach to films. There are no films yet.
        try (Connection connection = database.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("INSERT INTO genres (genre_id, name) VALUES (1, 'Drama')");
            statement.executeUpdate("INSERT INTO genres (genre_id, name) VALUES (2, 'Comedy')");
        }

        // Same wiring as the other API tests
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

    @Test
    void createWithGenreIdsReturnsFilmWithItsGenres() throws Exception {
        HttpResponse<String> response = post("/films", """
                {"title": "Genre Film", "year": 2026, "description": "d", "genre_ids": [1, 2]}
                """);

        assertEquals(201, response.statusCode());
        assertEquals(2, genreCount(response));
    }

    @Test
    void createWithoutGenreIdsStillWorks() throws Exception {
        HttpResponse<String> response = post("/films", """
                {"title": "Plain Film", "year": 2026, "description": "d"}
                """);

        assertEquals(201, response.statusCode());
        assertEquals(0, genreCount(response));
    }

    @Test
    void unknownGenreReturns404AndSavesNoFilm() throws Exception {
        HttpResponse<String> response = post("/films", """
                {"title": "Ghost", "year": 2026, "description": "d", "genre_ids": [1, 999]}
                """);

        assertEquals(404, response.statusCode());

        // The film must not exist, not even half-created
        HttpResponse<String> search = get("/films?title=Ghost");
        assertEquals(200, search.statusCode());
        assertEquals(0, JsonParser.parseString(search.body())
                .getAsJsonObject().get("total").getAsInt());
    }

    @Test
    void badGenreIdsReturn400() throws Exception {
        // Not a list
        assertEquals(400, post("/films", """
                {"title": "Bad One", "year": 2026, "description": "d", "genre_ids": "abc"}
                """).statusCode());
        // A zero id
        assertEquals(400, post("/films", """
                {"title": "Bad Two", "year": 2026, "description": "d", "genre_ids": [0]}
                """).statusCode());
        // A decimal id
        assertEquals(400, post("/films", """
                {"title": "Bad Three", "year": 2026, "description": "d", "genre_ids": [1.5]}
                """).statusCode());
    }

    @Test
    void sameGenreListedTwiceIsCountedOnce() throws Exception {
        HttpResponse<String> response = post("/films", """
                {"title": "Repeat Film", "year": 2026, "description": "d", "genre_ids": [1, 1]}
                """);

        assertEquals(201, response.statusCode());
        assertEquals(1, genreCount(response));
    }

    // HELPERS

    private static int genreCount(HttpResponse<String> response) {
        return JsonParser.parseString(response.body())
                .getAsJsonObject().getAsJsonArray("genres").size();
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
}