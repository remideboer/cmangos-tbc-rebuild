package org.tbc.world.companion;

import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.combat.AutoShot;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PacketSink;
import org.tbc.world.session.PetHandler;
import org.tbc.world.session.WorldSession;
import org.tbc.world.world.EngageService;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Hunter companion ranged visuals (context pack companion-ranged-visuals): same packets as a player
 * hunter — no own SMSG_ATTACKSTART at range, ranged sheath, START/GO with ammo, each once.
 */
class CompanionRangedVisualsTest {
    private static final int BOW = 2504;
    private static final int ARROW = 2512;
    private static final long BODY = 80;
    private static final long PREY = 90;

    private record Pkt(String to, int opcode, byte[] payload) {}

    @Test
    void shootWhenAtRangeShouldDrawRangedAndSendAmmoStartGoWithoutMeleeAttackStart() {
        Rig r = new Rig(0f);
        CompanionBehavior.tick(r.world, r.owner, 50);

        assertEquals(AutoShot.SHEATH_RANGED, r.body.getInt(UpdateFields.UNIT_FIELD_BYTES_2) & 0xFF);
        assertTrue(r.body.rangedAutoShot);
        assertEquals(AutoShot.EMOTE_STATE_READYBOW, r.body.getInt(UpdateFields.UNIT_NPC_EMOTESTATE),
                "bow: ranged combat stance through the emote state");
        for (String to : List.of("owner", "obs")) {
            assertFalse(r.attackStartBy(to, BODY), to + ": no melee ATTACKSTART for the shooting companion");
            assertEquals(1, r.count(to, Opcodes.SMSG_SPELL_START), to + ": one START per shot");
            assertEquals(1, r.count(to, Opcodes.SMSG_SPELL_GO), to + ": one GO per shot");
        }
        byte[] start = r.first("owner", Opcodes.SMSG_SPELL_START);
        WowBuffer b = new WowBuffer(start);
        assertEquals(BODY, b.getPackedGuid());
        assertEquals(BODY, b.getPackedGuid());
        assertEquals(AutoShot.SPELL_ID, b.getU32());
        b.getU8();
        assertEquals(0x22, b.getU16(), "START UNKNOWN2|AMMO");
        byte[] go = r.first("obs", Opcodes.SMSG_SPELL_GO);
        WowBuffer g = new WowBuffer(go);
        g.getPackedGuid();
        g.getPackedGuid();
        assertEquals(AutoShot.SPELL_ID, g.getU32());
        assertEquals(0x120, g.getU16(), "GO UNKNOWN9|AMMO");
        assertTrue(r.attackStartBy("owner", PREY), "the pulled creature still attacks");
    }

    @Test
    void preyInMeleeShouldAttackStartWithMeleeSheathAndLeavingShouldAttackStopAndShootAgain() {
        Rig r = new Rig(0f);
        CompanionBehavior.tick(r.world, r.owner, 50);
        r.packets.clear();

        r.prey.relocate(19.5f, 0f, 0f, 0f);
        CompanionBehavior.tick(r.world, r.owner, 50);
        assertTrue(r.attackStartBy("owner", BODY), "melee close: ATTACKSTART");
        assertTrue(r.attackStartBy("obs", BODY));
        assertEquals(AutoShot.SHEATH_MELEE, r.body.getInt(UpdateFields.UNIT_FIELD_BYTES_2) & 0xFF);
        assertFalse(r.body.rangedAutoShot);
        assertEquals(0, r.body.getInt(UpdateFields.UNIT_NPC_EMOTESTATE), "melee: no ranged stance");
        r.packets.clear();

        r.prey.relocate(0f, 0f, 0f, 0f);
        r.body.relocate(20f, 0f, 0f, 0f);
        r.world.advanceMs(3_000);
        CompanionBehavior.tick(r.world, r.owner, 50);
        assertEquals(1, r.count("owner", Opcodes.SMSG_ATTACKSTOP), "leave melee: one ATTACKSTOP");
        assertTrue(r.body.rangedAutoShot);
        assertEquals(AutoShot.SHEATH_RANGED, r.body.getInt(UpdateFields.UNIT_FIELD_BYTES_2) & 0xFF);
        assertEquals(1, r.count("owner", Opcodes.SMSG_SPELL_GO), "Auto Shot again");
        assertEquals(AutoShot.EMOTE_STATE_READYBOW, r.body.getInt(UpdateFields.UNIT_NPC_EMOTESTATE));
    }

    @Test
    void stanceWhenShootingAndCombatEndsShouldHoldBetweenShotsThenClear() {
        Rig r = new Rig(0f);
        CompanionBehavior.tick(r.world, r.owner, 50);
        r.packets.clear();
        for (int i = 0; i < 3; i++) {
            r.world.advanceMs(2_100);
            CompanionBehavior.tick(r.world, r.owner, 50);
        }
        assertTrue(r.count("owner", Opcodes.SMSG_SPELL_GO) >= 2, "Auto Shot repeats");
        assertEquals(0, r.count("owner", Opcodes.SMSG_ATTACKSTOP), "no stop between shots");
        assertFalse(r.attackStartBy("owner", BODY), "no melee attack state between shots");
        assertEquals(AutoShot.EMOTE_STATE_READYBOW, r.body.getInt(UpdateFields.UNIT_NPC_EMOTESTATE));
        assertEquals(AutoShot.SHEATH_RANGED, r.body.getInt(UpdateFields.UNIT_FIELD_BYTES_2) & 0xFF);

        CompanionBehavior.leaveCombat(r.world, r.owner, r.body, r.prey.guid);
        assertEquals(0, r.body.getInt(UpdateFields.UNIT_NPC_EMOTESTATE), "combat end: stance cleared");
        assertFalse(r.body.rangedAutoShot);
    }

