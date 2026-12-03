package tech.kood.marquee;

import com.sun.net.httpserver.HttpServer;
import tech.kood.marquee.http.FilmHandler;
import tech.kood.marquee.http.GenreHandler;
import tech.kood.marquee.http.LoggingHandler;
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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

public final class Main {

    private static final int DEFAULT_PORT = 8080;
    private static final String DEFAULT_DATABASE_PATH = "data/marquee.db";

    private Main() {
    }

    public static void main(String[] args) throws Exception {
        int port = Integer.parseInt(
                System.getenv().getOrDefault(
                        "PORT", String.valueOf(DEFAULT_PORT)));

        String databasePath = System.getenv().getOrDefault(
                "MARQUEE_DB_PATH", DEFAULT_DATABASE_PATH);

        Database database = new Database(databasePath);

        database.initialize(Path.of("sql/schema.sql"));
        initializeSeedData(database);

        FilmRepository filmRepository = new FilmRepository(database);
        GenreRepository genreRepository = new GenreRepository(database);
        ScreeningRepository screeningRepository =
                new ScreeningRepository(database);

        FilmService filmService = new FilmService(filmRepository);
        GenreService genreService = new GenreService(genreRepository);
        ScreeningService screeningService =
                new ScreeningService(screeningRepository);

        FilmHandler filmHandler = new FilmHandler(filmService);
        GenreHandler genreHandler = new GenreHandler(genreService);
        ScreeningHandler screeningHandler =
                new ScreeningHandler(screeningService);

        RouterHandler router = new RouterHandler(
                new RouterHandler.ResourceHandler() {
                    @Override
                    public void handle(
                            com.sun.net.httpserver.HttpExchange exchange,
                            Long id) throws Exception {

                        if (id == null) {
                            filmHandler.handleCollection(exchange);
                        } else {
                            filmHandler.handleItem(exchange, id);
                        }
                    }

                    @Override
                    public void handleFilmGenres(
                            com.sun.net.httpserver.HttpExchange exchange,
                            long filmId) throws Exception {

                        filmHandler.handleFilmGenres(exchange, filmId);
                    }

                    @Override
                    public void handleFilmGenreItem(
                            com.sun.net.httpserver.HttpExchange exchange,
                            long filmId,
                            long genreId) throws Exception {

                        filmHandler.handleFilmGenreItem(
                                exchange, filmId, genreId);
                    }
                },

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
                }
        );

        HttpServer server = HttpServer.create(
                new InetSocketAddress(port), 0);

        server.createContext("/", new LoggingHandler(router));
        server.start();

        System.out.println(
                "Marquee API server started on port " + port);
        System.out.println("Database: " + databasePath);
        System.out.println(
                "API base URL: http://localhost:" + port);
    }

    private static void initializeSeedData(Database database)
            throws SQLException, java.io.IOException {

        Path seedFile = Path.of("sql/seed.sql");

        if (!Files.exists(seedFile)) {
            System.out.println(
                    "Seed file not found. Skipping seed data.");
            return;
        }

        String sql = Files.readString(
                seedFile, StandardCharsets.UTF_8);

        try (Connection connection = database.getConnection();
             Statement statement = connection.createStatement()) {

            for (String query : sql.split(";")) {
                String trimmed = query.trim();

                if (!trimmed.isEmpty()) {
                    statement.execute(trimmed);
                }
            }
        }

        System.out.println("Database seed data initialized.");
    }
}
