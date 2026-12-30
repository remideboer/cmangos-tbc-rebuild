package org.tbc;

import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.companion.Companion;
import org.tbc.world.companion.CompanionPartyAddon;
import org.tbc.world.companion.CompanionService;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PetHandler;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CompanionPartyBarP0Test {
    private static final String WIRE_PREFIX = "CompanionBar";
    private static final Account ACCOUNT =
            new Account(1, "COMPANION_UI", new byte[40], 0, 1, "Win", "x86");

    @Test
    void tpCompUi001EnableShouldPushInactiveThenSummonedCharacterState() {
        assertTrue(CompanionPartyAddon.PREFIX.length() <= 16,
                "TBC SendAddonMessage prefixes are limited to 16 characters");
        Fixture f = fixture();
        sendAddon(f.client, f.world, "enable");
        assertTrue(chatBodies(f.client).contains(WIRE_PREFIX + "\tState;1;0"));
        assertTrue(chatBodies(f.client).contains(WIRE_PREFIX + "\tState;2;0"));
        assertTrue(chatBodies(f.client).contains(WIRE_PREFIX + "\tState;3;0"));
        assertTrue(chatBodies(f.client).contains(WIRE_PREFIX + "\tState;4;0"));

        f.client.clear();
        assertEquals(CompanionService.OK_SUMMON,
                f.world.companions.summon(f.world, f.owner, "Acantha"));

        String state = lastCompanionState(f.client, 1);
        String[] fields = state.split(";");
        assertEquals(WIRE_PREFIX + "\tState", fields[0]);
        assertEquals("1", fields[1]);
        assertEquals("1", fields[2]);
        assertEquals("Acantha", fields[3]);
        assertEquals(18, fields.length, state);
        assertEquals("2,7", fields[4]);
        assertEquals(SpellEngine.FIREBALL + "," + PetHandler.ACT_ENABLED, fields[7]);
        assertEquals("0,6", fields[13]);
        assertEquals("1", fields[14], "commandState Follow");
        assertEquals("1", fields[15], "reactState Defensive");
        assertEquals("1", fields[16], "race");
        assertEquals("0", fields[17], "gender");

        f.client.clear();
        f.world.companions.dismiss(f.world, f.owner);
        assertTrue(chatBodies(f.client).contains(WIRE_PREFIX + "\tState;1;0"));
    }

    @Test
    void tpCompUi001EnableWhisperAfterSummonShouldReturnActiveState() {
        Fixture f = fixture();
        assertEquals(CompanionService.OK_SUMMON,
                f.world.companions.summon(f.world, f.owner, "Acantha"));
        f.client.clear();

        sendAddon(f.client, f.world, "enable");

        assertTrue(lastCompanionState(f.client, 1).startsWith(WIRE_PREFIX + "\tState;1;1;Acantha;"));
    }

    /**
     * CompanionPartyBar vitals — after summon, push Vitals for slot 1 with
     * health/mana/rage/focus plus level/xp/nextXp for the addon StatusBars.
     */
    @Test
    void tpCompUiVitalsWhenSummonedShouldPushHealthManaRageFocus() {
        Fixture f = fixture();
        sendAddon(f.client, f.world, "enable");
        f.client.clear();
        assertEquals(CompanionService.OK_SUMMON,
                f.world.companions.summon(f.world, f.owner, "Acantha"));

        String vitals = lastCompanionVitals(f.client, 1);
        assertTrue(vitals.startsWith(WIRE_PREFIX + "\tVitals;1;"), vitals);
        String[] fields = vitals.split(";");
        // CompanionBar\tVitals ; slot ; hp ; maxHp ; mana ; maxMana ; rage ; maxRage ; focus ; maxFocus ; level ; xp ; nextXp
        assertEquals(13, fields.length, vitals);
        assertEquals("1", fields[1]);
        int hp = Integer.parseInt(fields[2]);
        int maxHp = Integer.parseInt(fields[3]);
        assertTrue(maxHp > 0 && hp > 0 && hp <= maxHp, vitals);
        int maxMana = Integer.parseInt(fields[5]);
        assertTrue(maxMana > 0, "mage companion should have mana: " + vitals);
        assertTrue(Integer.parseInt(fields[4]) <= maxMana, vitals);
        assertTrue(Integer.parseInt(fields[6]) >= 0, vitals);
        assertTrue(Integer.parseInt(fields[7]) >= 0, vitals);
        assertTrue(Integer.parseInt(fields[8]) >= 0, vitals);
        assertTrue(Integer.parseInt(fields[9]) >= 0, vitals);
        Companion c = CompanionService.companionAt(f.owner, 0);
        Player snap = c.snapshot();
        assertEquals(snap.level, Integer.parseInt(fields[10]), vitals);
        assertEquals(snap.experience.xp, Integer.parseInt(fields[11]), vitals);
        assertEquals(snap.getInt(UpdateFields.PLAYER_NEXT_LEVEL_XP), Integer.parseInt(fields[12]), vitals);
        assertTrue(Integer.parseInt(fields[12]) > 0, vitals);
    }

    @Test
    void tpCompUiVitalsWhenAwardedXpShouldPushUpdatedVitals() {
        Fixture f = fixture();
        sendAddon(f.client, f.world, "enable");
        assertEquals(CompanionService.OK_SUMMON,
                f.world.companions.summon(f.world, f.owner, "Acantha"));
        Companion c = CompanionService.companionAt(f.owner, 0);
        int xpBefore = c.snapshot().experience.xp;
        f.client.clear();

        f.world.companions.awardXp(f.world, f.owner, c, 50);

        String vitals = lastCompanionVitals(f.client, 1);
        assertTrue(vitals.startsWith(WIRE_PREFIX + "\tVitals;1;"), vitals);
        String[] fields = vitals.split(";");
        assertEquals(13, fields.length, vitals);
        int xpAfter = Integer.parseInt(fields[11]);
        assertTrue(xpAfter > xpBefore, "expected xp push after award: before=" + xpBefore + " wire=" + vitals);
        assertEquals(c.snapshot().experience.xp, xpAfter, vitals);
        assertEquals(c.snapshot().level, Integer.parseInt(fields[10]), vitals);
        assertEquals(c.snapshot().getInt(UpdateFields.PLAYER_NEXT_LEVEL_XP), Integer.parseInt(fields[12]), vitals);
    }

    /** {@code .threat}: one chat line per attacker of the selected enemy, highest first. */
    @Test
    void threatCommandWhenEnemySelectedShouldListOwnerAndCompanionWithAmounts() {
        Fixture f = fixture();
        assertEquals(CompanionService.OK_SUMMON,
                f.world.companions.summon(f.world, f.owner, "Acantha"));
        Creature body = CompanionService.companionAt(f.owner, 0).worldBody();
        Creature mob = f.world.objectMgr.spawnCreature(6, f.owner.mapId, f.owner.x, f.owner.y, f.owner.z, 0,
                f.world.scripts);
        f.world.map(f.owner.mapId, f.owner.instanceId).add(mob);
        assertEquals(List.of("Select an enemy first."), chat(f, ".threat"));
        WowBuffer select = new WowBuffer(8);
        select.putU64(mob.guid);
        f.client.handle(f.world, Opcodes.CMSG_SET_SELECTION, select.array());
        assertEquals(List.of(mob.name + " has no threat list: it is not in combat."), chat(f, ".threat"));

        mob.threatManager.add(body, 200f);
        mob.threatManager.add(f.owner, 50f);
        mob.victim = body.guid;
        body.victim = mob.guid;

        List<String> expected = List.of("Threat on " + mob.name + ":",
                "1. Acantha 200 (100%) - has aggro", "2. You 50 (25%)");
        assertEquals(expected, chat(f, ".threat"));
        select = new WowBuffer(8);
        select.putU64(body.guid);
        f.client.handle(f.world, Opcodes.CMSG_SET_SELECTION, select.array());
        assertEquals(expected, chat(f, ".threat"), "a selected companion shows the enemy it fights");
    }

    private static List<String> chat(Fixture f, String command) {
        f.client.clear();
        f.client.say(f.world, command);
        return chatBodies(f.client);
    }

    /** Custom kill XP by rank: a companion earns the elite amount at its own level, like its owner. */
    @Test
    void killWhenEliteShouldTripleTheXpOfOwnerAndCompanion() {
        Fixture f = fixture();
        assertEquals(CompanionService.OK_SUMMON,
                f.world.companions.summon(f.world, f.owner, "Acantha"));
        Player companion = CompanionService.companionAt(f.owner, 0).snapshot();
        Creature elite = f.world.objectMgr.spawnCreature(6, f.owner.mapId, f.owner.x, f.owner.y, f.owner.z, 0,
                f.world.scripts);
        elite.rank = 1;
        elite.level = f.owner.level;
        f.world.map(f.owner.mapId, f.owner.instanceId).add(elite);
        int ownerBefore = f.owner.experience.xp;
        int companionBefore = companion.experience.xp;
        companion.level = f.owner.level;

        f.world.onCreatureKilledBySpell(f.owner, elite);

        assertEquals(ownerBefore + 9, f.owner.experience.xp);
        assertEquals(companionBefore + 9, companion.experience.xp);
    }

    /**
     * TP-COMP-UI-008 — after companion tanks a mob, push Threat;slot;pct;status (3 = has aggro).
     * When owner overtakes threat, status drops and pct reflects body/highest ratio.
     */
    @Test
    void tpCompUi008ThreatWhenCompanionTanksShouldPushPctAndStatusTanking() {
        Fixture f = fixture();
        Player warrior = f.world.characters.create(ACCOUNT.id(), "TankAlt", 1, Player.CLASS_WARRIOR, 0,
                1, 1, 1, 1, 0, f.world.objectMgr);
        f.world.characters.save(warrior);
        sendAddon(f.client, f.world, "enable");
        assertEquals(CompanionService.OK_SUMMON,
                f.world.companions.summon(f.world, f.owner, "TankAlt"));
        Creature body = CompanionService.companionAt(f.owner, 0).worldBody();
        body.x = f.owner.x;
        body.y = f.owner.y;
        body.z = f.owner.z;
        Creature mob = new Creature();
        mob.guid = 0xF1300000000000DDL;
        mob.setHealth(50_000);
        mob.mapId = f.owner.mapId;
        mob.x = f.owner.x;
        mob.y = f.owner.y;
        mob.z = f.owner.z;
        f.world.map(f.owner.mapId, f.owner.instanceId).add(mob);
        f.owner.victim = mob.guid;
        f.client.clear();

        org.tbc.world.companion.CompanionBehavior.tick(f.world, f.owner, 50);
        org.tbc.world.companion.CompanionPartyAddon.pushVitals(f.client.session(), f.world);

        String threat = lastCompanionThreat(f.client, 1);
        assertTrue(threat.startsWith(WIRE_PREFIX + "\tThreat;1;"), threat);
        String[] fields = threat.split(";");
        assertEquals(4, fields.length, threat);
        int pct = Integer.parseInt(fields[2]);
        int status = Integer.parseInt(fields[3]);
        assertEquals(100, pct, threat);
        assertEquals(3, status, "companion has aggro: " + threat);

        f.client.clear();
        float bodyThreat = mob.threatManager.threatOf(body);
        mob.threatManager.add(f.owner, bodyThreat + 100f);
        org.tbc.world.companion.CompanionPartyAddon.pushVitals(f.client.session(), f.world);
        threat = lastCompanionThreat(f.client, 1);
        fields = threat.split(";");
        pct = Integer.parseInt(fields[2]);
        status = Integer.parseInt(fields[3]);
        assertTrue(pct < 100, "owner overtook: " + threat);
        assertTrue(status < 3, "not tanking: " + threat);
    }

    @Test
    void tpCompUiVitalsWhenWarriorAssistHitShouldPushIncreasedRage() {
        Fixture f = fixture();
        Player warrior = f.world.characters.create(ACCOUNT.id(), "WarAlt", 1, Player.CLASS_WARRIOR, 0,
                1, 1, 1, 1, 0, f.world.objectMgr);
        f.world.characters.save(warrior);
        sendAddon(f.client, f.world, "enable");
        assertEquals(CompanionService.OK_SUMMON,
                f.world.companions.summon(f.world, f.owner, "WarAlt"));
        Creature body = CompanionService.companionAt(f.owner, 0).worldBody();
        body.x = f.owner.x;
        body.y = f.owner.y;
        body.z = f.owner.z;
        Creature mob = new Creature();
        mob.guid = 0xF1300000000000CCL;
        mob.setHealth(50_000);
        mob.mapId = f.owner.mapId;
        mob.x = f.owner.x;
        mob.y = f.owner.y;
        mob.z = f.owner.z;
        f.world.map(f.owner.mapId, f.owner.instanceId).add(mob);
        f.owner.victim = mob.guid;
        f.client.clear();

        org.tbc.world.companion.CompanionBehavior.tick(f.world, f.owner, 50);

        String vitals = lastCompanionVitals(f.client, 1);
        assertTrue(vitals.startsWith(WIRE_PREFIX + "\tVitals;1;"), vitals);
        String[] fields = vitals.split(";");
        assertEquals(13, fields.length, vitals);
        int rage = Integer.parseInt(fields[6]);
        int maxRage = Integer.parseInt(fields[7]);
        assertEquals(100, maxRage, "rage bar must use display units (tenths/10), not 1000: " + vitals);
        assertTrue(rage > 0 && rage <= 100, "assist hit rage must be in 0..100 display units: " + vitals);
    }

    @Test
    void tpCompUi002ActionShouldUseValidatedPetHandlerSlot() {
        Fixture f = fixture();
        sendAddon(f.client, f.world, "enable");
        f.world.companions.summon(f.world, f.owner, "Acantha");
        Creature target = new Creature();
        target.guid = 0xF1300000000000AAL;
        target.mapId = f.owner.mapId;
        target.setHealth(100);
        f.world.map(f.owner.mapId, f.owner.instanceId).add(target);

        sendAddon(f.client, f.world, "Action;1;0xF1300000000000AA");

        assertEquals(target.guid, f.owner.pet.victim);
        assertTrue(lastCompanionState(f.client, 1).startsWith(WIRE_PREFIX + "\tState;1;1;Acantha;"));
    }

    @Test
    void tpCompUi003MalformedActionShouldBeIgnored() {
        Fixture f = fixture();
        sendAddon(f.client, f.world, "enable");
        f.world.companions.summon(f.world, f.owner, "Acantha");

        sendAddon(f.client, f.world, "Action;0;not-a-guid");
        sendAddon(f.client, f.world, "Action;11;1");

        assertEquals(0L, f.owner.pet.victim);
    }

    @Test
    void tpCompUi004AutocastToggleShouldFlipSlotAndPushState() {
        Fixture f = fixture();
        sendAddon(f.client, f.world, "enable");
        f.world.companions.summon(f.world, f.owner, "Acantha");
        f.client.clear();

        sendAddon(f.client, f.world, "Autocast;4");

        assertEquals(SpellEngine.FIREBALL + "," + PetHandler.ACT_DISABLED,
                lastCompanionState(f.client, 1).split(";")[7]);
        assertEquals(PetHandler.ACT_DISABLED, (f.owner.pet.actionBar[3] >>> 24) & 0xFF);

        f.client.clear();
        sendAddon(f.client, f.world, "Autocast;4");

        assertEquals(SpellEngine.FIREBALL + "," + PetHandler.ACT_ENABLED,
                lastCompanionState(f.client, 1).split(";")[7]);
        assertEquals(PetHandler.ACT_ENABLED, (f.owner.pet.actionBar[3] >>> 24) & 0xFF);
    }

    @Test
    void tpCompUi004AutocastOnCommandEmptyOrMalformedSlotShouldBeIgnored() {
        Fixture f = fixture();
        sendAddon(f.client, f.world, "enable");
        f.world.companions.summon(f.world, f.owner, "Acantha");
        int[] before = f.owner.pet.actionBar.clone();

        sendAddon(f.client, f.world, "Autocast;1");
        sendAddon(f.client, f.world, "Autocast;7");
        sendAddon(f.client, f.world, "Autocast;x");
        sendAddon(f.client, f.world, "Autocast;4;extra");

        assertArrayEquals(before, f.owner.pet.actionBar);
    }

    @Test
    void tpCompUiInvNormalPetShouldRemainOutsideCompanionAddon() {
        Fixture f = fixture();
        f.owner.clazz = PetHandler.CLASS_HUNTER;
        WowBuffer summonPet = new WowBuffer(20);
        summonPet.putU64(0);
        summonPet.putU32(PetHandler.COMMAND_FOLLOW | (PetHandler.ACT_COMMAND << 24));
        summonPet.putU64(0);
        f.client.handle(f.world, Opcodes.CMSG_PET_ACTION, summonPet.array());
        long petGuid = f.owner.pet.guid;
        f.client.clear();

        sendAddon(f.client, f.world, "enable");
        sendAddon(f.client, f.world, "Action;1;1");

        assertTrue(chatBodies(f.client).contains(WIRE_PREFIX + "\tState;1;0"));
        assertEquals(petGuid, f.owner.pet.guid);
        assertEquals(0L, f.owner.pet.victim);
    }

    @Test
    void tpCompUi007SecondCompanionShouldPushStateSlot2AndAcceptAction() {
        Fixture f = fixture();
        Player right = f.world.characters.create(ACCOUNT.id(), "RightAlt", 1, Player.CLASS_MAGE, 0,
                1, 1, 1, 1, 0, f.world.objectMgr);
        right.spells.add(SpellEngine.FIREBALL);
        right.actionButtons[0] = SpellEngine.FIREBALL;
        f.world.characters.save(right);
        sendAddon(f.client, f.world, "enable");
        f.world.companions.summon(f.world, f.owner, "Acantha", 0);
        f.client.clear();
        f.world.companions.summon(f.world, f.owner, "RightAlt", 1);

        assertTrue(lastCompanionState(f.client, 2).startsWith(WIRE_PREFIX + "\tState;2;1;RightAlt;"));
        Creature target = new Creature();
        target.guid = 0xF1300000000000BBL;
        target.mapId = f.owner.mapId;
        target.setHealth(100);
        f.world.map(f.owner.mapId, f.owner.instanceId).add(target);
        sendAddon(f.client, f.world, "Action;2;1;0xF1300000000000BB");
        assertEquals(target.guid, f.owner.companions[1].pet().victim);
        assertEquals(f.owner.companions[0].pet().guid, f.owner.pet.guid);
    }

    private static Fixture fixture() {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        world.addSession(client.connect(ACCOUNT));
        Player owner = world.characters.create(ACCOUNT.id(), "Owner", 1, 1, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        client.login(world, owner.guid);
        Player alt = world.characters.create(ACCOUNT.id(), "Acantha", 1, Player.CLASS_MAGE, 0,
                1, 1, 1, 1, 0, world.objectMgr);
        alt.spells.add(SpellEngine.FIREBALL);
        alt.actionButtons[0] = SpellEngine.FIREBALL;
        world.characters.save(alt);
        client.clear();
        return new Fixture(world, client, client.session().player());
    }

    private static void sendAddon(WowClientDouble client, World world, String body) {
        WowBuffer packet = new WowBuffer(96);
        packet.putU32(0x07);
        packet.putU32(0xFFFFFFFF);
        packet.putCString(client.session().player().name);
        packet.putCString(WIRE_PREFIX + "\t" + body);
        client.handle(world, Opcodes.CMSG_MESSAGECHAT, packet.array());
    }

    private static String lastCompanionState(WowClientDouble client, int slot) {
        String prefix = WIRE_PREFIX + "\tState;" + slot + ";";
        List<String> messages = chatBodies(client);
        for (int i = messages.size() - 1; i >= 0; i--) {
            if (messages.get(i).startsWith(prefix)) {
                return messages.get(i);
            }
        }
        return "";
    }

    private static String lastCompanionVitals(WowClientDouble client, int slot) {
        String prefix = WIRE_PREFIX + "\tVitals;" + slot + ";";
        List<String> messages = chatBodies(client);
        for (int i = messages.size() - 1; i >= 0; i--) {
            if (messages.get(i).startsWith(prefix)) {
                return messages.get(i);
            }
        }
        return "";
    }

    private static String lastCompanionThreat(WowClientDouble client, int slot) {
        String prefix = WIRE_PREFIX + "\tThreat;" + slot + ";";
        List<String> messages = chatBodies(client);
        for (int i = messages.size() - 1; i >= 0; i--) {
            if (messages.get(i).startsWith(prefix)) {
                return messages.get(i);
            }
        }
        return "";
    }

    private static List<String> chatBodies(WowClientDouble client) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < client.opcodes.size(); i++) {
            if (client.opcodes.get(i) != Opcodes.SMSG_MESSAGECHAT) {
                continue;
            }
            WowBuffer packet = new WowBuffer(client.payloads.get(i));
            packet.getU8();
            packet.getU32();
            packet.getU64();
            packet.getU32();
            packet.getU64();
            packet.getU32();
            out.add(packet.getCString());
        }
        return out;
    }

    private record Fixture(World world, WowClientDouble client, Player owner) {
    }
}
