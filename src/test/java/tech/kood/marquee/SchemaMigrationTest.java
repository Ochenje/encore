package tech.kood.marquee;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tech.kood.marquee.infrastructure.Database;
import tech.kood.marquee.infrastructure.MigrationRunner;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SchemaMigrationTest {

    @TempDir
    Path tempDir;

    @Test
    void evolutionMigrationPreservesExistingDataAndEnablesNewColumn() throws Exception {
        Database database = new Database(tempDir.resolve("migration-evolution.db").toString());
        MigrationRunner runner = new MigrationRunner(database);

        Path initialDir = tempDir.resolve("initial-migrations");
        Files.createDirectories(initialDir);
        for (String name : List.of(
                "001_create_films.sql",
                "002_create_genres.sql",
                "003_create_film_genres.sql",
                "004_create_screenings.sql")) {
            Files.copy(Path.of("migrations").resolve(name), initialDir.resolve(name));
        }

        List<String> firstRun = runner.migrate(initialDir);
        assertEquals(4, firstRun.size());

        try (Connection conn = database.getConnection();
             Statement stmt = conn.createStatement()) {
            stmt.executeUpdate("""
                    INSERT INTO films (film_id, title, year, description, created_at)
                    VALUES (1, 'The Invisible Fight', 2023, 'Heavy metal kung fu', '2025-09-15T10:30:00Z')
                    """);
            stmt.executeUpdate("INSERT INTO genres (genre_id, name) VALUES (1, 'Action')");
            stmt.executeUpdate("INSERT INTO film_genres (film_id, genre_id) VALUES (1, 1)");
            stmt.executeUpdate("""
                    INSERT INTO screenings (screening_id, film_id, venue, screening_time)
                    VALUES (1, 1, 'Main Hall', '2025-10-03T19:30:00Z')
                    """);
        }

        List<String> evolutionRun = runner.migrate(Path.of("migrations"));
        assertEquals(List.of("005_add_runtime_minutes_to_films.sql"), evolutionRun);
        assertTrue(runner.migrate(Path.of("migrations")).isEmpty());

        try (Connection conn = database.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT title, year, runtime_minutes FROM films WHERE film_id = 1")) {
assertTrue(rs.next());
assertEquals("The Invisible Fight", rs.getString("title"));
assertEquals(2023, rs.getInt("year"));
assertNull(rs.getObject("runtime_minutes"));
}
try (Connection conn = database.getConnection();
PreparedStatement ps = conn.prepareStatement(
"INSERT INTO films (title, year, description, created_at, runtime_minutes) VALUES (?, ?, ?, ?, ?)")) {
ps.setString(1, "Stalker");
ps.setInt(2, 1979);
ps.setString(3, "Zone expedition");
ps.setString(4, "2025-09-15T10:32:00Z");
ps.setInt(5, 162);
assertEquals(1, ps.executeUpdate());
}
try (Connection conn = database.getConnection();
PreparedStatement ps = conn.prepareStatement(
"INSERT INTO films (title, year, description, created_at, runtime_minutes) VALUES (?, ?, ?, ?, ?)")) {
ps.setString(1, "Invalid Runtime Film");
ps.setInt(2, 2025);
ps.setString(3, "Should fail check");
ps.setString(4, "2025-09-15T10:35:00Z");
ps.setInt(5, -10);
assertThrows(SQLException.class, ps::executeUpdate);
}
}
}
