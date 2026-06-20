package com.example.waypoint;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Central event listener for the MiniMap plugin.
 *
 * Responsibilities:
 * • Forward GUI inventory clicks to {@link WaypointGUI#handleClick}.
 * • Capture waypoint name from chat when player is in add-mode.
 * • Clean up per-player state (GUI, HUD boss bar) on disconnect.
 */
public class MinimapListener implements Listener {

    private final JavaPlugin plugin;
    private final WaypointManager storage;
    private final WaypointGUI gui;
    private final HudTask hudTask;

    public MinimapListener(JavaPlugin plugin, WaypointManager storage,
            WaypointGUI gui, HudTask hudTask) {
        this.plugin = plugin;
        this.storage = storage;
        this.gui = gui;
        this.hudTask = hudTask;
    }

    // ── GUI interactions ──────────────────────────────────────────────────────

    @EventHandler(priority = EventPriority.HIGH)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player))
            return;
        if (!gui.isGuiInventory(player.getUniqueId(), event.getInventory()))
            return;

        event.setCancelled(true);
        gui.handleClick(event);
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player player))
            return;
        gui.onClose(player.getUniqueId());
    }

    // ── Chat input — "Add Here" waypoint naming ───────────────────────────────

    /**
     * Intercepts the next message from a player who clicked "Add Here".
     * The message is suppressed from public chat and used as the waypoint name.
     * All Bukkit API calls are scheduled back onto the main thread.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        if (!gui.isAwaitingName(player.getUniqueId()))
            return;

        event.setCancelled(true);
        String name = PlainTextComponentSerializer.plainText()
                .serialize(event.message()).trim();

        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (name.equalsIgnoreCase("cancel")) {
                player.sendMessage(Component.text("Waypoint add cancelled.", NamedTextColor.GRAY));
                return;
            }

            var result = gui.finishAddFromChat(player.getUniqueId(), name);
            if (result.isPresent()) {
                WaypointManager.Waypoint wp = result.get();
                player.sendMessage(
                        Component.text("Waypoint ", NamedTextColor.GREEN)
                                .append(Component.text("\"" + wp.name() + "\"",
                                        NamedTextColor.GOLD, TextDecoration.BOLD))
                                .append(Component.text(" saved at ", NamedTextColor.GREEN))
                                .append(Component.text(
                                        String.format("%.0f, %.0f, %.0f", wp.x(), wp.y(), wp.z()),
                                        NamedTextColor.WHITE))
                                .append(Component.text(".", NamedTextColor.GREEN)));
                gui.open(player, 0);
            } else {
                player.sendMessage(Component.text(
                        "Could not save — name already exists or limit reached.",
                        NamedTextColor.RED));
            }
        });
    }

    // ── Player lifecycle ──────────────────────────────────────────────────────

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        gui.onClose(player.getUniqueId());
        storage.clearActive(player);
        hudTask.forgetPlayer(player.getUniqueId());
    }
}
