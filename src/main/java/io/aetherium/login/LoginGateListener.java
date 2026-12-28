package io.aetherium.login;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

public final class LoginGateListener implements Listener {
    private final AetheriumLoginPlugin plugin;

    public LoginGateListener(AetheriumLoginPlugin plugin) { this.plugin = plugin; }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        // Fail closed: the authentication UI/flow is not enabled until a secure
        // client-facing credential channel is available. Never collect passwords
        // through chat commands or ordinary chat messages.
        event.getPlayer().sendMessage("§6AETHERIUM §7Tu cuenta AETHERIUM requiere autenticación.");
        event.getPlayer().sendMessage("§eEl sistema de acceso seguro está en preparación. No escribas tu contraseña en el chat.");
    }
}
