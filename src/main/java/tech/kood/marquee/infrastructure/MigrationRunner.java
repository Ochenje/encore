package tech.kood.marquee.infrastructure;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

public final class MigrationRunner {
    private final Database database;

    public MigrationRunner(Database database) {
        this.database = database;
    }

    public List<String> migrate(Path migrationsDir) throws SQLException, IOException {
        if (!Files.isDirectory(migrationsDir)) {
            throw new IOException("Migrations directory not found: " + migrationsDir);
        }

        List<Path> migrationFiles;
        try (Stream<Path> stream = Files.list(migrationsDir)) {
            migrationFiles = stream
                    .filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().endsWith(".sql"))
                    .sorted(Comparator.comparing(p -> p.getFileName().toString()))
                    .toList();
        }

        List<String> newlyApplied = new ArrayList<>();

        try (Connection conn = database.getConnection()) {
            ensureTrackingTable(conn);
            Set<String> alreadyApplied = loadAppliedVersions(conn);

            for (Path file : migrationFiles) {
                String filename = file.getFileName().toString();
                if (alreadyApplied.contains(filename)) {
                    continue;
                }

                String sql = Files.readString(file, StandardCharsets.UTF_8);
                conn.setAutoCommit(false);
                try {
                    try (Statement stmt = conn.createStatement()) {
                        for (String rawStatement : sql.split(";")) {
                            String trimmed = rawStatement.trim();
                            if (!trimmed.isEmpty()) {
                                stmt.execute(trimmed);
                            }
                        }
                    }
                    recordApplied(conn, filename);
                    conn.commit();
                    newlyApplied.add(filename);
                } catch (SQLException | RuntimeException e) {
                    conn.rollback();
                    throw e;
                } finally {
                    conn.setAutoCommit(true);
                }
            }
        }

        return newlyApplied;
    }

    private static void ensureTrackingTable(Connection conn) throws SQLException {
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS schema_migrations (
                        version    TEXT PRIMARY KEY,
                        applied_at TEXT NOT NULL
                    )
                    """);
        }
    }

    private static Set<String> loadAppliedVersions(Connection conn) throws SQLException {
        Set<String> applied = new HashSet<>();
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT version FROM schema_migrations")) {
            while (rs.next()) {
                applied.add(rs.getString("version"));
            }
        }
        return applied;
    }

    private static void recordApplied(Connection conn, String version) throws SQLException {
        String appliedAt = Instant.now().truncatedTo(ChronoUnit.SECONDS).toString();
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO schema_migrations (version, applied_at) VALUES (?, ?)")) {
            ps.setString(1, version);
            ps.setString(2, appliedAt);
            ps.executeUpdate();
        }
    }
}
