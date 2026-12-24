package com.sage222.arenapvp;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.entity.Entity;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;

public class WeaponListener implements Listener {

    private final ArenaPvPPlugin plugin;
    private final GameManager game;
    private final Random rng = new Random();

    // Guard so gun/rocket/grenade victim.damage(dmg, shooter) is NEVER cancelled by onMeleeDamage
    private boolean applyingCustomDamage = false;

    public WeaponListener(ArenaPvPPlugin plugin, GameManager game) {
        this.plugin = plugin;
        this.game = game;
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        for (Entity e : event.getChunk().getEntities()) {
            if (game.getBotManager().isOrphanBotEntity(e)) {
                try {
                    e.remove();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        game.handleJoin(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        game.handleQuit(event.getPlayer());
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        Player p = event.getPlayer();
        event.setRespawnLocation(game.pickSafestSpawn(p));
        Bukkit.getScheduler().runTaskLater(plugin, () -> game.preparePlayerForArena(p, false), 1L);
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        event.setDeathMessage(null);
        event.getDrops().clear();
        event.setDroppedExp(0);
        game.exitAds(event.getEntity(), game.getState(event.getEntity()));
        game.recordKill(event.getEntity());
    }

    @EventHandler
    public void onFoodChange(FoodLevelChangeEvent event) {
        event.setCancelled(true);
        if (event.getEntity() instanceof Player p) {
            p.setFoodLevel(20);
        }
    }

    @EventHandler
    public void onItemDamage(PlayerItemDamageEvent event) {
        event.setCancelled(true);
    }

    @EventHandler
    public void onPickup(EntityPickupItemEvent event) {
        if (event.getEntity() instanceof Player p && !p.isOp()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onVanillaExplode(EntityExplodeEvent event) {
        event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onBotTarget(EntityTargetEvent event) {
        if (game.getBotManager().isBot(event.getEntity())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onEntityDeath(EntityDeathEvent event) {
        if (game.getBotManager().isBot(event.getEntity())) {
            event.getDrops().clear();
            event.setDroppedExp(0);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onShootBow(EntityShootBowEvent event) {
        if (game.getBotManager().isBot(event.getEntity())) {
            event.setCancelled(true);
            return;
        }
        if (event.getEntity() instanceof Player p) {
            event.setCancelled(true);
            WeaponType held = WeaponType.fromItem(plugin, p.getInventory().getItemInMainHand());
            if (held != null && held.material == Material.CROSSBOW) {
                Bukkit.getScheduler().runTaskLater(plugin, () -> game.restoreCrossbowPose(p, held), 1L);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onProjectileLaunch(ProjectileLaunchEvent event) {
        if (event.getEntity().getShooter() instanceof Player
                || (event.getEntity().getShooter() instanceof LivingEntity le && game.getBotManager().isBot(le))) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onBlockBreak(BlockBreakEvent event) {
        Player p = event.getPlayer();
        if (game.getPhase() == GameManager.MatchPhase.ENDED) {
            event.setCancelled(true);
            return;
        }

        Block block = event.getBlock();
        if (game.getGenerator().isProtectedBlock(block)) {
            event.setCancelled(true);
            return;
        }

        ItemStack hand = p.getInventory().getItemInMainHand();
        if (hand == null || hand.getType() != Material.IRON_PICKAXE) {
            event.setCancelled(true);
            return;
        }

        event.setDropItems(false);
        event.setExpToDrop(0);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onBlockPlace(BlockPlaceEvent event) {
        if (event.getItemInHand().getType() == Material.TNT || !event.getPlayer().isOp()) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (event.getWhoClicked() instanceof Player p && !p.isOp()) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onItemHeld(PlayerItemHeldEvent event) {
        Player p = event.getPlayer();
        PlayerState state = game.getState(p);
        state.reloadingWeapon = null;
        state.currentBloom = 0.0;
        game.exitAds(p, state);
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent event) {
        event.setCancelled(true);
        triggerManualReload(event.getPlayer());
    }

    @EventHandler
    public void onSwapHand(PlayerSwapHandItemsEvent event) {
        event.setCancelled(true);
        triggerManualReload(event.getPlayer());
    }

    @EventHandler
    public void onDamage(EntityDamageEvent event) {
        if (game.getBotManager().isBot(event.getEntity())) {
            if (!applyingCustomDamage) {
                event.setCancelled(true);
            }
            return;
        }
        if (!(event.getEntity() instanceof Player victim)) return;

        if (event.getCause() == EntityDamageEvent.DamageCause.FALL) {
            event.setCancelled(true);
            return;
        }

        if (game.getPhase() == GameManager.MatchPhase.ENDED) {
            event.setCancelled(true);
            return;
        }

        PlayerState victimState = game.getState(victim);
        if (System.currentTimeMillis() < victimState.spawnProtectedUntilMs) {
            event.setCancelled(true);
            return;
        }

        victimState.lastDamagedMs = System.currentTimeMillis();
    }

    @EventHandler
    public void onMeleeDamage(EntityDamageByEntityEvent event) {
        if (applyingCustomDamage) return;

        if (game.getBotManager().isBot(event.getDamager())) {
            event.setCancelled(true);
            return;
        }

        // Player meleeing a Bot
        BotManager.ArenaBot victimBot = game.getBotManager().getBotByEntity(event.getEntity());
        if (victimBot != null && event.getDamager() instanceof Player attacker) {
            event.setCancelled(true);
            if (game.getPhase() == GameManager.MatchPhase.ENDED) return;

            WeaponType held = WeaponType.fromItem(plugin, attacker.getInventory().getItemInMainHand());
            if (held == WeaponType.KNIFE) {
                Vector attackerDir = attacker.getLocation().getDirection().setY(0).normalize();
                Vector victimDir = victimBot.entity.getLocation().getDirection().setY(0).normalize();
                boolean backstab = attackerDir.dot(victimDir) > 0.45;
                double dmg = backstab ? WeaponType.KNIFE.headDamage : WeaponType.KNIFE.bodyDamage;
                game.getBotManager().damageBot(victimBot, dmg, attacker, null,
                        backstab ? "Knife (Backstab)" : "Knife",
                        victimBot.entity.getLocation().add(0, 1.0, 0), backstab);
                if (backstab) {
                    attacker.sendMessage(ChatColor.GOLD + "BACKSTAB! " + ChatColor.RED + "-" + (int) dmg + " HP");
                }
            } else if (held != null && held.isGun) {
                fireGun(attacker, held);
            } else {
                game.getBotManager().damageBot(victimBot, 2.0, attacker, null,
                        "Melee", victimBot.entity.getLocation().add(0, 1.0, 0), false);
            }
            return;
        }

        if (!(event.getEntity() instanceof Player victim)) return;
        if (!(event.getDamager() instanceof Player attacker)) return;

        if (game.getPhase() == GameManager.MatchPhase.ENDED) {
            event.setCancelled(true);
            return;
        }

        PlayerState victimState = game.getState(victim);
        long now = System.currentTimeMillis();
        if (now < victimState.spawnProtectedUntilMs) {
            event.setCancelled(true);
            return;
        }

        WeaponType held = WeaponType.fromItem(plugin, attacker.getInventory().getItemInMainHand());
        if (held == WeaponType.KNIFE) {
            Vector attackerDir = attacker.getLocation().getDirection().setY(0).normalize();
            Vector victimDir = victim.getLocation().getDirection().setY(0).normalize();
            boolean backstab = attackerDir.dot(victimDir) > 0.45;

            double dmg = backstab ? WeaponType.KNIFE.headDamage : WeaponType.KNIFE.bodyDamage;
            event.setDamage(dmg);
            victimState.lastAttacker = attacker.getUniqueId();
            victimState.lastAttackWeapon = backstab ? "Knife (Backstab)" : "Knife";
            victimState.lastAttackMs = now;
            victimState.lastDamagedMs = now;

            if (backstab) {
                FxUtil.playSound(attacker, "entity.arrow.hit_player", 1.0f, 1.8f);
                attacker.sendTitle("", ChatColor.RED + "" + ChatColor.BOLD + "×", 0, 5, 2);
                attacker.sendMessage(ChatColor.GOLD + "BACKSTAB! " + ChatColor.RED + "-" + (int) dmg + " HP");
            }
        } else if (held != null && held.isGun && event.getCause() == EntityDamageEvent.DamageCause.ENTITY_ATTACK) {
            // Point-blank left-click swing with a gun -> cancel weak melee punch and fire the gun instead
            event.setCancelled(true);
            fireGun(attacker, held);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() == EquipmentSlot.OFF_HAND) return;

        Action action = event.getAction();
        boolean isRightClick = (action == Action.RIGHT_CLICK_AIR || action == Action.RIGHT_CLICK_BLOCK);
        boolean isLeftClick = (action == Action.LEFT_CLICK_AIR || action == Action.LEFT_CLICK_BLOCK);
        if (!isRightClick && !isLeftClick) return;

        Player player = event.getPlayer();
        ItemStack item = event.getItem();
        if (item == null || item.getType() == Material.AIR) {
            item = player.getInventory().getItemInMainHand();
        }
        if (item == null || item.getType() == Material.AIR) return;

        if ((isRightClick || isLeftClick) && item.getType() == Material.TNT) {
            event.setCancelled(true);
            if (game.getPhase() != GameManager.MatchPhase.ENDED) {
                throwGrenade(player);
            }
            return;
        }

        if (isRightClick && item.getType() == Material.SUGAR) {
            event.setCancelled(true);
            activateSpeedPack(player);
            return;
        }
        if (isRightClick && item.getType() == Material.RABBIT_FOOT) {
            event.setCancelled(true);
            activateSuperJump(player);
            return;
        }

        WeaponType weapon = WeaponType.fromItem(plugin, item);
        if (weapon == null || !weapon.isGun) return;

        event.setCancelled(true);
        if (game.getPhase() == GameManager.MatchPhase.ENDED) return;

        if (isRightClick) {
            toggleAds(player, weapon);
            if (weapon.material == Material.CROSSBOW) {
                Bukkit.getScheduler().runTaskLater(plugin, () -> game.restoreCrossbowPose(player, weapon), 1L);
            }
        } else {
            fireGun(player, weapon);
        }
    }

    private void throwGrenade(Player thrower) {
        PlayerState state = game.getState(thrower);
        long now = System.currentTimeMillis();
        if (now - state.lastGrenadeThrowMs < 350L) return;
        if (state.grenadesRemaining <= 0) {
            removeAllOf(thrower, Material.TNT, GameManager.SLOT_GRENADE);
            return;
        }

        state.lastGrenadeThrowMs = now;
        state.grenadesRemaining--;

        int remaining = state.grenadesRemaining;
        if (remaining > 0) {
            thrower.getInventory().setItem(GameManager.SLOT_GRENADE, game.createGrenadeItem(remaining));
        } else {
            removeAllOf(thrower, Material.TNT, GameManager.SLOT_GRENADE);
        }
        thrower.updateInventory();

        World world = thrower.getWorld();
        Location eye = thrower.getEyeLocation();
        Vector dir = eye.getDirection().normalize();
        Location pos = eye.clone().add(dir.clone().multiply(0.9));
        Vector vel = dir.clone().multiply(1.35).add(new Vector(0, 0.30, 0));

        FxUtil.playSound(world, eye, "entity.tnt.primed", 0.95f, 1.4f);

        launchSimulatedExplosive(
                thrower, null, world, pos, vel,
                0.065, 0.99, 3,
                3.2, 5.5, 18.0,
                "Grenade", true
        );
    }

    private void fireRocket(Player shooter) {
        PlayerState state = game.getState(shooter);
        int mag = state.magAmmo.getOrDefault(WeaponType.ROCKET_LAUNCHER, 0);
        if (mag <= 0) {
            FxUtil.playSound(shooter, "block.dispenser.fail", 0.8f, 1.4f);
            return;
        }

        int newMag = mag - 1;
        state.magAmmo.put(WeaponType.ROCKET_LAUNCHER, newMag);
        if (newMag <= 0 && state.reserveAmmo.getOrDefault(WeaponType.ROCKET_LAUNCHER, 0) <= 0) {
            game.removeDepletedWeapon(shooter, WeaponType.ROCKET_LAUNCHER);
        }
        boolean isAds = state.adsActive && state.adsWeapon == WeaponType.ROCKET_LAUNCHER;

        World world = shooter.getWorld();
        Location eye = shooter.getEyeLocation();
        Vector dir = eye.getDirection().normalize();
        Location pos = eye.clone().add(dir.clone().multiply(1.4));
        Vector vel = dir.clone().multiply(2.15);

        FxUtil.playSound(world, eye, WeaponType.ROCKET_LAUNCHER.fireSoundKey, 1.4f, WeaponType.ROCKET_LAUNCHER.firePitch);
        float recoilMult = isAds ? 0.7f : 1.0f;
        FxUtil.applyRecoil(shooter, WeaponType.ROCKET_LAUNCHER.recoilPitch * recoilMult, 0f);

        launchSimulatedExplosive(
                shooter, null, world, pos, vel,
                0.004, 1.0, 5,
                4.5, 7.0, 24.0,
                "Rocket Launcher", false
        );
    }

    public void throwBotGrenade(BotManager.ArenaBot bot, LivingEntity target) {
        if (!bot.isAlive()) return;
        World world = bot.entity.getWorld();
        Location eye = bot.entity.getEyeLocation();
        Vector toTarget = target.getEyeLocation().toVector().subtract(eye.toVector());
        double dist = toTarget.length();
        Vector dir = toTarget.normalize();
        // Sloppier bot grenade aim so throws aren't pinpoint
        dir.add(new Vector(
                (rng.nextDouble() - 0.5) * 0.28,
                (rng.nextDouble() - 0.5) * 0.14,
                (rng.nextDouble() - 0.5) * 0.28
        )).normalize();
        Location pos = eye.clone().add(dir.clone().multiply(0.9));
        Vector vel = dir.clone().multiply(Math.min(1.35, Math.max(0.80, dist * 0.070)))
                .add(new Vector(0, 0.34, 0));

        FxUtil.playSound(world, eye, "entity.tnt.primed", 0.9f, 1.4f);
        launchSimulatedExplosive(
                null, bot, world, pos, vel,
                0.065, 0.99, 3,
                3.0, 5.0, 12.0,
                "Grenade", true
        );
    }

    private void launchSimulatedExplosive(
            Player ownerPlayer, BotManager.ArenaBot ownerBot, World world, Location startPos, Vector startVel,
            double gravity, double drag, int substeps,
            double blockRadius, double blastRadius, double maxDamage,
            String weaponLabel, boolean isGrenadeVisual) {

        final Location pos = startPos.clone();
        final Vector vel = startVel.clone();
        final AtomicInteger ticks = new AtomicInteger(0);

        Bukkit.getScheduler().runTaskTimer(plugin, task -> {
            int t = ticks.incrementAndGet();
            if (t > 100) {
                task.cancel();
                detonateExplosion(pos, ownerPlayer, ownerBot, blockRadius, blastRadius, maxDamage, weaponLabel);
                return;
            }

            vel.multiply(drag);
            vel.setY(vel.getY() - gravity);

            Vector stepVec = vel.clone().multiply(1.0 / substeps);
            for (int s = 0; s < substeps; s++) {
                pos.add(stepVec);

                if (t >= 1 && s == substeps - 1) {
                    if (isGrenadeVisual) {
                        FxUtil.spawnDust(world, pos, 235, 35, 35, 1.8f, 3, 0.08);
                        FxUtil.spawnDust(world, pos, 250, 250, 250, 1.1f, 2, 0.06);
                        FxUtil.spawnParticle(world, "SMOKE", pos, 2, 0.04, 0.04, 0.04, 0.01);
                    } else {
                        FxUtil.spawnDust(world, pos, 255, 120, 20, 2.0f, 3, 0.08);
                        FxUtil.spawnParticle(world, "CLOUD", pos, 2, 0.08, 0.08, 0.08, 0.01);
                        FxUtil.spawnParticle(world, "FLAME", pos, 2, 0.05, 0.05, 0.05, 0.01);
                    }
                }

                Block b = pos.getBlock();
                Material m = b.getType();
                if (m != Material.AIR && m != Material.WATER && m.isSolid()) {
                    task.cancel();
                    detonateExplosion(pos, ownerPlayer, ownerBot, blockRadius, blastRadius, maxDamage, weaponLabel);
                    return;
                }

                for (Player candidate : Bukkit.getOnlinePlayers()) {
                    if (candidate.isDead() || !candidate.getWorld().equals(world)) continue;
                    if (t <= 3 && ownerPlayer != null && candidate.getUniqueId().equals(ownerPlayer.getUniqueId())) continue;
                    Location cLoc = candidate.getLocation();
                    double dx = Math.abs(pos.getX() - cLoc.getX());
                    double dz = Math.abs(pos.getZ() - cLoc.getZ());
                    double dy = pos.getY() - cLoc.getY();
                    if (dx <= 0.65 && dz <= 0.65 && dy >= -0.2 && dy <= 2.0) {
                        task.cancel();
                        detonateExplosion(pos, ownerPlayer, ownerBot, blockRadius, blastRadius, maxDamage, weaponLabel);
                        return;
                    }
                }

                for (BotManager.ArenaBot botCand : game.getBotManager().getBots()) {
                    if (!botCand.isAlive() || !botCand.entity.getWorld().equals(world)) continue;
                    if (t <= 3 && botCand == ownerBot) continue;
                    Location cLoc = botCand.entity.getLocation();
                    double dx = Math.abs(pos.getX() - cLoc.getX());
                    double dz = Math.abs(pos.getZ() - cLoc.getZ());
                    double dy = pos.getY() - cLoc.getY();
                    if (dx <= 0.65 && dz <= 0.65 && dy >= -0.2 && dy <= 2.0) {
                        task.cancel();
                        detonateExplosion(pos, ownerPlayer, ownerBot, blockRadius, blastRadius, maxDamage, weaponLabel);
                        return;
                    }
                }
            }
        }, 1L, 1L);
    }

    private void detonateExplosion(Location center, Player ownerPlayer, BotManager.ArenaBot ownerBot,
                                   double blockRadius, double blastRadius,
                                   double maxDamage, String weaponLabel) {
        World world = center.getWorld();
        if (world == null) return;

        FxUtil.playSound(world, center, "entity.generic.explode", 2.0f, 0.9f);
        FxUtil.spawnParticle(world, "EXPLOSION_EMITTER", center, 1, 0, 0, 0, 0);
        FxUtil.spawnParticle(world, "EXPLOSION", center, 10, 1.4, 1.1, 1.4, 0.06);
        FxUtil.spawnParticle(world, "SMOKE", center, 24, 1.6, 1.2, 1.6, 0.08);
        FxUtil.spawnParticle(world, "FLAME", center, 18, 1.2, 1.0, 1.2, 0.08);

        int rInt = (int) Math.ceil(blockRadius);
        double rSq = blockRadius * blockRadius;
        int cx = center.getBlockX();
        int cy = center.getBlockY();
        int cz = center.getBlockZ();

        for (int dx = -rInt; dx <= rInt; dx++) {
            for (int dy = -rInt; dy <= rInt; dy++) {
                for (int dz = -rInt; dz <= rInt; dz++) {
                    if (dx * dx + dy * dy + dz * dz > rSq) continue;
                    Block b = world.getBlockAt(cx + dx, cy + dy, cz + dz);
                    if (b.getType() == Material.AIR || b.getType() == Material.WATER) continue;
                    if (game.getGenerator().isProtectedBlock(b)) continue;

                    if (rng.nextInt(3) == 0) {
                        FxUtil.spawnBlockCrack(world, b.getLocation().add(0.5, 0.5, 0.5), b.getBlockData(), 4);
                    }
                    b.setType(Material.AIR, false);
                }
            }
        }

        long now = System.currentTimeMillis();
        for (Player victim : Bukkit.getOnlinePlayers()) {
            if (victim.isDead() || !victim.getWorld().equals(world)) continue;
            Location vLoc = victim.getLocation().add(0, 0.9, 0);
            double dist = vLoc.distance(center);
            if (dist > blastRadius) continue;

            PlayerState vState = game.getState(victim);
            if (now < vState.spawnProtectedUntilMs) continue;

            double factor = 1.0 - (dist / blastRadius);
            double dmg = Math.max(2.5, maxDamage * factor);

            vState.lastAttacker = (ownerPlayer != null) ? ownerPlayer.getUniqueId() : null;
            vState.lastAttackerBot = ownerBot;
            vState.lastAttackWeapon = weaponLabel;
            vState.lastAttackMs = now;
            vState.lastDamagedMs = now;

            applyingCustomDamage = true;
            try {
                double hpBefore = victim.getHealth();
                victim.setNoDamageTicks(0);
                if (ownerPlayer != null) {
                    victim.damage(dmg, ownerPlayer);
                } else {
                    victim.damage(dmg);
                }
                if (!victim.isDead() && victim.getHealth() >= hpBefore - 0.01) {
                    victim.setHealth(Math.max(0.0, hpBefore - dmg));
                }
            } finally {
                applyingCustomDamage = false;
            }

            Vector kb = vLoc.toVector().subtract(center.toVector());
            if (kb.lengthSquared() < 0.01) {
                kb = new Vector(0, 0.65, 0);
            } else {
                kb.normalize().multiply(0.9 * factor).setY(Math.max(0.38, 0.7 * factor));
            }
            victim.setVelocity(victim.getVelocity().add(kb));

            if (ownerPlayer != null && !victim.getUniqueId().equals(ownerPlayer.getUniqueId())) {
                ownerPlayer.sendTitle("", ChatColor.RED + "" + ChatColor.BOLD + "×", 0, 5, 2);
                FxUtil.playSound(ownerPlayer, "entity.arrow.hit_player", 1.0f, 1.3f);
            }
        }

        // Splash damage & knockback against bots
        for (BotManager.ArenaBot botVictim : new java.util.ArrayList<>(game.getBotManager().getBots())) {
            if (!botVictim.isAlive() || !botVictim.entity.getWorld().equals(world)) continue;
            Location vLoc = botVictim.entity.getLocation().add(0, 0.9, 0);
            double dist = vLoc.distance(center);
            if (dist > blastRadius) continue;

            double factor = 1.0 - (dist / blastRadius);
            double dmg = Math.max(2.5, maxDamage * factor);
            game.getBotManager().damageBot(botVictim, dmg, ownerPlayer, ownerBot, weaponLabel, vLoc, false);

            if (botVictim.isAlive()) {
                Vector kb = vLoc.toVector().subtract(center.toVector());
                if (kb.lengthSquared() < 0.01) {
                    kb = new Vector(0, 0.65, 0);
                } else {
                    kb.normalize().multiply(0.9 * factor).setY(Math.max(0.38, 0.7 * factor));
                }
                botVictim.entity.setVelocity(botVictim.entity.getVelocity().add(kb));
            }
        }
    }

    private void toggleAds(Player player, WeaponType weapon) {
        PlayerState state = game.getState(player);
        long now = System.currentTimeMillis();
        if (now - state.lastAdsToggleMs < 250L) return;
        state.lastAdsToggleMs = now;

        if (state.isReloading(now)) return;

        if (state.adsActive && state.adsWeapon == weapon) {
            game.exitAds(player, state);
        } else {
            state.adsActive = true;
            state.adsWeapon = weapon;
            game.applyAdsZoom(player, weapon);
            FxUtil.playSound(player, "item.spyglass.use", 0.7f, 1.3f);
        }
    }

    private void activateSpeedPack(Player player) {
        PlayerState state = game.getState(player);
        if (state.speedPackUsed) {
            removeAllOf(player, Material.SUGAR, GameManager.SLOT_SPEEDPACK);
            return;
        }

        game.exitAds(player, state);
        state.speedPackUsed = true;
        state.speedPackUntilMs = System.currentTimeMillis() + GameManager.BUFF_DURATION_MS;
        player.setWalkSpeed(GameManager.SPEED_PACK_SPEED);
        FxUtil.setMoveSpeedAttribute(player, GameManager.SPEED_PACK_SPEED * 0.5);
        removeAllOf(player, Material.SUGAR, GameManager.SLOT_SPEEDPACK);

        FxUtil.playSound(player, "entity.firework_rocket.launch", 0.9f, 1.5f);
        player.sendMessage(ChatColor.AQUA + "SpeedPack activated! 2x speed for 5 seconds.");
    }

    private void activateSuperJump(Player player) {
        PlayerState state = game.getState(player);
        if (state.superJumpUsed) {
            removeAllOf(player, Material.RABBIT_FOOT, GameManager.SLOT_SUPERJUMP);
            return;
        }

        state.superJumpUsed = true;
        state.superJumpUntilMs = System.currentTimeMillis() + GameManager.BUFF_DURATION_MS;
        player.removePotionEffect(PotionEffectType.JUMP_BOOST);
        player.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, 105, GameManager.SUPER_JUMP_AMP, false, false, true));
        removeAllOf(player, Material.RABBIT_FOOT, GameManager.SLOT_SUPERJUMP);

        FxUtil.playSound(player, "entity.ender_dragon.flap", 1.0f, 1.4f);
        player.sendMessage(ChatColor.LIGHT_PURPLE + "SuperJump activated! 8-block jump height for 5 seconds.");
    }

    private void removeAllOf(Player player, Material mat, int expectedSlot) {
        ItemStack inSlot = player.getInventory().getItem(expectedSlot);
        if (inSlot != null && inSlot.getType() == mat) {
            player.getInventory().setItem(expectedSlot, new ItemStack(Material.AIR));
        }
        ItemStack inHand = player.getInventory().getItemInMainHand();
        if (inHand != null && inHand.getType() == mat) {
            player.getInventory().setItemInMainHand(new ItemStack(Material.AIR));
        }
        player.getInventory().remove(mat);
        player.updateInventory();
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) return;
            player.getInventory().remove(mat);
            player.updateInventory();
        }, 1L);
    }

    private void triggerManualReload(Player player) {
        WeaponType weapon = WeaponType.fromItem(plugin, player.getInventory().getItemInMainHand());
        if (weapon == null || !weapon.isGun) return;

        PlayerState state = game.getState(player);
        long now = System.currentTimeMillis();
        if (state.isReloading(now)) return;

        int mag = state.magAmmo.getOrDefault(weapon, 0);
        int res = state.reserveAmmo.getOrDefault(weapon, 0);
        if (mag >= weapon.magSize || res <= 0) return;

        game.exitAds(player, state);
        state.reloadingWeapon = weapon;
        state.reloadFinishMs = now + weapon.reloadTimeMs;
        FxUtil.playSound(player, "block.iron_trapdoor.close", 0.7f, 0.8f);
    }

    private void fireGun(Player shooter, WeaponType weapon) {
        PlayerState state = game.getState(shooter);
        long now = System.currentTimeMillis();

        if (state.isReloading(now)) return;
        if (now < state.nextFireAllowedMs) return;

        if (weapon == WeaponType.ROCKET_LAUNCHER) {
            state.nextFireAllowedMs = now + weapon.fireCooldownMs;
            fireRocket(shooter);
            return;
        }

        int mag = state.magAmmo.getOrDefault(weapon, 0);
        if (mag <= 0) {
            int res = state.reserveAmmo.getOrDefault(weapon, 0);
            if (res > 0) {
                triggerManualReload(shooter);
            } else {
                game.removeDepletedWeapon(shooter, weapon);
            }
            return;
        }

        state.nextFireAllowedMs = now + weapon.fireCooldownMs;

        for (int b = 0; b < weapon.burstCount; b++) {
            final int delayTicks = 1 + (b * 2);
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!shooter.isOnline() || shooter.isDead()) return;
                if (WeaponType.fromItem(plugin, shooter.getInventory().getItemInMainHand()) != weapon) return;
                fireSingleBullet(shooter, weapon);
            }, delayTicks);
        }
    }

    private void fireSingleBullet(Player shooter, WeaponType weapon) {
        try {
            PlayerState state = game.getState(shooter);
            long now = System.currentTimeMillis();

            int mag = state.magAmmo.getOrDefault(weapon, 0);
            if (mag <= 0) {
                if (state.reserveAmmo.getOrDefault(weapon, 0) > 0 && !state.isReloading(now)) {
                    triggerManualReload(shooter);
                }
                return;
            }

            state.magAmmo.put(weapon, mag - 1);

            if (now - state.lastShotMs > 650L) {
                state.currentBloom = 0.0;
            }
            state.lastShotMs = now;

            boolean isAds = state.adsActive && state.adsWeapon == weapon;
            double base = isAds ? weapon.adsSpread : weapon.baseSpread;
            double bloom = isAds ? state.currentBloom * 0.45 : state.currentBloom;
            double spread = Math.min(base + bloom, weapon.maxSpread);
            state.currentBloom = Math.min(weapon.maxSpread, state.currentBloom + weapon.bloomPerShot);

            Location eye = shooter.getEyeLocation();
            Vector dir = eye.getDirection().clone();
            if (spread > 0.0) {
                dir.add(new Vector(
                        (rng.nextDouble() - 0.5) * 2.0 * spread,
                        (rng.nextDouble() - 0.5) * 2.0 * spread,
                        (rng.nextDouble() - 0.5) * 2.0 * spread
                )).normalize();
            }

            World world = shooter.getWorld();
            FxUtil.playSound(world, eye, weapon.fireSoundKey, 1.0f, weapon.firePitch);

            float recoilMult = isAds ? 0.7f : 1.0f;
            float yawKick = (float) ((rng.nextDouble() - 0.5) * 2.0 * weapon.recoilYaw * recoilMult);
            FxUtil.applyRecoil(shooter, weapon.recoilPitch * recoilMult, yawKick);

            double step = 0.25;
            Location point = eye.clone();
            Vector delta = dir.clone().multiply(step);

            for (double dist = 0.0; dist < weapon.range; dist += step) {
                point.add(delta);

                int stepIdx = (int) (dist / step);
                boolean drawTracer = (weapon == WeaponType.SNIPER) ? (stepIdx % 2 == 0 && dist >= 2.5)
                        : (stepIdx % 3 == 0 && dist >= 2.5);
                if (drawTracer) {
                    FxUtil.spawnDust(world, point, weapon.trailR, weapon.trailG, weapon.trailB,
                            weapon.trailSize, 1, 0.0);
                    if (weapon == WeaponType.SNIPER && stepIdx % 7 == 0) {
                        FxUtil.spawnParticle(world, "CLOUD", point, 1, 0.02, 0.02, 0.02, 0.0);
                    }
                }

                Block block = point.getBlock();
                Material bType = block.getType();
                if (bType != Material.AIR && bType != Material.WATER && bType.isSolid()
                        && bType != Material.IRON_BARS
                        && bType != Material.GLASS_PANE
                        && bType != Material.LIGHT_BLUE_STAINED_GLASS_PANE) {
                    FxUtil.spawnBlockCrack(world, point, block.getBlockData(), weapon == WeaponType.SNIPER ? 14 : 7);
                    FxUtil.spawnParticle(world, "SMOKE", point, 5, 0.1, 0.1, 0.1, 0.03);
                    break;
                }

                Player hitPlayer = null;
                boolean headshot = false;
                for (Player candidate : Bukkit.getOnlinePlayers()) {
                    if (candidate.getUniqueId().equals(shooter.getUniqueId())) continue;
                    if (candidate.isDead() || !candidate.getWorld().equals(world)) continue;

                    Location loc = candidate.getLocation();
                    double dx = Math.abs(point.getX() - loc.getX());
                    double dz = Math.abs(point.getZ() - loc.getZ());
                    double dy = point.getY() - loc.getY();
                    double height = candidate.isSneaking() ? 1.55 : 1.90;

                    if (dx <= 0.55 && dz <= 0.55 && dy >= -0.10 && dy <= height + 0.10) {
                        hitPlayer = candidate;
                        headshot = dy >= (height - 0.45);
                        break;
                    }
                }

                if (hitPlayer != null) {
                    applyGunHit(shooter, hitPlayer, weapon, headshot, point);
                    break;
                }

                // Check bot hitboxes
                BotManager.ArenaBot hitBot = null;
                boolean botHeadshot = false;
                for (BotManager.ArenaBot botCand : game.getBotManager().getBots()) {
                    if (!botCand.isAlive() || !botCand.entity.getWorld().equals(world)) continue;
                    Location loc = botCand.entity.getLocation();
                    double dx = Math.abs(point.getX() - loc.getX());
                    double dz = Math.abs(point.getZ() - loc.getZ());
                    double dy = point.getY() - loc.getY();
                    if (dx <= 0.55 && dz <= 0.55 && dy >= -0.10 && dy <= 2.05) {
                        hitBot = botCand;
                        botHeadshot = dy >= 1.45;
                        break;
                    }
                }
                if (hitBot != null) {
                    double dmg = botHeadshot ? weapon.headDamage : weapon.bodyDamage;
                    String wName = botHeadshot ? weapon.displayName + " (Headshot)" : weapon.displayName;
                    game.getBotManager().damageBot(hitBot, dmg, shooter, null, wName, point, botHeadshot);
                    break;
                }
            }

            int remMag = state.magAmmo.getOrDefault(weapon, 0);
            int remRes = state.reserveAmmo.getOrDefault(weapon, 0);
            if (remMag <= 0) {
                if (remRes > 0) {
                    triggerManualReload(shooter);
                } else {
                    game.removeDepletedWeapon(shooter, weapon);
                }
            }
        } catch (Throwable t) {
            plugin.getLogger().warning("Error firing " + weapon.displayName + ": " + t.getClass().getSimpleName() + " - " + t.getMessage());
        }
    }

    private void applyGunHit(Player shooter, Player victim, WeaponType weapon, boolean headshot, Location hitLoc) {
        PlayerState victimState = game.getState(victim);
        long now = System.currentTimeMillis();
        if (now < victimState.spawnProtectedUntilMs) {
            FxUtil.playSound(shooter, "block.dispenser.fail", 0.5f, 0.7f);
            return;
        }

        double dmg = headshot ? weapon.headDamage : weapon.bodyDamage;
        victimState.lastAttacker = shooter.getUniqueId();
        victimState.lastAttackerBot = null;
        victimState.lastAttackWeapon = headshot ? weapon.displayName + " (Headshot)" : weapon.displayName;
        victimState.lastAttackMs = now;
        victimState.lastDamagedMs = now;

        applyingCustomDamage = true;
        try {
            double hpBefore = victim.getHealth();
            victim.setNoDamageTicks(0);
            victim.damage(dmg, shooter);
            if (!victim.isDead() && victim.getHealth() >= hpBefore - 0.01) {
                victim.setHealth(Math.max(0.0, hpBefore - dmg));
            }
        } finally {
            applyingCustomDamage = false;
        }

        if (headshot) {
            shooter.sendTitle("", ChatColor.RED + "" + ChatColor.BOLD + "×", 0, 5, 2);
            shooter.sendMessage(ChatColor.RED + "" + ChatColor.BOLD + "HEADSHOT! "
                    + ChatColor.GRAY + victim.getName() + " (-" + String.format("%.1f", dmg) + " HP)");
        } else {
            shooter.sendTitle("", ChatColor.WHITE + "×", 0, 4, 2);
        }

        FxUtil.spawnDust(victim.getWorld(), hitLoc, 220, 25, 25, 1.0f, headshot ? 12 : 6, 0.18);
        FxUtil.playSound(shooter, "entity.arrow.hit_player", 0.95f, headshot ? 1.9f : 1.1f);
    }

    public void fireBotWeapon(BotManager.ArenaBot bot, LivingEntity target, WeaponType weapon) {
        if (!bot.isAlive() || weapon == null || !weapon.isGun) return;
        for (int b = 0; b < weapon.burstCount; b++) {
            final int delay = 1 + (b * 2);
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!bot.isAlive() || target == null || target.isDead()) return;
                fireSingleBotBullet(bot, target, weapon);
            }, delay);
        }
    }

    private void fireSingleBotBullet(BotManager.ArenaBot bot, LivingEntity target, WeaponType weapon) {
        int mag = bot.magAmmo.getOrDefault(weapon, 0);
        if (mag <= 0) {
            if (bot.reserveAmmo.getOrDefault(weapon, 0) > 0 && bot.reloadFinishMs == 0L) {
                bot.reloadFinishMs = System.currentTimeMillis() + (long) (weapon.reloadTimeMs * 1.5);
            }
            return;
        }
        bot.magAmmo.put(weapon, mag - 1);

        World world = bot.entity.getWorld();
        Location eye = bot.entity.getEyeLocation();
        Location aimPoint = target.getLocation().add(0, 1.15, 0);
        Vector dir = aimPoint.toVector().subtract(eye.toVector()).normalize();

        // Fair human-like bot aim spread (not an aimbot)
        double botSpread = (weapon == WeaponType.SNIPER) ? 0.105 : 0.135;
        dir.add(new Vector(
                (rng.nextDouble() - 0.5) * 2.0 * botSpread,
                (rng.nextDouble() - 0.5) * 2.0 * botSpread,
                (rng.nextDouble() - 0.5) * 2.0 * botSpread
        )).normalize();

        FxUtil.playSound(world, eye, weapon.fireSoundKey, 0.9f, weapon.firePitch);

        double step = 0.30;
        Location point = eye.clone();
        Vector delta = dir.clone().multiply(step);

        for (double dist = 0.0; dist < weapon.range; dist += step) {
            point.add(delta);

            int stepIdx = (int) (dist / step);
            if (stepIdx % 3 == 0 && dist >= 2.0) {
                FxUtil.spawnDust(world, point, weapon.trailR, weapon.trailG, weapon.trailB, weapon.trailSize, 1, 0.0);
            }

            Block block = point.getBlock();
            Material bType = block.getType();
            if (bType != Material.AIR && bType != Material.WATER && bType.isSolid()
                    && bType != Material.IRON_BARS
                    && bType != Material.GLASS_PANE
                    && bType != Material.LIGHT_BLUE_STAINED_GLASS_PANE) {
                FxUtil.spawnBlockCrack(world, point, block.getBlockData(), 5);
                break;
            }

            for (Player candidate : Bukkit.getOnlinePlayers()) {
                if (candidate.isDead() || !candidate.getWorld().equals(world)) continue;
                Location loc = candidate.getLocation();
                double dx = Math.abs(point.getX() - loc.getX());
                double dz = Math.abs(point.getZ() - loc.getZ());
                double dy = point.getY() - loc.getY();
                double height = candidate.isSneaking() ? 1.55 : 1.90;
                if (dx <= 0.45 && dz <= 0.45 && dy >= 0.0 && dy <= height) {
                    boolean hs = dy >= (height - 0.40);
                    double dmg = hs ? weapon.headDamage * 0.45 : weapon.bodyDamage * 0.45;
                    String wName = hs ? weapon.displayName + " (Headshot)" : weapon.displayName;
                    applyBotDamageToPlayer(bot, candidate, dmg, wName, point, hs);
                    return;
                }
            }

            for (BotManager.ArenaBot botCand : game.getBotManager().getBots()) {
                if (botCand == bot || !botCand.isAlive() || !botCand.entity.getWorld().equals(world)) continue;
                Location loc = botCand.entity.getLocation();
                double dx = Math.abs(point.getX() - loc.getX());
                double dz = Math.abs(point.getZ() - loc.getZ());
                double dy = point.getY() - loc.getY();
                if (dx <= 0.48 && dz <= 0.48 && dy >= 0.0 && dy <= 1.95) {
                    boolean hs = dy >= 1.45;
                    double dmg = hs ? weapon.headDamage * 0.45 : weapon.bodyDamage * 0.45;
                    game.getBotManager().damageBot(botCand, dmg, null, bot, weapon.displayName, point, hs);
                    return;
                }
            }
        }

        if (bot.magAmmo.getOrDefault(weapon, 0) <= 0 && bot.reserveAmmo.getOrDefault(weapon, 0) > 0) {
            bot.reloadFinishMs = System.currentTimeMillis() + (long) (weapon.reloadTimeMs * 1.5);
        }
    }

    public void applyBotDamageToPlayer(BotManager.ArenaBot bot, Player victim, double dmg,
                                       String weaponName, Location hitLoc, boolean headshot) {
        PlayerState vState = game.getState(victim);
        long now = System.currentTimeMillis();
        if (now < vState.spawnProtectedUntilMs) return;

        vState.lastAttacker = null;
        vState.lastAttackerBot = bot;
        vState.lastAttackWeapon = weaponName;
        vState.lastAttackMs = now;
        vState.lastDamagedMs = now;

        applyingCustomDamage = true;
        try {
            double hpBefore = victim.getHealth();
            victim.setNoDamageTicks(0);
            victim.damage(dmg);
            if (!victim.isDead() && victim.getHealth() >= hpBefore - 0.01) {
                victim.setHealth(Math.max(0.0, hpBefore - dmg));
            }
        } finally {
            applyingCustomDamage = false;
        }

        FxUtil.spawnDust(victim.getWorld(), hitLoc, 220, 25, 25, 1.0f, headshot ? 10 : 5, 0.15);
    }
}
