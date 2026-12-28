package io.aetherium.login;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerPickupItemEvent;

import java.util.Locale;

@SuppressWarnings("deprecation")
public final class LoginGateListener implements Listener {
    private final AetheriumLoginPlugin plugin;
    public LoginGateListener(AetheriumLoginPlugin plugin) { this.plugin = plugin; }

    @EventHandler public void onJoin(PlayerJoinEvent event) {
        plugin.markAuthenticated(event.getPlayer().getUniqueId(), false);
        event.getPlayer().sendMessage("§6AETHERIUM §7Autenticá tu cuenta: §e/registro §7(si sos nuevo) o §e/login§7.");
    }
    @EventHandler public void onQuit(PlayerQuitEvent event) {
        plugin.markAuthenticated(event.getPlayer().getUniqueId(), false);
    }
    private boolean blocked(org.bukkit.entity.Player player) {
        return plugin.authentication() != null && !plugin.isAuthenticated(player.getUniqueId());
    }
    @EventHandler public void onMove(PlayerMoveEvent event) {
        if (blocked(event.getPlayer()) && event.getTo() != null
                && (event.getFrom().getX() != event.getTo().getX()
                || event.getFrom().getY() != event.getTo().getY()
                || event.getFrom().getZ() != event.getTo().getZ())) event.setTo(event.getFrom());
    }
    @EventHandler public void onInteract(PlayerInteractEvent event) {
        if (blocked(event.getPlayer())) event.setCancelled(true);
    }
    @EventHandler public void onDrop(PlayerDropItemEvent event) {
        if (blocked(event.getPlayer())) event.setCancelled(true);
    }
    @EventHandler public void onPickup(PlayerPickupItemEvent event) {
        if (blocked(event.getPlayer())) event.setCancelled(true);
    }
    @EventHandler public void onChat(AsyncPlayerChatEvent event) {
        if (blocked(event.getPlayer())) event.setCancelled(true);
    }
    @EventHandler public void onCommand(PlayerCommandPreprocessEvent event) {
        if (!blocked(event.getPlayer())) return;
        String message = event.getMessage().toLowerCase(Locale.ROOT);
        if (!(message.equals("/login") || message.equals("/registro") || message.equals("/logout")
                || message.startsWith("/asecurity "))) event.setCancelled(true);
    }
}
