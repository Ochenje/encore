package tech.kood.marquee.http;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import tech.kood.marquee.service.ApiException;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class RouterHandler implements HttpHandler {

    private static final Logger LOGGER =
            Logger.getLogger(RouterHandler.class.getName());

    @FunctionalInterface
    public interface ResourceHandler {

        void handle(HttpExchange exchange, Long id) throws Exception;

        default void handleFilmGenres(
                HttpExchange exchange, long filmId) throws Exception {
            throw new UnsupportedOperationException(
                    "Film genre handler is not configured");
        }

        default void handleFilmGenreItem(
                HttpExchange exchange,
                long filmId,
                long genreId) throws Exception {
            throw new UnsupportedOperationException(
                    "Film genre handler is not configured");
        }
    }

    private final ResourceHandler filmHandler;
    private final ResourceHandler genreHandler;
    private final ResourceHandler screeningHandler;
    private final TemplateRenderer renderer;

    public RouterHandler(
            ResourceHandler filmHandler,
            ResourceHandler genreHandler,
            ResourceHandler screeningHandler) {
        this(filmHandler, genreHandler, screeningHandler, null);
    }

    public RouterHandler(
            ResourceHandler filmHandler,
            ResourceHandler genreHandler,
            ResourceHandler screeningHandler,
            TemplateRenderer renderer) {
        this.filmHandler = filmHandler;
        this.genreHandler = genreHandler;
        this.screeningHandler = screeningHandler;
        this.renderer = renderer;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try {
            String path = exchange.getRequestURI().getPath();

            if ("/".equals(path)) {
                exchange.getResponseHeaders().set("Location", "/films");
                exchange.sendResponseHeaders(302, -1);
                exchange.close();
                return;
            }

            if (path.startsWith("/static/")) {
                StaticAssetHandler.handle(exchange, path);
                return;
            }

            String[] parts = path.split("/", -1);

            if (parts.length < 2
                    || !parts[0].isEmpty()
                    || parts[1].isBlank()) {
                throw ApiException.notFound("Route not found");
            }

            if (parts[1].equals("films")
                    && (parts.length == 4 || parts.length == 5)) {

                if (!parts[3].equals("genres")
                        || (parts.length == 5 && parts[4].isBlank())) {
                    throw ApiException.notFound("Route not found");
                }

                if (filmHandler == null) {
                    throw new IllegalStateException(
                            "Film handler is not configured");
                }

                long filmId = parseId(parts[2]);

                if (parts.length == 4) {
                    filmHandler.handleFilmGenres(exchange, filmId);
                } else {
                    long genreId = parseId(parts[4]);

                    filmHandler.handleFilmGenreItem(
                            exchange, filmId, genreId);
                }

                return;
            }

            if (parts.length > 3
                    || (parts.length == 3 && parts[2].isBlank())) {
                throw ApiException.notFound("Route not found");
            }

            Long id = null;

            if (parts.length == 3) {
                id = parseId(parts[2]);
            }

            ResourceHandler handler = switch (parts[1]) {
                case "films" -> filmHandler;
                case "genres" -> genreHandler;
                case "screenings" -> screeningHandler;
                default -> throw ApiException.notFound("Route not found");
            };

            if (handler == null) {
                throw new IllegalStateException(
                        "Resource handler is not configured");
            }

            handler.handle(exchange, id);

        } catch (ApiException e) {
            if (renderer != null
                    && ContentNegotiation.resolveFormat(exchange)
                    == ContentNegotiation.Format.HTML) {
                renderer.render(exchange, e.statusCode(), "error.ftlh",
                        Map.of("code", e.statusCode(),
                                "message", e.getMessage()));
                return;
            }
            HttpUtil.sendError(
                    exchange,
                    e.statusCode(),
                    e.getMessage(),
                    e.details());

        } catch (Exception e) {
            LOGGER.log(
                    Level.SEVERE,
                    "Unexpected error while handling HTTP request",
                    e);

            if (renderer != null
                    && ContentNegotiation.resolveFormat(exchange)
                    == ContentNegotiation.Format.HTML) {
                renderer.render(exchange, 500, "error.ftlh",
                        Map.of("code", 500,
                                "message", "Internal server error"));
                return;
            }
            HttpUtil.sendError(
                    exchange,
                    500,
                    "Internal server error",
                    List.of());
        }
    }

    private static long parseId(String value) {
        try {
            long id = Long.parseLong(value);

            if (id <= 0) {
                throw new NumberFormatException();
            }

            return id;

        } catch (NumberFormatException e) {
            throw ApiException.badRequest(
                    "Invalid resource ID",
                    List.of("ID must be a positive integer"));
        }
    }
}
