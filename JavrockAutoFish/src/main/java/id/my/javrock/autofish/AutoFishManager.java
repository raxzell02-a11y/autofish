package id.my.javrock.autofish;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class AutoFishManager implements Listener {

    private final JavrockAutoFish plugin;
    private final Set<UUID> enabledPlayers = new HashSet<>();
    private final Map<UUID, BukkitTask> pendingTasks = new HashMap<>();

    public AutoFishManager(JavrockAutoFish plugin) {
        this.plugin = plugin;
    }

    public boolean isEnabled(UUID playerId) {
        return enabledPlayers.contains(playerId);
    }

    public boolean setEnabled(Player player, boolean enable) {
        UUID uuid = player.getUniqueId();
        cancelPendingTask(uuid);

        if (enable) {
            enabledPlayers.add(uuid);
            player.sendMessage(plugin.formatMessage("enabled"));
            return true;
        } else {
            enabledPlayers.remove(uuid);
            player.sendMessage(plugin.formatMessage("disabled"));
            return false;
        }
    }

    public boolean toggle(Player player) {
        return setEnabled(player, !isEnabled(player.getUniqueId()));
    }

    public void shutdown() {
        for (BukkitTask task : pendingTasks.values()) {
            if (task != null) {
                task.cancel();
            }
        }
        pendingTasks.clear();
        enabledPlayers.clear();
    }

    private void cancelPendingTask(UUID uuid) {
        BukkitTask task = pendingTasks.remove(uuid);
        if (task != null) {
            task.cancel();
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerFish(PlayerFishEvent event) {
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();

        if (!isEnabled(uuid)) {
            return;
        }

        if (event.getState() == PlayerFishEvent.State.BITE) {
            cancelPendingTask(uuid);
            FishHook hook = event.getHook();

            long reelDelay = Math.max(1L, plugin.getConfig().getLong("settings.reel-delay-ticks", 4L));
            long recastDelay = Math.max(2L, plugin.getConfig().getLong("settings.recast-delay-ticks", 12L));

            BukkitTask reelTask = Bukkit.getScheduler().runTaskLater(plugin, () -> {
                pendingTasks.remove(uuid);
                if (!player.isOnline() || !isEnabled(uuid) || !hook.isValid()) {
                    return;
                }

                EquipmentSlot hand = getFishingRodHand(player);
                if (hand == null) {
                    return;
                }

                Location lastHookLocation = hook.getLocation().clone();

                if (hand == EquipmentSlot.HAND) {
                    player.swingMainHand();
                } else {
                    player.swingOffHand();
                }

                // Memicu penarikan kail dan menembakkan PlayerFishEvent(CAUGHT_FISH)
                // sehingga drop custom dari JavrockFish tetap berjalan normal
                hook.pullHookedEntity();

                BukkitTask recastTask = Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    pendingTasks.remove(uuid);
                    if (!player.isOnline() || !isEnabled(uuid)) {
                        return;
                    }
                    EquipmentSlot currentHand = getFishingRodHand(player);
                    if (currentHand == null) {
                        return;
                    }
                    recastFishingRod(player, currentHand, lastHookLocation);
                }, recastDelay);

                pendingTasks.put(uuid, recastTask);
            }, reelDelay);

            pendingTasks.put(uuid, reelTask);
        }
    }

    private void recastFishingRod(Player player, EquipmentSlot hand, Location targetLoc) {
        ItemStack rod = (hand == EquipmentSlot.HAND)
                ? player.getInventory().getItemInMainHand()
                : player.getInventory().getItemInOffHand();

        if (rod.getType() != Material.FISHING_ROD) {
            return;
        }

        if (plugin.getConfig().getBoolean("settings.keep-aim", true)) {
            Location eyeLoc = player.getEyeLocation();
            if (targetLoc != null && targetLoc.getWorld() != null && targetLoc.getWorld().equals(eyeLoc.getWorld())) {
                Location lookAt = eyeLoc.clone().setDirection(
                        targetLoc.toVector().subtract(eyeLoc.toVector()).normalize()
                );
                player.setRotation(lookAt.getYaw(), lookAt.getPitch());
            }
        }

        FishHook newHook = player.launchProjectile(FishHook.class);
        if (newHook != null) {
            newHook.setShooter(player);
            if (hand == EquipmentSlot.HAND) {
                player.swingMainHand();
            } else {
                player.swingOffHand();
            }
        }
    }

    private EquipmentSlot getFishingRodHand(Player player) {
        if (player.getInventory().getItemInMainHand().getType() == Material.FISHING_ROD) {
            return EquipmentSlot.HAND;
        }
        if (player.getInventory().getItemInOffHand().getType() == Material.FISHING_ROD) {
            return EquipmentSlot.OFF_HAND;
        }
        return null;
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        cancelPendingTask(uuid);
        enabledPlayers.remove(uuid);
    }
}
