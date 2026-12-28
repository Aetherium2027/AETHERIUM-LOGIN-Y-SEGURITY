package io.aetherium.login;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.UUID;
import java.util.function.Consumer;

/** Opens a private anvil text field; credentials are not entered in chat or command arguments. */
public final class PasswordPrompt {
    private PasswordPrompt() {}

    public static void open(Player player, String title, String purpose, Consumer<char[]> callback) {
        PromptHolder holder = new PromptHolder(player.getUniqueId(), callback);
        Inventory inventory = Bukkit.createInventory(holder, InventoryType.ANVIL, title);
        ItemStack paper = new ItemStack(Material.PAPER);
        ItemMeta meta = paper.getItemMeta();
        meta.setDisplayName("Escribí y tomá el resultado");
        paper.setItemMeta(meta);
        inventory.setItem(0, paper);
        holder.inventory = inventory;
        player.openInventory(inventory);
    }

    static final class PromptHolder implements InventoryHolder {
        final UUID playerId;
        final Consumer<char[]> callback;
        Inventory inventory;
        PromptHolder(UUID playerId, Consumer<char[]> callback) {
            this.playerId = playerId;
            this.callback = callback;
        }
        @Override public Inventory getInventory() { return inventory; }
    }
}
