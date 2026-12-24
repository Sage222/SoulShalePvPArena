package com.sage222.arenapvp;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Color;
import org.bukkit.EntityEffect;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Pillager;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Built-in AI soldier bots spawned ONLY on demand via /arena bots <count>.
 * Bots share the exact same movement speed (+20%), 3x normal jump height,
 * single-use SpeedPack (2x speed / 5s), single-use SuperJump (8 blocks / 5s),
 * zero fall damage, and out-of-combat health regen as real players.
 */
public class BotManager {

    private static final String[] BOT_NAMES = {
            "Viper", "Ghost", "Nova", "Hawk", "Rex",
            "Echo", "Blaze", "Frost", "Apex", "Volt"
    };

    private static final Color[] ARMOR_COLORS = {
            Color.fromRGB(220, 55, 55),
            Color.fromRGB(55, 165, 225),
            Color.fromRGB(65, 200, 95),
            Color.fromRGB(235, 175, 45),
            Color.fromRGB(175, 75, 230),
            Color.fromRGB(240, 115, 40),
            Color.fromRGB(45, 205, 195),
            Color.fromRGB(230, 85, 165),
            Color.fromRGB(145, 210, 55),
            Color.fromRGB(215, 215, 225)
    };

    // Movement speed matched to real players (+20% fast run & 2x SpeedPack)
    private static final double BOT_BASE_SPEED = 0.42;
    private static final double BOT_SPEEDPACK_SPEED = 0.84;
    // Jump velocities matching 3x normal jump (~3.9 blocks) & SuperJump (~8.5 blocks)
    private static final double BOT_NORMAL_JUMP_VY = 0.86;
    private static final double BOT_SUPER_JUMP_VY = 1.28;

    public static class ArenaBot {
        public final int id;
        public final String name;
        public final Color armorColor;

        public LivingEntity entity;
        public int kills = 0;
        public int deaths = 0;
        public double health = 20.0;

        public WeaponType currentWeapon = WeaponType.ASSAULT_RIFLE;
        public final Map<WeaponType, Integer> magAmmo = new EnumMap<>(WeaponType.class);
        public final Map<WeaponType, Integer> reserveAmmo = new EnumMap<>(WeaponType.class);
        public int grenadesRemaining = 4;

        public boolean speedPackUsed = false;
        public boolean superJumpUsed = false;
        public long speedPackUntilMs = 0L;
        public long superJumpUntilMs = 0L;

        public long nextFireAllowedMs = 0L;
        public long reloadFinishMs = 0L;
        public UUID currentTargetUuid = null;
        public long targetReactReadyMs = 0L;
        public long lastDamagedMs = 0L;
        public long lastRegenTickMs = 0L;
        public long spawnProtectedUntilMs = 0L;
        public long respawnAtMs = 0L;

        public Location patrolTarget = null;
        public long nextPatrolPickMs = 0L;
        public int strafeDir = 1;
        public long nextStrafeFlipMs = 0L;
        public long lastJumpMs = 0L;
        public Location lastPos = null;
        public int stuckTicks = 0;

        public UUID lastAttackerPlayer = null;
        public ArenaBot lastAttackerBot = null;
        public String lastAttackWeapon = null;
        public long lastAttackMs = 0L;

        public ArenaBot(int id, String name, Color armorColor) {
            this.id = id;
            this.name = name;
            this.armorColor = armorColor;
            resetLifeState();
        }

        public void resetMatchStats() {
            kills = 0;
            deaths = 0;
            resetLifeState();
        }

        public void resetLifeState() {
            health = 20.0;
            currentWeapon = WeaponType.ASSAULT_RIFLE;
            for (WeaponType w : WeaponType.values()) {
                magAmmo.put(w, w.magSize);
                reserveAmmo.put(w, w.startReserve);
            }
            grenadesRemaining = 4;
            speedPackUsed = false;
            superJumpUsed = false;
            speedPackUntilMs = 0L;
            superJumpUntilMs = 0L;
            nextFireAllowedMs = 0L;
            reloadFinishMs = 0L;
            currentTargetUuid = null;
            targetReactReadyMs = 0L;
            lastDamagedMs = 0L;
            lastRegenTickMs = 0L;
            respawnAtMs = 0L;
            patrolTarget = null;
            nextPatrolPickMs = 0L;
            stuckTicks = 0;
            lastAttackerPlayer = null;
            lastAttackerBot = null;
            lastAttackWeapon = null;
            lastAttackMs = 0L;
        }

