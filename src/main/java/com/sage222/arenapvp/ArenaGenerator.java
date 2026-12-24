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
 * Procedural, asymmetrical 128x128 PvP arena generator with 10 distinct biomes,
 * organic elevation terrain, random twists, and guaranteed multi-level accessibility
 * (wide walkable interior staircases + secondary ladder shafts + balconies on every building).
 */
public class ArenaGenerator {

    public static final int ORIGIN_X = -64;
    public static final int ORIGIN_Y = 100;
    public static final int ORIGIN_Z = -64;
    public static final int ARENA_SIZE = 128;
    public static final int WALL_HEIGHT = 30;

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

    private enum MapTwist {
        WINDING_RIVER("Winding River"),
        CATWALK_WEB("Skywalk Web"),
        CRATER_FIELD("Artillery Craters"),
        OVERGROWN_THICKET("Overgrown Cover"),
        WATERFALL_CLIFFS("Waterfall Cliffs"),
        TRENCH_NETWORK("Trench Lines");

        final String label;
        MapTwist(String label) {
            this.label = label;
        }
    }

    private static class Palette {
        Material floor, subFloor, lowerWall, upperWall, trim, roof, stair, fence, log, leaves, cover, accent;
    }

    private static class Rect {
        final int x, z, w, d, baseY, topY;
        final int cx, cz;
        Rect(int x, int z, int w, int d, int baseY, int topY) {
            this.x = x; this.z = z; this.w = w; this.d = d;
            this.baseY = baseY; this.topY = topY;
            this.cx = x + w / 2;
            this.cz = z + d / 2;
        }
        boolean overlaps(Rect o, int pad) {
            return x - pad < o.x + o.w && x + w + pad > o.x
                    && z - pad < o.z + o.d && z + d + pad > o.z;
        }
    }

    private final Random rng = new Random();
    private final List<Location> spawnPoints = new ArrayList<>();
    private final List<MapArchetype> layoutBag = new ArrayList<>();
    private MapArchetype currentArchetype = MapArchetype.CANYON_GORGE;
    private MapTwist currentTwist = MapTwist.CATWALK_WEB;
    private ArenaTheme currentTheme = ArenaTheme.HIGHLAND_VILLAGE;

    // Surface heightmap [0..127][0..127] relative to ORIGIN_Y
    private final int[][] heightMap = new int[ARENA_SIZE][ARENA_SIZE];
    private final List<Rect> placedStructures = new ArrayList<>();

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
        currentTwist = MapTwist.values()[rng.nextInt(MapTwist.values().length)];
        currentTheme = ArenaTheme.randomDifferent(currentTheme, rng);
        spawnPoints.clear();
        placedStructures.clear();

        Palette pal = paletteFor(currentArchetype);

