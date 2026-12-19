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
import java.util.List;
import java.util.Random;

/**
 * Generates a 128x128 interior, 3-level modular PvP arena centered near (0, 100, 0).
 */
public class ArenaGenerator {

    public static final int ORIGIN_X = -64;
    public static final int ORIGIN_Y = 100;
    public static final int ORIGIN_Z = -64;
    public static final int GRID_SIZE = 16;   // 16x16 tiles -> 128x128 interior
    public static final int CELL_SIZE = 8;
    public static final int ARENA_SIZE = GRID_SIZE * CELL_SIZE;
    public static final int LEVEL_HEIGHT = 6;
    public static final int WALL_HEIGHT = 26;

    private enum CellType {
        COURTYARD,
        BUNKER,
        STAIRWELL,
        SNIPER_TOWER,
        DOUBLE_DECK,
        PILLAR_HALL
    }

    private final Random rng = new Random();
    private final List<Location> spawnPoints = new ArrayList<>();
    private ArenaTheme currentTheme = ArenaTheme.INDUSTRIAL;

    public ArenaTheme getCurrentTheme() {
        return currentTheme;
    }

    public List<Location> getSpawnPoints() {
        return spawnPoints;
    }

    public ArenaTheme generateNewArena(World world) {
        currentTheme = ArenaTheme.randomDifferent(currentTheme, rng);
        spawnPoints.clear();

        for (int x = -1; x <= ARENA_SIZE; x++) {
            for (int z = -1; z <= ARENA_SIZE; z++) {
                boolean isBorder = (x == -1 || x == ARENA_SIZE || z == -1 || z == ARENA_SIZE);
                int wx = ORIGIN_X + x;
                int wz = ORIGIN_Z + z;

                setBlock(world, wx, ORIGIN_Y - 1, wz, Material.BEDROCK);
                setBlock(world, wx, ORIGIN_Y, wz, isBorder ? currentTheme.accent : currentTheme.floor);

                for (int y = 1; y <= WALL_HEIGHT; y++) {
                    if (isBorder) {
                        if (y == WALL_HEIGHT) {
                            setBlock(world, wx, ORIGIN_Y + y, wz, Material.BARRIER);
                        } else if (y % 6 == 0) {
                            setBlock(world, wx, ORIGIN_Y + y, wz, currentTheme.accent);
                        } else {
                            setBlock(world, wx, ORIGIN_Y + y, wz, currentTheme.wall);
                        }
                    } else {
                        setBlock(world, wx, ORIGIN_Y + y, wz, Material.AIR);
                    }
                }
                setBlock(world, wx, ORIGIN_Y + WALL_HEIGHT + 1, wz, Material.BARRIER);
            }
        }

        CellType[][] grid = new CellType[GRID_SIZE][GRID_SIZE];
        int stairs = 0;

        for (int gx = 0; gx < GRID_SIZE; gx++) {
            for (int gz = 0; gz < GRID_SIZE; gz++) {
                boolean isCorner = (gx == 0 || gx == GRID_SIZE - 1) && (gz == 0 || gz == GRID_SIZE - 1);
                boolean isMidTower = (gx == GRID_SIZE / 2 && gz == GRID_SIZE / 2);
                if (isCorner || isMidTower) {
                    grid[gx][gz] = CellType.SNIPER_TOWER;
                    continue;
                }
                int roll = rng.nextInt(100);
                if (roll < 26) {
                    grid[gx][gz] = CellType.COURTYARD;
                } else if (roll < 46) {
                    grid[gx][gz] = CellType.BUNKER;
                } else if (roll < 64) {
                    grid[gx][gz] = CellType.DOUBLE_DECK;
                } else if (roll < 80) {
                    grid[gx][gz] = CellType.PILLAR_HALL;
                } else if (roll < 92) {
                    grid[gx][gz] = CellType.STAIRWELL;
                    stairs++;
                } else {
                    grid[gx][gz] = CellType.SNIPER_TOWER;
                }
            }
        }

        while (stairs < 14) {
            int gx = 1 + rng.nextInt(GRID_SIZE - 2);
            int gz = 1 + rng.nextInt(GRID_SIZE - 2);
            if (grid[gx][gz] != CellType.STAIRWELL) {
                grid[gx][gz] = CellType.STAIRWELL;
                stairs++;
            }
        }

        for (int gx = 0; gx < GRID_SIZE; gx++) {
            for (int gz = 0; gz < GRID_SIZE; gz++) {
                int bx = ORIGIN_X + gx * CELL_SIZE;
                int bz = ORIGIN_Z + gz * CELL_SIZE;
                switch (grid[gx][gz]) {
                    case COURTYARD -> buildCourtyard(world, bx, bz);
                    case BUNKER -> buildBunker(world, bx, bz);
                    case STAIRWELL -> buildStairwell(world, bx, bz);
                    case SNIPER_TOWER -> buildSniperTower(world, bx, bz);
                    case DOUBLE_DECK -> buildDoubleDeck(world, bx, bz);
                    case PILLAR_HALL -> buildPillarHall(world, bx, bz);
                }
            }
        }

        for (int gx = 0; gx < GRID_SIZE; gx++) {
            for (int gz = 0; gz < GRID_SIZE; gz++) {
                if (!hasUpperLevel(grid[gx][gz])) continue;

                if (gx + 1 < GRID_SIZE && hasUpperLevel(grid[gx + 1][gz]) && rng.nextInt(100) < 70) {
                    buildCatwalkX(world, ORIGIN_X + (gx + 1) * CELL_SIZE - 2, ORIGIN_Y + LEVEL_HEIGHT, ORIGIN_Z + gz * CELL_SIZE + 3, 4);
                }
                if (gz + 1 < GRID_SIZE && hasUpperLevel(grid[gx][gz + 1]) && rng.nextInt(100) < 70) {
                    buildCatwalkZ(world, ORIGIN_X + gx * CELL_SIZE + 3, ORIGIN_Y + LEVEL_HEIGHT, ORIGIN_Z + (gz + 1) * CELL_SIZE - 2, 4);
                }
                if (hasThirdLevel(grid[gx][gz])) {
                    if (gx + 1 < GRID_SIZE && hasThirdLevel(grid[gx + 1][gz])) {
                        buildCatwalkX(world, ORIGIN_X + (gx + 1) * CELL_SIZE - 2, ORIGIN_Y + LEVEL_HEIGHT * 2, ORIGIN_Z + gz * CELL_SIZE + 3, 4);
                    }
                    if (gz + 1 < GRID_SIZE && hasThirdLevel(grid[gx][gz + 1])) {
                        buildCatwalkZ(world, ORIGIN_X + gx * CELL_SIZE + 3, ORIGIN_Y + LEVEL_HEIGHT * 2, ORIGIN_Z + (gz + 1) * CELL_SIZE - 2, 4);
                    }
                }
            }
        }

        for (int gx = 0; gx < GRID_SIZE; gx++) {
            for (int gz = 0; gz < GRID_SIZE; gz++) {
                setBlock(world, ORIGIN_X + gx * CELL_SIZE + 4, ORIGIN_Y, ORIGIN_Z + gz * CELL_SIZE + 4, currentTheme.light);
            }
        }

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
            spawnPoints.add(new Location(world, ORIGIN_X + 64.5, ORIGIN_Y + 1.0, ORIGIN_Z + 64.5));
        }

