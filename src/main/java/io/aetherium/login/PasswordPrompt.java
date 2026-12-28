package io.aetherium.login;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.InventoryType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/** Private per-player anvil input. Passwords are never requested through chat or command arguments. */
public final class PasswordPrompt implements InventoryHolder, Listener {
    private static final Map<UUID, PasswordPrompt> ACTIVE = new ConcurrentHashMap<>();
    private final UUID playerId;
    private final String purpose;
    private final Consumer<char[]> callback;
    private Inventory inventory;

    private PasswordPrompt(Player player, String purpose, Consumer<char[]> callback) {
        this.playerId = player.getUniqueId();
        this.purpose = purpose;
        this.callback = callback;
    }

    public static void open(Player player, String title, String purpose, Consumer<char[]> callback) {
        PasswordPrompt prompt = new PasswordPrompt(player, purpose, callback);
        prompt.inventory = Bukkit.createInventory(prompt, InventoryType.ANVIL, title);
        ItemStack paper = new ItemStack(Material.PAPER);
        ItemMeta meta = paper.getItemMeta();
        meta.setDisplayName("Ingresá el dato y tomá el resultado");
        paper.setItemMeta(meta);
        prompt.inventory.setItem(0, paper);
        ACTIVE.put(player.getUniqueId(), prompt);
        player.openInventory(prompt.inventory);
    }

    @Override public Inventory getInventory() { return inventory; }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof PasswordPrompt prompt)) return;
        if (!event.getWhoClicked().getUniqueId().equals(prompt.playerId)) return;
        event.setCancelled(true);
        if (event.getRawSlot() != 2) return;
        ItemStack result = event.getCurrentItem();
        if (result == null || !result.hasItemMeta() || !result.getItemMeta().hasDisplayName()) return;
        String value = ((AnvilInventory) event.getInventory()).getRenameText();
        if (value == null || value.isBlank()) {
            event.getWhoClicked().sendMessage("§cEl campo no puede estar vacío.");
            return;
        }
        ACTIVE.remove(prompt.playerId);
        event.getWhoClicked().closeInventory();
        prompt.callback.accept(value.toCharArray());
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof PasswordPrompt prompt)) return;
        ACTIVE.remove(prompt.playerId, prompt);
    }
}