        // 1. Clear entire volume & build indestructible floor, glass perimeter walls, and barrier ceiling
        for (int x = -1; x <= ARENA_SIZE; x++) {
            for (int z = -1; z <= ARENA_SIZE; z++) {
                boolean isBorder = (x == -1 || x == ARENA_SIZE || z == -1 || z == ARENA_SIZE);
                int wx = ORIGIN_X + x;
                int wz = ORIGIN_Z + z;

                setBlock(world, wx, ORIGIN_Y - 1, wz, Material.BEDROCK);
                setBlock(world, wx, ORIGIN_Y, wz, isBorder ? pal.trim : pal.floor);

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

        // Reset heightMap
        for (int x = 0; x < ARENA_SIZE; x++) {
            for (int z = 0; z < ARENA_SIZE; z++) {
                heightMap[x][z] = 0;
            }
        }

        // 2. Sculpt organic, non-linear terrain unique to this archetype + random phase/angle
        sculptTerrain(world, currentArchetype, pal);

        // 3. Apply an unpredictable twist BEFORE placing buildings (river, trenches, or craters)
        if (currentArchetype != MapArchetype.SKY_ISLANDS) {
            if (currentTwist == MapTwist.WINDING_RIVER) {
                carveWindingRiver(world, pal);
            } else if (currentTwist == MapTwist.CRATER_FIELD) {
                carveArtilleryCraters(world, pal);
            } else if (currentTwist == MapTwist.TRENCH_NETWORK) {
                carveTrenchNetwork(world, pal);
            }
        }

        // 4. Place 1–2 asymmetrical Hero Landmarks unique to the archetype (randomized position & rotation!)
        placeHeroLandmarks(world, currentArchetype, pal);

        // 5. Fill the arena organically with varied, non-symmetric 2- and 3-storey buildings,
        //    L-shaped compounds, ruined towers, and bunkers — EVERY ONE with stairs AND ladders!
        placeOrganicBuildings(world, currentArchetype, pal);

        // 6. Connect nearby elevated buildings with unpredictable diagonal/angled skybridges & catwalks
        int bridgeCount = (currentTwist == MapTwist.CATWALK_WEB) ? 10 : 6;
        connectStructuresWithSkybridges(world, pal, bridgeCount);

        // 7. Add waterfalls / scenic features + dense asymmetrical cover clusters, trees, boulders & crates
        if (currentTwist == MapTwist.WATERFALL_CLIFFS || currentArchetype == MapArchetype.CANYON_GORGE
                || currentArchetype == MapArchetype.JUNGLE_TEMPLE) {
            buildScenicWaterfallFeature(world, pal);
        }

        int coverMultiplier = (currentTwist == MapTwist.OVERGROWN_THICKET) ? 2 : 1;
        scatterOrganicCoverAndTrees(world, currentArchetype, pal, coverMultiplier);

        // 8. Validate & add extra safe ground spawns so players never spawn inside blocks
        collectExtraSafeSpawns(world);

        // 9. Clean up stray dropped items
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

    private Palette paletteFor(MapArchetype arch) {
        Palette p = new Palette();
        switch (arch) {
            case CANYON_GORGE -> {
                p.floor = Material.RED_SAND; p.subFloor = Material.TERRACOTTA;
                p.lowerWall = Material.RED_SANDSTONE; p.upperWall = Material.SMOOTH_SANDSTONE;
                p.trim = Material.ORANGE_TERRACOTTA; p.roof = Material.CUT_RED_SANDSTONE;
                p.stair = Material.RED_SANDSTONE_STAIRS; p.fence = Material.ACACIA_FENCE;
                p.log = Material.ACACIA_LOG; p.leaves = Material.ACACIA_LEAVES;
                p.cover = Material.SMOOTH_RED_SANDSTONE; p.accent = Material.GLOWSTONE;
            }
            case SKY_ISLANDS -> {
                p.floor = Material.GRASS_BLOCK; p.subFloor = Material.STONE;
                p.lowerWall = Material.STONE_BRICKS; p.upperWall = Material.OAK_PLANKS;
                p.trim = Material.DARK_OAK_LOG; p.roof = Material.SPRUCE_PLANKS;
                p.stair = Material.OAK_STAIRS; p.fence = Material.OAK_FENCE;
                p.log = Material.OAK_LOG; p.leaves = Material.AZALEA_LEAVES;
                p.cover = Material.MOSSY_STONE_BRICKS; p.accent = Material.SEA_LANTERN;
            }
            case CITADEL_KEEP -> {
                p.floor = Material.MOSS_BLOCK; p.subFloor = Material.DEEPSLATE;
                p.lowerWall = Material.DEEPSLATE_BRICKS; p.upperWall = Material.STONE_BRICKS;
                p.trim = Material.POLISHED_DEEPSLATE; p.roof = Material.DEEPSLATE_TILES;
                p.stair = Material.DEEPSLATE_BRICK_STAIRS; p.fence = Material.IRON_BARS;
                p.log = Material.DARK_OAK_LOG; p.leaves = Material.SPRUCE_LEAVES;
                p.cover = Material.COBBLESTONE; p.accent = Material.LANTERN;
            }
            case HILLTOP_VILLAGE -> {
                p.floor = Material.GRASS_BLOCK; p.subFloor = Material.DIRT;
                p.lowerWall = Material.COBBLESTONE; p.upperWall = Material.OAK_PLANKS;
                p.trim = Material.OAK_LOG; p.roof = Material.BRICKS;
                p.stair = Material.OAK_STAIRS; p.fence = Material.OAK_FENCE;
                p.log = Material.OAK_LOG; p.leaves = Material.OAK_LEAVES;
                p.cover = Material.HAY_BLOCK; p.accent = Material.LANTERN;
            }
            case CONTAINER_YARD -> {
                p.floor = Material.GRAY_CONCRETE; p.subFloor = Material.STONE;
                p.lowerWall = Material.LIGHT_GRAY_CONCRETE; p.upperWall = Material.GRAY_CONCRETE;
                p.trim = Material.IRON_BLOCK; p.roof = Material.SMOOTH_STONE;
                p.stair = Material.STONE_BRICK_STAIRS; p.fence = Material.IRON_BARS;
                p.log = Material.STRIPPED_DARK_OAK_LOG; p.leaves = Material.OAK_LEAVES;
                p.cover = Material.ORANGE_CONCRETE; p.accent = Material.SEA_LANTERN;
            }
            case JUNGLE_TEMPLE -> {
                p.floor = Material.PODZOL; p.subFloor = Material.MOSSY_COBBLESTONE;
                p.lowerWall = Material.MOSSY_STONE_BRICKS; p.upperWall = Material.JUNGLE_PLANKS;
                p.trim = Material.JUNGLE_LOG; p.roof = Material.MOSSY_COBBLESTONE;
                p.stair = Material.MOSSY_STONE_BRICK_STAIRS; p.fence = Material.JUNGLE_FENCE;
                p.log = Material.JUNGLE_LOG; p.leaves = Material.JUNGLE_LEAVES;
                p.cover = Material.CRACKED_STONE_BRICKS; p.accent = Material.GLOWSTONE;
            }
            case ALPINE_LODGE -> {
                p.floor = Material.SNOW_BLOCK; p.subFloor = Material.STONE;
                p.lowerWall = Material.COBBLESTONE; p.upperWall = Material.SPRUCE_PLANKS;
                p.trim = Material.SPRUCE_LOG; p.roof = Material.SNOW_BLOCK;
                p.stair = Material.SPRUCE_STAIRS; p.fence = Material.SPRUCE_FENCE;
                p.log = Material.SPRUCE_LOG; p.leaves = Material.SPRUCE_LEAVES;
                p.cover = Material.PACKED_ICE; p.accent = Material.LANTERN;
            }
            case DESERT_BAZAAR -> {
                p.floor = Material.SAND; p.subFloor = Material.SANDSTONE;
                p.lowerWall = Material.SANDSTONE; p.upperWall = Material.SMOOTH_SANDSTONE;
                p.trim = Material.CUT_SANDSTONE; p.roof = Material.TERRACOTTA;
                p.stair = Material.SANDSTONE_STAIRS; p.fence = Material.BIRCH_FENCE;
                p.log = Material.JUNGLE_LOG; p.leaves = Material.ACACIA_LEAVES;
                p.cover = Material.YELLOW_TERRACOTTA; p.accent = Material.GLOWSTONE;
            }
            case SUNKEN_COLOSSEUM -> {
                p.floor = Material.COBBLESTONE; p.subFloor = Material.STONE;
                p.lowerWall = Material.STONE_BRICKS; p.upperWall = Material.SMOOTH_SANDSTONE;
                p.trim = Material.POLISHED_ANDESITE; p.roof = Material.CRACKED_STONE_BRICKS;
                p.stair = Material.STONE_BRICK_STAIRS; p.fence = Material.IRON_BARS;
                p.log = Material.OAK_LOG; p.leaves = Material.AZALEA_LEAVES;
                p.cover = Material.POLISHED_ANDESITE; p.accent = Material.SEA_LANTERN;
            }
            case NEON_ROOFTOPS -> {
                p.floor = Material.BLACK_CONCRETE; p.subFloor = Material.GRAY_CONCRETE;
                p.lowerWall = Material.GRAY_CONCRETE; p.upperWall = Material.LIGHT_GRAY_CONCRETE;
                p.trim = Material.CYAN_CONCRETE; p.roof = Material.WHITE_CONCRETE;
                p.stair = Material.QUARTZ_STAIRS; p.fence = Material.CYAN_STAINED_GLASS_PANE;
                p.log = Material.MAGENTA_CONCRETE; p.leaves = Material.CYAN_STAINED_GLASS;
                p.cover = Material.MAGENTA_CONCRETE; p.accent = Material.SEA_LANTERN;
            }
        }
        return p;
    }

    // =========================================================================
    // 1. ORGANIC TERRAIN SCULPTING (Asymmetrical noise, cliffs, islands, hills)
    // =========================================================================
    private void sculptTerrain(World world, MapArchetype arch, Palette pal) {
        double p1 = rng.nextDouble() * Math.PI * 2.0;
        double p2 = rng.nextDouble() * Math.PI * 2.0;
        double p3 = rng.nextDouble() * Math.PI * 2.0;
        double angle = rng.nextDouble() * Math.PI;
        double cosA = Math.cos(angle);
        double sinA = Math.sin(angle);

        if (arch == MapArchetype.SKY_ISLANDS) {
            // Lagoon across the bottom + stepping stone pads so falling is never a dead-end
            for (int x = 0; x < ARENA_SIZE; x++) {
                for (int z = 0; z < ARENA_SIZE; z++) {
                    setBlock(world, ORIGIN_X + x, ORIGIN_Y + 1, ORIGIN_Z + z, Material.WATER);
                    if ((x + z) % 14 == 0) setBlock(world, ORIGIN_X + x, ORIGIN_Y, ORIGIN_Z + z, Material.SEA_LANTERN);
                    heightMap[x][z] = 1;
                }
            }
            // Generate 9–11 organic, non-symmetric floating islands at staggered elevations
            int islandCount = 9 + rng.nextInt(3);
            List<int[]> islands = new ArrayList<>();
            for (int tries = 0; tries < 200 && islands.size() < islandCount; tries++) {
                int rad = 9 + rng.nextInt(7);
                int ix = rad + 4 + rng.nextInt(ARENA_SIZE - rad * 2 - 8);
                int iz = rad + 4 + rng.nextInt(ARENA_SIZE - rad * 2 - 8);
                int elev = 6 + rng.nextInt(7); // y+6 to y+12
                boolean ok = true;
                for (int[] ex : islands) {
                    double minSep = rad + ex[2] + 3;
                    if (Math.hypot(ix - ex[0], iz - ex[1]) < minSep) {
                        ok = false;
                        break;
                    }
                }
                if (!ok) continue;
                islands.add(new int[]{ix, iz, rad, elev});
                buildOrganicIsland(world, ORIGIN_X + ix, ORIGIN_Y + elev, ORIGIN_Z + iz, rad, pal);
                for (int dx = -rad; dx <= rad; dx++) {
                    for (int dz = -rad; dz <= rad; dz++) {
                        int gx = ix + dx, gz = iz + dz;
                        if (gx >= 0 && gx < ARENA_SIZE && gz >= 0 && gz < ARENA_SIZE && Math.hypot(dx, dz) <= rad - 1) {
                            heightMap[gx][gz] = elev;
                        }
                    }
                }
                addSpawn(world, ORIGIN_X + ix + 0.5, ORIGIN_Y + elev + 1.0, ORIGIN_Z + iz + 0.5);
            }
            // Connect every island to its 2 nearest neighbors with wide walkable stair-bridges
            for (int i = 0; i < islands.size(); i++) {
                int[] a = islands.get(i);
                List<Integer> others = new ArrayList<>();
                for (int j = 0; j < islands.size(); j++) if (j != i) others.add(j);
                others.sort((u, v) -> Double.compare(
                        Math.hypot(a[0] - islands.get(u)[0], a[1] - islands.get(u)[1]),
                        Math.hypot(a[0] - islands.get(v)[0], a[1] - islands.get(v)[1])));
                for (int k = 0; k < Math.min(2, others.size()); k++) {
                    int[] b = islands.get(others.get(k));
                    buildWalkableBridge(world, ORIGIN_X + a[0], ORIGIN_Y + a[3], ORIGIN_Z + a[1],
                            ORIGIN_X + b[0], ORIGIN_Y + b[3], ORIGIN_Z + b[1], pal.upperWall, pal.fence);
                }
            }
            // Build 3–4 multi-storey buildings right on top of the largest islands
            for (int[] isl : islands) {
                if (isl[2] >= 12 && placedStructures.size() < 4) {
                    int bw = 11, bd = 11;
                    int bx = ORIGIN_X + isl[0] - bw / 2;
                    int bz = ORIGIN_Z + isl[1] - bd / 2;
                    int floors = 2 + rng.nextInt(2);
                    buildAccessibleBuilding(world, bx, ORIGIN_Y + isl[3] + 1, bz, bw, bd, floors, pal);
                    placedStructures.add(new Rect(bx - ORIGIN_X, bz - ORIGIN_Z, bw, bd, isl[3] + 1, isl[3] + 1 + floors * 5));
                }
            }
            return;
        }

        if (arch == MapArchetype.CANYON_GORGE) {
            // Diagonal / curved canyon slicing at a random angle across the map
            double waveFreq = 0.045 + rng.nextDouble() * 0.03;
            for (int x = 0; x < ARENA_SIZE; x++) {
                for (int z = 0; z < ARENA_SIZE; z++) {
                    double dx = x - 64.0;
                    double dz = z - 64.0;
                    double u = dx * cosA - dz * sinA;
                    double v = dx * sinA + dz * cosA;
                    double meander = Math.sin(v * waveFreq + p1) * 14.0;
                    double dist = Math.abs(u - meander);

                    int h;
                    if (dist < 10.0) {
                        setBlock(world, ORIGIN_X + x, ORIGIN_Y + 1, ORIGIN_Z + z, Material.WATER);
                        h = 1;
                    } else if (dist < 18.0) {
                        h = 2 + (int) ((dist - 10.0) / 3.0);
                    } else {
                        double ripple = Math.sin(x * 0.08 + p2) * 1.5 + Math.cos(z * 0.09 + p3) * 1.5;
                        h = Math.min(11, Math.max(6, (int) Math.round(7.5 + (dist - 18.0) * 0.09 + ripple)));
                    }

                    heightMap[x][z] = h;
                    if (dist >= 10.0) {
                        for (int y = 1; y <= h; y++) {
                            Material m = (y == h) ? pal.floor : (y % 3 == 0 ? pal.trim : pal.subFloor);
                            setBlock(world, ORIGIN_X + x, ORIGIN_Y + y, ORIGIN_Z + z, m);
                        }
                    }
                }
            }
            // Add 3 stair-ramps climbing out of the canyon floor onto both mesas
            for (int r = 0; r < 3; r++) {
                double v = -36 + r * 36 + rng.nextInt(12) - 6;
                double meander = Math.sin(v * waveFreq + p1) * 14.0;
                int x1 = clamp((int) Math.round(64 + (meander - 22) * cosA + v * sinA), 8, ARENA_SIZE - 9);
                int z1 = clamp((int) Math.round(64 - (meander - 22) * sinA + v * cosA), 8, ARENA_SIZE - 9);
                int x2 = clamp((int) Math.round(64 + (meander + 22) * cosA + v * sinA), 8, ARENA_SIZE - 9);
                int z2 = clamp((int) Math.round(64 - (meander + 22) * sinA + v * cosA), 8, ARENA_SIZE - 9);
                buildWalkableBridge(world, ORIGIN_X + x1, ORIGIN_Y + heightMap[x1][z1], ORIGIN_Z + z1,
                        ORIGIN_X + x2, ORIGIN_Y + heightMap[x2][z2], ORIGIN_Z + z2, Material.SPRUCE_PLANKS, Material.SPRUCE_FENCE);
            }
            return;
        }

        // All other 8 biomes: organic, multi-octave rolling terrain (never flat, never symmetric)
        double amp = switch (arch) {
            case HILLTOP_VILLAGE, ALPINE_LODGE -> 5.0;
            case JUNGLE_TEMPLE, CITADEL_KEEP -> 4.0;
            case CONTAINER_YARD, NEON_ROOFTOPS -> 1.8;
            default -> 3.2;
        };

        for (int x = 0; x < ARENA_SIZE; x++) {
            for (int z = 0; z < ARENA_SIZE; z++) {
                double n = Math.sin(x * 0.055 + p1) * Math.cos(z * 0.055 + p2) * 0.55
                        + Math.sin((x * 0.09 - z * 0.07) + p3) * 0.30
                        + Math.cos((x + z) * 0.04 + p1) * 0.15;
                int h = Math.max(0, (int) Math.round((n + 0.6) * amp));
                heightMap[x][z] = h;
                for (int y = 1; y <= h; y++) {
                    Material m = (y == h) ? pal.floor : pal.subFloor;
                    setBlock(world, ORIGIN_X + x, ORIGIN_Y + y, ORIGIN_Z + z, m);
                }
            }
        }
    }

    // =========================================================================
    // 2. UNPREDICTABLE TERRAIN TWISTS (River, Craters, Trenches)
    // =========================================================================
    private void carveWindingRiver(World world, Palette pal) {
        boolean horizontal = rng.nextBoolean();
        double phase = rng.nextDouble() * Math.PI * 2.0;
        double offset = 40 + rng.nextInt(48);
        for (int i = 0; i < ARENA_SIZE; i++) {
            double center = offset + Math.sin(i * 0.065 + phase) * 16.0;
            for (int w = -4; w <= 4; w++) {
                int rx = horizontal ? i : (int) Math.round(center + w);
                int rz = horizontal ? (int) Math.round(center + w) : i;
                if (rx < 1 || rx >= ARENA_SIZE - 1 || rz < 1 || rz >= ARENA_SIZE - 1) continue;
                for (int y = 2; y <= heightMap[rx][rz] + 2; y++) {
                    setBlock(world, ORIGIN_X + rx, ORIGIN_Y + y, ORIGIN_Z + rz, Material.AIR);
                }
                setBlock(world, ORIGIN_X + rx, ORIGIN_Y + 1, ORIGIN_Z + rz, Material.WATER);
                heightMap[rx][rz] = 1;
            }
            // Footbridges every ~30 blocks
            if (i == 28 || i == 64 || i == 98) {
                int bx = horizontal ? i : (int) Math.round(center);
                int bz = horizontal ? (int) Math.round(center) : i;
                for (int bw = -5; bw <= 5; bw++) {
                    for (int t = -1; t <= 1; t++) {
                        int wx = ORIGIN_X + (horizontal ? bx + t : bx + bw);
                        int wz = ORIGIN_Z + (horizontal ? bz + bw : bz + t);
                        setBlock(world, wx, ORIGIN_Y + 2, wz, pal.upperWall);
                        if (Math.abs(t) == 1 && Math.abs(bw) % 2 == 0) {
                            setBlock(world, wx, ORIGIN_Y + 3, wz, pal.fence);
                        }
                    }
                }
            }
        }
    }

    private void carveArtilleryCraters(World world, Palette pal) {
        int count = 5 + rng.nextInt(4);
        for (int i = 0; i < count; i++) {
            int cx = 14 + rng.nextInt(ARENA_SIZE - 28);
            int cz = 14 + rng.nextInt(ARENA_SIZE - 28);
            int rad = 5 + rng.nextInt(4);
            for (int dx = -rad; dx <= rad; dx++) {
                for (int dz = -rad; dz <= rad; dz++) {
                    double d = Math.hypot(dx, dz);
                    if (d > rad) continue;
                    int gx = cx + dx, gz = cz + dz;
                    int curH = heightMap[gx][gz];
                    int newH = Math.max(0, curH - (int) Math.round((rad - d) * 0.7));
                    for (int y = newH + 1; y <= curH; y++) {
                        setBlock(world, ORIGIN_X + gx, ORIGIN_Y + y, ORIGIN_Z + gz, Material.AIR);
                    }
                    if (d > rad - 1.4 && newH > 0) {
                        setBlock(world, ORIGIN_X + gx, ORIGIN_Y + newH, ORIGIN_Z + gz, Material.COARSE_DIRT);
                    }
                    heightMap[gx][gz] = newH;
                }
            }
        }
    }

    private void carveTrenchNetwork(World world, Palette pal) {
        int branches = 3 + rng.nextInt(2);
        for (int b = 0; b < branches; b++) {
            int x = 14 + rng.nextInt(ARENA_SIZE - 28);
            int z = 14 + rng.nextInt(ARENA_SIZE - 28);
            int dx = rng.nextBoolean() ? 1 : 0;
            int dz = 1 - dx;
            int len = 28 + rng.nextInt(26);
            for (int i = 0; i < len; i++) {
                if (i % 10 == 0 && rng.nextBoolean()) {
                    int tmp = dx; dx = dz; dz = tmp;
                }
                x = clamp(x + dx, 8, ARENA_SIZE - 9);
                z = clamp(z + dz, 8, ARENA_SIZE - 9);
                int h = heightMap[x][z];
                // Build protective sandbag/stone parapet lips along the trench
                setBlock(world, ORIGIN_X + x, ORIGIN_Y + h + 1, ORIGIN_Z + z, Material.AIR);
                setBlock(world, ORIGIN_X + x + dz, ORIGIN_Y + h + 1, ORIGIN_Z + z + dx, pal.cover);
                if (i % 3 != 0) {
                    setBlock(world, ORIGIN_X + x - dz, ORIGIN_Y + h + 1, ORIGIN_Z + z - dx, pal.cover);
                }
            }
        }
    }

    // =========================================================================
    // 3. ASYMMETRICAL HERO LANDMARKS (Randomized Location + Full Stairs/Ladders)
    // =========================================================================
    private void placeHeroLandmarks(World world, MapArchetype arch, Palette pal) {
        if (arch == MapArchetype.SKY_ISLANDS) return;

        // Off-center randomized focal point (never dead-center 64,64!)
        int hx = 28 + rng.nextInt(54);
        int hz = 28 + rng.nextInt(54);
        int baseY = ORIGIN_Y + heightMap[hx][hz] + 1;

        switch (arch) {
            case JUNGLE_TEMPLE -> {
                // 3-storey accessible stepped pyramid with 4 grand exterior staircases + interior ladder
                buildAccessiblePyramid(world, ORIGIN_X + hx, baseY, ORIGIN_Z + hz, pal);
                placedStructures.add(new Rect(hx - 14, hz - 14, 29, 29, baseY - ORIGIN_Y, baseY - ORIGIN_Y + 18));
            }
            case SUNKEN_COLOSSEUM -> {
                // 3-storey circular tiered colosseum with 4 wide grand staircases climbing every tier!
                int cx = 42 + rng.nextInt(44);
                int cz = 42 + rng.nextInt(44);
                buildAccessibleColosseum(world, ORIGIN_X + cx, ORIGIN_Y + 1, ORIGIN_Z + cz, pal);
                placedStructures.add(new Rect(cx - 26, cz - 26, 53, 53, 1, 17));
            }
            case CITADEL_KEEP -> {
                // Grand 3-storey keep + accessible courtyard walls
                buildAccessibleBuilding(world, ORIGIN_X + hx - 10, baseY, ORIGIN_Z + hz - 10, 21, 19, 3, pal);
                placedStructures.add(new Rect(hx - 10, hz - 10, 21, 19, baseY - ORIGIN_Y, baseY - ORIGIN_Y + 16));
            }
            case CONTAINER_YARD -> {
                // 2 tall industrial sniper cranes + 3-tier stepped shipping container fort with ramps
                buildAccessibleCrane(world, ORIGIN_X + 20 + rng.nextInt(30), ORIGIN_Y + heightMap[35][35] + 1, ORIGIN_Z + 20 + rng.nextInt(30));
                buildAccessibleCrane(world, ORIGIN_X + 75 + rng.nextInt(30), ORIGIN_Y + heightMap[90][90] + 1, ORIGIN_Z + 75 + rng.nextInt(30));
                placeSteppedContainerStacks(world);
            }
            default -> {
                // Large asymmetrical 3-storey L-shaped compound with full stairs + roof balconies
                buildAccessibleBuilding(world, ORIGIN_X + hx - 8, baseY, ORIGIN_Z + hz - 7, 17, 15, 3, pal);
                placedStructures.add(new Rect(hx - 8, hz - 7, 17, 15, baseY - ORIGIN_Y, baseY - ORIGIN_Y + 16));
            }
        }
    }

    private void placeOrganicBuildings(World world, MapArchetype arch, Palette pal) {
        if (arch == MapArchetype.SKY_ISLANDS) return;

        int targetBuildings = (arch == MapArchetype.CONTAINER_YARD) ? 6 : 9 + rng.nextInt(4);
        int attempts = 0;

        while (placedStructures.size() < targetBuildings && attempts < 220) {
            attempts++;
            int typeRoll = rng.nextInt(100);
            int w, d, floors;

            if (typeRoll < 48) {
                // 3-storey tactical building (varied rectangular footprint)
                w = 11 + rng.nextInt(6);
                d = 11 + rng.nextInt(6);
                floors = 3;
            } else if (typeRoll < 78) {
                // 2-storey house / bunker / outpost
                w = 10 + rng.nextInt(5);
                d = 10 + rng.nextInt(5);
                floors = 2;
            } else {
                // 3-storey narrow watchtower / sniper spire
                w = 9;
                d = 9;
                floors = 3;
            }

            int x = 6 + rng.nextInt(ARENA_SIZE - w - 12);
            int z = 6 + rng.nextInt(ARENA_SIZE - d - 12);

            // Avoid spawning buildings in deep water
            if (world.getBlockAt(ORIGIN_X + x + w / 2, ORIGIN_Y + 1, ORIGIN_Z + z + d / 2).getType() == Material.WATER) {
                continue;
            }

            int groundH = heightMap[x + w / 2][z + d / 2];
            int baseY = ORIGIN_Y + groundH + 1;
            if (baseY + floors * 5 + 3 >= ORIGIN_Y + WALL_HEIGHT) {
                floors = Math.max(2, (ORIGIN_Y + WALL_HEIGHT - baseY - 3) / 5);
            }

            Rect candidate = new Rect(x, z, w, d, groundH + 1, groundH + 1 + floors * 5);
            boolean overlaps = false;
            for (Rect existing : placedStructures) {
                if (candidate.overlaps(existing, 4)) {
                    overlaps = true;
                    break;
                }
            }
            if (overlaps) continue;

            // Level a solid stone foundation underneath so buildings sit naturally on hills
            for (int bx = 0; bx < w; bx++) {
                for (int bz = 0; bz < d; bz++) {
                    for (int y = ORIGIN_Y + 1; y < baseY; y++) {
                        setBlock(world, ORIGIN_X + x + bx, y, ORIGIN_Z + z + bz, pal.subFloor);
                    }
                }
            }

            if (typeRoll >= 78) {
                buildAccessibleWatchtower(world, ORIGIN_X + x, baseY, ORIGIN_Z + z, pal);
            } else {
                buildAccessibleBuilding(world, ORIGIN_X + x, baseY, ORIGIN_Z + z, w, d, floors, pal);
            }
            placedStructures.add(candidate);
        }
    }

    // =========================================================================
    // FULLY ACCESSIBLE 2- AND 3-STOREY BUILDING
    // Every single floor has:
    //   1) A 2-block-wide walkable interior switchback staircase (Ground -> F2 -> F3 -> Roof)
    //   2) An opposite-corner ladder shaft with cleared 2x2 hatch landings
    //   3) Multiple ground doors + 2nd/3rd floor open jump-out balconies & windows
    // =========================================================================
    private void buildAccessibleBuilding(World world, int bx, int baseY, int bz, int w, int d,
                                         int floors, Palette pal) {
        final int floorH = 5; // 4 blocks interior headroom + 1 floor slab
        final int totalH = floors * floorH;
        boolean ruined = rng.nextInt(100) < 28; // ~28% chance of battle-damaged / breached walls

        // 1. Shell, floor slabs, doorways, windows, balconies, and roof parapet
        for (int x = 0; x < w; x++) {
            for (int z = 0; z < d; z++) {
                boolean edge = (x == 0 || x == w - 1 || z == 0 || z == d - 1);
                boolean corner = (x == 0 || x == w - 1) && (z == 0 || z == d - 1);

                // Ground floor foundation
                setBlock(world, bx + x, baseY - 1, bz + z, pal.lowerWall);

                for (int y = 0; y <= totalH; y++) {
                    boolean isSlab = (y > 0 && y % floorH == 0);
                    int localY = y % floorH;

                    if (isSlab) {
                        setBlock(world, bx + x, baseY + y, bz + z, (y == totalH) ? pal.roof : pal.upperWall);
                        continue;
                    }

                    if (corner) {
                        setBlock(world, bx + x, baseY + y, bz + z, pal.trim);
                    } else if (edge) {
                        // Wide 3-block doorways on all 4 sides of Ground Floor
                        boolean groundDoor = (y < 3) && (Math.abs(x - w / 2) <= 1 || Math.abs(z - d / 2) <= 1);
                        // Open jump-out balcony doorways on Floors 2 & 3
                        boolean upperBalconyDoor = (y >= floorH && localY >= 1 && localY <= 3)
                                && (Math.abs(x - w / 2) <= 1 || Math.abs(z - d / 2) <= 1);
                        // Firing windows
                        boolean win = (localY == 2 || localY == 3) && (x % 3 == 1 || z % 3 == 1);
                        // Random battle breach on ruined buildings
                        boolean breach = ruined && y > 1 && ((x * 13 + z * 7 + y * 5) % 19 == 0);

                        if (groundDoor || upperBalconyDoor || breach) {
                            setBlock(world, bx + x, baseY + y, bz + z, Material.AIR);
                        } else if (win) {
                            setBlock(world, bx + x, baseY + y, bz + z, Material.GLASS_PANE);
                        } else {
                            setBlock(world, bx + x, baseY + y, bz + z, (y < floorH) ? pal.lowerWall : pal.upperWall);
                        }
                    } else {
                        setBlock(world, bx + x, baseY + y, bz + z, Material.AIR);
                    }
                }

                // Rooftop cover parapet with firing gaps
                if (edge && (x + z) % 2 == 0) {
                    setBlock(world, bx + x, baseY + totalH + 1, bz + z, pal.trim);
                }
            }
        }

        // 2. Exterior balconies jutting out on Floor 2 (and Floor 3) for sniping & flanking
        for (int f = 1; f < floors; f++) {
            int fy = baseY + f * floorH;
            for (int dx = -2; dx <= 2; dx++) {
                setBlock(world, bx + w / 2 + dx, fy, bz - 1, pal.upperWall);
                setBlock(world, bx + w / 2 + dx, fy, bz - 2, pal.upperWall);
                setBlock(world, bx + w / 2 + dx, fy + 1, bz - 2, pal.fence);
            }
        }

        // 3. WIDE 2-BLOCK WALKABLE INTERIOR SWITCHBACK STAIRCASE (Ground -> F2 -> F3 -> Roof)
        for (int f = 0; f < floors; f++) {
            int fy = baseY + f * floorH;
            boolean goEast = (f % 2 == 0);
            int zRow = goEast ? (bz + 2) : (bz + d - 4);

            for (int step = 0; step < floorH; step++) {
                int sx = goEast ? (bx + 2 + step) : (bx + w - 3 - step);
                int sy = fy + step;
                BlockFace face = goEast ? BlockFace.EAST : BlockFace.WEST;

                // 2-wide stairs
                setStair(world, sx, sy, zRow, face, pal.stair);
                setStair(world, sx, sy, zRow + 1, face, pal.stair);

                // Generous 4-block headroom cleared right through the ceiling slab above!
                for (int clear = 1; clear <= 4; clear++) {
                    setBlock(world, sx, sy + clear, zRow, Material.AIR);
                    setBlock(world, sx, sy + clear, zRow + 1, Material.AIR);
                }
            }
            // Clear landing entry & exit at top of stairs so you walk straight onto the next floor/roof
            int topX = goEast ? (bx + 2 + floorH) : (bx + w - 3 - floorH);
            for (int clear = 1; clear <= 3; clear++) {
                setBlock(world, topX, fy + floorH + clear - 1, zRow, Material.AIR);
                setBlock(world, topX, fy + floorH + clear - 1, zRow + 1, Material.AIR);
            }
        }

        // 4. SECONDARY LADDER SHAFT in the opposite corner (Ground -> Roof) with open exit
        int lx = bx + w - 2;
        int lz = bz + 2;
        for (int y = 0; y <= totalH; y++) {
            setBlock(world, lx, baseY + y, lz - 1, pal.trim); // solid backing wall
            setBlock(world, lx, baseY + y, lz, Material.AIR);
            setLadder(world, lx, baseY + y, lz, BlockFace.SOUTH);
            // Open side exit on every floor so you never get stuck in a 1x1 tube
            setBlock(world, lx - 1, baseY + y, lz, Material.AIR);
            if (y % floorH != 0) {
                setBlock(world, lx, baseY + y, lz + 1, Material.AIR);
            }
        }
        // Clear roof hatch exit above ladder
        setBlock(world, lx, baseY + totalH + 1, lz, Material.AIR);
        setBlock(world, lx, baseY + totalH + 2, lz, Material.AIR);
        setBlock(world, lx - 1, baseY + totalH + 1, lz, Material.AIR);

        // 5. Interior lighting + spawns on every level
        for (int f = 0; f < floors; f++) {
            setBlock(world, bx + w / 2, baseY + (f + 1) * floorH - 1, bz + d / 2, pal.accent);
            addSpawn(world, bx + w / 2.0, baseY + f * floorH + 1.0, bz + d / 2.0);
        }
        addSpawn(world, bx + w / 2.0, baseY + totalH + 1.0, bz + d / 2.0);
    }

    private void buildAccessibleWatchtower(World world, int bx, int baseY, int bz, Palette pal) {
        buildAccessibleBuilding(world, bx, baseY, bz, 9, 9, 3, pal);
    }

    /**
     * 3-storey stepped pyramid with 4 wide exterior staircases climbing all 3 tiers + hollow rooms.
     */
    private void buildAccessiblePyramid(World world, int cx, int baseY, int cz, Palette pal) {
        int[] radii = {14, 9, 5};
        int[] tierY = {0, 5, 10};
        for (int t = 0; t < 3; t++) {
            int r = radii[t];
            int by = baseY + tierY[t];
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    boolean edge = (Math.abs(dx) == r || Math.abs(dz) == r);
                    setBlock(world, cx + dx, by + 4, cz + dz, pal.lowerWall);
                    if (edge) {
                        boolean door = (Math.abs(dx) <= 1 || Math.abs(dz) <= 1);
                        for (int y = 0; y < 4; y++) {
                            if (door && y < 3) continue;
                            setBlock(world, cx + dx, by + y, cz + dz, pal.lowerWall);
                        }
                    } else {
                        for (int y = 0; y < 4; y++) setBlock(world, cx + dx, by + y, cz + dz, Material.AIR);
                    }
                }
            }
            // Wide exterior staircases on North and South faces climbing up onto this tier's terrace
            for (int s = 0; s < 5; s++) {
                for (int w = -1; w <= 1; w++) {
                    setStair(world, cx + w, by + s, cz + r + 5 - s, BlockFace.NORTH, pal.stair);
                    setStair(world, cx + w, by + s, cz - r - 5 + s, BlockFace.SOUTH, pal.stair);
                }
            }
            addSpawn(world, cx + 0.5, by + 5.0, cz + r - 1.5);
        }
        // Central ladder shaft inside the pyramid linking all 3 interior chambers to the summit
        for (int y = 0; y <= 14; y++) {
            setBlock(world, cx, baseY + y, cz - 1, pal.trim);
            setBlock(world, cx, baseY + y, cz, Material.AIR);
            setLadder(world, cx, baseY + y, cz, BlockFace.SOUTH);
        }
        addSpawn(world, cx + 0.5, baseY + 15.0, cz + 2.5);
    }

