package io.aetherium.login;

import io.aetherium.login.auth.PasswordHasher;
import io.aetherium.login.storage.AccountRepository;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.sql.SQLException;

public final class AetheriumLoginPlugin extends JavaPlugin {
    private AccountRepository accounts;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        try {
            File database = new File(getDataFolder(),
                    getConfig().getString("storage.sqlite-file", "accounts.db"));
            accounts = new AccountRepository(database);
            accounts.initialize();
        } catch (SQLException exception) {
            getLogger().severe("Could not initialize account storage: " + exception.getMessage());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        getServer().getPluginManager().registerEvents(new LoginGateListener(this), this);
        CoreModuleBridge.tryRegister(this);
        getLogger().info("AETHERIUM LOGIN & SECURITY " + getDescription().getVersion()
                + " enabled. Account database initialized.");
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
            sender.sendMessage("§7Hash de contraseñas: §aArgon2id");
            sender.sendMessage("§7Segundo factor: §eTOTP (servicio base)");
            sender.sendMessage("§7Integración CORE: §e" + CoreModuleBridge.status());
            return true;
        }
        sender.sendMessage("§eUso: /asecurity status");
        return true;
    }
}
