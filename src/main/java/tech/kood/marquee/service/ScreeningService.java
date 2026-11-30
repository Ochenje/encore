
package tech.kood.marquee.service;

import tech.kood.marquee.domain.Screening;
import tech.kood.marquee.repository.ScreeningRepository;

import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ScreeningService {
    public static final int DEFAULT_PER_PAGE = 20;
    public static final int MAX_PER_PAGE = 100;

    private final ScreeningRepository screeningRepo;

    public ScreeningService(ScreeningRepository screeningRepo) {
        this.screeningRepo = screeningRepo;
    }

    public Screening create(Long filmId, String venue, String screeningTime) throws SQLException {
        validateFields(filmId, venue, screeningTime);

        if (!screeningRepo.filmExists(filmId)) {
            throw ApiException.notFound("Film not found");
        }

        return screeningRepo.create(filmId, venue.trim(), screeningTime.trim());
    }

    public Screening getById(long id) throws SQLException {
        return screeningRepo.findById(id)
                .orElseThrow(() -> ApiException.notFound("Screening not found"));
    }

    public Map<String, Object> list(Long filmId, String venue, String date, int page, int perPage)
            throws SQLException {

        if (page <= 0) {
            throw ApiException.badRequest("Validation failed",
                    List.of("page must be a positive integer"));
        }

        if (perPage <= 0 || perPage > MAX_PER_PAGE) {
            throw ApiException.badRequest("Validation failed",
                    List.of("per_page must be between 1 and " + MAX_PER_PAGE));
        }

        long offset = (long) (page - 1) * perPage;

        if (offset > Integer.MAX_VALUE) {
            throw ApiException.badRequest("Validation failed",
                    List.of("page is too large"));
        }

        long total = screeningRepo.countFiltered(filmId, venue, date);
        List<Screening> screenings =
                screeningRepo.findFiltered(filmId, venue, date, page, perPage);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("page", page);
        result.put("per_page", perPage);
        result.put("total", total);
        result.put("screenings", screenings);

        return result;
    }

    public Screening update(long id, Long filmId, String venue, String screeningTime)
            throws SQLException {

        validateFields(filmId, venue, screeningTime);

        if (!screeningRepo.filmExists(filmId)) {
            throw ApiException.notFound("Film not found");
        }

        return screeningRepo.update(id, filmId, venue.trim(), screeningTime.trim())
                .orElseThrow(() -> ApiException.notFound("Screening not found"));
    }

    public void delete(long id) throws SQLException {
        if (!screeningRepo.deleteById(id)) {
            throw ApiException.notFound("Screening not found");
        }
    }

    private static void validateFields(Long filmId, String venue, String screeningTime) {
        List<String> errors = new ArrayList<>();

        if (filmId == null || filmId <= 0) {
            errors.add("film_id must be a positive integer");
        }

        if (venue == null || venue.isBlank()) {
            errors.add("venue is required");
        }

        if (screeningTime == null || screeningTime.isBlank()) {
            errors.add("screening_time is required");
        } else if (!isValidIsoTimestamp(screeningTime.trim())) {
            errors.add("screening_time must be a valid ISO-8601 timestamp (e.g. 2025-10-03T19:30:00Z)");
        }

        if (!errors.isEmpty()) {
            throw ApiException.badRequest("Validation failed", errors);
        }
    }

    private static boolean isValidIsoTimestamp(String value) {
        try {
            OffsetDateTime.parse(value);
            return true;
        } catch (DateTimeParseException e) {
            return false;
        }
    }
}
