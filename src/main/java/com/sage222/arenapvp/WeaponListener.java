package com.sage222.arenapvp;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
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

public class WeaponListener implements Listener {

    private final ArenaPvPPlugin plugin;
    private final GameManager game;
    private final Random rng = new Random();

    public WeaponListener(ArenaPvPPlugin plugin, GameManager game) {
        this.plugin = plugin;
        this.game = game;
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
        // Durability bar is managed manually as a live magazine gauge
        event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onShootBow(EntityShootBowEvent event) {
        // Never allow vanilla bows or loaded crossbows to shoot physical arrows/fireworks
        if (event.getEntity() instanceof Player p) {
            event.setCancelled(true);
            WeaponType held = WeaponType.fromItem(plugin, p.getInventory().getItemInMainHand());
            if (held != null && held.isGun) {
                Bukkit.getScheduler().runTaskLater(plugin, () -> game.syncWeaponVisual(p, held), 1L);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onProjectileLaunch(ProjectileLaunchEvent event) {
        if (event.getEntity().getShooter() instanceof Player) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onBlockBreak(BlockBreakEvent event) {
        if (!event.getPlayer().isOp()) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onBlockPlace(BlockPlaceEvent event) {
        if (!event.getPlayer().isOp()) {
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
        } else if (held != null && held.isGun) {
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

        // Tactical consumables (Right-click, strictly single-use per life)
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
            // Keep crossbow visually charged after right-click cancel
            if (weapon.material == Material.CROSSBOW) {
                Bukkit.getScheduler().runTaskLater(plugin, () -> game.syncWeaponVisual(player, weapon), 1L);
            }
        } else {
            fireGun(player, weapon);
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
            removeAllOf(player, Material.SUGAR, 5);
            return;
        }

        game.exitAds(player, state);
        state.speedPackUsed = true;
        state.speedPackUntilMs = System.currentTimeMillis() + GameManager.BUFF_DURATION_MS;
        player.setWalkSpeed(GameManager.SPEED_PACK_SPEED);
        FxUtil.setMoveSpeedAttribute(player, GameManager.SPEED_PACK_SPEED * 0.5);
        removeAllOf(player, Material.SUGAR, 5);

        FxUtil.playSound(player, "entity.firework_rocket.launch", 0.9f, 1.5f);
        player.sendMessage(ChatColor.AQUA + "SpeedPack activated! 2x speed for 5 seconds.");
    }

    private void activateSuperJump(Player player) {
        PlayerState state = game.getState(player);
        if (state.superJumpUsed) {
            removeAllOf(player, Material.RABBIT_FOOT, 6);
            return;
        }

        state.superJumpUsed = true;
        state.superJumpUntilMs = System.currentTimeMillis() + GameManager.BUFF_DURATION_MS;
        player.removePotionEffect(PotionEffectType.JUMP_BOOST);
        player.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, 105, GameManager.SUPER_JUMP_AMP, false, false, true));
        removeAllOf(player, Material.RABBIT_FOOT, 6);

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

        int mag = state.magAmmo.getOrDefault(weapon, 0);
        if (mag <= 0) {
            int res = state.reserveAmmo.getOrDefault(weapon, 0);
            if (res > 0) {
                triggerManualReload(shooter);
            } else {
                FxUtil.playSound(shooter, "block.dispenser.fail", 0.7f, 1.6f);
            }
            return;
        }

        state.nextFireAllowedMs = now + weapon.fireCooldownMs;

        for (int b = 0; b < weapon.burstCount; b++) {
            final int delayTicks = b * 2;
            if (delayTicks == 0) {
                fireSingleBullet(shooter, weapon);
            } else {
                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (!shooter.isOnline() || shooter.isDead()) return;
                    if (WeaponType.fromItem(plugin, shooter.getInventory().getItemInMainHand()) != weapon) return;
                    fireSingleBullet(shooter, weapon);
                }, delayTicks);
            }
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
            game.syncWeaponVisual(shooter, weapon);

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

            // Apply physical camera recoil (slightly reduced when ADS)
            float recoilMult = isAds ? 0.7f : 1.0f;
            float yawKick = (float) ((rng.nextDouble() - 0.5) * 2.0 * weapon.recoilYaw * recoilMult);
            FxUtil.applyRecoil(shooter, weapon.recoilPitch * recoilMult, yawKick);

            // Muzzle flash & smoke burst
            Location muzzle = eye.clone().add(dir.clone().multiply(0.95)).subtract(0, 0.14, 0);
            int smokeCount = (weapon == WeaponType.SNIPER) ? 9 : 4;
            FxUtil.spawnParticle(world, "SMOKE", muzzle, smokeCount, 0.08, 0.08, 0.08, 0.03);
            FxUtil.spawnParticle(world, "FLAME", muzzle, 2, 0.03, 0.03, 0.03, 0.01);

            double step = 0.35;
            Location point = eye.clone();
            Vector delta = dir.clone().multiply(step);

            for (double dist = 0.0; dist < weapon.range; dist += step) {
                point.add(delta);

                // Distinct color-coded tracer beams
                int stepIdx = (int) (dist / step);
                boolean drawTracer = (weapon == WeaponType.SNIPER) ? (stepIdx % 1 == 0 && dist > 1.0)
                        : (stepIdx % 2 == 0 && dist > 1.0);
                if (drawTracer) {
                    FxUtil.spawnDust(world, point, weapon.trailR, weapon.trailG, weapon.trailB,
                            weapon.trailSize, 1, 0.0);
                    // Subtle secondary vapor trail on Sniper
                    if (weapon == WeaponType.SNIPER && stepIdx % 4 == 0) {
                        FxUtil.spawnParticle(world, "CLOUD", point, 1, 0.02, 0.02, 0.02, 0.0);
                    }
                }

                Block block = point.getBlock();
                Material bType = block.getType();
                if (bType != Material.AIR && bType.isSolid()
                        && bType != Material.IRON_BARS
                        && bType != Material.LIGHT_BLUE_STAINED_GLASS_PANE) {
                    // Block-crack debris + impact smoke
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
                    double height = candidate.isSneaking() ? 1.55 : 1.88;

                    if (dx <= 0.45 && dz <= 0.45 && dy >= 0.0 && dy <= height) {
                        hitPlayer = candidate;
                        headshot = dy >= (height - 0.45);
                        break;
                    }
                }

                if (hitPlayer != null) {
                    applyGunHit(shooter, hitPlayer, weapon, headshot, point);
                    break;
                }
            }

            if (state.magAmmo.getOrDefault(weapon, 0) == 0 && state.reserveAmmo.getOrDefault(weapon, 0) > 0) {
                triggerManualReload(shooter);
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
        victimState.lastAttackWeapon = headshot ? weapon.displayName + " (Headshot)" : weapon.displayName;
        victimState.lastAttackMs = now;
        victimState.lastDamagedMs = now;

        victim.setNoDamageTicks(0);
        victim.damage(dmg, shooter);

        // Screen-center crosshair hitmarker (white for body, red for headshot)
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
}
