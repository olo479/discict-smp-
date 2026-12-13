package pl.districtsmp.util;

import org.bukkit.NamespacedKey;
import org.bukkit.plugin.Plugin;

/** Klucze danych zapisywanych na przedmiotach oraz modele z resource packa. */
public final class Keys {

    /** Namespace resource packa: assets/districtsmp/... */
    public static final String NS = "districtsmp";

    public static NamespacedKey KING_GEAR;
    public static NamespacedKey WEAPON_ID;
    public static NamespacedKey WEAPON_INSTANCE;

    public static final NamespacedKey CROWN_MODEL = new NamespacedKey(NS, "crown");

    private Keys() {}

    public static void init(Plugin plugin) {
        KING_GEAR = new NamespacedKey(plugin, "king_gear");
        WEAPON_ID = new NamespacedKey(plugin, "weapon_id");
        WEAPON_INSTANCE = new NamespacedKey(plugin, "weapon_instance");
    }
}
