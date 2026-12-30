package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.bdd.WowClientDouble;
import org.tbc.world.companion.Companion;
import org.tbc.world.companion.CompanionIdentityTransfer;
import org.tbc.world.companion.CompanionPartyAddon;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PetHandler;
import org.tbc.world.spell.PetCare;
import org.tbc.world.spell.PetStats;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.effects.PetEffects;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-920 to 932 and 934 to 936: the own beast or demon is out next to a companion, and the pet bar is for the own one. */
class OwnPetBesideCompanionTest extends NpcScriptFixture {
    private static final int LEVEL = 20;
    private static final int BOAR = 113;
    private static final int BOARS = 5;
    private static final int IMP = 416;
    private static final int VOIDWALKER = 1_860;
    private static final int SUMMON_IMP = 688;
    private static final int SUMMON_VOIDWALKER = 697;
    private static final int FIREBOLT = 3_110;
    private static final int TORMENT = 3_716;
    private static final int CALL_PET = 883;
    private static final int DISMISS_PET = 2_641;
    private static final int REVIVE_PET = 982;
    private static final int TAME = 13_481;
    private static final int ALREADY_HAVE_SUMMON = 0x06;
    private static final int DONT_REPORT = 0x19;
    private static final int NO_PET = 0x4F;
    private static final int PET_IS_NOT_DEAD = 11;

    @BeforeEach
    void setUp() {
        p.level = LEVEL;
        world.objectMgr.creatures.put(BOAR, new CreatureTemplate(BOAR, "Boar", 1, MONSTER, 40, 1, 0, "", "", 0,
                "", "", 0, 0, 0, 1, 1, BOARS, 0, 0, 1f, 1f, 0));
        for (int level = LEVEL - 1; level <= LEVEL; level++) {
            world.spells.rules.pets.put(1, level, new PetStats.Level(484, 1, 861, 0, 45, 39, 72, 27, 33));
        }
        spell(CALL_PET, SpellEngine.EFFECT_SUMMON_PET, 0, 0);
        spell(DISMISS_PET, SpellEngine.EFFECT_DISMISS_PET, 0, 0);
        spell(TAME, SpellEngine.EFFECT_TAME_CREATURE, 0, 0);
        spell(FIREBOLT, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 50);
        spell(TORMENT, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 50);
        demon(IMP, SUMMON_IMP, FIREBOLT);
        demon(VOIDWALKER, SUMMON_VOIDWALKER, TORMENT);
        for (String name : List.of("Helper", "Second")) {
            world.characters.save(world.characters.create(client.session().account().id(), name, 1, 1, 0, 1, 1, 1, 1, 0,
                    world.objectMgr));
        }
        p.spells.addAll(List.of(CALL_PET, DISMISS_PET));
        world.addSession(client.session());
    }

    private void demon(int entry, int summon, int knows) {
        world.objectMgr.creatures.put(entry, new CreatureTemplate(entry, "Demon", 1, MONSTER, 40, 1, 0, "", "", 0));
        world.spells.catalog.putTemplate(summon, SpellEngine.EFFECT_SUMMON_PET, 0, 32, 0, 0, 0, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, entry, 0, 0);
        world.spells.rules.pets.put(entry, LEVEL, new PetStats.Level(700, 300, 500, 20, 50, 20, 40, 30, 30));
        world.spells.rules.pets.teach(entry, knows);
        p.spells.add(summon);
    }

    private Companion companion(String name) {
        assertEquals("Companion summoned.", world.companions.summon(world, p, name));
        for (Companion c : p.companions) {
            if (c != null && name.equals(c.snapshot().name)) {
                return c;
            }
        }
        throw new AssertionError("no companion " + name);
    }

    private Creature beast() {
        p.clazz = Player.CLASS_HUNTER;
        Pet pet = new Pet();
        pet.entry = BOAR;
        pet.name = "Truffle";
        pet.petType = Pet.HUNTER_PET;
        pet.level = LEVEL - 1;
        pet.happiness = PetCare.MOOD * 2;
        p.setOwnPet(pet);
        return call(CALL_PET);
    }

    private Creature call(int spell) {
        client.castSpell(world, spell, 1, p.guid);
        Creature body = map.creatures.get(p.ownPet().guid);
        assertNotNull(body, "it stands beside its owner");
        return body;
    }

    private Creature warlockWith(int spell) {
        p.clazz = 9;
        return call(spell);
    }