        public boolean isAlive() {
            return respawnAtMs == 0L && entity != null && !entity.isDead();
        }
    }

    private final ArenaPvPPlugin plugin;
    private final Random rng = new Random();
    private final List<ArenaBot> bots = new ArrayList<>();
    private GameManager game;
    private WeaponListener weapons;
    private int desiredBotCount = 0;

    public BotManager(ArenaPvPPlugin plugin) {
        this.plugin = plugin;
    }

    public void bind(GameManager game, WeaponListener weapons) {
        this.game = game;
        this.weapons = weapons;
    }

    public int getDesiredBotCount() {
        return desiredBotCount;
    }

    public List<ArenaBot> getBots() {
        return bots;
    }

    public boolean isBot(Entity e) {
        return getBotByEntity(e) != null;
    }

    public ArenaBot getBotByEntity(Entity e) {
        if (e == null) return null;
        UUID id = e.getUniqueId();
        for (ArenaBot b : bots) {
            if (b.entity != null && b.entity.getUniqueId().equals(id)) {
                return b;
            }
        }
        return null;
    }

    public void setBotCount(int count) {
        int clamped = Math.max(0, Math.min(10, count));
        desiredBotCount = clamped;

        despawnAll();
        if (clamped == 0) {
            if (game != null) {
                game.onBotCountChanged();
            }
            return;
        }

        for (int i = 0; i < clamped; i++) {
            ArenaBot bot = new ArenaBot(i, "[BOT] " + BOT_NAMES[i % BOT_NAMES.length], ARMOR_COLORS[i % ARMOR_COLORS.length]);
            bots.add(bot);
            spawnBotEntity(bot);
        }

        if (game != null) {
            game.onBotCountChanged();
        }
    }

    public void resetBotsForNewMatch() {
        despawnAll();
        if (desiredBotCount <= 0) return;

        for (int i = 0; i < desiredBotCount; i++) {
            ArenaBot bot = new ArenaBot(i, "[BOT] " + BOT_NAMES[i % BOT_NAMES.length], ARMOR_COLORS[i % ARMOR_COLORS.length]);
            bots.add(bot);
            spawnBotEntity(bot);
        }
    }

    public void despawnAll() {
        for (ArenaBot bot : bots) {
            safeRemove(bot.entity);
            bot.entity = null;
        }
        bots.clear();
        purgeAllWorldBots();
    }

    /**
     * Sweeps all loaded worlds and removes any Pillager or [BOT]-named LivingEntity
     * that is not currently tracked by an active ArenaBot.
     */
    public void purgeAllWorldBots() {
        for (World w : Bukkit.getWorlds()) {
            for (Entity e : new ArrayList<>(w.getEntities())) {
                if (isOrphanBotEntity(e)) {
                    safeRemove(e);
                }
            }
        }
    }

    public boolean isOrphanBotEntity(Entity e) {
        if (e == null || e instanceof Player) return false;
        if (getBotByEntity(e) != null) return false;
        if (e instanceof Pillager) return true;
        if (e instanceof LivingEntity le) {
            String cname = le.getCustomName();
            if (cname != null && cname.contains("[BOT]")) {
                return true;
            }
        }
        return false;
    }

    private void safeRemove(Entity e) {
        if (e == null) return;
        try {
            e.remove();
        } catch (Throwable ignored) {
        }
    }

