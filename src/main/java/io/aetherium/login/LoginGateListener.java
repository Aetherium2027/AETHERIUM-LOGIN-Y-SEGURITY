package io.aetherium.login;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerPickupItemEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;

import java.util.Locale;

@SuppressWarnings("deprecation")
public final class LoginGateListener implements Listener {
    private final AetheriumLoginPlugin plugin;
    public LoginGateListener(AetheriumLoginPlugin plugin) { this.plugin = plugin; }

    @EventHandler public void onJoin(PlayerJoinEvent event) {
        plugin.endSession(event.getPlayer().getUniqueId());
        event.getPlayer().sendMessage("§6AETHERIUM §7Autenticá tu cuenta: §e/registro §7(si sos nuevo) o §e/login§7.");
    }

    @EventHandler public void onQuit(PlayerQuitEvent event) {
        plugin.endSession(event.getPlayer().getUniqueId());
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
    @EventHandler public void onBreak(BlockBreakEvent event) {
        if (blocked(event.getPlayer())) event.setCancelled(true);
    }
    @EventHandler public void onPlace(BlockPlaceEvent event) {
        if (blocked(event.getPlayer())) event.setCancelled(true);
    }
    @EventHandler public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof org.bukkit.entity.Player player) || !blocked(player)) return;
        // The private credential prompt is the only inventory interaction allowed before authentication.
        if (event.getView().getTopInventory().getHolder() instanceof PasswordPrompt.PromptHolder) return;
        event.setCancelled(true);
    }
    @EventHandler public void onInventoryDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof org.bukkit.entity.Player player) || !blocked(player)) return;
        if (event.getView().getTopInventory().getHolder() instanceof PasswordPrompt.PromptHolder) return;
        event.setCancelled(true);
    }
    @EventHandler public void onConsume(PlayerItemConsumeEvent event) {
        if (blocked(event.getPlayer())) event.setCancelled(true);
    }
    @EventHandler public void onSwap(PlayerSwapHandItemsEvent event) {
        if (blocked(event.getPlayer())) event.setCancelled(true);
    }
    @EventHandler public void onDamage(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof org.bukkit.entity.Player player && blocked(player))
            event.setCancelled(true);
    }
    @EventHandler public void onCommand(PlayerCommandPreprocessEvent event) {
        if (!blocked(event.getPlayer())) return;
        String message = event.getMessage().toLowerCase(Locale.ROOT);
        if (!(message.equals("/login") || message.equals("/registro") || message.equals("/logout")
                || message.equals("/asecurity status"))) event.setCancelled(true);
    }
}
