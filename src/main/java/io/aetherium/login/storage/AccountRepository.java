package io.aetherium.login.storage;

import java.io.File;
import java.sql.*;

public final class AccountRepository implements AutoCloseable {
    private final String jdbcUrl;
    private Connection connection;

    public AccountRepository(File file) {
        this.jdbcUrl = "jdbc:sqlite:" + file.getAbsolutePath();
    }

    public synchronized void initialize() throws SQLException {
        if (connection != null && !connection.isClosed()) return;
        connection = DriverManager.getConnection(jdbcUrl);
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
            statement.execute("PRAGMA busy_timeout = 5000");
            statement.execute("""
                CREATE TABLE IF NOT EXISTS accounts (
                    uuid TEXT PRIMARY KEY NOT NULL,
                    username TEXT NOT NULL COLLATE NOCASE UNIQUE,
                    password_hash TEXT NOT NULL,
                    totp_secret_enc TEXT,
                    totp_enabled INTEGER NOT NULL DEFAULT 0,
                    created_at INTEGER NOT NULL,
                    updated_at INTEGER NOT NULL
                )
                """);
            statement.execute("""
                CREATE TABLE IF NOT EXISTS login_security (
                    uuid TEXT PRIMARY KEY NOT NULL REFERENCES accounts(uuid) ON DELETE CASCADE,
                    failed_attempts INTEGER NOT NULL DEFAULT 0,
                    locked_until INTEGER NOT NULL DEFAULT 0,
                    last_login_at INTEGER,
                    last_login_ip_hash TEXT
                )
                """);
        }
    }

    public synchronized boolean usernameExists(String username) throws SQLException {
        try (PreparedStatement query = connection.prepareStatement(
                "SELECT 1 FROM accounts WHERE username = ? COLLATE NOCASE")) {
            query.setString(1, username);
            try (ResultSet result = query.executeQuery()) { return result.next(); }
        }
    }

    @Override
    public synchronized void close() throws SQLException {
        if (connection != null && !connection.isClosed()) connection.close();
    }
}