    private void spawnBotEntity(ArenaBot bot) {
        if (game == null) return;
        World world = game.getArenaWorld();
        if (world == null) return;

        safeRemove(bot.entity);

        bot.resetLifeState();
        bot.spawnProtectedUntilMs = System.currentTimeMillis() + GameManager.SPAWN_PROTECT_MS;

        Location spawn = pickSafeSpawnForBot(bot);
        try {
            Pillager mob = world.spawn(spawn, Pillager.class, p -> {
                p.setCustomName(ChatColor.GOLD + bot.name);
                p.setCustomNameVisible(true);
                p.setRemoveWhenFarAway(false);
                p.setCanPickupItems(false);
                p.setSilent(true);
                try {
                    p.setPersistent(false);
                } catch (Throwable ignored) {
                }
                try {
                    p.setAware(false);
                } catch (Throwable ignored) {
                }
            });

            equipBot(mob, bot);
            bot.entity = mob;
            bot.lastPos = spawn.clone();
        } catch (Throwable t) {
            plugin.getLogger().warning("Failed to spawn bot " + bot.name + ": " + t.getMessage());
        }
    }

    private void equipBot(LivingEntity mob, ArenaBot bot) {
        EntityEquipment eq = mob.getEquipment();
        if (eq == null) return;

        eq.setHelmet(dyedArmor(Material.LEATHER_HELMET, bot.armorColor));
        eq.setChestplate(dyedArmor(Material.LEATHER_CHESTPLATE, bot.armorColor));
        eq.setLeggings(dyedArmor(Material.LEATHER_LEGGINGS, bot.armorColor));
        eq.setBoots(dyedArmor(Material.LEATHER_BOOTS, bot.armorColor));
        eq.setItemInMainHand(bot.currentWeapon.createItem(plugin));

        eq.setHelmetDropChance(0f);
        eq.setChestplateDropChance(0f);
        eq.setLeggingsDropChance(0f);
        eq.setBootsDropChance(0f);
        eq.setItemInMainHandDropChance(0f);
    }

    private ItemStack dyedArmor(Material mat, Color color) {
        ItemStack stack = new ItemStack(mat, 1);
        if (stack.getItemMeta() instanceof LeatherArmorMeta meta) {
            meta.setColor(color);
            meta.setUnbreakable(true);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private Location pickSafeSpawnForBot(ArenaBot bot) {
        List<Location> spawns = game.getGenerator().getSpawnPoints();
        if (spawns.isEmpty()) {
            return new Location(game.getArenaWorld(), ArenaGenerator.ORIGIN_X + 64.5, ArenaGenerator.ORIGIN_Y + 2.0, ArenaGenerator.ORIGIN_Z + 64.5);
        }

        Location best = spawns.get(rng.nextInt(spawns.size()));
        double bestMinDist = -1.0;

        for (int tries = 0; tries < Math.min(12, spawns.size()); tries++) {
            Location candidate = spawns.get(rng.nextInt(spawns.size()));
            double minDist = Double.MAX_VALUE;
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.isDead() || !p.getWorld().equals(candidate.getWorld())) continue;
                double d = p.getLocation().distanceSquared(candidate);
                if (d < minDist) minDist = d;
            }
            for (ArenaBot other : bots) {
                if (other == bot || !other.isAlive()) continue;
                double d = other.entity.getLocation().distanceSquared(candidate);
                if (d < minDist) minDist = d;
            }
            if (minDist > bestMinDist) {
                bestMinDist = minDist;
                best = candidate;
            }
        }
        return best.clone();
    }

