package pl.districtsmp.district;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;
import pl.districtsmp.DistrictSMP;
import pl.districtsmp.data.PlayerData;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class DistrictManager {

    private static final String TEAM_PREFIX = "dsmp_";

    private final DistrictSMP plugin;
    private final File file;
    private final Map<String, District> districts = new LinkedHashMap<>();
    /** zaproszony gracz -> (id dystryktu -> czas wygasniecia) */
    private final Map<UUID, Map<String, Long>> invites = new HashMap<>();

    public DistrictManager(DistrictSMP plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "districts.yml");
    }

    // ---------- zapis / odczyt ----------

    public void load() {
        districts.clear();
        if (!file.exists()) return;
        YamlConfiguration yml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = yml.getConfigurationSection("districts");
        if (root == null) return;
        for (String key : root.getKeys(false)) {
            ConfigurationSection s = root.getConfigurationSection(key);
            if (s == null) continue;
            try {
                UUID leader = UUID.fromString(s.getString("leader", ""));
                District d = new District(s.getString("name", key), leader);
                for (String m : s.getStringList("members")) d.members.add(UUID.fromString(m));
                NamedTextColor color = NamedTextColor.NAMES.value(s.getString("color", "aqua"));
                if (color != null) d.color = color;
                districts.put(d.id, d);
            } catch (IllegalArgumentException e) {
                plugin.getLogger().warning("Pomijam uszkodzony dystrykt: " + key);
            }
        }
    }

    public void save() {
        YamlConfiguration yml = new YamlConfiguration();
        for (District d : districts.values()) {
            String p = "districts." + d.id;
            yml.set(p + ".name", d.name);
            yml.set(p + ".leader", d.leader.toString());
            List<String> members = new ArrayList<>();
            for (UUID u : d.members) members.add(u.toString());
            yml.set(p + ".members", members);
            yml.set(p + ".color", NamedTextColor.NAMES.key(d.color));
        }
        try {
            plugin.getDataFolder().mkdirs();
            yml.save(file);
        } catch (IOException e) {
            plugin.getLogger().severe("Nie udalo sie zapisac districts.yml: " + e.getMessage());
        }
    }

    // ---------- logika ----------

    public District get(String name) {
        return name == null ? null : districts.get(name.toLowerCase());
    }

    public Collection<District> all() {
        return districts.values();
    }

    public District of(UUID player) {
        PlayerData pd = plugin.players().get(player);
        if (pd == null || pd.district == null) return null;
        District d = districts.get(pd.district);
        if (d == null || !d.members.contains(player)) {
            pd.district = null; // nieaktualny wpis
            return null;
        }
        return d;
    }

    public boolean sameDistrict(UUID a, UUID b) {
        District da = of(a);
        return da != null && da.members.contains(b);
    }

    public District create(Player leader, String name) {
        District d = new District(name, leader.getUniqueId());
        districts.put(d.id, d);
        plugin.players().get(leader).district = d.id;
        invites.remove(leader.getUniqueId());
        updateTeam(d);
        save();
        return d;
    }

    public void addMember(District d, Player player) {
        d.members.add(player.getUniqueId());
        plugin.players().get(player).district = d.id;
        invites.remove(player.getUniqueId());
        updateTeam(d);
        save();
    }

    public void removeMember(District d, UUID player) {
        d.members.remove(player);
        PlayerData pd = plugin.players().get(player);
        if (pd != null) {
            pd.district = null;
            removeFromTeams(pd.name);
        }
        updateTeam(d);
        save();
    }

    public void delete(District d) {
        for (UUID u : new ArrayList<>(d.members)) {
            PlayerData pd = plugin.players().get(u);
            if (pd != null) pd.district = null;
        }
        districts.remove(d.id);
        Team t = board().getTeam(TEAM_PREFIX + d.id);
        if (t != null) t.unregister();
        for (Map<String, Long> m : invites.values()) m.remove(d.id);
        save();
    }

    // ---------- zaproszenia ----------

    public void invite(UUID player, District d) {
        long expire = System.currentTimeMillis()
                + plugin.getConfig().getLong("districts.invite-expire-seconds", 120) * 1000L;
        invites.computeIfAbsent(player, k -> new HashMap<>()).put(d.id, expire);
    }

    /** Aktualne zaproszenia gracza (id dystryktow). */
    public List<String> invitesOf(UUID player) {
        Map<String, Long> m = invites.get(player);
        List<String> out = new ArrayList<>();
        if (m == null) return out;
        long now = System.currentTimeMillis();
        m.entrySet().removeIf(e -> e.getValue() < now || !districts.containsKey(e.getKey()));
        out.addAll(m.keySet());
        return out;
    }

    public void clearInvite(UUID player, String districtId) {
        Map<String, Long> m = invites.get(player);
        if (m != null) m.remove(districtId);
    }

    // ---------- tagi przy nickach (scoreboard teams) ----------

    private Scoreboard board() {
        return Bukkit.getScoreboardManager().getMainScoreboard();
    }

    /** Tworzy/odswieza druzyne scoreboardu dla dystryktu: tag w TAB i nad glowa, kolor nicku. */
    public void updateTeam(District d) {
        Scoreboard sb = board();
        Team t = sb.getTeam(TEAM_PREFIX + d.id);
        if (t == null) t = sb.registerNewTeam(TEAM_PREFIX + d.id);
        t.prefix(Component.text("[" + d.name + "] ", d.color));
        t.color(d.color);
        t.setCanSeeFriendlyInvisibles(true);
        t.setAllowFriendlyFire(plugin.getConfig().getBoolean("districts.friendly-fire", false));
        for (UUID u : d.members) {
            PlayerData pd = plugin.players().get(u);
            if (pd != null && pd.name != null && !t.hasEntry(pd.name)) {
                removeFromTeams(pd.name);
                t.addEntry(pd.name);
            }
        }
        // usun z druzyny osoby, ktore juz nie sa czlonkami
        for (String entry : new ArrayList<>(t.getEntries())) {
            PlayerData pd = plugin.players().findByName(entry);
            if (pd == null || !d.members.contains(pd.uuid)) t.removeEntry(entry);
        }
    }

    private void removeFromTeams(String name) {
        if (name == null) return;
        for (Team t : board().getTeams()) {
            if (t.getName().startsWith(TEAM_PREFIX) && t.hasEntry(name)) t.removeEntry(name);
        }
    }

    public void updatePlayerTeam(Player p) {
        District d = of(p.getUniqueId());
        if (d == null) {
            removeFromTeams(p.getName());
        } else {
            updateTeam(d);
        }
    }

    /** Przy starcie: usuwa stare druzyny i tworzy aktualne. */
    public void rebuildTeams() {
        for (Team t : new ArrayList<>(board().getTeams())) {
            if (t.getName().startsWith(TEAM_PREFIX) && !districts.containsKey(t.getName().substring(TEAM_PREFIX.length()))) {
                t.unregister();
            }
        }
        for (District d : districts.values()) updateTeam(d);
    }
}
