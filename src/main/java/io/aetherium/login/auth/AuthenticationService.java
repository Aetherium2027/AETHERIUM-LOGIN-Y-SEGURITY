package io.aetherium.login.auth;

import io.aetherium.login.storage.AccountRepository;
import io.aetherium.login.storage.AccountRepository.Account;
import io.aetherium.login.storage.AccountRepository.SecurityState;

import java.security.SecureRandom;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/** Backend authentication API. Call from an async worker, never from the Paper main thread. */
public final class AuthenticationService {
    private final AccountRepository repository;
    private final PasswordHasher hasher;
    private final TotpSecretCipher secretCipher;
    private final int maxAttempts;
    private final long lockoutSeconds;
    private final boolean requireAdminTotp;
    private final ConcurrentMap<String, Session> sessions = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();

    public AuthenticationService(AccountRepository repository, PasswordHasher hasher,
                                 TotpSecretCipher secretCipher, int maxAttempts,
                                 long lockoutSeconds, boolean requireAdminTotp) {
        this.repository = repository;
        this.hasher = hasher;
        this.secretCipher = secretCipher;
        this.maxAttempts = Math.max(3, maxAttempts);
        this.lockoutSeconds = Math.max(60, lockoutSeconds);
        this.requireAdminTotp = requireAdminTotp;
    }

    public RegistrationResult register(UUID minecraftUuid, String username, char[] password)
            throws SQLException {
        if (minecraftUuid == null || username == null || !username.matches("[A-Za-z0-9_]{3,16}")) {
            wipe(password);
            return RegistrationResult.INVALID_INPUT;
        }
        if (password == null || password.length < 12 || password.length > 128) {
            wipe(password);
            return RegistrationResult.WEAK_PASSWORD;
        }
        String hash = hasher.hash(password);
        return repository.createAccount(minecraftUuid, username, hash, Instant.now().getEpochSecond())
                ? RegistrationResult.CREATED : RegistrationResult.ALREADY_EXISTS;
    }

    /**
     * The private AETHERIUM username is only a login identifier. It never renames the
     * Minecraft profile. A successful login must match the UUID Paper authenticated
     * for the currently connected player as well as the username and password.
     */
    public LoginResult authenticate(UUID minecraftUuid, String username, char[] password,
                                    String totpCode, boolean administrator) throws SQLException {
        if (minecraftUuid == null || username == null
                || !username.matches("[A-Za-z0-9_]{3,16}") || password == null) {
            wipe(password);
            return LoginResult.of(LoginStatus.INVALID_CREDENTIALS);
        }
        Optional<Account> found = repository.findByUsername(username);
        if (found.isEmpty()) {
            burnDummyHash(password);
            return LoginResult.of(LoginStatus.INVALID_CREDENTIALS);
        }
        Account account = found.get();
        // Do not allow another Minecraft identity to claim this AETHERIUM account.
        if (!account.uuid().equals(minecraftUuid)) {
            burnDummyHash(password);
            return LoginResult.of(LoginStatus.INVALID_CREDENTIALS);
        }
        long now = Instant.now().getEpochSecond();
        SecurityState state = repository.securityState(account.uuid());
        if (state.locked(now)) {
            wipe(password);
            return LoginResult.of(LoginStatus.LOCKED);
        }
        if (!hasher.verify(account.passwordHash(), password)) {
            SecurityState updated = repository.recordFailure(account.uuid(), maxAttempts, lockoutSeconds, now);
            return LoginResult.of(updated.locked(now) ? LoginStatus.LOCKED : LoginStatus.INVALID_CREDENTIALS);
        }
        if (administrator && requireAdminTotp && !account.totpEnabled())
            return LoginResult.of(LoginStatus.TOTP_ENROLLMENT_REQUIRED);
        if (account.totpEnabled()) {
            if (totpCode == null || account.encryptedTotpSecret() == null)
                return LoginResult.of(LoginStatus.TOTP_REQUIRED);
            byte[] secret = secretCipher.decrypt(account.encryptedTotpSecret());
            try {
                if (!Totp.verify(secret, totpCode, now, 30, 1)) {
                    SecurityState updated = repository.recordFailure(account.uuid(), maxAttempts, lockoutSeconds, now);
                    return LoginResult.of(updated.locked(now) ? LoginStatus.LOCKED : LoginStatus.INVALID_TOTP);
                }
            } finally { java.util.Arrays.fill(secret, (byte) 0); }
        }
        repository.recordSuccess(account.uuid(), now);
        byte[] token = new byte[32];
        random.nextBytes(token);
        String sessionToken = Base64.getUrlEncoder().withoutPadding().encodeToString(token);
        java.util.Arrays.fill(token, (byte) 0);
        sessions.put(hashToken(sessionToken), new Session(account.uuid(), now + 12 * 60 * 60));
        return new LoginResult(LoginStatus.AUTHENTICATED, sessionToken, account.uuid());
    }