    public void damageBot(ArenaBot bot, double dmg, Player attackerPlayer, ArenaBot attackerBot,
                          String weaponName, Location hitLoc, boolean headshot) {
        if (bot == null || !bot.isAlive()) return;
        if (game.getPhase() == GameManager.MatchPhase.ENDED) return;

        long now = System.currentTimeMillis();
        if (now < bot.spawnProtectedUntilMs) {
            if (attackerPlayer != null) {
                FxUtil.playSound(attackerPlayer, "block.dispenser.fail", 0.5f, 0.7f);
            }
            return;
        }

        bot.lastAttackerPlayer = (attackerPlayer != null) ? attackerPlayer.getUniqueId() : null;
        bot.lastAttackerBot = attackerBot;
        bot.lastAttackWeapon = weaponName;
        bot.lastAttackMs = now;
        bot.lastDamagedMs = now;

        bot.health = Math.max(0.0, bot.health - dmg);

        try {
            bot.entity.playEffect(EntityEffect.HURT);
        } catch (Throwable ignored) {
        }

        if (hitLoc != null && bot.entity.getWorld() != null) {
            FxUtil.spawnDust(bot.entity.getWorld(), hitLoc, 220, 25, 25, 1.0f, headshot ? 12 : 6, 0.18);
        }

        if (attackerPlayer != null) {
            if (headshot) {
                attackerPlayer.sendTitle("", ChatColor.RED + "" + ChatColor.BOLD + "×", 0, 5, 2);
                attackerPlayer.sendMessage(ChatColor.RED + "" + ChatColor.BOLD + "HEADSHOT! "
                        + ChatColor.GRAY + bot.name + " (-" + String.format("%.1f", dmg) + " HP)");
            } else {
                attackerPlayer.sendTitle("", ChatColor.WHITE + "×", 0, 4, 2);
            }
            FxUtil.playSound(attackerPlayer, "entity.arrow.hit_player", 0.95f, headshot ? 1.9f : 1.1f);
        }

        if (bot.health <= 0.0) {
            killBot(bot);
        } else {
            try {
                bot.entity.setHealth(Math.max(1.0, Math.min(bot.entity.getMaxHealth(), bot.health)));
            } catch (Throwable ignored) {
            }
        }
    }

    private void killBot(ArenaBot bot) {
        Location deathLoc = (bot.entity != null) ? bot.entity.getLocation().add(0, 1.0, 0) : null;
        if (deathLoc != null && deathLoc.getWorld() != null) {
            FxUtil.spawnParticle(deathLoc.getWorld(), "CLOUD", deathLoc, 12, 0.35, 0.5, 0.35, 0.04);
            FxUtil.playSound(deathLoc.getWorld(), deathLoc, "entity.pillager.death", 0.9f, 1.0f);
        }

        safeRemove(bot.entity);
        bot.entity = null;
        bot.respawnAtMs = System.currentTimeMillis() + 2500L;

        game.recordBotKill(bot);
    }

