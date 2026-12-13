package pl.districtsmp.data;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import pl.districtsmp.DistrictSMP;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class PlayerDataManager {

    private final DistrictSMP plugin;
    private final File file;
    private final Map<UUID, PlayerData> data = new ConcurrentHashMap<>();

    public PlayerDataManager(DistrictSMP plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "players.yml");
    }

    public void load() {
        data.clear();
        if (!file.exists()) return;
        YamlConfiguration yml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = yml.getConfigurationSection("players");
        if (root == null) return;
        for (String key : root.getKeys(false)) {
            ConfigurationSection s = root.getConfigurationSection(key);
            if (s == null) continue;
            UUID uuid;
            try {
                uuid = UUID.fromString(key);
            } catch (IllegalArgumentException e) {
                continue;
            }
            PlayerData pd = new PlayerData(uuid, s.getString("name", "?"), s.getInt("hearts", plugin.startHearts()));
            pd.kills = s.getInt("kills", 0);
            pd.deaths = s.getInt("deaths", 0);
            pd.district = s.getString("district", null);
            pd.eliminated = s.getBoolean("eliminated", false);
            List<?> list = s.getList("stash");
            if (list != null) {
                for (Object o : list) {
                    if (o instanceof ItemStack it) pd.stash.add(it);
                }
            }
            data.put(uuid, pd);
        }
    }

    public void save() {
        YamlConfiguration yml = new YamlConfiguration();
        for (PlayerData pd : data.values()) {
            String p = "players." + pd.uuid;
            yml.set(p + ".name", pd.name);
            yml.set(p + ".hearts", pd.hearts);
            yml.set(p + ".kills", pd.kills);
            yml.set(p + ".deaths", pd.deaths);
            yml.set(p + ".district", pd.district);
            yml.set(p + ".eliminated", pd.eliminated);
            yml.set(p + ".stash", new ArrayList<>(pd.stash));
        }
        try {
            plugin.getDataFolder().mkdirs();
            yml.save(file);
        } catch (IOException e) {
            plugin.getLogger().severe("Nie udalo sie zapisac players.yml: " + e.getMessage());
        }
    }

    /** Dane gracza; tworzy nowe, jesli gracz wchodzi pierwszy raz. */
    public PlayerData get(Player player) {
        PlayerData pd = data.computeIfAbsent(player.getUniqueId(),
                u -> new PlayerData(u, player.getName(), plugin.startHearts()));
        pd.name = player.getName();
        return pd;
    }

    /** Dane po UUID albo null. Bezpieczne z innego watku. */
    public PlayerData get(UUID uuid) {
        return data.get(uuid);
    }

    public PlayerData findByName(String name) {
        for (PlayerData pd : data.values()) {
            if (pd.name != null && pd.name.equalsIgnoreCase(name)) return pd;
        }
        return null;
    }

    public Collection<PlayerData> all() {
        return data.values();
    }
}
