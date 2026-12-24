package com.sage222.arenapvp;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Directional;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Generates 10 genuinely distinct 128x128 PvP arenas surrounded by indestructible glass walls.
 * Every arena features numerous 3-storey structures, abundant trees/boulders/cover, and verticality.
 */
public class ArenaGenerator {

    public static final int ORIGIN_X = -64;
    public static final int ORIGIN_Y = 100;
    public static final int ORIGIN_Z = -64;
    public static final int ARENA_SIZE = 128;
    public static final int WALL_HEIGHT = 28;

    public enum MapArchetype {
        CANYON_GORGE("Canyon Gorge"),
        SKY_ISLANDS("Sky Islands"),
        CITADEL_KEEP("Citadel Keep"),
        HILLTOP_VILLAGE("Hilltop Village"),
        CONTAINER_YARD("Container Yard"),
        JUNGLE_TEMPLE("Jungle Temple"),
        ALPINE_LODGE("Alpine Ski Lodge"),
        DESERT_BAZAAR("Desert Bazaar"),
        SUNKEN_COLOSSEUM("Sunken Colosseum"),
        NEON_ROOFTOPS("Neon Rooftops");

        public final String displayName;
        MapArchetype(String displayName) {
            this.displayName = displayName;
        }
    }

    private final Random rng = new Random();
    private final List<Location> spawnPoints = new ArrayList<>();
    private final List<MapArchetype> layoutBag = new ArrayList<>();
    private MapArchetype currentArchetype = MapArchetype.CANYON_GORGE;
    private ArenaTheme currentTheme = ArenaTheme.HIGHLAND_VILLAGE;

    public ArenaTheme getCurrentTheme() {
        return currentTheme;
    }

    public MapArchetype getCurrentArchetype() {
        return currentArchetype;
    }

    public String getCurrentMapName() {
        return currentArchetype.displayName;
    }

    public List<Location> getSpawnPoints() {
        return spawnPoints;
    }

    public boolean isProtectedBlock(Block b) {
        if (b == null) return true;
        int x = b.getX();
        int y = b.getY();
        int z = b.getZ();

        if (y <= ORIGIN_Y) return true;
        if (y >= ORIGIN_Y + WALL_HEIGHT) return true;
        if (x <= ORIGIN_X - 1 || x >= ORIGIN_X + ARENA_SIZE) return true;
        if (z <= ORIGIN_Z - 1 || z >= ORIGIN_Z + ARENA_SIZE) return true;

        Material type = b.getType();
        return type == Material.BEDROCK || type == Material.BARRIER || type == Material.GLASS;
    }

    private MapArchetype nextArchetype() {
        if (layoutBag.isEmpty()) {
            Collections.addAll(layoutBag, MapArchetype.values());
            Collections.shuffle(layoutBag, rng);
            if (layoutBag.size() > 1 && layoutBag.get(0) == currentArchetype) {
                Collections.swap(layoutBag, 0, layoutBag.size() - 1);
            }
        }
        return layoutBag.remove(0);
    }

    public ArenaTheme generateNewArena(World world) {
        currentArchetype = nextArchetype();
        currentTheme = ArenaTheme.randomDifferent(currentTheme, rng);
        spawnPoints.clear();

        Material baseFloor = switch (currentArchetype) {
            case CANYON_GORGE -> Material.SAND;
            case SKY_ISLANDS -> Material.SANDSTONE;
            case CITADEL_KEEP -> Material.MOSS_BLOCK;
            case HILLTOP_VILLAGE -> Material.GRASS_BLOCK;
            case CONTAINER_YARD -> Material.GRAY_CONCRETE;
            case JUNGLE_TEMPLE -> Material.PODZOL;
            case ALPINE_LODGE -> Material.SNOW_BLOCK;
            case DESERT_BAZAAR -> Material.SMOOTH_SANDSTONE;
            case SUNKEN_COLOSSEUM -> Material.COBBLESTONE;
            case NEON_ROOFTOPS -> Material.BLACK_CONCRETE;
        };

        for (int x = -1; x <= ARENA_SIZE; x++) {
            for (int z = -1; z <= ARENA_SIZE; z++) {
                boolean isBorder = (x == -1 || x == ARENA_SIZE || z == -1 || z == ARENA_SIZE);
                int wx = ORIGIN_X + x;
                int wz = ORIGIN_Z + z;

                setBlock(world, wx, ORIGIN_Y - 1, wz, Material.BEDROCK);
                setBlock(world, wx, ORIGIN_Y, wz, isBorder ? currentTheme.stone : baseFloor);

                for (int y = 1; y <= WALL_HEIGHT; y++) {
                    if (isBorder) {
                        setBlock(world, wx, ORIGIN_Y + y, wz,
                                (y == WALL_HEIGHT) ? Material.BARRIER : Material.GLASS);
                    } else {
                        setBlock(world, wx, ORIGIN_Y + y, wz, Material.AIR);
                    }
                }
                setBlock(world, wx, ORIGIN_Y + WALL_HEIGHT + 1, wz, Material.BARRIER);
            }
        }

        switch (currentArchetype) {
            case CANYON_GORGE -> buildCanyonGorge(world);
            case SKY_ISLANDS -> buildSkyIslands(world);
            case CITADEL_KEEP -> buildCitadelKeep(world);
            case HILLTOP_VILLAGE -> buildHilltopVillage(world);
            case CONTAINER_YARD -> buildContainerYard(world);
            case JUNGLE_TEMPLE -> buildJungleTemple(world);
            case ALPINE_LODGE -> buildAlpineLodge(world);
            case DESERT_BAZAAR -> buildDesertBazaar(world);
            case SUNKEN_COLOSSEUM -> buildSunkenColosseum(world);
            case NEON_ROOFTOPS -> buildNeonRooftops(world);
        }

        // Clean up stray dropped items
        for (Entity e : world.getEntities()) {
            if (e instanceof Item) {
                Location loc = e.getLocation();
                if (loc.getBlockX() >= ORIGIN_X - 2 && loc.getBlockX() <= ORIGIN_X + ARENA_SIZE + 2
                        && loc.getBlockZ() >= ORIGIN_Z - 2 && loc.getBlockZ() <= ORIGIN_Z + ARENA_SIZE + 2) {
                    e.remove();
                }
            }
        }

        if (spawnPoints.isEmpty()) {
            spawnPoints.add(new Location(world, ORIGIN_X + 64.5, ORIGIN_Y + 2.0, ORIGIN_Z + 64.5));
        }

        return currentTheme;
    }

