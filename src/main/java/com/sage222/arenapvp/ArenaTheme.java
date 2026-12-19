package com.sage222.arenapvp;

import org.bukkit.Material;

import java.util.Random;

public enum ArenaTheme {
    INDUSTRIAL(
            "Industrial Concrete",
            Material.GRAY_CONCRETE,
            Material.LIGHT_GRAY_CONCRETE,
            Material.STONE_BRICKS,
            Material.STONE_BRICK_STAIRS,
            Material.STONE_BRICK_SLAB,
            Material.IRON_BARS,
            Material.SEA_LANTERN
    ),
    SANDSTONE_RUINS(
            "Sandstone Ruins",
            Material.SANDSTONE,
            Material.SMOOTH_SANDSTONE,
            Material.CHISELED_SANDSTONE,
            Material.SANDSTONE_STAIRS,
            Material.SANDSTONE_SLAB,
            Material.SPRUCE_FENCE,
            Material.GLOWSTONE
    ),
    DEEPSLATE_BUNKER(
            "Deepslate Bunker",
            Material.COBBLED_DEEPSLATE,
            Material.DEEPSLATE_BRICKS,
            Material.POLISHED_DEEPSLATE,
            Material.DEEPSLATE_BRICK_STAIRS,
            Material.DEEPSLATE_BRICK_SLAB,
            Material.IRON_BARS,
            Material.SEA_LANTERN
    ),
    TIMBER_TOWN(
            "Timber & Brick Town",
            Material.OAK_PLANKS,
            Material.BRICKS,
            Material.STRIPPED_SPRUCE_LOG,
            Material.OAK_STAIRS,
            Material.OAK_SLAB,
            Material.OAK_FENCE,
            Material.GLOWSTONE
    ),
    QUARTZ_SCIFI(
            "Quartz Sci-Fi",
            Material.SMOOTH_QUARTZ,
            Material.CYAN_TERRACOTTA,
            Material.QUARTZ_PILLAR,
            Material.QUARTZ_STAIRS,
            Material.QUARTZ_SLAB,
            Material.LIGHT_BLUE_STAINED_GLASS_PANE,
            Material.SEA_LANTERN
    );

    public final String displayName;
    public final Material floor;
    public final Material wall;
    public final Material accent;
    public final Material stairs;
    public final Material slab;
    public final Material railing;
    public final Material light;

    ArenaTheme(String displayName, Material floor, Material wall, Material accent,
               Material stairs, Material slab, Material railing, Material light) {
        this.displayName = displayName;
        this.floor = floor;
        this.wall = wall;
        this.accent = accent;
        this.stairs = stairs;
        this.slab = slab;
        this.railing = railing;
        this.light = light;
    }

    public static ArenaTheme randomDifferent(ArenaTheme previous, Random rng) {
        ArenaTheme[] all = values();
        ArenaTheme chosen = all[rng.nextInt(all.length)];
        if (previous != null && all.length > 1) {
            while (chosen == previous) {
                chosen = all[rng.nextInt(all.length)];
            }
        }
        return chosen;
    }
}
