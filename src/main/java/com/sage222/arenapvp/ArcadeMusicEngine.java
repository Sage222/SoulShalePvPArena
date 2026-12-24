package com.sage222.arenapvp;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Zero-resource-pack 8-bit retro arcade music synthesizer using Minecraft's
 * built-in Note Block chiptune instruments (bit, pling, bass, basedrum, snare, hat).
 * Runs at 2 ticks per 16th-note (150 BPM).
 */
public class ArcadeMusicEngine {

    // Note block semitone indices (0 = F#, 6 = C, 8 = D, 10 = E, 11 = F, 13 = G, 15 = A, 17 = B, 18 = C5, 20 = D5, 22 = E5, 23 = F5)
    private static final int R = -1; // Rest

    // =========================================================================
    // TRACK 0: "NEON BLASTER" (C Major - Upbeat 8-bit Arcade Shooter, 128 steps)
    // Progression: C | G | Am | F | C | G | F | G
    // =========================================================================
    private static final int[] T0_LEAD = {
            // Bar 1 (C: C E G)
            18, R, 20, R, 22, R, 18, R, 20, R, 22, 23, 22, R, 20, R,
            // Bar 2 (G: G B D)
            17, R, 20, R, 22, R, 20, R, 17, R, 13, R, 17, R, 20, R,
            // Bar 3 (Am: A C E)
            15, R, 18, R, 22, R, 20, R, 18, R, 15, R, 18, R, 20, R,
            // Bar 4 (F: F A C)
            11, R, 15, R, 18, R, 20, R, 18, R, 15, R, 13, R, R, R,
            // Bar 5 (C: C E G - energetic syncopation)
            22, R, 22, 20, 18, R, 13, R, 18, R, 20, R, 22, R, 23, R,
            // Bar 6 (G: G B D)
            20, R, 20, 17, 13, R, 17, R, 20, R, 22, R, 20, R, 17, R,
            // Bar 7 (F: F A C)
            18, R, 20, R, 23, R, 22, R, 20, R, 18, R, 15, R, 18, R,
            // Bar 8 (G: G B D turnaround)
            20, R, 17, R, 20, R, 22, R, 20, 17, 13, 17, 20, R, R, R
    };

    private static final int[] T0_BASS = {
            // Bar 1 (C)
            6, R, 18, R, 6, R, 18, R, 6, R, 18, R, 13, R, 10, R,
            // Bar 2 (G)
            13, R, 1, R, 13, R, 1, R, 13, R, 1, R, 13, R, 15, R,
            // Bar 3 (Am)
            3, R, 15, R, 3, R, 15, R, 3, R, 15, R, 10, R, 13, R,
            // Bar 4 (F)
            11, R, 11, R, 11, R, 11, R, 11, R, 13, R, 15, R, 13, R,
            // Bar 5 (C)
            6, R, 18, R, 6, R, 18, R, 6, R, 18, R, 6, R, 10, R,
            // Bar 6 (G)
            13, R, 1, R, 13, R, 1, R, 13, R, 1, R, 13, R, 11, R,
            // Bar 7 (F)
            11, R, 11, R, 11, R, 11, R, 11, R, 11, R, 11, R, 13, R,
            // Bar 8 (G)
            13, R, 1, R, 13, R, 1, R, 13, R, 13, R, 13, R, 17, R
    };

    private static final int[][] T0_CHORDS = {
            {6, 10, 13, 18},  // Bar 1: C
            {1, 5, 8, 13},    // Bar 2: G
            {3, 6, 10, 15},   // Bar 3: Am
            {11, 15, 18, 23}, // Bar 4: F
            {6, 10, 13, 18},  // Bar 5: C
            {1, 5, 8, 13},    // Bar 6: G
            {11, 15, 18, 23}, // Bar 7: F
            {1, 5, 8, 13}     // Bar 8: G
    };

    // =========================================================================
    // TRACK 1: "TURBO RUSH" (A Minor - High-Energy Retro Action, 128 steps)
    // Progression: Am | F | C | G | Am | F | Dm | E
    // =========================================================================
    private static final int[] T1_LEAD = {
            // Bar 1 (Am)
            15, R, 15, 18, 22, R, 20, R, 18, R, 15, R, 18, R, 20, R,
            // Bar 2 (F)
            18, R, 18, 15, 11, R, 15, R, 18, R, 20, R, 18, R, 15, R,
            // Bar 3 (C)
            18, R, 20, R, 22, R, 22, 20, 18, R, 13, R, 18, R, 20, R,
            // Bar 4 (G)
            17, R, 20, R, 22, R, 20, R, 17, R, 13, R, 17, R, R, R,
            // Bar 5 (Am - high heroic phrase)
            22, R, 22, 20, 18, R, 15, R, 18, R, 20, R, 22, R, 20, R,
            // Bar 6 (F)
            23, R, 22, R, 20, R, 18, R, 15, R, 18, R, 20, R, R, R,
            // Bar 7 (Dm)
            20, R, 20, 18, 15, R, 11, R, 15, R, 18, R, 20, R, 18, R,
            // Bar 8 (E major harmonic turnaround: E G# B -> 10, 14, 17)
            17, R, 14, R, 17, R, 22, R, 20, R, 17, R, 14, R, R, R
    };