    /**
     * 3-storey circular tiered colosseum with 4 wide grand staircases climbing every tier.
     */
    private void buildAccessibleColosseum(World world, int cx, int baseY, int cz, Palette pal) {
        for (int dx = -26; dx <= 26; dx++) {
            for (int dz = -26; dz <= 26; dz++) {
                double d = Math.hypot(dx, dz);
                if (d < 13) {
                    if ((Math.abs(dx) == 6 || Math.abs(dz) == 6) && Math.abs(dx) + Math.abs(dz) <= 12) {
                        for (int y = 0; y < 5; y++) setBlock(world, cx + dx, baseY + y, cz + dz, pal.lowerWall);
                    }
                } else if (d <= 26) {
                    boolean gate = (Math.abs(dx) <= 2 || Math.abs(dz) <= 2);
                    if (gate) continue;
                    int tier = (d < 17.5) ? 4 : (d < 22.0) ? 9 : 14;
                    setBlock(world, cx + dx, baseY + tier, cz + dz, pal.lowerWall);
                    if (d > 24.5) {
                        for (int y = 0; y <= 15; y++) {
                            if ((dx + dz) % 4 == 0 && y % 5 != 0) continue;
                            setBlock(world, cx + dx, baseY + y, cz + dz, pal.upperWall);
                        }
                    }
                }
            }
        }
        // 4 grand radial staircases climbing from arena floor -> Tier 1 -> Tier 2 -> Tier 3
        for (int s = 0; s < 14; s++) {
            int r = 11 + s;
            for (int w = -1; w <= 1; w++) {
                setStair(world, cx + r, baseY + s, cz + w, BlockFace.EAST, pal.stair);
                setStair(world, cx - r, baseY + s, cz + w, BlockFace.WEST, pal.stair);
                setStair(world, cx + w, baseY + s, cz + r, BlockFace.SOUTH, pal.stair);
                setStair(world, cx + w, baseY + s, cz - r, BlockFace.NORTH, pal.stair);
                for (int cl = 1; cl <= 3; cl++) {
                    setBlock(world, cx + r, baseY + s + cl, cz + w, Material.AIR);
                    setBlock(world, cx - r, baseY + s + cl, cz + w, Material.AIR);
                    setBlock(world, cx + w, baseY + s + cl, cz + r, Material.AIR);
                    setBlock(world, cx + w, baseY + s + cl, cz - r, Material.AIR);
                }
            }
        }
        addSpawn(world, cx + 0.5, baseY + 1.0, cz + 0.5);
        addSpawn(world, cx + 15.5, baseY + 5.0, cz + 0.5);
        addSpawn(world, cx - 20.5, baseY + 10.0, cz + 0.5);
        addSpawn(world, cx + 0.5, baseY + 15.0, cz + 23.5);
    }