    /**
     * Runs every 2 ticks (10x/sec): handles respawns, health regen, SpeedPack/SuperJump,
     * movement, 3x jumping, target acquisition, and combat.
     */
    public void tickBots() {
        if (bots.isEmpty() || game == null || weapons == null) return;
        long now = System.currentTimeMillis();

        for (ArenaBot bot : bots) {
            if (game.getPhase() == GameManager.MatchPhase.ENDED) {
                if (bot.isAlive()) {
                    bot.entity.setVelocity(new Vector(0, bot.entity.getVelocity().getY(), 0));
                }
                continue;
            }

            // Respawn timer
            if (bot.respawnAtMs > 0L) {
                if (now >= bot.respawnAtMs) {
                    spawnBotEntity(bot);
                }
                continue;
            }

            if (!bot.isAlive()) {
                safeRemove(bot.entity);
                bot.entity = null;
                bot.respawnAtMs = now + 2500L;
                continue;
            }

            LivingEntity mob = bot.entity;
            World world = mob.getWorld();
            Location loc = mob.getLocation();

            // 1. Out-of-combat health regeneration (5s wait, +1 HP every 0.75s)
            if (bot.health < 20.0
                    && (now - bot.lastDamagedMs) >= GameManager.REGEN_DELAY_MS
                    && (now - bot.lastRegenTickMs) >= GameManager.REGEN_STEP_MS) {
                bot.health = Math.min(20.0, bot.health + 1.0);
                bot.lastRegenTickMs = now;
                try {
                    mob.setHealth(Math.min(mob.getMaxHealth(), bot.health));
                } catch (Throwable ignored) {
                }
            }

            // 2. Reload completion
            if (bot.reloadFinishMs > 0L && now >= bot.reloadFinishMs) {
                WeaponType w = bot.currentWeapon;
                int mag = bot.magAmmo.getOrDefault(w, 0);
                int res = bot.reserveAmmo.getOrDefault(w, 0);
                int load = Math.min(w.magSize - mag, res);
                bot.magAmmo.put(w, mag + load);
                bot.reserveAmmo.put(w, res - load);
                bot.reloadFinishMs = 0L;
            }

            // 3. SpeedPack & SuperJump active particles
            boolean speedActive = bot.speedPackUntilMs > now;
            boolean superJumpActive = bot.superJumpUntilMs > now;
            if (speedActive) {
                FxUtil.spawnParticle(world, "CLOUD", loc.clone().add(0, 0.2, 0), 2, 0.2, 0.1, 0.2, 0.01);
            }
            if (superJumpActive) {
                FxUtil.spawnParticle(world, "HAPPY_VILLAGER", loc.clone().add(0, 0.1, 0), 1, 0.25, 0.05, 0.25, 0);
            }

            // 4. Acquire nearest visible enemy (real player or another bot)
            LivingEntity target = findNearestVisibleTarget(bot, mob.getEyeLocation());

            // 5. Smart SpeedPack & SuperJump activation (single-use per life, same as players)
            if (target != null) {
                double dist = loc.distance(target.getLocation());
                double dy = target.getLocation().getY() - loc.getY();

                if (!bot.speedPackUsed && (bot.health < 9.0 || (dist > 16.0 && dist < 42.0 && rng.nextInt(45) == 0))) {
                    bot.speedPackUsed = true;
                    bot.speedPackUntilMs = now + GameManager.BUFF_DURATION_MS;
                    speedActive = true;
                    FxUtil.playSound(world, loc, "entity.firework_rocket.launch", 0.8f, 1.5f);
                }

                if (!bot.superJumpUsed && dy >= 4.5 && dist < 35.0 && rng.nextInt(25) == 0) {
                    bot.superJumpUsed = true;
                    bot.superJumpUntilMs = now + GameManager.BUFF_DURATION_MS;
                    superJumpActive = true;
                    FxUtil.playSound(world, loc, "entity.ender_dragon.flap", 0.9f, 1.4f);
                }
            }

            // 6. Choose movement goal & facing direction
            Vector desiredDir;
            if (target != null) {
                // Human-like reaction delay (650-1100ms) when first spotting a target
                if (bot.currentTargetUuid == null || !bot.currentTargetUuid.equals(target.getUniqueId())) {
                    bot.currentTargetUuid = target.getUniqueId();
                    bot.targetReactReadyMs = now + 650L + rng.nextInt(450);
                }

                Location tLoc = target.getLocation();
                Vector toTarget = tLoc.toVector().subtract(loc.toVector());
                double dist = toTarget.length();
                faceLocation(mob, target.getEyeLocation());

                // Pick best weapon for current distance
                selectWeaponForDistance(bot, dist);

                if (now >= bot.nextStrafeFlipMs) {
                    bot.strafeDir = rng.nextBoolean() ? 1 : -1;
                    bot.nextStrafeFlipMs = now + 1200L + rng.nextInt(1600);
                }

                Vector flatToTarget = toTarget.clone().setY(0);
                if (flatToTarget.lengthSquared() > 0.001) flatToTarget.normalize();
                Vector strafe = new Vector(-flatToTarget.getZ(), 0, flatToTarget.getX()).multiply(bot.strafeDir);

                if (bot.currentWeapon == WeaponType.KNIFE || dist > 20.0) {
                    desiredDir = flatToTarget.clone().multiply(0.85).add(strafe.multiply(0.45));
                } else if (dist < 7.0) {
                    desiredDir = flatToTarget.clone().multiply(-0.4).add(strafe.multiply(0.9));
                } else {
                    desiredDir = flatToTarget.clone().multiply(0.25).add(strafe.multiply(0.95));
                }

                // 7. Combat firing (slower fire cadence + reaction delay + rarer grenades)
                if (now >= bot.targetReactReadyMs && now >= bot.nextFireAllowedMs && bot.reloadFinishMs == 0L) {
                    if (bot.currentWeapon == WeaponType.KNIFE && dist <= 3.3) {
                        bot.nextFireAllowedMs = now + 900L;
                        performBotKnifeAttack(bot, target);
                    } else if (bot.grenadesRemaining > 0 && dist >= 11.0 && dist <= 24.0 && rng.nextInt(100) < 3) {
                        bot.nextFireAllowedMs = now + 2400L;
                        bot.grenadesRemaining--;
                        weapons.throwBotGrenade(bot, target);
                    } else if (bot.currentWeapon.isGun && dist <= bot.currentWeapon.range) {
                        bot.nextFireAllowedMs = now + bot.currentWeapon.fireCooldownMs + 700L + rng.nextInt(650);
                        weapons.fireBotWeapon(bot, target, bot.currentWeapon);
                    }
                }
            } else {
                bot.currentTargetUuid = null;
                // Patrol between arena landmarks/spawns
                if (bot.patrolTarget == null || now >= bot.nextPatrolPickMs
                        || loc.distanceSquared(bot.patrolTarget) < 16.0) {
                    List<Location> spawns = game.getGenerator().getSpawnPoints();
                    if (!spawns.isEmpty()) {
                        bot.patrolTarget = spawns.get(rng.nextInt(spawns.size())).clone();
                    }
                    bot.nextPatrolPickMs = now + 6000L + rng.nextInt(5000);
                }
                if (bot.patrolTarget != null) {
                    Vector toGoal = bot.patrolTarget.toVector().subtract(loc.toVector()).setY(0);
                    desiredDir = (toGoal.lengthSquared() > 0.01) ? toGoal.normalize() : new Vector(1, 0, 0);
                    faceLocation(mob, bot.patrolTarget.clone().add(0, 1.5, 0));
                } else {
                    desiredDir = new Vector(0, 0, 0);
                }
            }

            // 8. Apply movement velocity + 3x normal jumping / SuperJumping over obstacles
            if (desiredDir.lengthSquared() > 0.001) {
                desiredDir.normalize();
            }

            double moveSpeed = speedActive ? BOT_SPEEDPACK_SPEED : BOT_BASE_SPEED;

            // Detect stuck or block ahead -> jump!
            boolean stuck = false;
            if (bot.lastPos != null && bot.lastPos.getWorld().equals(world)) {
                if (bot.lastPos.distanceSquared(loc) < 0.03) {
                    bot.stuckTicks++;
                    if (bot.stuckTicks >= 5) stuck = true;
                } else {
                    bot.stuckTicks = 0;
                }
            }
            bot.lastPos = loc.clone();

            Location aheadFoot = loc.clone().add(desiredDir.clone().multiply(0.95));
            Block footBlock = aheadFoot.getBlock();
            Block waistBlock = aheadFoot.clone().add(0, 1, 0).getBlock();
            boolean obstacleAhead = isSolidObstacle(footBlock) || isSolidObstacle(waistBlock);
            boolean inWater = loc.getBlock().getType() == Material.WATER;

            Vector curVel = mob.getVelocity();
            double vy = curVel.getY();

            if ((mob.isOnGround() || inWater) && (obstacleAhead || stuck || (superJumpActive && now - bot.lastJumpMs > 1100L))) {
                if (now - bot.lastJumpMs > 450L) {
                    vy = superJumpActive ? BOT_SUPER_JUMP_VY : BOT_NORMAL_JUMP_VY;
                    bot.lastJumpMs = now;
                    if (stuck) {
                        // Also pick a fresh patrol waypoint if wedged
                        bot.patrolTarget = null;
                        bot.stuckTicks = 0;
                    }
                }
            }

            // Keep inside 128x128 arena bounds
            double vx = desiredDir.getX() * moveSpeed;
            double vz = desiredDir.getZ() * moveSpeed;
            if (loc.getX() < ArenaGenerator.ORIGIN_X + 2 && vx < 0) vx = Math.abs(vx);
            if (loc.getX() > ArenaGenerator.ORIGIN_X + ArenaGenerator.ARENA_SIZE - 2 && vx > 0) vx = -Math.abs(vx);
            if (loc.getZ() < ArenaGenerator.ORIGIN_Z + 2 && vz < 0) vz = Math.abs(vz);
            if (loc.getZ() > ArenaGenerator.ORIGIN_Z + ArenaGenerator.ARENA_SIZE - 2 && vz > 0) vz = -Math.abs(vz);

            mob.setVelocity(new Vector(vx, vy, vz));
        }
    }

