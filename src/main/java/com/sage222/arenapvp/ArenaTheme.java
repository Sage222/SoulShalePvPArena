package com.sage222.arenapvp;

import org.bukkit.Material;

import java.util.Random;

public enum ArenaTheme {
    HIGHLAND_VILLAGE(
            "Highland Village",
            Material.GRASS_BLOCK,
            Material.DIRT_PATH,
            Material.COBBLESTONE,
            Material.OAK_PLANKS,
            Material.DARK_OAK_LOG,
            Material.SPRUCE_STAIRS,
            Material.OAK_FENCE,
            Material.OAK_LEAVES,
            Material.LANTERN
    ),
    DESERT_CANYON(
            "Desert Oasis & Ruins",
            Material.SAND,
            Material.SMOOTH_SANDSTONE,
            Material.SANDSTONE,
            Material.TERRACOTTA,
            Material.ACACIA_LOG,
            Material.SANDSTONE_STAIRS,
            Material.SPRUCE_FENCE,
            Material.ACACIA_LEAVES,
            Material.GLOWSTONE
    ),
    ALPINE_OUTPOST(
            "Alpine Timber Outpost",
            Material.PODZOL,
            Material.GRAVEL,
            Material.STONE_BRICKS,
            Material.SPRUCE_PLANKS,
            Material.SPRUCE_LOG,
            Material.STONE_BRICK_STAIRS,
            Material.SPRUCE_FENCE,
            Material.SPRUCE_LEAVES,
            Material.LANTERN
    ),
    ANCIENT_CITADEL(
            "Ancient Stone Citadel",
            Material.MOSS_BLOCK,
            Material.COBBLESTONE,
            Material.DEEPSLATE_BRICKS,
            Material.STONE_BRICKS,
            Material.POLISHED_DEEPSLATE,
            Material.DEEPSLATE_BRICK_STAIRS,
            Material.IRON_BARS,
            Material.AZALEA_LEAVES,
            Material.SEA_LANTERN
    ),
    BRICK_DISTRICT(
            "Old Brick District",
            Material.STONE,
            Material.COBBLESTONE,
            Material.BRICKS,
            Material.OAK_PLANKS,
            Material.STRIPPED_DARK_OAK_LOG,
            Material.BRICK_STAIRS,
            Material.DARK_OAK_FENCE,
            Material.OAK_LEAVES,
            Material.LANTERN
    );

    public final String displayName;
    public final Material ground;
    public final Material path;
    public final Material stone;
    public final Material wall;
    public final Material pillar;
    public final Material stairs;
    public final Material fence;
    public final Material leaves;
    public final Material light;

    ArenaTheme(String displayName, Material ground, Material path, Material stone,
               Material wall, Material pillar, Material stairs, Material fence,
               Material leaves, Material light) {
        this.displayName = displayName;
        this.ground = ground;
        this.path = path;
        this.stone = stone;
        this.wall = wall;
        this.pillar = pillar;
        this.stairs = stairs;
        this.fence = fence;
        this.leaves = leaves;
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
