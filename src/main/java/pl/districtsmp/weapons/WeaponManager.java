package pl.districtsmp.weapons;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import pl.districtsmp.DistrictSMP;
import pl.districtsmp.util.Keys;
import pl.districtsmp.util.Msg;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Pilnuje, zeby kazda legendarna bron istniala w jednym egzemplarzu:
 * kazdy egzemplarz ma swoj numer (UUID), a stare/zduplikowane kopie sa usuwane.
 */
public class WeaponManager {

    private final DistrictSMP plugin;
    /** aktualny, jedyny wazny egzemplarz kazdej broni */
    private final Map<LegendaryWeapon, UUID> instances = new EnumMap<>(LegendaryWeapon.class);
    /** ostatnio widziany wlasciciel */
    private final Map<LegendaryWeapon, String> lastHolder = new EnumMap<>(LegendaryWeapon.class);
    /** cooldown umiejetnosci (wspolny dla broni, nie dla gracza) */
    private final Map<LegendaryWeapon, Long> cooldownUntil = new EnumMap<>(LegendaryWeapon.class);
    /** legendarne przedmioty lezace na ziemi */
    private final Set<Item> droppedItems = new HashSet<>();

    public final WeaponRecipes recipes;

    public WeaponManager(DistrictSMP plugin) {
        this.plugin = plugin;
        this.recipes = new WeaponRecipes(plugin);
    }

    /** Uniewaznia bron (np. zgubiona) - znowu mozna ja wykraftowac albo dac. */
    public void reset(LegendaryWeapon w) {
        instances.remove(w);
        lastHolder.remove(w);
    }

    // ---------- zapis ----------

    public void load(YamlConfiguration yml) {
        instances.clear();
        lastHolder.clear();
        ConfigurationSection s = yml.getConfigurationSection("weapons");
        if (s == null) return;
        for (LegendaryWeapon w : LegendaryWeapon.values()) {
            String inst = s.getString(w.id + ".instance");
            if (inst != null) {
                try {
                    instances.put(w, UUID.fromString(inst));
                } catch (IllegalArgumentException ignored) { }
            }
            String holder = s.getString(w.id + ".holder");
            if (holder != null) lastHolder.put(w, holder);
        }
    }

    public void save(YamlConfiguration yml) {
        for (LegendaryWeapon w : LegendaryWeapon.values()) {
            UUID inst = instances.get(w);
            yml.set("weapons." + w.id + ".instance", inst == null ? null : inst.toString());
            yml.set("weapons." + w.id + ".holder", lastHolder.get(w));
        }
    }

    // ---------- przedmioty ----------

    public ItemStack create(LegendaryWeapon w) {
        UUID inst = UUID.randomUUID();
        instances.put(w, inst);
        ItemStack item = new ItemStack(w.material);
        item.editMeta(meta -> {
            meta.displayName(Msg.c("<!italic>" + w.coloredName()));
            List<net.kyori.adventure.text.Component> lore = new ArrayList<>();
            lore.add(Msg.c("<!italic><gold>✦ Legendarna bron ✦"));
            for (String line : w.lore) lore.add(Msg.c("<!italic><gray>" + line));
            lore.add(Msg.c("<!italic><dark_gray>Jedyny egzemplarz na serwerze"));
            meta.lore(lore);
            meta.setUnbreakable(true);
            meta.setItemModel(w.model);
            PersistentDataContainer pdc = meta.getPersistentDataContainer();
            pdc.set(Keys.WEAPON_ID, PersistentDataType.STRING, w.id);
            pdc.set(Keys.WEAPON_INSTANCE, PersistentDataType.STRING, inst.toString());
            ConfigurationSection ench = plugin.getConfig().getConfigurationSection("weapons." + w.id + ".enchantments");
            if (ench != null) {
                for (String key : ench.getKeys(false)) {
                    Enchantment e = Registry.ENCHANTMENT.get(NamespacedKey.minecraft(key.toLowerCase()));
                    if (e != null) meta.addEnchant(e, ench.getInt(key), true);
                    else plugin.getLogger().warning("Nieznane zaklecie w configu: " + key);
                }
            }
            if (w == LegendaryWeapon.WLOCZNIA) {
                double reach = plugin.getConfig().getDouble("weapons.wlocznia.reach-bonus", 2.0);
                double speed = plugin.getConfig().getDouble("weapons.wlocznia.attack-speed-bonus", 0.4);
                // wlasne atrybuty zastepuja domyslne, wiec dodajemy tez bazowe obrazenia/szybkosc trojzebu (8 / -2.9)
                meta.addAttributeModifier(Attribute.ATTACK_DAMAGE, new AttributeModifier(
                        NamespacedKey.minecraft("base_attack_damage"), 8.0, AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));
                meta.addAttributeModifier(Attribute.ATTACK_SPEED, new AttributeModifier(
                        NamespacedKey.minecraft("base_attack_speed"), -2.9 + speed, AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));
                if (reach > 0) {
                    meta.addAttributeModifier(Attribute.ENTITY_INTERACTION_RANGE, new AttributeModifier(
                            new NamespacedKey(plugin, "spear_reach"), reach, AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));
                }
            }
        });
        return item;
    }

