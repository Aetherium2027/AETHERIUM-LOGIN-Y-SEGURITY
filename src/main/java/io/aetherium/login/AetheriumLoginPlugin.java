package io.aetherium.login;

import io.aetherium.login.auth.AuthenticationService;
import io.aetherium.login.auth.PasswordHasher;
import io.aetherium.login.auth.TotpSecretCipher;
import io.aetherium.login.storage.AccountRepository;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.sql.SQLException;

public final class AetheriumLoginPlugin extends JavaPlugin {
    private AccountRepository accounts;
    private AuthenticationService authentication;
    private String authenticationStatus = "no inicializado";

    @Override
    public void onEnable() {
        saveDefaultConfig();
        try {
            File database = new File(getDataFolder(),
                    getConfig().getString("storage.sqlite-file", "accounts.db"));
            accounts = new AccountRepository(database);
            accounts.initialize();

            String encodedKey = System.getenv("AETHERIUM_TOTP_KEY");
            if (encodedKey == null || encodedKey.isBlank()) {
                authenticationStatus = "bloqueado: falta AETHERIUM_TOTP_KEY";
                getLogger().severe("Authentication API disabled: configure AETHERIUM_TOTP_KEY (32 random bytes, Base64) outside the repository.");
            } else {
                int iterations = getConfig().getInt("security.argon2id.iterations", 3);
                int memory = getConfig().getInt("security.argon2id.memory-kib", 65536);
                int parallelism = getConfig().getInt("security.argon2id.parallelism", 1);
                PasswordHasher hasher = new PasswordHasher(iterations, memory, parallelism);
                TotpSecretCipher cipher = new TotpSecretCipher(encodedKey);
                authentication = new AuthenticationService(accounts, hasher, cipher,
                        getConfig().getInt("security.login.max-attempts", 5),
                        getConfig().getLong("security.login.lockout-seconds", 300),
                        getConfig().getBoolean("accounts.require-2fa-for-admins", true));
                authenticationStatus = "API lista (requiere canal privado HTTPS para interfaz)";
            }
        } catch (Exception exception) {
            getLogger().severe("Could not initialize secure account services: " + exception.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        CoreModuleBridge.tryRegister(this);
        getLogger().info("AETHERIUM LOGIN & SECURITY " + getDescription().getVersion()
                + " enabled. Storage initialized; authentication: " + authenticationStatus);
    }

    @Override
    public void onDisable() {
        if (accounts != null) {
            try { accounts.close(); }
            catch (SQLException exception) {
                getLogger().warning("Could not close account storage cleanly: " + exception.getMessage());
            }
        }
    }

    public AccountRepository accounts() { return accounts; }
    public AuthenticationService authentication() { return authentication; }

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
            sender.sendMessage("§7Autenticación: §e" + authenticationStatus);
            sender.sendMessage("§7Argon2id: §a" + (authentication != null ? "configurado" : "no disponible"));
            sender.sendMessage("§7TOTP: §aAES-256-GCM + RFC 6238");
            sender.sendMessage("§7Integración CORE: §e" + CoreModuleBridge.status());
            sender.sendMessage("§cNo habilitar en producción hasta instalar la interfaz HTTPS autenticada.");
            return true;
        }
        sender.sendMessage("§eUso: /asecurity status");
        return true;
    }
}
