package org.tbc.world.spell;

import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.Set;
import java.util.function.BiConsumer;

/** A bear turns up to 10 rage into health every second (CMaNGOS Aura::TriggerSpell). The spells name no spell to trigger. */
final class FrenziedRegeneration {
    private static final Set<Integer> RANKS = Set.of(22842, 22895, 22896, 26999);
    private static final int HEAL = 22845;
    /** Rage is stored in tenths. */
    private static final int MOST_RAGE = 100;

    private FrenziedRegeneration() {
    }

    /** False for every other aura. */
    static boolean tick(SpellEngine e, Unit bear, SpellEngine.SpellInfo sp, BiConsumer<Integer, byte[]> send) {
        if (!RANKS.contains(sp.id())) {
            return false;
        }
        int rage = Math.min(MOST_RAGE, bear.getInt(UpdateFields.UNIT_FIELD_POWER2));
        SpellEngine.SpellInfo heal = e.info(HEAL);
        if (rage <= 0 || heal == null || !bear.alive()) {
            return true;
        }
        bear.setInt(UpdateFields.UNIT_FIELD_POWER2, bear.getInt(UpdateFields.UNIT_FIELD_POWER2) - rage);
        var before = bear.heals.mark();
        e.apply(bear, bear, TriggeredSpells.exactly(heal, rage * TriggeredSpells.worth(sp) / 10));
        int healed = bear.heals.since(before);
        if (healed > 0) {
            send.accept(Opcodes.SMSG_SPELLHEALLOG, SpellCastPackets.encodeHealLog(bear.guid, bear.guid, HEAL, healed,
                    bear.heals.critSince(before)));
        }
        var bars = UpdateBuilder.maybeCompress(UpdateBuilder.values(bear, UpdateFields.UNIT_FIELD_HEALTH,
                UpdateFields.UNIT_FIELD_POWER2));
        send.accept(bars.opcode(), bars.payload());
        return true;
    }
}
