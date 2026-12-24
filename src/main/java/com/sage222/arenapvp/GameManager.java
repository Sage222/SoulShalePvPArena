package com.sage222.arenapvp;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.GameRule;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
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
import org.bukkit.scoreboard.Team;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class GameManager {

    public static final int KILL_TARGET = 20;
    public static final float BASE_RUN_SPEED = 0.312f;    // +20% faster base run speed
    public static final float SPEED_PACK_SPEED = 0.624f;  // 2x speed for 5 seconds
    public static final int BASE_JUMP_AMP = 3;            // Jump Boost IV (~3.9 blocks = ~3x normal jump height)
    public static final int SUPER_JUMP_AMP = 7;           // Jump Boost VIII (~8.5 blocks)
    public static final long BUFF_DURATION_MS = 5000L;
    public static final long REGEN_DELAY_MS = 5000L;      // 5s out of combat
    public static final long REGEN_STEP_MS = 750L;        // +1 HP every 0.75s -> 15s for 20 HP
    public static final long SPAWN_PROTECT_MS = 2500L;

    public static final int SLOT_PICKAXE = 0;
    public static final int SLOT_GRENADE = 6;
    public static final int SLOT_SPEEDPACK = 7;
    public static final int SLOT_SUPERJUMP = 8;

    private static final String TEAM_SHOW = "vis_show";
    private static final String TEAM_HIDE = "vis_hide";

    public enum MatchPhase {
        PRACTICE,
        LIVE,
        ENDED
    }

    private final ArenaPvPPlugin plugin;
    private final ArenaGenerator generator;
    private final ArcadeMusicEngine music;
    private final BotManager botManager;
    private final Map<UUID, PlayerState> states = new HashMap<>();
    private final Map<UUID, Scoreboard> playerBoards = new HashMap<>();
    private MatchPhase phase = MatchPhase.PRACTICE;
    private int endCountdownSeconds = 0;

    public GameManager(ArenaPvPPlugin plugin, ArenaGenerator generator, ArcadeMusicEngine music, BotManager botManager) {
        this.plugin = plugin;
        this.generator = generator;
        this.music = music;
        this.botManager = botManager;
    }

    public BotManager getBotManager() {
        return botManager;
    }

    public int getTotalCombatants() {
        return Bukkit.getOnlinePlayers().size() + botManager.getDesiredBotCount();
    }

    public void onBotCountChanged() {
        int total = getTotalCombatants();
        if (phase == MatchPhase.PRACTICE && total >= 2) {
            startLiveMatch(false);
        } else if (phase == MatchPhase.LIVE && total < 2) {
            phase = MatchPhase.PRACTICE;
            Bukkit.broadcastMessage(ChatColor.YELLOW + "[ArenaPvP] Returning to Practice Mode (waiting for 2+ combatants).");
        }
        updateScoreboards();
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

        botManager.purgeAllWorldBots();
        generator.generateNewArena(world);
        plugin.getLogger().info("Generated initial 128x128 scenic arena (" + generator.getCurrentMapName() + ")");
    }

    public PlayerState getState(Player player) {
        return states.computeIfAbsent(player.getUniqueId(), PlayerState::new);
    }

    public void handleJoin(Player player) {
        PlayerState state = getState(player);
        state.resetLifeState();
        preparePlayerForArena(player, true);
        getOrCreateBoard(player);

        int total = getTotalCombatants();
        if (phase == MatchPhase.PRACTICE && total >= 2) {
            startLiveMatch(false);
        } else if (phase == MatchPhase.PRACTICE) {
            player.sendMessage(ChatColor.GOLD + "[ArenaPvP] " + ChatColor.WHITE
                    + "Practice mode active! Left-click to shoot, Right-click for ADS/Grenades/Packs, Slot 1 to mine.");
            player.sendMessage(ChatColor.GRAY + "Match starts automatically when 2+ players are online. First to "
                    + KILL_TARGET + " kills wins! Use /music to toggle or skip tracks.");
        }
        updateScoreboards();
        updateNameTagVisibility();
    }

    public void handleQuit(Player player) {
        playerBoards.remove(player.getUniqueId());
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (phase == MatchPhase.LIVE && getTotalCombatants() < 2) {
                phase = MatchPhase.PRACTICE;
                Bukkit.broadcastMessage(ChatColor.YELLOW + "[ArenaPvP] Returning to Practice Mode (waiting for 2+ players).");
            }
            updateScoreboards();
            updateNameTagVisibility();
        }, 2L);
    }

    public void startLiveMatch(boolean regenerateMap) {
        World world = getArenaWorld();
        if (world == null) return;

        if (regenerateMap) {
            botManager.purgeAllWorldBots();
            generator.generateNewArena(world);
            String track = music.nextTrack();
            music.setPaused(false);
            Bukkit.broadcastMessage(ChatColor.AQUA + "[ArenaPvP] New Map: " + ChatColor.BOLD + generator.getCurrentMapName() + ChatColor.GRAY + " | Track: " + ChatColor.LIGHT_PURPLE + track);
        }

        phase = (getTotalCombatants() >= 2) ? MatchPhase.LIVE : MatchPhase.PRACTICE;
        botManager.resetBotsForNewMatch();

        for (Player p : Bukkit.getOnlinePlayers()) {
            PlayerState s = getState(p);
            s.resetMatchStats();
            preparePlayerForArena(p, true);
            if (phase == MatchPhase.LIVE) {
                p.sendTitle(
                        ChatColor.GREEN + "" + ChatColor.BOLD + "MATCH STARTED",
                        ChatColor.WHITE + "First to " + KILL_TARGET + " kills wins! (" + generator.getCurrentMapName() + ")",
                        10, 50, 15
                );
                FxUtil.playSound(p, "entity.player.levelup", 1.0f, 1.0f);
            }
        }
        updateScoreboards();
        updateNameTagVisibility();
    }

    public void preparePlayerForArena(Player player, boolean teleport) {
        PlayerState state = getState(player);
        state.resetLifeState();
        state.spawnProtectedUntilMs = System.currentTimeMillis() + SPAWN_PROTECT_MS;

        player.setGameMode(GameMode.SURVIVAL);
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
        } else if (weapon == WeaponType.ASSAULT_RIFLE || weapon == WeaponType.ROCKET_LAUNCHER) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 20, 5, false, false, false));
        } else if (weapon == WeaponType.SNIPER) {
            ensureOffhandScope(player, "Steady Sniper Scope");
            try {
                player.removePotionEffect(PotionEffectType.SLOWNESS);
                player.setWalkSpeed(-0.15f);
                if (!FxUtil.setMoveSpeedAttribute(player, 0.042)) {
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
        player.getInventory().clear();
        player.getInventory().setItemInOffHand(new ItemStack(Material.AIR));
        player.getInventory().setItem(SLOT_PICKAXE, createPickaxe());
        for (WeaponType w : WeaponType.values()) {
            player.getInventory().setItem(w.slot, w.createItem(plugin));
        }
        player.getInventory().setItem(SLOT_GRENADE, createGrenadeItem(4));
        player.getInventory().setItem(SLOT_SPEEDPACK, createSpeedPackItem());
        player.getInventory().setItem(SLOT_SUPERJUMP, createSuperJumpItem());
        player.getInventory().setHeldItemSlot(WeaponType.ASSAULT_RIFLE.slot);
        player.updateInventory();
    }

    public void restoreCrossbowPose(Player player, WeaponType weapon) {
        if (weapon == null || weapon.material != Material.CROSSBOW) return;
        PlayerState state = getState(player);
        int totalAmmo = state.magAmmo.getOrDefault(weapon, 0) + state.reserveAmmo.getOrDefault(weapon, 0);
        if (totalAmmo <= 0) return;
        player.getInventory().setItem(weapon.slot, weapon.createItem(plugin));
    }

    /**
     * Permanently removes a weapon from the player's hotbar for the rest of this life
     * once both magazine and reserve ammo hit 0.
     */
    public void removeDepletedWeapon(Player player, WeaponType weapon) {
        if (weapon == null || !weapon.isGun) return;
        PlayerState state = getState(player);
        if (state.adsActive && state.adsWeapon == weapon) {
            exitAds(player, state);
        }
        state.reloadingWeapon = null;
        player.getInventory().setItem(weapon.slot, new ItemStack(Material.AIR));
        player.updateInventory();
        FxUtil.playSound(player, "block.dispenser.fail", 0.7f, 1.3f);
        player.sendMessage(ChatColor.GRAY + weapon.displayName + " is out of ammo and was discarded.");
        // Resync 1 tick later in case a cancelled interact event restores the client slot
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) return;
            PlayerState s = getState(player);
            int total = s.magAmmo.getOrDefault(weapon, 0) + s.reserveAmmo.getOrDefault(weapon, 0);
            if (total <= 0) {
                player.getInventory().setItem(weapon.slot, new ItemStack(Material.AIR));
                player.updateInventory();
            }
        }, 1L);
    }

    public ItemStack createPickaxe() {
        ItemStack item = new ItemStack(Material.IRON_PICKAXE, 1);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(ChatColor.YELLOW + "" + ChatColor.BOLD + "Arena Pickaxe");
            meta.setLore(List.of(
                    ChatColor.GRAY + "Normal mining speed — break through cover & walls.",
                    ChatColor.DARK_GRAY + "Cannot break the floor or glass boundary."
            ));
            meta.setUnbreakable(true);
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_UNBREAKABLE);
            item.setItemMeta(meta);
        }
        return item;
    }

    public ItemStack createGrenadeItem(int amount) {
        ItemStack item = new ItemStack(Material.TNT, amount);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(ChatColor.RED + "" + ChatColor.BOLD + "Frag Grenade");
            meta.setLore(List.of(
                    ChatColor.GRAY + "Right-click to throw in an arc.",
                    ChatColor.YELLOW + "Detonates on impact — destroys cover & hurts anyone nearby!"
            ));
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            item.setItemMeta(meta);
        }
        return item;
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
        BotManager.ArenaBot botKiller = null;
        String weaponName = "Arena";
        if ((now - victimState.lastAttackMs) <= 8000L) {
            if (victimState.lastAttacker != null) {
                killer = Bukkit.getPlayer(victimState.lastAttacker);
            }
            if (victimState.lastAttackerBot != null) {
                botKiller = victimState.lastAttackerBot;
            }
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
                    triggerMatchEnd(killer.getName());
                }
                return;
            } else if (botKiller != null) {
                botKiller.kills++;
                Bukkit.broadcastMessage(ChatColor.GOLD + botKiller.name
                        + ChatColor.GRAY + " [" + ChatColor.YELLOW + weaponName + ChatColor.GRAY + "] "
                        + ChatColor.RED + victim.getName()
                        + ChatColor.DARK_GRAY + " (" + botKiller.kills + "/" + KILL_TARGET + ")");
                updateScoreboards();
                if (botKiller.kills >= KILL_TARGET) {
                    triggerMatchEnd(botKiller.name);
                }
                return;
            } else if (killer != null && killer.getUniqueId().equals(victim.getUniqueId())) {
                Bukkit.broadcastMessage(ChatColor.RED + victim.getName()
                        + ChatColor.GRAY + " blew themselves up with a " + weaponName + "!");
                updateScoreboards();
                return;
            }
        }

        Bukkit.broadcastMessage(ChatColor.RED + victim.getName() + ChatColor.GRAY + " was eliminated.");
        updateScoreboards();
    }

    public void recordBotKill(BotManager.ArenaBot victim) {
        long now = System.currentTimeMillis();
        Player killer = null;
        BotManager.ArenaBot botKiller = null;
        String weaponName = "Arena";

        if ((now - victim.lastAttackMs) <= 8000L) {
            if (victim.lastAttackerPlayer != null) {
                killer = Bukkit.getPlayer(victim.lastAttackerPlayer);
            }
            if (victim.lastAttackerBot != null) {
                botKiller = victim.lastAttackerBot;
            }
            if (victim.lastAttackWeapon != null) {
                weaponName = victim.lastAttackWeapon;
            }
        }

        if (phase == MatchPhase.LIVE) {
            victim.deaths++;
            if (killer != null) {
                PlayerState ks = getState(killer);
                ks.kills++;
                FxUtil.playSound(killer, "entity.experience_orb.pickup", 1.0f, 1.4f);
                Bukkit.broadcastMessage(ChatColor.GREEN + killer.getName()
                        + ChatColor.GRAY + " [" + ChatColor.YELLOW + weaponName + ChatColor.GRAY + "] "
                        + ChatColor.GOLD + victim.name
                        + ChatColor.DARK_GRAY + " (" + ks.kills + "/" + KILL_TARGET + ")");
                updateScoreboards();
                if (ks.kills >= KILL_TARGET) {
                    triggerMatchEnd(killer.getName());
                }
                return;
            } else if (botKiller != null && botKiller != victim) {
                botKiller.kills++;
                Bukkit.broadcastMessage(ChatColor.GOLD + botKiller.name
                        + ChatColor.GRAY + " [" + ChatColor.YELLOW + weaponName + ChatColor.GRAY + "] "
                        + ChatColor.GOLD + victim.name
                        + ChatColor.DARK_GRAY + " (" + botKiller.kills + "/" + KILL_TARGET + ")");
                updateScoreboards();
                if (botKiller.kills >= KILL_TARGET) {
                    triggerMatchEnd(botKiller.name);
                }
                return;
            }
        }
        updateScoreboards();
    }

    private record ScoreEntry(String name, int kills, int deaths, UUID playerUuid) {}

    private List<ScoreEntry> getRankedEntries() {
        List<ScoreEntry> list = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            PlayerState s = getState(p);
            list.add(new ScoreEntry(p.getName(), s.kills, s.deaths, p.getUniqueId()));
        }
        for (BotManager.ArenaBot b : botManager.getBots()) {
            list.add(new ScoreEntry(b.name, b.kills, b.deaths, null));
        }
        list.sort(Comparator.comparingInt(ScoreEntry::kills).reversed()
                .thenComparingInt(ScoreEntry::deaths));
        return list;
    }

    private void triggerMatchEnd(String winnerName) {
        phase = MatchPhase.ENDED;
        endCountdownSeconds = 10;

        List<ScoreEntry> ranked = getRankedEntries();

        Bukkit.broadcastMessage("");
        Bukkit.broadcastMessage(ChatColor.GOLD + "====================================");
        Bukkit.broadcastMessage(ChatColor.YELLOW + "" + ChatColor.BOLD + "  " + winnerName + " WINS THE MATCH!");
        Bukkit.broadcastMessage(ChatColor.GOLD + "------------------------------------");
        int rank = 1;
        for (ScoreEntry e : ranked) {
            Bukkit.broadcastMessage(ChatColor.WHITE + "  #" + rank + " " + e.name()
                    + ChatColor.GRAY + " — " + ChatColor.GREEN + e.kills() + " kills"
                    + ChatColor.GRAY + " / " + ChatColor.RED + e.deaths() + " deaths");
            rank++;
        }
        Bukkit.broadcastMessage(ChatColor.GOLD + "====================================");
        Bukkit.broadcastMessage(ChatColor.AQUA + "New random arena loading in 10 seconds...");
        Bukkit.broadcastMessage("");

        for (Player p : Bukkit.getOnlinePlayers()) {
            exitAds(p, getState(p));
            p.sendTitle(
                    ChatColor.GOLD + "" + ChatColor.BOLD + winnerName + " WINS!",
                    ChatColor.WHITE + "New random map in 10 seconds...",
                    10, 80, 20
            );
            FxUtil.playSound(p, "ui.toast.challenge_complete", 1.0f, 1.0f);
        }
        music.setPaused(true);
        music.playVictoryFanfare(plugin);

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

            if (state.reloadingWeapon != null && now >= state.reloadFinishMs) {
                WeaponType w = state.reloadingWeapon;
                int mag = state.magAmmo.getOrDefault(w, 0);
                int reserve = state.reserveAmmo.getOrDefault(w, 0);
                int needed = w.magSize - mag;
                int load = Math.min(needed, reserve);
                state.magAmmo.put(w, mag + load);
                state.reserveAmmo.put(w, reserve - load);
                state.reloadingWeapon = null;
                FxUtil.playSound(p, "block.iron_trapdoor.close", 0.8f, 1.5f);
            }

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
        ItemStack handItem = p.getInventory().getItemInMainHand();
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
        } else if (handItem != null && handItem.getType() == Material.IRON_PICKAXE) {
            sb.append(ChatColor.YELLOW).append(ChatColor.BOLD).append("Arena Pickaxe");
        } else if (handItem != null && handItem.getType() == Material.TNT) {
            sb.append(ChatColor.RED).append(ChatColor.BOLD).append("Frag Grenade ")
              .append(ChatColor.WHITE).append("(").append(state.grenadesRemaining).append(" left)");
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

    /**
     * Maintains one persistent Scoreboard per player with two teams:
     * - vis_show (NAME_TAG_VISIBILITY = ALWAYS)
     * - vis_hide (NAME_TAG_VISIBILITY = NEVER)
     */
    private Scoreboard getOrCreateBoard(Player viewer) {
        Scoreboard existing = playerBoards.get(viewer.getUniqueId());
        if (existing != null) {
            if (viewer.getScoreboard() != existing) {
                viewer.setScoreboard(existing);
            }
            return existing;
        }

        ScoreboardManager mgr = Bukkit.getScoreboardManager();
        if (mgr == null) return null;

        Scoreboard board = mgr.getNewScoreboard();

        Team showTeam = board.registerNewTeam(TEAM_SHOW);
        showTeam.setOption(Team.Option.NAME_TAG_VISIBILITY, Team.OptionStatus.ALWAYS);

        Team hideTeam = board.registerNewTeam(TEAM_HIDE);
        hideTeam.setOption(Team.Option.NAME_TAG_VISIBILITY, Team.OptionStatus.NEVER);

        playerBoards.put(viewer.getUniqueId(), board);
        viewer.setScoreboard(board);
        return board;
    }

    /**
     * Per-viewer line-of-sight nametag visibility:
     * Only shows another player's nametag if they are in plain view (not behind opaque blocks).
     */
    public void updateNameTagVisibility() {
        List<Player> online = new ArrayList<>(Bukkit.getOnlinePlayers());
        if (online.size() < 2) return;

        for (Player viewer : online) {
            Scoreboard board = getOrCreateBoard(viewer);
            if (board == null) continue;

            Team showTeam = board.getTeam(TEAM_SHOW);
            Team hideTeam = board.getTeam(TEAM_HIDE);
            if (showTeam == null || hideTeam == null) continue;

            Location viewerEye = viewer.getEyeLocation();

            for (Player target : online) {
                if (target.getUniqueId().equals(viewer.getUniqueId())) continue;
                String entry = target.getName();

                boolean visible = !target.isDead()
                        && target.getWorld().equals(viewer.getWorld())
                        && !target.isSneaking()
                        && hasClearSight(viewerEye, target);

                if (visible) {
                    if (!showTeam.hasEntry(entry)) {
                        hideTeam.removeEntry(entry);
                        showTeam.addEntry(entry);
                    }
                } else {
                    if (!hideTeam.hasEntry(entry)) {
                        showTeam.removeEntry(entry);
                        hideTeam.addEntry(entry);
                    }
                }
            }
        }
    }

    private boolean hasClearSight(Location viewerEye, Player target) {
        Location targetHead = target.getEyeLocation();
        double distSq = viewerEye.distanceSquared(targetHead);
        if (distSq > 128.0 * 128.0) return false;
        if (distSq < 1.5) return true;

        // Check head first, then torso — if either is clearly visible, show nametag
        if (rayIsClear(viewerEye, targetHead)) return true;
        Location targetChest = target.getLocation().add(0, 1.0, 0);
        return rayIsClear(viewerEye, targetChest);
    }

    public boolean rayIsClear(Location from, Location to) {
        World world = from.getWorld();
        if (world == null) return false;

        Vector diff = to.toVector().subtract(from.toVector());
        double dist = diff.length();
        if (dist < 0.5) return true;

        double step = 0.4;
        Vector delta = diff.normalize().multiply(step);
        Location cursor = from.clone();

        for (double d = step; d < dist - 0.35; d += step) {
            cursor.add(delta);
            Block b = cursor.getBlock();
            Material m = b.getType();
            if (m == Material.AIR || m == Material.WATER) continue;
            // Transparent / see-through blocks do NOT hide nametags
            if (!m.isOccluding()) continue;
            return false;
        }
        return true;
    }

    public void updateScoreboards() {
        List<ScoreEntry> ranked = getRankedEntries();

        for (Player viewer : Bukkit.getOnlinePlayers()) {
            Scoreboard board = getOrCreateBoard(viewer);
            if (board == null) continue;

            Objective oldObj = board.getObjective("arenapvp");
            if (oldObj != null) {
                oldObj.unregister();
            }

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
            obj.getScore(ChatColor.GRAY + generator.getCurrentMapName()).setScore(line--);
            obj.getScore(ChatColor.DARK_GRAY + "----------------").setScore(line--);

            int shown = 0;
            for (ScoreEntry e : ranked) {
                if (shown >= 8) break;
                String name = e.name();
                if (name.length() > 14) name = name.substring(0, 14);
                boolean isViewer = e.playerUuid() != null && e.playerUuid().equals(viewer.getUniqueId());
                String prefix = isViewer ? ChatColor.YELLOW + "» " : (e.playerUuid() == null ? ChatColor.GOLD + "  " : ChatColor.WHITE + "  ");
                obj.getScore(prefix + name + ChatColor.GRAY + ": " + ChatColor.GREEN + e.kills()).setScore(line--);
                shown++;
            }

            PlayerState vs = getState(viewer);
            obj.getScore(" ").setScore(line--);
            obj.getScore(ChatColor.WHITE + "You: " + ChatColor.GREEN + vs.kills + "K"
                    + ChatColor.GRAY + " / " + ChatColor.RED + vs.deaths + "D").setScore(line);
        }
    }
}
