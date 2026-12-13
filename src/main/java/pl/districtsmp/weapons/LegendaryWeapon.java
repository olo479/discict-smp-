package pl.districtsmp.weapons;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import pl.districtsmp.util.Keys;

import java.util.List;

public enum LegendaryWeapon {

    WLOCZNIA("wlocznia", "Wlocznia Burzy", "#4fc3ff:#e6f7ff", Material.TRIDENT, "storm_spear",
            List.of("Trafienie rzutem przywoluje piorun", "i spowalnia przeciwnika.")),
    MIECZ("miecz", "Miecz Endu", "#b04dff:#3dffd0", Material.NETHERITE_SWORD, "ender_blade",
            List.of("Prawy przycisk: rzut perla Endu", "(raz na minute).")),
    KILOF("kilof", "Kilof Zyl", "#ffb300:#ff5e00", Material.NETHERITE_PICKAXE, "vein_pickaxe",
            List.of("Kopie cala zyle rudy naraz,", "a lup trafia prosto do ekwipunku.")),
    MACE("mace", "Mace Wichru", "#d9f2ff:#7fd8ff", Material.MACE, "wind_mace",
            List.of("Prawy przycisk: wystrzeliwuje", "wind charge."));

    public final String id;
    public final String displayName;
    /** dwa kolory gradientu nazwy */
    public final String gradient;
    public final Material material;
    public final NamespacedKey model;
    public final List<String> lore;

    LegendaryWeapon(String id, String displayName, String gradient, Material material, String model, List<String> lore) {
        this.id = id;
        this.displayName = displayName;
        this.gradient = gradient;
        this.material = material;
        this.model = new NamespacedKey(Keys.NS, model);
        this.lore = lore;
    }

    public static LegendaryWeapon byId(String id) {
        for (LegendaryWeapon w : values()) if (w.id.equalsIgnoreCase(id)) return w;
        return null;
    }

    public String coloredName() {
        return "<gradient:" + gradient + "><bold>" + displayName + "</bold></gradient>";
    }
}
