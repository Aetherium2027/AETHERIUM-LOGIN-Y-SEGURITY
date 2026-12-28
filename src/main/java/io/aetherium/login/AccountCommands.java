package io.aetherium.login;

import io.aetherium.login.auth.AuthenticationService;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.UUID;

public final class AccountCommands implements CommandExecutor {
    private final AetheriumLoginPlugin plugin;

    public AccountCommands(AetheriumLoginPlugin plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Este comando sólo puede usarlo un jugador.");
            return true;
        }
        if (args.length != 0) {
            player.sendMessage("§cNo escribas contraseñas ni códigos en los argumentos del comando.");
            return true;
        }
        if (command.getName().equalsIgnoreCase("registro")) {
            if (plugin.authentication() == null) {
                player.sendMessage("§cAutenticación no disponible. Avisá a un administrador.");
                return true;
            }
            UUID playerId = player.getUniqueId();
            String username = player.getName();
            PasswordPrompt.open(player, "AETHERIUM - Crear contraseña", "register", password ->
                    Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
                        AuthenticationService.RegistrationResult result;
                        try {
                            result = plugin.authentication().register(playerId, username, password);
                        } catch (Exception ex) {
                            Arrays.fill(password, '\0');
                            plugin.getLogger().warning("Registration failed (" + ex.getClass().getSimpleName() + ").");
                            Bukkit.getScheduler().runTask(plugin, () -> {
                                if (player.isOnline()) player.sendMessage("§cNo se pudo crear la cuenta. Intentá más tarde.");
                            });
                            return;
                        }
                        Bukkit.getScheduler().runTask(plugin, () -> {
                            if (!player.isOnline()) return;
                            switch (result) {
                                case CREATED -> player.sendMessage("§aCuenta AETHERIUM creada. Ahora iniciá sesión.");
                                case ALREADY_EXISTS -> player.sendMessage("§eYa existe una cuenta para este jugador. Usá §6/login§e.");
                                case WEAK_PASSWORD -> player.sendMessage("§cLa contraseña debe tener entre 12 y 128 caracteres.");
                                default -> player.sendMessage("§cDatos de registro inválidos.");
                            }
                        });
                    }));
            player.sendMessage("§7Ingresá una contraseña de 12 a 128 caracteres en la ventana privada.");
            return true;
        }
        if (command.getName().equalsIgnoreCase("login")) {
            if (plugin.authentication() == null) {
                player.sendMessage("§cAutenticación no disponible. Avisá a un administrador.");
                return true;
            }
            PasswordPrompt.open(player, "AETHERIUM - Iniciar sesión", "login",
                    password -> authenticate(player, password, null));
            player.sendMessage("§7Ingresá tu contraseña en la ventana privada. Nunca la escribas en el chat.");
            return true;
        }
        if (command.getName().equalsIgnoreCase("logout")) {
            plugin.endSession(player.getUniqueId());
            player.sendMessage("§eSesión AETHERIUM cerrada.");
            return true;
        }
        return false;
    }

    private void authenticate(Player player, char[] password, String totpCode) {
        final UUID playerId = player.getUniqueId();
        final String username = player.getName();
        final boolean administrator = player.hasPermission("aetherium.security.admin");
        char[] retryCopy = password.clone();
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            AuthenticationService.LoginResult result;
            try {
                result = plugin.authentication().authenticate(username, password, totpCode, administrator);
            } catch (Exception ex) {
                Arrays.fill(retryCopy, '\0');
                plugin.getLogger().warning("Authentication failed (" + ex.getClass().getSimpleName() + ").");
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (player.isOnline()) player.sendMessage("§cNo se pudo iniciar sesión. Intentá más tarde.");
                });
                return;
            }
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!player.isOnline()) {
                    Arrays.fill(retryCopy, '\0');
                    if (result.sessionToken() != null) plugin.authentication().revokeSession(result.sessionToken());
                    return;
                }
                switch (result.status()) {
                    case AUTHENTICATED -> {
                        Arrays.fill(retryCopy, '\0');
                        plugin.startSession(playerId, result.sessionToken());
                        player.sendMessage("§aSesión iniciada correctamente.");
                    }
                    case TOTP_REQUIRED -> {
                        PasswordPrompt.open(player, "AETHERIUM - Código 2FA", "totp", code -> {
                            char[] secondAttempt = retryCopy.clone();
                            Arrays.fill(retryCopy, '\0');
                            String suppliedCode = new String(code);
                            Arrays.fill(code, '\0');
                            authenticate(player, secondAttempt, suppliedCode);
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
                        player.sendMessage("§cCódigo 2FA incorrecto. Volvé a iniciar sesión.");
                    }
                    default -> {
                        Arrays.fill(retryCopy, '\0');
                        player.sendMessage("§cUsuario o contraseña incorrectos.");
                    }
                }
            });
        });
    }
}