    /** Ktora to legendarna bron (albo null). Nie sprawdza, czy egzemplarz jest wazny. */
    public static LegendaryWeapon typeOf(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) return null;
        String id = item.getItemMeta().getPersistentDataContainer().get(Keys.WEAPON_ID, PersistentDataType.STRING);
        return id == null ? null : LegendaryWeapon.byId(id);
    }

    public static boolean isLegendary(ItemStack item) {
        return typeOf(item) != null;
    }

    /** Czy to aktualny, wazny egzemplarz (nie stara kopia / duplikat). */
    public boolean isValid(ItemStack item) {
        LegendaryWeapon w = typeOf(item);
        if (w == null) return false;
        String inst = item.getItemMeta().getPersistentDataContainer().get(Keys.WEAPON_INSTANCE, PersistentDataType.STRING);
        UUID current = instances.get(w);
        return current != null && current.toString().equals(inst);
    }

    /** Wazna bron danego typu w glownej rece gracza albo null. */
    public ItemStack heldValid(Player p, LegendaryWeapon type) {
        ItemStack hand = p.getInventory().getItemInMainHand();
        return typeOf(hand) == type && isValid(hand) ? hand : null;
    }

    public boolean isIssued(LegendaryWeapon w) {
        return instances.containsKey(w);
    }

    public String lastHolder(LegendaryWeapon w) {
        return lastHolder.getOrDefault(w, "-");
    }

    public void setLastHolder(LegendaryWeapon w, String name) {
        lastHolder.put(w, name);
    }

    // ---------- cooldowny ----------

    public double cooldownSeconds(LegendaryWeapon w) {
        return plugin.getConfig().getDouble("weapons." + w.id + ".cooldown-seconds", 0);
    }

    /** Pozostale sekundy cooldownu (0 = gotowe). */
    public double remaining(LegendaryWeapon w) {
        long until = cooldownUntil.getOrDefault(w, 0L);
        return Math.max(0, (until - System.currentTimeMillis()) / 1000.0);
    }

    public void startCooldown(LegendaryWeapon w) {
        cooldownUntil.put(w, System.currentTimeMillis() + (long) (cooldownSeconds(w) * 1000));
    }

    // ---------- bron na ziemi ----------

    public void trackDropped(Item item) {
        item.setInvulnerable(true);
        item.setUnlimitedLifetime(true);
        item.setGlowing(true);
        droppedItems.add(item);
    }

    // ---------- zadania ----------

    public void startTasks() {
        recipes.register();
        for (Player p : Bukkit.getOnlinePlayers()) recipes.discover(p);
        // co 5 s: usuwanie duplikatow i starych kopii + zapamietanie wlasciciela
        Bukkit.getScheduler().runTaskTimer(plugin, this::scanPlayers, 100L, 100L);

        // co 0,5 s: pasek akcji z cooldownem + ratowanie broni z pustki
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                ItemStack hand = p.getInventory().getItemInMainHand();
                LegendaryWeapon w = typeOf(hand);
                if (w == null || w == LegendaryWeapon.KILOF || !isValid(hand)) continue;
                double rem = remaining(w);
                if (rem <= 0) {
                    p.sendActionBar(Msg.c(w.coloredName() + " <green>- gotowa"));
                } else {
                    p.sendActionBar(Msg.c(w.coloredName() + " <red>- " + String.format("%.1f", rem) + " s"));
                }
            }
            droppedItems.removeIf(item -> !item.isValid());
            for (Item item : droppedItems) {
                Location loc = item.getLocation();
                if (loc.getY() < item.getWorld().getMinHeight()) {
                    item.setVelocity(new org.bukkit.util.Vector(0, 0, 0));
                    item.teleport(item.getWorld().getSpawnLocation().add(0.5, 1, 0.5));
                    Msg.broadcast("Legendarna bron wpadla w pustke i pojawila sie na spawnie!");
                }
            }
        }, 10L, 10L);
    }

    private void scanPlayers() {
        Map<LegendaryWeapon, Boolean> seen = new EnumMap<>(LegendaryWeapon.class);
        for (Player p : Bukkit.getOnlinePlayers()) {
            scanInventory(p, p.getInventory(), seen);
            scanInventory(p, p.getEnderChest(), seen);
        }
    }

    private void scanInventory(Player owner, Inventory inv, Map<LegendaryWeapon, Boolean> seen) {
        ItemStack[] contents = inv.getContents();
        boolean changed = false;
        for (int i = 0; i < contents.length; i++) {
            LegendaryWeapon w = typeOf(contents[i]);
            if (w == null) continue;
            if (!isValid(contents[i]) || seen.containsKey(w)) {
                contents[i] = null;
                changed = true;
                plugin.getLogger().warning("Usunieto nieprawidlowa kopie broni " + w.id + " u gracza " + owner.getName());
                for (Player admin : Bukkit.getOnlinePlayers()) {
                    if (admin.hasPermission("districtsmp.admin")) {
                        Msg.send(admin, "<red>Usunieto kopie/duplikat broni " + w.displayName + " u " + Msg.esc(owner.getName()));
                    }
                }
                continue;
            }
            seen.put(w, true);
            lastHolder.put(w, owner.getName());
        }
        if (changed) inv.setContents(contents);
    }
}
