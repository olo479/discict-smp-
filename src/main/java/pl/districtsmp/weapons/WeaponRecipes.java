package pl.districtsmp.weapons;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import pl.districtsmp.DistrictSMP;
import pl.districtsmp.util.Msg;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Craftingi legendarnych broni. Kazda bron mozna wykraftowac tylko raz -
 * dopoki istnieje, receptura jest zablokowana.
 */
public class WeaponRecipes {

    private final DistrictSMP plugin;
    private final Map<LegendaryWeapon, NamespacedKey> keys = new EnumMap<>(LegendaryWeapon.class);

    public WeaponRecipes(DistrictSMP plugin) {
        this.plugin = plugin;
    }

    public void register() {
        // Wlocznia Burzy
        add(LegendaryWeapon.WLOCZNIA, new String[]{"DHD", "LTL", "DND"},
                'D', Material.DIAMOND_BLOCK, 'H', Material.HEART_OF_THE_SEA, 'L', Material.LIGHTNING_ROD,
                'T', Material.TRIDENT, 'N', Material.NETHERITE_INGOT);
        // Miecz Endu
        add(LegendaryWeapon.MIECZ, new String[]{"SES", "EWE", "SNS"},
                'S', Material.SHULKER_SHELL, 'E', Material.ENDER_EYE, 'W', Material.NETHERITE_SWORD,
                'N', Material.NETHER_STAR);
        // Kilof Zyl
        add(LegendaryWeapon.KILOF, new String[]{"GDG", "EPE", "GNG"},
                'G', Material.GOLD_BLOCK, 'D', Material.DIAMOND_BLOCK, 'E', Material.EMERALD_BLOCK,
                'P', Material.NETHERITE_PICKAXE, 'N', Material.NETHERITE_INGOT);
        // Mace Wichru
        add(LegendaryWeapon.MACE, new String[]{"BCB", "CMC", "BNB"},
                'B', Material.BREEZE_ROD, 'C', Material.WIND_CHARGE, 'M', Material.MACE,
                'N', Material.NETHERITE_INGOT);
    }

    private void add(LegendaryWeapon w, String[] shape, Object... ingredients) {
        NamespacedKey key = new NamespacedKey(plugin, "legend_" + w.id);
        Bukkit.removeRecipe(key);
        ShapedRecipe recipe = new ShapedRecipe(key, preview(w));
        recipe.shape(shape);
        for (int i = 0; i < ingredients.length; i += 2) {
            recipe.setIngredient((Character) ingredients[i], (Material) ingredients[i + 1]);
        }
        Bukkit.addRecipe(recipe);
        keys.put(w, key);
    }

    /** Podglad wyniku w stole rzemieslniczym (prawdziwy egzemplarz powstaje przy odebraniu). */
    public static ItemStack preview(LegendaryWeapon w) {
        ItemStack item = new ItemStack(w.material);
        item.editMeta(meta -> {
            meta.displayName(Msg.c("<!italic>" + w.coloredName()));
            List<net.kyori.adventure.text.Component> lore = new ArrayList<>();
            lore.add(Msg.c("<!italic><gold>✦ Legendarna bron ✦"));
            for (String line : w.lore) lore.add(Msg.c("<!italic><gray>" + line));
            meta.lore(lore);
            meta.setItemModel(w.model);
        });
        return item;
    }

    /** Ktorej broni dotyczy receptura (albo null). */
    public LegendaryWeapon byKey(NamespacedKey key) {
        for (Map.Entry<LegendaryWeapon, NamespacedKey> e : keys.entrySet()) {
            if (e.getValue().equals(key)) return e.getKey();
        }
        return null;
    }

    /** Odblokowuje receptury w ksiazce receptur gracza. */
    public void discover(Player p) {
        p.discoverRecipes(new ArrayList<>(keys.values()));
    }

    public static String recipeText(LegendaryWeapon w) {
        return switch (w) {
            case WLOCZNIA -> "Trojzab + Serce Morza + 2 piorunochrony + 4 bloki diamentu + sztabka netherytu";
            case MIECZ -> "Netherytowy miecz + Gwiazda Netheru + 3 oczy Endu + 4 skorupy shulkera";
            case KILOF -> "Netherytowy kilof + blok diamentu + 2 bloki szmaragdu + 4 bloki zlota + sztabka netherytu";
            case MACE -> "Mace + 3 wind charge + 4 rozdzki breeze + sztabka netherytu";
        };
    }
}
