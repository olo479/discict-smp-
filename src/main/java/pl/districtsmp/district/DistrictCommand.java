package pl.districtsmp.district;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import pl.districtsmp.DistrictSMP;
import pl.districtsmp.data.PlayerData;
import pl.districtsmp.util.Msg;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

public class DistrictCommand implements TabExecutor {

    private static final Pattern NAME = Pattern.compile("^[A-Za-z0-9_]+$");
    private static final List<String> SUBS = List.of(
            "zaloz", "zapros", "dolacz", "opusc", "wyrzuc", "przekaz", "usun", "info", "lista", "kolor", "czat", "pomoc");

    /** Polskie nazwy kolorow -> kolory Minecrafta */
    public static final Map<String, NamedTextColor> COLORS = Map.ofEntries(
            Map.entry("czerwony", NamedTextColor.RED),
            Map.entry("ciemnoczerwony", NamedTextColor.DARK_RED),
            Map.entry("pomaranczowy", NamedTextColor.GOLD),
            Map.entry("zolty", NamedTextColor.YELLOW),
            Map.entry("zielony", NamedTextColor.GREEN),
            Map.entry("ciemnozielony", NamedTextColor.DARK_GREEN),
            Map.entry("turkusowy", NamedTextColor.AQUA),
            Map.entry("morski", NamedTextColor.DARK_AQUA),
            Map.entry("niebieski", NamedTextColor.BLUE),
            Map.entry("granatowy", NamedTextColor.DARK_BLUE),
            Map.entry("rozowy", NamedTextColor.LIGHT_PURPLE),
            Map.entry("fioletowy", NamedTextColor.DARK_PURPLE),
            Map.entry("bialy", NamedTextColor.WHITE),
            Map.entry("szary", NamedTextColor.GRAY),
            Map.entry("ciemnoszary", NamedTextColor.DARK_GRAY));

    private final DistrictSMP plugin;
    private final DistrictManager dm;

