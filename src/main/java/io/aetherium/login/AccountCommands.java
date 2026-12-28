package io.aetherium.login;

import io.aetherium.login.auth.AuthenticationService;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class AccountCommands implements CommandExecutor {
    private final AetheriumLoginPlugin plugin;
    private final Map<UUID, String> sessions = new ConcurrentHashMap<>();

    public AccountCommands(AetheriumLoginPlugin plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Este comando sólo puede usarlo un jugador.");
            return true;
        }
        if (command.getName().equalsIgnoreCase("registro")) {
            if (plugin.authentication() == null) {
                player.sendMessage("§cAutenticación no disponible. Avisá a un administrador.");
                return true;
            }
            PasswordPrompt.open(player, "AETHERIUM - Crear contraseña", "register", password ->
                    Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
                        AuthenticationService.RegistrationResult result;
                        try {
                            result = plugin.authentication().register(player.getUniqueId(), player.getName(), password);
                        } catch (Exception ex) {
                            Arrays.fill(password, '\0');
                            plugin.getLogger().warning("Registration failed: " + ex.getMessage());
                            Bukkit.getScheduler().runTask(plugin, () -> player.sendMessage("§cNo se pudo crear la cuenta. Intentá más tarde."));
                            return;
                        }
                        Bukkit.getScheduler().runTask(plugin, () -> {
                            switch (result) {
                                case CREATED -> player.sendMessage("§aCuenta AETHERIUM creada. Ahora ejecutá §e/login§a.");
                                case ALREADY_EXISTS -> player.sendMessage("§eYa existe una cuenta para este jugador. Usá §6/login§e.");
                                case WEAK_PASSWORD -> player.sendMessage("§cLa contraseña debe tener entre 12 y 128 caracteres.");
                                default -> player.sendMessage("§cDatos de registro inválidos.");
                            }
                        });
                    }));
            player.sendMessage("§7Escribí una contraseña de 12 a 128 caracteres en la ventana. No se envía al chat.");
            return true;
        }
        if (command.getName().equalsIgnoreCase("login")) {
            if (plugin.authentication() == null) {
                player.sendMessage("§cAutenticación no disponible. Avisá a un administrador.");
                return true;
            }
            PasswordPrompt.open(player, "AETHERIUM - Iniciar sesión", "login", password -> authenticate(player, password, null));
            player.sendMessage("§7Ingresá tu contraseña en la ventana. Nunca la escribas en el chat.");
            return true;
        }
        if (command.getName().equalsIgnoreCase("logout")) {
            sessions.remove(player.getUniqueId());
            plugin.markAuthenticated(player.getUniqueId(), false);
            player.sendMessage("§eSesión AETHERIUM cerrada.");
            return true;
        }
        return false;
    }

    private void authenticate(Player player, char[] password, String totpCode) {
        char[] retryCopy = password.clone();
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            AuthenticationService.LoginResult result;
            try {
                result = plugin.authentication().authenticate(player.getName(), password, totpCode,
                        player.hasPermission("aetherium.security.admin"));
            } catch (Exception ex) {
                Arrays.fill(retryCopy, '\0');
                plugin.getLogger().warning("Authentication failed: " + ex.getMessage());
                Bukkit.getScheduler().runTask(plugin, () -> player.sendMessage("§cNo se pudo iniciar sesión. Intentá más tarde."));
                return;
            }
            Bukkit.getScheduler().runTask(plugin, () -> {
                switch (result.status()) {
                    case AUTHENTICATED -> {
                        sessions.put(player.getUniqueId(), result.sessionToken());
                        plugin.markAuthenticated(player.getUniqueId(), true);
                        player.sendMessage("§aSesión iniciada correctamente.");
                    }
                    case TOTP_REQUIRED -> {
                        PasswordPrompt.open(player, "AETHERIUM - Código 2FA", "totp", code -> {
                            char[] secondAttempt = retryCopy.clone();
                            Arrays.fill(retryCopy, '\0');
                            authenticate(player, secondAttempt, new String(code));
                            Arrays.fill(code, '\0');
                        });
                        player.sendMessage("§eTu cuenta tiene 2FA. Ingresá el código de seis dígitos.");
                    }
                    case TOTP_ENROLLMENT_REQUIRED -> {
                        Arrays.fill(retryCopy, '\0');
                        player.sendMessage("§cEsta cuenta requiere activar 2FA antes de iniciar sesión. La inscripción segura se habilitará desde el panel AETHERIUM.");
                    }
                    case LOCKED -> {
                        Arrays.fill(retryCopy, '\0');
                        player.sendMessage("§cCuenta bloqueada temporalmente por demasiados intentos.");
                    }
                    case INVALID_TOTP -> {
                        Arrays.fill(retryCopy, '\0');
                        player.sendMessage("§cCódigo 2FA incorrecto. Volvé a ejecutar /login.");
                    }
                    default -> {
                        Arrays.fill(retryCopy, '\0');
                        player.sendMessage("§cUsuario o contraseña incorrectos.");
                    }
                }
            });
        });
    }

    public boolean isAuthenticated(UUID uuid) { return sessions.containsKey(uuid); }
    public void clear(UUID uuid) { sessions.remove(uuid); }
}
