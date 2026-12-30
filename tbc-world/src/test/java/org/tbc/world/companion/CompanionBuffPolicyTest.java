package org.tbc.world.companion;

import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Group;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellInfo;
import org.tbc.world.world.PartyAreaAuraService;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-COMP-024 — a companion casts a missing beneficial buff on itself, then the owner,
 * other companions, and same-subgroup players. It skips buffs already present and spells
 * it cannot pay for.
 */
class CompanionBuffPolicyTest {
    @Test
    void decideWhenFortitudeMissingShouldChooseSelfThenOwnerThenOtherCompanion() {
        SpellEngine eng = new SpellEngine();
        Player owner = livingPlayer(1, 0f, 0f);
        Player snap = snapshot(10);
        Creature self = companionBody(owner, 0, 10, 1f, 0f, snap);
        Creature mate = companionBody(owner, 1, 11, 2f, 0f, snapshot(11));
        Player stranger = livingPlayer(4, 3f, 0f);
        SpellInfo fort = eng.catalog.info(SpellEngine.POWER_WORD_FORTITUDE);

        CompanionBuffPolicy.Choice first = CompanionBuffPolicy.decide(
                self, owner, snap, false, 0, List.of(fort), null);
        assertEquals(self, first.target());
        assertEquals(SpellEngine.POWER_WORD_FORTITUDE, first.spell().id());

        eng.apply(self, self, fort, 1_000L);
        CompanionBuffPolicy.Choice second = CompanionBuffPolicy.decide(
                self, owner, snap, false, 0, List.of(fort), null);
        assertEquals(owner, second.target());

        eng.apply(self, owner, fort, 1_000L);
        CompanionBuffPolicy.Choice third = CompanionBuffPolicy.decide(
                self, owner, snap, false, 0, List.of(fort), null);
        assertEquals(mate, third.target());

        eng.apply(self, mate, fort, 1_000L);
        assertNull(CompanionBuffPolicy.decide(self, owner, snap, false, 0, List.of(fort), null),
                "stranger " + stranger.guid + " is not a buff target");
    }

