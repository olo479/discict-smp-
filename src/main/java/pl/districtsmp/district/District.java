package pl.districtsmp.district;

import net.kyori.adventure.text.format.NamedTextColor;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

public class District {

    /** Nazwa malymi literami - klucz w pliku. */
    public final String id;
    /** Nazwa wyswietlana (z wielkimi literami, jak wpisal zalozyciel). */
    public final String name;
    public UUID leader;
    public final Set<UUID> members = new LinkedHashSet<>();
    public NamedTextColor color = NamedTextColor.AQUA;

    public District(String name, UUID leader) {
        this.id = name.toLowerCase();
        this.name = name;
        this.leader = leader;
        this.members.add(leader);
    }

    /** Nazwa koloru do tagow MiniMessage, np. "red". */
    public String tag() {
        String k = NamedTextColor.NAMES.key(color);
        return k == null ? "aqua" : k;
    }

    public boolean isLeader(UUID uuid) {
        return leader.equals(uuid);
    }
}
