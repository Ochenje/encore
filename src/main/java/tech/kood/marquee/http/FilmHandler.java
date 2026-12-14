package tech.kood.marquee.http;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import tech.kood.marquee.domain.Film;
import tech.kood.marquee.service.ApiException;
import tech.kood.marquee.service.FilmService;
import tech.kood.marquee.service.GenreService;
import tech.kood.marquee.service.ScreeningService;

import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class FilmHandler {
    private final FilmService service;
    private final GenreService genreService;
    private final ScreeningService screeningService;
    private final TemplateRenderer renderer;

    public FilmHandler(FilmService service) {
        this(service, null, null, null);
    }

    public FilmHandler(FilmService service, GenreService genreService,
                       ScreeningService screeningService, TemplateRenderer renderer) {
        this.service = service;
        this.genreService = genreService;
        this.screeningService = screeningService;
        this.renderer = renderer;
    }

    public void handleCollection(HttpExchange ex) throws IOException, SQLException {
        String method = ex.getRequestMethod();
        if ("GET".equals(method)) {
            Map<String, String> q = HttpUtil.parseQuery(ex.getRequestURI().getRawQuery());
            int page = HttpUtil.parsePositiveInt(q.get("page"), 1, "page");
            int perPage = HttpUtil.parsePositiveInt(q.get("per_page"), FilmService.DEFAULT_PER_PAGE, "per_page");
            String yearRaw = q.get("year");
            Integer year = (yearRaw == null || yearRaw.isBlank())
                    ? null
                    : HttpUtil.parsePositiveInt(yearRaw, 0, "year");
            String genre = q.get("genre");
            String title = q.get("title");
            Map<String, Object> result = service.list(genre, year, title, page, perPage);

            if (renderer != null && ContentNegotiation.resolveFormat(ex) == ContentNegotiation.Format.HTML) {
                Map<String, Object> model = new LinkedHashMap<>(result);
                model.put("genres", genreService != null ? genreService.list() : List.of());
                model.put("selectedTitle", title != null ? title : "");
                model.put("selectedGenre", genre != null ? genre : "");
                model.put("selectedYear", year != null ? String.valueOf(year) : "");
                renderer.render(ex, 200, "films.ftlh", model);
                return;
            }
            HttpUtil.sendJson(ex, 200, result);
        } else if ("POST".equals(method)) {
            JsonObject body = HttpUtil.parseJsonObject(ex);
            String title = getString(body, "title");
            Integer year = getInteger(body, "year");
            String description = getString(body, "description");
            List<Long> genreIds = getLongList(body, "genre_ids");
            Film created = service.create(title, year, description, genreIds);
            HttpUtil.sendJson(ex, 201, created);
        } else {
            HttpUtil.sendError(ex, 405, "Method not allowed", List.of());
        }
    }

    public void handleItem(HttpExchange ex, long id) throws IOException, SQLException {
        String method = ex.getRequestMethod();
        if ("GET".equals(method)) {
            Film film = service.getById(id);
            if (renderer != null && ContentNegotiation.resolveFormat(ex) == ContentNegotiation.Format.HTML) {
                Object screenings = (screeningService != null)
                        ? screeningService.list(id, null, null, 1, ScreeningService.MAX_PER_PAGE).get("screenings")
                        : List.of();
                Map<String, Object> model = new LinkedHashMap<>();
                model.put("film", film);
                model.put("screenings", screenings);
                renderer.render(ex, 200, "film-detail.ftlh", model);
                return;
            }
            HttpUtil.sendJson(ex, 200, film);
        } else if ("PUT".equals(method)) {
            JsonObject body = HttpUtil.parseJsonObject(ex);
            String title = getString(body, "title");
            Integer year = getInteger(body, "year");
            String description = getString(body, "description");
            HttpUtil.sendJson(ex, 200, service.update(id, title, year, description));
        } else if ("DELETE".equals(method)) {
            service.delete(id);
            HttpUtil.sendNoContent(ex);
        } else {
            HttpUtil.sendError(ex, 405, "Method not allowed", List.of());
        }
    }

    private static String getString(JsonObject obj, String key) {
        JsonElement el = obj.get(key);
        if (el == null || el.isJsonNull()) {
            return null;
        }
        if (!el.isJsonPrimitive() || !el.getAsJsonPrimitive().isString()) {
            throw ApiException.badRequest("Validation failed", List.of(key + " must be a string"));
        }
        return el.getAsString();
    }

    private static Integer getInteger(JsonObject obj, String key) {
        JsonElement el = obj.get(key);
        if (el == null || el.isJsonNull()) {
            return null;
        }
        if (!el.isJsonPrimitive() || !el.getAsJsonPrimitive().isNumber()) {
            throw ApiException.badRequest("Validation failed", List.of(key + " must be a positive integer"));
        }
        try {
            return el.getAsBigDecimal().intValueExact();
        } catch (ArithmeticException e) {
            throw ApiException.badRequest("Validation failed", List.of(key + " must be a positive integer"));
        }
    }

    public void handleFilmGenres(HttpExchange ex, long filmId) throws IOException, SQLException {
        if ("POST".equals(ex.getRequestMethod())) {
            JsonObject body = HttpUtil.parseJsonObject(ex);
            Long genreId = getLong(body, "genre_id");
            HttpUtil.sendJson(ex, 201, service.assignGenre(filmId, genreId));
        } else {
            HttpUtil.sendError(ex, 405, "Method not allowed", List.of());
        }
    }

    public void handleFilmGenreItem(HttpExchange ex, long filmId, long genreId) throws IOException, SQLException {
        if ("DELETE".equals(ex.getRequestMethod())) {
            service.removeGenre(filmId, genreId);
            HttpUtil.sendNoContent(ex);
        } else {
            HttpUtil.sendError(ex, 405, "Method not allowed", List.of());
        }
    }

    private static List<Long> getLongList(JsonObject obj, String key) {
        JsonElement el = obj.get(key);
        if (el == null || el.isJsonNull()) {
            return null;
        }
        if (!el.isJsonArray()) {
            throw ApiException.badRequest("Validation failed",
                    List.of(key + " must be an array of positive integers"));
        }
        List<Long> result = new ArrayList<>();
        for (JsonElement item : el.getAsJsonArray()) {
            if (!item.isJsonPrimitive() || !item.getAsJsonPrimitive().isNumber()) {
                throw ApiException.badRequest("Validation failed",
                        List.of(key + " must be an array of positive integers"));
            }
            try {
                result.add(item.getAsBigDecimal().longValueExact());
            } catch (ArithmeticException e) {
                throw ApiException.badRequest("Validation failed",
                        List.of(key + " must be an array of positive integers"));
            }
        }
        return result;
    }

    private static Long getLong(JsonObject obj, String key) {
        JsonElement el = obj.get(key);
        if (el == null || el.isJsonNull()) {
            return null;
        }
        if (!el.isJsonPrimitive() || !el.getAsJsonPrimitive().isNumber()) {
            throw ApiException.badRequest("Validation failed", List.of(key + " must be a positive integer"));
        }
        try {
            return el.getAsBigDecimal().longValueExact();
        } catch (ArithmeticException e) {
            throw ApiException.badRequest("Validation failed", List.of(key + " must be a positive integer"));
        }
    }
}
