package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.combat.AbilityTable;
import org.tbc.world.companion.CompanionBehavior;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PetHandler;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellRules;
import org.tbc.world.spell.SpellTraits;
import org.tbc.world.world.CreatureCasts;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-652 to 655: Sunder Armor, Rend, Kidney Shot and other abilities without damage of their own always landed. */
class DebuffAbilityMissTest extends NpcScriptFixture {
    private static final int SUNDER = 70_900;
    private static final int STING = 70_901;
    private static final int STUN = 12;
    private static final int COMBAT_RANGE = 2;
    private static final int NO_AVOIDANCE = 0x40;
    private static final int LASTS_MS = 30_000;
    /** The fixture always rolls the highest number, so only a chance above 100 percent comes true. */
    private static final int ALWAYS = 200;

    private Creature foe;

    @BeforeEach
    void enemy() {
        for (int spell : new int[] {SUNDER, STING}) {
            world.spells.putTemplate(spell, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_DUMMY, 1, 0, 1, 1, 30f,
                    0, 0, 0, LASTS_MS, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
            world.spells.rules.auraTargets.put(spell, new AuraTargets.Row(0, 0, 0,
                    new int[] {SpellEngine.EFFECT_APPLY_AURA, 0, 0}, new int[] {6, 0, 0}, new int[3]));
            p.spells.add(spell);
        }
        world.spells.rules.putAbility(SUNDER, new SpellRules.Ability(true, 0, 0, 0, 0, COMBAT_RANGE, 0, false));
        world.spells.rules.traits.put(STING, new SpellTraits.Trait(SpellTraits.RANGED, 0, 0, 0));
        world.spells.rules.resists.put(SUNDER, 2, 0, STUN, 0, 0);
        world.spells.rules.resists.put(STING, 3, 0, STUN, 0, 0);
        foe = npc(MONSTER, 3);
        foe.setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME, 60_000);
    }

    /** TP-SL34-652 */
    @Test
    void anEnemyThatDodgesTakesNoDebuffButFightsBack() {
        dodges(p);
        assertEquals(AbilityTable.DODGE, cast(SUNDER));
        assertFalse(foe.hasAura(SUNDER));
        assertTrue(foe.inCombat);
        assertEquals(0, cast(STING), "nobody dodges a shot");
        assertTrue(foe.hasAura(STING));
        world.spells.rules.resists.put(SUNDER, 2, 0, 0, NO_AVOIDANCE, 0);
        assertEquals(0, cast(SUNDER), "some abilities cannot be avoided");
        assertTrue(foe.hasAura(SUNDER));
    }

    /** TP-SL34-653 */
    @Test
    void anEnemyCanResistTheStunOfAnAbilityAndAShot() {
        assertEquals(0, cast(SUNDER));
        assertTrue(foe.hasAura(SUNDER));
        foe.auras.clear();
        foe.applyMechanicResistanceMod(STUN, ALWAYS, true);
        assertEquals(AbilityTable.RESIST, cast(SUNDER));
        assertEquals(AbilityTable.RESIST, cast(STING));
        assertTrue(foe.auras.isEmpty());
    }

    /** TP-SL34-654 */
    @Test
    void thePlayerCanAvoidTheDebuffOfAnEnemy() {
        dodges(foe);
        p.relocate(p.x, p.y, p.z, (float) Math.atan2(foe.y - p.y, foe.x - p.x));
        client.clear();
        new CreatureCasts(world, map).cast(foe, p, SUNDER);
        assertEquals(AbilityTable.DODGE, missed());
        assertFalse(p.hasAura(SUNDER));
        p.relocate(p.x, p.y, p.z, p.o + (float) Math.PI);
        client.clear();
        new CreatureCasts(world, map).cast(foe, p, SUNDER);
        assertEquals(0, missed(), "a player does not dodge what comes from behind");
        assertTrue(p.hasAura(SUNDER));
    }

    /** TP-SL34-655 */
    @Test
    void anEnemyCanAvoidTheDebuffOfACompanion() {
        Player alt = world.characters.create(client.session().account().id(), "Helper", 1, Player.CLASS_WARRIOR, 0, 1, 1,
                1, 1, 0, world.objectMgr);
        alt.spells.add(SUNDER);
        alt.actionButtons[0] = SUNDER;
        world.characters.save(alt);
        world.companions.summon(world, p, "Helper");
        Creature body = p.companion.worldBody();
        body.relocate(foe.x - 2, foe.y, foe.z, 0f);
        dodges(body);
        order(body);
        assertEquals(AbilityTable.DODGE, missed());
        assertFalse(foe.hasAura(SUNDER));
        body.applyCombatResultChanceMod(Unit.VICTIMSTATE_DODGE, ALWAYS, false);
        order(body);
        assertTrue(foe.hasAura(SUNDER));
    }

    private void order(Creature body) {
        client.clear();
        WowBuffer b = new WowBuffer(20);
        b.putU64(body.guid);
        b.putU32(SUNDER | PetHandler.ACT_DISABLED << 24);
        b.putU64(foe.guid);
        client.handle(world, Opcodes.CMSG_PET_ACTION, b.array());
        for (int i = 0; i < 40; i++) {
            world.advanceMs(50);
            CompanionBehavior.tick(world, p, 50);
        }
    }

    private static void dodges(Unit attacker) {
        attacker.applyCombatResultChanceMod(Unit.VICTIMSTATE_DODGE, ALWAYS, true);
    }

    private int cast(int spell) {
        client.clear();
        world.advanceMs(2_000);
        client.castSpell(world, spell, 1, foe.guid);
        assertFalse(client.saw(Opcodes.SMSG_CAST_RESULT) && client.payload(Opcodes.SMSG_CAST_RESULT)[4] != 0);
        return missed();
    }

    /** SpellMissInfo in SMSG_SPELLLOGMISS, or 0. */
    private int missed() {
        if (!client.saw(Opcodes.SMSG_SPELLLOGMISS)) {
            return 0;
        }
        byte[] miss = client.payload(Opcodes.SMSG_SPELLLOGMISS);
        return miss[miss.length - 1];
    }
}
