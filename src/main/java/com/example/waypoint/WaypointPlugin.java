package com.example.waypoint;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Arrays;
import java.util.List;

/**
 * Waypoint — main plugin entry point.
 *
 * <h3>Commands ({@code /waypoint} or {@code /wp})</h3>
 * 
 * <pre>
 *   /waypoint                   — open the waypoint GUI
 *   /waypoint add &lt;name&gt;        — save current location as a waypoint
 *   /waypoint remove &lt;name&gt;     — remove a waypoint
 *   /waypoint list              — list all waypoint names
 *   /waypoint clear             — stop navigating (hide HUD)
 * </pre>
 */
public class WaypointPlugin extends JavaPlugin implements CommandExecutor {

    private WaypointManager waypointManager;
    private WaypointGUI waypointGUI;
    private HudTask hudTask;

    // ── Lifecycle ─────────────────────────────────────────────────────────────

    @Override
    public void onEnable() {
        waypointManager = new WaypointManager(this);
        waypointGUI = new WaypointGUI(waypointManager, this);
        hudTask = new HudTask(this, waypointManager);

        var command = getCommand("waypoint");
        if (command != null)
            command.setExecutor(this);

        getServer().getPluginManager().registerEvents(
                new MinimapListener(this, waypointManager, waypointGUI, hudTask), this);

        hudTask.runTaskTimer(this, 0L, 10L); // boss bar + beacon update every ~500 ms

        getLogger().info("Waypoint enabled.");
        getLogger().info("  • /waypoint        — open waypoint picker GUI");
        getLogger().info("  • /waypoint add <name> — save current location");
        getLogger().info("  • /waypoint clear  — stop navigating");
    }

    @Override
    public void onDisable() {
        if (hudTask != null)
            hudTask.cancel();
        getLogger().info("Waypoint disabled.");
    }

    // ── Command ───────────────────────────────────────────────────────────────

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only players can use this command.");
            return true;
        }

        if (args.length == 0) {
            waypointGUI.open(player, 0);
            return true;
        }

        return switch (args[0].toLowerCase()) {
            case "add" -> {
                if (args.length < 2) {
                    waypointGUI.open(player, 0);
                    player.sendMessage("§eClick §f➕ Add Here §ein the GUI, or: §f/waypoint add <name>");
                    yield true;
                }
                String name = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
                boolean added = waypointManager.addWaypoint(player, name, player.getLocation());
                player.sendMessage(added
                        ? "§aWaypoint §f\"" + name + "\" §aadded."
                        : "§cA waypoint named §f\"" + name + "\" §calready exists.");
                yield true;
            }
            case "remove", "delete" -> {
                if (args.length < 2) {
                    player.sendMessage("§eUsage: §f/waypoint remove <name>");
                    yield true;
                }
                boolean removed = waypointManager.removeWaypoint(player, args[1]);
                player.sendMessage(removed
                        ? "§aWaypoint §f\"" + args[1] + "\" §aremoved."
                        : "§cNo waypoint named §f\"" + args[1] + "\" §cwas found.");
                yield true;
            }
            case "list" -> {
                List<String> names = waypointManager.getWaypointNames(player);
                if (names.isEmpty()) {
                    player.sendMessage("§eNo waypoints saved. Add one with §f/waypoint add <name>§e.");
                } else {
                    player.sendMessage("§6Waypoints §7(" + names.size() + ")§6: §f"
                            + String.join(", ", names));
                }
                yield true;
            }
            case "clear" -> {
                waypointManager.clearActive(player);
                hudTask.clearHud(player);
                player.sendMessage("§eNavigation cleared.");
                yield true;
            }
            default -> {
                player.sendMessage("§eUsage: §f/waypoint [add <name>|remove <name>|list|clear]");
                yield true;
            }
        };
    }
}
