package tech.kood.marquee;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tech.kood.marquee.infrastructure.Database;
import tech.kood.marquee.repository.FilmRepository;
import tech.kood.marquee.repository.GenreRepository;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

// Proves that multi-table writes are all-or-nothing:
// when the last step fails, the earlier steps are undone.
class TransactionRollbackTest {

    @TempDir
    Path tempDir;

    private Database database;

    @BeforeEach
    void setUp() throws Exception {
        database = new Database(tempDir.resolve("rollback-test.db").toString());
        database.initialize(Path.of("sql/schema.sql"));

        // One film with one genre link and one screening
        try (Connection connection = database.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("""
                    INSERT INTO films (film_id, title, year, description, created_at)
                    VALUES (1, 'Test Film', 2025, 'Test description', '2025-01-01T10:00:00Z')
                    """);
            statement.executeUpdate("INSERT INTO genres (genre_id, name) VALUES (1, 'Drama')");
            statement.executeUpdate("INSERT INTO film_genres (film_id, genre_id) VALUES (1, 1)");
            statement.executeUpdate("""
                    INSERT INTO screenings (screening_id, film_id, venue, screening_time)
                    VALUES (1, 1, 'Main Hall', '2025-12-01T19:30:00Z')
                    """);
        }
    }

    @Test
    void failedFilmDeleteLeavesNoPartialState() throws Exception {
        // The booby trap: deleting from films always fails (the LAST step of the delete)
        runSql("""
                CREATE TRIGGER fail_film_delete BEFORE DELETE ON films
                BEGIN SELECT RAISE(ABORT, 'forced failure'); END
                """);

        FilmRepository films = new FilmRepository(database);
        assertThrows(SQLException.class, () -> films.deleteById(1));

        // The genre link and screening were removed in earlier steps.
        // They must be back, because the transaction rolled everything back.
        assertEquals(1, countRows("films"));
        assertEquals(1, countRows("film_genres"));
        assertEquals(1, countRows("screenings"));
    }

    @Test
    void failedGenreDeleteLeavesNoPartialState() throws Exception {
        // The booby trap: deleting from genres always fails (the LAST step)
        runSql("""
                CREATE TRIGGER fail_genre_delete BEFORE DELETE ON genres
                BEGIN SELECT RAISE(ABORT, 'forced failure'); END
                """);

        GenreRepository genres = new GenreRepository(database);
        assertThrows(SQLException.class, () -> genres.deleteById(1));

        // The film link was removed in step 1. It must be back.
        assertEquals(1, countRows("genres"));
        assertEquals(1, countRows("film_genres"));
    }

    private void runSql(String sql) throws Exception {
        try (Connection connection = database.getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate(sql);
        }
    }

    private int countRows(String table) throws Exception {
        // Only fixed table names used by these tests are passed in.
        try (Connection connection = database.getConnection();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM " + table)) {
            result.next();
            return result.getInt(1);
        }
    }
}