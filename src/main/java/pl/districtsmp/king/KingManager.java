package pl.districtsmp.king;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.components.EquippableComponent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import pl.districtsmp.DistrictSMP;
import pl.districtsmp.data.PlayerData;
import pl.districtsmp.util.Keys;
import pl.districtsmp.util.Msg;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Korona Zabojstw: gracz z najwieksza liczba zabojstw dostaje krolewska zbroje
 * (korona z wlasna tekstura + netherytowe czesci) i Sile I.
 */
public class KingManager {

    private final DistrictSMP plugin;
    private UUID king;

    public KingManager(DistrictSMP plugin) {
        this.plugin = plugin;
    }

    public void load(YamlConfiguration yml) {
        String s = yml.getString("king");
        try {
            king = s == null ? null : UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            king = null;
        }
    }

    public void save(YamlConfiguration yml) {
        yml.set("king", king == null ? null : king.toString());
    }

    public UUID getKing() {
        return king;
    }

    public boolean isKing(UUID uuid) {
        return uuid != null && uuid.equals(king);
    }

    /**
     * Sprawdza, kto powinien byc Krolem. Przy remisie obecny Krol zostaje.
     * @param hint gracz, ktory wlasnie zdobyl zabojstwo (wygrywa remis, gdy nie ma Krola)
     */
    public void recalculate(UUID hint) {
        int minKills = Math.max(1, plugin.getConfig().getInt("king.min-kills", 1));
        int best = 0;
        for (PlayerData pd : plugin.players().all()) {
            if (!pd.eliminated) best = Math.max(best, pd.kills);
        }

        UUID newKing = null;
        if (best >= minKills) {
            PlayerData current = king == null ? null : plugin.players().get(king);
            PlayerData hinted = hint == null ? null : plugin.players().get(hint);
            if (current != null && !current.eliminated && current.kills == best) {
                newKing = king;
            } else if (hinted != null && !hinted.eliminated && hinted.kills == best) {
                newKing = hint;
            } else {
                for (PlayerData pd : plugin.players().all()) {
                    if (!pd.eliminated && pd.kills == best) { newKing = pd.uuid; break; }
                }
            }
        }
        if (newKing == null ? king == null : newKing.equals(king)) return;

        UUID old = king;
        king = newKing;
        if (old != null) {
            Player p = Bukkit.getPlayer(old);
            if (p != null) sync(p);
        }
        if (newKing != null) {
            PlayerData pd = plugin.players().get(newKing);
            Msg.broadcast("<gold><bold>♛ NOWY KROL SMP: <yellow>" + Msg.esc(pd.name) + "</yellow> (" + pd.kills + " zabojstw)!");
            for (Player online : Bukkit.getOnlinePlayers()) {
                online.playSound(online.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 1f);
            }
            Player p = Bukkit.getPlayer(newKing);
            if (p != null) sync(p);
        } else {
            Msg.broadcast("<gray>Serwer nie ma juz Krola.");
        }
        plugin.saveAll();
    }

