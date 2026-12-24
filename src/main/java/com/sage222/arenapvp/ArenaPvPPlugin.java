package com.sage222.arenapvp;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public class ArenaPvPPlugin extends JavaPlugin {

    private ArenaGenerator generator;
    private ArcadeMusicEngine musicEngine;
    private BotManager botManager;
    private GameManager gameManager;
    private WeaponListener weaponListener;

    @Override
    public void onEnable() {
        this.generator = new ArenaGenerator();
        this.musicEngine = new ArcadeMusicEngine();
        this.botManager = new BotManager(this);
        this.gameManager = new GameManager(this, generator, musicEngine, botManager);
        this.weaponListener = new WeaponListener(this, gameManager);
        this.botManager.bind(gameManager, weaponListener);

        Bukkit.getPluginManager().registerEvents(weaponListener, this);
        if (getCommand("arena") != null) getCommand("arena").setExecutor(this);
        if (getCommand("music") != null) getCommand("music").setExecutor(this);

        Bukkit.getScheduler().runTaskLater(this, () -> {
            gameManager.initializeWorld();
            Bukkit.getOnlinePlayers().forEach(p -> gameManager.preparePlayerForArena(p, true));
            gameManager.updateScoreboards();
            gameManager.updateNameTagVisibility();
        }, 1L);

        // Core 2-tick loop (regen, timers, ADS, HUD)
        Bukkit.getScheduler().runTaskTimer(this, () -> gameManager.tickPlayers(), 20L, 2L);

        // AI Bot loop (2 ticks = 10x/sec; does nothing when 0 bots active)
        Bukkit.getScheduler().runTaskTimer(this, () -> botManager.tickBots(), 20L, 2L);

        // 8-bit retro arcade music sequencer (every 2 ticks = 150 BPM 16th-notes)
        Bukkit.getScheduler().runTaskTimer(this, () -> musicEngine.tick(), 40L, 2L);

        // Per-viewer line-of-sight nametag check (every 4 ticks = 5x/sec)
        Bukkit.getScheduler().runTaskTimer(this, () -> gameManager.updateNameTagVisibility(), 20L, 4L);

        // Refresh sidebar scoreboard every 2 seconds
        Bukkit.getScheduler().runTaskTimer(this, () -> gameManager.updateScoreboards(), 40L, 40L);

        getLogger().info("ArenaPvP v1.11.0 enabled! Organic asymmetrical arenas + full multi-level stairs, ladders & balconies.");
    }

    @Override
    public void onDisable() {
        if (botManager != null) {
            botManager.despawnAll();
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("music")) {
            if (!(sender instanceof Player p)) {
                sender.sendMessage("Only players can toggle music.");
                return true;
            }
            if (args.length == 0) {
                boolean nowOn = musicEngine.toggleMute(p);
                p.sendMessage(ChatColor.LIGHT_PURPLE + "[Music] " + ChatColor.WHITE
                        + (nowOn ? "Arcade music ON (" + musicEngine.getCurrentTrackName() + ")" : "Arcade music MUTED"));
                return true;
            }
            switch (args[0].toLowerCase()) {
                case "on" -> {
                    musicEngine.setMuted(p, false);
                    p.sendMessage(ChatColor.LIGHT_PURPLE + "[Music] " + ChatColor.WHITE
                            + "Arcade music ON (" + musicEngine.getCurrentTrackName() + ")");
                }
                case "off", "mute" -> {
                    musicEngine.setMuted(p, true);
                    p.sendMessage(ChatColor.LIGHT_PURPLE + "[Music] " + ChatColor.WHITE + "Arcade music MUTED");
                }
                case "next", "skip" -> {
                    String track = musicEngine.nextTrack();
                    Bukkit.broadcastMessage(ChatColor.LIGHT_PURPLE + "[Music] " + ChatColor.WHITE
                            + "Now playing: " + ChatColor.GOLD + track);
                }
                default -> p.sendMessage(ChatColor.YELLOW + "Usage: /music [on|off|next]");
            }
            return true;
        }

        if (!command.getName().equalsIgnoreCase("arena")) return false;

        if (args.length == 0) {
            sender.sendMessage(ChatColor.YELLOW + "Usage: /arena <newmap|restart|bots <0-10>|status>");
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "newmap" -> {
                sender.sendMessage(ChatColor.AQUA + "Generating a new 128x128 landmark arena...");
                gameManager.startLiveMatch(true);
            }
            case "restart" -> {
                sender.sendMessage(ChatColor.AQUA + "Restarting match on current arena...");
                gameManager.startLiveMatch(false);
            }
            case "bots" -> {
                if (args.length < 2) {
                    sender.sendMessage(ChatColor.YELLOW + "Usage: /arena bots <0-10|off> (current: " + botManager.getDesiredBotCount() + ")");
                    return true;
                }
                String val = args[1].toLowerCase();
                int count;
                if (val.equals("off") || val.equals("clear") || val.equals("none")) {
                    count = 0;
                } else {
                    try {
                        count = Integer.parseInt(val);
                    } catch (NumberFormatException e) {
                        sender.sendMessage(ChatColor.RED + "Enter a number from 0 to 10 (e.g. /arena bots 4).");
                        return true;
                    }
                }
                count = Math.max(0, Math.min(10, count));
                botManager.setBotCount(count);
                if (count == 0) {
                    Bukkit.broadcastMessage(ChatColor.GOLD + "[ArenaPvP] " + ChatColor.WHITE + "All AI bots removed.");
                } else {
                    Bukkit.broadcastMessage(ChatColor.GOLD + "[ArenaPvP] " + ChatColor.WHITE
                            + "Spawned " + ChatColor.GREEN + count + ChatColor.WHITE + " AI bots!");
                }
            }
            case "status" -> {
                sender.sendMessage(ChatColor.GOLD + "Phase: " + ChatColor.WHITE + gameManager.getPhase()
                        + ChatColor.GOLD + " | Map: " + ChatColor.WHITE + generator.getCurrentMapName()
                        + ChatColor.GOLD + " | Track: " + ChatColor.LIGHT_PURPLE + musicEngine.getCurrentTrackName()
                        + ChatColor.GOLD + " | Players: " + ChatColor.WHITE + Bukkit.getOnlinePlayers().size()
                        + ChatColor.GOLD + " | Bots: " + ChatColor.WHITE + botManager.getDesiredBotCount());
            }
            default -> sender.sendMessage(ChatColor.YELLOW + "Usage: /arena <newmap|restart|bots <0-10>|status>");
        }
        return true;
    }
}
