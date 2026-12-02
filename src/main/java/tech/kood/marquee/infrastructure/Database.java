package tech.kood.marquee.infrastructure;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public final class Database {
    private final String jdbcUrl;

    public Database(String dbPath) {
        Path path = Path.of(dbPath);
        if (path.getParent() != null) {
            try {
                Files.createDirectories(path.getParent());
            } catch (IOException e) {
                throw new RuntimeException("Failed to create database directory", e);
            }
        }
        this.jdbcUrl = "jdbc:sqlite:" + dbPath;
    }

    public Connection getConnection() throws SQLException {
        Connection conn = DriverManager.getConnection(jdbcUrl);
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("PRAGMA foreign_keys = ON;");
        }
        return conn;
    }
    // A job that needs one shared connection. The helper below hands it in.
    @FunctionalInterface
    public interface TransactionWork<T> {
        T run(Connection conn) throws SQLException;
    }

    // Runs all the steps in "work" on ONE connection as ONE transaction.
    // Everything succeeds together (commit) or nothing does (rollback).
    public <T> T inTransaction(TransactionWork<T> work) throws SQLException {
        try (Connection conn = getConnection()) {
            // Turn off auto-save, so nothing is permanent until we say commit
            conn.setAutoCommit(false);
            try {
                T result = work.run(conn); // run the steps
                conn.commit();             // all steps worked: make them permanent
                return result;
            } catch (SQLException | RuntimeException e) {
                conn.rollback();           // something failed: undo everything
                throw e;                   // pass the error on, so the caller still sees it
            }
        }
    }

    public void initialize(Path schemaOrMigrationsPath) throws SQLException, IOException {
        if (Files.isDirectory(schemaOrMigrationsPath)) {
            new MigrationRunner(this).migrate(schemaOrMigrationsPath);
            return;
        }
        String sql = Files.readString(schemaOrMigrationsPath, StandardCharsets.UTF_8);
        try (Connection conn = getConnection(); Statement stmt = conn.createStatement()) {
            for (String statement : sql.split(";")) {
                String trimmed = statement.trim();
                if (!trimmed.isEmpty()) {
                    stmt.execute(trimmed);
                }
            }
        }
    }
}