    public DistrictCommand(DistrictSMP plugin) {
        this.plugin = plugin;
        this.dm = plugin.districts();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p)) {
            Msg.send(sender, "Ta komenda jest tylko dla graczy.");
            return true;
        }
        String sub = args.length == 0 ? "pomoc" : args[0].toLowerCase();
        switch (sub) {
            case "zaloz" -> create(p, args);
            case "zapros" -> invite(p, args);
            case "dolacz" -> join(p, args);
            case "opusc" -> leave(p);
            case "wyrzuc" -> kick(p, args);
            case "przekaz" -> transfer(p, args);
            case "usun" -> delete(p, args);
            case "info" -> info(p, args);
            case "lista" -> list(p);
            case "kolor" -> color(p, args);
            case "czat" -> {
                String[] rest = new String[Math.max(0, args.length - 1)];
                System.arraycopy(args, 1, rest, 0, rest.length);
                DistrictChatCommand.sendTeamChat(plugin, p, String.join(" ", rest));
            }
            default -> help(p, label);
        }
        return true;
    }

    private void help(Player p, String label) {
        Msg.raw(p, "<gradient:#ff3b3b:#ffb300><bold>Dystrykty</bold></gradient>");
        String l = "/" + label;
        Msg.raw(p, "<yellow>" + l + " zaloz <nazwa> <gray>- zakladasz dystrykt");
        Msg.raw(p, "<yellow>" + l + " zapros <gracz> <gray>- zapraszasz gracza (lider)");
        Msg.raw(p, "<yellow>" + l + " dolacz [nazwa] <gray>- przyjmujesz zaproszenie");
        Msg.raw(p, "<yellow>" + l + " opusc <gray>- wychodzisz z dystryktu");
        Msg.raw(p, "<yellow>" + l + " wyrzuc <gracz> <gray>- wyrzucasz czlonka (lider)");
        Msg.raw(p, "<yellow>" + l + " przekaz <gracz> <gray>- oddajesz przywodztwo (lider)");
        Msg.raw(p, "<yellow>" + l + " usun <gray>- usuwasz dystrykt (lider)");
        Msg.raw(p, "<yellow>" + l + " kolor <kolor> <gray>- kolor tagu (lider)");
        Msg.raw(p, "<yellow>" + l + " info [nazwa] <gray>- informacje");
        Msg.raw(p, "<yellow>" + l + " lista <gray>- wszystkie dystrykty");
        Msg.raw(p, "<yellow>/dc <wiadomosc> <gray>- czat dystryktu");
    }

    private void create(Player p, String[] args) {
        if (args.length < 2) { Msg.send(p, "Uzycie: <yellow>/dystrykt zaloz <nazwa>"); return; }
        if (dm.of(p.getUniqueId()) != null) { Msg.send(p, "<red>Juz jestes w dystrykcie."); return; }
        String name = args[1];
        int min = plugin.getConfig().getInt("districts.name-min-length", 3);
        int max = plugin.getConfig().getInt("districts.name-max-length", 12);
        if (name.length() < min || name.length() > max || !NAME.matcher(name).matches()) {
            Msg.send(p, "<red>Nazwa musi miec " + min + "-" + max + " znakow (litery, cyfry, _).");
            return;
        }
        if (dm.get(name) != null) { Msg.send(p, "<red>Taki dystrykt juz istnieje."); return; }
        District d = dm.create(p, name);
        Msg.broadcast("<white>" + Msg.esc(p.getName()) + "</white> zalozyl dystrykt <" + d.tag() + ">" + Msg.esc(d.name) + "</" + d.tag() + ">!");
    }

    private void invite(Player p, String[] args) {
        District d = requireLeader(p);
        if (d == null) return;
        if (args.length < 2) { Msg.send(p, "Uzycie: <yellow>/dystrykt zapros <gracz>"); return; }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) { Msg.send(p, "<red>Ten gracz nie jest online."); return; }
        if (target.equals(p)) { Msg.send(p, "<red>Nie mozesz zaprosic siebie."); return; }
        if (dm.of(target.getUniqueId()) != null) { Msg.send(p, "<red>Ten gracz jest juz w dystrykcie."); return; }
        int max = plugin.getConfig().getInt("districts.max-members", 6);
        if (d.members.size() >= max) { Msg.send(p, "<red>Dystrykt jest pelny (" + max + " osob)."); return; }
        dm.invite(target.getUniqueId(), d);
        Msg.send(p, "Zaproszono <white>" + Msg.esc(target.getName()) + "</white>.");
        Msg.send(target, "<white>" + Msg.esc(p.getName()) + "</white> zaprasza cie do dystryktu <" + d.tag() + ">"
                + Msg.esc(d.name) + "</" + d.tag() + ">! <green><click:run_command:'/dystrykt dolacz " + d.name
                + "'><hover:show_text:'Kliknij, aby dolaczyc'>[KLIKNIJ ABY DOLACZYC]</hover></click>");
    }

    private void join(Player p, String[] args) {
        if (dm.of(p.getUniqueId()) != null) { Msg.send(p, "<red>Juz jestes w dystrykcie."); return; }
        List<String> inv = dm.invitesOf(p.getUniqueId());
        if (inv.isEmpty()) { Msg.send(p, "<red>Nie masz zadnych zaproszen."); return; }
        String id;
        if (args.length >= 2) {
            id = args[1].toLowerCase();
            if (!inv.contains(id)) { Msg.send(p, "<red>Nie masz zaproszenia do tego dystryktu."); return; }
        } else if (inv.size() == 1) {
            id = inv.get(0);
        } else {
            Msg.send(p, "Masz kilka zaproszen: <white>" + String.join(", ", inv) + "</white>. Wpisz <yellow>/dystrykt dolacz <nazwa>");
            return;
        }
        District d = dm.get(id);
        int max = plugin.getConfig().getInt("districts.max-members", 6);
        if (d == null) { Msg.send(p, "<red>Ten dystrykt juz nie istnieje."); return; }
        if (d.members.size() >= max) { Msg.send(p, "<red>Dystrykt jest pelny."); dm.clearInvite(p.getUniqueId(), id); return; }
        dm.addMember(d, p);
        notifyDistrict(d, "<white>" + Msg.esc(p.getName()) + "</white> dolaczyl do dystryktu!");
    }

    private void leave(Player p) {
        District d = dm.of(p.getUniqueId());
        if (d == null) { Msg.send(p, "<red>Nie jestes w dystrykcie."); return; }
        if (d.isLeader(p.getUniqueId())) {
            if (d.members.size() > 1) {
                Msg.send(p, "<red>Jestes liderem. Najpierw przekaz dystrykt (/dystrykt przekaz <gracz>) albo go usun.");
                return;
            }
            dm.delete(d);
            Msg.broadcast("Dystrykt <white>" + Msg.esc(d.name) + "</white> zostal rozwiazany.");
            return;
        }
        dm.removeMember(d, p.getUniqueId());
        Msg.send(p, "Opusciles dystrykt <white>" + Msg.esc(d.name) + "</white>.");
        notifyDistrict(d, "<white>" + Msg.esc(p.getName()) + "</white> opuscil dystrykt.");
    }

    private void kick(Player p, String[] args) {
        District d = requireLeader(p);
        if (d == null) return;
        if (args.length < 2) { Msg.send(p, "Uzycie: <yellow>/dystrykt wyrzuc <gracz>"); return; }
        PlayerData target = plugin.players().findByName(args[1]);
        if (target == null || !d.members.contains(target.uuid)) { Msg.send(p, "<red>Ten gracz nie jest w twoim dystrykcie."); return; }
        if (target.uuid.equals(p.getUniqueId())) { Msg.send(p, "<red>Nie mozesz wyrzucic siebie."); return; }
        dm.removeMember(d, target.uuid);
        notifyDistrict(d, "<white>" + Msg.esc(target.name) + "</white> zostal wyrzucony z dystryktu.");
        Player t = Bukkit.getPlayer(target.uuid);
        if (t != null) Msg.send(t, "<red>Zostales wyrzucony z dystryktu " + Msg.esc(d.name) + ".");
    }

    private void transfer(Player p, String[] args) {
        District d = requireLeader(p);
        if (d == null) return;
        if (args.length < 2) { Msg.send(p, "Uzycie: <yellow>/dystrykt przekaz <gracz>"); return; }
        PlayerData target = plugin.players().findByName(args[1]);
        if (target == null || !d.members.contains(target.uuid) || target.uuid.equals(p.getUniqueId())) {
            Msg.send(p, "<red>Ten gracz nie jest w twoim dystrykcie.");
            return;
        }
        d.leader = target.uuid;
        dm.save();
        notifyDistrict(d, "Nowym liderem jest <white>" + Msg.esc(target.name) + "</white>!");
    }

    private void delete(Player p, String[] args) {
        District d = requireLeader(p);
        if (d == null) return;
        if (args.length < 2 || !args[1].equalsIgnoreCase("potwierdz")) {
            Msg.send(p, "<red>Na pewno? Wpisz <yellow>/dystrykt usun potwierdz");
            return;
        }
        notifyDistrict(d, "<red>Dystrykt zostal usuniety przez lidera.");
        dm.delete(d);
        Msg.broadcast("Dystrykt <white>" + Msg.esc(d.name) + "</white> zostal rozwiazany.");
    }

    private void info(Player p, String[] args) {
        District d = args.length >= 2 ? dm.get(args[1]) : dm.of(p.getUniqueId());
        if (d == null) { Msg.send(p, "<red>Nie znaleziono dystryktu."); return; }
        int kills = 0;
        List<String> names = new ArrayList<>();
        for (UUID u : d.members) {
            PlayerData pd = plugin.players().get(u);
            if (pd == null) continue;
            kills += pd.kills;
            boolean online = Bukkit.getPlayer(u) != null;
            String n = (online ? "<green>" : "<gray>") + Msg.esc(pd.name);
            if (d.isLeader(u)) n = "<gold>★</gold>" + n;
            names.add(n);
        }
        Msg.raw(p, "<" + d.tag() + "><bold>Dystrykt " + Msg.esc(d.name));
        Msg.raw(p, "<gray>Czlonkowie (" + d.members.size() + "): " + String.join("<gray>, ", names));
        Msg.raw(p, "<gray>Laczne zabojstwa: <white>" + kills);
    }

    private void list(Player p) {
        if (dm.all().isEmpty()) { Msg.send(p, "Nie ma jeszcze zadnych dystryktow."); return; }
        Msg.raw(p, "<gradient:#ff3b3b:#ffb300><bold>Dystrykty:</bold></gradient>");
        for (District d : dm.all()) {
            long online = d.members.stream().filter(u -> Bukkit.getPlayer(u) != null).count();
            Msg.raw(p, "<" + d.tag() + ">" + Msg.esc(d.name) + " <gray>- " + d.members.size() + " czl. (" + online + " online)");
        }
    }

    private void color(Player p, String[] args) {
        District d = requireLeader(p);
        if (d == null) return;
        NamedTextColor c = args.length >= 2 ? COLORS.get(args[1].toLowerCase()) : null;
        if (c == null) {
            Msg.send(p, "Dostepne kolory: <white>" + String.join(", ", COLORS.keySet()));
            return;
        }
        d.color = c;
        dm.updateTeam(d);
        dm.save();
        notifyDistrict(d, "Nowy kolor dystryktu: <" + d.tag() + ">" + args[1].toLowerCase());
    }

    // ---------- pomocnicze ----------

    private District requireLeader(Player p) {
        District d = dm.of(p.getUniqueId());
        if (d == null) { Msg.send(p, "<red>Nie jestes w dystrykcie."); return null; }
        if (!d.isLeader(p.getUniqueId())) { Msg.send(p, "<red>Tylko lider moze to zrobic."); return null; }
        return d;
    }

    private void notifyDistrict(District d, String msg) {
        for (UUID u : d.members) {
            Player m = Bukkit.getPlayer(u);
            if (m != null) Msg.send(m, "<" + d.tag() + ">[" + Msg.esc(d.name) + "]</" + d.tag() + "> " + msg);
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            for (String s : SUBS) if (s.startsWith(args[0].toLowerCase())) out.add(s);
        } else if (args.length == 2) {
            String sub = args[0].toLowerCase();
            String pre = args[1].toLowerCase();
            switch (sub) {
                case "zapros" -> Bukkit.getOnlinePlayers().forEach(pl -> {
                    if (pl.getName().toLowerCase().startsWith(pre)) out.add(pl.getName());
                });
                case "wyrzuc", "przekaz" -> {
                    if (sender instanceof Player p) {
                        District d = dm.of(p.getUniqueId());
                        if (d != null) for (UUID u : d.members) {
                            PlayerData pd = plugin.players().get(u);
                            if (pd != null && pd.name.toLowerCase().startsWith(pre)) out.add(pd.name);
                        }
                    }
                }
                case "info" -> dm.all().forEach(d -> { if (d.id.startsWith(pre)) out.add(d.name); });
                case "dolacz" -> {
                    if (sender instanceof Player p) for (String id : dm.invitesOf(p.getUniqueId())) {
                        if (id.startsWith(pre)) out.add(id);
                    }
                }
                case "kolor" -> COLORS.keySet().forEach(c -> { if (c.startsWith(pre)) out.add(c); });
                case "usun" -> out.add("potwierdz");
                default -> { }
            }
        }
        return out;
    }
}
