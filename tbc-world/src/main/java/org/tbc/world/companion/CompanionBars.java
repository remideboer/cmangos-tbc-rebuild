package org.tbc.world.companion;

import org.tbc.world.entity.Pet;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * The spell slots of a companion between two summonings. They follow the action bar of the character: what the player
 * arranged on the pet bar comes back, until the player puts other spells on the bar of the character itself.
 */
final class CompanionBars {
    private static final int SPELL_MASK = 0xFFFFFF;

    /** {@code own}: the slots as the action bar of the character filled them. */
    private record Bar(int[] own, int[] arranged) {
    }

    private final Map<Long, Bar> bars = new HashMap<>();

    void remember(Companion c) {
        c.syncBarFromPet();
        bars.computeIfPresent(c.sourceGuid(), (guid, bar) -> new Bar(bar.own, spellSlots(c.companionBar())));
    }

    /** {@code pet} comes with the slots that the character fills now. */
    void restore(long character, Pet pet) {
        int[] own = spellSlots(pet.actionBar);
        Bar before = bars.get(character);
        int[] now = before == null ? own : Arrays.equals(before.own, own) ? arranged(before, pet) : switched(before, own);
        System.arraycopy(now, 0, pet.actionBar, PetHandlerBar.SPELL_SLOT_START, now.length);
        bars.put(character, new Bar(own, now));
    }

    private static int[] arranged(Bar before, Pet pet) {
        return IntStream.range(0, before.own.length).map(i -> {
            int spell = before.arranged[i] & SPELL_MASK;
            return spell == 0 || pet.spells.contains(spell) ? before.arranged[i] : before.own[i];
        }).toArray();
    }

    /** A spell that was on the bar already keeps its autocast on or off. */
    private static int[] switched(Bar before, int[] own) {
        return IntStream.of(own).map(slot -> IntStream.of(before.arranged)
                .filter(old -> slot != 0 && (old & SPELL_MASK) == (slot & SPELL_MASK)).findFirst().orElse(slot)).toArray();
    }

    private static int[] spellSlots(int[] bar) {
        return Arrays.copyOfRange(bar, PetHandlerBar.SPELL_SLOT_START, PetHandlerBar.SPELL_SLOT_END);
    }
}