    // =========================================================================
    // 1. CANYON GORGE
    // =========================================================================
    private void buildCanyonGorge(World world) {
        int y0 = ORIGIN_Y;
        boolean swapAxis = rng.nextBoolean();

        for (int x = 0; x < ARENA_SIZE; x++) {
            for (int z = 0; z < ARENA_SIZE; z++) {
                int u = swapAxis ? z : x;
                int v = swapAxis ? x : z;
                double center = 64.0 + Math.sin(v * 0.06) * 9.0;
                double dist = Math.abs(u - center);

                int wx = ORIGIN_X + x;
                int wz = ORIGIN_Z + z;

                if (dist < 9.0) {
                    setBlock(world, wx, y0 + 1, wz, Material.WATER);
                    if ((x + z) % 7 == 0) setBlock(world, wx, y0, wz, Material.SEA_LANTERN);
                } else if (dist < 17.0) {
                    int ledge = (dist > 13.0) ? 2 : 1;
                    for (int y = 1; y <= ledge; y++) {
                        setBlock(world, wx, y0 + y, wz, (y == ledge) ? Material.SANDSTONE : Material.TERRACOTTA);
                    }
                } else {
                    int cliffH = Math.min(12, 8 + (int) ((dist - 17.0) / 5.0));
                    for (int y = 1; y <= cliffH; y++) {
                        Material m = (y == cliffH) ? Material.RED_SAND
                                : (y % 4 == 0 ? Material.ORANGE_TERRACOTTA : Material.RED_SANDSTONE);
                        setBlock(world, wx, y0 + y, wz, m);
                    }
                }
            }
        }

        // 2 cliffside tunnels
        for (int tz : new int[]{32, 96}) {
            for (int t = 6; t < ARENA_SIZE - 6; t++) {
                for (int w = -2; w <= 2; w++) {
                    for (int y = 2; y <= 5; y++) {
                        setBlock(world, ORIGIN_X + (swapAxis ? tz + w : t), y0 + y,
                                ORIGIN_Z + (swapAxis ? t : tz + w), Material.AIR);
                    }
                }
            }
        }

        // 3 skybridges + waterfall
        for (int bPos : new int[]{24, 64, 104}) {
            for (int span = 34; span <= 94; span++) {
                for (int w = -2; w <= 2; w++) {
                    int wx = ORIGIN_X + (swapAxis ? bPos + w : span);
                    int wz = ORIGIN_Z + (swapAxis ? span : bPos + w);
                    setBlock(world, wx, y0 + 11, wz, Material.SPRUCE_PLANKS);
                    if (Math.abs(w) == 2 && span % 2 == 0) setBlock(world, wx, y0 + 12, wz, Material.SPRUCE_FENCE);
                }
            }
        }
        for (int y = 2; y <= 12; y++) {
            int wx = ORIGIN_X + (swapAxis ? 56 : 45);
            int wz = ORIGIN_Z + (swapAxis ? 45 : 56);
            setBlock(world, wx, y0 + y, wz, Material.WATER);
        }

        // 4 three-storey cliffside watchtowers + desert trees & cover boulders
        int[][] towers = {{14, 18}, {14, 96}, {102, 18}, {102, 96}};
        for (int[] tw : towers) {
            int cx = ORIGIN_X + (swapAxis ? tw[1] : tw[0]);
            int cz = ORIGIN_Z + (swapAxis ? tw[0] : tw[1]);
            buildThreeStoreyBuilding(world, cx, y0 + 11, cz, 9, 9, Material.RED_SANDSTONE, Material.SMOOTH_SANDSTONE, Material.ACACIA_LOG);
        }
        scatterTreesAndCover(world, y0 + 12, 26, Material.ACACIA_LOG, Material.ACACIA_LEAVES, Material.SMOOTH_SANDSTONE);
    }