    private void burnDummyHash(char[] password) {
        char[] dummy = "not-a-real-user-password".toCharArray();
        try { hasher.hash(dummy); }
        finally { wipe(dummy); wipe(password); }
    }

    /** Seed is returned only to a future authenticated private client flow. */
    public String beginTotpEnrollment(UUID uuid) throws SQLException {
        byte[] secret = Totp.newSecret();
        try {
            String encrypted = secretCipher.encrypt(secret);
            repository.setTotp(uuid, encrypted, false, Instant.now().getEpochSecond());
            return Totp.encodeSecret(secret);
        } finally { java.util.Arrays.fill(secret, (byte) 0); }
    }

    public boolean confirmTotpEnrollment(UUID uuid, String code) throws SQLException {
        Optional<Account> account = repository.findByUuid(uuid);
        if (account.isEmpty() || account.get().encryptedTotpSecret() == null) return false;
        byte[] secret = secretCipher.decrypt(account.get().encryptedTotpSecret());
        try {
            if (!Totp.verify(secret, code, Instant.now().getEpochSecond(), 30, 1)) return false;
            repository.setTotp(uuid, account.get().encryptedTotpSecret(), true, Instant.now().getEpochSecond());
            return true;
        } finally { java.util.Arrays.fill(secret, (byte) 0); }
    }

    public boolean validateSession(String token) {
        if (token == null || token.length() != 43) return false;
        String key = hashToken(token);
        Session session = sessions.get(key);
        if (session == null) return false;
        if (session.expiresAt() <= Instant.now().getEpochSecond()) {
            sessions.remove(key);
            return false;
        }
        return true;
    }

    public Optional<UUID> sessionAccount(String token) {
        if (!validateSession(token)) return Optional.empty();
        return Optional.ofNullable(sessions.get(hashToken(token))).map(Session::accountId);
    }

    public void revokeSession(String token) {
        if (token != null && token.length() == 43) sessions.remove(hashToken(token));
    }

    public void clearSessions() { sessions.clear(); }

    private static String hashToken(String token) {
        try {
            byte[] hash = java.security.MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            return Base64.getEncoder().encodeToString(hash);
        } catch (Exception ex) { throw new IllegalStateException(ex); }
    }

    private static void wipe(char[] value) {
        if (value != null) java.util.Arrays.fill(value, '\0');
    }

    private record Session(UUID accountId, long expiresAt) {}

    public enum RegistrationResult { CREATED, ALREADY_EXISTS, INVALID_INPUT, WEAK_PASSWORD }
    public enum LoginStatus {
        INVALID_CREDENTIALS, LOCKED, TOTP_REQUIRED, TOTP_ENROLLMENT_REQUIRED,
        INVALID_TOTP, AUTHENTICATED
    }
    public record LoginResult(LoginStatus status, String sessionToken, UUID accountId) {
        static LoginResult of(LoginStatus status) { return new LoginResult(status, null, null); }
    }
}
