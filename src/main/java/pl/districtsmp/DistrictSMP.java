package pl.districtsmp;

import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import pl.districtsmp.admin.AdminCommand;
import pl.districtsmp.data.PlayerDataManager;
import pl.districtsmp.district.DistrictChatCommand;
import pl.districtsmp.district.DistrictCommand;
import pl.districtsmp.district.DistrictListener;
import pl.districtsmp.district.DistrictManager;
import pl.districtsmp.king.KingListener;
import pl.districtsmp.king.KingManager;
import pl.districtsmp.lifesteal.LifestealListener;
import pl.districtsmp.lifesteal.LifestealManager;
import pl.districtsmp.lifesteal.StatsCommand;
import pl.districtsmp.util.Keys;
import pl.districtsmp.weapons.WeaponListener;
import pl.districtsmp.weapons.WeaponManager;

public final class DistrictSMP extends JavaPlugin {

    private PlayerDataManager players;
    private DistrictManager districts;
    private LifestealManager lifesteal;
    private KingManager king;
    private WeaponManager weapons;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        Keys.init(this);

        players = new PlayerDataManager(this);
        players.load();
        districts = new DistrictManager(this);
        districts.load();
        lifesteal = new LifestealManager(this);
        king = new KingManager(this);
        weapons = new WeaponManager(this);
        loadStateFile();

        var pm = getServer().getPluginManager();
        pm.registerEvents(new DistrictListener(this), this);
        pm.registerEvents(new LifestealListener(this), this);
        pm.registerEvents(new KingListener(this), this);
        pm.registerEvents(new WeaponListener(this), this);

        register("dystrykt", new DistrictCommand(this));
        register("dc", new DistrictChatCommand(this));
        StatsCommand stats = new StatsCommand(this);
        register("kills", stats);
        register("topkills", stats);
        register("king", stats);
        register("serca", stats);
        register("legendy", stats);
        register("smpadmin", new AdminCommand(this));

        districts.rebuildTeams();
        king.startTask();
        weapons.startTasks();

        // Autozapis co 5 minut
        Bukkit.getScheduler().runTaskTimer(this, this::saveAll, 20L * 300, 20L * 300);

        // Obsluga /reload lub wgrania pluginu przy graczach online
        for (Player p : Bukkit.getOnlinePlayers()) {
            players.get(p);
            lifesteal.applyHearts(p);
            districts.updatePlayerTeam(p);
        }
        getLogger().info("DistrictSMP wlaczony!");
    }

    @Override
    public void onDisable() {
        if (players != null) saveAll();
    }

    private void register(String name, TabExecutor executor) {
        PluginCommand cmd = getCommand(name);
        if (cmd == null) {
            getLogger().warning("Brak komendy w plugin.yml: " + name);
            return;
        }
        cmd.setExecutor(executor);
        cmd.setTabCompleter(executor);
    }

    // ---- stan globalny (krol + bronie) w data.yml ----

    private void loadStateFile() {
        var file = new java.io.File(getDataFolder(), "data.yml");
        var yml = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(file);
        king.load(yml);
        weapons.load(yml);
    }

    private void saveStateFile() {
        var file = new java.io.File(getDataFolder(), "data.yml");
        var yml = new org.bukkit.configuration.file.YamlConfiguration();
        king.save(yml);
        weapons.save(yml);
        try {
            getDataFolder().mkdirs();
            yml.save(file);
        } catch (java.io.IOException e) {
            getLogger().severe("Nie udalo sie zapisac data.yml: " + e.getMessage());
        }
    }

    public void saveAll() {
        players.save();
        districts.save();
        saveStateFile();
    }

    // ---- skroty do configu ----

    public int startHearts() {
        return Math.max(1, getConfig().getInt("lifesteal.start-hearts", 10));
    }

    public int maxHearts() {
        return Math.max(1, getConfig().getInt("lifesteal.max-hearts", 20));
    }

    // ---- gettery ----

    public PlayerDataManager players() { return players; }
    public DistrictManager districts() { return districts; }
    public LifestealManager lifesteal() { return lifesteal; }
    public KingManager king() { return king; }
    public WeaponManager weapons() { return weapons; }
}
