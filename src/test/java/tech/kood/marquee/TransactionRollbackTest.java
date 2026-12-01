package tech.kood.marquee;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tech.kood.marquee.infrastructure.Database;
import tech.kood.marquee.repository.FilmRepository;
import tech.kood.marquee.repository.GenreRepository;
import java.util.List;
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

    @Test
    void failedCreateWithGenresLeavesNoFilmBehind() throws Exception {
        FilmRepository films = new FilmRepository(database);

        // Genre 1 exists, but genre 999 does not, so the second link fails
        assertThrows(SQLException.class, () ->
                films.createWithGenres("Doomed Film", 2026, null,
                        "2026-01-01T10:00:00Z", List.of(1L, 999L)));

        // Only the film from setUp may exist. The doomed film was rolled back.
        assertEquals(1, countRows("films"));
        // And the one link from setUp is the only one, so the first new link was undone too
        assertEquals(1, countRows("film_genres"));
    }

    @Test
    void createWithGenresSavesFilmAndLinks() throws Exception {
        FilmRepository films = new FilmRepository(database);

        films.createWithGenres("Good Film", 2026, null,
                "2026-01-01T10:00:00Z", List.of(1L));

        assertEquals(2, countRows("films"));
        assertEquals(2, countRows("film_genres"));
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