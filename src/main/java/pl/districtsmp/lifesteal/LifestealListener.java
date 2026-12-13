package pl.districtsmp.lifesteal;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import pl.districtsmp.DistrictSMP;
import pl.districtsmp.data.PlayerData;
import pl.districtsmp.util.Msg;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class LifestealListener implements Listener {

    private final DistrictSMP plugin;
    /** "zabojca:ofiara" -> czas ostatniego zabojstwa (ochrona przed farmieniem) */
    private final Map<String, Long> lastKill = new HashMap<>();

    public LifestealListener(DistrictSMP plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onPreLogin(AsyncPlayerPreLoginEvent e) {
        PlayerData pd = plugin.players().get(e.getUniqueId());
        if (pd != null && pd.eliminated && plugin.lifesteal().banMode()) {
            e.disallow(AsyncPlayerPreLoginEvent.Result.KICK_BANNED, Msg.c(plugin.lifesteal().eliminatedMessage()));
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        PlayerData pd = plugin.players().get(p);
        if (pd.eliminated && !plugin.lifesteal().banMode()) {
            p.setGameMode(GameMode.SPECTATOR);
            return;
        }
        plugin.lifesteal().applyHearts(p);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        plugin.players().save();
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(PlayerDeathEvent e) {
        Player victim = e.getPlayer();
        PlayerData vd = plugin.players().get(victim);
        vd.deaths++;
        Player killer = victim.getKiller();
        boolean pvp = killer != null && !killer.equals(victim);

        dropHead(e, victim, pvp);

        if (pvp) {
            PlayerData kd = plugin.players().get(killer);
            long cooldownMs = plugin.getConfig().getLong("lifesteal.anti-farm-minutes", 10) * 60_000L;
            String key = killer.getUniqueId() + ":" + victim.getUniqueId();
            long now = System.currentTimeMillis();
            Long last = lastKill.get(key);
            if (cooldownMs > 0 && last != null && now - last < cooldownMs) {
                Msg.send(killer, "<gray>Zabiles tego gracza niedawno - tym razem bez serca i bez punktu do rankingu.");
                return;
            }
            lastKill.put(key, now);

            kd.kills++;
            int max = plugin.maxHearts();
            if (kd.hearts < max) {
                kd.hearts++;
                plugin.lifesteal().applyHearts(killer);
            } else {
                Msg.send(killer, "<gray>Masz juz maksymalna liczbe serc (" + max + ").");
            }
            vd.hearts--;
            Msg.broadcast("<white>" + Msg.esc(killer.getName()) + "</white> ukradl serce graczowi <white>"
                    + Msg.esc(victim.getName()) + "</white>! <red>❤ " + kd.hearts + "</red> <gray>/</gray> <red>❤ " + Math.max(0, vd.hearts));
            plugin.king().recalculate(killer.getUniqueId());
        } else if (plugin.getConfig().getBoolean("lifesteal.lose-heart-on-natural-death", false)) {
            vd.hearts--;
            Msg.send(victim, "<red>Straciles serce! Zostalo: ❤ " + Math.max(0, vd.hearts));
        }

        if (vd.hearts <= 0) {
            plugin.lifesteal().eliminate(vd);
        }
    }

    /** Glowa gracza wypada po smierci. */
    private void dropHead(PlayerDeathEvent e, Player victim, boolean pvp) {
        String mode = plugin.getConfig().getString("heads.drop", "PVP");
        if ("OFF".equalsIgnoreCase(mode)) return;
        if (!pvp && !"ALWAYS".equalsIgnoreCase(mode)) return;
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        if (head.getItemMeta() instanceof SkullMeta meta) {
            meta.setOwningPlayer(victim);
            meta.displayName(Msg.c("<!italic><yellow>Glowa gracza " + Msg.esc(victim.getName())));
            Player killer = victim.getKiller();
            if (pvp && killer != null) {
                meta.lore(List.of(Msg.c("<!italic><gray>Zabity przez " + Msg.esc(killer.getName()))));
            }
            head.setItemMeta(meta);
        }
        e.getDrops().add(head);
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!p.isOnline()) return;
            PlayerData pd = plugin.players().get(p);
            if (pd.eliminated) {
                if (!plugin.lifesteal().banMode()) p.setGameMode(GameMode.SPECTATOR);
                return;
            }
            plugin.lifesteal().applyHearts(p);
            p.setHealth(Math.max(1.0, Math.min(p.getHealth(), pd.hearts * 2.0)));
        });
    }
}
