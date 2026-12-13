package pl.districtsmp.district;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import pl.districtsmp.DistrictSMP;
import pl.districtsmp.util.Msg;

import java.util.List;
import java.util.UUID;

/** /dc <wiadomosc> - czat tylko dla czlonkow dystryktu. */
public class DistrictChatCommand implements TabExecutor {

    private final DistrictSMP plugin;

    public DistrictChatCommand(DistrictSMP plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player p)) return true;
        sendTeamChat(plugin, p, String.join(" ", args));
        return true;
    }

    public static void sendTeamChat(DistrictSMP plugin, Player p, String message) {
        District d = plugin.districts().of(p.getUniqueId());
        if (d == null) { Msg.send(p, "<red>Nie jestes w dystrykcie."); return; }
        if (message.isBlank()) { Msg.send(p, "Uzycie: <yellow>/dc <wiadomosc>"); return; }
        String line = "<" + d.tag() + ">[" + Msg.esc(d.name) + "] <white>" + Msg.esc(p.getName())
                + "<gray>: <" + d.tag() + ">" + Msg.esc(message);
        for (UUID u : d.members) {
            Player m = Bukkit.getPlayer(u);
            if (m != null) Msg.raw(m, line);
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        return List.of();
    }
}
