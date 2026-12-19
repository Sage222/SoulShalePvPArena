package com.sage222.arenapvp;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

public class ArenaPvPPlugin extends JavaPlugin {

    private ArenaGenerator generator;
    private GameManager gameManager;

    @Override
    public void onEnable() {
        this.generator = new ArenaGenerator();
        this.gameManager = new GameManager(this, generator);

        Bukkit.getPluginManager().registerEvents(new WeaponListener(this, gameManager), this);

        Bukkit.getScheduler().runTaskLater(this, () -> {
            gameManager.initializeWorld();
            Bukkit.getOnlinePlayers().forEach(p -> gameManager.preparePlayerForArena(p, true));
            gameManager.updateScoreboards();
        }, 1L);

        Bukkit.getScheduler().runTaskTimer(this, () -> gameManager.tickPlayers(), 20L, 2L);
        Bukkit.getScheduler().runTaskTimer(this, () -> gameManager.updateScoreboards(), 40L, 40L);

        getLogger().info("ArenaPvP v1.3.0 enabled! Bow/Crossbow models, ammo durability bars, colored tracers, recoil & hitmarkers ready.");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!command.getName().equalsIgnoreCase("arena")) return false;
        if (!sender.hasPermission("arenapvp.admin")) {
            sender.sendMessage(ChatColor.RED + "You need operator permissions to use /arena.");
            return true;
        }

        if (args.length == 0) {
            sender.sendMessage(ChatColor.YELLOW + "Usage: /arena <newmap|restart|status>");
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "newmap" -> {
                sender.sendMessage(ChatColor.AQUA + "Generating a new 128x128 random arena...");
                gameManager.startLiveMatch(true);
            }
            case "restart" -> {
                sender.sendMessage(ChatColor.AQUA + "Restarting match on current arena...");
                gameManager.startLiveMatch(false);
            }
            case "status" -> {
                sender.sendMessage(ChatColor.GOLD + "Phase: " + ChatColor.WHITE + gameManager.getPhase()
                        + ChatColor.GOLD + " | Theme: " + ChatColor.WHITE + generator.getCurrentTheme().displayName
                        + ChatColor.GOLD + " | Players: " + ChatColor.WHITE + Bukkit.getOnlinePlayers().size());
            }
            default -> sender.sendMessage(ChatColor.YELLOW + "Usage: /arena <newmap|restart|status>");
        }
        return true;
    }
}
