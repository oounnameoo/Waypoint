package com.example.waypoint;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Builds and manages a chest-inventory GUI for waypoint management.
 *
 * <pre>
 * Layout (54 slots):
 *   Rows 1–5 (slots 0–44) ── waypoint items, up to 45 per page
 *   Row 6    (slots 45–53) ── navigation bar:
 *     [45] ◀ Previous   (hidden on page 0)
 *     [46–48] filler glass
 *     [49] ➕ Add Here
 *     [50–52] filler glass
 *     [53] ▶ Next   (hidden on last page)
 * </pre>
 *
 * <p>
 * Each waypoint is shown as a colored concrete block:
 * <ul>
 * <li>Left-click → set as active (starts boss-bar HUD navigation)</li>
 * <li>Right-click → delete immediately</li>
 * </ul>
 *
 * <p>
 * The "Add Here" button closes the GUI and prompts the player to type a
 * name in chat. {@link MinimapListener} captures that message and calls
 * {@link #finishAddFromChat} to complete the addition.
 */
public class WaypointGUI {

    // ── Layout constants ──────────────────────────────────────────────────────
    private static final int INV_SIZE = 54;
    private static final int PAGE_SIZE = 45; // slots 0-44

    private static final int SLOT_PREV = 45;
    private static final int SLOT_ADD = 49;
    private static final int SLOT_NEXT = 53;

    // Concrete color palette (cycles by waypoint list-index)
    private static final Material[] PALETTE = {
            Material.LIME_CONCRETE,
            Material.CYAN_CONCRETE,
            Material.LIGHT_BLUE_CONCRETE,
            Material.YELLOW_CONCRETE,
            Material.ORANGE_CONCRETE,
            Material.RED_CONCRETE,
            Material.PURPLE_CONCRETE,
            Material.PINK_CONCRETE,
            Material.WHITE_CONCRETE,
            Material.LIGHT_GRAY_CONCRETE,
            Material.BLUE_CONCRETE,
            Material.GREEN_CONCRETE,
            Material.MAGENTA_CONCRETE,
            Material.BROWN_CONCRETE,
            Material.GRAY_CONCRETE,
            Material.BLACK_CONCRETE
    };

    // ── Per-player state ──────────────────────────────────────────────────────

    /** Tracks which Inventory objects belong to our GUI (for click detection). */
    private final Map<UUID, Inventory> openGuis = new HashMap<>();

    /** Current page index per player. */
    private final Map<UUID, Integer> pages = new HashMap<>();

    /**
     * Location stored when the player clicked "Add Here" — used when they
     * type the name in chat. {@code null} means the player is not in add-mode.
     */
    private final Map<UUID, Location> pendingAdds = new HashMap<>();

    // ── References ────────────────────────────────────────────────────────────

    private final WaypointManager storage;
    private final JavaPlugin plugin;

    // ─────────────────────────────────────────────────────────────────────────

    public WaypointGUI(WaypointManager storage, JavaPlugin plugin) {
        this.storage = storage;
        this.plugin = plugin;
    }

    // ── Public API ────────────────────────────────────────────────────────────

    /** Open (or refresh) the waypoint GUI for a player at the given page. */
    public void open(Player player, int page) {
        UUID uuid = player.getUniqueId();
        List<WaypointManager.Waypoint> wps = storage.getWaypoints(player);

        int totalPages = Math.max(1, (int) Math.ceil(wps.size() / (double) PAGE_SIZE));
        page = Math.clamp(page, 0, totalPages - 1);
        pages.put(uuid, page);

        // ── Build inventory ───────────────────────────────────────────────────
        Component title = Component.text("◈ Waypoints", NamedTextColor.GOLD, TextDecoration.BOLD)
                .append(Component.text("  —  Page " + (page + 1) + "/" + totalPages,
                        NamedTextColor.GRAY).decoration(TextDecoration.BOLD, false));

        Inventory inv = Bukkit.createInventory(null, INV_SIZE, title);

        // Fill nav row with glass panes
        ItemStack pane = filler();
        for (int i = 45; i < INV_SIZE; i++)
            inv.setItem(i, pane);

        // Waypoints
        Optional<WaypointManager.Waypoint> active = storage.getActive(player);
        int start = page * PAGE_SIZE;
        int end = Math.min(start + PAGE_SIZE, wps.size());

        for (int i = start; i < end; i++) {
            WaypointManager.Waypoint wp = wps.get(i);
            boolean isActive = active.map(a -> a.name().equals(wp.name())).orElse(false);
            inv.setItem(i - start, buildWaypointItem(wp, i, isActive, player.getLocation()));
        }

        // Navigation buttons
        if (page > 0)
            inv.setItem(SLOT_PREV, navItem(Material.ARROW, "◀ Previous Page", NamedTextColor.RED));
        if (page < totalPages - 1)
            inv.setItem(SLOT_NEXT, navItem(Material.ARROW, "▶ Next Page", NamedTextColor.GREEN));
        inv.setItem(SLOT_ADD, addItem());

        openGuis.put(uuid, inv);
        player.openInventory(inv);
    }

    /**
     * Returns {@code true} if the given inventory is one of our GUI inventories.
     * Used by {@link MinimapListener} to filter {@link InventoryClickEvent}s.
     */
    public boolean isGuiInventory(UUID uuid, Inventory inv) {
        return inv != null && inv.equals(openGuis.get(uuid));
    }

    /** Call when a player closes the GUI (cleanup). */
    public void onClose(UUID uuid) {
        openGuis.remove(uuid);
        pages.remove(uuid);
        // Note: pendingAdds is intentionally NOT cleared here —
        // the player may have closed via the "Add Here" button.
    }

    /** Returns true if this player is currently waiting to type a waypoint name. */
    public boolean isAwaitingName(UUID uuid) {
        return pendingAdds.containsKey(uuid);
    }

    /**
     * Complete the "Add Here" flow when the player types a name in chat.
     *
     * @param uuid the player's UUID
     * @param name the raw chat message (trimmed)
     * @return the newly added waypoint, or empty if aborted or name taken
     */
    public Optional<WaypointManager.Waypoint> finishAddFromChat(UUID uuid, String name) {
        Location loc = pendingAdds.remove(uuid);
        if (loc == null)
            return Optional.empty();

        if (name.equalsIgnoreCase("cancel"))
            return Optional.empty();

        WaypointManager.Waypoint wp = new WaypointManager.Waypoint(
                name, loc.getWorld().getName(), loc.getX(), loc.getY(), loc.getZ());

        Player player = Bukkit.getPlayer(uuid);
        if (player == null)
            return Optional.empty();

        boolean added = storage.addWaypoint(player, name, loc);
        return added ? Optional.of(wp) : Optional.empty();
    }

    // ── Click handler (called from MinimapListener) ───────────────────────────

    /**
     * Handle a click inside the GUI. Should only be called when
     * {@link #isGuiInventory} returns true for the clicked inventory.
     *
     * @param event the raw Bukkit event (already cancelled by the listener)
     */
    public void handleClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player))
            return;

        UUID uuid = player.getUniqueId();
        int slot = event.getRawSlot();
        int page = pages.getOrDefault(uuid, 0);

        // ── Navigation bar ────────────────────────────────────────────────────
        if (slot == SLOT_PREV) {
            open(player, page - 1);
            return;
        }
        if (slot == SLOT_NEXT) {
            open(player, page + 1);
            return;
        }
        if (slot == SLOT_ADD) {
            pendingAdds.put(uuid, player.getLocation());
            player.closeInventory();
            player.sendMessage(Component.text("Type the waypoint name in chat", NamedTextColor.YELLOW)
                    .append(Component.text(" (or type ", NamedTextColor.GRAY))
                    .append(Component.text("cancel", NamedTextColor.RED))
                    .append(Component.text(" to abort):", NamedTextColor.GRAY)));
            return;
        }

        // ── Waypoint slots (0–44) ─────────────────────────────────────────────
        if (slot < 0 || slot >= PAGE_SIZE)
            return;

        List<WaypointManager.Waypoint> wps = storage.getWaypoints(player);
        int index = page * PAGE_SIZE + slot;
        if (index >= wps.size())
            return;

        WaypointManager.Waypoint wp = wps.get(index);

        if (event.getClick() == ClickType.RIGHT) {
            // Delete
            storage.removeWaypoint(player, wp.name());
            player.sendMessage(Component.text("Waypoint ", NamedTextColor.RED)
                    .append(Component.text("\"" + wp.name() + "\"", NamedTextColor.WHITE))
                    .append(Component.text(" deleted.", NamedTextColor.RED)));
            // Refresh to the same (or previous) page if it's now empty
            int newMax = Math.max(0, wps.size() - 1);
            int newMaxPage = Math.max(0, (int) Math.ceil(newMax / (double) PAGE_SIZE) - 1);
            open(player, Math.min(page, newMaxPage));
        } else {
            // Navigate (left-click or any other click)
            storage.setActive(player, wp.name());
            player.sendMessage(Component.text("Navigating to ", NamedTextColor.GREEN)
                    .append(Component.text("\"" + wp.name() + "\"", NamedTextColor.GOLD, TextDecoration.BOLD))
                    .append(Component.text(".", NamedTextColor.GREEN)));
            open(player, page); // refresh to show the glow
        }
    }

    // ── Item builders ─────────────────────────────────────────────────────────

    private ItemStack buildWaypointItem(WaypointManager.Waypoint wp, int index, boolean active, Location playerLoc) {
        ItemStack item = new ItemStack(PALETTE[index % PALETTE.length]);
        ItemMeta meta = item.getItemMeta();

        NamedTextColor nameColor = active ? NamedTextColor.GOLD : NamedTextColor.WHITE;
        meta.displayName(Component.text(wp.name(), nameColor, TextDecoration.BOLD)
                .decoration(TextDecoration.ITALIC, false));

        // Distance (only meaningful when in the same world)
        String distLine;
        if (playerLoc.getWorld() != null && playerLoc.getWorld().getName().equals(wp.world())) {
            double dist = Math.sqrt(Math.pow(wp.x() - playerLoc.getX(), 2) +
                    Math.pow(wp.z() - playerLoc.getZ(), 2));
            distLine = dist >= 1000
                    ? String.format("%.1f km away", dist / 1000)
                    : String.format("%.0f m away", dist);
        } else {
            distLine = "World: " + wp.world();
        }

        List<Component> lore = new ArrayList<>();
        lore.add(plain(NamedTextColor.AQUA,
                String.format("X: %.0f  Y: %.0f  Z: %.0f", wp.x(), wp.y(), wp.z())));
        lore.add(plain(NamedTextColor.GRAY, distLine));
        lore.add(Component.empty());
        if (active) {
            lore.add(plain(NamedTextColor.GREEN, "✔ Currently navigating"));
        } else {
            lore.add(plain(NamedTextColor.YELLOW, "Left-click: Navigate"));
        }
        lore.add(plain(NamedTextColor.RED, "Right-click: Delete"));
        meta.lore(lore);

        if (active) {
            meta.addEnchant(Enchantment.UNBREAKING, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        }

        item.setItemMeta(meta);
        return item;
    }

    private ItemStack navItem(Material mat, String label, NamedTextColor color) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text(label, color, TextDecoration.BOLD)
                .decoration(TextDecoration.ITALIC, false));
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack addItem() {
        ItemStack item = new ItemStack(Material.NETHER_STAR);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text("➕ Add Waypoint Here", NamedTextColor.GREEN, TextDecoration.BOLD)
                .decoration(TextDecoration.ITALIC, false));
        List<Component> lore = new ArrayList<>();
        lore.add(plain(NamedTextColor.GRAY, "Saves your current location."));
        lore.add(plain(NamedTextColor.GRAY, "You will be prompted to type a name."));
        meta.lore(lore);
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack filler() {
        ItemStack item = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.empty());
        item.setItemMeta(meta);
        return item;
    }

    /** Convenience: non-italic, non-bold lore component. */
    private static Component plain(NamedTextColor color, String text) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }
}
