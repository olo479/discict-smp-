package pl.districtsmp.lifesteal;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import pl.districtsmp.DistrictSMP;
import pl.districtsmp.data.PlayerData;
import pl.districtsmp.util.Msg;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** /kills, /topkills, /king, /serca */
public class StatsCommand implements TabExecutor {

    private final DistrictSMP plugin;

    public StatsCommand(DistrictSMP plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        switch (command.getName().toLowerCase()) {
            case "kills" -> {
                PlayerData pd = target(sender, args);
                if (pd != null) Msg.send(sender, "<white>" + Msg.esc(pd.name) + "</white> ma <red>" + pd.kills
                        + "</red> zabojstw i " + pd.deaths + " smierci.");
            }
            case "serca" -> {
                PlayerData pd = target(sender, args);
                if (pd != null) Msg.send(sender, "<white>" + Msg.esc(pd.name) + "</white> ma <red>❤ " + pd.hearts
                        + "</red> / " + plugin.maxHearts() + (pd.eliminated ? " <dark_red>(wyeliminowany)" : ""));
            }
            case "topkills" -> top(sender);
            case "legendy" -> legends(sender);
            case "king" -> {
                UUID king = plugin.king().getKing();
                PlayerData pd = king == null ? null : plugin.players().get(king);
                if (pd == null) {
                    Msg.send(sender, "Serwer nie ma jeszcze Krola. Zdobadz pierwsze zabojstwo!");
                } else {
                    Msg.send(sender, "<gold>♛ Krolem SMP jest <yellow><bold>" + Msg.esc(pd.name)
                            + "</bold></yellow> <gold>(" + pd.kills + " zabojstw)");
                }
            }
            default -> { }
        }
        return true;
    }

    private void legends(CommandSender sender) {
        var wm = plugin.weapons();
        Msg.raw(sender, "<gradient:#ffd700:#ff3b3b><bold>Legendarne bronie</bold></gradient> <gray>(kazda tylko 1 na serwerze)");
        for (var w : pl.districtsmp.weapons.LegendaryWeapon.values()) {
            String status = wm.isIssued(w) ? "<red>juz wykuta" : "<green>do zdobycia!";
            Msg.raw(sender, w.coloredName() + " <gray>- " + status);
            Msg.raw(sender, "  <dark_gray>Crafting: <gray>" + pl.districtsmp.weapons.WeaponRecipes.recipeText(w));
        }
        Msg.raw(sender, "<gray>Dokladny uklad znajdziesz w ksiazce receptur.");
    }

    private PlayerData target(CommandSender sender, String[] args) {
        if (args.length >= 1) {
            PlayerData pd = plugin.players().findByName(args[0]);
            if (pd == null) Msg.send(sender, "<red>Nie znaleziono gracza.");
            return pd;
        }
        if (sender instanceof Player p) return plugin.players().get(p);
        Msg.send(sender, "Podaj nick gracza.");
        return null;
    }

    private void top(CommandSender sender) {
        List<PlayerData> list = new ArrayList<>(plugin.players().all());
        list.removeIf(pd -> pd.kills <= 0);
        list.sort(Comparator.comparingInt((PlayerData pd) -> pd.kills).reversed());
        Msg.raw(sender, "<gradient:#ffd700:#ff3b3b><bold>Ranking zabojstw</bold></gradient>");
        if (list.isEmpty()) {
            Msg.raw(sender, "<gray>Nikt jeszcze nikogo nie zabil.");
            return;
        }
        UUID king = plugin.king().getKing();
        for (int i = 0; i < Math.min(10, list.size()); i++) {
            PlayerData pd = list.get(i);
            String crown = pd.uuid.equals(king) ? "<gold>♛ </gold>" : "";
            Msg.raw(sender, "<yellow>" + (i + 1) + ". " + crown + "<white>" + Msg.esc(pd.name) + " <gray>- <red>" + pd.kills);
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1 && (command.getName().equalsIgnoreCase("kills") || command.getName().equalsIgnoreCase("serca"))) {
            Bukkit.getOnlinePlayers().forEach(p -> {
                if (p.getName().toLowerCase().startsWith(args[0].toLowerCase())) out.add(p.getName());
            });
        }
        return out;
    }
}
