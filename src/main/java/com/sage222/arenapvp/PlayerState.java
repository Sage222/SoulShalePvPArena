package com.sage222.arenapvp;

import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

public class PlayerState {
    public final UUID uuid;
    public int kills = 0;
    public int deaths = 0;

    public final Map<WeaponType, Integer> magAmmo = new EnumMap<>(WeaponType.class);
    public final Map<WeaponType, Integer> reserveAmmo = new EnumMap<>(WeaponType.class);

    public long nextFireAllowedMs = 0L;
    public WeaponType reloadingWeapon = null;
    public long reloadFinishMs = 0L;

    public double currentBloom = 0.0;
    public long lastShotMs = 0L;

    // Aim Down Sights (ADS) state
    public boolean adsActive = false;
    public WeaponType adsWeapon = null;
    public long lastAdsToggleMs = 0L;

    public long lastDamagedMs = 0L;
    public long lastRegenTickMs = 0L;
    public long spawnProtectedUntilMs = 0L;

    // Grenades (4 per life)
    public int grenadesRemaining = 4;
    public long lastGrenadeThrowMs = 0L;

    // Single-use per life enforcement
    public boolean speedPackUsed = false;
    public boolean superJumpUsed = false;
    public long speedPackUntilMs = 0L;
    public long superJumpUntilMs = 0L;

    public UUID lastAttacker = null;
    public BotManager.ArenaBot lastAttackerBot = null;
    public String lastAttackWeapon = null;
    public long lastAttackMs = 0L;

    public PlayerState(UUID uuid) {
        this.uuid = uuid;
        resetLifeState();
    }

    public void resetMatchStats() {
        kills = 0;
        deaths = 0;
        resetLifeState();
    }

    public void resetLifeState() {
        for (WeaponType w : WeaponType.values()) {
            magAmmo.put(w, w.magSize);
            reserveAmmo.put(w, w.startReserve);
        }
        nextFireAllowedMs = 0L;
        reloadingWeapon = null;
        reloadFinishMs = 0L;
        currentBloom = 0.0;
        lastShotMs = 0L;
        adsActive = false;
        adsWeapon = null;
        lastAdsToggleMs = 0L;
        lastDamagedMs = 0L;
        lastRegenTickMs = 0L;
        grenadesRemaining = 4;
        lastGrenadeThrowMs = 0L;
        speedPackUsed = false;
        superJumpUsed = false;
        speedPackUntilMs = 0L;
        superJumpUntilMs = 0L;
        lastAttacker = null;
        lastAttackerBot = null;
        lastAttackWeapon = null;
        lastAttackMs = 0L;
    }

    public boolean isReloading(long now) {
        return reloadingWeapon != null && now < reloadFinishMs;
    }
}
