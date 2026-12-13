package pl.districtsmp.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;

/** Wysylanie wiadomosci w formacie MiniMessage. */
public final class Msg {

    private static final MiniMessage MM = MiniMessage.miniMessage();
    public static final String PREFIX = "<dark_gray>[<gradient:#ff3b3b:#ffb300>DistrictSMP</gradient><dark_gray>] <gray>";

    private Msg() {}

    public static Component c(String miniMessage) {
        return MM.deserialize(miniMessage);
    }

    public static void send(CommandSender to, String miniMessage) {
        to.sendMessage(c(PREFIX + miniMessage));
    }

    public static void raw(CommandSender to, String miniMessage) {
        to.sendMessage(c(miniMessage));
    }

    public static void broadcast(String miniMessage) {
        Bukkit.broadcast(c(PREFIX + miniMessage));
    }

    /** Zabezpiecza tekst od graczy (nicki, nazwy) przed tagami MiniMessage. */
    public static String esc(String text) {
        return text == null ? "" : MM.escapeTags(text);
    }
}
