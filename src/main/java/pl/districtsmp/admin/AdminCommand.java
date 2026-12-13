package pl.districtsmp.admin;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import pl.districtsmp.DistrictSMP;
import pl.districtsmp.data.PlayerData;
import pl.districtsmp.district.District;
import pl.districtsmp.util.Msg;
import pl.districtsmp.weapons.LegendaryWeapon;
import pl.districtsmp.weapons.WeaponManager;

import java.util.ArrayList;
import java.util.List;

public class AdminCommand implements TabExecutor {

    private static final List<String> SUBS = List.of(
            "daj", "bronie", "resetbroni", "serca", "ozyw", "zabojstwa", "usundystrykt", "krol", "reload", "zapisz");

    private final DistrictSMP plugin;

    public AdminCommand(DistrictSMP plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender s, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "pomoc" : args[0].toLowerCase();
        switch (sub) {
            case "daj" -> give(s, args);
            case "bronie" -> weapons(s);
            case "resetbroni" -> resetWeapon(s, args);
            case "serca" -> hearts(s, args);
            case "ozyw" -> revive(s, args);
            case "zabojstwa" -> kills(s, args);
            case "usundystrykt" -> deleteDistrict(s, args);
            case "krol" -> {
                plugin.king().recalculate(null);
                Msg.send(s, "Przeliczono Krola.");
            }
            case "reload" -> {
                plugin.reloadConfig();
                plugin.districts().rebuildTeams();
                for (Player p : Bukkit.getOnlinePlayers()) plugin.lifesteal().applyHearts(p);
                Msg.send(s, "<green>Przeladowano config.");
            }
            case "zapisz" -> {
                plugin.saveAll();
                Msg.send(s, "<green>Zapisano dane.");
            }
            default -> help(s);
        }
        return true;
    }

    private void help(CommandSender s) {
        Msg.raw(s, "<gradient:#ff3b3b:#ffb300><bold>DistrictSMP - admin</bold></gradient>");
        Msg.raw(s, "<yellow>/smpadmin daj <bron> <gracz> [wymus] <gray>- daje legendarna bron");
        Msg.raw(s, "<yellow>/smpadmin bronie <gray>- status legendarnych broni");
        Msg.raw(s, "<yellow>/smpadmin resetbroni <bron> <gray>- uniewaznia bron (np. zgubiona), mozna ja znow wykraftowac");
        Msg.raw(s, "<yellow>/smpadmin serca <gracz> <ilosc> <gray>- ustawia serca");
        Msg.raw(s, "<yellow>/smpadmin ozyw <gracz> <gray>- wskrzesza wyeliminowanego gracza");
        Msg.raw(s, "<yellow>/smpadmin zabojstwa <gracz> <ilosc> <gray>- ustawia zabojstwa");
        Msg.raw(s, "<yellow>/smpadmin usundystrykt <nazwa> <gray>- usuwa dystrykt");
        Msg.raw(s, "<yellow>/smpadmin krol <gray>- przelicza Krola");
        Msg.raw(s, "<yellow>/smpadmin reload | zapisz");
        Msg.raw(s, "<gray>Bronie: wlocznia, miecz, kilof, mace");
    }

    private void give(CommandSender s, String[] args) {
        if (args.length < 3) { Msg.send(s, "Uzycie: <yellow>/smpadmin daj <bron> <gracz> [wymus]"); return; }
        LegendaryWeapon w = LegendaryWeapon.byId(args[1]);
        if (w == null) { Msg.send(s, "<red>Nieznana bron. Dostepne: wlocznia, miecz, kilof, mace"); return; }
        Player target = Bukkit.getPlayerExact(args[2]);
        if (target == null) { Msg.send(s, "<red>Gracz nie jest online."); return; }
        boolean force = args.length >= 4 && args[3].equalsIgnoreCase("wymus");
        WeaponManager wm = plugin.weapons();
        if (wm.isIssued(w) && !force) {
            Msg.send(s, "<red>Ta bron juz istnieje (ostatnio u: " + Msg.esc(wm.lastHolder(w))
                    + "). Dodaj <yellow>wymus</yellow>, zeby stworzyc nowa - stara zniknie.");
            return;
        }
        ItemStack item = wm.create(w);
        for (ItemStack left : target.getInventory().addItem(item).values()) {
            target.getWorld().dropItemNaturally(target.getLocation(), left);
        }
        wm.setLastHolder(w, target.getName());
        plugin.saveAll();
        Msg.broadcast("<gold>✦ <white>" + Msg.esc(target.getName()) + "</white> otrzymal legendarna bron: " + w.coloredName() + "<gold> ✦");
    }

