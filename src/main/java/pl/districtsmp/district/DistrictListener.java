package pl.districtsmp.district;

import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import pl.districtsmp.DistrictSMP;

/** Brak obrazen miedzy czlonkami dystryktu + tagi przy wejsciu. */
public class DistrictListener implements Listener {

    private final DistrictSMP plugin;

    public DistrictListener(DistrictSMP plugin) {
        this.plugin = plugin;
    }

    /** Gracz odpowiedzialny za obrazenia (bezposrednio albo przez pocisk). */
    public static Player attackerOf(Entity damager) {
        if (damager instanceof Player p) return p;
        if (damager instanceof Projectile proj && proj.getShooter() instanceof Player p) return p;
        return null;
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent e) {
        if (plugin.getConfig().getBoolean("districts.friendly-fire", false)) return;
        if (!(e.getEntity() instanceof Player victim)) return;
        Player attacker = attackerOf(e.getDamager());
        if (attacker == null || attacker.equals(victim)) return;
        if (plugin.districts().sameDistrict(attacker.getUniqueId(), victim.getUniqueId())) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        plugin.districts().updatePlayerTeam(e.getPlayer());
    }
}
