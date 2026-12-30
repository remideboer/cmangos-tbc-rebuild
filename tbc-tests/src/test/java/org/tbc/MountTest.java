package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.MovementInfo;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellTraits;
import org.tbc.world.world.Teleports;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Riding and flying as the player sees it: the animal, its speed, and where it stops. */
class MountTest extends NpcScriptFixture {
    private static final int PALOMINO = 23_227;
    private static final int GRYPHON = 32_235;
    private static final int HORSE_ENTRY = 14_559;
    private static final int HORSE_MODEL = 14_582;
    private static final int NOT_IN_COMBAT = 0x10000000;
    private static final int RIDING = 762;
    private static final int UNTIL_CANCELLED = 21;
    private static final int OUTLAND = 530;
    private static final int DUNGEON = 36;
    private static final int IN_COMBAT = 0x00;
    private static final int MOUNTED = 0x3C;
    private static final int NO_MOUNTS_ALLOWED = 0x4E;
    private static final int ONLY_ABOVE_WATER = 0x53;
    private static final int REQUIRES_AREA = 0x60;

    @BeforeEach
    void stable() {
        world.objectMgr.creatures.put(HORSE_ENTRY, new CreatureTemplate(HORSE_ENTRY, "Swift Palomino", HORSE_MODEL, 35, 1, 1,
                0, "", "", 0));
        mount(PALOMINO, AuraEngine.SPELL_AURA_MOD_INCREASE_MOUNTED_SPEED, 100);
        mount(GRYPHON, AuraEngine.SPELL_AURA_MOD_FLIGHT_SPEED_MOUNTED, 60);
        world.spells.rules.mounts.putFlies(GRYPHON);
        p.spells.addAll(List.of(PALOMINO, GRYPHON, BOLT));
    }

    private void mount(int spell, int speed, int percent) {
        world.spells.catalog.putTemplate(spell, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOUNTED, 1, 0, 1, 1, 0f, 0,
                0, 0, 0, SpellEngine.EFFECT_APPLY_AURA, speed, percent, percent, 0, 0, 0, 0, 0, 0, HORSE_ENTRY, 0, 0);
        world.spells.rules.traits.put(spell, new SpellTraits.Trait(0, NOT_IN_COMBAT, 0, 0));
    }

    /** TP-SL34-945: DurationIndex 21, as nearly every mount of Spell.dbc has: no clock ends the ride. */
    @Test
    void timeAloneDoesNotEndTheRide() {
        world.spells.rules.noteDuration(PALOMINO, UNTIL_CANCELLED);
        ride(PALOMINO);
        run(600_000);
        assertTrue(p.mounted);
    }

