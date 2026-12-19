package com.sage222.arenapvp;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Player;

/**
 * Version-safe sound, particle, dust tracer, block-crack, recoil, and attribute helpers.
 */
public final class FxUtil {

    private FxUtil() {}

    public static void playSound(World world, Location loc, String soundKey, float volume, float pitch) {
        if (world == null || loc == null || soundKey == null) return;
        try {
            world.playSound(loc, soundKey, volume, pitch);
        } catch (Throwable ignored) {
        }
    }

    public static void playSound(Player player, String soundKey, float volume, float pitch) {
        if (player == null || soundKey == null) return;
        try {
            player.playSound(player.getLocation(), soundKey, volume, pitch);
        } catch (Throwable ignored) {
        }
    }

    public static void spawnParticle(World world, String particleName, Location loc,
                                     int count, double ox, double oy, double oz, double extra) {
        if (world == null || loc == null || particleName == null) return;
        try {
            Particle p = Particle.valueOf(particleName);
            world.spawnParticle(p, loc, count, ox, oy, oz, extra);
        } catch (Throwable ignored) {
        }
    }

    public static void spawnDust(World world, Location loc, int r, int g, int b, float size, int count, double spread) {
        if (world == null || loc == null) return;
        try {
            Particle.DustOptions opts = new Particle.DustOptions(Color.fromRGB(r, g, b), size);
            world.spawnParticle(Particle.DUST, loc, count, spread, spread, spread, 0.0, opts);
        } catch (Throwable ignored) {
            spawnParticle(world, "CRIT", loc, 1, 0, 0, 0, 0);
        }
    }

    public static void spawnBlockCrack(World world, Location loc, BlockData data, int count) {
        if (world == null || loc == null || data == null) return;
        try {
            world.spawnParticle(Particle.BLOCK, loc, count, 0.12, 0.12, 0.12, 0.08, data);
        } catch (Throwable ignored) {
            spawnParticle(world, "CRIT", loc, Math.max(2, count / 2), 0.1, 0.1, 0.1, 0.05);
        }
    }

    public static void applyRecoil(Player player, float pitchKickUp, float yawJitter) {
        if (player == null || (pitchKickUp == 0f && yawJitter == 0f)) return;
        try {
            Location loc = player.getLocation();
            float newPitch = Math.max(-89.5f, Math.min(89.5f, loc.getPitch() - pitchKickUp));
            float newYaw = loc.getYaw() + yawJitter;
            player.setRotation(newYaw, newPitch);
        } catch (Throwable ignored) {
        }
    }

    public static boolean setMoveSpeedAttribute(Player player, double value) {
        try {
            AttributeInstance inst = player.getAttribute(Attribute.MOVEMENT_SPEED);
            if (inst != null) {
                inst.setBaseValue(value);
                return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }
}
