package pl.districtsmp.data;

import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Dane jednego gracza zapisywane w players.yml. */
public class PlayerData {

    public final UUID uuid;
    public String name;
    public int hearts;
    public int kills;
    public int deaths;
    /** id dystryktu (male litery) albo null */
    public String district;
    public boolean eliminated;
    /** Wlasna zbroja gracza schowana na czas bycia Krolem. */
    public final List<ItemStack> stash = new ArrayList<>();

    public PlayerData(UUID uuid, String name, int hearts) {
        this.uuid = uuid;
        this.name = name;
        this.hearts = hearts;
    }
}