    private void placeSteppedContainerStacks(World world) {
        Material[] colors = {Material.RED_CONCRETE, Material.BLUE_CONCRETE, Material.ORANGE_CONCRETE,
                Material.GREEN_CONCRETE, Material.YELLOW_CONCRETE, Material.CYAN_CONCRETE};
        for (int i = 0; i < 8; i++) {
            boolean alongX = rng.nextBoolean();
            int sx = 12 + rng.nextInt(ARENA_SIZE - 30);
            int sz = 12 + rng.nextInt(ARENA_SIZE - 30);
            int by = ORIGIN_Y + heightMap[sx][sz] + 1;
            int w = alongX ? 14 : 6;
            int d = alongX ? 6 : 14;
            Rect r = new Rect(sx, sz, w, d, by - ORIGIN_Y, by - ORIGIN_Y + 12);
            boolean overlap = false;
            for (Rect ex : placedStructures) if (r.overlaps(ex, 3)) { overlap = true; break; }
            if (overlap) continue;

            buildShippingContainer(world, ORIGIN_X + sx, by, ORIGIN_Z + sz, alongX, colors[i % colors.length]);
            buildShippingContainer(world, ORIGIN_X + sx + (alongX ? 2 : 0), by + 4, ORIGIN_Z + sz + (alongX ? 0 : 2), alongX, colors[(i + 2) % colors.length]);
            // Side ladder climbing both stacked containers to the roof!
            for (int y = 0; y <= 8; y++) {
                setBlock(world, ORIGIN_X + sx + 2, by + y, ORIGIN_Z + sz - 1, Material.AIR);
                setLadder(world, ORIGIN_X + sx + 2, by + y, ORIGIN_Z + sz - 1, BlockFace.NORTH);
            }
            addSpawn(world, ORIGIN_X + sx + 4.5, by + 8.0, ORIGIN_Z + sz + 2.5);
            placedStructures.add(r);
        }
    }

