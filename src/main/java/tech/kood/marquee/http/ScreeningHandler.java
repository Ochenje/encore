
package tech.kood.marquee.http;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import tech.kood.marquee.domain.Screening;
import tech.kood.marquee.service.ApiException;
import tech.kood.marquee.service.ScreeningService;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

public final class ScreeningHandler {
    private final ScreeningService service;

    public ScreeningHandler(ScreeningService service) {
        this.service = service;
    }

    public void handleCollection(HttpExchange ex) throws IOException, SQLException {
        String method = ex.getRequestMethod();
        if ("GET".equals(method)) {
            Map<String, String> q = HttpUtil.parseQuery(ex.getRequestURI().getRawQuery());
            int page = HttpUtil.parsePositiveInt(q.get("page"), 1, "page");
            int perPage = HttpUtil.parsePositiveInt(q.get("per_page"), ScreeningService.DEFAULT_PER_PAGE, "per_page");

            if (perPage > ScreeningService.MAX_PER_PAGE) {
                throw ApiException.badRequest("Validation failed",
                        List.of("per_page must be between 1 and " + ScreeningService.MAX_PER_PAGE));
            }

            Long filmId = q.containsKey("film") ? (long) HttpUtil.parsePositiveInt(q.get("film"), 0, "film") : null;
            HttpUtil.sendJson(ex, 200, service.list(filmId, q.get("venue"), q.get("date"), page, perPage));
        } else if ("POST".equals(method)) {
            JsonObject body = HttpUtil.parseJsonObject(ex);
            Long filmId = getLong(body, "film_id");
            String venue = getString(body, "venue");
            String time = getString(body, "screening_time");
            Screening created = service.create(filmId, venue, time);
            HttpUtil.sendJson(ex, 201, created);
        } else {
            HttpUtil.sendError(ex, 405, "Method not allowed", List.of());
        }
    }

    public void handleItem(HttpExchange ex, long id) throws IOException, SQLException {
        String method = ex.getRequestMethod();
        if ("GET".equals(method)) {
            HttpUtil.sendJson(ex, 200, service.getById(id));
        } else if ("PUT".equals(method)) {
            JsonObject body = HttpUtil.parseJsonObject(ex);
            Long filmId = getLong(body, "film_id");
            String venue = getString(body, "venue");
            String time = getString(body, "screening_time");
            HttpUtil.sendJson(ex, 200, service.update(id, filmId, venue, time));
        } else if ("DELETE".equals(method)) {
            service.delete(id);
            HttpUtil.sendNoContent(ex);
        } else {
            HttpUtil.sendError(ex, 405, "Method not allowed", List.of());
        }
    }

    private static String getString(JsonObject obj, String key) {
        JsonElement el = obj.get(key);
        if (el == null || el.isJsonNull()) return null;
        if (!el.isJsonPrimitive() || !el.getAsJsonPrimitive().isString()) {
            throw ApiException.badRequest("Validation failed", List.of(key + " must be a string"));
        }
        return el.getAsString();
    }

    private static Long getLong(JsonObject obj, String key) {
        JsonElement el = obj.get(key);
        if (el == null || el.isJsonNull()) return null;
        if (!el.isJsonPrimitive() || !el.getAsJsonPrimitive().isNumber()) {
            throw ApiException.badRequest("Validation failed", List.of(key + " must be a positive integer"));
        }
        try {
            return el.getAsBigDecimal().longValueExact();
        } catch (ArithmeticException | NumberFormatException e) {
            throw ApiException.badRequest("Validation failed", List.of(key + " must be a positive integer"));
        }
    }
}