    private void weapons(CommandSender s) {
        WeaponManager wm = plugin.weapons();
        Msg.raw(s, "<gradient:#ffd700:#ff3b3b><bold>Legendarne bronie</bold></gradient>");
        for (LegendaryWeapon w : LegendaryWeapon.values()) {
            String status = wm.isIssued(w)
                    ? "<green>istnieje</green> <gray>(ostatnio u: <white>" + Msg.esc(wm.lastHolder(w)) + "</white>)"
                    : "<yellow>jeszcze nie wykuta";
            Msg.raw(s, w.coloredName() + " <gray>- " + status);
        }
    }

    private void resetWeapon(CommandSender s, String[] args) {
        LegendaryWeapon w = args.length >= 2 ? LegendaryWeapon.byId(args[1]) : null;
        if (w == null) { Msg.send(s, "Uzycie: <yellow>/smpadmin resetbroni <wlocznia|miecz|kilof|mace>"); return; }
        plugin.weapons().reset(w);
        plugin.saveAll();
        Msg.send(s, "<green>Bron " + w.displayName + " zostala uniewazniona. Istniejaca kopia zniknie, mozna ja znow wykraftowac.");
    }

    private PlayerData player(CommandSender s, String name) {
        PlayerData pd = plugin.players().findByName(name);
        if (pd == null) Msg.send(s, "<red>Nie znaleziono gracza (musi chociaz raz wejsc na serwer).");
        return pd;
    }

    private Integer number(CommandSender s, String text) {
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException e) {
            Msg.send(s, "<red>To nie jest liczba: " + Msg.esc(text));
            return null;
        }
    }

    private void hearts(CommandSender s, String[] args) {
        if (args.length < 3) { Msg.send(s, "Uzycie: <yellow>/smpadmin serca <gracz> <ilosc>"); return; }
        PlayerData pd = player(s, args[1]);
        Integer n = number(s, args[2]);
        if (pd == null || n == null) return;
        if (pd.eliminated && n > 0) {
            plugin.lifesteal().revive(pd);
        }
        plugin.lifesteal().setHearts(pd, n);
        plugin.players().save();
        Msg.send(s, "Ustawiono " + Msg.esc(pd.name) + " serca: <red>❤ " + pd.hearts);
    }

    private void revive(CommandSender s, String[] args) {
        if (args.length < 2) { Msg.send(s, "Uzycie: <yellow>/smpadmin ozyw <gracz>"); return; }
        PlayerData pd = player(s, args[1]);
        if (pd == null) return;
        if (!pd.eliminated) { Msg.send(s, "<red>Ten gracz nie jest wyeliminowany."); return; }
        plugin.lifesteal().revive(pd);
        plugin.players().save();
    }

    private void kills(CommandSender s, String[] args) {
        if (args.length < 3) { Msg.send(s, "Uzycie: <yellow>/smpadmin zabojstwa <gracz> <ilosc>"); return; }
        PlayerData pd = player(s, args[1]);
        Integer n = number(s, args[2]);
        if (pd == null || n == null) return;
        pd.kills = Math.max(0, n);
        plugin.king().recalculate(null);
        plugin.players().save();
        Msg.send(s, "Ustawiono " + Msg.esc(pd.name) + " zabojstwa: " + pd.kills);
    }

    private void deleteDistrict(CommandSender s, String[] args) {
        if (args.length < 2) { Msg.send(s, "Uzycie: <yellow>/smpadmin usundystrykt <nazwa>"); return; }
        District d = plugin.districts().get(args[1]);
        if (d == null) { Msg.send(s, "<red>Nie ma takiego dystryktu."); return; }
        plugin.districts().delete(d);
        Msg.broadcast("Dystrykt <white>" + Msg.esc(d.name) + "</white> zostal usuniety przez administracje.");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        String last = args.length == 0 ? "" : args[args.length - 1].toLowerCase();
        if (args.length == 1) {
            for (String s : SUBS) if (s.startsWith(last)) out.add(s);
            return out;
        }
        String sub = args[0].toLowerCase();
        if (args.length == 2) {
            switch (sub) {
                case "daj", "resetbroni" -> {
                    for (LegendaryWeapon w : LegendaryWeapon.values()) if (w.id.startsWith(last)) out.add(w.id);
                }
                case "serca", "ozyw", "zabojstwa" -> {
                    for (PlayerData pd : plugin.players().all()) {
                        if (pd.name != null && pd.name.toLowerCase().startsWith(last)) out.add(pd.name);
                    }
                }
                case "usundystrykt" -> plugin.districts().all().forEach(d -> {
                    if (d.id.startsWith(last)) out.add(d.name);
                });
                default -> { }
            }
        } else if (args.length == 3 && sub.equals("daj")) {
            Bukkit.getOnlinePlayers().forEach(p -> { if (p.getName().toLowerCase().startsWith(last)) out.add(p.getName()); });
        } else if (args.length == 4 && sub.equals("daj")) {
            out.add("wymus");
        }
        return out;
    }
}
