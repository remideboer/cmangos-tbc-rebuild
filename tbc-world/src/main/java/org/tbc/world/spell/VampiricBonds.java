package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;

import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * Vampiric Embrace and Vampiric Touch lie on the enemy, and give the party of the priest health or mana for the shadow
 * damage of that priest (Unit::HandleDummyAuraProc). Companions belong to the party.
 */
final class VampiricBonds {
    private static final int SHADOW = 32;
    private static final double PARTY_YARDS = 100;
    private static final int EMBRACE = 15286;
    private static final int EMBRACE_HEALS = 15290;
    private static final int TOUCH_GIVES_MANA = 34919;
    private static final Map<Integer, Integer> BONDS = Map.of(EMBRACE, EMBRACE_HEALS, 34914, TOUCH_GIVES_MANA,
            34916, TOUCH_GIVES_MANA, 34917, TOUCH_GIVES_MANA);

    private VampiricBonds() {
    }

    static void answer(SpellEngine e, GameMap map, Procs.Blow blow, long nowMs) {
        if (Procs.character(blow.from()) == null || !blow.from().alive() || blow.spell() == null || blow.amount() <= 0
                || (blow.spell().school() & SHADOW) == 0
                || (blow.takes() & (ProcRules.TAKE_HARMFUL_SPELL | ProcRules.TAKE_PERIODIC)) == 0) {
            return;
        }
        Unit priest = blow.from();
        for (Unit.Aura aura : List.copyOf(blow.to().auras)) {
            Integer gift = BONDS.get(aura.spellId());
            if (gift != null && aura.casterGuid() == priest.guid && !Procs.over(aura, nowMs)
                    && e.info(gift) != null && e.info(aura.spellId()) != null) {
                int percent = SpellMods.value(priest, aura.spellId(), 0,
                        TriggeredSpells.worth(e.info(aura.spellId())));
                give(e, map, priest, gift, blow.amount() * percent / 100, nowMs);
            }
        }
    }

    private static void give(SpellEngine e, GameMap map, Unit priest, int gift, int amount, long nowMs) {
        if (amount <= 0) {
            return;
        }
        BiConsumer<Integer, byte[]> send = Procs.wire(priest);
        for (Unit member : map == null ? List.<Unit>of(priest) : PartyMembers.of(priest, false, map)) {
            boolean here = member == priest || (map.players.get(member.guid) == member
                    || map.creatures.get(member.guid) == member) && member.distance2d(priest) <= PARTY_YARDS;
            if (here && member.alive()) {
                e.rules.enchants.land(e, priest, map, member, TriggeredSpells.exactly(e.info(gift), amount), nowMs, send);
            }
        }
    }
}
