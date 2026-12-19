package com.sage222.arenapvp;

import org.bukkit.ChatColor;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.CrossbowMeta;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.List;

public enum WeaponType {
    KNIFE(
            0, "Knife", ChatColor.WHITE, Material.IRON_SWORD,
            false, 0, 0,
            400L, 0L,
            6.0, 10.0, 3.5,
            0.0, 0.0, 0.0, 0.0, 1,
            1.0, "1x", 0.0f, 0.0f,
            255, 255, 255, 0.6f,
            "entity.player.attack.sweep", 1.4f,
            List.of(
                    ChatColor.GRAY + "Close-quarters melee finisher",
                    ChatColor.YELLOW + "6.0 dmg | 10.0 backstab"
            )
    ),
    HANDGUN(
            1, "Handgun", ChatColor.AQUA, Material.BOW,
            true, 12, 36,
            240L, 1400L,
            4.5, 7.5, 65.0,
            0.014, 0.005, 0.010, 0.055, 1,
            1.5, "1.5x", 1.1f, 0.4f,
            255, 245, 180, 0.65f,
            "entity.firework_rocket.blast", 1.8f,
            List.of(
                    ChatColor.GRAY + "Fast semi-auto backup (1.5x ADS zoom)",
                    ChatColor.YELLOW + "4.5 body | 7.5 headshot",
                    ChatColor.DARK_GRAY + "Left-click: Shoot | Right-click: ADS | F/Q: Reload"
            )
    ),
    ASSAULT_RIFLE(
            2, "Assault Rifle", ChatColor.GREEN, Material.CROSSBOW,
            true, 30, 60,
            280L, 2100L,
            3.2, 5.5, 95.0,
            0.018, 0.006, 0.014, 0.085, 3,
            2.0, "2x", 1.35f, 0.8f,
            255, 145, 35, 0.85f,
            "entity.firework_rocket.blast", 1.25f,
            List.of(
                    ChatColor.GRAY + "3-round burst all-rounder (2x ADS zoom)",
                    ChatColor.YELLOW + "3.2 body | 5.5 headshot per round",
                    ChatColor.DARK_GRAY + "Left-click: Shoot | Right-click: ADS | F/Q: Reload"
            )
    ),
    DMR(
            3, "DMR", ChatColor.GOLD, Material.CROSSBOW,
            true, 8, 16,
            550L, 2200L,
            7.5, 12.5, 130.0,
            0.012, 0.002, 0.006, 0.025, 1,
            6.0, "6x", 2.6f, 0.5f,
            255, 200, 40, 1.0f,
            "entity.iron_golem.hurt", 1.5f,
            List.of(
                    ChatColor.GRAY + "High-precision marksman rifle (6x ADS zoom)",
                    ChatColor.YELLOW + "7.5 body | 12.5 headshot",
                    ChatColor.DARK_GRAY + "Left-click: Shoot | Right-click: ADS | F/Q: Reload"
            )
    ),
    SNIPER(
            4, "Sniper Rifle", ChatColor.RED, Material.CROSSBOW,
            true, 4, 8,
            1350L, 2900L,
            13.0, 22.0, 190.0,
            0.095, 0.001, 0.010, 0.12, 1,
            10.0, "10x", 4.8f, 0.6f,
            235, 35, 35, 1.4f,
            "entity.generic.explode", 1.6f,
            List.of(
                    ChatColor.GRAY + "Bolt-action sniper (10x ADS zoom!)",
                    ChatColor.YELLOW + "13.0 body | 22.0 1-shot headshot",
                    ChatColor.DARK_GRAY + "Left-click: Shoot | Right-click: ADS | F/Q: Reload"
            )
    );

    public static final String PDC_KEY_NAME = "weapon_id";

    public final int slot;
    public final String displayName;
    public final ChatColor color;
    public final Material material;
    public final boolean isGun;
    public final int magSize;
    public final int startReserve;
    public final long fireCooldownMs;
    public final long reloadTimeMs;
    public final double bodyDamage;
    public final double headDamage;
    public final double range;
    public final double baseSpread;
    public final double adsSpread;
    public final double bloomPerShot;
    public final double maxSpread;
    public final int burstCount;
    public final double adsZoom;
    public final String adsLabel;
    public final float recoilPitch;
    public final float recoilYaw;
    public final int trailR;
    public final int trailG;
    public final int trailB;
    public final float trailSize;
    public final String fireSoundKey;
    public final float firePitch;
    public final List<String> lore;

