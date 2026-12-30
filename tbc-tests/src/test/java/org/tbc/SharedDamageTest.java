package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.Channels;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.CreatureCasts;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-1015 to 1018: Soul Link and Blessing of Sacrifice, seen from the one who takes a part of the damage. */
class SharedDamageTest extends NpcScriptFixture {
    private static final int LINK = 25_228;
    private static final int SACRIFICE = 27_148;
    private static final int CHANNEL = 99_850;
    private static final int SLOW = 99_851;
    private static final int ALL_SCHOOLS = 127;
    private static final int FRIEND = 35;

    private Creature foe;

    @BeforeEach
    void auras() {
        world.addSession(client.session());
        shared(LINK, AuraEngine.SPELL_AURA_SPLIT_DAMAGE_PCT, 20);
        shared(SACRIFICE, AuraEngine.SPELL_AURA_SPLIT_DAMAGE_FLAT, 15);
        p.setInt(UpdateFields.UNIT_FIELD_RESISTANCES, 0);
        foe = npc(MONSTER, 10);
        foe.meleeEnabled = false;
    }

    /** TP-SL34-1015 */
    @Test
    void theClientSeesTheHealthOfTheDemonGoDown() {
        Creature demon = npc(FRIEND, 3);
        world.spells.apply(demon, p, world.spells.catalog.info(LINK), world.nowMs());
        int mine = p.health();

        bolt(p);

        assertEquals(mine - 16, p.health());
        assertEquals(HEALTH - 4, client.valuesField(demon.guid, UpdateFields.UNIT_FIELD_HEALTH));
        assertEquals(List.of(4, 0), log(demon, p, LINK));
        assertEquals(List.of(16, 4), log(p, foe, BOLT), "the rest shows as absorbed");
        assertFalse(demon.inCombat, "a friend did it");

        world.spells.apply(p, p, world.spells.catalog.info(BOLT), world.nowMs());
        assertEquals(HEALTH - 4, demon.health(), "nobody shares what the player does to itself");
    }

    /** TP-SL34-1016 */
    @Test
    void theDemonCanDieOfIt() {
        Creature demon = npc(FRIEND, 3);
        world.spells.apply(demon, p, world.spells.catalog.info(LINK), world.nowMs());
        demon.setHealth(3);

        bolt(p);

        assertFalse(demon.alive());
        assertEquals(0, client.valuesField(demon.guid, UpdateFields.UNIT_FIELD_HEALTH));
        assertTrue(demon.corpseExpireAtMs > 0, "it is really dead");
        int mine = p.health();
        bolt(p);
        assertEquals(mine - 20, p.health(), "the dead share nothing");
    }

    /** TP-SL34-1017 */
    @Test
    void whoSacrificesLosesSomeChannelsButNoCastTime() {
        Creature friend = npc(FRIEND, 3);
        world.spells.apply(p, friend, world.spells.catalog.info(SACRIFICE), world.nowMs());
        spell(SLOW, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 20, 5_000);
        p.spells.add(SLOW);
        client.castSpell(world, SLOW, 1, foe.guid);
        run(1_000);
        int before = p.health();
        bolt(friend);
        assertEquals(HEALTH - 5, friend.health());
        assertEquals(before - 15, p.health());
        assertEquals(p.health(), client.valuesField(p.guid, UpdateFields.UNIT_FIELD_HEALTH));
        assertEquals(List.of(15, 0), log(p, friend, SACRIFICE));
        assertFalse(client.saw(Opcodes.SMSG_SPELL_DELAYED));

        world.spells.catalog.putTemplate(CHANNEL, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_DUMMY, 1, 0, 0, 0, 100f,
                0, 0, 0, 10_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.rules.noteChannel(CHANNEL, 0x4);
        world.spells.rules.channels.put(CHANNEL, Channels.SHORTENED_BY_DAMAGE, 1);
        p.spells.add(CHANNEL);
        run(5_000);
        client.castSpell(world, CHANNEL, 2, p.guid);
        assertTrue(p.channeling);
        bolt(friend);
        assertTrue(p.channeling);
        assertFalse(client.saw(Opcodes.MSG_CHANNEL_UPDATE), "no time off it either");
        world.spells.rules.channels.put(CHANNEL, Channels.BY_DAMAGE, 1);
        bolt(friend);
        assertFalse(p.channeling);
    }

    /** TP-SL34-1018 */
    @Test
    void whoSacrificesDiesOfItUnlessImmune() {
        Creature friend = npc(FRIEND, 3);
        world.spells.apply(p, friend, world.spells.catalog.info(SACRIFICE), world.nowMs());
        p.setHealth(10);
        p.immunities.applyDamageImmunity(ALL_SCHOOLS, true);
        bolt(friend);
        assertEquals(10, p.health());
        assertEquals(HEALTH - 5, friend.health(), "the friend is spared all the same");
        assertNotNull(client.payload(Opcodes.SMSG_SPELLLOGMISS));

        p.immunities.applyDamageImmunity(ALL_SCHOOLS, false);
        bolt(friend);
        assertFalse(p.alive());
        run(500);
        assertTrue(p.deathTimerEndsAtMs > 0, "the client can release the spirit");
    }

    private void shared(int id, int aura, int amount) {
        world.spells.catalog.putTemplate(id, SpellEngine.EFFECT_APPLY_AURA, aura, 1, 0, amount, amount, 100f, 0, 0, 0, 60_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, ALL_SCHOOLS, 0, 0);
    }

    private void bolt(Unit at) {
        client.clear();
        new CreatureCasts(world, map).cast(foe, at, BOLT);
    }

    /** Damage and absorbed of the one log for {@code target}. */
    private List<Integer> log(Unit target, Unit from, int spell) {
        for (byte[] payload : packets(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG)) {
            WowBuffer b = new WowBuffer(payload);
            if (b.getPackedGuid() == target.guid && b.getPackedGuid() == from.guid && b.getU32() == spell) {
                int damage = b.getU32();
                b.getU8();
                return List.of(damage, b.getU32());
            }
        }
        return List.of();
    }
}
