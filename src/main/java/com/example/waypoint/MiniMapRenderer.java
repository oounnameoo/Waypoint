package com.example.waypoint;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.map.MapCanvas;
import org.bukkit.map.MapPalette;
import org.bukkit.map.MapRenderer;
import org.bukkit.map.MapView;

import java.awt.Color;
import java.util.Collection;

/**
 * Renders a live, scrolling top-down view of the world around the holding
 * player onto a vanilla map item, plus several minimap-mod-style overlays:
 * a player/mob radar, cardinal direction labels, coordinates, and waypoints.
 *
 * The area covered scales with the map's zoom level (MapView.Scale), just
 * like a vanilla map.
 */
public class MiniMapRenderer extends MapRenderer {

    private static final int CANVAS_SIZE = 128;
    private static final int HALF = CANVAS_SIZE / 2;

    // Full recompute happens every REFRESH_INTERVAL_TICKS calls to render().
    private static final int REFRESH_INTERVAL_TICKS = 20;

    // Radar range is capped regardless of zoom level, to avoid scanning huge
    // areas for entities when zoomed far out.
    private static final int MAX_ENTITY_RADIUS = 128;

    private final WaypointManager waypoints;

    private int tickCounter = 0;
    private boolean initialized = false;

    public MiniMapRenderer(WaypointManager waypoints) {
        // We do our own full-canvas drawing, no need for the contextual cursor layer
        super(false);
        this.waypoints = waypoints;
    }

    @Override
    public void render(MapView map, MapCanvas canvas, Player player) {
        tickCounter++;
        if (initialized && tickCounter % REFRESH_INTERVAL_TICKS != 0) {
            return;
        }
        initialized = true;

        World world = player.getWorld();
        Location playerLoc = player.getLocation();
        int playerX = playerLoc.getBlockX();
        int playerZ = playerLoc.getBlockZ();

        // MapView.Scale ordinal: CLOSEST=0, CLOSE=1, NORMAL=2, FAR=3, FARTHEST=4
        // blocksPerPixel = 2^scale (1, 2, 4, 8, 16)
        int blocksPerPixel = 1 << map.getScale().getValue();

        drawTerrain(canvas, world, playerX, playerZ, blocksPerPixel);
        drawWaypoints(canvas, player, world, playerLoc, blocksPerPixel);
        drawEntities(canvas, player, blocksPerPixel);
        drawPlayerMarker(canvas);
        drawCardinalDirections(canvas);
        drawCoordinates(canvas, playerLoc);
    }

    private void drawTerrain(MapCanvas canvas, World world, int playerX, int playerZ, int blocksPerPixel) {
        for (int y = 0; y < CANVAS_SIZE; y++) {
            for (int x = 0; x < CANVAS_SIZE; x++) {
                int worldX = playerX + (x - HALF) * blocksPerPixel;
                int worldZ = playerZ + (y - HALF) * blocksPerPixel;

                Color color;
                if (world.isChunkLoaded(worldX >> 4, worldZ >> 4)) {
                    Block highest = world.getHighestBlockAt(worldX, worldZ);
                    color = BlockColors.getColor(highest.getType());
                } else {
                    // Unloaded chunk - draw as unexplored/black rather than
                    // forcing the chunk to load
                    color = Color.BLACK;
                }
                canvas.setPixel(x, y, MapPalette.matchColor(color));
            }
        }
    }

    /** Small red cross marking the player's own position at the canvas center. */
    private void drawPlayerMarker(MapCanvas canvas) {
        byte markerColor = MapPalette.matchColor(Color.RED);
        canvas.setPixel(HALF, HALF, markerColor);
        canvas.setPixel(HALF - 1, HALF, markerColor);
        canvas.setPixel(HALF + 1, HALF, markerColor);
        canvas.setPixel(HALF, HALF - 1, markerColor);
        canvas.setPixel(HALF, HALF + 1, markerColor);
    }