    private void buildAccessibleCrane(World world, int bx, int by, int bz) {
        for (int y = 0; y < 15; y++) {
            setBlock(world, bx, by + y, bz, Material.YELLOW_CONCRETE);
            setBlock(world, bx + 4, by + y, bz, Material.YELLOW_CONCRETE);
            setBlock(world, bx, by + y, bz + 4, Material.YELLOW_CONCRETE);
            setBlock(world, bx + 4, by + y, bz + 4, Material.YELLOW_CONCRETE);
            setBlock(world, bx + 2, by + y, bz + 1, Material.GRAY_CONCRETE);
            setBlock(world, bx + 2, by + y, bz + 2, Material.AIR);
            setLadder(world, bx + 2, by + y, bz + 2, BlockFace.SOUTH);
        }
        for (int x = -1; x <= 5; x++) {
            for (int z = -1; z <= 5; z++) {
                setBlock(world, bx + x, by + 15, bz + z, Material.IRON_BLOCK);
                if (x == -1 || x == 5 || z == -1 || z == 5) setBlock(world, bx + x, by + 16, bz + z, Material.IRON_BARS);
            }
        }
        // Clear hatch right above the ladder on the crane deck
        setBlock(world, bx + 2, by + 15, bz + 2, Material.AIR);
        setLadder(world, bx + 2, by + 15, bz + 2, BlockFace.SOUTH);
        for (int arm = 5; arm <= 20; arm++) setBlock(world, bx + arm, by + 15, bz + 2, Material.YELLOW_CONCRETE);
        addSpawn(world, bx + 2.5, by + 16.0, bz + 3.5);
    }

