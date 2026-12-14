package tech.kood.marquee.http;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import tech.kood.marquee.domain.Genre;
import tech.kood.marquee.service.ApiException;
import tech.kood.marquee.service.GenreService;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;

public final class GenreHandler {
    private final GenreService service;

    public GenreHandler(GenreService service) {
        this.service = service;
    }

    public void handleCollection(HttpExchange ex) throws IOException, SQLException {
        String method = ex.getRequestMethod();
        if ("GET".equals(method)) {
            HttpUtil.sendJson(ex, 200, service.list());
        } else if ("POST".equals(method)) {
            JsonObject body = HttpUtil.parseJsonObject(ex);
            String name = getString(body, "name");
            Genre created = service.create(name);
            HttpUtil.sendJson(ex, 201, created);
        } else {
            HttpUtil.sendError(ex, 405, "Method not allowed", List.of());
        }
    }

    public void handleItem(HttpExchange ex, long id) throws IOException, SQLException {
        if ("DELETE".equals(ex.getRequestMethod())) {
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
}