    /** TP-SL34-287: the client shows the model of the mount and rides at its speed. */
    @Test
    void theRiderSitsOnAHorse() {
        ride(PALOMINO);
        assertEquals(HORSE_MODEL, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_MOUNTDISPLAYID));
        assertEquals(14f, lastFloat(Opcodes.SMSG_FORCE_RUN_SPEED_CHANGE), 0.01f);
    }

    /** TP-SL34-288: /dismount ends the whole ride: model, speed and icon. */
    @Test
    void dismountingEndsTheRide() {
        ride(PALOMINO);
        client.clear();
        client.handle(world, Opcodes.CMSG_CANCEL_MOUNT_AURA, new byte[0]);
        run(100);
        WowBuffer off = new WowBuffer(client.payload(Opcodes.SMSG_DISMOUNT));
        assertEquals(p.guid, off.getPackedGuid());
        assertEquals(1, packets(Opcodes.SMSG_DISMOUNT).size());
        assertEquals(7f, lastFloat(Opcodes.SMSG_FORCE_RUN_SPEED_CHANGE), 0.01f);
        assertEquals(0, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_MOUNTDISPLAYID));
        assertFalse(p.hasAura(PALOMINO));
    }

    /** TP-SL34-289: a rider neither casts nor swings, and nobody mounts in a fight. */
    @Test
    void aRiderDoesNotFight() {
        Creature foe = npc(MONSTER, 2);
        ride(PALOMINO);
        assertEquals(MOUNTED, refusal(BOLT, foe.guid));
        client.clear();
        hit(foe);
        run(3_000);
        assertTrue(client.saw(Opcodes.SMSG_ATTACKSTOP));
        assertEquals(HEALTH, foe.health());

        client.handle(world, Opcodes.CMSG_CANCEL_MOUNT_AURA, new byte[0]);
        world.engage(foe, p);
        run(100);
        assertTrue(p.inCombat);
        assertEquals(IN_COMBAT, refusal(PALOMINO, 0));
        assertFalse(p.mounted);
    }

    /** TP-SL34-290: not in a dungeon, not while swimming, and a gryphon flies only over Outland. */
    @Test
    void someplacesAreNotForMounts() {
        world.spells.rules.mounts.putOnFootOnly(p.mapId);
        assertEquals(NO_MOUNTS_ALLOWED, refusal(PALOMINO, 0));
        p.movement = new MovementInfo();
        p.movement.moveFlags = MovementInfo.MOVEFLAG_SWIMMING;
        assertEquals(ONLY_ABOVE_WATER, refusal(PALOMINO, 0));
        assertEquals(REQUIRES_AREA, refusal(GRYPHON, 0));
    }

    /** TP-SL34-291: the horse stays outside the dungeon, and the gryphon in Outland. */
    @Test
    void theMountStaysBehindAtTheEntrance() {
        world.spells.rules.mounts.putOnFootOnly(DUNGEON);
        ride(PALOMINO);
        Teleports.teleport(world, p, DUNGEON, -16.4f, -383.1f, 61.8f, 1.9f);
        client.worldportAck(world);
        assertFalse(p.mounted);
        assertFalse(p.hasAura(PALOMINO));

        Teleports.teleport(world, p, OUTLAND, -248f, 956f, 84f, 1.5f);
        client.worldportAck(world);
        ride(GRYPHON);
        Teleports.teleport(world, p, 0, -11_900f, -3_207f, -14f, 0f);
        client.worldportAck(world);
        assertFalse(p.mounted);
    }

    /** TP-SL34-292: a horse in the bag asks for the riding skill of its tooltip. */
    @Test
    void aBeginnerCannotUseAFastHorse() {
        ItemTemplate reins = new ItemTemplate();
        reins.entry = 18_776;
        reins.name = "Swift Palomino";
        reins.requiredSkill = RIDING;
        reins.requiredSkillRank = 150;
        reins.spellId[0] = PALOMINO;
        world.objectMgr.items.put(reins.entry, reins);
        Item it = new Item(world.nextItemGuid(), reins.entry);
        it.slot = 23;
        p.items.put((int) it.guid, it);
        p.skills.learnSkill(RIDING, 75, 75, 0, true);
        use(it);
        assertEquals(2, client.payload(Opcodes.SMSG_INVENTORY_CHANGE_FAILURE)[0]);
        assertFalse(p.mounted);
        p.skills.learnSkill(RIDING, 150, 150, 0, true);
        use(it);
        assertTrue(p.mounted);
    }

    private void use(Item it) {
        client.clear();
        WowBuffer b = new WowBuffer(20);
        b.putU8(255);
        b.putU8(it.slot);
        b.putU8(0);
        b.putU8(1);
        b.putU64(UpdateBuilder.itemGuid(it));
        b.putU32(0);
        client.handle(world, Opcodes.CMSG_USE_ITEM, b.array());
        run(100);
    }

    private void ride(int spell) {
        client.clear();
        client.castSpell(world, spell, 1, 0);
        run(100);
        assertTrue(p.mounted);
        assertTrue(p.auras.stream().map(Unit.Aura::spellId).anyMatch(id -> id == spell));
    }

    /** The reason in SMSG_CAST_FAILED. */
    private int refusal(int spell, long target) {
        client.clear();
        p.cooldowns.clearIf(id -> true);
        client.castSpell(world, spell, 1, target);
        WowBuffer b = new WowBuffer(client.payload(SpellEngine.opcodeCastResult()));
        assertEquals(spell, b.getU32());
        return b.getU8();
    }

    /** The speed at the end of the packet. */
    private float lastFloat(int opcode) {
        List<byte[]> all = packets(opcode);
        byte[] last = all.getLast();
        return org.tbc.bdd.WowClientDouble.floatle(last, last.length - 4);
    }
}
