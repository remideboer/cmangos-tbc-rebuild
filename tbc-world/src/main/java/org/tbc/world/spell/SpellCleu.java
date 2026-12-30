package org.tbc.world.spell;

import org.tbc.world.combat.Armor;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.Broadcaster;

import java.util.function.BiConsumer;

/** Sends a spell that went off, and its line in the combat log, to everybody who sees it (CMaNGOS SendMessageToSet). */
final class SpellCleu {
    private SpellCleu() {}

    static BiConsumer<Integer, byte[]> sink(GameMap map, Unit source, Unit other,
                                            BiConsumer<Integer, byte[]> fallback) {
        return Broadcaster.messageToSetSink(map, source, other, GameMap.VISIBILITY, fallback);
    }

    /** school is schoolMask (HOLY=2). Holy is never partial-resisted. */
    static void landProc(SpellEngine eng, Unit attacker, GameMap map, Unit victim, int spellId,
                         int school, int dmg, BiConsumer<Integer, byte[]> send) {
        int[] absorb = {0};
        SpellEngine.SpellInfo sp = new SpellEngine.SpellInfo(
                spellId, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, school, 0, dmg, dmg, 0f);
        int dealt = DamageRage.taken(attacker, victim, SchoolAbsorbs.deal(attacker, victim, school, Armor.reduce(attacker, victim, dmg, school),
                eng.rules.resists.part(eng, attacker, victim, sp, false), a -> absorb[0] = a));
        BiConsumer<Integer, byte[]> toSet = sink(map, attacker, victim, send);
        toSet.accept(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG,
                eng.encodeDamageLog(victim.guid, attacker.guid, sp, dealt, absorb[0], eng.rules.resists.last()));
        var hp = UpdateBuilder.maybeCompress(UpdateBuilder.values(victim, UpdateFields.UNIT_FIELD_HEALTH));
        toSet.accept(hp.opcode(), hp.payload());
        eng.rules.damageThreat.hit(attacker, victim, dealt, sp, true);
    }

    /**
     * Aura 42 / 231 melee swing proc — nested trigger; 231 uses parent amount as bp
     * (CMaNGOS HandleProcTriggerSpellAuraProc).
     */
    static void landMeleeProcTrigger(SpellEngine eng, Unit attacker, GameMap map, Unit victim,
                                     SpellEngine.SpellInfo parent, int triggerId,
                                     BiConsumer<Integer, byte[]> send) {
        if (parent == null || (parent.aura() != SpellEngine.SPELL_AURA_PROC_TRIGGER_SPELL
                && parent.aura() != AuraEngine.SPELL_AURA_PROC_TRIGGER_SPELL_WITH_VALUE)) {
            return;
        }
        SpellEngine.SpellInfo hit = eng.info(triggerId);
        if (hit == null) {
            return;
        }
        int dmg = parent.aura() == AuraEngine.SPELL_AURA_PROC_TRIGGER_SPELL_WITH_VALUE
                ? (parent.minDmg() + parent.maxDmg()) / 2
                : SpellMods.rolled(eng, hit);
        landProc(eng, attacker, map, victim, triggerId, hit.school(), dmg, send);
    }
}