    WeaponType(int slot, String displayName, ChatColor color, Material material,
               boolean isGun, int magSize, int startReserve,
               long fireCooldownMs, long reloadTimeMs,
               double bodyDamage, double headDamage, double range,
               double baseSpread, double adsSpread, double bloomPerShot, double maxSpread, int burstCount,
               double adsZoom, String adsLabel, float recoilPitch, float recoilYaw,
               int trailR, int trailG, int trailB, float trailSize,
               String fireSoundKey, float firePitch, List<String> lore) {
        this.slot = slot;
        this.displayName = displayName;
        this.color = color;
        this.material = material;
        this.isGun = isGun;
        this.magSize = magSize;
        this.startReserve = startReserve;
        this.fireCooldownMs = fireCooldownMs;
        this.reloadTimeMs = reloadTimeMs;
        this.bodyDamage = bodyDamage;
        this.headDamage = headDamage;
        this.range = range;
        this.baseSpread = baseSpread;
        this.adsSpread = adsSpread;
        this.bloomPerShot = bloomPerShot;
        this.maxSpread = maxSpread;
        this.burstCount = burstCount;
        this.adsZoom = adsZoom;
        this.adsLabel = adsLabel;
        this.recoilPitch = recoilPitch;
        this.recoilYaw = recoilYaw;
        this.trailR = trailR;
        this.trailG = trailG;
        this.trailB = trailB;
        this.trailSize = trailSize;
        this.fireSoundKey = fireSoundKey;
        this.firePitch = firePitch;
        this.lore = lore;
    }

    public ItemStack createItem(Plugin plugin, int currentMag) {
        ItemStack stack = new ItemStack(material, 1);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(color + "" + ChatColor.BOLD + displayName);
            meta.setLore(lore);
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS, ItemFlag.HIDE_UNBREAKABLE);

            // Tag with PersistentDataContainer so all 3 Crossbows are uniquely identified
            if (plugin != null) {
                try {
                    NamespacedKey key = new NamespacedKey(plugin, PDC_KEY_NAME);
                    meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, this.name());
                } catch (Throwable ignored) {
                }
            }

            if (!isGun) {
                meta.setUnbreakable(true);
            } else {
                // Keep breakable flag OFF so durability bar acts as a live magazine gauge
                applyDurabilityGauge(meta, currentMag);
            }

            // Two-handed loaded crossbow pose + distinct visual projectile per rifle
            if (meta instanceof CrossbowMeta cMeta) {
                if (this == ASSAULT_RIFLE) {
                    cMeta.setChargedProjectiles(List.of(new ItemStack(Material.ARROW, 1)));
                } else if (this == DMR) {
                    cMeta.setChargedProjectiles(List.of(new ItemStack(Material.SPECTRAL_ARROW, 1)));
                } else if (this == SNIPER) {
                    ItemStack rocket = new ItemStack(Material.FIREWORK_ROCKET, 1);
                    if (rocket.getItemMeta() instanceof FireworkMeta fMeta) {
                        fMeta.addEffect(FireworkEffect.builder().withColor(Color.RED).build());
                        rocket.setItemMeta(fMeta);
                    }
                    cMeta.setChargedProjectiles(List.of(rocket));
                    cMeta.addEnchant(Enchantment.UNBREAKING, 1, true);
                }
            }

            stack.setItemMeta(meta);
        }
        return stack;
    }

    public void applyDurabilityGauge(ItemMeta meta, int currentMag) {
        if (!isGun || meta == null) return;
        int maxDur = material.getMaxDurability();
        if (maxDur <= 0) return;
        if (meta instanceof Damageable dmg) {
            if (currentMag >= magSize) {
                dmg.setDamage(0);
            } else if (currentMag <= 0) {
                dmg.setDamage(maxDur - 1);
            } else {
                double used = 1.0 - ((double) currentMag / (double) magSize);
                int damageVal = (int) Math.round(used * (maxDur - 1));
                dmg.setDamage(Math.max(1, Math.min(maxDur - 1, damageVal)));
            }
        }
    }

    public static WeaponType fromItem(Plugin plugin, ItemStack item) {
        if (item == null || item.getType() == Material.AIR) return null;

        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            // 1. Check PersistentDataContainer first
            if (plugin != null) {
                try {
                    NamespacedKey key = new NamespacedKey(plugin, PDC_KEY_NAME);
                    String id = meta.getPersistentDataContainer().get(key, PersistentDataType.STRING);
                    if (id != null) {
                        return WeaponType.valueOf(id);
                    }
                } catch (Throwable ignored) {
                }
            }
            // 2. Fallback: match stripped display name (important when 3 weapons share Material.CROSSBOW)
            if (meta.hasDisplayName()) {
                String stripped = ChatColor.stripColor(meta.getDisplayName());
                if (stripped != null) {
                    for (WeaponType w : values()) {
                        if (stripped.equalsIgnoreCase(w.displayName)) {
                            return w;
                        }
                    }
                }
            }
        }

        // 3. Fallback for unique materials
        if (item.getType() == Material.IRON_SWORD) return KNIFE;
        if (item.getType() == Material.BOW) return HANDGUN;
        return null;
    }
}
