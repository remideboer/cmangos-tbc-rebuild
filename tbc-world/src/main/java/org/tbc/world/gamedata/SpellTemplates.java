package org.tbc.world.gamedata;

import java.util.Collection;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;

/**
 * All spells of the game data, in the order in which they were read.
 *
 * <p>Changes when: rules want to look spells up in another way.
 * <p>Works with: {@link SpellTemplate} (one spell), {@link SpellTemplateReader} (makes this).
 */
public final class SpellTemplates implements Iterable<SpellTemplate> {
    private final Map<Integer, SpellTemplate> byId = new LinkedHashMap<>();

    public SpellTemplates(Collection<SpellTemplate> spells) {
        spells.forEach(s -> byId.put(s.id(), s));
    }

    /** Null for a spell that the game data does not have. */
    public SpellTemplate find(int id) {
        return byId.get(id);
    }

    public boolean isEmpty() {
        return byId.isEmpty();
    }

    public int size() {
        return byId.size();
    }

    public Stream<SpellTemplate> stream() {
        return byId.values().stream();
    }

    @Override
    public Iterator<SpellTemplate> iterator() {
        return Collections.unmodifiableCollection(byId.values()).iterator();
    }
}
