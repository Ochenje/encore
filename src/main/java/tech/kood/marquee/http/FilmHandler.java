package tech.kood.marquee.http;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import tech.kood.marquee.domain.Film;
import tech.kood.marquee.service.ApiException;
import tech.kood.marquee.service.FilmService;

import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class FilmHandler {
    private final FilmService service;

    // The chef is handed in when the waiter is created
    public FilmHandler(FilmService service) {
        this.service = service;
    }

    // Handles /films : list films (GET) and create a film (POST)
    public void handleCollection(HttpExchange ex) throws IOException, SQLException {
        String method = ex.getRequestMethod();
        if ("GET".equals(method)) {
            // Read the filters and page numbers from the address (?page=2&genre=Drama ...)
            Map<String, String> q = HttpUtil.parseQuery(ex.getRequestURI().getRawQuery());
            int page = HttpUtil.parsePositiveInt(q.get("page"), 1, "page");
            int perPage = HttpUtil.parsePositiveInt(q.get("per_page"), FilmService.DEFAULT_PER_PAGE, "per_page");
            String yearRaw = q.get("year");
            Integer year = (yearRaw == null || yearRaw.isBlank())
                    ? null
                    : HttpUtil.parsePositiveInt(yearRaw, 0, "year");
            HttpUtil.sendJson(ex, 200, service.list(q.get("genre"), year, q.get("title"), page, perPage));
        } else if ("POST".equals(method)) {
            // Read the JSON body, pass the fields to the chef, answer 201 Created
            JsonObject body = HttpUtil.parseJsonObject(ex);
            String title = getString(body, "title");
            Integer year = getInteger(body, "year");
            String description = getString(body, "description");
            List<Long> genreIds = getLongList(body, "genre_ids"); // optional
            Film created = service.create(title, year, description, genreIds);
            HttpUtil.sendJson(ex, 201, created);
        } else {
            HttpUtil.sendError(ex, 405, "Method not allowed", List.of());
        }
    }

    // Handles /films/{id} : get (GET), update (PUT) and delete (DELETE) one film
    public void handleItem(HttpExchange ex, long id) throws IOException, SQLException {
        String method = ex.getRequestMethod();
        if ("GET".equals(method)) {
            HttpUtil.sendJson(ex, 200, service.getById(id));
        } else if ("PUT".equals(method)) {
            JsonObject body = HttpUtil.parseJsonObject(ex);
            String title = getString(body, "title");
            Integer year = getInteger(body, "year");
            String description = getString(body, "description");
            HttpUtil.sendJson(ex, 200, service.update(id, title, year, description));
        } else if ("DELETE".equals(method)) {
            service.delete(id);
            HttpUtil.sendNoContent(ex); // 204: success, nothing to send back
        } else {
            HttpUtil.sendError(ex, 405, "Method not allowed", List.of());
        }
    }

    // Reads a text field from the body. Missing or null gives null (the chef reports it).
    // A number or other non-text value gives a 400.
    private static String getString(JsonObject obj, String key) {
        JsonElement el = obj.get(key);
        if (el == null || el.isJsonNull()) return null;
        if (!el.isJsonPrimitive() || !el.getAsJsonPrimitive().isString()) {
            throw ApiException.badRequest("Validation failed", List.of(key + " must be a string"));
        }
        return el.getAsString();
    }

    // Reads a whole-number field. Text, decimals like 1.5, or numbers too big for
    // an int all give a 400.
    private static Integer getInteger(JsonObject obj, String key) {
        JsonElement el = obj.get(key);
        if (el == null || el.isJsonNull()) return null;
        if (!el.isJsonPrimitive() || !el.getAsJsonPrimitive().isNumber()) {
            throw ApiException.badRequest("Validation failed", List.of(key + " must be a positive integer"));
        }
        try {
            return el.getAsBigDecimal().intValueExact();
        } catch (ArithmeticException e) {
            throw ApiException.badRequest("Validation failed", List.of(key + " must be a positive integer"));
        }
    }

    // Handles POST /films/{id}/genres : give a film a genre.
    // Body: {"genre_id": 5}. Answers 201 with the film and its genres.
    public void handleFilmGenres(HttpExchange ex, long filmId) throws IOException, SQLException {
        if ("POST".equals(ex.getRequestMethod())) {
            JsonObject body = HttpUtil.parseJsonObject(ex);
            Long genreId = getLong(body, "genre_id");
            HttpUtil.sendJson(ex, 201, service.assignGenre(filmId, genreId));
        } else {
            HttpUtil.sendError(ex, 405, "Method not allowed", List.of());
        }
    }

    // Handles DELETE /films/{id}/genres/{genre_id} : take a genre off a film.
    // Answers 204: success, nothing to send back.
    public void handleFilmGenreItem(HttpExchange ex, long filmId, long genreId) throws IOException, SQLException {
        if ("DELETE".equals(ex.getRequestMethod())) {
            service.removeGenre(filmId, genreId);
            HttpUtil.sendNoContent(ex);
        } else {
            HttpUtil.sendError(ex, 405, "Method not allowed", List.of());
        }
    }

    // Reads an optional list of whole numbers, like "genre_ids": [1, 2].
    // Missing or null gives null. Anything that is not a list of whole numbers gives a 400.
    private static List<Long> getLongList(JsonObject obj, String key) {
        JsonElement el = obj.get(key);
        if (el == null || el.isJsonNull()) return null;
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

    // Reads a whole-number field as a Long. Text or decimals like 1.5 give a 400.
    private static Long getLong(JsonObject obj, String key) {
        JsonElement el = obj.get(key);
        if (el == null || el.isJsonNull()) return null;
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