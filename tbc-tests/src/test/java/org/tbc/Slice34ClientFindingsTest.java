package org.tbc;

import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.QueryHandler;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-019..028: what the client test of 2026-12-23 found, asserted on the packets the 8606 client gets. */
class Slice34ClientFindingsTest {
    private static final Account ACC =
            new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    private static final int CHARGE = 11578;
    private static final int SOUL_SHARD = 6265;
    private static final int SHADOWBURN = 17877;
    private static final int STUN = 8646;
    private static final int KICK = 11978;
    private static final int LONG_CAST = 99_010;
    private static final int RIGHTEOUS_DEFENSE = 31789;
    private static final int RIGHTEOUS_DEFENSE_TAUNT = 31790;
    private static final int COMBAT_DUMMY = 4952;

    private World world;
    private WowClientDouble client;
    private Player p;

    @BeforeEach
    void login() {
        world = World.inMemory();
        client = new WowClientDouble();
        client.connect(ACC);
        Player created = world.characters.create(ACC.id(), "Finder", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        client.login(world, created.guid);
        p = client.session().player();
        p.level = 70;
    }

    /** TP-SL34-019: the client runs its own character only when SMSG_MONSTER_MOVE names it. */
    @Test
    void tpSl34ChargeSendsTheRunToTheTargetAndStartsTheAttack() {
        spell(CHARGE, SpellEngine.EFFECT_CHARGE, 0, 1);
        Creature c = creature(6, 20f);
        float startX = p.x;
        client.clear();
        client.castSpell(world, CHARGE, 1, c.guid);

        WowBuffer move = new WowBuffer(client.payload(Opcodes.SMSG_MONSTER_MOVE));
        assertEquals(p.guid, move.getPackedGuid());
        assertEquals(startX, move.getFloat(), 0.01f);
        move.getFloat();
        move.getFloat();
        move.getU32();
        assertEquals(3, move.getU8(), "facing target");
        assertEquals(c.guid, move.getU64());
        assertEquals(0x100, move.getU32(), "run mode");
        int duration = move.getU32();
        assertTrue(duration > 600 && duration < 760, "20 yards at 27 yards per second: " + duration);
        assertEquals(1, move.getU32());
        float endX = move.getFloat();
        assertTrue(c.x - endX > 0.4f && c.x - endX < 5f, "stops in melee reach: " + (c.x - endX));
        assertEquals(endX, p.x, 0.01f);
        assertTrue(client.opcodes.indexOf(Opcodes.SMSG_SPELL_GO)
                < client.opcodes.indexOf(Opcodes.SMSG_MONSTER_MOVE));
        assertTrue(client.saw(Opcodes.SMSG_ATTACKSTART));
        assertEquals(c.guid, p.victim);
    }

    /** TP-SL34-020: a rooted warrior cannot charge and stays where they are. */
    @Test
    void tpSl34ChargeWhileRootedFails() {
        spell(CHARGE, SpellEngine.EFFECT_CHARGE, 0, 1);
        Creature c = creature(6, 20f);
        p.setRooted(true);
        float x = p.x;
        client.clear();
        client.castSpell(world, CHARGE, 1, c.guid);
        assertEquals(0x62, client.payload(Opcodes.SMSG_CAST_RESULT)[4] & 0xFF);
        assertFalse(client.saw(Opcodes.SMSG_MONSTER_MOVE));
        assertEquals(x, p.x);
    }

    /** TP-SL34-021: a practice dummy stays on its spot, never dies or opens for loot, and is full again. */
    @Test
    void tpSl34CombatDummyStaysAndIsFullAgainAfterALethalHit() {
        Creature c = dummy();
        float x = c.x;
        spell(99_001, SpellEngine.EFFECT_WEAPON_DAMAGE, 0, 1);
        world.spells.catalog.putTemplate(99_001, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 1, 0, 900, 900, 100f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        client.castSpell(world, 99_001, 1, c.guid);
        assertEquals(100, client.valuesField(c.guid, UpdateFields.UNIT_FIELD_HEALTH));
        client.clear();
        run(3_000);
        assertEquals(x, c.x);
        assertFalse(client.saw(Opcodes.SMSG_MONSTER_MOVE));

        client.castSpell(world, 99_001, 2, c.guid);
        assertEquals(1, client.valuesField(c.guid, UpdateFields.UNIT_FIELD_HEALTH));
        client.clear();
        run(100);
        assertEquals(1_000, client.valuesField(c.guid, UpdateFields.UNIT_FIELD_HEALTH));
        assertTrue(client.saw(Opcodes.SMSG_ATTACKSTOP));
        assertTrue(c.alive());
        assertFalse(c.lootable);
        assertFalse(c.inCombat);
    }

    /** TP-SL34-022: ten quiet seconds also bring the dummy back to full health. */
    @Test
    void tpSl34CombatDummyRecoversWhenLeftAlone() {
        Creature c = dummy();
        world.spells.catalog.putTemplate(99_001, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 1, 0, 900, 900, 100f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        p.spells.add(99_001);
        client.castSpell(world, 99_001, 1, c.guid);
        p.victim = 0;
        run(9_000);
        assertEquals(100, c.health());
        client.clear();
        run(2_000);
        assertEquals(1_000, client.valuesField(c.guid, UpdateFields.UNIT_FIELD_HEALTH));
    }

    /** TP-SL34-023: the first GUID and flag 0x40 name the item; with the item query that starts the icon cooldown. */
    @Test
    void tpSl34ItemCastNamesTheItemAndTheQueryCarriesItsCooldown() {
        world.spells.catalog.putTemplate(27235, SpellEngine.EFFECT_HEAL, 0, 1, 0, 100, 100, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        ItemTemplate stone = new ItemTemplate();
        stone.entry = 22103;
        stone.name = "Master Healthstone";
        stone.spellId[0] = 27235;
        stone.spellCategory[0] = 1153;
        stone.spellCategoryCooldown[0] = 120_000;
        world.objectMgr.items.put(stone.entry, stone);
        Item it = carry(22103, 1, 0, 30);
        long guid = UpdateBuilder.itemGuid(it);
        WowBuffer use = new WowBuffer(32);
        use.putU8(255);
        use.putU8(30);
        use.putU8(0);
        use.putU8(1);
        use.putU64(guid);
        use.putU32(0);
        client.clear();
        client.handle(world, Opcodes.CMSG_USE_ITEM, use.array());

        for (int op : new int[]{Opcodes.SMSG_SPELL_START, Opcodes.SMSG_SPELL_GO}) {
            WowBuffer b = new WowBuffer(client.payload(op));
            assertEquals(guid, b.getPackedGuid(), Opcodes.name(op));
            assertEquals(p.guid, b.getPackedGuid(), Opcodes.name(op));
            assertEquals(27235, b.getU32());
            if (op == Opcodes.SMSG_SPELL_GO) {
                assertEquals(0x140, b.getU16());
            }
        }
        assertTrue(contains(QueryHandler.encodeItemQuery(stone, world.spells), 27235, 0, 0, -1, 1153, 120_000));
        client.clear();
        p.spells.add(27235);
        client.castSpell(world, 27235, 2, p.guid);
        if (client.saw(Opcodes.SMSG_SPELL_GO)) {
            assertEquals(p.guid, new WowBuffer(client.payload(Opcodes.SMSG_SPELL_GO)).getPackedGuid());
        }
    }

    /** TP-SL34-024: a spell with a reagent takes it from the bags and is refused without it. */
    @Test
    void tpSl34ReagentSpellTakesOneShardAlsoFromABag() {
        world.spells.catalog.putTemplate(SHADOWBURN, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 32, 0, 10, 10, 100f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.reagents.put(SHADOWBURN, SOUL_SHARD, 1);
        p.spells.add(SHADOWBURN);
        Creature c = creature(6, 3f);
        carry(4496, 1, 0, 19);
        Item inBag = carry(SOUL_SHARD, 1, 19, 2);
        Item loose = carry(SOUL_SHARD, 1, 0, 31);
        client.clear();
        client.castSpell(world, SHADOWBURN, 1, c.guid);
        client.castSpell(world, SHADOWBURN, 2, c.guid);
        assertFalse(p.items.containsValue(inBag));
        assertFalse(p.items.containsValue(loose));
        assertEquals(2, client.opcodes.stream().filter(o -> o == Opcodes.SMSG_DESTROY_OBJECT).count());
        client.clear();
        client.castSpell(world, SHADOWBURN, 3, c.guid);
        assertEquals(0x5F, client.payload(Opcodes.SMSG_CAST_RESULT)[4] & 0xFF);
        assertFalse(client.saw(Opcodes.SMSG_SPELL_GO));
    }

    /** TP-SL34-025: a kick that knocks the caster down ends the cast bar and the spell never lands. */
    @Test
    void tpSl34StunStopsTheCastBar() {
        world.spells.catalog.putTemplate(STUN, SpellEngine.EFFECT_APPLY_AURA, 12, 1, 0, 0, 0, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        Creature c = startLongCast();
        world.spells.apply(c, p, world.spells.catalog.info(STUN), world.nowMs());
        assertCastStopped(c);
    }

    /** TP-SL34-026: Kick and Shield Bash (effect 68) do the same without a stun. */
    @Test
    void tpSl34InterruptEffectStopsTheCastBar() {
        world.spells.catalog.putTemplate(KICK, SpellEngine.EFFECT_INTERRUPT_CAST, 0, 1, 0, 0, 0, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        Creature c = startLongCast();
        world.spells.apply(c, p, world.spells.catalog.info(KICK), world.nowMs());
        assertCastStopped(c);
    }

    /** TP-SL34-027: with a companion under attack, the attacker turns and runs to the paladin. */
    @Test
    void tpSl34RighteousDefensePullsTheAttackerOffACompanion() {
        spell(RIGHTEOUS_DEFENSE, SpellEngine.EFFECT_DUMMY, 0, 2);
        spell(RIGHTEOUS_DEFENSE_TAUNT, SpellEngine.EFFECT_ATTACK_ME, 0, 1);
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.companions.summon(world, p, "Alt");
        Creature body = p.companion.worldBody();
        body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 50_000);
        body.setHealth(50_000);
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 50_000);
        p.setHealth(50_000);
        Creature c = creature(6, 25f);
        world.engage(c, body);
        c.threatManager.add(body, 500);
        run(200);
        assertEquals(body.guid, c.victim);
        client.clear();
        client.castSpell(world, RIGHTEOUS_DEFENSE, 1, body.guid);
        assertTrue(client.saw(Opcodes.SMSG_SPELL_GO));
        run(200);
        assertEquals(p.guid, c.victim);
        assertEquals(p, c.motion.target());
        assertEquals((int) p.guid, client.valuesField(c.guid, UpdateFields.UNIT_FIELD_TARGET));
        assertTrue(client.saw(Opcodes.SMSG_MONSTER_MOVE));

        c.threatManager.add(body, 20);
        world.pullOrRetarget(body, c, p);
        assertEquals(p.guid, c.victim, "4% more threat does not take the creature back");
        c.threatManager.add(body, 200);
        world.pullOrRetarget(body, c, p);
        assertEquals(body.guid, c.victim);
    }

    /** TP-SL34-028: on an enemy the answer is an invalid target, not a remark about combat. */
    @Test
    void tpSl34RighteousDefenseOnAnEnemyIsAnInvalidTarget() {
        spell(RIGHTEOUS_DEFENSE, SpellEngine.EFFECT_DUMMY, 0, 2);
        Creature c = creature(6, 3f);
        client.clear();
        client.castSpell(world, RIGHTEOUS_DEFENSE, 1, c.guid);
        assertEquals(0x0B, client.payload(Opcodes.SMSG_CAST_RESULT)[4] & 0xFF);
    }

    private Creature startLongCast() {
        world.spells.catalog.putTemplate(LONG_CAST, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 4, 0, 50, 50, 100f, 3_000, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        p.spells.add(LONG_CAST);
        Creature c = creature(6, 10f);
        c.combatMovement = false;
        client.castSpell(world, LONG_CAST, 7, c.guid);
        assertTrue(client.saw(Opcodes.SMSG_SPELL_START));
        run(500);
        client.clear();
        return c;
    }

    private void assertCastStopped(Creature c) {
        run(100);
        byte[] result = client.payload(Opcodes.SMSG_CAST_RESULT);
        assertEquals(LONG_CAST, WowClientDouble.u32le(result, 0));
        assertEquals(0x25, result[4] & 0xFF);
        assertTrue(client.saw(Opcodes.SMSG_SPELL_FAILURE));
        run(4_000);
        assertFalse(client.saw(Opcodes.SMSG_SPELL_GO));
        assertEquals(c.maxHealth(), c.health());
    }

    private void run(int ms) {
        for (int t = 0; t < ms; t += 100) {
            world.advanceMs(100);
            world.tick(100);
        }
    }

    private void spell(int id, int effect, int aura, int school) {
        world.spells.catalog.putTemplate(id, effect, aura, school, 0, 1, 1, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        p.spells.add(id);
    }

    private Creature creature(int entry, float yards) {
        Creature c = world.objectMgr.spawnCreature(entry, 0, p.x + yards, p.y, p.z, 0f, world.scripts);
        c.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 1_000);
        c.setHealth(1_000);
        world.map(p.mapId, p.instanceId).add(c);
        return c;
    }

    private Creature dummy() {
        world.objectMgr.creatures.put(COMBAT_DUMMY, new CreatureTemplate(COMBAT_DUMMY, "Theramore Combat Dummy",
                10045, 7, 1_000, 1, 0, "", "", 0));
        return creature(COMBAT_DUMMY, 3f);
    }

    private Item carry(int entry, int count, int bag, int slot) {
        int low = 900 + bag * 40 + slot;
        Item it = new Item(low, entry);
        it.count = count;
        it.bag = bag;
        it.slot = slot;
        p.items.put(low, it);
        return it;
    }

    private static boolean contains(byte[] wire, int... u32s) {
        WowBuffer want = new WowBuffer(u32s.length * 4);
        for (int v : u32s) {
            want.putU32(v);
        }
        byte[] w = want.array();
        for (int i = 0; i + w.length <= wire.length; i++) {
            if (java.util.Arrays.equals(java.util.Arrays.copyOfRange(wire, i, i + w.length), w)) {
                return true;
            }
        }
        return false;
    }
}
