package org.tbc;

import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.ai.EventAi;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AreaTargets;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.Channels;
import org.tbc.world.spell.GroundAreas;
import org.tbc.world.spell.SpellCastTargets;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellInterrupts;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-158 to 160: channels of a player and patches of ground, as spell_template stores them. */
class ChannelSpellTest extends NpcScriptFixture {
    private static final int CHANNEL = 99_801;
    private static final int MISSILE = 99_802;
    private static final int PATCH = 99_803;
    private static final int IS_CHANNELED = 0x4;
    /** SpellTargetDefines.h. */
    private static final int CASTER = 1;
    private static final int ENEMY = 6;
    private static final int FOES_AT_DEST = 16;
    private static final int FOES_AT_PATCH = 28;
    private static final int CHANNEL_DEST = 76;
    private static final int CHANNEL_UNIT = 77;
    private static final int LONG_MS = 5_000;

    /** Arcane Missiles: five missiles in five seconds at the target, none at the mage. */
    @Test
    void eachMissileOfAChannelHitsTheTarget() {
        Creature foe = npc(MONSTER, 10f);
        missiles();
        int mine = p.health();

        client.castSpell(world, CHANNEL, 1, foe.guid);
        assertEquals(CHANNEL, client.valuesField(p.guid, UpdateFields.UNIT_CHANNEL_SPELL));
        assertEquals((int) foe.guid, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_CHANNEL_OBJECT));
        assertTrue(client.saw(Opcodes.MSG_CHANNEL_START));
        run(2_500);
        assertEquals(HEALTH - 40, foe.health());
        run(4_000);

