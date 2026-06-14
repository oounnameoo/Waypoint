package com.example.minimap;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.title.Title;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Repeating task (every 10 ticks ≈ 500 ms) that:
 *  1. Checks if the player has arrived (horizontal distance < 5 m) → clears navigation.
 *  2. Spawns a vertical beacon column of END_ROD particles at the waypoint (≤150 m).
 *  3. Updates the boss-bar HUD with direction arrow + distance.
 *
 * Compass math (Minecraft coords: North = −Z, East = +X):
 *   wpBearing     = atan2(dx, −dz)               → 0 = North, CW
 *   playerBearing = ((yaw + 180) % 360 + 360) % 360
 *   relAngle      = (wpBearing − playerBearing + 360) % 360
 *                   0 = ahead, 90 = right, 180 = behind, 270 = left
 */
public class HudTask extends BukkitRunnable {

    private static final String[] COMPASS_DIRS = { "N", "NE", "E", "SE", "S", "SW", "W", "NW" };
    private static final String[] ARROWS       = { "↑", "↗", "→", "↘", "↓", "↙", "←", "↖" };

    /** Horizontal distance (metres) at which navigation is auto-completed. */
    private static final double ARRIVAL_DISTANCE = 5.0;

    /** Beyond this horizontal distance the beacon column is not spawned. */
    private static final double BEACON_MAX_RANGE = 150.0;

    /** Vertical height of the beacon column above the waypoint Y. */
    private static final double BEACON_HEIGHT = 80.0;

    /** Vertical gap between consecutive beacon particles (blocks). */
    private static final double BEACON_STEP = 3.0;

    private final JavaPlugin      plugin;
    private final WaypointManager storage;

    /** Per-player boss bar instances — created once, title updated each tick. */
    private final Map<UUID, BossBar> bars = new HashMap<>();

    public HudTask(JavaPlugin plugin, WaypointManager storage) {
        this.plugin  = plugin;
        this.storage = storage;
    }

    @Override
    public void run() {
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            Optional<WaypointManager.Waypoint> optWp = storage.getActive(player);

            if (optWp.isEmpty()) {
                hideBar(player);
                continue;
            }

            WaypointManager.Waypoint wp = optWp.get();
            double  px        = player.getX();
            double  pz        = player.getZ();
            boolean sameWorld = wp.world().equals(player.getWorld().getName());

            if (sameWorld) {
                double dist = wp.horizontalDistanceTo(px, pz);

                // ── Arrival ───────────────────────────────────────────────────
                if (dist < ARRIVAL_DISTANCE) {
                    storage.clearActive(player);
                    hideBar(player);
                    player.showTitle(Title.title(
                        Component.text("✔ Arrived!", NamedTextColor.GREEN, TextDecoration.BOLD),
                        Component.text(wp.name(), NamedTextColor.GOLD),
                        Title.Times.times(
                            Duration.ofMillis(200),
                            Duration.ofMillis(2500),
                            Duration.ofMillis(500)
                        )
                    ));
                    player.playSound(player.getLocation(),
                            Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.2f);
                    continue;
                }

                // ── Beacon column ─────────────────────────────────────────────
                if (dist <= BEACON_MAX_RANGE) {
                    spawnBeaconColumn(player, wp);
                }

                // ── Boss-bar HUD (same world) ──────────────────────────────────
                String distStr = dist >= 1000
                        ? String.format("%.1f km", dist / 1000)
                        : String.format("%.0f m", dist);
                String compassDir = compassDirection(px, pz, wp.x(), wp.z());
                String arrow      = relativeArrow(
                        player.getLocation().getYaw(), px, pz, wp.x(), wp.z());

                showOrUpdateBar(player,
                    Component.text("🧭 ", NamedTextColor.GOLD)
                        .append(Component.text(wp.name(), NamedTextColor.WHITE, TextDecoration.BOLD))
                        .append(Component.text("   " + arrow + " " + compassDir, NamedTextColor.YELLOW))
                        .append(Component.text("  |  ", NamedTextColor.DARK_GRAY))
                        .append(Component.text(distStr, NamedTextColor.AQUA))
                );

            } else {
                // ── Boss-bar HUD (different world) ────────────────────────────
                showOrUpdateBar(player,
                    Component.text("🧭 ", NamedTextColor.GOLD)
                        .append(Component.text(wp.name(), NamedTextColor.WHITE, TextDecoration.BOLD))
                        .append(Component.text("  |  ", NamedTextColor.DARK_GRAY))
                        .append(Component.text("Different world", NamedTextColor.GRAY))
                );
            }
        }
    }

    // ── Public API ────────────────────────────────────────────────────────────

    /** Hides the HUD for this player immediately (e.g. on /waypoint clear). */
    public void clearHud(Player player) {
        hideBar(player);
    }

    /** Frees the boss bar when a player disconnects to prevent memory leaks. */
    public void forgetPlayer(UUID uuid) {
        bars.remove(uuid);
    }

    // ── Beacon ────────────────────────────────────────────────────────────────

    /**
     * Spawns a vertical column of {@link Particle#END_ROD} particles directly
     * above the waypoint, visible only to the navigating player.
     * A small burst of {@link Particle#CRIT} marks the exact ground location.
     */
    private void spawnBeaconColumn(Player player, WaypointManager.Waypoint wp) {
        double x = wp.x(), z = wp.z(), baseY = wp.y();

        // Vertical beam
        for (double y = baseY; y <= baseY + BEACON_HEIGHT; y += BEACON_STEP) {
            player.spawnParticle(Particle.END_ROD, x, y, z,
                    1, 0.0, 0.0, 0.0, 0.02);
        }

        // Ground pulse marker — small horizontal spread at waypoint level
        player.spawnParticle(Particle.CRIT, x, baseY, z,
                6, 0.4, 0.1, 0.4, 0.05);
    }

    // ── Boss bar helpers ──────────────────────────────────────────────────────

    private void showOrUpdateBar(Player player, Component title) {
        UUID    uuid = player.getUniqueId();
        BossBar bar  = bars.get(uuid);
        if (bar == null) {
            bar = BossBar.bossBar(title, 0.0f, BossBar.Color.YELLOW, BossBar.Overlay.PROGRESS);
            bars.put(uuid, bar);
        } else {
            bar.name(title);
        }
        player.showBossBar(bar);
    }

    private void hideBar(Player player) {
        BossBar bar = bars.get(player.getUniqueId());
        if (bar != null) player.hideBossBar(bar);
    }

    // ── Compass math ──────────────────────────────────────────────────────────

    private static String compassDirection(double px, double pz, double wx, double wz) {
        double angle = Math.toDegrees(Math.atan2(wx - px, -(wz - pz)));
        if (angle < 0) angle += 360;
        return COMPASS_DIRS[(int) ((angle + 22.5) / 45) % 8];
    }

    private static String relativeArrow(float yaw, double px, double pz, double wx, double wz) {
        double wpBearing = Math.toDegrees(Math.atan2(wx - px, -(wz - pz)));
        if (wpBearing < 0) wpBearing += 360;
        double playerBearing = ((yaw + 180) % 360 + 360) % 360;
        double rel = (wpBearing - playerBearing + 360) % 360;
        return ARROWS[(int) ((rel + 22.5) / 45) % 8];
    }
}
