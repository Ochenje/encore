package tech.kood.marquee.repository;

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

public final class GenreRepository {
    private final Database db;

    public GenreRepository(Database db) {
        this.db = db;
    }

    public boolean existsByNameIgnoreCase(String name) throws SQLException {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT 1 FROM genres WHERE LOWER(name) = LOWER(?)")) {
            ps.setString(1, name);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public Genre create(String name) throws SQLException {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "INSERT INTO genres (name) VALUES (?)", Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, name);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return new Genre(keys.getLong(1), name);
            }
        }
    }

    public List<Genre> findAll() throws SQLException {
        List<Genre> list = new ArrayList<>();
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT genre_id, name FROM genres ORDER BY genre_id ASC");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(new Genre(rs.getLong("genre_id"), rs.getString("name")));
            }
        }
        return list;
    }

    public Optional<Genre> findById(long id) throws SQLException {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT genre_id, name FROM genres WHERE genre_id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next()
                        ? Optional.of(new Genre(rs.getLong("genre_id"), rs.getString("name")))
                        : Optional.empty();
            }
        }
    }

    // Deletes one genre and its links to films, as ONE transaction.
    // If any step fails, both steps are undone.
    // Returns true if a genre was deleted, false if the id did not exist.
    public boolean deleteById(long id) throws SQLException {
        return db.inTransaction(conn -> {
            // Step 1: remove the links between this genre and its films
            try (PreparedStatement ps = conn.prepareStatement(
                    "DELETE FROM film_genres WHERE genre_id = ?")) {
                ps.setLong(1, id);
                ps.executeUpdate();
            }
            // Step 2: remove the genre itself
            try (PreparedStatement ps = conn.prepareStatement(
                    "DELETE FROM genres WHERE genre_id = ?")) {
                ps.setLong(1, id);
                return ps.executeUpdate() > 0; // 0 rows means no such genre
            }
        });
    }
}
