package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.gamedata.GameData;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/** Where a spell works: spell_area, and AreaId of the spell itself. */
public final class SpellAreas {
    public static final int EITHER_GENDER = 2;

    /** What a player must be or have done; {@code condition} takes the place of all the others. 0 asks for nothing. */
    public record Who(int condition, int questStart, boolean alsoWhileActive, int questEnd, int raceMask, int gender) {
        public static final Who ANYONE = new Who(0, 0, false, 0, 0, EITHER_GENDER);
    }

    /** {@code area} is a zone or a part of one. {@code aura}: to have, or not to have when negative. {@code given}: comes by itself. */
    public record Row(int spell, int area, Who who, int aura, boolean given) {
    }

    private final Map<Integer, List<Row>> rows = new HashMap<>();
    private final Map<Integer, Integer> areaOf = new HashMap<>();

    public void put(Row row) {
        rows.computeIfAbsent(row.spell(), k -> new ArrayList<>()).add(row);
    }

    /** AreaId of spell_template. */
    public void putArea(int spell, int area) {
        areaOf.put(spell, area);
    }

    /** 0 for a spell that works anywhere. */
    public int area(int spell) {
        return areaOf.getOrDefault(spell, 0);
    }

    /** Empty for a spell that spell_area does not name. */
    public List<Row> of(int spell) {
        return rows.getOrDefault(spell, List.of());
    }

    public Collection<List<Row>> all() {
        return rows.values();
    }

    /** {@code p} has left the area of the aura. */
    public void end(SpellEngine e, Player p, int spell, BiConsumer<Integer, byte[]> send) {
        AuraRemoval.drop(e, p, spell, send);
    }

    void load(GameData data) {
        data.spells().stream().filter(s -> s.demands().area() != 0).forEach(s -> putArea(s.id(), s.demands().area()));
        data.tables().areaAuras().forEach(a -> put(new Row(a.spell(), a.area(), new Who(a.condition(), a.questStart(),
                a.questStartActive(), a.questEnd(), a.races(), a.gender()), a.needsAura(), a.castsItself())));
    }
}