    /** N/S/E/W labels at the edges. Vanilla maps are always oriented north-up. */
    private void drawCardinalDirections(MapCanvas canvas) {
        byte color = MapPalette.matchColor(Color.WHITE);
        PixelFont.drawText(canvas, HALF - 2, 1, "N", color);
        PixelFont.drawText(canvas, HALF - 2, CANVAS_SIZE - 6, "S", color);
        PixelFont.drawText(canvas, 1, HALF - 3, "W", color);
        PixelFont.drawText(canvas, CANVAS_SIZE - 4, HALF - 3, "E", color);
    }

    /** Player's X,Y,Z in the bottom-left corner. */
    private void drawCoordinates(MapCanvas canvas, Location loc) {
        byte color = MapPalette.matchColor(Color.WHITE);
        String text = loc.getBlockX() + "," + loc.getBlockY() + "," + loc.getBlockZ();
        PixelFont.drawText(canvas, 2, CANVAS_SIZE - 6, text, color);
    }

    /**
     * Plots nearby living entities as colored dots: cyan for other players,
     * red for hostile mobs, yellow for everything else (animals, villagers,
     * etc.). Entities outside the visible area (or beyond MAX_ENTITY_RADIUS)
     * are skipped.
     */
    private void drawEntities(MapCanvas canvas, Player player, int blocksPerPixel) {
        double radius = Math.min(HALF * (double) blocksPerPixel, MAX_ENTITY_RADIUS);
        Location playerLoc = player.getLocation();
        Collection<Entity> nearby = player.getNearbyEntities(radius, 64, radius);

        for (Entity entity : nearby) {
            if (!(entity instanceof LivingEntity living) || living.isDead()) {
                continue;
            }

            double dx = entity.getLocation().getX() - playerLoc.getX();
            double dz = entity.getLocation().getZ() - playerLoc.getZ();

            int px = HALF + (int) Math.round(dx / blocksPerPixel);
            int py = HALF + (int) Math.round(dz / blocksPerPixel);

            if (px < 1 || px > CANVAS_SIZE - 2 || py < 1 || py > CANVAS_SIZE - 2) {
                continue; // off-canvas
            }

            Color color;
            if (entity instanceof Player) {
                color = Color.CYAN;
            } else if (entity instanceof Monster) {
                color = Color.RED;
            } else {
                color = Color.YELLOW;
            }

            byte mapColor = MapPalette.matchColor(color);
            canvas.setPixel(px, py, mapColor);
            canvas.setPixel(px + 1, py, mapColor);
            canvas.setPixel(px, py + 1, mapColor);
            canvas.setPixel(px + 1, py + 1, mapColor);
        }
    }

    /**
     * Plots saved waypoints as magenta diamonds. Waypoints outside the
     * visible area are clamped to the nearest edge, giving a rough
     * directional indicator toward them.
     */
    private void drawWaypoints(MapCanvas canvas, Player player, World world, Location playerLoc, int blocksPerPixel) {
        byte color = MapPalette.matchColor(Color.MAGENTA);

        for (WaypointManager.Waypoint wp : waypoints.getWaypoints(player, world)) {
            double dx = wp.x() - playerLoc.getX();
            double dz = wp.z() - playerLoc.getZ();

            int px = HALF + (int) Math.round(dx / blocksPerPixel);
            int py = HALF + (int) Math.round(dz / blocksPerPixel);

            // Clamp to canvas edges so off-screen waypoints still show
            px = Math.max(2, Math.min(CANVAS_SIZE - 3, px));
            py = Math.max(2, Math.min(CANVAS_SIZE - 3, py));

            canvas.setPixel(px, py, color);
            canvas.setPixel(px - 1, py, color);
            canvas.setPixel(px + 1, py, color);
            canvas.setPixel(px, py - 1, color);
            canvas.setPixel(px, py + 1, color);
        }
    }

    /**
     * Forces the next render() call to do a full recompute instead of
     * skipping based on the refresh interval. Used after the zoom level
     * changes so the new area is drawn immediately.
     */
    public void forceRefresh() {
        initialized = false;
        tickCounter = 0;
    }
}
