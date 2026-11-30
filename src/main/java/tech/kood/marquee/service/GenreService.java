
package tech.kood.marquee.service;

import tech.kood.marquee.domain.Genre;
import tech.kood.marquee.repository.GenreRepository;

import java.sql.SQLException;
import java.util.List;

public final class GenreService {
    private static final int SQLITE_CONSTRAINT_UNIQUE = 2067;

    private final GenreRepository repo;

    public GenreService(GenreRepository repo) {
        this.repo = repo;
    }

    public Genre create(String name) throws SQLException {
        if (name == null || name.isBlank()) {
            throw ApiException.badRequest("Validation failed", List.of("name is required"));
        }

        String trimmed = name.trim();

        if (repo.existsByNameIgnoreCase(trimmed)) {
            throw ApiException.conflict("Genre '" + trimmed + "' already exists");
        }

        try {
            return repo.create(trimmed);
        } catch (SQLException e) {
            if (e.getErrorCode() == SQLITE_CONSTRAINT_UNIQUE) {
                throw ApiException.conflict("Genre '" + trimmed + "' already exists");
            }
            throw e;
        }
    }

    public List<Genre> list() throws SQLException {
        return repo.findAll();
    }

    public void delete(long id) throws SQLException {
        if (!repo.deleteById(id)) {
            throw ApiException.notFound("Genre not found");
        }
    }
}