    // =========================================================================
    // 2. SKY ISLANDS
    // =========================================================================
    private void buildSkyIslands(World world) {
        int y0 = ORIGIN_Y;
        for (int x = 0; x < ARENA_SIZE; x++) {
            for (int z = 0; z < ARENA_SIZE; z++) {
                setBlock(world, ORIGIN_X + x, y0 + 1, ORIGIN_Z + z, Material.WATER);
                if (x % 12 == 0 && z % 12 == 0) setBlock(world, ORIGIN_X + x, y0, ORIGIN_Z + z, Material.SEA_LANTERN);
            }
        }

        int[][] islands = {
                {64, 64, 16, 10},
                {26, 26, 13, 6}, {64, 22, 12, 9}, {102, 26, 13, 7},
                {106, 64, 12, 11}, {102, 102, 13, 6}, {64, 106, 12, 10},
                {26, 102, 13, 8}, {22, 64, 12, 12}
        };

        for (int i = 0; i < islands.length; i++) {
            int ix = ORIGIN_X + islands[i][0];
            int iz = ORIGIN_Z + islands[i][1];
            int rad = islands[i][2];
            int topY = y0 + islands[i][3];
            buildFloatingIsland(world, ix, topY, iz, rad);

            if (i == 0 || i == 1 || i == 3 || i == 5 || i == 7) {
                buildThreeStoreyBuilding(world, ix - 4, topY + 1, iz - 4, 9, 9, Material.STONE_BRICKS, Material.OAK_PLANKS, Material.DARK_OAK_LOG);
            } else {
                buildTree(world, ix - 4, iz - 4, topY + 1, Material.OAK_LOG, Material.OAK_LEAVES);
                buildTree(world, ix + 4, iz + 4, topY + 1, Material.OAK_LOG, Material.OAK_LEAVES);
                buildCoverWall(world, ix, topY + 1, iz, Material.STONE_BRICKS);
            }
            addSpawn(world, ix + 0.5, topY + 1.0, iz + 0.5);
        }

        int[][] links = {{0, 2}, {0, 4}, {0, 6}, {0, 8}, {1, 2}, {2, 3}, {3, 4}, {4, 5}, {5, 6}, {6, 7}, {7, 8}, {8, 1}};
        for (int[] link : links) {
            int[] a = islands[link[0]];
            int[] b = islands[link[1]];
            buildSkyBridge(world, ORIGIN_X + a[0], y0 + a[3], ORIGIN_Z + a[1],
                    ORIGIN_X + b[0], y0 + b[3], ORIGIN_Z + b[1], Material.OAK_PLANKS);
        }
    }

    // =========================================================================
    // 3. CITADEL KEEP
    // =========================================================================
    private void buildCitadelKeep(World world) {
        int y0 = ORIGIN_Y;
        int cx = ORIGIN_X + 64;
        int cz = ORIGIN_Z + 64;

        for (int dx = -28; dx <= 28; dx++) {
            for (int dz = -28; dz <= 28; dz++) {
                int cheb = Math.max(Math.abs(dx), Math.abs(dz));
                if (cheb >= 22 && cheb <= 28) {
                    boolean bridge = (Math.abs(dx) <= 3 || Math.abs(dz) <= 3);
                    setBlock(world, cx + dx, y0 + 1, cz + dz, bridge ? Material.DARK_OAK_PLANKS : Material.WATER);
                }
            }
        }

        // Massive 3-storey central keep
        buildThreeStoreyBuilding(world, cx - 12, y0 + 1, cz - 12, 25, 25, Material.DEEPSLATE_BRICKS, Material.STONE_BRICKS, Material.POLISHED_DEEPSLATE);

        // 4 three-storey corner watchtowers
        int[][] corners = {{14, 14}, {104, 14}, {14, 104}, {104, 104}};
        for (int[] c : corners) {
            buildThreeStoreyBuilding(world, ORIGIN_X + c[0], y0 + 1, ORIGIN_Z + c[1], 10, 10, Material.COBBLESTONE, Material.DARK_OAK_PLANKS, Material.DARK_OAK_LOG);
        }

        scatterTreesAndCover(world, y0 + 1, 36, Material.SPRUCE_LOG, Material.SPRUCE_LEAVES, Material.STONE_BRICKS);
    }