    private void selectWeaponForDistance(ArenaBot bot, double dist) {
        WeaponType desired = WeaponType.KNIFE;
        if (dist <= 3.3) {
            desired = WeaponType.KNIFE;
        } else if (dist > 36.0 && hasAmmo(bot, WeaponType.SNIPER)) {
            desired = WeaponType.SNIPER;
        } else if (hasAmmo(bot, WeaponType.ASSAULT_RIFLE)) {
            desired = WeaponType.ASSAULT_RIFLE;
        } else if (hasAmmo(bot, WeaponType.HANDGUN)) {
            desired = WeaponType.HANDGUN;
        } else if (hasAmmo(bot, WeaponType.SNIPER)) {
            desired = WeaponType.SNIPER;
        }

        if (desired != bot.currentWeapon) {
            bot.currentWeapon = desired;
            bot.reloadFinishMs = 0L;
            if (bot.entity != null && bot.entity.getEquipment() != null) {
                bot.entity.getEquipment().setItemInMainHand(desired.createItem(plugin));
            }
        }
    }

    private boolean hasAmmo(ArenaBot bot, WeaponType w) {
        return bot.magAmmo.getOrDefault(w, 0) + bot.reserveAmmo.getOrDefault(w, 0) > 0;
    }

    private void performBotKnifeAttack(ArenaBot bot, LivingEntity target) {
        FxUtil.playSound(bot.entity.getWorld(), bot.entity.getLocation(), "entity.player.attack.sweep", 0.9f, 1.4f);
        double botKnifeDmg = 3.5;
        if (target instanceof Player victim) {
            weapons.applyBotDamageToPlayer(bot, victim, botKnifeDmg, "Knife", victim.getLocation().add(0, 1.0, 0), false);
        } else {
            ArenaBot other = getBotByEntity(target);
            if (other != null) {
                damageBot(other, botKnifeDmg, null, bot, "Knife", target.getLocation().add(0, 1.0, 0), false);
            }
        }
    }

