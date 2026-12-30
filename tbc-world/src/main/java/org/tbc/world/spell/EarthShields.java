package org.tbc.world.spell;

import java.util.Set;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.spell.SpellEngine.SpellInfo;
import org.tbc.world.world.SheetDiff;

/**
 * Earth Shield of the shaman: who carries it is healed by a blow, by what the shaman's healing makes of it. The charge
 * and the three seconds between two heals come from spell_template and spell_proc_event.
 */
final class EarthShields {
    private static final Set<Integer> RANKS = Set.of(974, 32593, 32594);
    private static final int HEAL = 379;

    private EarthShields() {
    }

    static boolean is(int spell) {
        return RANKS.contains(spell);
    }

    static void heal(SpellEngine e, GameMap map, Unit holder, Unit.Aura shield, long nowMs) {
        SpellInfo heal = e.info(HEAL);
        if (heal == null || map == null || !holder.alive()) {
            return;
        }
        Unit player = map.players.get(shield.casterGuid());
        Unit shaman = player != null ? player : map.creatures.get(shield.casterGuid());
        int amount = SpellBonusScaling.healingAmount(e, shaman, holder, e.info(shield.spellId()));
        SheetDiff sheet = SheetDiff.of(holder);
        var before = holder.heals.mark();
        e.apply(holder, holder, TriggeredSpells.worth(heal, amount), nowMs);
        int healed = holder.heals.since(before);
        if (healed > 0) {
            GroundAreas.broadcast(map, holder, Opcodes.SMSG_SPELLHEALLOG,
                    SpellCastPackets.encodeHealLog(holder.guid, holder.guid, HEAL, healed, holder.heals.critSince(before)));
        }
        sheet.send(map);
    }
}
