package pl.districtsmp.weapons;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Allay;
import org.bukkit.entity.EnderPearl;
import org.bukkit.entity.Item;
import org.bukkit.entity.ItemFrame;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Trident;
import org.bukkit.entity.WindCharge;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import pl.districtsmp.DistrictSMP;
import pl.districtsmp.util.Msg;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

import static pl.districtsmp.weapons.WeaponManager.isLegendary;
import static pl.districtsmp.weapons.WeaponManager.typeOf;

public class WeaponListener implements Listener {

    private final DistrictSMP plugin;
    private final WeaponManager wm;

    public WeaponListener(DistrictSMP plugin) {
        this.plugin = plugin;
        this.wm = plugin.weapons();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        wm.recipes.discover(e.getPlayer());
    }

    // =====================================================================
    //  UMIEJETNOSCI
    // =====================================================================

    /** Miecz Endu (perla) i Mace Wichru (wind charge) - prawy przycisk. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onRightClick(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Action a = e.getAction();
        if (a != Action.RIGHT_CLICK_AIR && a != Action.RIGHT_CLICK_BLOCK) return;
        Player p = e.getPlayer();
        ItemStack hand = p.getInventory().getItemInMainHand();
        LegendaryWeapon w = typeOf(hand);
        if (w != LegendaryWeapon.MIECZ && w != LegendaryWeapon.MACE) return;
        if (!wm.isValid(hand)) return;
        // pozwol normalnie otwierac skrzynie/drzwi (chyba ze gracz kuca)
        if (a == Action.RIGHT_CLICK_BLOCK && e.getClickedBlock() != null
                && e.getClickedBlock().getType().isInteractable() && !p.isSneaking()) return;
        if (p.getGameMode() == GameMode.SPECTATOR) return;

        e.setCancelled(true);
        double rem = wm.remaining(w);
        if (rem > 0) {
            p.sendActionBar(Msg.c(w.coloredName() + " <red>- jeszcze " + String.format("%.1f", rem) + " s"));
            return;
        }
        wm.startCooldown(w);
        if (w == LegendaryWeapon.MIECZ) {
            p.launchProjectile(EnderPearl.class);
            p.getWorld().playSound(p.getLocation(), Sound.ENTITY_ENDER_PEARL_THROW, 1f, 0.8f);
            p.getWorld().spawnParticle(Particle.PORTAL, p.getLocation().add(0, 1, 0), 40, 0.4, 0.6, 0.4, 0.5);
        } else {
            launchWindCharge(p);
            p.getWorld().playSound(p.getLocation(), Sound.ENTITY_WIND_CHARGE_THROW, 1f, 1f);
        }
    }

    private static void launchWindCharge(Player p) {
        try {
            p.launchProjectile(WindCharge.class);
        } catch (IllegalArgumentException ex) {
            // zapasowo: recznie stworzony wind charge
            org.bukkit.util.Vector dir = p.getEyeLocation().getDirection();
            p.getWorld().spawn(p.getEyeLocation().add(dir.clone().multiply(0.6)), WindCharge.class, wc -> {
                wc.setShooter(p);
                wc.setDirection(dir);
            });
        }
    }

    /** Wlocznia Burzy - trafienie rzutem. */
    @EventHandler
    public void onSpearHit(ProjectileHitEvent e) {
        if (!(e.getEntity() instanceof Trident trident)) return;
        ItemStack item = trident.getItemStack();
        if (typeOf(item) != LegendaryWeapon.WLOCZNIA || !wm.isValid(item)) return;
        if (!(trident.getShooter() instanceof Player shooter)) return;
        if (!(e.getHitEntity() instanceof LivingEntity target) || target.equals(shooter)) return;
        if (target instanceof Player tp && plugin.districts().sameDistrict(shooter.getUniqueId(), tp.getUniqueId())) return;

        LegendaryWeapon w = LegendaryWeapon.WLOCZNIA;
        if (wm.remaining(w) > 0) return;
        wm.startCooldown(w);

        double dmg = plugin.getConfig().getDouble("weapons.wlocznia.lightning-damage", 4.0);
        int slow = plugin.getConfig().getInt("weapons.wlocznia.slowness-seconds", 3);
        // 1 tick pozniej, zeby nie zjadla tego ochrona po trafieniu trojzebem
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!target.isValid() || target.isDead()) return;
            target.getWorld().strikeLightningEffect(target.getLocation());
            target.setNoDamageTicks(0);
            target.damage(dmg, shooter);
            target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, slow * 20, 1));
        }, 1L);
    }

    /** Kilof Zyl - cala zyla rudy + dropy do ekwipunku. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMine(BlockBreakEvent e) {
        Player p = e.getPlayer();
        if (p.getGameMode() != GameMode.SURVIVAL) return;
        ItemStack tool = wm.heldValid(p, LegendaryWeapon.KILOF);
        if (tool == null) return;
        Block start = e.getBlock();
        String group = oreGroup(start.getType());
        if (group == null) return;

        int max = Math.max(1, plugin.getConfig().getInt("weapons.kilof.max-blocks", 48));
        List<Block> vein = findVein(start, group, max);

        List<ItemStack> drops = new ArrayList<>(start.getDrops(tool, p));
        e.setDropItems(false);
        int exp = e.getExpToDrop();
        int extraExp = 0;
        for (Block b : vein) {
            if (b.equals(start)) continue;
            drops.addAll(b.getDrops(tool, p));
            extraExp += exp;
            b.getWorld().spawnParticle(Particle.BLOCK, b.getLocation().add(0.5, 0.5, 0.5), 10, 0.3, 0.3, 0.3, b.getBlockData());
            b.setType(Material.AIR);
        }
        e.setExpToDrop(0);
        if (exp + extraExp > 0) p.giveExp(exp + extraExp);

        for (ItemStack drop : drops) {
            for (ItemStack left : p.getInventory().addItem(drop).values()) {
                p.getWorld().dropItemNaturally(p.getLocation(), left);
            }
        }
        if (vein.size() > 1) {
            p.playSound(p.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.8f, 0.7f);
        }
    }

    /** Wszystkie rudy tego samego typu (zwykla i deepslate razem) albo null, jesli to nie ruda. */
    private static String oreGroup(Material m) {
        if (m == Material.ANCIENT_DEBRIS) return "ANCIENT_DEBRIS";
        String name = m.name();
        if (!name.endsWith("_ORE")) return null;
        return name.replace("DEEPSLATE_", "");
    }

    private static List<Block> findVein(Block start, String group, int max) {
        List<Block> result = new ArrayList<>();
        Set<Block> visited = new HashSet<>();
        Deque<Block> queue = new ArrayDeque<>();
        queue.add(start);
        visited.add(start);
        while (!queue.isEmpty() && result.size() < max) {
            Block b = queue.poll();
            result.add(b);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0) continue;
                        Block n = b.getRelative(dx, dy, dz);
                        if (visited.contains(n)) continue;
                        visited.add(n);
                        if (group.equals(oreGroup(n.getType()))) queue.add(n);
                    }
                }
            }
        }
        return result;
    }

    // =====================================================================
    //  CRAFTING
    // =====================================================================

    @EventHandler
    public void onPrepareCraft(PrepareItemCraftEvent e) {
        if (!(e.getRecipe() instanceof Keyed keyed)) return;
        LegendaryWeapon w = wm.recipes.byKey(keyed.getKey());
        if (w == null) return;
        if (wm.isIssued(w)) e.getInventory().setResult(null);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onCraft(CraftItemEvent e) {
        if (!(e.getRecipe() instanceof Keyed keyed)) return;
        LegendaryWeapon w = wm.recipes.byKey(keyed.getKey());
        if (w == null) return;
        if (!(e.getWhoClicked() instanceof Player p)) { e.setCancelled(true); return; }
        if (wm.isIssued(w)) {
            e.setCancelled(true);
            Msg.send(p, "<red>Ta legendarna bron juz istnieje na serwerze!");
            return;
        }
        ItemStack cursor = e.getCursor();
        boolean cursorEmpty = cursor == null || cursor.getType().isAir();
        if ((e.getClick() != ClickType.LEFT && e.getClick() != ClickType.RIGHT) || !cursorEmpty) {
            e.setCancelled(true);
            Msg.send(p, "<red>Odbierz legendarna bron zwyklym kliknieciem, z pustym kursorem.");
            return;
        }
        e.setCurrentItem(wm.create(w));
        wm.setLastHolder(w, p.getName());
        plugin.saveAll();
        Msg.broadcast("<gold>✦ <white>" + Msg.esc(p.getName()) + "</white> wykuł legendarna bron: " + w.coloredName() + "<gold> ✦");
        for (Player online : Bukkit.getOnlinePlayers()) {
            online.playSound(online.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.7f, 1.2f);
        }
    }

    // =====================================================================
    //  OCHRONA BRONI
    // =====================================================================

    /** Bron zawsze wypada po smierci, nawet przy keepInventory. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(PlayerDeathEvent e) {
        if (!e.getKeepInventory()) return;
        Iterator<ItemStack> it = e.getItemsToKeep().iterator();
        while (it.hasNext()) {
            ItemStack item = it.next();
            if (isLegendary(item)) {
                it.remove();
                e.getDrops().add(item);
                e.getPlayer().getInventory().removeItem(item);
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onItemSpawn(ItemSpawnEvent e) {
        if (isLegendary(e.getEntity().getItemStack())) wm.trackDropped(e.getEntity());
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlayerDrop(PlayerDropItemEvent e) {
        if (isLegendary(e.getItemDrop().getItemStack())) wm.trackDropped(e.getItemDrop());
    }

    /** Lawa, ogien, kaktus, wybuchy - bron na ziemi jest niezniszczalna. */
    @EventHandler(ignoreCancelled = true)
    public void onItemDamage(EntityDamageEvent e) {
        if (e.getEntity() instanceof Item item && isLegendary(item.getItemStack())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onItemBurn(EntityCombustEvent e) {
        if (e.getEntity() instanceof Item item && isLegendary(item.getItemStack())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent e) {
        ItemStack stack = e.getItem().getItemStack();
        LegendaryWeapon w = typeOf(stack);
        if (w == null) return;
        if (!(e.getEntity() instanceof Player p)) {
            e.setCancelled(true); // moby nie podnosza legendarnych broni
            return;
        }
        if (!wm.isValid(stack)) {
            e.setCancelled(true);
            e.getItem().remove();
            return;
        }
        wm.setLastHolder(w, p.getName());
        Msg.send(p, "<gold>Podniosles legendarna bron: " + w.coloredName());
    }

    @EventHandler(ignoreCancelled = true)
    public void onHopper(InventoryPickupItemEvent e) {
        if (isLegendary(e.getItem().getItemStack())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityInteract(PlayerInteractEntityEvent e) {
        if (!(e.getRightClicked() instanceof ItemFrame) && !(e.getRightClicked() instanceof Allay)) return;
        ItemStack hand = e.getHand() == EquipmentSlot.OFF_HAND
                ? e.getPlayer().getInventory().getItemInOffHand()
                : e.getPlayer().getInventory().getItemInMainHand();
        if (isLegendary(hand)) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onArmorStand(PlayerArmorStandManipulateEvent e) {
        if (isLegendary(e.getPlayerItem())) e.setCancelled(true);
    }

    private boolean containersBlocked() {
        return !plugin.getConfig().getBoolean("weapons.allow-in-containers", false);
    }

    private static boolean isOwnInventory(Inventory top) {
        InventoryType t = top.getType();
        return t == InventoryType.CRAFTING || t == InventoryType.PLAYER || t == InventoryType.CREATIVE;
    }

    private static boolean isBundle(ItemStack item) {
        return item != null && item.getType().name().endsWith("BUNDLE");
    }

    @EventHandler(ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent e) {
        if (e instanceof CraftItemEvent) return;
        if (!(e.getWhoClicked() instanceof Player p)) return;
        ItemStack current = e.getCurrentItem();
        ItemStack cursor = e.getCursor();

        // zakaz wkladania do worka (bundle)
        if ((isLegendary(cursor) && isBundle(current)) || (isBundle(cursor) && isLegendary(current))) {
            e.setCancelled(true);
            return;
        }

        if (!containersBlocked()) return;
        Inventory top = e.getView().getTopInventory();
        if (isOwnInventory(top)) return;
        boolean clickedTop = e.getClickedInventory() != null && e.getClickedInventory().equals(top);

        boolean bad = false;
        if (clickedTop && isLegendary(cursor)) bad = true;
        if (!clickedTop && e.isShiftClick() && isLegendary(current)) bad = true;
        if (clickedTop && e.getClick() == ClickType.NUMBER_KEY) {
            int slot = e.getHotbarButton();
            if (slot >= 0 && isLegendary(p.getInventory().getItem(slot))) bad = true;
        }
        if (clickedTop && e.getClick() == ClickType.SWAP_OFFHAND && isLegendary(p.getInventory().getItemInOffHand())) bad = true;
        if (e.getAction().name().equals("COLLECT_TO_CURSOR") && isLegendary(cursor)) bad = true;

        if (bad) {
            e.setCancelled(true);
            Msg.send(p, "<red>Legendarnej broni nie mozna schowac - trzeba jej bronic!");
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onInventoryDrag(InventoryDragEvent e) {
        if (isLegendary(e.getOldCursor()) || isLegendary(e.getCursor())) {
            Inventory top = e.getView().getTopInventory();
            if (!containersBlocked() || isOwnInventory(top)) return;
            for (int raw : e.getRawSlots()) {
                if (raw < top.getSize()) {
                    e.setCancelled(true);
                    return;
                }
            }
        }
    }
}
