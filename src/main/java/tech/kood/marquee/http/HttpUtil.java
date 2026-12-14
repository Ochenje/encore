package tech.kood.marquee.http;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.sun.net.httpserver.HttpExchange;
import tech.kood.marquee.service.ApiException;

import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class HttpUtil {
    public static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    private HttpUtil() {}

    public static JsonObject parseJsonObject(HttpExchange exchange) throws IOException {
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        if (body.isBlank()) {
            throw ApiException.badRequest("Request body is required", List.of("body must be valid JSON"));
        }
        try {
            JsonObject obj = GSON.fromJson(body, JsonObject.class);
            if (obj == null) {
                throw ApiException.badRequest("Invalid JSON object", List.of("body must be a JSON object"));
            }
            return obj;
        } catch (JsonParseException e) {
            throw ApiException.badRequest("Malformed JSON", List.of(e.getMessage()));
        }
    }

    public static void sendJson(HttpExchange exchange, int status, Object payload) throws IOException {
        byte[] bytes = GSON.toJson(payload).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    public static void sendNoContent(HttpExchange exchange) throws IOException {
        exchange.sendResponseHeaders(204, -1);
        exchange.close();
    }

    public static void sendError(HttpExchange exchange, int status, String message, List<String> details) throws IOException {
        Map<String, Object> error = new LinkedHashMap<>();
        error.put("code", status);
        error.put("message", message);
        if (details != null && !details.isEmpty()) {
            error.put("details", details);
        }
        sendJson(exchange, status, Map.of("error", error));
    }

    public static Map<String, String> parseQuery(String rawQuery) {
        Map<String, String> params = new LinkedHashMap<>();
        if (rawQuery == null || rawQuery.isBlank()) {
            return params;
        }
        for (String pair : rawQuery.split("&")) {
            int eq = pair.indexOf('=');
            if (eq > 0) {
                String k = URLDecoder.decode(pair.substring(0, eq), StandardCharsets.UTF_8);
                String v = URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8);
                params.put(k, v);
            }
        }
        return params;
    }

    public static int parsePositiveInt(String raw, int defaultVal, String fieldName) {
        if (raw == null || raw.isBlank()) {
            return defaultVal;
        }
        try {
            int val = Integer.parseInt(raw.trim());
            if (val <= 0) {
                throw ApiException.badRequest("Validation failed", List.of(fieldName + " must be a positive integer"));
            }
            return val;
        } catch (NumberFormatException e) {
            throw ApiException.badRequest("Validation failed", List.of(fieldName + " must be a positive integer"));
        }
    }
}