    // =========================================================================
    // 4. SKYBRIDGES, WATERFALLS, TREES & ORGANIC COVER
    // =========================================================================
    private void connectStructuresWithSkybridges(World world, Palette pal, int maxBridges) {
        if (placedStructures.size() < 2) return;
        int built = 0;
        for (int i = 0; i < placedStructures.size() && built < maxBridges; i++) {
            Rect a = placedStructures.get(i);
            Rect closest = null;
            double bestD = 46.0;
            for (int j = i + 1; j < placedStructures.size(); j++) {
                Rect b = placedStructures.get(j);
                double d = Math.hypot(a.cx - b.cx, a.cz - b.cz);
                if (d > 14.0 && d < bestD) {
                    bestD = d;
                    closest = b;
                }
            }
            if (closest != null) {
                int yA = ORIGIN_Y + Math.min(a.topY, a.baseY + 10);
                int yB = ORIGIN_Y + Math.min(closest.topY, closest.baseY + 10);
                buildWalkableBridge(world, ORIGIN_X + a.cx, yA, ORIGIN_Z + a.cz,
                        ORIGIN_X + closest.cx, yB, ORIGIN_Z + closest.cz, pal.upperWall, pal.fence);
                built++;
            }
        }
    }

    private void buildWalkableBridge(World world, int x1, int y1, int z1, int x2, int y2, int z2,
                                     Material deck, Material rail) {
        int steps = Math.max(Math.abs(x2 - x1), Math.abs(z2 - z1));
        if (steps < 4) return;
        for (int i = 2; i <= steps - 2; i++) {
            double t = (double) i / steps;
            int bx = (int) Math.round(x1 + (x2 - x1) * t);
            int by = (int) Math.round(y1 + (y2 - y1) * t);
            int bz = (int) Math.round(z1 + (z2 - z1) * t);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (Math.abs(dx) + Math.abs(dz) <= 1) {
                        setBlock(world, bx + dx, by, bz + dz, deck);
                        setBlock(world, bx + dx, by + 1, bz + dz, Material.AIR);
                        setBlock(world, bx + dx, by + 2, bz + dz, Material.AIR);
                        setBlock(world, bx + dx, by + 3, bz + dz, Material.AIR);
                    }
                }
            }
            if (i % 4 == 0) {
                setBlock(world, bx, by + 1, bz + 2, rail);
            }
        }
    }

    private void buildScenicWaterfallFeature(World world, Palette pal) {
        int wx = 16 + rng.nextInt(ARENA_SIZE - 32);
        int wz = 16 + rng.nextInt(ARENA_SIZE - 32);
        int baseY = ORIGIN_Y + heightMap[wx][wz] + 1;

        // Craggy rock cliff with cascading waterfall into a glowing pool
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -4; dz <= 2; dz++) {
                int h = 10 - Math.abs(dx) - Math.max(0, dz);
                for (int y = 0; y < h; y++) {
                    setBlock(world, ORIGIN_X + wx + dx, baseY + y, ORIGIN_Z + wz + dz,
                            rng.nextBoolean() ? Material.STONE : Material.MOSSY_COBBLESTONE);
                }
            }
        }
        for (int y = 0; y <= 9; y++) {
            setBlock(world, ORIGIN_X + wx, baseY + y, ORIGIN_Z + wz + 2, Material.WATER);
            setBlock(world, ORIGIN_X + wx + 1, baseY + y, ORIGIN_Z + wz + 2, Material.WATER);
        }
        for (int dx = -3; dx <= 4; dx++) {
            for (int dz = 3; dz <= 7; dz++) {
                boolean rim = (dx == -3 || dx == 4 || dz == 7);
                setBlock(world, ORIGIN_X + wx + dx, baseY, ORIGIN_Z + wz + dz, rim ? pal.cover : Material.WATER);
            }
        }
    }

    private void scatterOrganicCoverAndTrees(World world, MapArchetype arch, Palette pal, int mult) {
        boolean urban = (arch == MapArchetype.CONTAINER_YARD || arch == MapArchetype.NEON_ROOFTOPS);
        int treeCount = (urban ? 10 : 38) * mult;
        int coverCount = 34 * mult;

        // Clustered groves of trees (more natural than uniform dots)
        int groves = Math.max(3, treeCount / 5);
        for (int g = 0; g < groves; g++) {
            int gx = 10 + rng.nextInt(ARENA_SIZE - 20);
            int gz = 10 + rng.nextInt(ARENA_SIZE - 20);
            for (int t = 0; t < 5; t++) {
                int tx = clamp(gx + rng.nextInt(15) - 7, 5, ARENA_SIZE - 6);
                int tz = clamp(gz + rng.nextInt(15) - 7, 5, ARENA_SIZE - 6);
                int by = ORIGIN_Y + heightMap[tx][tz] + 1;
                if (world.getBlockAt(ORIGIN_X + tx, by - 1, ORIGIN_Z + tz).getType() == Material.WATER) continue;
                if (world.getBlockAt(ORIGIN_X + tx, by, ORIGIN_Z + tz).getType() != Material.AIR) continue;
                buildTree(world, ORIGIN_X + tx, ORIGIN_Z + tz, by, pal.log, pal.leaves);
            }
        }

        // L-shaped cover walls, boulders, and crate stacks breaking up open sightlines
        for (int i = 0; i < coverCount; i++) {
            int cx = 6 + rng.nextInt(ARENA_SIZE - 12);
            int cz = 6 + rng.nextInt(ARENA_SIZE - 12);
            int by = ORIGIN_Y + heightMap[cx][cz] + 1;
            if (world.getBlockAt(ORIGIN_X + cx, by - 1, ORIGIN_Z + cz).getType() == Material.WATER) continue;
            if (world.getBlockAt(ORIGIN_X + cx, by, ORIGIN_Z + cz).getType() != Material.AIR) continue;

            int shape = rng.nextInt(3);
            if (shape == 0) {
                // L-shaped tactical barricade
                for (int k = 0; k < 4; k++) {
                    setBlock(world, ORIGIN_X + cx + k, by, ORIGIN_Z + cz, pal.cover);
                    if (k < 3) setBlock(world, ORIGIN_X + cx + k, by + 1, ORIGIN_Z + cz, pal.cover);
                    setBlock(world, ORIGIN_X + cx, by, ORIGIN_Z + cz + k, pal.cover);
                }
            } else if (shape == 1) {
                // Natural boulder / crate cluster
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        setBlock(world, ORIGIN_X + cx + dx, by, ORIGIN_Z + cz + dz, pal.cover);
                        if (Math.abs(dx) + Math.abs(dz) <= 1) {
                            setBlock(world, ORIGIN_X + cx + dx, by + 1, ORIGIN_Z + cz + dz, pal.lowerWall);
                        }
                    }
                }
            } else {
                // Ruined pillar / sniper shield
                for (int y = 0; y < 3; y++) {
                    setBlock(world, ORIGIN_X + cx, by + y, ORIGIN_Z + cz, pal.trim);
                    setBlock(world, ORIGIN_X + cx + 1, by + y, ORIGIN_Z + cz, pal.cover);
                }
            }
        }
    }

    private void collectExtraSafeSpawns(World world) {
        for (int tries = 0; tries < 40 && spawnPoints.size() < 24; tries++) {
            int x = 8 + rng.nextInt(ARENA_SIZE - 16);
            int z = 8 + rng.nextInt(ARENA_SIZE - 16);
            int y = ORIGIN_Y + heightMap[x][z] + 1;
            Material below = world.getBlockAt(ORIGIN_X + x, y - 1, ORIGIN_Z + z).getType();
            Material at = world.getBlockAt(ORIGIN_X + x, y, ORIGIN_Z + z).getType();
            Material above = world.getBlockAt(ORIGIN_X + x, y + 1, ORIGIN_Z + z).getType();
            if (below.isSolid() && below != Material.WATER && at == Material.AIR && above == Material.AIR) {
                addSpawn(world, ORIGIN_X + x + 0.5, y, ORIGIN_Z + z + 0.5);
            }
        }
    }

    private void buildOrganicIsland(World world, int cx, int topY, int cz, int radius, Palette pal) {
        double phase = rng.nextDouble() * Math.PI * 2.0;
        for (int dx = -radius - 2; dx <= radius + 2; dx++) {
            for (int dz = -radius - 2; dz <= radius + 2; dz++) {
                double ang = Math.atan2(dz, dx);
                double wobble = Math.sin(ang * 3.0 + phase) * 1.8;
                double d = Math.hypot(dx, dz);
                if (d > radius + wobble) continue;
                int depth = Math.max(1, (int) ((radius + wobble - d) * 0.6));
                setBlock(world, cx + dx, topY, cz + dz, pal.floor);
                for (int dy = 1; dy <= depth; dy++) {
                    setBlock(world, cx + dx, topY - dy, cz + dz, (dy == 1) ? Material.DIRT : pal.subFloor);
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

    private void buildTree(World world, int tx, int tz, int baseY, Material log, Material leaves) {
        int height = 4 + rng.nextInt(4);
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

    private int clamp(int val, int min, int max) {
        return Math.max(min, Math.min(max, val));
    }

    private void setBlock(World world, int x, int y, int z, Material mat) {
        if (x < ORIGIN_X - 1 || x > ORIGIN_X + ARENA_SIZE || z < ORIGIN_Z - 1 || z > ORIGIN_Z + ARENA_SIZE) return;
        if (y < ORIGIN_Y - 1 || y > ORIGIN_Y + WALL_HEIGHT + 1) return;
        Block b = world.getBlockAt(x, y, z);
        if (b.getType() != mat) b.setType(mat, false);
    }

    private void setStair(World world, int x, int y, int z, BlockFace facing, Material stairMat) {
        if (x < ORIGIN_X || x >= ORIGIN_X + ARENA_SIZE || z < ORIGIN_Z || z >= ORIGIN_Z + ARENA_SIZE) return;
        if (y <= ORIGIN_Y || y >= ORIGIN_Y + WALL_HEIGHT) return;
        Block b = world.getBlockAt(x, y, z);
        b.setType(stairMat, false);
        BlockData data = b.getBlockData();
        if (data instanceof Directional dir) {
            dir.setFacing(facing);
            b.setBlockData(dir, false);
        }
    }

    private void setLadder(World world, int x, int y, int z, BlockFace facing) {
        if (x < ORIGIN_X || x >= ORIGIN_X + ARENA_SIZE || z < ORIGIN_Z || z >= ORIGIN_Z + ARENA_SIZE) return;
        if (y <= ORIGIN_Y || y >= ORIGIN_Y + WALL_HEIGHT) return;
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