    private LivingEntity findNearestVisibleTarget(ArenaBot self, Location eye) {
        LivingEntity best = null;
        double bestDistSq = 55.0 * 55.0;

        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.isDead() || !p.getWorld().equals(eye.getWorld())) continue;
            double dSq = eye.distanceSquared(p.getEyeLocation());
            if (dSq < bestDistSq && game.rayIsClear(eye, p.getEyeLocation())) {
                bestDistSq = dSq;
                best = p;
            }
        }

        for (ArenaBot other : bots) {
            if (other == self || !other.isAlive()) continue;
            if (!other.entity.getWorld().equals(eye.getWorld())) continue;
            double dSq = eye.distanceSquared(other.entity.getEyeLocation());
            if (dSq < bestDistSq && game.rayIsClear(eye, other.entity.getEyeLocation())) {
                bestDistSq = dSq;
                best = other.entity;
            }
        }

        return best;
    }

    private void faceLocation(LivingEntity mob, Location target) {
        Vector dir = target.toVector().subtract(mob.getEyeLocation().toVector());
        if (dir.lengthSquared() < 0.0001) return;
        Location loc = mob.getLocation();
        loc.setDirection(dir);
        try {
            mob.setRotation(loc.getYaw(), loc.getPitch());
        } catch (Throwable ignored) {
        }
    }

    private boolean isSolidObstacle(Block b) {
        if (b == null) return false;
        Material m = b.getType();
        return m != Material.AIR && m != Material.WATER && m.isSolid();
    }
}
