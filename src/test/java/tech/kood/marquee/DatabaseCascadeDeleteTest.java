
package tech.kood.marquee;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tech.kood.marquee.infrastructure.Database;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DatabaseCascadeDeleteTest {

    @TempDir
    Path tempDir;

    private Database database;

    @BeforeEach
    void setUp() throws Exception {
        database = new Database(
                tempDir.resolve("cascade-test.db").toString());

        database.initialize(Path.of("sql/schema.sql"));

        try (Connection connection = database.getConnection();
             Statement statement = connection.createStatement()) {

            statement.executeUpdate("""
                    INSERT INTO films
                    (film_id, title, year, description, created_at)
                    VALUES
                    (1, 'Test Film', 2025, 'Test description',
                     '2025-01-01T10:00:00Z')
                    """);

            statement.executeUpdate("""
                    INSERT INTO genres (genre_id, name)
                    VALUES (1, 'Drama')
                    """);

            statement.executeUpdate("""
                    INSERT INTO film_genres (film_id, genre_id)
                    VALUES (1, 1)
                    """);

            statement.executeUpdate("""
                    INSERT INTO screenings
                    (screening_id, film_id, venue, screening_time)
                    VALUES
                    (1, 1, 'Main Hall', '2025-12-01T19:30:00Z')
                    """);
        }
    }

    @Test
    void deletingFilmDeletesItsScreeningsAndGenreAssociations()
            throws Exception {

        try (Connection connection = database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(
                             "DELETE FROM films WHERE film_id = ?")) {

            statement.setLong(1, 1);
            assertEquals(1, statement.executeUpdate());
        }

        assertEquals(0, countRows("films"));
        assertEquals(0, countRows("screenings"));
        assertEquals(0, countRows("film_genres"));

        // The genre itself should remain.
        assertEquals(1, countRows("genres"));
    }

    @Test
    void deletingGenreDeletesItsFilmAssociations()
            throws Exception {

        try (Connection connection = database.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(
                             "DELETE FROM genres WHERE genre_id = ?")) {

            statement.setLong(1, 1);
            assertEquals(1, statement.executeUpdate());
        }

        assertEquals(1, countRows("films"));
        assertEquals(1, countRows("screenings"));
        assertEquals(0, countRows("film_genres"));

        // The film itself should remain.
    }

    private int countRows(String table) throws Exception {
        // Only fixed table names used by these tests are accepted.
        try (Connection connection = database.getConnection();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(
                     "SELECT COUNT(*) FROM " + table)) {

            result.next();
            return result.getInt(1);
        }
    }
}