    @Test
    void readyStanceEmoteShouldFollowTheRangedWeapon() {
        Rig r = new Rig(0f);
        Player snap = r.owner.companion.snapshot();
        assertEquals(AutoShot.EMOTE_STATE_READYBOW, AutoShot.readyStanceEmote(r.world, snap));
        snap.itemAt(0, Player.EQUIPMENT_SLOT_RANGED).subClass = AutoShot.SUBCLASS_GUN;
        assertEquals(AutoShot.EMOTE_STATE_READYRIFLE, AutoShot.readyStanceEmote(r.world, snap));
        snap.itemAt(0, Player.EQUIPMENT_SLOT_RANGED).subClass = AutoShot.SUBCLASS_CROSSBOW;
        assertEquals(AutoShot.EMOTE_STATE_READYRIFLE, AutoShot.readyStanceEmote(r.world, snap));
        snap.items.clear();
        assertEquals(0, AutoShot.readyStanceEmote(r.world, snap));
    }

    @Test
    void creatureAttackingAShootingCompanionShouldNotStartItsMeleeSwing() {
        Rig r = new Rig(0f);
        r.body.rangedAutoShot = true;
        r.body.inCombat = false;
        EngageService.creatureVsCreature(r.world, r.prey, r.body);
        assertTrue(r.attackStartBy("owner", PREY));
        assertFalse(r.attackStartBy("owner", BODY), "victim in Auto Shot keeps its ranged pose");

        Rig melee = new Rig(0f);
        EngageService.creatureVsCreature(melee.world, melee.prey, melee.body);
        assertTrue(melee.attackStartBy("owner", BODY), "melee companion: unchanged");
    }

    /** Owner at 20 yd with a bow/arrow hunter companion; a second player next to them; prey at {@code preyX}. */
    private static final class Rig {
        final World world = World.inMemory();
        final List<Pkt> packets = new ArrayList<>();
        final Player owner = new Player();
        final Creature body = new Creature();
        final Creature prey = new Creature();

        Rig(float preyX) {
            owner.guid = 1;
            owner.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
            owner.setHealth(100);
            owner.relocate(20f, 0f, 0f, 0f);
            owner.session = sink("owner", 1);
            world.map(0, 0).add(owner);
            Player obs = new Player();
            obs.guid = 5;
            obs.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
            obs.setHealth(100);
            obs.relocate(18f, 0f, 0f, 0f);
            obs.session = sink("obs", 5);
            world.map(0, 0).add(obs);

            Player snap = new Player();
            snap.guid = 8;
            snap.clazz = Player.CLASS_HUNTER;
            snap.setInt(UpdateFields.UNIT_FIELD_RANGEDATTACKTIME, 2000);
            Item bow = new Item(11, BOW);
            bow.bag = 0;
            bow.slot = Player.EQUIPMENT_SLOT_RANGED;
            bow.itemClass = Player.ITEM_CLASS_WEAPON;
            bow.subClass = AutoShot.SUBCLASS_BOW;
            bow.dmgMin = 10f;
            bow.dmgMax = 10f;
            bow.delay = 2000;
            snap.items.put(11, bow);
            Item arrows = new Item(12, ARROW);
            arrows.bag = 0;
            arrows.slot = 23;
            arrows.itemClass = AutoShot.ITEM_CLASS_PROJECTILE;
            arrows.subClass = AutoShot.SUBCLASS_ARROW;
            arrows.count = 50;
            snap.items.put(12, arrows);
            snap.setInt(UpdateFields.PLAYER_AMMO_ID, ARROW);

            Pet pet = new Pet();
            pet.guid = BODY;
            pet.alive = true;
            pet.spells.add(AutoShot.SPELL_ID);
            pet.actionBar[4] = AutoShot.SPELL_ID | (PetHandler.ACT_ENABLED << 24);
            Companion companion = new Companion(snap.guid, snap, pet);
            body.guid = BODY;
            body.relocate(20f, 0f, 0f, 0f);
            body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
            body.setHealth(100);
            body.setInt(UpdateFields.UNIT_FIELD_BYTES_2, AutoShot.SHEATH_MELEE);
            companion.setWorldBody(body);
            pet.bindBody(body);
            owner.companions[0] = companion;
            owner.companion = companion;
            owner.pet = pet;
            world.map(0, 0).add(body);

            prey.guid = PREY;
            prey.relocate(preyX, 0f, 0f, 0f);
            prey.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 5000);
            prey.setHealth(5000);
            world.map(0, 0).add(prey);
            owner.victim = prey.guid;
        }

        private WorldSession sink(String who, int id) {
            return new WorldSession(new PacketSink() {
                @Override
                public void send(int opcode, byte[] payload) {
                    packets.add(new Pkt(who, opcode, payload));
                }

                @Override
                public void close() {
                }
            }, id);
        }

        int count(String to, int opcode) {
            return (int) packets.stream().filter(p -> p.to.equals(to) && p.opcode == opcode).count();
        }

        byte[] first(String to, int opcode) {
            return packets.stream().filter(p -> p.to.equals(to) && p.opcode == opcode).findFirst()
                    .orElseThrow().payload;
        }

        /** SMSG_ATTACKSTART is attacker u64 then victim u64. */
        boolean attackStartBy(String to, long attacker) {
            return packets.stream().anyMatch(p -> p.to.equals(to) && p.opcode == Opcodes.SMSG_ATTACKSTART
                    && new WowBuffer(p.payload).getU64() == attacker);
        }
    }
}