    /** With Might and Wisdom on its bar a paladin would otherwise replace the one with the other for ever. */
    @Test
    void decideWhenItsOwnBlessingWouldEndShouldLeaveTheTargetAlone() {
        SpellEngine eng = new SpellEngine();
        int might = 19740;
        int wisdom = 19742;
        for (int blessing : new int[] {might, wisdom}) {
            eng.catalog.putTemplate(blessing, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_MOD_RESISTANCE, 1, 0, 20, 20,
                    30f, 0, 0, 0, 600_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        }
        Player owner = livingPlayer(1, 0f, 0f);
        Player snap = snapshot(10);
        Creature self = companionBody(owner, 0, 10, 1f, 0f, snap);
        List<SpellInfo> bar = List.of(eng.catalog.info(might), eng.catalog.info(wisdom));
        for (Unit expected : List.of(self, owner)) {
            CompanionBuffPolicy.Choice choice = choose(eng, self, owner, snap, bar);
            assertEquals(expected, choice.target());
            assertEquals(might, choice.spell().id());
            eng.apply(self, expected, choice.spell(), 1_000L);
        }
        assertNull(choose(eng, self, owner, snap, bar));
    }

    private static CompanionBuffPolicy.Choice choose(SpellEngine eng, Creature self, Player owner, Player snap,
                                                     List<SpellInfo> bar) {
        return CompanionBuffPolicy.decide(self, owner, snap, false, 0, bar, null,
                (target, sp) -> eng.rules.stacking.improves(eng, self, target, sp));
    }

    @Test
    void decideWhenManaShortOrBuffPresentShouldSkip() {
        SpellEngine eng = new SpellEngine();
        Player owner = livingPlayer(1, 0f, 0f);
        Player snap = snapshot(10);
        snap.setInt(UpdateFields.UNIT_FIELD_POWER1, 10);
        Creature self = companionBody(owner, 0, 10, 1f, 0f, snap);
        SpellInfo fort = eng.catalog.info(SpellEngine.POWER_WORD_FORTITUDE);

        assertNull(CompanionBuffPolicy.decide(self, owner, snap, false, 0, List.of(fort), null));

        snap.setInt(UpdateFields.UNIT_FIELD_POWER1, 500);
        eng.apply(self, self, fort, 1_000L);
        eng.apply(self, owner, fort, 1_000L);
        assertNull(CompanionBuffPolicy.decide(self, owner, snap, false, 0, List.of(fort), null));
    }

    @Test
    void decideWhenDevotionShouldBuffSelfOnlyAndThenSpread() {
        SpellEngine eng = new SpellEngine();
        Player owner = livingPlayer(1, 0f, 0f);
        Player snap = snapshot(10);
        Creature self = companionBody(owner, 0, 10, 1f, 0f, snap);
        Creature mate = companionBody(owner, 1, 11, 2f, 0f, snapshot(11));
        SpellInfo devotion = eng.catalog.info(SpellEngine.DEVOTION_AURA);

        CompanionBuffPolicy.Choice choice = CompanionBuffPolicy.decide(
                self, owner, snap, false, 0, List.of(devotion), null);
        assertEquals(self, choice.target());

        eng.apply(self, self, devotion, 1_000L);
        assertNull(CompanionBuffPolicy.decide(self, owner, snap, false, 0, List.of(devotion), null));

        GameMap map = new GameMap(0, 0);
        map.add(owner);
        map.add(self);
        map.add(mate);
        PartyAreaAuraService.update(List.of(map), eng);
        assertTrue(owner.hasAura(SpellEngine.DEVOTION_AURA));
        assertTrue(mate.hasAura(SpellEngine.DEVOTION_AURA));
    }

    @Test
    void decideWhenInCombatShouldBuffSelfNotIdlePartyAndReserveManaForOthers() {
        SpellEngine eng = new SpellEngine();
        Player owner = livingPlayer(1, 0f, 0f);
        Player ally = livingPlayer(2, 3f, 0f);
        Group group = new Group();
        group.members.add(owner);
        group.members.add(ally);
        owner.group = group;
        ally.group = group;
        Player snap = snapshot(10);
        Creature self = companionBody(owner, 0, 10, 1f, 0f, snap);
        Creature mate = companionBody(owner, 1, 11, 2f, 0f, snapshot(11));
        SpellInfo fort = eng.catalog.info(SpellEngine.POWER_WORD_FORTITUDE);

        CompanionBuffPolicy.Choice selfBuff = CompanionBuffPolicy.decide(
                self, owner, snap, true, 3, List.of(fort), null);
        assertEquals(self, selfBuff.target());

        eng.apply(self, self, fort, 1_000L);
        assertNull(CompanionBuffPolicy.decide(self, owner, snap, true, 3, List.of(fort), null),
                "idle ally and owner are not buffed during a fight");

        mate.inCombat = true;
        snap.setInt(UpdateFields.UNIT_FIELD_POWER1, 60);
        assertNull(CompanionBuffPolicy.decide(self, owner, snap, true, 3, List.of(fort), null),
                "one remaining cast is kept instead of buffing a fighting mate");

        snap.setInt(UpdateFields.UNIT_FIELD_POWER1, 500);
        CompanionBuffPolicy.Choice mateBuff = CompanionBuffPolicy.decide(
                self, owner, snap, true, 3, List.of(fort), null);
        assertEquals(mate, mateBuff.target());
        assertTrue(!ally.hasAura(SpellEngine.POWER_WORD_FORTITUDE));
    }

    @Test
    void decideWhenAllyInOtherSubgroupShouldSkipThatPlayer() {
        SpellEngine eng = new SpellEngine();
        Player owner = livingPlayer(1, 0f, 0f);
        Player other = livingPlayer(2, 3f, 0f);
        Group group = new Group();
        group.members.add(owner);
        group.members.add(other);
        group.subgroups.put(owner.guid, 0);
        group.subgroups.put(other.guid, 1);
        owner.group = group;
        other.group = group;
        Player snap = snapshot(10);
        Creature self = companionBody(owner, 0, 10, 1f, 0f, snap);
        SpellInfo fort = eng.catalog.info(SpellEngine.POWER_WORD_FORTITUDE);
        eng.apply(self, self, fort, 1_000L);
        eng.apply(self, owner, fort, 1_000L);

        assertNull(CompanionBuffPolicy.decide(self, owner, snap, false, 0, List.of(fort), null),
                "other subgroup is not a buff target");
    }

    @Test
    void decideWhenWallBlocksOwnerShouldSkipToNextClearTarget() {
        SpellEngine eng = new SpellEngine();
        Player owner = livingPlayer(1, 0f, 0f);
        Player snap = snapshot(10);
        Creature self = companionBody(owner, 0, 10, 1f, 0f, snap);
        Creature mate = companionBody(owner, 1, 11, 2f, 0f, snapshot(11));
        SpellInfo fort = eng.catalog.info(SpellEngine.POWER_WORD_FORTITUDE);
        eng.apply(self, self, fort, 1_000L);

        CompanionBuffPolicy.Choice choice = CompanionBuffPolicy.decide(
                self, owner, snap, false, 0, List.of(fort),
                (from, to) -> to != owner);
        assertEquals(mate, choice.target());
    }

    private static Player livingPlayer(long guid, float x, float y) {
        Player p = new Player();
        p.guid = guid;
        p.mapId = 0;
        p.relocate(x, y, 0f, 0f);
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        p.setHealth(100);
        return p;
    }

    private static Player snapshot(long guid) {
        Player snap = new Player();
        snap.guid = guid + 1_000;
        snap.setInt(UpdateFields.UNIT_FIELD_POWER1, 500);
        return snap;
    }

    private static Creature companionBody(Player owner, int slot, long guid, float x, float y, Player snap) {
        Creature body = new Creature();
        body.guid = guid;
        body.mapId = 0;
        body.relocate(x, y, 0f, 0f);
        body.pet = true;
        body.playerControlledPet = true;
        body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        body.setHealth(100);
        body.setGuid(UpdateFields.UNIT_FIELD_SUMMONEDBY, owner.guid);
        Pet pet = new Pet();
        pet.guid = guid;
        Companion companion = new Companion(snap.guid, snap, pet);
        companion.setWorldBody(body);
        owner.companions[slot] = companion;
        if (slot == 0) {
            owner.companion = companion;
        }
        return body;
    }
}
