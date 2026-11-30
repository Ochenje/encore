package tech.kood.marquee.service;

import tech.kood.marquee.domain.Film;
import tech.kood.marquee.repository.FilmRepository;

import java.sql.SQLException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

public final class FilmService {
    // Same page-size rules as ScreeningService, so the two endpoints behave alike
    public static final int DEFAULT_PER_PAGE = 20;
    public static final int MAX_PER_PAGE = 100;

    private final FilmRepository repo;

    // The pantry keeper is handed in when the chef is created
    public FilmService(FilmRepository repo) {
        this.repo = repo;
    }

    // The old way still works: a film with no genres
    public Film create(String title, Integer year, String description) throws SQLException {
        return create(title, year, description, null);
    }

    // Create a film, optionally with genres. Check the order, stamp the time,
    // then pass it to the pantry. With genres, the film and its links are saved
    // as ONE transaction: all of it works, or none of it does.
    public Film create(String title, Integer year, String description,
                       List<Long> genreIds) throws SQLException {
        validateFields(title, year);
        List<Long> cleanGenreIds = validateGenreIds(genreIds);
        // created_at is made here by the server. The client can never set it.
        String createdAt = Instant.now().truncatedTo(ChronoUnit.SECONDS).toString();
        String cleanDescription = (description == null) ? null : description.trim();
        if (cleanGenreIds.isEmpty()) {
            return repo.create(title.trim(), year, cleanDescription, createdAt);
        }
        return repo.createWithGenres(title.trim(), year, cleanDescription, createdAt, cleanGenreIds);
    }

    // Checks the genre list. No list means no genres.
    // 400 for a bad id, 404 for a genre that does not exist.
    // The same genre listed twice is counted once.
    private List<Long> validateGenreIds(List<Long> genreIds) throws SQLException {
        if (genreIds == null) {
            return List.of();
        }
        List<Long> unique = new ArrayList<>();
        for (Long id : genreIds) {
            if (id == null || id <= 0) {
                throw ApiException.badRequest("Validation failed",
                        List.of("genre_ids must contain only positive integers"));
            }
            if (!unique.contains(id)) {
                unique.add(id);
            }
        }
        for (Long id : unique) {
            if (!repo.genreExists(id)) {
                throw ApiException.notFound("Genre not found");
            }
        }
        return unique;
    }

    // Get one film, or throw a 404 if there is none with this id
    public Film getById(long id) throws SQLException {
        return repo.findById(id).orElseThrow(() -> ApiException.notFound("Film not found"));
    }

    // Delete one film (its screenings and genre links go too), or 404 if it is not there
    public void delete(long id) throws SQLException {
        if (!repo.deleteById(id)) {
            throw ApiException.notFound("Film not found");
        }
    }

    // Collects EVERY problem into one list, so the client sees them all at once.
    // This produces the "details" array of the error envelope.
    private void validateFields(String title, Integer year) {
        List<String> errors = new ArrayList<>();
        if (title == null || title.isBlank()) {
            errors.add("title is required");
        }
        if (year == null || year <= 0) {
            errors.add("year must be a positive integer");
        }
        if (!errors.isEmpty()) {
            throw ApiException.badRequest("Validation failed", errors);
        }
    }

    // List one page of films. Builds the response shape from the brief:
    // page, per_page, total, films. An empty match is fine: 200 with an empty list.
    public Map<String, Object> list(String genre, Integer year, String title,
                                    int page, int perPage) throws SQLException {
        if (perPage > MAX_PER_PAGE) {
            throw ApiException.badRequest("Validation failed",
                    List.of("per_page must not exceed " + MAX_PER_PAGE));
        }
        long total = repo.countFiltered(genre, year, title);
        List<Film> films = repo.findFiltered(genre, year, title, page, perPage);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("page", page);
        result.put("per_page", perPage);
        result.put("total", total);
        result.put("films", films);
        return result;
    }

    // Update a film. All three mutable fields are required (400 if one is missing).
    // Returns 404 if no film has this id.
    public Film update(long id, String title, Integer year, String description) throws SQLException {
        List<String> errors = new ArrayList<>();
        if (title == null || title.isBlank()) {
            errors.add("title is required");
        }
        if (year == null || year <= 0) {
            errors.add("year must be a positive integer");
        }
        if (description == null) {
            errors.add("description is required");
        }
        if (!errors.isEmpty()) {
            throw ApiException.badRequest("Validation failed", errors);
        }
        return repo.update(id, title.trim(), year, description.trim())
                .orElseThrow(() -> ApiException.notFound("Film not found"));
    }

    // Give a film a genre. 400 for a bad genre_id, 404 for a missing film or genre,
    // 409 if the film already has that genre. Returns the film with its genres.
    public Film assignGenre(long filmId, Long genreId) throws SQLException {
        if (genreId == null || genreId <= 0) {
            throw ApiException.badRequest("Validation failed",
                    List.of("genre_id must be a positive integer"));
        }
        if (!repo.filmExists(filmId)) {
            throw ApiException.notFound("Film not found");
        }
        if (!repo.genreExists(genreId)) {
            throw ApiException.notFound("Genre not found");
        }
        if (repo.hasGenre(filmId, genreId)) {
            throw ApiException.conflict("Film already has this genre");
        }
        repo.assignGenre(filmId, genreId);
        return getById(filmId);
    }

    // Take a genre off a film. 404 if the film is missing or does not have that genre.
    public void removeGenre(long filmId, long genreId) throws SQLException {
        if (!repo.filmExists(filmId)) {
            throw ApiException.notFound("Film not found");
        }
        if (!repo.removeGenre(filmId, genreId)) {
            throw ApiException.notFound("Film does not have this genre");
        }
    }
}