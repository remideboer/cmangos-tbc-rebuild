package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.Broadcaster;

import java.util.function.BiConsumer;

/** CMaNGOS SendMessageToSet fan-out for SPELL_GO / combat-log opcodes. */
final class SpellCleu {
    private SpellCleu() {}

    static BiConsumer<Integer, byte[]> sink(GameMap map, Unit source, Unit other,
                                            BiConsumer<Integer, byte[]> fallback) {
        return Broadcaster.messageToSetSink(map, source, other, GameMap.VISIBILITY, fallback);
    }

    /** school is schoolMask (HOLY=2). Holy is never partial-resisted. */
    static void landProc(SpellEngine eng, Player attacker, GameMap map, Unit victim, int spellId,
                         int school, int dmg, BiConsumer<Integer, byte[]> send) {
        int[] absorb = {0};
        int dealt = SchoolAbsorbs.deal(victim, school, dmg, a -> absorb[0] = a);
        SpellEngine.SpellInfo sp = new SpellEngine.SpellInfo(
                spellId, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, school, 0, dealt, dealt, 0f);
        BiConsumer<Integer, byte[]> toSet = sink(map, attacker, victim, send);
        toSet.accept(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG,
                eng.encodeDamageLog(victim.guid, attacker.guid, sp, dealt, absorb[0], 0));
        var hp = UpdateBuilder.maybeCompress(UpdateBuilder.values(victim, UpdateFields.UNIT_FIELD_HEALTH));
        toSet.accept(hp.opcode(), hp.payload());
    }
}
