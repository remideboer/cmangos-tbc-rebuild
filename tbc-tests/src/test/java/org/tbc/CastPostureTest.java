package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.companion.CompanionBehavior;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PetHandler;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.CastPosture;
import org.tbc.world.spell.SpellEngine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-582 to 587: a spell asks for a side of the target, stealth, or a form. */
class CastPostureTest extends NpcScriptFixture {
    private static final int HIT = 70_800;
    private static final int FILLER = 70_801;
    private static final int NOT_BEHIND = 0x35;
    private static final int NOT_INFRONT = 0x39;
    private static final int NOT_SHAPESHIFT = 0x40;
    private static final int ONLY_SHAPESHIFT = 0x59;
    private static final int ONLY_STEALTHED = 0x5A;
    private static final int UNIT_NOT_INFRONT = 0x81;
    private static final int ATTR_NOT_SHAPESHIFT = 0x10000;
    private static final int ATTR_ONLY_STEALTHED = 0x20000;
    private static final int GOUGE = 0x150010;
    private static final int WHILE_NOT_SHIFTED = 0x80000;
    private static final int BEAR = 5;
    private static final int BATTLE_STANCE = 17;
    private static final int DEFENSIVE_STANCE = 18;
    private static final int BAR_MS = 2_000;
    private static final float AWAY = (float) Math.PI;

    private Creature foe;