    /** Co 2 sekundy pilnuje, zeby Krol mial zbroje i Sile, a reszta jej nie miala. */
    public void startTask() {
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) sync(p);
        }, 40L, 40L);
    }

    public void sync(Player p) {
        if (p.isDead()) return;
        PlayerData pd = plugin.players().get(p);
        boolean shouldHave = isKing(p.getUniqueId()) && !pd.eliminated && p.getGameMode() != GameMode.SPECTATOR;
        if (shouldHave) {
            giveGear(p, pd);
        } else {
            removeGear(p, pd);
        }
    }

    // ---------- zbroja ----------

    public static boolean isKingGear(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer().has(Keys.KING_GEAR, PersistentDataType.BYTE);
    }

    private void giveGear(Player p, PlayerData pd) {
        PlayerInventory inv = p.getInventory();
        // zbroja krola nie moze lezec w zwyklych slotach
        stripNonArmorSlots(p);

        ItemStack[] wanted = {
                makePiece(Material.NETHERITE_BOOTS, "Krolewskie Buty", false),
                makePiece(Material.NETHERITE_LEGGINGS, "Krolewskie Spodnie", false),
                makePiece(Material.NETHERITE_CHESTPLATE, "Krolewski Napiersnik", false),
                makePiece(Material.NETHERITE_HELMET, "Korona Krola", true)
        };
        ItemStack[] armor = inv.getArmorContents(); // 0 buty, 1 spodnie, 2 klata, 3 helm
        boolean changed = false;
        for (int i = 0; i < 4; i++) {
            if (!isKingGear(armor[i])) {
                if (armor[i] != null && !armor[i].getType().isAir()) pd.stash.add(armor[i]);
                armor[i] = wanted[i];
                changed = true;
            }
        }
        if (changed) {
            inv.setArmorContents(armor);
            Msg.send(p, "<gold>♛ Nosisz Korone Krola! Twoja zbroja zostala bezpiecznie schowana i wroci, gdy stracisz tytul.");
        }

        int level = Math.max(1, plugin.getConfig().getInt("king.strength-level", 1));
        PotionEffect current = p.getPotionEffect(PotionEffectType.STRENGTH);
        if (current == null || current.getAmplifier() < level - 1) {
            p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, PotionEffect.INFINITE_DURATION, level - 1, true, false, true));
        }
    }

    private void removeGear(Player p, PlayerData pd) {
        PlayerInventory inv = p.getInventory();
        boolean removed = false;

        ItemStack[] armor = inv.getArmorContents();
        for (int i = 0; i < armor.length; i++) {
            if (isKingGear(armor[i])) { armor[i] = null; removed = true; }
        }
        if (removed) inv.setArmorContents(armor);
        if (stripNonArmorSlots(p)) removed = true;

        if (removed) {
            PotionEffect eff = p.getPotionEffect(PotionEffectType.STRENGTH);
            if (eff != null && eff.isInfinite()) p.removePotionEffect(PotionEffectType.STRENGTH);
            Msg.send(p, "<gray>Straciles Korone Krola.");
        }
        if (!pd.stash.isEmpty()) restoreStash(p, pd);
    }

    /** Usuwa krolewskie przedmioty z ekwipunku poza slotami zbroi. Zwraca true, jesli cos usunieto. */
    private boolean stripNonArmorSlots(Player p) {
        PlayerInventory inv = p.getInventory();
        boolean removed = false;
        ItemStack[] storage = inv.getStorageContents();
        for (int i = 0; i < storage.length; i++) {
            if (isKingGear(storage[i])) { storage[i] = null; removed = true; }
        }
        if (removed) inv.setStorageContents(storage);
        if (isKingGear(inv.getItemInOffHand())) { inv.setItemInOffHand(null); removed = true; }
        if (isKingGear(p.getItemOnCursor())) { p.setItemOnCursor(null); removed = true; }
        return removed;
    }

    private void restoreStash(Player p, PlayerData pd) {
        PlayerInventory inv = p.getInventory();
        List<ItemStack> items = new ArrayList<>(pd.stash);
        pd.stash.clear();
        for (ItemStack item : items) {
            EquipmentSlot slot = item.getType().getEquipmentSlot();
            boolean placed = false;
            switch (slot) {
                case HEAD -> { if (isEmpty(inv.getHelmet())) { inv.setHelmet(item); placed = true; } }
                case CHEST -> { if (isEmpty(inv.getChestplate())) { inv.setChestplate(item); placed = true; } }
                case LEGS -> { if (isEmpty(inv.getLeggings())) { inv.setLeggings(item); placed = true; } }
                case FEET -> { if (isEmpty(inv.getBoots())) { inv.setBoots(item); placed = true; } }
                default -> { }
            }
            if (!placed) {
                for (ItemStack left : inv.addItem(item).values()) {
                    p.getWorld().dropItemNaturally(p.getLocation(), left);
                }
            }
        }
        Msg.send(p, "<gray>Twoja zbroja wrocila.");
    }

    private static boolean isEmpty(ItemStack it) {
        return it == null || it.getType().isAir();
    }

    private ItemStack makePiece(Material material, String name, boolean crown) {
        ItemStack item = new ItemStack(material);
        item.editMeta(meta -> {
            meta.displayName(Msg.c("<!italic><gradient:#ffd700:#ff3b3b><bold>" + name));
            meta.lore(List.of(
                    Msg.c("<!italic><gray>Nalezy do aktualnego Krola SMP."),
                    Msg.c("<!italic><gray>Przechodzi na gracza z najwieksza"),
                    Msg.c("<!italic><gray>liczba zabojstw.")));
            meta.setUnbreakable(true);
            meta.getPersistentDataContainer().set(Keys.KING_GEAR, PersistentDataType.BYTE, (byte) 1);
            ConfigurationSection ench = plugin.getConfig().getConfigurationSection("king.armor-enchantments");
            if (ench != null) {
                for (String key : ench.getKeys(false)) {
                    Enchantment e = Registry.ENCHANTMENT.get(NamespacedKey.minecraft(key.toLowerCase()));
                    if (e != null) meta.addEnchant(e, ench.getInt(key), true);
                }
            }
            // Klatwa wiazania - nie da sie zdjac zbroi
            meta.addEnchant(Enchantment.BINDING_CURSE, 1, true);
            if (crown) {
                meta.setItemModel(Keys.CROWN_MODEL);
                EquippableComponent eq = meta.getEquippable();
                eq.setSlot(EquipmentSlot.HEAD);
                eq.setModel(Keys.CROWN_MODEL);
                eq.setEquipSound(Sound.ITEM_ARMOR_EQUIP_NETHERITE);
                meta.setEquippable(eq);
            }
        });
        return item;
    }
}
