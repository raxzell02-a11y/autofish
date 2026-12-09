package id.my.javrock.autofish;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;

public final class JavrockAutoFish extends JavaPlugin implements TabCompleter {

    private static final MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();
    private AutoFishManager autoFishManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        this.autoFishManager = new AutoFishManager(this);
        Bukkit.getPluginManager().registerEvents(this.autoFishManager, this);

        if (getCommand("fishauto") != null) {
            getCommand("fishauto").setExecutor(this);
            getCommand("fishauto").setTabCompleter(this);
        }

        if (Bukkit.getPluginManager().getPlugin("JavrockFish") != null) {
            getLogger().info("Terdeteksi plugin JavrockFish! Mode kompatibilitas aktif.");
        }
        getLogger().info("JavrockAutoFish berhasil diaktifkan!");
    }

    @Override
    public void onDisable() {
        if (this.autoFishManager != null) {
            this.autoFishManager.shutdown();
        }
    }

    public Component formatMessage(String key) {
        String prefix = getConfig().getString("messages.prefix", "");
        String msg = getConfig().getString("messages." + key, "");
        return MINI_MESSAGE.deserialize(prefix + msg);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!command.getName().equalsIgnoreCase("fishauto")) {
            return false;
        }

        if (args.length > 0 && args[0].equalsIgnoreCase("reload")) {
            if (!sender.hasPermission("javrockautofish.admin")) {
                sender.sendMessage(formatMessage("no-permission"));
                return true;
            }
            reloadConfig();
            sender.sendMessage(formatMessage("reloaded"));
            return true;
        }

        if (!(sender instanceof Player player)) {
            sender.sendMessage(formatMessage("player-only"));
            return true;
        }

        if (!player.hasPermission("javrockautofish.use")) {
            player.sendMessage(formatMessage("no-permission"));
            return true;
        }

        if (args.length == 0) {
            autoFishManager.toggle(player);
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "on" -> autoFishManager.setEnabled(player, true);
            case "off" -> autoFishManager.setEnabled(player, false);
            default -> player.sendMessage(formatMessage("usage"));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> options = new ArrayList<>(List.of("on", "off"));
            if (sender.hasPermission("javrockautofish.admin")) {
                options.add("reload");
            }
            String input = args[0].toLowerCase();
            options.removeIf(opt -> !opt.startsWith(input));
            return options;
        }
        return List.of();
    }
}