        assertEquals(HEALTH - 100, foe.health());
        assertEquals(5, packets(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG).size());
        assertTrue(p.health() >= mine - 100, "only the blows of the enemy");
        assertOver(foe);
    }

    @Test
    void aStepEndsTheChannelAndItsMissiles() {
        Creature foe = npc(MONSTER, 10f);
        missiles();
        client.castSpell(world, CHANNEL, 1, foe.guid);
        run(1_500);

        client.heartbeat(world, p.x - 1, p.y, p.z, p.o);
        run(4_000);

        assertEquals(HEALTH - 20, foe.health());
        assertTrue(client.saw(Opcodes.SMSG_SPELL_FAILURE));
        assertOver(foe);
    }

    @Test
    void anotherSpellEndsTheChannel() {
        Creature foe = npc(MONSTER, 10f);
        missiles();
        p.spells.add(BUFF);
        client.castSpell(world, CHANNEL, 1, foe.guid);
        run(1_500);

        client.castSpell(world, BUFF, 2, p.guid);
        run(4_000);

        assertEquals(HEALTH - 20, foe.health());
        assertOver(foe);
    }

    @Test
    void theDeathOfTheTargetEndsTheChannel() {
        Creature foe = npc(MONSTER, 10f);
        foe.setHealth(30);
        missiles();

        client.castSpell(world, CHANNEL, 1, foe.guid);
        run(2_500);

        assertFalse(foe.alive());
        assertOver(foe);
    }

    /** Consecration: who stands in it burns, who leaves it stops burning, and it goes out by itself. */
    @Test
    void aPatchOfGroundBurnsWhoStandsOnIt() {
        Creature near = npc(MONSTER, 3f);
        Creature far = npc(MONSTER, 60f);
        patch(PATCH, SpellEngine.SPELL_AURA_PERIODIC_DAMAGE, 7, 1_000);
        world.spells.rules.ground.put(PATCH, new GroundAreas.Row(new float[] {8f, 0, 0}, true, false));
        p.spells.add(PATCH);
        int mine = p.health();

        client.castSpell(world, PATCH, 1, 0);
        run(3_100);

        assertTrue(wears(near, PATCH));
        assertFalse(wears(p, PATCH));
        assertTrue(near.inCombat);
        int burned = HEALTH - near.health();
        assertTrue(burned >= 21, "three ticks, and what the player hits back");
        assertEquals(HEALTH, far.health());
        assertTrue(p.health() > mine - 100);
        assertTrue(client.saw(Opcodes.SMSG_PERIODICAURALOG));
        long patch = p.lastDynObject().guid;
        assertTrue(client.sawCreateObject(patch));

        run(3_000);
        assertFalse(wears(near, PATCH));
        assertEquals(1, packets(Opcodes.SMSG_DESTROY_OBJECT).stream()
                .filter(b -> new WowBuffer(b).getU64() == patch).count());
    }

    @Test
    void whoLeavesThePatchLosesItsAura() {
        Creature foe = npc(MONSTER, 3f);
        patch(PATCH, AuraEngine.SPELL_AURA_MOD_DECREASE_SPEED, -50, 0);
        world.spells.rules.ground.put(PATCH, new GroundAreas.Row(new float[] {8f, 0, 0}, true, false));
        p.spells.add(PATCH);
        client.castSpell(world, PATCH, 1, 0);
        run(200);
        assertTrue(wears(foe, PATCH));

        float x = foe.x;
        float y = foe.y;
        foe.relocate(p.x + 40, p.y, p.z, 0);
        map.reindex(foe, x, y);
        run(100);

        assertFalse(wears(foe, PATCH));
    }

    /** Blizzard: the storm falls where the mage pointed, for as long as the mage keeps it up. */
    @Test
    void aStormFallsOnThePatchOfTheChannel() {
        Creature there = npc(MONSTER, 21f);
        Creature here = npc(MONSTER, 3f);
        spell(MISSILE, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 20);
        world.spells.rules.area.put(MISSILE, area(CHANNEL_DEST, FOES_AT_DEST));
        world.spells.rules.channels.put(MISSILE, 0, CHANNEL_DEST);
        channel(SpellEngine.EFFECT_PERSISTENT_AREA_AURA, FOES_AT_PATCH);
        world.spells.rules.ground.put(CHANNEL, new GroundAreas.Row(new float[] {8f, 8f, 8f}, false, false));

        castAt(p.x + 20);
        assertEquals((int) p.lastDynObject().guid, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_CHANNEL_OBJECT));
        run(1_500);
        assertEquals(HEALTH - 20, there.health());
        assertEquals(HEALTH, here.health());
        long patch = p.lastDynObject().guid;

        client.handle(world, Opcodes.CMSG_CANCEL_CHANNELLING, new byte[4]);
        assertTrue(packets(Opcodes.SMSG_DESTROY_OBJECT).stream().anyMatch(b -> new WowBuffer(b).getU64() == patch));
        run(2_000);
        assertEquals(1, packets(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG).size());
        assertOver(there);
    }

    /** An enemy drops its fire at the feet of the player it fights. */
    @Test
    void anEnemyBurnsTheGroundUnderThePlayer() {
        patch(PATCH, SpellEngine.SPELL_AURA_PERIODIC_DAMAGE, 7, 1_000);
        world.spells.rules.ground.put(PATCH, new GroundAreas.Row(new float[] {5f, 0, 0}, false, false));
        Creature foe = npc(MONSTER, 3f, row(EventAi.EVENT_TIMER_IN_COMBAT, 1, 0, 0, 60_000, 60_000,
                act(EventAi.ACTION_CAST, PATCH, 1, 0)));
        world.engage(foe, p);
        run(1_000);

        assertTrue(wears(p, PATCH));
        assertFalse(wears(foe, PATCH));
        assertEquals(p.x, foe.lastDynObject().x, 0.01f);
    }

    /** Every blow takes less than the one before: 1000, 800, 600 ms. */
    @Test
    void blowsShortenAChannel() {
        Creature foe = npc(MONSTER, 10f);
        missiles();
        world.spells.rules.channels.put(CHANNEL, Channels.SHORTENED_BY_DAMAGE, ENEMY);
        client.castSpell(world, CHANNEL, 1, foe.guid);
        run(500);
        client.clear();

        blow(foe);
        blow(foe);
        List<Integer> left = packets(Opcodes.MSG_CHANNEL_UPDATE).stream().map(ChannelSpellTest::time).toList();
        assertEquals(3_500, left.get(0), 100);
        assertEquals(left.get(0) - 800, left.get(1));
        run(6_000);

        assertEquals(3, hits(), "3.2 seconds, three missiles");
        assertOver(foe);
    }

    @Test
    void someChannelsEndAtTheFirstBlow() {
        Creature foe = npc(MONSTER, 10f);
        missiles();
        world.spells.rules.channels.put(CHANNEL, Channels.BY_DAMAGE, ENEMY);
        client.castSpell(world, CHANNEL, 1, foe.guid);
        run(500);

        blow(foe);

        assertOver(foe);
    }

    @Test
    void blowsMoveTheCastBarBackButNotPastItsStart() {
        Creature foe = npc(MONSTER, 10f);
        spell(MISSILE, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 20, 3_000);
        p.spells.add(MISSILE);
        client.castSpell(world, MISSILE, 1, foe.guid);
        run(1_500);

        blow(foe);
        blow(foe);
        assertEquals(List.of(1_000, 500), packets(Opcodes.SMSG_SPELL_DELAYED).stream()
                .map(ChannelSpellTest::time).toList());
        run(2_800);
        assertEquals(0, hits());
        run(400);
        assertEquals(1, hits());
    }

    @Test
    void damageOverTimeDoesNotDelayACast() {
        Creature foe = npc(MONSTER, 10f);
        foe.meleeEnabled = false;
        spell(MISSILE, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 20, 5_000);
        world.spells.catalog.putTemplate(CHANNEL, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_PERIODIC_DAMAGE, 1, 0,
                30, 30, 100f, 0, 0, 0, 60_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1_000, 0, 0);
        world.spells.apply(foe, p, world.spells.catalog.info(CHANNEL), world.nowMs());
        p.spells.add(MISSILE);
        int before = p.health();
        client.castSpell(world, MISSILE, 1, foe.guid);

        run(4_500);

        assertTrue(p.health() < before);
        assertFalse(client.saw(Opcodes.SMSG_SPELL_DELAYED));
    }

    @Test
    void theSwingOfAnEnemyMovesTheCastBarBackToo() {
        Creature foe = npc(MONSTER, 2f);
        hit(foe);
        spell(MISSILE, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 20, 30_000);
        p.spells.add(MISSILE);
        client.castSpell(world, MISSILE, 1, foe.guid);

        run(29_000);

        assertTrue(client.saw(Opcodes.SMSG_SPELL_DELAYED));
    }

    /** Concentration Aura and Burning Soul. */
    @Test
    void whoResistsAllPushbackLosesNoTime() {
        Creature foe = npc(MONSTER, 10f);
        spell(MISSILE, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 20, 3_000);
        p.spells.add(MISSILE);
        p.resistance.applyResistPushbackMod(100, true);
        client.castSpell(world, MISSILE, 1, foe.guid);
        run(1_500);

        blow(foe);

        assertFalse(client.saw(Opcodes.SMSG_SPELL_DELAYED));
    }

    /** Hearthstone and bandages. */
    @Test
    void someCastsEndAtTheFirstBlow() {
        Creature foe = npc(MONSTER, 10f);
        spell(MISSILE, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 20, 3_000);
        world.spells.rules.interrupts.put(MISSILE, new SpellInterrupts.Row(SpellInterrupts.BY_DAMAGE, 0, false));
        p.spells.add(MISSILE);
        client.castSpell(world, MISSILE, 1, foe.guid);
        run(500);

        blow(foe);
        run(4_000);

        assertTrue(client.saw(Opcodes.SMSG_SPELL_FAILURE));
        assertEquals(0, hits());
    }

    /** A direct spell hit of {@code foe}, without the swings of a fight. */
    private void blow(Creature foe) {
        foe.meleeEnabled = false;
        world.spells.apply(foe, p, world.spells.catalog.info(BOLT), world.nowMs());
    }

    private int hits() {
        return packets(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG).size();
    }

    private static int time(byte[] packet) {
        WowBuffer b = new WowBuffer(packet);
        b.getPackedGuid();
        return b.getU32();
    }

    private void missiles() {
        spell(MISSILE, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 20);
        world.spells.rules.channels.put(MISSILE, 0, CHANNEL_UNIT);
        channel(SpellEngine.EFFECT_APPLY_AURA, ENEMY);
    }

    /** A dummy half as effect 1; the caster holds the aura that fires each second as effect 2. */
    private void channel(int effect, int target) {
        world.spells.catalog.putTemplate(CHANNEL, effect, SpellEngine.SPELL_AURA_DUMMY, 64, 0, 0, 0, 100f, 0, 0, 0, LONG_MS,
                SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_PERIODIC_TRIGGER_SPELL, 0, 0, 0, 0, 0, 0, 0,
                MISSILE, 0, 0, 0, 0, 1_000, 0);
        world.spells.rules.auraTargets.put(CHANNEL, new AuraTargets.Row(0, 0, 0,
                new int[] {effect, SpellEngine.EFFECT_APPLY_AURA, 0}, new int[] {target, CASTER, 0}, new int[3]));
        world.spells.rules.noteChannel(CHANNEL, IS_CHANNELED);
        world.spells.rules.channels.put(CHANNEL, Channels.BY_MOVEMENT, target);
        p.spells.add(CHANNEL);
    }

    private void patch(int id, int aura, int amount, int amplitude) {
        world.spells.catalog.putTemplate(id, SpellEngine.EFFECT_PERSISTENT_AREA_AURA, aura, 2, 0, amount, amount, 100f, 0, 0, 0,
                LONG_MS, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, amplitude, 0, 0);
    }

    private static AreaTargets.Row area(int a, int b) {
        return new AreaTargets.Row(new int[] {a, 0, 0}, new int[] {b, 0, 0}, new float[] {8f, 0, 0}, new int[3],
                new float[] {1f, 1f, 1f}, 0, false, false);
    }

    private void castAt(float x) {
        WowBuffer cast = new WowBuffer(32);
        cast.putU32(CHANNEL);
        cast.putU8(1);
        cast.putU32(SpellCastTargets.DEST_LOCATION);
        cast.putFloat(x);
        cast.putFloat(p.y);
        cast.putFloat(p.z);
        client.handle(world, Opcodes.CMSG_CAST_SPELL, cast.array());
    }

    /** The bar is gone, the pose is gone, and no aura of the channel stays behind. */
    private void assertOver(Unit target) {
        assertFalse(p.channeling);
        assertNotEquals(0, packets(Opcodes.MSG_CHANNEL_UPDATE).size());
        assertEquals(0, client.valuesField(p.guid, UpdateFields.UNIT_CHANNEL_SPELL));
        assertFalse(wears(p, CHANNEL));
        assertFalse(wears(target, CHANNEL));
        assertTrue(Arrays.stream(p.values, UpdateFields.UNIT_FIELD_AURA, UpdateFields.UNIT_FIELD_AURA + 56)
                .noneMatch(a -> a == CHANNEL));
    }

    private static boolean wears(Unit unit, int spell) {
        return unit.auras.stream().anyMatch(a -> a.spellId() == spell);
    }
}
