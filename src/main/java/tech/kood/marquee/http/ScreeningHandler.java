package tech.kood.marquee.http;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import tech.kood.marquee.domain.Screening;
import tech.kood.marquee.service.ApiException;
import tech.kood.marquee.service.FilmService;
import tech.kood.marquee.service.ScreeningService;
import java.io.IOException;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
public final class ScreeningHandler {
private final ScreeningService service;
private final FilmService filmService;
private final TemplateRenderer renderer;
public ScreeningHandler(ScreeningService service) {
this(service, null, null);
}
public ScreeningHandler(ScreeningService service, FilmService filmService, TemplateRenderer renderer) {
this.service = service;
this.filmService = filmService;
this.renderer = renderer;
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
String filmRaw = q.get("film");
Long filmId = (filmRaw != null && !filmRaw.isBlank())
? (long) HttpUtil.parsePositiveInt(filmRaw, 0, "film")
: null;
String venue = q.get("venue");
String date = q.get("date");
Map<String, Object> result = service.list(filmId, venue, date, page, perPage);
if (renderer != null && ContentNegotiation.resolveFormat(ex) == ContentNegotiation.Format.HTML) {
Map<String, Object> model = new LinkedHashMap<>(result);
Object allFilms = (filmService != null)
? filmService.list(null, null, null, 1, FilmService.MAX_PER_PAGE).get("films")
: List.of();
model.put("films", allFilms);
model.put("selectedFilm", filmId != null ? String.valueOf(filmId) : "");
model.put("selectedVenue", venue != null ? venue : "");
model.put("selectedDate", date != null ? date : "");
renderer.render(ex, 200, "screenings.ftlh", model);
return;
}
HttpUtil.sendJson(ex, 200, result);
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
if (el == null || el.isJsonNull()) {
return null;
}
if (!el.isJsonPrimitive() || !el.getAsJsonPrimitive().isString()) {
throw ApiException.badRequest("Validation failed", List.of(key + " must be a string"));
}
return el.getAsString();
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
} catch (ArithmeticException | NumberFormatException e) {
throw ApiException.badRequest("Validation failed", List.of(key + " must be a positive integer"));
}
}
}