    private void order(long guid, int action, int type, long target) {
        WowBuffer b = new WowBuffer(20);
        b.putU64(guid);
        b.putU32(action | type << 24);
        b.putU64(target);
        client.handle(world, Opcodes.CMSG_PET_ACTION, b.array());
    }

    /** Whose bar the client shows, 0 without one. */
    private long bar() {
        List<byte[]> bars = packets(Opcodes.SMSG_PET_SPELLS);
        return WowClientDouble.u64le(bars.get(bars.size() - 1), 0);
    }

    private long linked() {
        return p.getGuid(UpdateFields.UNIT_FIELD_SUMMON);
    }

    private void assertHasTheBar(long guid) {
        assertEquals(guid, bar(), "the bar in the client");
        assertEquals(guid, linked());
        assertEquals(guid, p.pet.guid);
    }

    /** TP-SL34-920 */
    @Test
    void theBeastStaysAndKeepsTheBarWhenACompanionComes() {
        Creature boar = beast();
        assertHasTheBar(boar.guid);

        Companion helper = companion("Helper");
        run(500);

        assertHasTheBar(boar.guid);
        assertSame(boar, map.creatures.get(boar.guid));
        assertSame(helper.worldBody(), map.creatures.get(helper.pet().guid));
        assertNull(p.waitingPet);

        world.companions.dismiss(world, p);
        run(500);
        assertHasTheBar(boar.guid);
        assertSame(boar, map.creatures.get(boar.guid));
    }

    /** TP-SL34-921 */
    @Test
    void withoutAnOwnPetTheFirstCompanionHasTheBar() {
        p.clazz = Player.CLASS_HUNTER;
        Companion helper = companion("Helper");
        run(200);
        assertHasTheBar(helper.pet().guid);

        Creature boar = beast();
        assertHasTheBar(boar.guid);
        run(200);
        assertHasTheBar(boar.guid);

        client.castSpell(world, DISMISS_PET, 1, p.guid);
        run(200);
        assertFalse(map.creatures.containsKey(boar.guid));
        assertEquals(helper.pet().guid, bar());
        assertEquals(helper.pet().guid, p.pet.guid);
        assertEquals("Truffle", p.ownPet().name, "Call Pet finds it again");

        boar = call(CALL_PET);
        run(200);
        assertHasTheBar(boar.guid);
    }

    /** TP-SL34-922 */
    @Test
    void aHunterTamesABeastWithACompanionAlong() {
        p.clazz = Player.CLASS_HUNTER;
        companion("Helper");
        Creature wild = place(BOAR, 3);
        wild.level = LEVEL - 1;

        world.spells.bindEffectMap(map);
        PetEffects.tameCreature(world.spells, p, wild);
        run(200);

        assertFalse(wild.alive());
        assertFalse(client.session().hasSeen(wild.guid));
        assertEquals(BOAR, p.ownPet().entry);
        assertHasTheBar(p.ownPet().guid);
        assertNotNull(p.companion);
    }

    /** TP-SL34-923 */
    @Test
    void eachObeysItsOwnOrders() {
        Creature boar = beast();
        Companion helper = companion("Helper");
        Creature first = npc(MONSTER, 6);
        Creature second = npc(MONSTER, -6);
        client.clear();

        order(boar.guid, PetHandler.COMMAND_ATTACK, PetHandler.ACT_COMMAND, first.guid);
        order(helper.pet().guid, PetHandler.COMMAND_ATTACK, PetHandler.ACT_COMMAND, second.guid);
        assertEquals(boar.guid, bar(), "the order to the companion leaves the bar of the beast");
        run(3_000);
        assertEquals(first.guid, boar.victim);
        assertEquals(second.guid, helper.worldBody().victim);
        assertTrue(first.health() < first.maxHealth());
        assertTrue(second.health() < second.maxHealth());

        order(boar.guid, PetHandler.COMMAND_FOLLOW, PetHandler.ACT_COMMAND, 0);
        assertEquals(second.guid, helper.worldBody().victim, "calling the beast back does not stop the companion");
        assertEquals(0, p.pet.victim);

        order(boar.guid, PetHandler.REACT_PASSIVE, PetHandler.ACT_REACTION, 0);
        assertEquals(PetHandler.REACT_PASSIVE, p.pet.reactState);
        assertNotEquals(PetHandler.REACT_PASSIVE, helper.pet().reactState);
        order(helper.pet().guid, PetHandler.COMMAND_STAY, PetHandler.ACT_COMMAND, 0);
        assertEquals(PetHandler.COMMAND_STAY, helper.pet().commandState);
        assertNotEquals(PetHandler.COMMAND_STAY, p.pet.commandState);
    }

