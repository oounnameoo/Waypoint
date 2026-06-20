package com.example.waypoint;

import org.bukkit.Material;

import java.awt.Color;
import java.util.HashMap;
import java.util.Map;

/**
 * Maps common block types to an approximate top-down color, so the
 * minimap renders something resembling vanilla map colors.
 * Anything not listed falls back to a neutral stone-gray.
 */
public final class BlockColors {

    private static final Map<Material, Color> COLORS = new HashMap<>();
    private static final Color DEFAULT_COLOR = new Color(128, 128, 128);

    static {
        // Ground / terrain
        put(Material.GRASS_BLOCK, 95, 159, 53);
        put(Material.DIRT, 134, 96, 67);
        put(Material.COARSE_DIRT, 121, 85, 58);
        put(Material.PODZOL, 90, 60, 30);
        put(Material.MYCELIUM, 110, 90, 110);
        put(Material.SAND, 219, 211, 160);
        put(Material.RED_SAND, 169, 90, 33);
        put(Material.GRAVEL, 136, 126, 122);
        put(Material.STONE, 128, 128, 128);
        put(Material.DEEPSLATE, 80, 80, 84);
        put(Material.ANDESITE, 132, 132, 132);
        put(Material.DIORITE, 188, 188, 188);
        put(Material.GRANITE, 150, 100, 80);
        put(Material.CALCITE, 220, 220, 215);
        put(Material.TUFF, 108, 110, 100);
        put(Material.TERRACOTTA, 152, 94, 68);
        put(Material.FARMLAND, 110, 80, 50);
        put(Material.BEDROCK, 50, 50, 50);

        // Water / liquids / ice
        put(Material.WATER, 64, 113, 199);
        put(Material.LAVA, 207, 92, 32);
        put(Material.ICE, 160, 210, 255);
        put(Material.PACKED_ICE, 150, 200, 250);
        put(Material.BLUE_ICE, 110, 170, 255);

        // Snow
        put(Material.SNOW, 248, 248, 248);
        put(Material.SNOW_BLOCK, 248, 248, 248);
        put(Material.POWDER_SNOW, 250, 250, 250);

        // Logs
        put(Material.OAK_LOG, 113, 89, 56);
        put(Material.SPRUCE_LOG, 89, 64, 38);
        put(Material.BIRCH_LOG, 216, 207, 165);
        put(Material.JUNGLE_LOG, 122, 92, 53);
        put(Material.ACACIA_LOG, 168, 90, 50);
        put(Material.DARK_OAK_LOG, 66, 43, 23);
        put(Material.MANGROVE_LOG, 116, 62, 60);
        put(Material.CHERRY_LOG, 230, 200, 200);

        // Leaves
        put(Material.OAK_LEAVES, 60, 110, 35);
        put(Material.SPRUCE_LEAVES, 50, 90, 50);
        put(Material.BIRCH_LEAVES, 110, 140, 60);
        put(Material.JUNGLE_LEAVES, 55, 120, 35);
        put(Material.ACACIA_LEAVES, 95, 130, 50);
        put(Material.DARK_OAK_LEAVES, 45, 85, 30);
        put(Material.MANGROVE_LEAVES, 70, 120, 60);
        put(Material.AZALEA_LEAVES, 100, 140, 70);
        put(Material.CHERRY_LEAVES, 250, 195, 210);

        // Nether / End
        put(Material.NETHERRACK, 110, 53, 51);
        put(Material.SOUL_SAND, 84, 64, 51);
        put(Material.SOUL_SOIL, 75, 60, 50);
        put(Material.BASALT, 80, 80, 90);
        put(Material.BLACKSTONE, 42, 36, 41);
        put(Material.END_STONE, 219, 219, 162);
        put(Material.OBSIDIAN, 20, 18, 30);

        // Grass / plant cover at the surface
        put(Material.SHORT_GRASS, 95, 159, 53);
        put(Material.TALL_GRASS, 95, 159, 53);
    }

    private static void put(Material material, int r, int g, int b) {
        COLORS.put(material, new Color(r, g, b));
    }

    public static Color getColor(Material material) {
        return COLORS.getOrDefault(material, DEFAULT_COLOR);
    }

    private BlockColors() {
    }
}
