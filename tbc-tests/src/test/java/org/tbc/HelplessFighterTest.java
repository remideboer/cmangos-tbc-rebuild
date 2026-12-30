package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.tbc.common.WowBuffer;
import org.tbc.world.companion.CompanionBehavior;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.SpellEngine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-339 to 341 (D-36): whoever is stunned, confused or feared deals no blows until it is over. */
class HelplessFighterTest extends NpcScriptFixture {
    private static final int HOLD = 99_361;
    private static final int HOLD_MS = 5_000;

    private Creature foe;

    @BeforeEach
    void enemy() {
        foe = npc(MONSTER, 2);
        foe.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 1_000_000);
        foe.setHealth(1_000_000);
        p.o = 0f;
        client.heartbeat(world, p.x, p.y, p.z, 0f);
    }

    private void holdSpell(int aura) {
        world.spells.catalog.putTemplate(HOLD, SpellEngine.EFFECT_APPLY_AURA, aura, 1, 0, 1, 1, 100f, 0, 0, 0, HOLD_MS,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    private long blows(long attacker) {
        return packets(Opcodes.SMSG_ATTACKERSTATEUPDATE).stream().map(WowBuffer::new).filter(b -> {
            b.getU32();
            return b.getPackedGuid() == attacker;
        }).count();
    }

    /** The session of the client double is not one of the world, so its companions wait for this. */
    @Override
    void run(int ms) {
        for (int t = 0; t < ms; t += 100) {
            super.run(100);
            CompanionBehavior.tick(world, p, 100);
        }
    }

    /** TP-SL34-339 */
    @ParameterizedTest
    @ValueSource(ints = {AuraEngine.SPELL_AURA_MOD_STUN, AuraEngine.SPELL_AURA_MOD_CONFUSE,
        AuraEngine.SPELL_AURA_MOD_FEAR, AuraEngine.SPELL_AURA_MOD_PACIFY})
    void aPlayerDealsNoBlowsUntilItIsOver(int aura) {
        holdSpell(aura);
        hit(foe);
        run(4_000);
        assertTrue(blows(p.guid) > 0, "it fights");

        world.creatureCast(foe, p, HOLD);
        client.clear();
        run(HOLD_MS - 500);
        assertEquals(0, blows(p.guid));

        run(1_000);
        // Fear and confusion made the player run off, with the enemy behind.
        client.heartbeat(world, foe.x - 2, foe.y, p.z, 0f);
        run(5_000);
        assertTrue(blows(p.guid) > 0, "and fights on by itself");
    }

    /** TP-SL34-340 */
    @ParameterizedTest
    @ValueSource(ints = {AuraEngine.SPELL_AURA_MOD_STUN, AuraEngine.SPELL_AURA_MOD_CONFUSE,
        AuraEngine.SPELL_AURA_MOD_FEAR})
    void aCompanionDealsNoBlowsAndDoesNotFollow(int aura) {
        holdSpell(aura);
        Creature body = companion();
        world.creatureCast(foe, body, HOLD);
        run(100);
        assertEquals(body.getInt(UpdateFields.UNIT_FIELD_FLAGS),
                client.valuesField(body.guid, UpdateFields.UNIT_FIELD_FLAGS), "the client sees it");
        client.clear();
        float x = body.x;
        float y = body.y;
        client.heartbeat(world, p.x - 15, p.y, p.z, 0f);
        run(HOLD_MS - 500);
        assertEquals(0, blows(body.guid));
        if (aura == AuraEngine.SPELL_AURA_MOD_STUN) {
            assertEquals(x, body.x);
            assertEquals(y, body.y);
        }

        run(12_000);
        assertTrue(blows(body.guid) > 0, "and fights on by itself");
    }

    /** TP-SL34-340: Gouge and Polymorph end at the first blow, on a companion as well. */
    @Test
    void aBlowFreesACompanionFromAHoldThatBreaks() {
        holdSpell(AuraEngine.SPELL_AURA_MOD_STUN);
        world.spells.rules.breaks.putAlways(HOLD);
        Creature body = companion();
        world.creatureCast(foe, body, HOLD);
        run(200);
        assertTrue(body.hasAura(HOLD));
        body.setHealth(body.health() - 1);
        run(200);
        assertFalse(body.hasAura(HOLD));
    }

    private Creature companion() {
        Player alt = world.characters.create(client.session().account().id(), "Helper", 1, 1, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        world.characters.save(alt);
        world.companions.summon(world, p, "Helper");
        Creature body = p.companion.worldBody();
        body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100_000);
        body.setHealth(100_000);
        hit(foe);
        run(6_000);
        assertTrue(blows(body.guid) > 0, "the companion fights");
        return body;
    }
}
