package pl.districtsmp.lifesteal;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import pl.districtsmp.DistrictSMP;
import pl.districtsmp.data.PlayerData;
import pl.districtsmp.util.Msg;

public class LifestealManager {

    private final DistrictSMP plugin;

    public LifestealManager(DistrictSMP plugin) {
        this.plugin = plugin;
    }

    public boolean banMode() {
        return !"SPECTATOR".equalsIgnoreCase(plugin.getConfig().getString("lifesteal.elimination-mode", "BAN"));
    }

    /** Ustawia maksymalne zdrowie gracza zgodnie z liczba serc. */
    public void applyHearts(Player p) {
        PlayerData pd = plugin.players().get(p);
        int hearts = Math.max(1, Math.min(pd.hearts, plugin.maxHearts()));
        AttributeInstance attr = p.getAttribute(Attribute.MAX_HEALTH);
        if (attr == null) return;
        attr.setBaseValue(hearts * 2.0);
        if (p.getHealth() > attr.getValue()) p.setHealth(attr.getValue());
    }

    /** Ustawia serca (np. komenda admina). */
    public void setHearts(PlayerData pd, int hearts) {
        pd.hearts = Math.max(0, Math.min(hearts, plugin.maxHearts()));
        Player p = Bukkit.getPlayer(pd.uuid);
        if (pd.hearts <= 0) {
            eliminate(pd);
        } else if (p != null) {
            applyHearts(p);
        }
    }

    /** Gracz stracil wszystkie serca. */
    public void eliminate(PlayerData pd) {
        pd.hearts = 0;
        pd.eliminated = true;
        Msg.broadcast("<dark_red><bold>☠ " + Msg.esc(pd.name) + " stracil wszystkie serca i odpada z SMP!");
        plugin.king().recalculate(null);
        Player p = Bukkit.getPlayer(pd.uuid);
        if (p == null) return;
        // chwila opoznienia, zeby smierc sie dokonczyla
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            Player online = Bukkit.getPlayer(pd.uuid);
            if (online == null || !pd.eliminated) return;
            if (banMode()) {
                online.kick(Msg.c(eliminatedMessage()));
            } else {
                online.setGameMode(GameMode.SPECTATOR);
            }
        }, 20L);
    }

    public void revive(PlayerData pd) {
        pd.eliminated = false;
        pd.hearts = Math.max(1, Math.min(plugin.getConfig().getInt("lifesteal.revive-hearts", 3), plugin.maxHearts()));
        Player p = Bukkit.getPlayer(pd.uuid);
        if (p != null) {
            if (p.getGameMode() == GameMode.SPECTATOR) {
                p.setGameMode(GameMode.SURVIVAL);
                p.teleport(p.getWorld().getSpawnLocation());
            }
            applyHearts(p);
            p.setHealth(pd.hearts * 2.0);
            Msg.send(p, "<green>Zostales wskrzeszony z " + pd.hearts + " sercami!");
        }
        Msg.broadcast("<green>" + Msg.esc(pd.name) + " zostal wskrzeszony!");
        plugin.king().recalculate(null);
    }

    public String eliminatedMessage() {
        return "<dark_red><bold>Straciles wszystkie serca!</bold>\n<gray>Odpadasz z SMP do czasu wskrzeszenia przez administracje.";
    }
}
