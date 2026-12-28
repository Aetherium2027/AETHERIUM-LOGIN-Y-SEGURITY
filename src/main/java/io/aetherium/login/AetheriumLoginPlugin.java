package io.aetherium.login;

import io.aetherium.login.auth.AuthenticationService;
import io.aetherium.login.auth.PasswordHasher;
import io.aetherium.login.auth.TotpSecretCipher;
import io.aetherium.login.storage.AccountRepository;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.attribute.PosixFilePermission;
import java.security.SecureRandom;
import java.sql.SQLException;
import java.util.Base64;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public final class AetheriumLoginPlugin extends JavaPlugin {
    private AccountRepository accounts;
    private AuthenticationService authentication;
    private String authenticationStatus = "no inicializado";
    private final ConcurrentMap<UUID, String> playerSessions = new ConcurrentHashMap<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        try {
            File database = new File(getDataFolder(),
                    getConfig().getString("storage.sqlite-file", "accounts.db"));
            accounts = new AccountRepository(database);
            accounts.initialize();

            String encodedKey = loadOrCreateTotpKey();
            int iterations = getConfig().getInt("security.argon2id.iterations", 3);
            int memory = getConfig().getInt("security.argon2id.memory-kib", 65536);
            int parallelism = getConfig().getInt("security.argon2id.parallelism", 1);
            PasswordHasher hasher = new PasswordHasher(iterations, memory, parallelism);
            TotpSecretCipher cipher = new TotpSecretCipher(encodedKey);
            authentication = new AuthenticationService(accounts, hasher, cipher,
                    getConfig().getInt("security.login.max-attempts", 5),
                    getConfig().getLong("security.login.lockout-seconds", 300),
                    getConfig().getBoolean("accounts.require-2fa-for-admins", true));
            authenticationStatus = "API lista; ingreso temporal por ventana de anvil";
        } catch (Exception exception) {
            getLogger().severe("Could not initialize secure account services: " + exception.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        PasswordPromptListener prompts = new PasswordPromptListener();
        AccountCommands accountCommands = new AccountCommands(this);
        getServer().getPluginManager().registerEvents(prompts, this);
        getServer().getPluginManager().registerEvents(new LoginGateListener(this), this);
        Objects.requireNonNull(getCommand("registro")).setExecutor(accountCommands);
        Objects.requireNonNull(getCommand("login")).setExecutor(accountCommands);
        Objects.requireNonNull(getCommand("logout")).setExecutor(accountCommands);
        Objects.requireNonNull(getCommand("2fa")).setExecutor(accountCommands);

        CoreModuleBridge.tryRegister(this);
        getLogger().info("AETHERIUM LOGIN & SECURITY " + getDescription().getVersion()
                + " enabled. Authentication: " + authenticationStatus);
    }

    private String loadOrCreateTotpKey() throws Exception {
        if (!getDataFolder().exists() && !getDataFolder().mkdirs())
            throw new IllegalStateException("Could not create plugin data directory");
        File keyFile = new File(getDataFolder(), "totp.key");
        if (keyFile.exists()) {
            String value = Files.readString(keyFile.toPath(), StandardCharsets.US_ASCII).trim();
            byte[] decoded = Base64.getDecoder().decode(value);
            if (decoded.length != 32) throw new IllegalStateException("totp.key must contain 32 bytes encoded as Base64");
            java.util.Arrays.fill(decoded, (byte) 0);
            return value;
        }
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        String value = Base64.getEncoder().encodeToString(key);
        java.util.Arrays.fill(key, (byte) 0);
        Files.writeString(keyFile.toPath(), value, StandardCharsets.US_ASCII);
        try {
            Set<PosixFilePermission> permissions = EnumSet.of(
                    PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE);
            Files.setPosixFilePermissions(keyFile.toPath(), permissions);
        } catch (UnsupportedOperationException ignored) {
            // Windows ACLs are managed by the server host.
        }
        return value;
    }

    @Override
    public void onDisable() {
        playerSessions.keySet().forEach(this::endSession);
        if (authentication != null) authentication.clearSessions();
        if (accounts != null) {
            try { accounts.close(); }
            catch (SQLException exception) {
                getLogger().warning("Could not close account storage cleanly: " + exception.getMessage());
            }
        }
    }

    public AccountRepository accounts() { return accounts; }
    public AuthenticationService authentication() { return authentication; }
    public boolean isAuthenticated(UUID uuid) {
        String token = playerSessions.get(uuid);
        return token != null && authentication != null && authentication.validateSession(token);
    }
    public void startSession(UUID uuid, String token) {
        endSession(uuid);
        playerSessions.put(uuid, token);
    }
    public void endSession(UUID uuid) {
        String token = playerSessions.remove(uuid);
        if (token != null && authentication != null) authentication.revokeSession(token);
    }
    public void markAuthenticated(UUID uuid, boolean value) {
        if (!value) endSession(uuid);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!command.getName().equalsIgnoreCase("asecurity")) return false;
        if (!sender.hasPermission("aetherium.security.admin")) {
            sender.sendMessage("§cNo tienes permiso.");
            return true;
        }
        if (args.length == 1 && args[0].equalsIgnoreCase("status")) {
            sender.sendMessage("§6AETHERIUM LOGIN & SECURITY §f" + getDescription().getVersion());
            sender.sendMessage("§7Almacenamiento: §aSQLite listo");
            sender.sendMessage("§7Autenticación: §a" + authenticationStatus);
            sender.sendMessage("§7Argon2id: §aconfigurado");
            sender.sendMessage("§7TOTP: §aAES-256-GCM + RFC 6238 (clave local)");
            sender.sendMessage("§7Integración CORE: §e" + CoreModuleBridge.status());
            sender.sendMessage("§eComandos: /registro, /login, /logout, /2fa");
            return true;
        }
        sender.sendMessage("§eUso: /asecurity status");
        return true;
    }
}