    @BeforeEach
    void enemy() {
        spell(HIT, 0);
        spell(FILLER, 0);
        foe = npc(MONSTER, 3);
        foe.setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME, 60_000);
        look(p, 0);
    }

    /** TP-SL34-582 */
    @Test
    void backstabNeedsTheBackOfTheTarget() {
        rule(0, 0, 0, 0, true, false);
        look(foe, AWAY);
        assertEquals(NOT_BEHIND, cast());
        look(foe, 0);
        assertEquals(0, cast());
        assertTrue(client.saw(Opcodes.SMSG_SPELL_GO));
        look(p, AWAY);
        assertEquals(NOT_BEHIND, cast(), "the rogue looks the other way");
    }

    /** TP-SL34-583 */
    @Test
    void gougeNeedsTheFaceOfTheTarget() {
        rule(GOUGE, 0, 0, 0, false, false);
        look(foe, 0);
        assertEquals(NOT_INFRONT, cast());
        look(foe, AWAY);
        assertEquals(0, cast());
    }

    /** TP-SL34-584 */
    @Test
    void ambushNeedsStealth() {
        rule(ATTR_ONLY_STEALTHED, 0, 0, 0, false, false);
        assertEquals(ONLY_STEALTHED, cast());
        p.concealment.addStealthAura();
        assertEquals(0, cast());
    }

    /** TP-SL34-585 */
    @Test
    void aSpellKeepsToItsForms() {
        rule(ATTR_NOT_SHAPESHIFT, 0, 0, 0, false, false);
        p.setShapeshiftForm(BEAR);
        assertEquals(NOT_SHAPESHIFT, cast(), "a caster's spell as a bear");
        p.setShapeshiftForm(BATTLE_STANCE);
        assertEquals(0, cast(), "a stance is no shape");
        rule(0, 0, 1 << BATTLE_STANCE - 1, 0, false, false);
        assertEquals(0, cast());
        p.setShapeshiftForm(DEFENSIVE_STANCE);
        assertEquals(ONLY_SHAPESHIFT, cast(), "Overpower in Defensive Stance");
        p.setShapeshiftForm(BEAR);
        assertEquals(ONLY_SHAPESHIFT, cast());
        rule(0, WHILE_NOT_SHIFTED, 1 << BATTLE_STANCE - 1, 1 << BEAR - 1, false, false);
        assertEquals(NOT_SHAPESHIFT, cast());
        p.setShapeshiftForm(0);
        assertEquals(0, cast());
        rule(0, 0, 0, 0, false, false);
        p.setShapeshiftForm(BEAR);
        assertEquals(0, cast(), "it asks for nothing");
    }

    /** TP-SL34-586 */
    @Test
    void aSpellNeedsTheEnemyInFrontAtBothEndsOfTheCastBar() {
        spell(HIT, BAR_MS);
        rule(0, 0, 0, 0, false, true);
        look(p, AWAY);
        assertEquals(UNIT_NOT_INFRONT, cast());
        look(p, 0);
        assertEquals(0, cast());
        look(p, AWAY);
        client.clear();
        run(BAR_MS + 200);
        assertEquals(UNIT_NOT_INFRONT, failure());
        assertFalse(client.saw(Opcodes.SMSG_SPELL_GO));
        client.clear();
        world.spells.rules.auraTargets.put(HIT, new AuraTargets.Row(0, 0, 0,
                new int[] {SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 0}, new int[] {21, 0, 0}, new int[3]));
        client.castSpell(world, HIT, 1, p.guid);
        assertEquals(0, failure(), "one never has its back to oneself");
    }

    /** TP-SL34-587 */
    @Test
    void aCompanionBackstabsFromBehindAndDoesSomethingElseInFront() {
        rule(0, 0, 0, 0, true, false);
        Player alt = world.characters.create(client.session().account().id(), "Helper", 1, Player.CLASS_ROGUE, 0, 1, 1,
                1, 1, 0, world.objectMgr);
        int slot = 0;
        for (int spell : new int[] {HIT, FILLER}) {
            alt.spells.add(spell);
            alt.actionButtons[slot++] = spell;
        }
        world.characters.save(alt);
        world.companions.summon(world, p, "Helper");
        Creature body = p.companion.worldBody();
        body.relocate(foe.x - 2, foe.y, foe.z, 0f);
        look(foe, AWAY);
        fight();
        assertEquals(0, casts(body, HIT));
        assertTrue(casts(body, FILLER) > 0);
        WowBuffer b = new WowBuffer(20);
        b.putU64(body.guid);
        b.putU32(HIT | PetHandler.ACT_ENABLED << 24);
        b.putU64(foe.guid);
        client.handle(world, Opcodes.CMSG_PET_ACTION, b.array());
        assertEquals(NOT_BEHIND, client.payload(Opcodes.SMSG_PET_CAST_FAILED)[4]);
        look(foe, 0);
        fight();
        assertTrue(casts(body, HIT) > 0);
        rule(ATTR_ONLY_STEALTHED, 0, 0, 0, false, false);
        client.clear();
        fight();
        assertEquals(0, casts(body, HIT), "a companion cannot hide");
    }

    private void fight() {
        p.pet.victim = foe.guid;
        for (int i = 0; i < 80; i++) {
            world.advanceMs(50);
            foe.setHealth(foe.maxHealth());
            CompanionBehavior.tick(world, p, 50);
        }
    }

    /** The reason of the refusal, 0 when the cast went on. */
    private int cast() {
        client.clear();
        world.advanceMs(2_000);
        client.castSpell(world, HIT, 1, foe.guid);
        foe.setHealth(foe.maxHealth());
        return failure();
    }

    private int failure() {
        return client.saw(Opcodes.SMSG_CAST_RESULT) ? client.payload(Opcodes.SMSG_CAST_RESULT)[4] & 0xFF : 0;
    }

    private static void look(Unit unit, float way) {
        unit.relocate(unit.x, unit.y, unit.z, way);
    }

    private void rule(int attributes, int ex2, int stances, int stancesNot, boolean behind, boolean facing) {
        world.spells.rules.posture.put(HIT, new CastPosture.Row(attributes, ex2, stances, stancesNot, behind, facing));
    }

    private void spell(int id, int castMs) {
        world.spells.catalog.putTemplate(id, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 1, 0, 1, 1, 30f, castMs, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.rules.auraTargets.put(id, new AuraTargets.Row(0, 0, 0,
                new int[] {SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 0}, new int[] {6, 0, 0}, new int[3]));
        p.spells.add(id);
    }
}