        return currentTheme;
    }

    private boolean hasUpperLevel(CellType t) {
        return t == CellType.BUNKER || t == CellType.STAIRWELL || t == CellType.SNIPER_TOWER || t == CellType.DOUBLE_DECK;
    }

    private boolean hasThirdLevel(CellType t) {
        return t == CellType.SNIPER_TOWER || t == CellType.STAIRWELL;
    }

    private void buildCourtyard(World world, int bx, int bz) {
        int ox = rng.nextBoolean() ? 2 : 4;
        int oz = rng.nextBoolean() ? 2 : 4;
        for (int i = 0; i < 3; i++) {
            setBlock(world, bx + ox + (i < 2 ? i : 0), ORIGIN_Y + 1, bz + oz + (i == 2 ? 1 : 0), currentTheme.wall);
            if (i == 0) {
                setBlock(world, bx + ox, ORIGIN_Y + 2, bz + oz, currentTheme.slab);
            }
        }
        addSpawn(world, bx + 4.5, ORIGIN_Y + 1.0, bz + 4.5);
    }

    private void buildBunker(World world, int bx, int bz) {
        int y0 = ORIGIN_Y;
        int roofY = y0 + LEVEL_HEIGHT;

        for (int x = 1; x <= 6; x++) {
            for (int z = 1; z <= 6; z++) {
                boolean edge = (x == 1 || x == 6 || z == 1 || z == 6);
                setBlock(world, bx + x, roofY, bz + z, currentTheme.floor);

                if (edge) {
                    boolean doorway = (x == 3 || x == 4 || z == 3 || z == 4);
                    for (int y = 1; y < LEVEL_HEIGHT; y++) {
                        if (doorway && y <= 3) continue;
                        if (!doorway && y == 2 && (x == 2 || x == 5 || z == 2 || z == 5)) continue;
                        setBlock(world, bx + x, y0 + y, bz + z, currentTheme.wall);
                    }
                    if ((x + z) % 2 == 0) {
                        setBlock(world, bx + x, roofY + 1, bz + z, currentTheme.wall);
                    } else {
                        setBlock(world, bx + x, roofY + 1, bz + z, currentTheme.railing);
                    }
                }
            }
        }
        addSpawn(world, bx + 3.5, y0 + 1.0, bz + 3.5);
        addSpawn(world, bx + 3.5, roofY + 1.0, bz + 3.5);
    }

    private void buildDoubleDeck(World world, int bx, int bz) {
        int y0 = ORIGIN_Y;
        int y2 = y0 + LEVEL_HEIGHT;

        int[] corners = {1, 6};
        for (int cx : corners) {
            for (int cz : corners) {
                for (int y = 1; y <= LEVEL_HEIGHT; y++) {
                    setBlock(world, bx + cx, y0 + y, bz + cz, currentTheme.accent);
                }
            }
        }

        for (int x = 1; x <= 6; x++) {
            for (int z = 1; z <= 6; z++) {
                setBlock(world, bx + x, y2, bz + z, currentTheme.floor);
                boolean edge = (x == 1 || x == 6 || z == 1 || z == 6);
                if (edge && x != 3 && x != 4 && z != 3 && z != 4) {
                    setBlock(world, bx + x, y2 + 1, bz + z, currentTheme.railing);
                }
            }
        }

        setBlock(world, bx + 3, y0 + 1, bz + 3, currentTheme.accent);
        setBlock(world, bx + 4, y0 + 1, bz + 4, currentTheme.accent);
        setBlock(world, bx + 3, y0 + 2, bz + 3, currentTheme.slab);

        addSpawn(world, bx + 2.5, y0 + 1.0, bz + 5.5);
        addSpawn(world, bx + 3.5, y2 + 1.0, bz + 3.5);
    }

    private void buildStairwell(World world, int bx, int bz) {
        int y0 = ORIGIN_Y;
        int y2 = y0 + LEVEL_HEIGHT;
        int y3 = y0 + LEVEL_HEIGHT * 2;

        for (int x = 1; x <= 6; x++) {
            for (int z = 1; z <= 6; z++) {
                setBlock(world, bx + x, y2, bz + z, currentTheme.floor);
                setBlock(world, bx + x, y3, bz + z, currentTheme.floor);
            }
        }

        for (int step = 0; step < LEVEL_HEIGHT; step++) {
            int sx = bx + 1 + step;
            int sy = y0 + 1 + step;
            setStair(world, sx, sy, bz + 2, BlockFace.EAST);
            setStair(world, sx, sy, bz + 3, BlockFace.EAST);
            for (int clearY = sy + 1; clearY <= y2 + 2; clearY++) {
                setBlock(world, sx, clearY, bz + 2, Material.AIR);
                setBlock(world, sx, clearY, bz + 3, Material.AIR);
            }
        }

        for (int step = 0; step < LEVEL_HEIGHT; step++) {
            int sx = bx + 6 - step;
            int sy = y2 + 1 + step;
            setStair(world, sx, sy, bz + 4, BlockFace.WEST);
            setStair(world, sx, sy, bz + 5, BlockFace.WEST);
            for (int clearY = sy + 1; clearY <= y3 + 2; clearY++) {
                setBlock(world, sx, clearY, bz + 4, Material.AIR);
                setBlock(world, sx, clearY, bz + 5, Material.AIR);
            }
        }

        for (int x = 1; x <= 6; x++) {
            if (x != 3 && x != 4) {
                setBlock(world, bx + x, y3 + 1, bz + 1, currentTheme.railing);
                setBlock(world, bx + x, y3 + 1, bz + 6, currentTheme.railing);
            }
        }
    }

    private void buildSniperTower(World world, int bx, int bz) {
        int y0 = ORIGIN_Y;
        int y2 = y0 + LEVEL_HEIGHT;
        int y3 = y0 + LEVEL_HEIGHT * 2;

        int[] cols = {1, 6};
        for (int cx : cols) {
            for (int cz : cols) {
                for (int y = 1; y <= LEVEL_HEIGHT * 2; y++) {
                    setBlock(world, bx + cx, y0 + y, bz + cz, currentTheme.accent);
                }
            }
        }

        for (int x = 1; x <= 6; x++) {
            for (int z = 1; z <= 6; z++) {
                setBlock(world, bx + x, y2, bz + z, currentTheme.floor);
                setBlock(world, bx + x, y3, bz + z, currentTheme.floor);
            }
        }

        for (int x = 1; x <= 6; x++) {
            for (int z = 1; z <= 6; z++) {
                boolean edge = (x == 1 || x == 6 || z == 1 || z == 6);
                if (edge) {
                    setBlock(world, bx + x, y3 + 1, bz + z, currentTheme.wall);
                    if ((x + z) % 2 == 0) {
                        setBlock(world, bx + x, y3 + 2, bz + z, currentTheme.slab);
                    }
                }
            }
        }

        for (int y = 1; y <= LEVEL_HEIGHT * 2; y++) {
            setBlock(world, bx + 3, y0 + y, bz + 3, currentTheme.accent);
            setBlock(world, bx + 3, y0 + y, bz + 4, Material.AIR);
            setLadder(world, bx + 3, y0 + y, bz + 4, BlockFace.SOUTH);
        }

        addSpawn(world, bx + 4.5, y0 + 1.0, bz + 2.5);
        addSpawn(world, bx + 4.5, y2 + 1.0, bz + 2.5);
    }

    private void buildPillarHall(World world, int bx, int bz) {
        int[] pts = {2, 5};
        for (int px : pts) {
            for (int pz : pts) {
                for (int y = 1; y <= 4; y++) {
                    setBlock(world, bx + px, ORIGIN_Y + y, bz + pz, currentTheme.accent);
                }
            }
        }
        addSpawn(world, bx + 3.5, ORIGIN_Y + 1.0, bz + 3.5);
    }

    private void buildCatwalkX(World world, int startX, int y, int z, int length) {
        for (int i = 0; i < length; i++) {
            setBlock(world, startX + i, y, z, currentTheme.floor);
            setBlock(world, startX + i, y, z + 1, currentTheme.floor);
            setBlock(world, startX + i, y + 1, z, Material.AIR);
            setBlock(world, startX + i, y + 1, z + 1, Material.AIR);
            setBlock(world, startX + i, y + 2, z, Material.AIR);
            setBlock(world, startX + i, y + 2, z + 1, Material.AIR);
        }
    }

    private void buildCatwalkZ(World world, int x, int y, int startZ, int length) {
        for (int i = 0; i < length; i++) {
            setBlock(world, x, y, startZ + i, currentTheme.floor);
            setBlock(world, x + 1, y, startZ + i, currentTheme.floor);
            setBlock(world, x, y + 1, startZ + i, Material.AIR);
            setBlock(world, x + 1, y + 1, startZ + i, Material.AIR);
            setBlock(world, x, y + 2, startZ + i, Material.AIR);
            setBlock(world, x + 1, y + 2, startZ + i, Material.AIR);
        }
    }

    private void setBlock(World world, int x, int y, int z, Material mat) {
        Block b = world.getBlockAt(x, y, z);
        if (b.getType() != mat) {
            b.setType(mat, false);
        }
    }

    private void setStair(World world, int x, int y, int z, BlockFace facing) {
        Block b = world.getBlockAt(x, y, z);
        b.setType(currentTheme.stairs, false);
        BlockData data = b.getBlockData();
        if (data instanceof Directional dir) {
            dir.setFacing(facing);
            b.setBlockData(dir, false);
        }
    }

    private void setLadder(World world, int x, int y, int z, BlockFace facing) {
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
