package com.example.waypoint;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Persists per-player waypoints to {@code waypoints.yml} in the plugin's data
 * folder, and provides lookups for the map renderer and GUI.
 *
 * <p>
 * Active-waypoint state (which waypoint the player is currently navigating
 * to) is kept in memory only — it resets on server restart intentionally.
 */
public class WaypointManager {

    /** A single named waypoint location. */
    public record Waypoint(String name, String world, double x, double y, double z) {

        /** Horizontal (XZ-plane) distance from this waypoint to the given coords. */
        public double horizontalDistanceTo(double px, double pz) {
            double dx = x - px, dz = z - pz;
            return Math.sqrt(dx * dx + dz * dz);
        }
    }

    private final JavaPlugin plugin;
    private final File file;
    private FileConfiguration config;

    /** In-memory active-waypoint selection per player (not persisted). */
    private final Map<UUID, String> activeWaypoints = new HashMap<>();

    // ─────────────────────────────────────────────────────────────────────────

    public WaypointManager(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "waypoints.yml");
        load();
    }

    // ── Load / Save ───────────────────────────────────────────────────────────

    private void load() {
        if (!plugin.getDataFolder().exists()) {
            // noinspection ResultOfMethodCallIgnored
            plugin.getDataFolder().mkdirs();
        }
        config = YamlConfiguration.loadConfiguration(file);
    }

    private void save() {
        try {
            config.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("Failed to save waypoints.yml: " + e.getMessage());
        }
    }

    // ── Mutations ─────────────────────────────────────────────────────────────

    /**
     * Add a waypoint for a player.
     * Returns {@code false} if a waypoint with that name already exists.
     */
    public boolean addWaypoint(Player player, String name, Location loc) {
        String path = player.getUniqueId() + "." + name;
        if (config.contains(path))
            return false;
        config.set(path + ".world", loc.getWorld().getName());
        config.set(path + ".x", loc.getX());
        config.set(path + ".y", loc.getY());
        config.set(path + ".z", loc.getZ());
        save();
        return true;
    }

    /**
     * Remove a waypoint by name.
     * Also clears the active selection if it pointed to this waypoint.
     * Returns {@code false} if no such waypoint existed.
     */
    public boolean removeWaypoint(Player player, String name) {
        String path = player.getUniqueId() + "." + name;
        if (!config.contains(path))
            return false;
        config.set(path, null);
        save();
        // Clear active if it was this one
        UUID uuid = player.getUniqueId();
        if (name.equalsIgnoreCase(activeWaypoints.get(uuid))) {
            activeWaypoints.remove(uuid);
        }
        return true;
    }

    // ── Active-waypoint navigation ────────────────────────────────────────────

    /** Set the active (navigating) waypoint for a player by name. */
    public void setActive(Player player, String name) {
        activeWaypoints.put(player.getUniqueId(), name);
    }

    /** Clear the active waypoint (hide HUD). */
    public void clearActive(Player player) {
        activeWaypoints.remove(player.getUniqueId());
    }

    /** Return the active waypoint for navigation, if any. */
    public Optional<Waypoint> getActive(Player player) {
        String name = activeWaypoints.get(player.getUniqueId());
        if (name == null)
            return Optional.empty();
        return getWaypoints(player).stream()
                .filter(wp -> wp.name().equalsIgnoreCase(name))
                .findFirst();
    }

    // ── Accessors ─────────────────────────────────────────────────────────────

    /** All waypoints belonging to this player across all worlds. */
    public List<Waypoint> getWaypoints(Player player) {
        List<Waypoint> result = new ArrayList<>();
        ConfigurationSection section = config.getConfigurationSection(player.getUniqueId().toString());
        if (section == null)
            return result;
        for (String name : section.getKeys(false)) {
            result.add(new Waypoint(
                    name,
                    section.getString(name + ".world", "world"),
                    section.getDouble(name + ".x"),
                    section.getDouble(name + ".y"),
                    section.getDouble(name + ".z")));
        }
        return result;
    }

    /**
     * All waypoints for this player that are in the given world (used by the
     * renderer).
     */
    public List<Waypoint> getWaypoints(Player player, World world) {
        return getWaypoints(player).stream()
                .filter(wp -> wp.world().equals(world.getName()))
                .toList();
    }

    /** All waypoint names for this player across all worlds. */
    public List<String> getWaypointNames(Player player) {
        ConfigurationSection section = config.getConfigurationSection(player.getUniqueId().toString());
        if (section == null)
            return List.of();
        return new ArrayList<>(section.getKeys(false));
    }
}
