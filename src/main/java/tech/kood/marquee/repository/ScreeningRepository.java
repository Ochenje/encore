package tech.kood.marquee.repository;

import tech.kood.marquee.domain.Screening;
import tech.kood.marquee.infrastructure.Database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class ScreeningRepository {
    private final Database db;

    public ScreeningRepository(Database db) {
        this.db = db;
    }

    public boolean filmExists(long filmId) throws SQLException {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT 1 FROM films WHERE film_id = ?")) {
            ps.setLong(1, filmId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public Screening create(long filmId, String venue, String screeningTime) throws SQLException {
        long id;
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "INSERT INTO screenings (film_id, venue, screening_time) VALUES (?, ?, ?)",
                     Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, filmId);
            ps.setString(2, venue);
            ps.setString(3, screeningTime);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                id = keys.getLong(1);
            }
        }
        return findById(id).orElseThrow();
    }

    public Optional<Screening> findById(long id) throws SQLException {
        String sql = "SELECT s.screening_id, s.film_id, f.title AS film_title, s.venue, s.screening_time " +
                     "FROM screenings s JOIN films f ON s.film_id = f.film_id WHERE s.screening_id = ?";
        try (Connection conn = db.getConnection(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        }
    }

    public long countFiltered(Long filmId, String venue, String date) throws SQLException {
        StringBuilder sql = new StringBuilder("SELECT COUNT(*) FROM screenings s ");
        List<Object> params = new ArrayList<>();
        appendFilters(sql, params, filmId, venue, date);
        try (Connection conn = db.getConnection(); PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }

    public List<Screening> findFiltered(Long filmId, String venue, String date, int page, int perPage) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT s.screening_id, s.film_id, f.title AS film_title, s.venue, s.screening_time " +
                "FROM screenings s JOIN films f ON s.film_id = f.film_id ");
        List<Object> params = new ArrayList<>();
        appendFilters(sql, params, filmId, venue, date);
        sql.append(" ORDER BY s.screening_id ASC LIMIT ? OFFSET ?");
        params.add(perPage);
        params.add((long) (page - 1) * perPage);

        List<Screening> list = new ArrayList<>();
        try (Connection conn = db.getConnection(); PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        }
        return list;
    }

    public Optional<Screening> update(long id, long filmId, String venue, String screeningTime) throws SQLException {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement(
                     "UPDATE screenings SET film_id = ?, venue = ?, screening_time = ? WHERE screening_id = ?")) {
            ps.setLong(1, filmId);
            ps.setString(2, venue);
            ps.setString(3, screeningTime);
            ps.setLong(4, id);
            if (ps.executeUpdate() == 0) {
                return Optional.empty();
            }
        }
        return findById(id);
    }

    public boolean deleteById(long id) throws SQLException {
        try (Connection conn = db.getConnection();
             PreparedStatement ps = conn.prepareStatement("DELETE FROM screenings WHERE screening_id = ?")) {
            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        }
    }

    private Screening mapRow(ResultSet rs) throws SQLException {
        return new Screening(
                rs.getLong("screening_id"),
                rs.getLong("film_id"),
                rs.getString("film_title"),
                rs.getString("venue"),
                rs.getString("screening_time"));
    }

    private void appendFilters(StringBuilder sql, List<Object> params, Long filmId, String venue, String date) {
        List<String> clauses = new ArrayList<>();
        if (filmId != null) {
            clauses.add("s.film_id = ?");
            params.add(filmId);
        }
        if (venue != null && !venue.isBlank()) {
            clauses.add("LOWER(s.venue) LIKE LOWER(?)");
            params.add("%" + venue.trim() + "%");
        }
        if (date != null && !date.isBlank()) {
            clauses.add("s.screening_time LIKE ?");
            params.add(date.trim() + "%");
        }
        if (!clauses.isEmpty()) {
            sql.append("WHERE ").append(String.join(" AND ", clauses));
        }
    }

    private void bind(PreparedStatement ps, List<Object> params) throws SQLException {
        for (int i = 0; i < params.size(); i++) {
            ps.setObject(i + 1, params.get(i));
        }
    }
}
