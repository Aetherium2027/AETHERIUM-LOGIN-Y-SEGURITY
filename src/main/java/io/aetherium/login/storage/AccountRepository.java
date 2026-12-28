package io.aetherium.login.storage;

import java.io.File;
import java.sql.*;
import java.util.Optional;
import java.util.UUID;

/** SQLite persistence. All operations are synchronized because this MVP owns one connection. */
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
            statement.execute("PRAGMA journal_mode = WAL");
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

    public synchronized boolean createAccount(UUID uuid, String username, String passwordHash, long now)
            throws SQLException {
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO accounts(uuid, username, password_hash, created_at, updated_at) VALUES(?,?,?,?,?)")) {
            insert.setString(1, uuid.toString());
            insert.setString(2, username);
            insert.setString(3, passwordHash);
            insert.setLong(4, now);
            insert.setLong(5, now);
            insert.executeUpdate();
        } catch (SQLException exception) {
            if (exception.getMessage() != null && exception.getMessage().toLowerCase().contains("unique")) return false;
            throw exception;
        }
        try (PreparedStatement insert = connection.prepareStatement(
                "INSERT INTO login_security(uuid) VALUES(?)")) {
            insert.setString(1, uuid.toString());
            insert.executeUpdate();
        }
        return true;
    }

    public synchronized Optional<Account> findByUsername(String username) throws SQLException {
        try (PreparedStatement query = connection.prepareStatement("""
                SELECT uuid, username, password_hash, totp_secret_enc, totp_enabled
                FROM accounts WHERE username = ? COLLATE NOCASE
                """)) {
            query.setString(1, username);
            try (ResultSet rs = query.executeQuery()) {
                if (!rs.next()) return Optional.empty();
                return Optional.of(new Account(UUID.fromString(rs.getString(1)), rs.getString(2),
                        rs.getString(3), rs.getString(4), rs.getBoolean(5)));
            }
        }
    }

    public synchronized Optional<Account> findByUuid(UUID uuid) throws SQLException {
        try (PreparedStatement query = connection.prepareStatement("""
                SELECT uuid, username, password_hash, totp_secret_enc, totp_enabled
                FROM accounts WHERE uuid = ?
                """)) {
            query.setString(1, uuid.toString());
            try (ResultSet rs = query.executeQuery()) {
                if (!rs.next()) return Optional.empty();
                return Optional.of(new Account(UUID.fromString(rs.getString(1)), rs.getString(2),
                        rs.getString(3), rs.getString(4), rs.getBoolean(5)));
            }
        }
    }

    public synchronized SecurityState securityState(UUID uuid) throws SQLException {
        try (PreparedStatement query = connection.prepareStatement(
                "SELECT failed_attempts, locked_until FROM login_security WHERE uuid = ?")) {
            query.setString(1, uuid.toString());
            try (ResultSet rs = query.executeQuery()) {
                return rs.next() ? new SecurityState(rs.getInt(1), rs.getLong(2))
                        : new SecurityState(0, 0);
            }
        }
    }

    public synchronized SecurityState recordFailure(UUID uuid, int maxAttempts, long lockoutSeconds, long now)
            throws SQLException {
        SecurityState state = securityState(uuid);
        int failures = state.failedAttempts() + 1;
        long lockedUntil = failures >= maxAttempts ? now + lockoutSeconds : state.lockedUntil();
        try (PreparedStatement update = connection.prepareStatement(
                "UPDATE login_security SET failed_attempts=?, locked_until=? WHERE uuid=?")) {
            update.setInt(1, failures);
            update.setLong(2, lockedUntil);
            update.setString(3, uuid.toString());
            update.executeUpdate();
        }
        return new SecurityState(failures, lockedUntil);
    }

    public synchronized void recordSuccess(UUID uuid, long now) throws SQLException {
        try (PreparedStatement update = connection.prepareStatement("""
                UPDATE login_security SET failed_attempts=0, locked_until=0, last_login_at=?
                WHERE uuid=?
                """)) {
            update.setLong(1, now);
            update.setString(2, uuid.toString());
            update.executeUpdate();
        }
    }

    public synchronized void setTotp(UUID uuid, String encryptedSecret, boolean enabled, long now)
            throws SQLException {
        try (PreparedStatement update = connection.prepareStatement("""
                UPDATE accounts SET totp_secret_enc=?, totp_enabled=?, updated_at=? WHERE uuid=?
                """)) {
            update.setString(1, encryptedSecret);
            update.setBoolean(2, enabled);
            update.setLong(3, now);
            update.setString(4, uuid.toString());
            if (update.executeUpdate() != 1) throw new SQLException("Account not found");
        }
    }

    @Override
    public synchronized void close() throws SQLException {
        if (connection != null && !connection.isClosed()) connection.close();
    }

    public record Account(UUID uuid, String username, String passwordHash,
                          String encryptedTotpSecret, boolean totpEnabled) {}
    public record SecurityState(int failedAttempts, long lockedUntil) {
        public boolean locked(long now) { return lockedUntil > now; }
    }
}
