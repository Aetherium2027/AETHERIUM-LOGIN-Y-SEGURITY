package io.aetherium.login;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.ItemStack;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PasswordPromptListener implements Listener {
    private final Map<UUID, PasswordPrompt.PromptHolder> active = new ConcurrentHashMap<>();

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof PasswordPrompt.PromptHolder holder)) return;
        if (!event.getWhoClicked().getUniqueId().equals(holder.playerId)) return;
        event.setCancelled(true);
        if (event.getRawSlot() != 2) return;
        ItemStack result = event.getCurrentItem();
        if (result == null || !result.hasItemMeta() || !result.getItemMeta().hasDisplayName()) return;
        String value = ((AnvilInventory) event.getInventory()).getRenameText();
        if (value == null || value.isBlank()) {
            event.getWhoClicked().sendMessage("§cEl campo no puede estar vacío.");
            return;
        }
        active.remove(holder.playerId);
        event.getWhoClicked().closeInventory();
        holder.callback.accept(value.toCharArray());
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof PasswordPrompt.PromptHolder holder)
            active.remove(holder.playerId);
    }
}