    /** TP-SL34-924 */
    @Test
    void theOwnerFightsAsLongAsAnEnemyIsAfterOneOfThem() {
        Creature boar = beast();
        Companion helper = companion("Helper");
        Creature foe = npc(MONSTER, 3);
        p.inCombat = true;

        foe.victim = helper.pet().guid;
        assertTrue(world.combat.hasHostiles(p, List.of(foe)));
        foe.victim = boar.guid;
        assertTrue(world.combat.hasHostiles(p, List.of(foe)));
        foe.victim = 0;
        assertFalse(world.combat.hasHostiles(p, List.of(foe)));
    }

    /** TP-SL34-925 */
    @Test
    void theBeastLearnsFromAKillWithACompanionAlong() {
        beast();
        companion("Helper");
        Creature foe = npc(MONSTER, 3);
        foe.level = LEVEL;
        foe.setHealth(0);

        world.onCreatureKilled(p, foe);

        assertTrue(p.ownPet().experience > 0);
    }

    /** TP-SL34-926 */
    @Test
    void aWarlockChangesDemonsWithACompanionAlong() {
        Companion helper = companion("Helper");
        Creature imp = warlockWith(SUMMON_IMP);
        run(200);
        assertHasTheBar(imp.guid);

        Creature voidwalker = warlockWith(SUMMON_VOIDWALKER);
        run(200);
        assertHasTheBar(voidwalker.guid);
        assertFalse(map.creatures.containsKey(imp.guid));
        assertSame(helper.worldBody(), map.creatures.get(helper.pet().guid));

        order(voidwalker.guid, PetHandler.COMMAND_DISMISS, PetHandler.ACT_COMMAND, 0);
        run(200);
        assertFalse(map.creatures.containsKey(voidwalker.guid));
        assertSame(helper, p.companion, "the button on the bar was for the demon");
        assertHasTheBar(helper.pet().guid);
    }

    /** TP-SL34-927 */
    @Test
    void theCompanionHasTheBarAgainWhenTheDemonDies() {
        Creature imp = warlockWith(SUMMON_IMP);
        Companion helper = companion("Helper");
        imp.setHealth(0);
        run(300);
        assertFalse(map.creatures.containsKey(imp.guid));
        assertHasTheBar(helper.pet().guid);
    }

    /** TP-SL34-928 */
    @Test
    void theBeastIsThereAgainAfterALogoutWithACompanion() {
        beast().setHealth(300);
        companion("Helper");
        run(200);
        long guid = p.guid;
        client.session().logout(world, true);
        assertTrue(map.creatures.values().stream().noneMatch(c -> c.pet), "nobody stays behind");
        client.clear();
        client.login(world, guid);
        p = client.session().player();
        map = world.map(p.mapId, p.instanceId);
        world.addSession(client.session());
        run(200);
        assertEquals("Truffle", p.ownPet().name);
        assertNotNull(map.creatures.get(p.ownPet().guid));
        assertHasTheBar(p.ownPet().guid);
    }

    /** TP-SL34-929 */
    @Test
    void theAddOnHearsWhoseBarItIs() {
        addon("enable");
        companion("Helper");
        assertEquals("0", ownPetTold());
        Creature imp = warlockWith(SUMMON_IMP);
        run(200);
        assertEquals("1", ownPetTold());
        imp.setHealth(0);
        run(300);
        assertEquals("0", ownPetTold());
    }

    /** TP-SL34-930 */
    @Test
    void theBeastDoesNotStayBehindWhenItsHunterPlaysOnAsTheCompanion() {
        Creature boar = beast();
        companion("Helper");
        Player hunter = p;

        assertEquals(CompanionIdentityTransfer.OK, CompanionIdentityTransfer.begin(world, client.session(), 0));

        assertFalse(map.creatures.containsKey(boar.guid));
        assertTrue(world.characters.load(hunter.accountId, hunter.guid, world.objectMgr).pet.returns);
    }

    /** TP-SL34-931 */
    @Test
    void theOtherCompanionGoesOnWhenTheFirstLeaves() {
        Creature boar = beast();
        companion("Helper");
        Companion second = companion("Second");
        world.companions.dismiss(world, p, 0);
        run(200);
        assertHasTheBar(boar.guid);
        Creature foe = npc(MONSTER, 5);
        order(second.pet().guid, PetHandler.COMMAND_ATTACK, PetHandler.ACT_COMMAND, foe.guid);
        run(4_000);
        assertEquals(foe.guid, second.worldBody().victim);
        assertTrue(foe.threatManager.threatOf(second.pet().guid) > 0, "it fights");
        assertArrayEquals(new Companion[] {null, second, null, null}, java.util.Arrays.copyOf(p.companions, 4));
    }

