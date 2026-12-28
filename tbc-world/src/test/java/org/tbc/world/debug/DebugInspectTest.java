package org.tbc.world.debug;

import org.junit.jupiter.api.Test;
import org.tbc.world.HunterBeastControl;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.WorldSession;
import org.tbc.world.world.World;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Lab inspect snapshots: public player/pet/spell contract, no live-field poke from MCP. */
class DebugInspectTest {
    private static final World.Account ACC =
            new World.Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");

    @Test
    void inspectPlayerWhenHunterOnlineShouldReportBeastMasteryCallPetAndPetSlot() {
        World world = World.inMemory();
        Player hunter = loginHunter(world, "Hunt");
        hunter.pet = new Pet();
        hunter.pet.guid = 0xF140000000000001L;
        hunter.pet.entry = 299;
        hunter.pet.summoned = true;
        hunter.pet.petType = Pet.HUNTER_PET;
        hunter.setGuid(UpdateFields.UNIT_FIELD_SUMMON, hunter.pet.guid);
        hunter.setControllingPet(true);

        String json = DebugInspect.inspectPlayer(world, "Hunt");
        assertTrue(json.contains("\"name\":\"Hunt\""), json);
        assertTrue(hunter.skillValue(HunterBeastControl.SKILL_BEAST_MASTERY) >= 1);
        assertTrue(json.contains("\"runSpeed\":7.0,"), json);
        assertTrue(json.contains("\"mount\":0"), json);
        hunter.setInt(UpdateFields.UNIT_FIELD_MOUNTDISPLAYID, 2404);
        assertTrue(DebugInspect.inspectPlayer(world, "Hunt").contains("\"mount\":2404"));
        assertTrue(json.contains("\"skillBeastMastery\":"
                + hunter.skillValue(HunterBeastControl.SKILL_BEAST_MASTERY)), json);
        assertTrue(json.contains(String.valueOf(HunterBeastControl.CALL_PET)), json);
        assertTrue(json.contains("\"summoned\":true"), json);
        assertTrue(json.contains("\"controllingPet\":true"), json);
    }

    @Test
    void inspectPlayerShouldTellWhenAndWhereThePetStands() {
        World world = World.inMemory();
        Player hunter = loginHunter(world, "Hunt");
        hunter.pet = new Pet();
        hunter.pet.guid = 0xF140000000000001L;
        assertFalse(DebugInspect.inspectPlayer(world, "Hunt").contains("\"petType\":0,\"x\""));
        org.tbc.world.entity.Creature body = new org.tbc.world.entity.Creature();
        body.guid = hunter.pet.guid;
        body.pet = true;
        body.x = 12.5f;
        body.y = -3.5f;
        world.mapOf(hunter).creatures.put(body.guid, body);

        String json = DebugInspect.inspectPlayer(world, "Hunt");

        assertTrue(json.contains("\"x\":12.5,\"y\":-3.5}"), json);
        assertTrue(json.contains("\"now\":" + world.nowMs() + ","), json);
    }

    @Test
    void inspectPlayerShouldTellWhichWayThePlayerLooks() {
        World world = World.inMemory();
        loginHunter(world, "Hunt").o = 1.5f;

        String json = DebugInspect.inspectPlayer(world, "Hunt");

        assertTrue(json.contains("\"o\":1.5,"), json);
    }

    @Test
    void inspectPlayerShouldTellWhoIsAfterThePlayerAndHowFarFromTheFloor() {
        World world = World.inMemory();
        Player hunter = loginHunter(world, "Hunt");
        assertTrue(DebugInspect.inspectPlayer(world, "Hunt").contains("\"attackers\":[]"));
        org.tbc.world.entity.Creature foe = new org.tbc.world.entity.Creature();
        foe.guid = 0xF130000000000077L;
        foe.name = "Vile Familiar";
        foe.mapId = hunter.mapId;
        foe.x = 12.5f;
        foe.y = -3.5f;
        foe.victim = hunter.guid;
        world.mapOf(hunter).creatures.put(foe.guid, foe);
        world.map(hunter.mapId, hunter.instanceId);
        foe.setHealth(10);

        String json = DebugInspect.inspectPlayer(world, "Hunt");

        assertTrue(json.contains("{\"guid\":\"f130000000000077\",\"name\":\"Vile Familiar\",\"x\":12.5,\"y\":-3.5,"), json);
        assertTrue(json.contains("\"off\":"), json);
    }

    @Test
    void inspectPlayerWhenFightingShouldShowTheChanceToMiss() {
        World world = World.inMemory();
        Player hunter = loginHunter(world, "Hunt");
        assertTrue(DebugInspect.inspectPlayer(world, "Hunt").contains("\"missOnVictim\":null"));
        org.tbc.world.entity.Creature foe = new org.tbc.world.entity.Creature();
        foe.guid = 0xF130000000000077L;
        foe.level = hunter.level;
        world.mapOf(hunter).creatures.put(foe.guid, foe);
        hunter.victim = foe.guid;
        String json = DebugInspect.inspectPlayer(world, "Hunt");
        assertTrue(json.contains("\"hitBonus\":0.0,\"missOnVictim\":0.0"), json);
        assertFalse(json.contains("\"missOnVictim\":0.0,"), json);
    }

    @Test
    void inspectPlayerWhenNameMissingShouldSayNotOnline() {
        World world = World.inMemory();
        String json = DebugInspect.inspectPlayer(world, "Nobody");
        assertTrue(json.contains("\"error\""), json);
        assertTrue(json.toLowerCase().contains("not online"), json);
    }

    @Test
    void listOnlineWhenHunterLoggedInShouldIncludeNameAndClass() {
        World world = World.inMemory();
        loginHunter(world, "Hunt");
        String json = DebugInspect.listOnline(world);
        assertTrue(json.contains("\"Hunt\""), json);
        assertTrue(json.contains("\"clazz\":3") || json.contains("\"class\":3"), json);
    }

    @Test
    void worldStatusShouldReportDebugFlagAndOnlineCount() {
        World world = World.inMemory();
        loginHunter(world, "Hunt");
        String json = DebugInspect.worldStatus(world);
        assertTrue(json.contains("\"online\":1"), json);
        assertFalse(world.config.debugMcpEnable());
        assertTrue(json.contains("\"debugMcpEnable\":false"), json);
    }

    @Test
    void recentPacketsWhenRecordedShouldReturnNewestOpcodesForThatPlayer() {
        World world = World.inMemory();
        loginHunter(world, "Hunt");
        DebugPacketRing.record("Hunt", "C2S", 0x12E, "CMSG_CAST_SPELL", 8);
        DebugPacketRing.record("Hunt", "S2C", 0x130, "SMSG_CAST_RESULT", 5);
        String json = DebugInspect.recentPackets(world, "Hunt", 10);
        assertTrue(json.contains("CMSG_CAST_SPELL"), json);
        assertTrue(json.contains("SMSG_CAST_RESULT"), json);
        DebugPacketRing.clear();
    }

    private static Player loginHunter(World world, String name) {
        WorldSession s = new WorldSession(new org.tbc.world.session.PacketSink() {
            @Override
            public void send(int opcode, byte[] payload) {
            }

            @Override
            public void close() {
            }
        }, 1);
        s.injectAccount(ACC);
        Player created = world.characters.create(ACC.id(), name, 3, Player.CLASS_HUNTER, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        org.tbc.common.WowBuffer g = new org.tbc.common.WowBuffer(8);
        g.putU64(created.guid);
        s.handle(world, org.tbc.world.net.wow8606.Opcodes.CMSG_PLAYER_LOGIN, g.array());
        return s.player();
    }
}
