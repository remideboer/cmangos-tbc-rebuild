package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.world.companion.CompanionBehavior;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.SpellEngine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-1066 to 1069, D-81: a companion pays for Shadow Word: Death as a player does, but does not kill itself with it. */
class CompanionShadowWordDeathTest extends NpcScriptFixture {
    private static final int DEATH = 32379;
    private static final int BACKLASH = 32409;
    private static final int SHIELD = 70_650;
    private static final int DAMAGE = 400;
    private static final int FULL = 5_000;

    private Creature foe;
    private Creature body;

    @BeforeEach
    void priest() {
        template(DEATH, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, DAMAGE, 0, 6);
        template(BACKLASH, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_PERIODIC_DAMAGE, 0, 1_000, 1);
        foe = npc(MONSTER, 10f);
        foe.combatMovement = false;
        Player alt = world.characters.create(client.session().account().id(), "Helper", 1, Player.CLASS_PRIEST, 0, 1, 1,
                1, 1, 0, world.objectMgr);
        alt.spells.add(DEATH);
        alt.actionButtons[0] = DEATH;
        world.characters.save(alt);
        world.companions.summon(world, p, "Helper");
        body = p.companion.worldBody();
        body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, FULL);
        body.setHealth(FULL);
        p.pet.victim = foe.guid;
        client.clear();
    }

    /** TP-SL34-1066 */
    @Test
    void theCompanionPaysASecondLaterWhatItsTargetLost() {
        cast();
        assertEquals(HEALTH - DAMAGE, foe.health());
        assertEquals(FULL, body.health(), "not at once");
        assertTrue(body.hasAura(BACKLASH));
        p.pet.victim = 0;
        run(1_500);
        assertEquals(1, packets(Opcodes.SMSG_PERIODICAURALOG).size());
        assertEquals(FULL - DAMAGE, client.valuesField(body.guid, UpdateFields.UNIT_FIELD_HEALTH));
        assertFalse(body.hasAura(BACKLASH));
    }

    /** TP-SL34-1067 */
    @Test
    void itPaysNothingWhenTheTargetDies() {
        foe.setHealth(DAMAGE / 2);
        cast();
        assertFalse(foe.alive());
        assertFalse(body.hasAura(BACKLASH));
        run(1_500);
        assertFalse(client.saw(Opcodes.SMSG_PERIODICAURALOG));
    }

    /** TP-SL34-1068 */
    @Test
    void itLeavesTheSpellAloneWhenThePriceCouldKillItUnlessTold() {
        body.setHealth(FULL / 2 - 1);
        cast();
        assertEquals(HEALTH, foe.health(), "less than half of its health");
        body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 3 * DAMAGE);
        body.setHealth(3 * DAMAGE);
        cast();
        assertEquals(HEALTH, foe.health(), "full, but too little for a critical strike");
        p.companion.requestSpell(DEATH, foe.guid);
        cast();
        assertEquals(HEALTH - DAMAGE, foe.health(), "an order counts");
    }

    /** TP-SL34-1069 */
    @Test
    void itPaysForWhatAShieldTookToo() {
        world.spells.catalog.putTemplate(SHIELD, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_SCHOOL_ABSORB, 2, 0,
                100, 100, 40f, 0, 0, 0, 60_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 127, 0, 0, 0, 0, 0);
        world.spells.apply(foe, foe, world.spells.catalog.info(SHIELD), world.nowMs());
        cast();
        assertEquals(HEALTH - DAMAGE + 100, foe.health());
        p.pet.victim = 0;
        run(1_500);
        assertEquals(FULL - DAMAGE, body.health());
    }

    private void cast() {
        CompanionBehavior.tick(world, p, 50);
    }

    private void template(int id, int effect, int aura, int amount, int ms, int target) {
        world.spells.catalog.putTemplate(id, effect, aura, 32, 0, amount, amount, 40f, 0, 0, 0, ms,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, ms, 0, 0);
        world.spells.rules.auraTargets.put(id, new AuraTargets.Row(0, 0, 0, new int[] {effect, 0, 0},
                new int[] {target, 0, 0}, new int[3]));
    }
}