    // =========================================================================
    // 4. HILLTOP VILLAGE
    // =========================================================================
    private void buildHilltopVillage(World world) {
        int y0 = ORIGIN_Y;

        for (int x = 0; x < ARENA_SIZE; x++) {
            for (int z = 0; z < ARENA_SIZE; z++) {
                double d = Math.hypot(x - 64.0, z - 64.0);
                int h = (d < 20) ? 4 : (d < 34) ? 3 : (d < 46) ? 2 : (d < 56) ? 1 : 0;
                boolean road = (Math.abs(x - 64) <= 2 || Math.abs(z - 64) <= 2);
                for (int y = 1; y <= h; y++) {
                    setBlock(world, ORIGIN_X + x, y0 + y, ORIGIN_Z + z,
                            (y == h) ? (road ? Material.COBBLESTONE : Material.GRASS_BLOCK) : Material.DIRT);
                }
            }
        }

        // Central fountain
        int cx = ORIGIN_X + 64, cz = ORIGIN_Z + 64;
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                boolean rim = (Math.abs(dx) == 4 || Math.abs(dz) == 4);
                setBlock(world, cx + dx, y0 + 5, cz + dz, rim ? Material.STONE_BRICKS : Material.WATER);
            }
        }
        for (int y = 5; y <= 9; y++) setBlock(world, cx, y0 + y, cz, Material.STONE_BRICKS);
        setBlock(world, cx, y0 + 10, cz, Material.WATER);

        // 6 three-storey village houses
        int[][] houses = {{18, 18, 1}, {94, 18, 1}, {18, 94, 1}, {94, 94, 1}, {42, 40, 3}, {74, 74, 3}};
        for (int[] hs : houses) {
            buildThreeStoreyBuilding(world, ORIGIN_X + hs[0], y0 + hs[2], ORIGIN_Z + hs[1], 11, 10, Material.COBBLESTONE, Material.OAK_PLANKS, Material.OAK_LOG);
        }

        scatterTreesAndCover(world, y0 + 1, 40, Material.OAK_LOG, Material.OAK_LEAVES, Material.COBBLESTONE);
    }

    // =========================================================================
    // 5. CONTAINER YARD
    // =========================================================================
    private void buildContainerYard(World world) {
        int y0 = ORIGIN_Y;
        // Central 3-storey warehouse
        buildThreeStoreyBuilding(world, ORIGIN_X + 52, y0 + 1, ORIGIN_Z + 52, 24, 24, Material.GRAY_CONCRETE, Material.LIGHT_GRAY_CONCRETE, Material.IRON_BLOCK);

        Material[] colors = {Material.RED_CONCRETE, Material.BLUE_CONCRETE, Material.ORANGE_CONCRETE,
                Material.GREEN_CONCRETE, Material.YELLOW_CONCRETE, Material.CYAN_CONCRETE};

        // 3-high stacked shipping containers across all 4 quadrants
        int[][] stacks = {
                {14, 16}, {14, 32}, {92, 16}, {92, 32},
                {14, 88}, {14, 102}, {92, 88}, {92, 102},
                {54, 16}, {54, 100}, {16, 56}, {96, 56}
        };
        for (int i = 0; i < stacks.length; i++) {
            int sx = ORIGIN_X + stacks[i][0];
            int sz = ORIGIN_Z + stacks[i][1];
            buildShippingContainer(world, sx, y0 + 1, sz, true, colors[i % colors.length]);
            if (i % 2 == 0) {
                buildShippingContainer(world, sx + 2, y0 + 5, sz, true, colors[(i + 2) % colors.length]);
                buildShippingContainer(world, sx + 4, y0 + 9, sz, true, colors[(i + 4) % colors.length]);
                addSpawn(world, sx + 7.5, y0 + 13.0, sz + 2.5);
            } else {
                addSpawn(world, sx + 7.5, y0 + 5.0, sz + 2.5);
            }
        }

        // 2 tall sniper cranes
        buildCraneTower(world, ORIGIN_X + 34, y0 + 1, ORIGIN_Z + 34);
        buildCraneTower(world, ORIGIN_X + 90, y0 + 1, ORIGIN_Z + 90);
        scatterCoverOnly(world, y0 + 1, 24, Material.IRON_BLOCK);
    }

    // =========================================================================
    // 6. JUNGLE TEMPLE (3-Storey Stepped Pyramid, Corner Shrines & Dense Canopy)
    // =========================================================================
    private void buildJungleTemple(World world) {
        int y0 = ORIGIN_Y;
        int cx = ORIGIN_X + 64, cz = ORIGIN_Z + 64;

        // 3-storey stepped Mayan pyramid (30x30 -> 20x20 -> 10x10) with hollow interior chambers
        int[] sizes = {15, 10, 5};
        int[] heights = {1, 7, 13};
        for (int tier = 0; tier < 3; tier++) {
            int r = sizes[tier];
            int by = y0 + heights[tier];
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    boolean edge = (Math.abs(dx) == r || Math.abs(dz) == r);
                    setBlock(world, cx + dx, by + 5, cz + dz, Material.MOSSY_STONE_BRICKS);
                    if (edge) {
                        boolean door = (Math.abs(dx) <= 2 || Math.abs(dz) <= 2);
                        for (int y = 0; y < 5; y++) {
                            if (door && y <= 3) continue;
                            setBlock(world, cx + dx, by + y, cz + dz,
                                    rng.nextBoolean() ? Material.MOSSY_COBBLESTONE : Material.STONE_BRICKS);
                        }
                    }
                }
            }
            addSpawn(world, cx + r - 2.5, by + 6.0, cz + 0.5);
        }

        // 4 three-storey jungle shrines in the corners
        int[][] shrines = {{16, 16}, {102, 16}, {16, 102}, {102, 102}};
        for (int[] s : shrines) {
            buildThreeStoreyBuilding(world, ORIGIN_X + s[0], y0 + 1, ORIGIN_Z + s[1], 10, 10, Material.MOSSY_COBBLESTONE, Material.JUNGLE_PLANKS, Material.JUNGLE_LOG);
        }

        // Dense jungle forest & mossy boulders everywhere
        scatterTreesAndCover(world, y0 + 1, 52, Material.JUNGLE_LOG, Material.JUNGLE_LEAVES, Material.MOSSY_COBBLESTONE);
    }

    // =========================================================================
    // 7. ALPINE SKI LODGE (Snowy 3-Storey Chalet, Lift Towers & Pine Forest)
    // =========================================================================
    private void buildAlpineLodge(World world) {
        int y0 = ORIGIN_Y;

        // Frozen lake in the south-east quadrant
        for (int x = 76; x <= 114; x++) {
            for (int z = 76; z <= 114; z++) {
                if (Math.hypot(x - 95, z - 95) < 18) {
                    setBlock(world, ORIGIN_X + x, y0, ORIGIN_Z + z, Material.PACKED_ICE);
                }
            }
        }

        // Grand 3-storey Timber Ski Lodge in the center
        buildThreeStoreyBuilding(world, ORIGIN_X + 52, y0 + 1, ORIGIN_Z + 52, 22, 18, Material.SPRUCE_PLANKS, Material.SNOW_BLOCK, Material.SPRUCE_LOG);

        // 4 three-storey alpine watch cabins
        int[][] cabins = {{16, 18}, {96, 18}, {16, 94}, {46, 98}};
        for (int[] c : cabins) {
            buildThreeStoreyBuilding(world, ORIGIN_X + c[0], y0 + 1, ORIGIN_Z + c[1], 10, 10, Material.COBBLESTONE, Material.SPRUCE_PLANKS, Material.SPRUCE_LOG);
        }

        // Heavy snowy pine forest + snow-rock boulders
        scatterTreesAndCover(world, y0 + 1, 48, Material.SPRUCE_LOG, Material.SPRUCE_LEAVES, Material.STONE);
    }

    // =========================================================================
    // 8. DESERT BAZAAR (3-Storey Adobe Terraces, Colorful Canopies & Oasis)
    // =========================================================================
    private void buildDesertBazaar(World world) {
        int y0 = ORIGIN_Y;

        // Central oasis pond with palm trees
        int cx = ORIGIN_X + 64, cz = ORIGIN_Z + 64;
        for (int dx = -9; dx <= 9; dx++) {
            for (int dz = -9; dz <= 9; dz++) {
                if (Math.hypot(dx, dz) <= 8.5) {
                    setBlock(world, cx + dx, y0 + 1, cz + dz, Material.WATER);
                }
            }
        }

        // 6 three-storey sandstone adobe buildings forming tight alleyways
        int[][] bldgs = {{16, 16}, {58, 14}, {98, 16}, {16, 96}, {58, 98}, {98, 96}};
        for (int[] b : bldgs) {
            buildThreeStoreyBuilding(world, ORIGIN_X + b[0], y0 + 1, ORIGIN_Z + b[1], 12, 12, Material.SANDSTONE, Material.SMOOTH_SANDSTONE, Material.CUT_SANDSTONE);
        }

        // Connect adjacent adobe rooftops with skybridges
        buildSkyBridge(world, ORIGIN_X + 28, y0 + 13, ORIGIN_Z + 22, ORIGIN_X + 58, y0 + 13, ORIGIN_Z + 20, Material.SMOOTH_SANDSTONE);
        buildSkyBridge(world, ORIGIN_X + 70, y0 + 13, ORIGIN_Z + 20, ORIGIN_X + 98, y0 + 13, ORIGIN_Z + 22, Material.SMOOTH_SANDSTONE);
        buildSkyBridge(world, ORIGIN_X + 28, y0 + 13, ORIGIN_Z + 102, ORIGIN_X + 58, y0 + 13, ORIGIN_Z + 104, Material.SMOOTH_SANDSTONE);
        buildSkyBridge(world, ORIGIN_X + 70, y0 + 13, ORIGIN_Z + 104, ORIGIN_X + 98, y0 + 13, ORIGIN_Z + 102, Material.SMOOTH_SANDSTONE);

        scatterTreesAndCover(world, y0 + 1, 30, Material.JUNGLE_LOG, Material.ACACIA_LEAVES, Material.TERRACOTTA);
    }

    // =========================================================================
    // 9. SUNKEN COLOSSEUM (3-Storey Circular Tiered Arena + Outer Ruins)
    // =========================================================================
    private void buildSunkenColosseum(World world) {
        int y0 = ORIGIN_Y;
        int cx = ORIGIN_X + 64, cz = ORIGIN_Z + 64;

        // 3-storey circular tiered colosseum stands (radius 24..44)
        for (int dx = -44; dx <= 44; dx++) {
            for (int dz = -44; dz <= 44; dz++) {
                double d = Math.hypot(dx, dz);
                if (d < 22) {
                    // Central sunken fighting floor with cover pillars
                    if ((Math.abs(dx) == 10 || Math.abs(dz) == 10) && Math.abs(dx) + Math.abs(dz) <= 20) {
                        for (int y = 1; y <= 6; y++) setBlock(world, cx + dx, y0 + y, cz + dz, Material.STONE_BRICKS);
                    }
                } else if (d <= 44) {
                    boolean gate = (Math.abs(dx) <= 3 || Math.abs(dz) <= 3);
                    if (gate) continue;
                    int tier = (d < 30) ? 5 : (d < 37) ? 10 : 15;
                    setBlock(world, cx + dx, y0 + tier, cz + dz, Material.STONE_BRICKS);
                    if (d > 42.5) {
                        for (int y = 1; y <= 16; y++) {
                            if ((dx + dz) % 4 == 0 && y % 5 != 0) continue; // colosseum arches
                            setBlock(world, cx + dx, y0 + y, cz + dz, Material.SMOOTH_SANDSTONE);
                        }
                    }
                }
            }
        }

        // 4 three-storey corner ruin towers outside the colosseum
        int[][] corners = {{10, 10}, {108, 10}, {10, 108}, {108, 108}};
        for (int[] c : corners) {
            buildThreeStoreyBuilding(world, ORIGIN_X + c[0], y0 + 1, ORIGIN_Z + c[1], 10, 10, Material.CRACKED_STONE_BRICKS, Material.STONE_BRICKS, Material.POLISHED_ANDESITE);
        }

        addSpawn(world, cx + 0.5, y0 + 1.0, cz + 0.5);
        addSpawn(world, cx + 26.5, y0 + 6.0, cz + 0.5);
        addSpawn(world, cx - 26.5, y0 + 6.0, cz + 0.5);
        addSpawn(world, cx + 0.5, y0 + 11.0, cz + 33.5);
        addSpawn(world, cx + 0.5, y0 + 16.0, cz - 40.5);

        scatterTreesAndCover(world, y0 + 1, 28, Material.OAK_LOG, Material.AZALEA_LEAVES, Material.STONE_BRICKS);
    }

    // =========================================================================
    // 10. NEON ROOFTOPS (6 Three-Storey Cyberpunk Blocks + Glass Skywalks)
    // =========================================================================
    private void buildNeonRooftops(World world) {
        int y0 = ORIGIN_Y;
        Material[] accents = {Material.CYAN_CONCRETE, Material.MAGENTA_CONCRETE, Material.LIME_CONCRETE, Material.YELLOW_CONCRETE};

        int[][] towers = {
                {16, 18, 18, 18}, {54, 14, 20, 18}, {94, 18, 18, 18},
                {16, 92, 18, 18}, {54, 94, 20, 18}, {94, 92, 18, 18},
                {52, 52, 24, 24}
        };

        for (int i = 0; i < towers.length; i++) {
            int[] t = towers[i];
            buildThreeStoreyBuilding(world, ORIGIN_X + t[0], y0 + 1, ORIGIN_Z + t[1],
                    t[2], t[3], Material.GRAY_CONCRETE, Material.LIGHT_GRAY_CONCRETE, accents[i % accents.length]);
        }

        // Elevated glass/cyan skywalks connecting the 3rd floors (y+13)
        buildSkyBridge(world, ORIGIN_X + 34, y0 + 13, ORIGIN_Z + 26, ORIGIN_X + 54, y0 + 13, ORIGIN_Z + 24, Material.CYAN_STAINED_GLASS);
        buildSkyBridge(world, ORIGIN_X + 74, y0 + 13, ORIGIN_Z + 24, ORIGIN_X + 94, y0 + 13, ORIGIN_Z + 26, Material.MAGENTA_STAINED_GLASS);
        buildSkyBridge(world, ORIGIN_X + 34, y0 + 13, ORIGIN_Z + 100, ORIGIN_X + 54, y0 + 13, ORIGIN_Z + 102, Material.LIME_STAINED_GLASS);
        buildSkyBridge(world, ORIGIN_X + 74, y0 + 13, ORIGIN_Z + 102, ORIGIN_X + 94, y0 + 13, ORIGIN_Z + 100, Material.YELLOW_STAINED_GLASS);
        buildSkyBridge(world, ORIGIN_X + 64, y0 + 13, ORIGIN_Z + 32, ORIGIN_X + 64, y0 + 13, ORIGIN_Z + 52, Material.CYAN_STAINED_GLASS);
        buildSkyBridge(world, ORIGIN_X + 64, y0 + 13, ORIGIN_Z + 76, ORIGIN_X + 64, y0 + 13, ORIGIN_Z + 94, Material.MAGENTA_STAINED_GLASS);

        scatterCoverOnly(world, y0 + 1, 30, Material.CYAN_CONCRETE);
    }

    // =========================================================================
    // SHARED 3-STOREY BUILDING, TREE & COVER HELPERS
    // =========================================================================
    private void buildThreeStoreyBuilding(World world, int bx, int baseY, int bz, int w, int d,
                                          Material lowerWall, Material upperWall, Material pillar) {
        int floorH = 6; // 3 full storeys: baseY, baseY+6, baseY+12, roof at baseY+18
        for (int x = 0; x < w; x++) {
            for (int z = 0; z < d; z++) {
                boolean edge = (x == 0 || x == w - 1 || z == 0 || z == d - 1);
                boolean corner = (x == 0 || x == w - 1) && (z == 0 || z == d - 1);

                // Floor slabs for Level 2, Level 3, and Roof
                setBlock(world, bx + x, baseY + floorH, bz + z, upperWall);
                setBlock(world, bx + x, baseY + floorH * 2, bz + z, upperWall);
                setBlock(world, bx + x, baseY + floorH * 3, bz + z, lowerWall);

                for (int y = 0; y < floorH * 3; y++) {
                    if (y == floorH || y == floorH * 2) continue;
                    int localY = y % floorH;
                    if (corner) {
                        setBlock(world, bx + x, baseY + y, bz + z, pillar);
                    } else if (edge) {
                        boolean door = (y < 4) && (x == w / 2 || z == d / 2);
                        boolean win = (localY == 2 || localY == 3) && (x % 3 == 1 || z % 3 == 1);
                        if (door) {
                            setBlock(world, bx + x, baseY + y, bz + z, Material.AIR);
                        } else if (win) {
                            setBlock(world, bx + x, baseY + y, bz + z, Material.GLASS_PANE);
                        } else {
                            setBlock(world, bx + x, baseY + y, bz + z, (y < floorH) ? lowerWall : upperWall);
                        }
                    } else {
                        setBlock(world, bx + x, baseY + y, bz + z, Material.AIR);
                    }
                }

                // Roof parapet cover
                if (edge && (x + z) % 2 == 0) {
                    setBlock(world, bx + x, baseY + floorH * 3 + 1, bz + z, pillar);
                }
            }
        }

        // Interior ladder shaft connecting Ground -> Floor 2 -> Floor 3 -> Roof
        int lx = bx + 2;
        int lz = bz + 2;
        for (int y = 0; y <= floorH * 3; y++) {
            setBlock(world, lx, baseY + y, lz - 1, pillar);
            setBlock(world, lx, baseY + y, lz, Material.AIR);
            setLadder(world, lx, baseY + y, lz, BlockFace.SOUTH);
        }

        // Interior lighting on each floor
        setBlock(world, bx + w / 2, baseY + floorH - 1, bz + d / 2, Material.SEA_LANTERN);
        setBlock(world, bx + w / 2, baseY + floorH * 2 - 1, bz + d / 2, Material.SEA_LANTERN);
        setBlock(world, bx + w / 2, baseY + floorH * 3 - 1, bz + d / 2, Material.SEA_LANTERN);

        addSpawn(world, bx + w / 2.0, baseY + 1.0, bz + d / 2.0);
        addSpawn(world, bx + w / 2.0, baseY + floorH + 1.0, bz + d / 2.0);
        addSpawn(world, bx + w / 2.0, baseY + floorH * 2 + 1.0, bz + d / 2.0);
        addSpawn(world, bx + w / 2.0, baseY + floorH * 3 + 1.0, bz + d / 2.0);
    }

    private void scatterTreesAndCover(World world, int baseY, int count, Material log, Material leaves, Material coverMat) {
        for (int i = 0; i < count; i++) {
            int rx = ORIGIN_X + 6 + rng.nextInt(ARENA_SIZE - 12);
            int rz = ORIGIN_Z + 6 + rng.nextInt(ARENA_SIZE - 12);
            Block ground = world.getBlockAt(rx, baseY - 1, rz);
            Block above = world.getBlockAt(rx, baseY, rz);
            if (ground.getType() == Material.AIR || ground.getType() == Material.WATER) continue;
            if (above.getType() != Material.AIR) continue;

            if (i % 3 == 0) {
                buildCoverWall(world, rx, baseY, rz, coverMat);
            } else {
                buildTree(world, rx, rz, baseY, log, leaves);
            }
        }
    }

    private void scatterCoverOnly(World world, int baseY, int count, Material coverMat) {
        for (int i = 0; i < count; i++) {
            int rx = ORIGIN_X + 6 + rng.nextInt(ARENA_SIZE - 12);
            int rz = ORIGIN_Z + 6 + rng.nextInt(ARENA_SIZE - 12);
            if (world.getBlockAt(rx, baseY, rz).getType() != Material.AIR) continue;
            buildCoverWall(world, rx, baseY, rz, coverMat);
        }
    }

    private void buildCoverWall(World world, int cx, int baseY, int cz, Material mat) {
        boolean alongX = rng.nextBoolean();
        for (int i = -2; i <= 2; i++) {
            int wx = alongX ? cx + i : cx;
            int wz = alongX ? cz : cz + i;
            setBlock(world, wx, baseY, wz, mat);
            if (Math.abs(i) <= 1) setBlock(world, wx, baseY + 1, wz, mat);
        }
    }

    private void buildFloatingIsland(World world, int cx, int topY, int cz, int radius) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > radius) continue;
                int depth = Math.max(1, (int) ((radius - d) * 0.65));
                setBlock(world, cx + dx, topY, cz + dz, Material.GRASS_BLOCK);
                for (int dy = 1; dy <= depth; dy++) {
                    setBlock(world, cx + dx, topY - dy, cz + dz, (dy == 1) ? Material.DIRT : Material.STONE);
                }
            }
        }
    }

    private void buildSkyBridge(World world, int x1, int y1, int z1, int x2, int y2, int z2, Material mat) {
        int steps = Math.max(Math.abs(x2 - x1), Math.abs(z2 - z1));
        if (steps == 0) return;
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            int bx = (int) Math.round(x1 + (x2 - x1) * t);
            int by = (int) Math.round(y1 + (y2 - y1) * t);
            int bz = (int) Math.round(z1 + (z2 - z1) * t);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (Math.abs(dx) + Math.abs(dz) <= 1) {
                        setBlock(world, bx + dx, by, bz + dz, mat);
                    }
                }
            }
        }
    }

    private void buildShippingContainer(World world, int bx, int by, int bz, boolean alongX, Material color) {
        int len = 14, wid = 5, h = 4;
        for (int l = 0; l < len; l++) {
            for (int w = 0; w < wid; w++) {
                for (int y = 0; y < h; y++) {
                    boolean shell = (w == 0 || w == wid - 1 || y == 0 || y == h - 1);
                    int wx = alongX ? bx + l : bx + w;
                    int wz = alongX ? bz + w : bz + l;
                    setBlock(world, wx, by + y, wz, shell ? color : Material.AIR);
                }
            }
        }
    }

    private void buildCraneTower(World world, int bx, int by, int bz) {
        for (int y = 0; y < 16; y++) {
            setBlock(world, bx, by + y, bz, Material.YELLOW_CONCRETE);
            setBlock(world, bx + 4, by + y, bz, Material.YELLOW_CONCRETE);
            setBlock(world, bx, by + y, bz + 4, Material.YELLOW_CONCRETE);
            setBlock(world, bx + 4, by + y, bz + 4, Material.YELLOW_CONCRETE);
            setBlock(world, bx + 2, by + y, bz + 1, Material.GRAY_CONCRETE);
            setLadder(world, bx + 2, by + y, bz + 2, BlockFace.SOUTH);
        }
        for (int x = -1; x <= 5; x++) {
            for (int z = -1; z <= 5; z++) {
                setBlock(world, bx + x, by + 16, bz + z, Material.IRON_BLOCK);
                if (x == -1 || x == 5 || z == -1 || z == 5) setBlock(world, bx + x, by + 17, bz + z, Material.IRON_BARS);
            }
        }
        for (int arm = 5; arm <= 22; arm++) setBlock(world, bx + arm, by + 16, bz + 2, Material.YELLOW_CONCRETE);
    }

    private void buildTree(World world, int tx, int tz, int baseY, Material log, Material leaves) {
        int height = 4 + rng.nextInt(3);
        for (int y = 0; y < height; y++) setBlock(world, tx, baseY + y, tz, log);
        int top = baseY + height;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int dy = -1; dy <= 1; dy++) {
                    if (Math.abs(dx) == 2 && Math.abs(dz) == 2 && dy != 0) continue;
                    if (dy == 1 && (Math.abs(dx) > 1 || Math.abs(dz) > 1)) continue;
                    if (dx == 0 && dz == 0 && dy == -1) continue;
                    setBlock(world, tx + dx, top + dy, tz + dz, leaves);
                }
            }
        }
    }

    private void setBlock(World world, int x, int y, int z, Material mat) {
        if (x < ORIGIN_X - 1 || x > ORIGIN_X + ARENA_SIZE || z < ORIGIN_Z - 1 || z > ORIGIN_Z + ARENA_SIZE) return;
        if (y < ORIGIN_Y - 1 || y > ORIGIN_Y + WALL_HEIGHT + 1) return;
        Block b = world.getBlockAt(x, y, z);
        if (b.getType() != mat) b.setType(mat, false);
    }

    private void setLadder(World world, int x, int y, int z, BlockFace facing) {
        if (x < ORIGIN_X || x >= ORIGIN_X + ARENA_SIZE || z < ORIGIN_Z || z >= ORIGIN_Z + ARENA_SIZE) return;
        Block b = world.getBlockAt(x, y, z);
        b.setType(Material.LADDER, false);
        BlockData data = b.getBlockData();
        if (data instanceof Directional dir) {
            dir.setFacing(facing);
            b.setBlockData(dir, false);
        }
    }

    private void addSpawn(World world, double x, double y, double z) {
        spawnPoints.add(new Location(world, x, y, z));
    }
}
