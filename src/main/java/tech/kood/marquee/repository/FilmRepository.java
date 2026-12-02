package tech.kood.marquee.repository;

import tech.kood.marquee.domain.Film;
import tech.kood.marquee.domain.Genre;
import tech.kood.marquee.infrastructure.Database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class FilmRepository {
    private final Database db;

    // The database "door" is handed in when this class is created
    public FilmRepository(Database db) {
        this.db = db;
    }

    // Trip one: fetch the film's own card.
    // Returns Optional.empty() when no film has this id.
    public Optional<Film> findById(long id) throws SQLException {
        String sql = "SELECT film_id, title, year, description, created_at FROM films WHERE film_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id); // fill the ? slot with the id we were asked for
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty(); // nothing found
                }
                // Trip two: fetch the genres that belong to this film
                List<Genre> genres = findGenresForFilm(conn, id);
                return Optional.of(new Film(
                        rs.getLong("film_id"),
                        rs.getString("title"),
                        rs.getInt("year"),
                        rs.getString("description"),
                        rs.getString("created_at"),
                        genres));
            }
        }
    }

    // Trip two: look up the genres linked to one film.
    // The JOIN follows the notes in film_genres over to the genre cards.
    // It reuses the connection from trip one, so no new connection is opened.
    private List<Genre> findGenresForFilm(Connection conn, long filmId) throws SQLException {
        String sql = "SELECT g.genre_id, g.name FROM genres g "
                + "JOIN film_genres fg ON g.genre_id = fg.genre_id "
                + "WHERE fg.film_id = ? ORDER BY g.genre_id ASC";
        List<Genre> genres = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, filmId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    genres.add(new Genre(rs.getLong("genre_id"), rs.getString("name")));
                }
            }
        }
        return genres;
    }

    // Adds a new film card and returns the finished film.
    // created_at is passed in by the service, not made up here.
    public Film create(String title, int year, String description, String createdAt) throws SQLException {
        String sql = "INSERT INTO films (title, year, description, created_at) VALUES (?, ?, ?, ?)";
        long newId;
        try (Connection conn = db.getConnection();
             // RETURN_GENERATED_KEYS lets us ask which number the database gave the card
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, title);
            ps.setInt(2, year);
            ps.setString(3, description); // can be null, since description is optional
            ps.setString(4, createdAt);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                newId = keys.getLong(1);
            }
        }
        // Read the finished card back, so the answer is complete (genres is an empty list)
        return findById(newId).orElseThrow();
    }

    // Adds a film AND links all its genres as ONE transaction.
    // If any step fails (for example a genre that does not exist),
    // everything is undone and no film is left behind.
    public Film createWithGenres(String title, int year, String description,
                                 String createdAt, List<Long> genreIds) throws SQLException {
        long newId = db.inTransaction(conn -> {
            long id;
            // Step 1: add the film itself
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO films (title, year, description, created_at) VALUES (?, ?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, title);
                ps.setInt(2, year);
                ps.setString(3, description); // can be null
                ps.setString(4, createdAt);
                ps.executeUpdate();
                try (ResultSet keys = ps.getGeneratedKeys()) {
                    keys.next();
                    id = keys.getLong(1);
                }
            }
            // Step 2: link each genre to the new film
            for (Long genreId : genreIds) {
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO film_genres (film_id, genre_id) VALUES (?, ?)")) {
                    ps.setLong(1, id);
                    ps.setLong(2, genreId);
                    ps.executeUpdate();
                }
            }
            return id;
        });
        // The transaction is finished and saved, so now read the full film back
        return findById(newId).orElseThrow();
    }
    // Deletes one film and everything that belongs to it, as ONE transaction.
    // If any step fails, all steps are undone and the film stays exactly as it was.
    // Returns true if a film was deleted, false if the id did not exist.
    public boolean deleteById(long id) throws SQLException {
        return db.inTransaction(conn -> {
            // Step 1: remove the film's genre links
            try (PreparedStatement ps = conn.prepareStatement(
                    "DELETE FROM film_genres WHERE film_id = ?")) {
                ps.setLong(1, id);
                ps.executeUpdate();
            }
            // Step 2: remove the film's screenings
            try (PreparedStatement ps = conn.prepareStatement(
                    "DELETE FROM screenings WHERE film_id = ?")) {
                ps.setLong(1, id);
                ps.executeUpdate();
            }
            // Step 3: remove the film itself
            try (PreparedStatement ps = conn.prepareStatement(
                    "DELETE FROM films WHERE film_id = ?")) {
                ps.setLong(1, id);
                return ps.executeUpdate() > 0; // 0 rows means no such film
            }
        });
    }

    // Changes the title, year and description of an existing film.
    // The id and created_at stay as they were.
    // Returns the updated film, or Optional.empty() if no film has this id.
    public Optional<Film> update(long id, String title, int year, String description) throws SQLException {
        String sql = "UPDATE films SET title = ?, year = ?, description = ? WHERE film_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, title);
            ps.setInt(2, year);
            ps.setString(3, description); // can be null, since description is optional
            ps.setLong(4, id);
            if (ps.executeUpdate() == 0) {
                return Optional.empty(); // no film had this id
            }
        }
        // Read the updated card back so the answer includes its genres
        return findById(id);
    }

    // Builds the WHERE part from only the filters the caller supplied.
    // Used by both the count and the list, so the two always agree.
    private void appendFilters(StringBuilder sql, List<Object> params,
                               String genre, Integer year, String title) {
        List<String> clauses = new ArrayList<>();
        if (genre != null && !genre.isBlank()) {
            // The doorman check: is there a film_genres note linking this film
            // to a genre with this name? (ignoring upper/lower case)
            clauses.add("EXISTS (SELECT 1 FROM film_genres fg "
                    + "JOIN genres g ON g.genre_id = fg.genre_id "
                    + "WHERE fg.film_id = f.film_id AND LOWER(g.name) = LOWER(?))");
            params.add(genre.trim());
        }
        if (year != null) {
            clauses.add("f.year = ?");
            params.add(year);
        }
        if (title != null && !title.isBlank()) {
            // The % signs mean "anything before or after", so "dune" finds "Dune"
            clauses.add("LOWER(f.title) LIKE LOWER(?)");
            params.add("%" + title.trim() + "%");
        }
        if (!clauses.isEmpty()) {
            sql.append("WHERE ").append(String.join(" AND ", clauses));
        }
    }

    // Fills the ? slots in order. Values go in the slots, never into the SQL text.
    private void bind(PreparedStatement ps, List<Object> params) throws SQLException {
        for (int i = 0; i < params.size(); i++) {
            ps.setObject(i + 1, params.get(i));
        }
    }

    // How many films match these filters? (becomes "total" in the response)
    public long countFiltered(String genre, Integer year, String title) throws SQLException {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM films f ");
        List<Object> params = new ArrayList<>();
        appendFilters(sql, params, genre, year, title);
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }

    // Returns one page of films that match the filters.
    // Descriptions are left out (null) in list results, as the brief requires.
    public List<Film> findFiltered(String genre, Integer year, String title,
                                   int page, int perPage) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT f.film_id, f.title, f.year, f.created_at FROM films f ");
        List<Object> params = new ArrayList<>();
        appendFilters(sql, params, genre, year, title);
        // Sort by id so pages never overlap; LIMIT = page size, OFFSET = how many to skip
        sql.append(" ORDER BY f.film_id ASC LIMIT ? OFFSET ?");
        params.add(perPage);
        params.add((long) (page - 1) * perPage); // (long) stops a huge page from overflowing

        List<Film> films = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            bind(ps, params);
            // First, read the whole page of films (genres are added in the next loop)
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    films.add(new Film(
                            rs.getLong("film_id"),
                            rs.getString("title"),
                            rs.getInt("year"),
                            null, // no description in list results
                            rs.getString("created_at"),
                            List.of()));
                }
            }
            // Then, give every film its genres
            List<Film> result = new ArrayList<>();
            for (Film f : films) {
                result.add(new Film(f.film_id(), f.title(), f.year(), null,
                        f.created_at(), findGenresForFilm(conn, f.film_id())));
            }
            return result;
        }
    }

    // Yes/no question 1: is there a film with this id?
    public boolean filmExists(long filmId) throws SQLException {
        return exists("SELECT 1 FROM films WHERE film_id = ?", filmId);
    }

    // Yes/no question 2: is there a genre with this id?
    public boolean genreExists(long genreId) throws SQLException {
        return exists("SELECT 1 FROM genres WHERE genre_id = ?", genreId);
    }

    // Yes/no question 3: does this film already have this genre?
    public boolean hasGenre(long filmId, long genreId) throws SQLException {
        String sql = "SELECT 1 FROM film_genres WHERE film_id = ? AND genre_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, filmId);
            ps.setLong(2, genreId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    // Writes the note "this film has this genre".
    public void assignGenre(long filmId, long genreId) throws SQLException {
        String sql = "INSERT INTO film_genres (film_id, genre_id) VALUES (?, ?)";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, filmId);
            ps.setLong(2, genreId);
            ps.executeUpdate();
        }
    }

    // Throws the note away. Returns true if a note was removed,
    // false if the film did not have that genre.
    public boolean removeGenre(long filmId, long genreId) throws SQLException {
        String sql = "DELETE FROM film_genres WHERE film_id = ? AND genre_id = ?";
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, filmId);
            ps.setLong(2, genreId);
            return ps.executeUpdate() > 0;
        }
    }

    // Small helper shared by the two "does it exist" questions above.
    private boolean exists(String sql, long id) throws SQLException {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }
}