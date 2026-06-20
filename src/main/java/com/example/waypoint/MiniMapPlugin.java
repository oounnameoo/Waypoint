package com.example.waypoint;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Arrays;
import java.util.List;

/**
 * MiniMap — waypoint manager plugin.
 *
 * <h3>Commands ({@code /minimap} or {@code /mm})</h3>
 * 
 * <pre>
 *   /minimap                        — open the waypoint GUI
 *   /minimap add [name]             — add waypoint at current location
 *   /minimap remove &lt;name&gt;          — remove a waypoint
 *   /minimap list                   — list all waypoints
 *   /minimap clear                  — stop navigating (hide HUD)
 * </pre>
 */
public class MiniMapPlugin extends JavaPlugin implements CommandExecutor {

    private WaypointManager waypointManager;
    private WaypointGUI waypointGUI;
    private HudTask hudTask;

    // ── Lifecycle ─────────────────────────────────────────────────────────────

    @Override
    public void onEnable() {
        waypointManager = new WaypointManager(this);
        waypointGUI = new WaypointGUI(waypointManager, this);
        hudTask = new HudTask(this, waypointManager);

        var command = getCommand("minimap");
        if (command != null)
            command.setExecutor(this);

        getServer().getPluginManager().registerEvents(
                new MinimapListener(this, waypointManager, waypointGUI, hudTask), this);

        hudTask.runTaskTimer(this, 0L, 10L); // update boss bar every 10 ticks ≈ 500 ms

        getLogger().info("MiniMap enabled.");
        getLogger().info("  • /minimap          — open waypoint picker GUI");
        getLogger().info("  • /minimap add <name> — save current location");
        getLogger().info("  • /minimap clear    — stop navigating");
    }

    @Override
    public void onDisable() {
        if (hudTask != null)
            hudTask.cancel();
        getLogger().info("MiniMap disabled.");
    }

    // ── Command ───────────────────────────────────────────────────────────────

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only players can use this command.");
            return true;
        }

        // No args → open GUI
        if (args.length == 0) {
            waypointGUI.open(player, 0);
            return true;
        }

        return switch (args[0].toLowerCase()) {
            // /minimap add [name]
            case "add" -> {
                if (args.length < 2) {
                    // Open GUI and let the player use "Add Here" button
                    waypointGUI.open(player, 0);
                    player.sendMessage("§eClick §f➕ Add Here §ein the GUI, or: §f/minimap add <name>");
                    yield true;
                }
                String name = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
                boolean added = waypointManager.addWaypoint(player, name, player.getLocation());
                player.sendMessage(added
                        ? "§aWaypoint §f\"" + name + "\" §aadded."
                        : "§cA waypoint named §f\"" + name + "\" §calready exists.");
                yield true;
            }
            // /minimap remove|delete <name>
            case "remove", "delete" -> {
                if (args.length < 2) {
                    player.sendMessage("§eUsage: §f/minimap remove <name>");
                    yield true;
                }
                boolean removed = waypointManager.removeWaypoint(player, args[1]);
                player.sendMessage(removed
                        ? "§aWaypoint §f\"" + args[1] + "\" §aremoved."
                        : "§cNo waypoint named §f\"" + args[1] + "\" §cwas found.");
                yield true;
            }
            // /minimap list
            case "list" -> {
                List<String> names = waypointManager.getWaypointNames(player);
                if (names.isEmpty()) {
                    player.sendMessage("§eYou have no waypoints. Add one via the GUI or §f/minimap add <name>§e.");
                } else {
                    player.sendMessage("§6Your waypoints §7(" + names.size() + ")§6: §f" + String.join(", ", names));
                }
                yield true;
            }
            // /minimap clear
            case "clear" -> {
                waypointManager.clearActive(player);
                hudTask.clearHud(player);
                player.sendMessage("§eActive waypoint cleared.");
                yield true;
            }
            default -> {
                player.sendMessage("§eUsage: §f/minimap [add <name>|remove <name>|list|clear]");
                yield true;
            }
        };
    }
}
