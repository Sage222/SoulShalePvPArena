package com.sage222.arenapvp;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.GameRule;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.ScoreboardManager;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class GameManager {

    public static final int KILL_TARGET = 20;
    public static final float BASE_RUN_SPEED = 0.26f;     // Always running (~sprint speed)
    public static final float SPEED_PACK_SPEED = 0.52f;   // 2x speed for 5 seconds
    public static final int BASE_JUMP_AMP = 3;            // Jump Boost IV (~3.9 blocks = ~3x normal jump height)
    public static final int SUPER_JUMP_AMP = 7;           // Jump Boost VIII (~8.5 blocks)
    public static final long BUFF_DURATION_MS = 5000L;
    public static final long REGEN_DELAY_MS = 5000L;      // 5s out of combat
    public static final long REGEN_STEP_MS = 750L;        // +1 HP every 0.75s -> 15s for 20 HP
    public static final long SPAWN_PROTECT_MS = 2500L;

    public enum MatchPhase {
        PRACTICE,
        LIVE,
        ENDED
    }

    private final ArenaPvPPlugin plugin;
    private final ArenaGenerator generator;
    private final Map<UUID, PlayerState> states = new HashMap<>();
    private MatchPhase phase = MatchPhase.PRACTICE;
    private int endCountdownSeconds = 0;

    public GameManager(ArenaPvPPlugin plugin, ArenaGenerator generator) {
        this.plugin = plugin;
        this.generator = generator;
    }

    public MatchPhase getPhase() {
        return phase;
    }

    public ArenaGenerator getGenerator() {
        return generator;
    }

    public World getArenaWorld() {
        List<World> worlds = Bukkit.getWorlds();
        return worlds.isEmpty() ? null : worlds.get(0);
    }

    public void initializeWorld() {
        World world = getArenaWorld();
        if (world == null) return;

        world.setTime(6000L);
        world.setStorm(false);
        world.setThundering(false);
        world.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false);
        world.setGameRule(GameRule.DO_WEATHER_CYCLE, false);
        world.setGameRule(GameRule.DO_MOB_SPAWNING, false);
        world.setGameRule(GameRule.KEEP_INVENTORY, true);
        world.setGameRule(GameRule.DO_IMMEDIATE_RESPAWN, true);
        world.setGameRule(GameRule.NATURAL_REGENERATION, false);

        generator.generateNewArena(world);
        plugin.getLogger().info("Generated initial 128x128 arena (" + generator.getCurrentTheme().displayName + ")");
    }

    public PlayerState getState(Player player) {
        return states.computeIfAbsent(player.getUniqueId(), PlayerState::new);
    }

    public void handleJoin(Player player) {
        PlayerState state = getState(player);
        state.resetLifeState();
        preparePlayerForArena(player, true);

        int online = Bukkit.getOnlinePlayers().size();
        if (phase == MatchPhase.PRACTICE && online >= 2) {
            startLiveMatch(false);
        } else if (phase == MatchPhase.PRACTICE) {
            player.sendMessage(ChatColor.GOLD + "[ArenaPvP] " + ChatColor.WHITE
                    + "Practice mode active! Left-click to shoot, Right-click to toggle ADS zoom, F/Q to reload.");
            player.sendMessage(ChatColor.GRAY + "Match starts automatically when 2+ players are online. First to "
                    + KILL_TARGET + " kills wins!");
        }
        updateScoreboards();
    }

    public void handleQuit(Player player) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (phase == MatchPhase.LIVE && Bukkit.getOnlinePlayers().size() < 2) {
                phase = MatchPhase.PRACTICE;
                Bukkit.broadcastMessage(ChatColor.YELLOW + "[ArenaPvP] Returning to Practice Mode (waiting for 2+ players).");
            }
            updateScoreboards();
        }, 2L);
    }

    public void startLiveMatch(boolean regenerateMap) {
        World world = getArenaWorld();
        if (world == null) return;

        if (regenerateMap) {
            ArenaTheme theme = generator.generateNewArena(world);
            Bukkit.broadcastMessage(ChatColor.AQUA + "[ArenaPvP] New Arena (128x128): " + ChatColor.BOLD + theme.displayName);
        }

        phase = (Bukkit.getOnlinePlayers().size() >= 2) ? MatchPhase.LIVE : MatchPhase.PRACTICE;

        for (Player p : Bukkit.getOnlinePlayers()) {
            PlayerState s = getState(p);
            s.resetMatchStats();
            preparePlayerForArena(p, true);
            if (phase == MatchPhase.LIVE) {
                p.sendTitle(
                        ChatColor.GREEN + "" + ChatColor.BOLD + "MATCH STARTED",
                        ChatColor.WHITE + "First to " + KILL_TARGET + " kills wins! (" + generator.getCurrentTheme().displayName + ")",
                        10, 50, 15
                );
                FxUtil.playSound(p, "entity.player.levelup", 1.0f, 1.0f);
            }
        }
        updateScoreboards();
    }

    public void preparePlayerForArena(Player player, boolean teleport) {
        PlayerState state = getState(player);
        state.resetLifeState();
        state.spawnProtectedUntilMs = System.currentTimeMillis() + SPAWN_PROTECT_MS;

        player.setGameMode(GameMode.ADVENTURE);
        player.setAllowFlight(false);
        player.setFlying(false);
        player.setHealth(20.0);
        player.setFoodLevel(20);
        player.setSaturation(20.0f);
        player.setFireTicks(0);
        player.setFallDistance(0f);

        for (PotionEffect effect : player.getActivePotionEffects()) {
            player.removePotionEffect(effect.getType());
        }

        restoreNormalMovement(player, state);
        applyBaseJumpBoost(player);
        giveLoadout(player);

        if (teleport) {
            player.teleport(pickSafestSpawn(player));
        }
    }

    public void applyBaseJumpBoost(Player player) {
        player.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, 400, BASE_JUMP_AMP, false, false, false));
    }

    public void exitAds(Player player, PlayerState state) {
        if (!state.adsActive) return;
        state.adsActive = false;
        state.adsWeapon = null;
        restoreNormalMovement(player, state);
        // Remove Spyglass offhand scope indicator if present
        ItemStack off = player.getInventory().getItemInOffHand();
        if (off != null && off.getType() == Material.SPYGLASS) {
            player.getInventory().setItemInOffHand(new ItemStack(Material.AIR));
        }
        FxUtil.playSound(player, "item.spyglass.stop_using", 0.6f, 1.2f);
    }

    public void restoreNormalMovement(Player player, PlayerState state) {
        player.removePotionEffect(PotionEffectType.SLOWNESS);
        boolean speedActive = state.speedPackUntilMs > System.currentTimeMillis();
        float targetWalk = speedActive ? SPEED_PACK_SPEED : BASE_RUN_SPEED;
        player.setWalkSpeed(targetWalk);
        FxUtil.setMoveSpeedAttribute(player, targetWalk * 0.5);
    }

    public void applyAdsZoom(Player player, WeaponType weapon) {
        if (weapon == WeaponType.HANDGUN) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 20, 3, false, false, false));
        } else if (weapon == WeaponType.ASSAULT_RIFLE) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 20, 5, false, false, false));
        } else if (weapon == WeaponType.DMR) {
            ensureOffhandScope(player, "6x Scope");
            try {
                player.removePotionEffect(PotionEffectType.SLOWNESS);
                player.setWalkSpeed(-0.15f);
                if (!FxUtil.setMoveSpeedAttribute(player, 0.05)) {
                    player.setWalkSpeed(BASE_RUN_SPEED);
                    player.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 20, 5, false, false, false));
                }
            } catch (Throwable t) {
                player.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 20, 5, false, false, false));
            }
        } else if (weapon == WeaponType.SNIPER) {
            ensureOffhandScope(player, "10x Sniper Scope");
            try {
                player.removePotionEffect(PotionEffectType.SLOWNESS);
                player.setWalkSpeed(-0.15f);
                if (!FxUtil.setMoveSpeedAttribute(player, 0.06)) {
                    player.setWalkSpeed(BASE_RUN_SPEED);
                    player.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 20, 6, false, false, false));
                }
            } catch (Throwable t) {
                player.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 20, 6, false, false, false));
            }
        }
    }

    private void ensureOffhandScope(Player player, String label) {
        ItemStack off = player.getInventory().getItemInOffHand();
        if (off != null && off.getType() == Material.SPYGLASS) return;
        ItemStack scope = new ItemStack(Material.SPYGLASS, 1);
        ItemMeta meta = scope.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(ChatColor.GOLD + "" + ChatColor.BOLD + label);
            scope.setItemMeta(meta);
        }
        player.getInventory().setItemInOffHand(scope);
    }

    public void giveLoadout(Player player) {
        PlayerState state = getState(player);
        player.getInventory().clear();
        player.getInventory().setItemInOffHand(new ItemStack(Material.AIR));
        for (WeaponType w : WeaponType.values()) {
            int mag = state.magAmmo.getOrDefault(w, w.magSize);
            player.getInventory().setItem(w.slot, w.createItem(plugin, mag));
        }
        player.getInventory().setItem(5, createSpeedPackItem());
        player.getInventory().setItem(6, createSuperJumpItem());
        player.getInventory().setHeldItemSlot(2); // Default to Assault Rifle
        player.updateInventory();
    }

    /**
     * Updates the gun's durability bar to match remaining magazine ammo and keeps
     * Crossbows visually charged in the two-handed rifle pose.
     */
    public void syncWeaponVisual(Player player, WeaponType weapon) {
        if (weapon == null || !weapon.isGun) return;
        PlayerState state = getState(player);
        int mag = state.magAmmo.getOrDefault(weapon, 0);
        ItemStack updated = weapon.createItem(plugin, mag);
        player.getInventory().setItem(weapon.slot, updated);
    }

    public ItemStack createSpeedPackItem() {
        ItemStack item = new ItemStack(Material.SUGAR, 1);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(ChatColor.AQUA + "" + ChatColor.BOLD + "SpeedPack (Single Use - 5s)");
            meta.setLore(List.of(ChatColor.GRAY + "Right-click to double movement speed for 5s. Single use per life."));
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            item.setItemMeta(meta);
        }
        return item;
    }

    public ItemStack createSuperJumpItem() {
        ItemStack item = new ItemStack(Material.RABBIT_FOOT, 1);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(ChatColor.LIGHT_PURPLE + "" + ChatColor.BOLD + "SuperJump (Single Use - 8 Blocks)");
            meta.setLore(List.of(ChatColor.GRAY + "Right-click to jump 8 blocks high for 5s. Single use per life."));
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            item.setItemMeta(meta);
        }
        return item;
    }

    public Location pickSafestSpawn(Player joining) {
        List<Location> spawns = generator.getSpawnPoints();
        if (spawns.isEmpty()) {
            return new Location(getArenaWorld(), ArenaGenerator.ORIGIN_X + 64.5, ArenaGenerator.ORIGIN_Y + 1.0, ArenaGenerator.ORIGIN_Z + 64.5);
        }

        Location best = spawns.get(0);
        double bestMinDist = -1.0;

        for (Location candidate : spawns) {
            double minEnemyDist = Double.MAX_VALUE;
            for (Player other : Bukkit.getOnlinePlayers()) {
                if (other.getUniqueId().equals(joining.getUniqueId())) continue;
                if (!other.getWorld().equals(candidate.getWorld())) continue;
                double d = other.getLocation().distanceSquared(candidate);
                if (d < minEnemyDist) {
                    minEnemyDist = d;
                }
            }
            if (minEnemyDist == Double.MAX_VALUE) {
                return spawns.get((int) (Math.random() * spawns.size())).clone();
            }
            if (minEnemyDist > bestMinDist) {
                bestMinDist = minEnemyDist;
                best = candidate;
            }
        }
        return best.clone();
    }

    public void recordKill(Player victim) {
        PlayerState victimState = getState(victim);
        long now = System.currentTimeMillis();

        Player killer = null;
        String weaponName = "Arena";
        if (victimState.lastAttacker != null && (now - victimState.lastAttackMs) <= 8000L) {
            killer = Bukkit.getPlayer(victimState.lastAttacker);
            if (victimState.lastAttackWeapon != null) {
                weaponName = victimState.lastAttackWeapon;
            }
        }

        if (phase == MatchPhase.LIVE) {
            victimState.deaths++;
            if (killer != null && !killer.getUniqueId().equals(victim.getUniqueId())) {
                PlayerState killerState = getState(killer);
                killerState.kills++;
                FxUtil.playSound(killer, "entity.experience_orb.pickup", 1.0f, 1.4f);

                Bukkit.broadcastMessage(ChatColor.GREEN + killer.getName()
                        + ChatColor.GRAY + " [" + ChatColor.YELLOW + weaponName + ChatColor.GRAY + "] "
                        + ChatColor.RED + victim.getName()
                        + ChatColor.DARK_GRAY + " (" + killerState.kills + "/" + KILL_TARGET + ")");

                updateScoreboards();

                if (killerState.kills >= KILL_TARGET) {
                    triggerMatchEnd(killer);
                }
                return;
            }
        }

        Bukkit.broadcastMessage(ChatColor.RED + victim.getName() + ChatColor.GRAY + " was eliminated.");
        updateScoreboards();
    }

    private void triggerMatchEnd(Player winner) {
        phase = MatchPhase.ENDED;
        endCountdownSeconds = 10;

        List<Player> ranked = new ArrayList<>(Bukkit.getOnlinePlayers());
        ranked.sort(Comparator.comparingInt((Player p) -> getState(p).kills).reversed()
                .thenComparingInt(p -> getState(p).deaths));

        Bukkit.broadcastMessage("");
        Bukkit.broadcastMessage(ChatColor.GOLD + "====================================");
        Bukkit.broadcastMessage(ChatColor.YELLOW + "" + ChatColor.BOLD + "  " + winner.getName() + " WINS THE MATCH!");
        Bukkit.broadcastMessage(ChatColor.GOLD + "------------------------------------");
        int rank = 1;
        for (Player p : ranked) {
            PlayerState s = getState(p);
            Bukkit.broadcastMessage(ChatColor.WHITE + "  #" + rank + " " + p.getName()
                    + ChatColor.GRAY + " — " + ChatColor.GREEN + s.kills + " kills"
                    + ChatColor.GRAY + " / " + ChatColor.RED + s.deaths + " deaths");
            rank++;
        }
        Bukkit.broadcastMessage(ChatColor.GOLD + "====================================");
        Bukkit.broadcastMessage(ChatColor.AQUA + "New random arena loading in 10 seconds...");
        Bukkit.broadcastMessage("");

        for (Player p : Bukkit.getOnlinePlayers()) {
            exitAds(p, getState(p));
            p.sendTitle(
                    ChatColor.GOLD + "" + ChatColor.BOLD + winner.getName() + " WINS!",
                    ChatColor.WHITE + "New random map in 10 seconds...",
                    10, 80, 20
            );
            FxUtil.playSound(p, "ui.toast.challenge_complete", 1.0f, 1.0f);
        }

        Bukkit.getScheduler().runTaskTimer(plugin, task -> {
            if (phase != MatchPhase.ENDED) {
                task.cancel();
                return;
            }
            endCountdownSeconds--;
            if (endCountdownSeconds <= 0) {
                task.cancel();
                startLiveMatch(true);
            } else if (endCountdownSeconds <= 3) {
                Bukkit.broadcastMessage(ChatColor.AQUA + "Next round in " + endCountdownSeconds + "...");
            }
        }, 20L, 20L);
    }

    public void tickPlayers() {
        long now = System.currentTimeMillis();

        for (Player p : Bukkit.getOnlinePlayers()) {
            PlayerState state = getState(p);

            if (p.getFoodLevel() < 20) {
                p.setFoodLevel(20);
            }

            // Reload finish check
            if (state.reloadingWeapon != null && now >= state.reloadFinishMs) {
                WeaponType w = state.reloadingWeapon;
                int mag = state.magAmmo.getOrDefault(w, 0);
                int reserve = state.reserveAmmo.getOrDefault(w, 0);
                int needed = w.magSize - mag;
                int load = Math.min(needed, reserve);
                state.magAmmo.put(w, mag + load);
                state.reserveAmmo.put(w, reserve - load);
                state.reloadingWeapon = null;
                syncWeaponVisual(p, w);
                FxUtil.playSound(p, "block.iron_trapdoor.close", 0.8f, 1.5f);
            }

            // Held weapon & ADS maintenance
            WeaponType held = WeaponType.fromItem(plugin, p.getInventory().getItemInMainHand());
            if (state.adsActive) {
                if (held == null || !held.isGun || held != state.adsWeapon || state.isReloading(now) || p.isDead()) {
                    exitAds(p, state);
                } else {
                    applyAdsZoom(p, held);
                }
            } else {
                if (state.speedPackUntilMs > 0L) {
                    if (now >= state.speedPackUntilMs) {
                        state.speedPackUntilMs = 0L;
                        restoreNormalMovement(p, state);
                    } else {
                        if (Math.abs(p.getWalkSpeed() - SPEED_PACK_SPEED) > 0.01f) {
                            p.setWalkSpeed(SPEED_PACK_SPEED);
                            FxUtil.setMoveSpeedAttribute(p, SPEED_PACK_SPEED * 0.5);
                        }
                        FxUtil.spawnParticle(p.getWorld(), "CLOUD", p.getLocation().add(0, 0.2, 0), 2, 0.2, 0.1, 0.2, 0.01);
                    }
                } else if (Math.abs(p.getWalkSpeed() - BASE_RUN_SPEED) > 0.01f) {
                    restoreNormalMovement(p, state);
                }
            }

            // Continuous 3x jump height (Jump Boost IV) or 8-block SuperJump (Jump Boost VIII)
            if (state.superJumpUntilMs > 0L) {
                if (now >= state.superJumpUntilMs) {
                    state.superJumpUntilMs = 0L;
                    p.removePotionEffect(PotionEffectType.JUMP_BOOST);
                    applyBaseJumpBoost(p);
                } else {
                    FxUtil.spawnParticle(p.getWorld(), "HAPPY_VILLAGER", p.getLocation().add(0, 0.1, 0), 1, 0.25, 0.05, 0.25, 0);
                }
            } else {
                PotionEffect jb = p.getPotionEffect(PotionEffectType.JUMP_BOOST);
                if (jb == null || jb.getAmplifier() != BASE_JUMP_AMP || jb.getDuration() < 100) {
                    applyBaseJumpBoost(p);
                }
            }

            // Out-of-combat health regeneration (5s wait, then +1 HP every 0.75s -> 15s for full 20 HP)
            if (!p.isDead() && p.getHealth() > 0 && p.getHealth() < 20.0) {
                if ((now - state.lastDamagedMs) >= REGEN_DELAY_MS
                        && (now - state.lastRegenTickMs) >= REGEN_STEP_MS) {
                    p.setHealth(Math.min(20.0, p.getHealth() + 1.0));
                    state.lastRegenTickMs = now;
                }
            }

            sendActionBarHud(p, state, held, now);
        }
    }

    private void sendActionBarHud(Player p, PlayerState state, WeaponType held, long now) {
        StringBuilder sb = new StringBuilder();
        if (held != null) {
            sb.append(held.color).append(ChatColor.BOLD).append(held.displayName).append(ChatColor.RESET);
            if (held.isGun) {
                if (state.isReloading(now) && state.reloadingWeapon == held) {
                    double rem = (state.reloadFinishMs - now) / 1000.0;
                    sb.append(ChatColor.YELLOW).append(String.format(" [RELOADING %.1fs]", Math.max(0.0, rem)));
                } else {
                    int mag = state.magAmmo.getOrDefault(held, 0);
                    int res = state.reserveAmmo.getOrDefault(held, 0);
                    ChatColor ammoColor = (mag == 0) ? ChatColor.RED : ChatColor.WHITE;
                    sb.append(" ").append(ammoColor).append(mag).append(ChatColor.GRAY).append(" / ").append(res);
                    if (state.adsActive && state.adsWeapon == held) {
                        sb.append(ChatColor.RED).append(ChatColor.BOLD).append(" [ADS ").append(held.adsLabel).append("]");
                    }
                }
            }
        } else {
            sb.append(ChatColor.GRAY).append("ArenaPvP");
        }

        if (state.speedPackUntilMs > now) {
            sb.append(ChatColor.AQUA).append(String.format("  | SPEED %.1fs", (state.speedPackUntilMs - now) / 1000.0));
        }
        if (state.superJumpUntilMs > now) {
            sb.append(ChatColor.LIGHT_PURPLE).append(String.format("  | JUMP %.1fs", (state.superJumpUntilMs - now) / 1000.0));
        }

        try {
            p.sendActionBar(Component.text(sb.toString()));
        } catch (Throwable ignored) {
        }
    }

    public void updateScoreboards() {
        ScoreboardManager mgr = Bukkit.getScoreboardManager();
        if (mgr == null) return;

        List<Player> ranked = new ArrayList<>(Bukkit.getOnlinePlayers());
        ranked.sort(Comparator.comparingInt((Player p) -> getState(p).kills).reversed()
                .thenComparingInt(p -> getState(p).deaths));

        for (Player viewer : Bukkit.getOnlinePlayers()) {
            Scoreboard board = mgr.getNewScoreboard();
            Objective obj = board.registerNewObjective("arenapvp", Criteria.DUMMY,
                    ChatColor.GOLD + "" + ChatColor.BOLD + "ARENA PVP");
            obj.setDisplaySlot(DisplaySlot.SIDEBAR);

            int line = 15;
            String modeText = switch (phase) {
                case PRACTICE -> ChatColor.YELLOW + "Mode: Practice";
                case LIVE -> ChatColor.GREEN + "Goal: " + KILL_TARGET + " Kills";
                case ENDED -> ChatColor.AQUA + "Next Map Soon...";
            };
            obj.getScore(modeText).setScore(line--);
            obj.getScore(ChatColor.GRAY + generator.getCurrentTheme().displayName).setScore(line--);
            obj.getScore(ChatColor.DARK_GRAY + "----------------").setScore(line--);

            int shown = 0;
            for (Player p : ranked) {
                if (shown >= 8) break;
                PlayerState s = getState(p);
                String name = p.getName();
                if (name.length() > 14) name = name.substring(0, 14);
                String prefix = p.getUniqueId().equals(viewer.getUniqueId()) ? ChatColor.YELLOW + "» " : ChatColor.WHITE + "  ";
                obj.getScore(prefix + name + ChatColor.GRAY + ": " + ChatColor.GREEN + s.kills).setScore(line--);
                shown++;
            }

            PlayerState vs = getState(viewer);
            obj.getScore(" ").setScore(line--);
            obj.getScore(ChatColor.WHITE + "You: " + ChatColor.GREEN + vs.kills + "K"
                    + ChatColor.GRAY + " / " + ChatColor.RED + vs.deaths + "D").setScore(line);

            viewer.setScoreboard(board);
        }
    }
}
