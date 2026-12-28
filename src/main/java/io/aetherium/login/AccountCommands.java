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
            player.sendMessage("§cNo escribas usuarios, contraseñas ni códigos en los argumentos del comando.");
            return true;
        }
        if (command.getName().equalsIgnoreCase("registro")) {
            if (!authenticationAvailable(player)) return true;
            beginRegistration(player);
            return true;
        }
        if (command.getName().equalsIgnoreCase("login")) {
            if (!authenticationAvailable(player)) return true;
            beginLogin(player);
            return true;
        }
        if (command.getName().equalsIgnoreCase("logout")) {
            plugin.endSession(player.getUniqueId());
            player.sendMessage("§eSesión AETHERIUM cerrada.");
            return true;
        }
        return false;
    }

    private boolean authenticationAvailable(Player player) {
        if (plugin.authentication() != null) return true;
        player.sendMessage("§cAutenticación no disponible. Avisá a un administrador.");
        return false;
    }

    /** Registration requires a chosen username, password and password confirmation. */
    private void beginRegistration(Player player) {
        PasswordPrompt.open(player, "AETHERIUM - Elegí tu usuario", "register-username", usernameInput -> {
            String username = new String(usernameInput).trim();
            Arrays.fill(usernameInput, '\0');
            if (!username.matches("[A-Za-z0-9_]{3,16}")) {
                player.sendMessage("§cEl usuario debe tener entre 3 y 16 caracteres: letras, números o _.");
                return;
            }
            PasswordPrompt.open(player, "AETHERIUM - Crear contraseña", "register-password", password -> {
                if (password.length < 12 || password.length > 128) {
                    Arrays.fill(password, '\0');
                    player.sendMessage("§cLa contraseña debe tener entre 12 y 128 caracteres.");
                    return;
                }
                PasswordPrompt.open(player, "AETHERIUM - Repetir contraseña", "register-confirm", confirmation -> {
                    if (!Arrays.equals(password, confirmation)) {
                        Arrays.fill(password, '\0');
                        Arrays.fill(confirmation, '\0');
                        player.sendMessage("§cLas contraseñas no coinciden. Volvé a iniciar el registro.");
                        return;
                    }
                    Arrays.fill(confirmation, '\0');
                    createAccount(player, username, password);
                });
                player.sendMessage("§7Repetí exactamente la misma contraseña para confirmar el registro.");
            });
            player.sendMessage("§7Elegí un usuario único (3 a 16 caracteres).");
        });
        player.sendMessage("§7Registro: primero elegí tu usuario, luego ingresá y repetí tu contraseña.");
    }

    private void createAccount(Player player, String username, char[] password) {
        UUID playerId = player.getUniqueId();
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            AuthenticationService.RegistrationResult result;
            try {
                result = plugin.authentication().register(playerId, username, password);
            } catch (Exception ex) {
                plugin.getLogger().warning("Registration failed (" + ex.getClass().getSimpleName() + ").");
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (player.isOnline()) player.sendMessage("§cNo se pudo crear la cuenta. Intentá más tarde.");
                });
                return;
            } finally {
                Arrays.fill(password, '\0');
            }
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (!player.isOnline()) return;
                switch (result) {
                    case CREATED -> player.sendMessage("§aCuenta AETHERIUM creada para §f" + username + "§a. Ahora iniciá sesión.");
                    case ALREADY_EXISTS -> player.sendMessage("§eYa existe una cuenta para este jugador o usuario. Probá iniciar sesión o contactá a un administrador.");
                    case WEAK_PASSWORD -> player.sendMessage("§cLa contraseña debe tener entre 12 y 128 caracteres.");
                    default -> player.sendMessage("§cUsuario inválido. Usá entre 3 y 16 letras, números o _.");
                }
            });
        });
    }

    /** Login asks only for the chosen username and its password. */
    private void beginLogin(Player player) {
        PasswordPrompt.open(player, "AETHERIUM - Tu usuario", "login-username", usernameInput -> {
            String username = new String(usernameInput).trim();
            Arrays.fill(usernameInput, '\0');
            if (!username.matches("[A-Za-z0-9_]{3,16}")) {
                player.sendMessage("§cEl usuario debe tener entre 3 y 16 caracteres.");
                return;
            }
            PasswordPrompt.open(player, "AETHERIUM - Tu contraseña", "login-password",
                    password -> authenticate(player, username, password, null));
            player.sendMessage("§7Ingresá la contraseña de tu cuenta AETHERIUM.");
        });
        player.sendMessage("§7Iniciá sesión ingresando tu usuario y contraseña.");
    }

    private void authenticate(Player player, String username, char[] password, String totpCode) {
        final UUID playerId = player.getUniqueId();
        final boolean administrator = player.hasPermission("aetherium.security.admin");
        char[] retryCopy = password.clone();
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            AuthenticationService.LoginResult result;
            try {
                result = plugin.authentication().authenticate(playerId, username, password, totpCode, administrator);
            } catch (Exception ex) {
                Arrays.fill(retryCopy, '\0');
                plugin.getLogger().warning("Authentication failed (" + ex.getClass().getSimpleName() + ").");
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (player.isOnline()) player.sendMessage("§cNo se pudo iniciar sesión. Intentá más tarde.");
                });
                return;
            } finally {
                Arrays.fill(password, '\0');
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
                            authenticate(player, username, secondAttempt, suppliedCode);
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