    /** TP-SL34-932 */
    @Test
    void aCompanionDefendsTheOwnPet() {
        Creature boar = beast();
        Companion helper = companion("Helper");
        Creature foe = npc(MONSTER, 4);
        order(boar.guid, PetHandler.COMMAND_ATTACK, PetHandler.ACT_COMMAND, foe.guid);
        run(5_000);
        assertEquals(boar.guid, foe.victim, "it fights with the beast");
        assertEquals(0, p.victim, "and not with the player");
        assertEquals(foe.guid, helper.worldBody().victim);
        assertTrue(foe.threatManager.threatOf(helper.pet().guid) > 0, "it helps");
    }

    /** TP-SL34-934: client 8606 refuses Tame Beast itself while the bit is on, and Call Pet while there is a summon (D-64). */
    @Test
    void theClientLetsAHunterTameAndCallWithACompanionAlong() {
        p.clazz = Player.CLASS_HUNTER;
        companion("Helper");
        run(200);
        assertFalse(clientSeesPetControl(), "Tame Beast is free");

        beast();
        run(200);
        assertTrue(clientSeesPetControl(), "the own beast is a pet");

        client.castSpell(world, DISMISS_PET, 1, p.guid);
        run(200);
        assertFalse(clientSeesPetControl());
        assertEquals(0, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_SUMMON), "Call Pet is free");
        assertEquals(0, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_SUMMON + 1), "both halves (D-46)");

        companion("Second");
        run(200);
        assertEquals(0, linked(), "nor does the next companion take the place");
        assertHasTheBar(call(CALL_PET).guid);
        assertTrue(clientSeesPetControl());
    }

    /** TP-SL34-935 (D-65) */
    @Test
    void withoutABeastThereIsNothingToCallOrRevive() {
        revivable();
        p.clazz = Player.CLASS_HUNTER;
        companion("Helper");
        assertEquals(NO_PET, refusal(CALL_PET));
        assertEquals(NO_PET, refusal(REVIVE_PET));
        assertFalse(client.saw(Opcodes.SMSG_PET_TAME_FAILURE));
    }

    /** TP-SL34-936 */
    @Test
    void aBeastThatLivesIsNotCalledTwiceNorRevived() {
        revivable();
        beast();
        assertEquals(ALREADY_HAVE_SUMMON, refusal(CALL_PET));
        assertEquals(ALREADY_HAVE_SUMMON, refusal(REVIVE_PET));

        client.castSpell(world, DISMISS_PET, 1, p.guid);
        assertEquals(DONT_REPORT, refusal(REVIVE_PET));
        assertEquals(PET_IS_NOT_DEAD, client.payload(Opcodes.SMSG_PET_TAME_FAILURE)[0]);
    }

    private void revivable() {
        world.spells.catalog.putTemplate(REVIVE_PET, SpellEngine.EFFECT_SUMMON_DEAD_PET, 0, 1, 0, 15, 15, 0f, 0, 10_000, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        p.spells.add(REVIVE_PET);
    }

    /** What the client is told when the cast does not even begin. */
    private int refusal(int spell) {
        client.clear();
        client.castSpell(world, spell, 1, p.guid);
        assertFalse(client.saw(Opcodes.SMSG_SPELL_START));
        assertFalse(client.saw(Opcodes.SMSG_SPELL_GO));
        return client.payload(Opcodes.SMSG_CAST_RESULT)[4] & 0xFF;
    }

    private boolean clientSeesPetControl() {
        return (client.valuesField(p.guid, UpdateFields.PLAYER_FIELD_BYTES) & Player.PLAYER_FIELD_BYTE_CONTROLLING_PET) != 0;
    }

    private void addon(String body) {
        CompanionPartyAddon.handleInbound(client.session(), world, CompanionPartyAddon.PREFIX + "\t" + body);
    }

    private String ownPetTold() {
        return packets(Opcodes.SMSG_MESSAGECHAT).stream().map(b -> new String(b, StandardCharsets.ISO_8859_1))
                .filter(text -> text.contains("OwnPet;")).map(text -> text.substring(text.indexOf("OwnPet;") + 7,
                        text.indexOf("OwnPet;") + 8)).reduce((a, b) -> b).orElse("none");
    }
}
