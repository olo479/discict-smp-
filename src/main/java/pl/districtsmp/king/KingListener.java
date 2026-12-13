package pl.districtsmp.king;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import pl.districtsmp.DistrictSMP;

import static pl.districtsmp.king.KingManager.isKingGear;

/** Ochrona krolewskiej zbroi przed zdjeciem, wyrzuceniem i wypadnieciem. */
public class KingListener implements Listener {

    private final DistrictSMP plugin;

    public KingListener(DistrictSMP plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> { if (p.isOnline()) plugin.king().sync(p); }, 10L);
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> { if (p.isOnline()) plugin.king().sync(p); }, 2L);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDeath(PlayerDeathEvent e) {
        // korona nie wypada - wroci po odrodzeniu, jesli gracz nadal jest Krolem
        e.getDrops().removeIf(KingManager::isKingGear);
        e.getItemsToKeep().removeIf(KingManager::isKingGear);
    }

    @EventHandler(ignoreCancelled = true)
    public void onClick(InventoryClickEvent e) {
        if (isKingGear(e.getCurrentItem()) || isKingGear(e.getCursor())) {
            e.setCancelled(true);
            return;
        }
        if (e.getClick() == ClickType.NUMBER_KEY && e.getWhoClicked() instanceof Player p) {
            int hotbar = e.getHotbarButton();
            if (hotbar >= 0 && isKingGear(p.getInventory().getItem(hotbar))) e.setCancelled(true);
        }
        if (e.getClick() == ClickType.SWAP_OFFHAND && e.getWhoClicked() instanceof Player p
                && isKingGear(p.getInventory().getItemInOffHand())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrag(InventoryDragEvent e) {
        if (isKingGear(e.getOldCursor())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) {
        if (isKingGear(e.getItemDrop().getItemStack())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        if (isKingGear(e.getMainHandItem()) || isKingGear(e.getOffHandItem())) e.setCancelled(true);
    }
}