    private static final int[] T1_BASS = {
            // Bar 1 (Am)
            3, R, 15, R, 3, R, 15, R, 3, R, 15, R, 3, R, 15, R,
            // Bar 2 (F)
            11, R, 11, R, 11, R, 11, R, 11, R, 11, R, 11, R, 10, R,
            // Bar 3 (C)
            6, R, 18, R, 6, R, 18, R, 6, R, 18, R, 6, R, 10, R,
            // Bar 4 (G)
            13, R, 1, R, 13, R, 1, R, 13, R, 1, R, 13, R, 17, R,
            // Bar 5 (Am)
            3, R, 15, R, 3, R, 15, R, 3, R, 15, R, 10, R, 15, R,
            // Bar 6 (F)
            11, R, 11, R, 11, R, 11, R, 11, R, 11, R, 11, R, 13, R,
            // Bar 7 (Dm)
            8, R, 20, R, 8, R, 20, R, 8, R, 20, R, 8, R, 11, R,
            // Bar 8 (E)
            10, R, 10, R, 10, R, 14, R, 10, R, 17, R, 14, R, 10, R
    };

    private static final int[][] T1_CHORDS = {
            {3, 6, 10, 15},   // Bar 1: Am
            {11, 15, 18, 23}, // Bar 2: F
            {6, 10, 13, 18},  // Bar 3: C
            {1, 5, 8, 13},    // Bar 4: G
            {3, 6, 10, 15},   // Bar 5: Am
            {11, 15, 18, 23}, // Bar 6: F
            {8, 11, 15, 20},  // Bar 7: Dm
            {10, 14, 17, 22}  // Bar 8: E
    };

    private static final String[] TRACK_NAMES = {"Neon Blaster", "Turbo Rush"};

    private final Set<UUID> mutedPlayers = new HashSet<>();
    private int currentTrack = 0;
    private int step = 0;
    private boolean paused = false;

    public boolean toggleMute(Player player) {
        UUID id = player.getUniqueId();
        if (mutedPlayers.contains(id)) {
            mutedPlayers.remove(id);
            return true; // music now ON
        } else {
            mutedPlayers.add(id);
            return false; // music now OFF
        }
    }

    public void setMuted(Player player, boolean muted) {
        if (muted) {
            mutedPlayers.add(player.getUniqueId());
        } else {
            mutedPlayers.remove(player.getUniqueId());
        }
    }

    public boolean isMuted(Player player) {
        return mutedPlayers.contains(player.getUniqueId());
    }

    public String nextTrack() {
        currentTrack = (currentTrack + 1) % TRACK_NAMES.length;
        step = 0;
        return TRACK_NAMES[currentTrack];
    }

    public String getCurrentTrackName() {
        return TRACK_NAMES[currentTrack];
    }

    public void setPaused(boolean paused) {
        this.paused = paused;
    }

    /**
     * Called every 2 ticks (10 times/second -> 150 BPM 16th-note grid).
     */
    public void tick() {
        if (paused) return;
        if (Bukkit.getOnlinePlayers().isEmpty()) return;

        int[] lead = (currentTrack == 0) ? T0_LEAD : T1_LEAD;
        int[] bass = (currentTrack == 0) ? T0_BASS : T1_BASS;
        int[][] chords = (currentTrack == 0) ? T0_CHORDS : T1_CHORDS;

        int s = step % 128;
        int bar = s / 16;
        int beatStep = s % 16;

        int leadNote = lead[s];
        int bassNote = bass[s];
        int arpNote = chords[bar][s % 4];

        // Driving retro arcade drum pattern with snare fill on bars 4 & 8
        boolean kick = (beatStep == 0 || beatStep == 6 || beatStep == 8 || beatStep == 14);
        boolean snare = (beatStep == 4 || beatStep == 12)
                || ((bar == 3 || bar == 7) && (beatStep == 13 || beatStep == 14 || beatStep == 15));
        boolean hat = (beatStep % 2 == 0);

        for (Player p : Bukkit.getOnlinePlayers()) {
            if (mutedPlayers.contains(p.getUniqueId())) continue;
            Location loc = p.getLocation();

            if (leadNote != R) {
                playNote(p, loc, "block.note_block.bit", 0.34f, toPitch(leadNote));
            }
            if (bassNote != R) {
                playNote(p, loc, "block.note_block.bass", 0.40f, toPitch(bassNote));
            }
            // Subtle 16th-note arcade synth arpeggio
            if (s % 2 == 0) {
                playNote(p, loc, "block.note_block.pling", 0.14f, toPitch(arpNote));
            }
            if (kick) {
                playNote(p, loc, "block.note_block.basedrum", 0.36f, 0.85f);
            }
            if (snare) {
                playNote(p, loc, "block.note_block.snare", 0.24f, 1.15f);
            }
            if (hat) {
                playNote(p, loc, "block.note_block.hat", 0.12f, 1.45f);
            }
        }

        step = (step + 1) % 128;
    }

    /**
     * Plays a classic 8-bit arcade victory fanfare to all non-muted players.
     */
    public void playVictoryFanfare(org.bukkit.plugin.Plugin plugin) {
        int[] notes = {18, 22, 20, 23, 22, 24};
        long[] delays = {0L, 3L, 6L, 9L, 12L, 16L};
        for (int i = 0; i < notes.length; i++) {
            final int n = notes[i];
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                for (Player p : Bukkit.getOnlinePlayers()) {
                    if (mutedPlayers.contains(p.getUniqueId())) continue;
                    Location loc = p.getLocation();
                    playNote(p, loc, "block.note_block.bit", 0.55f, toPitch(n));
                    playNote(p, loc, "block.note_block.pling", 0.35f, toPitch(Math.max(0, n - 12)));
                }
            }, delays[i]);
        }
    }

    private float toPitch(int note) {
        return (float) Math.pow(2.0, (note - 12) / 12.0);
    }

    private void playNote(Player p, Location loc, String key, float volume, float pitch) {
        try {
            p.playSound(loc, key, SoundCategory.RECORDS, volume, pitch);
        } catch (Throwable t) {
            try {
                p.playSound(loc, key, volume, pitch);
            } catch (Throwable ignored) {
            }
        }
    }
}
