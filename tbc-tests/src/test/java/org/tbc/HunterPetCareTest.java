package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.content.GossipMenuItem;
import org.tbc.world.content.Stables;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PetHandler;
import org.tbc.world.spell.PetCare;
import org.tbc.world.spell.PetStats;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.effects.PetEffects;
import org.tbc.world.world.StockPets;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-547 to 556: the beast of a hunter gets hungry, trusts its owner more or less, learns, forgets and rests. */
class HunterPetCareTest extends NpcScriptFixture {
    private static final int BOAR = 113;
    private static final int BOARS = 5;
    private static final int LEVEL = 20;
    private static final int CALL_PET = 883;
    private static final int TAME = 13_481;
    private static final int FEED = 6_991;
    private static final int MEAL = 1_539;
    private static final int MEAT = 99_700;
    private static final int OLD_MEAT = 99_701;
    private static final int FISH = 99_702;
    private static final int BITE = 99_710;
    private static final int BITE_2 = 99_711;
    private static final int ARMOR = 99_712;
    private static final int TEACH_BITE = 99_720;
    private static final int TEACH_BITE_2 = 99_721;
    private static final int TEACH_ARMOR = 99_722;
    private static final int DISMISS_PET = 2_641;
    private static final int PASSIVE = 0x40;
    private static final int MENU = 4_462;
    private static final int LOYALTY = 8;
    private static final int HAPPINESS = UpdateFields.UNIT_FIELD_POWER5;
    private static final int WRONG_FOOD = 0x82;
    private static final int FOOD_LOWLEVEL = 0x21;
    private static final int AFFECTING_COMBAT = 0;
    private static final int NO_PET = 0x4F;
    private static final int TRAINING_POINTS = 0x7E;

    private Creature boar;

    @BeforeEach
    void hunter() {
        p.clazz = Player.CLASS_HUNTER;
        p.level = LEVEL;
        world.objectMgr.creatures.put(BOAR, new CreatureTemplate(BOAR, "Boar", 1, MONSTER, 40, 1, 0, "", "", 0,
                "", "", 0, 0, 0, 1, 1, BOARS, 0, 0, 1f, 1f, 0));
        for (int level = LEVEL - 1; level <= LEVEL + 1; level++) {
            world.spells.rules.pets.put(1, level, new PetStats.Level(484, 1, 861, 0, 45, 39, 72, 27, 33));
        }
        PetCare care = world.spells.rules.petCare;
        care.putDiet(BOARS, 1);
        care.putFood(MEAT, 1, LEVEL - 5);
        care.putFood(OLD_MEAT, 1, LEVEL - 15);
        care.putFood(FISH, 2, LEVEL);
        care.putPoints(BITE, 4);
        care.putPoints(BITE_2, 9);
        care.putPoints(ARMOR, 5);
        spell(CALL_PET, SpellEngine.EFFECT_SUMMON_PET, 0, 0);
        spell(FEED, SpellEngine.EFFECT_FEED_PET, 0, 0);
        world.spells.catalog.putTemplate(FEED, SpellEngine.EFFECT_FEED_PET, 0, 1, 0, 0, 0, 30f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, MEAL, 0, 0);
        world.spells.catalog.putTemplate(MEAL, SpellEngine.EFFECT_APPLY_AURA, 24, 1, 0, 10_000, 10_000, 30f, 0, 0, 0, 20_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 4, 0, 0, 2_000, 0, 0);
        spell(BITE, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 5);
        spell(BITE_2, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 9);
        spell(ARMOR, SpellEngine.EFFECT_APPLY_AURA, 22, 50);
        world.objectMgr.skillLineAbilities.put(BITE, 203, 0, 0, 0, 0, 0, BITE_2);
        world.objectMgr.skillLineAbilities.put(BITE_2, 203, 0, 0);
        teaches(TEACH_BITE, BITE, 0);
        teaches(TEACH_BITE_2, BITE_2, 0);
        teaches(TEACH_ARMOR, ARMOR, PASSIVE);
        p.spells.add(CALL_PET);
        p.spells.add(FEED);
    }

    private void teaches(int id, int spell, int attributes) {
        spell(id, SpellEngine.EFFECT_LEARN_SPELL, 0, 0);
        world.spells.rules.petSpells.put(id, spell, attributes, 0);
    }

    private Pet beast(int happiness) {
        Pet pet = new Pet();
        pet.entry = BOAR;
        pet.name = "Truffle";
        pet.petType = Pet.HUNTER_PET;
        pet.level = LEVEL;
        pet.happiness = happiness;
        pet.unlearnSec = 1;
        return pet;
    }

    private Pet call(int happiness) {
        p.pet = beast(happiness);
        client.castSpell(world, CALL_PET, 1, p.guid);
        boar = map.creatures.get(p.pet.guid);
        client.clear();
        return p.pet;
    }

    private Item food(int entry, int count) {
        Item it = new Item(world.nextItemGuid(), entry);
        it.slot = p.firstFreeBagSlot();
        it.count = count;
        p.items.put(Guid.low(it.guid), it);
        return it;
    }

    private void feed(Item it) {
        client.clear();
        WowBuffer b = new WowBuffer(24);
        b.putU32(FEED);
        b.putU8(1);
        b.putU32(0x10);
        b.putPackedGuid(UpdateBuilder.itemGuid(it));
        client.handle(world, Opcodes.CMSG_CAST_SPELL, b.array());
    }

    private int refusal() {
        byte[] b = client.payload(Opcodes.SMSG_CAST_RESULT);
        return b == null ? -1 : b[4] & 0xFF;
    }

    private int happiness() {
        return boar.getInt(HAPPINESS);
    }

    private int shownPoints() {
        // The client shows ~value: UNIT_TRAINING_POINTS is -(points + 1).
        return -boar.getInt(UpdateFields.UNIT_TRAINING_POINTS) - 1;
    }

    private void relog() {
        long guid = p.guid;
        client.session().logout(world, true);
        client.clear();
        client.login(world, guid);
        p = client.session().player();
        map = world.map(p.mapId, p.instanceId);
        StockPets.attend(world, p);
        boar = p.pet == null ? null : map.creatures.get(p.pet.guid);
    }

    /** TP-SL34-547 */
    @Test
    void aBeastGetsHungryFasterInAFightAndHitsAsHardAsItIsHappy() {
        Pet pet = call(PetCare.MOOD * 2 + 1_000);
        run(100);
        assertEquals(1.25f, boar.mood);
        run(7_400);
        assertEquals(PetCare.MOOD * 2 + 1_000 - 70 * 125, happiness());
        assertEquals(happiness(), client.valuesField(boar.guid, HAPPINESS));
        assertEquals(1f, boar.mood, "content now");

        boar.setInt(HAPPINESS, 10_000);
        Creature foe = npc(MONSTER, 3);
        pet.victim = foe.guid;
        run(7_500);
        assertEquals(0, happiness(), "one and a half times as much in a fight, and never below zero");
        assertEquals(0.75f, boar.mood);

        boar.setFloat(UpdateFields.UNIT_FIELD_MINDAMAGE, 400);
        boar.setFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE, 400);
        assertEquals(300, blow(foe), 25);
        boar.mood = 1.25f;
        assertEquals(500, blow(foe), 40);
    }

    private int blow(Creature foe) {
        for (int i = 0; i < 50; i++) {
            foe.setHealth(HEALTH);
            var hit = world.combat.swing(boar, foe, world.nowMs(), null);
            if (hit.outcome() == org.tbc.world.combat.MeleeTable.Outcome.HIT) {
                return hit.damage();
            }
        }
        return 0;
    }

    /** TP-SL34-548 */
    @Test
    void foodOfItsOwnKindMakesItHappierUntilItIsDisturbed() {
        call(100_000);
        Item meat = food(MEAT, 2);
        feed(meat);
        assertEquals(1, meat.count);
        assertEquals(1, client.valuesField(UpdateBuilder.itemGuid(meat), UpdateFields.ITEM_FIELD_STACK_COUNT));
        assertTrue(boar.hasAura(MEAL));
        WowBuffer log = new WowBuffer(client.payload(Opcodes.SMSG_SPELLLOGEXECUTE));
        assertEquals(p.guid, log.getPackedGuid());
        assertEquals(List.of(FEED, 1, SpellEngine.EFFECT_FEED_PET, 1, MEAT),
                List.of(log.getU32(), log.getU32(), log.getU32(), log.getU32(), log.getU32()));
        run(4_100);
        assertEquals(100_000 + 2 * 35_000, happiness());

        boar.inCombat = true;
        Creature foe = npc(MONSTER, 3);
        p.pet.victim = foe.guid;
        run(200);
        assertFalse(boar.hasAura(MEAL), "a fight ends the meal");

        feed(meat);
        assertEquals(AFFECTING_COMBAT, refusal());
        assertEquals(1, meat.count);
        map.remove(foe);
        run(100);
        feed(meat);
        assertFalse(p.items.containsValue(meat), "the last one is gone from the bag");
        assertTrue(client.saw(Opcodes.SMSG_DESTROY_OBJECT));
    }

    /** TP-SL34-548 */
    @Test
    void itRefusesWhatItDoesNotEatAndWhatIsTooSimple() {
        feed(food(MEAT, 1));
        assertEquals(NO_PET, refusal());
        call(100_000);
        feed(food(FISH, 1));
        assertEquals(WRONG_FOOD, refusal());
        feed(food(OLD_MEAT, 1));
        assertEquals(FOOD_LOWLEVEL, refusal());
        assertFalse(boar.hasAura(MEAL));

        world.spells.rules.petCare.putFood(OLD_MEAT, 1, LEVEL - 11);
        feed(food(OLD_MEAT, 1));
        run(2_100);
        assertEquals(108_000, happiness(), "simple food does less");
    }

    /** TP-SL34-549 */
    @Test
    void aHappyBeastThatSeesEnoughKillsTrustsItsHunterMore() {
        Pet pet = call(PetCare.MOOD * 3);
        pet.loyaltyPoints = 5_490;
        pet.loyaltyXp = 3;
        run(12_000);
        assertEquals(1, pet.loyalty, "it has not seen enough yet");
        Creature foe = npc(MONSTER, 3);
        foe.level = LEVEL;
        foe.setHealth(0);
        world.onCreatureKilled(p, foe);
        assertEquals(2, pet.loyalty);
        assertEquals(4_500, pet.loyaltyPoints);
        assertEquals(world.objectMgr.levelStats.xpForLevel(LEVEL) / 20, pet.loyaltyXp);
        assertEquals(LEVEL, shownPoints());
        assertEquals(2, client.valuesField(boar.guid, UpdateFields.UNIT_FIELD_BYTES_1) >> LOYALTY & 0xFF);

        relog();
        assertEquals(2, boar.getInt(UpdateFields.UNIT_FIELD_BYTES_1) >> LOYALTY & 0xFF);
        assertEquals(LEVEL, shownPoints());
        assertTrue(p.pet.loyaltyPoints >= 4_500);
    }

    /** TP-SL34-549 */
    @Test
    void aBeastThatIsNeverFedTurnsAwayFromItsHunter() {
        Pet pet = call(0);
        pet.loyalty = 2;
        pet.trainingPoints = LEVEL;
        pet.loyaltyPoints = 10;
        run(12_000);
        assertEquals(1, pet.loyalty);
        assertEquals(0, shownPoints());

        pet.loyaltyPoints = 10;
        run(12_000);
        assertEquals(PetHandler.REACT_PASSIVE, pet.reactState);
        assertEquals(PetHandler.COMMAND_STAY, pet.commandState);
        assertEquals(500, pet.loyaltyPoints, "a second chance");

        world.spells.rules.petCare.roll(() -> 0);
        pet.loyaltyPoints = 10;
        client.clear();
        run(12_000);
        assertTrue(client.saw(Opcodes.SMSG_PET_BROKEN));
        assertNull(p.pet);
        assertFalse(map.creatures.containsKey(boar.guid));
        relog();
        assertNull(p.pet, "it does not come back");
    }

    /** TP-SL34-550 */
    @Test
    void aLessonCostsPointsAndTheNextRankOnlyTheDifference() {
        Pet pet = call(PetCare.MOOD);
        for (int teacher : List.of(TEACH_BITE, TEACH_BITE_2, TEACH_ARMOR)) {
            p.spells.add(teacher);
        }
        client.castSpell(world, TEACH_BITE, 1, p.guid);
        assertEquals(TRAINING_POINTS, refusal());
        pet.trainingPoints = 10;
        client.castSpell(world, TEACH_BITE, 1, p.guid);
        assertEquals(List.of(BITE), pet.spells);
        assertEquals(6, shownPoints());
        client.castSpell(world, TEACH_BITE_2, 1, p.guid);
        assertEquals(List.of(BITE_2), pet.spells);
        assertEquals(1, shownPoints());
        client.clear();
        client.castSpell(world, TEACH_ARMOR, 1, p.guid);
        assertEquals(TRAINING_POINTS, refusal());
        assertEquals(List.of(BITE_2), pet.spells);

        run(100);
        int health = boar.maxHealth();
        world.spells.catalog.putTemplate(ARMOR, SpellEngine.EFFECT_APPLY_AURA, 29, 1, 0, 10, 10, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 2, 0, 0);
        pet.trainingPoints = 6;
        client.castSpell(world, TEACH_ARMOR, 1, p.guid);
        run(100);
        assertEquals(health + 10, boar.maxHealth(), "10 stamina is there at once, the first 20 count for one health each");
        assertEquals(health + 10, client.valuesField(boar.guid, UpdateFields.UNIT_FIELD_MAXHEALTH));

        relog();
        assertEquals(List.of(BITE_2, ARMOR), p.pet.spells);
        assertEquals(1, shownPoints());
    }

    /** TP-SL34-551 */
    @Test
    void aHunterLearnsFromATamedBeast() {
        world.spells.rules.pets.teach(BOAR, BITE);
        world.spells.rules.pets.teach(BOAR, ARMOR);
        Creature wild = place(BOAR, 3);
        wild.level = LEVEL;
        client.clear();
        world.spells.bindEffectMap(map);
        PetEffects.tameCreature(world.spells, p, wild);
        boar = map.creatures.get(p.pet.guid);
        assertEquals(9, boar.getInt(UpdateFields.UNIT_TRAINING_POINTS), "it knows more than it has points for");
        assertTrue(p.spells.contains(TEACH_ARMOR), "a passive spell is seen at once");
        assertTrue(packets(Opcodes.SMSG_LEARNED_SPELL).stream()
                .anyMatch(b -> WowClientDouble.u32le(b, 0) == TEACH_ARMOR));

        Creature foe = npc(MONSTER, 3);
        p.pet.victim = foe.guid;
        run(2_000);
        assertTrue(casts(boar, BITE) > 0);
        assertFalse(p.spells.contains(TEACH_BITE), "not every time");
        world.spells.rules.petCare.roll(() -> 0.05);
        run(2_000);
        assertTrue(p.spells.contains(TEACH_BITE));
    }

    /** TP-SL34-937 (D-87): "Cat", not "Young Stranglethorn Tiger". */
    @Test
    void aTamedBeastIsCalledAfterItsFamily() {
        world.spells.rules.petCare.putFamily(BOARS, "Porker");
        assertEquals("Porker", nameInClient(tamed()));

        world.spells.rules.petCare.putFamily(BOARS, "");
        p.setOwnPet(null);
        assertEquals("Boar", nameInClient(tamed()), "a family without a name");
    }

    /** TP-SL34-938 */
    @Test
    void aHunterNamesABeastOnceAndEverybodyKnowsTheName() {
        world.spells.rules.petCare.putFamily(BOARS, "Porker");
        Creature body = tamed();
        WowClientDouble friend = enter(new World.Account(2, "SECOND", new byte[40], 0, 1,
                "Win", "x86"), "Friend", 1);
        Player other = friend.session().player();
        map.players.get(other.guid).relocate(p.x, p.y, p.z, 0);
        map.reindex(other, other.x, other.y);
        assertTrue(mayBeNamed(body));
        friend.clear();

        name(body, "Bacon");
        assertEquals("Bacon", nameInClient(body));
        assertFalse(mayBeNamed(body));
        assertTrue(friend.valuesField(body.guid, UpdateFields.UNIT_FIELD_PET_NAME_TIMESTAMP) != 0, "asks for the name again");
        assertEquals("Bacon", nameIn(friend, body));

        name(body, "Ham");
        assertEquals("Bacon", nameInClient(body), "once only");

        spell(DISMISS_PET, SpellEngine.EFFECT_DISMISS_PET, 0, 0);
        p.spells.add(DISMISS_PET);
        client.castSpell(world, DISMISS_PET, 1, p.guid);
        client.castSpell(world, CALL_PET, 1, p.guid);
        Creature again = map.creatures.get(p.pet.guid);
        assertEquals("Bacon", nameInClient(again));
        assertFalse(mayBeNamed(again));
    }

    private Creature tamed() {
        Creature wild = place(BOAR, 3);
        wild.level = LEVEL;
        world.spells.bindEffectMap(map);
        PetEffects.tameCreature(world.spells, p, wild);
        return map.creatures.get(p.pet.guid);
    }

    private static boolean mayBeNamed(Creature body) {
        return (body.getInt(UpdateFields.UNIT_FIELD_BYTES_2) >>> 16 & 1) != 0;
    }

    private void name(Creature body, String name) {
        WowBuffer b = new WowBuffer(32);
        b.putU64(body.guid);
        b.putCString(name);
        b.putU8(0);
        client.handle(world, Opcodes.CMSG_PET_RENAME, b.array());
    }

    private String nameInClient(Creature body) {
        return nameIn(client, body);
    }

    private String nameIn(WowClientDouble who, Creature body) {
        WowBuffer ask = new WowBuffer(12);
        ask.putU32(body.getInt(UpdateFields.UNIT_FIELD_PETNUMBER));
        ask.putU64(body.guid);
        who.clear();
        who.handle(world, Opcodes.CMSG_PET_NAME_QUERY, ask.array());
        WowBuffer told = new WowBuffer(who.payload(Opcodes.SMSG_PET_NAME_QUERY_RESPONSE));
        told.getU32();
        return told.getCString();
    }

    /** TP-SL34-552 */
    @Test
    void aPetTrainerMakesItForgetForAPriceThatRises() {
        Pet pet = call(PetCare.MOOD);
        pet.loyalty = 3;
        pet.spells.addAll(List.of(BITE_2, ARMOR));
        pet.actionBar[3] = BITE_2 | 0xC1 << 24;
        world.objectMgr.gossipOptions.put(MENU, List.of(new GossipMenuItem(MENU, 0, 0, "Unlearn", 17, 16, 0, 0, "", 0)));
        Creature trainer = npc(35, 2);
        trainer.npcFlags = 1 | 16;
        world.objectMgr.trainerClass.put(trainer.entry, Player.CLASS_HUNTER);
        world.objectMgr.trainerTypeByEntry.put(trainer.entry, 3);
        world.objectMgr.gossipMenuIds.put(trainer.entry, MENU);
        p.setMoney(5_500);
        assertEquals(1_000, price(trainer));
        unlearn();
        assertEquals(4_500, p.money);
        assertTrue(pet.spells.isEmpty());
        assertEquals(0, pet.actionBar[3]);
        assertEquals(2 * LEVEL, shownPoints());
        client.clear();
        client.gossipHello(world, trainer.guid);
        client.gossipSelect(world, trainer.guid, MENU, 0);
        assertFalse(client.saw(Opcodes.SMSG_PET_UNLEARN_CONFIRM), "nothing left to forget");

        pet.spells.add(BITE);
        assertEquals(5_000, price(trainer));
        unlearn();
        assertTrue(client.saw(Opcodes.SMSG_BUY_FAILED));
        assertEquals(List.of(BITE), pet.spells);
        assertEquals(10_000, PetCare.unlearnCost(cost(pet, 5_000), 10));
        assertEquals(20_000, PetCare.unlearnCost(cost(pet, 10_000), 10));
        assertEquals(100_000, PetCare.unlearnCost(cost(pet, 100_000), 10));
        assertEquals(1_000, PetCare.unlearnCost(cost(pet, 100_000), 86_410));
    }

    private static Pet cost(Pet pet, int last) {
        pet.unlearnCost = last;
        pet.unlearnSec = 10;
        return pet;
    }

    private int price(Creature trainer) {
        client.clear();
        client.gossipHello(world, trainer.guid);
        client.gossipSelect(world, trainer.guid, MENU, 0);
        WowBuffer b = new WowBuffer(client.payload(Opcodes.SMSG_PET_UNLEARN_CONFIRM));
        assertEquals(p.pet.guid, b.getU64());
        return b.getU32();
    }

    private void unlearn() {
        send(Opcodes.CMSG_PET_UNLEARN, p.pet.guid);
    }

    private void send(int opcode, long guid, int... more) {
        client.clear();
        WowBuffer b = new WowBuffer(16);
        b.putU64(guid);
        for (int value : more) {
            b.putU32(value);
        }
        client.handle(world, opcode, b.array());
    }

    private record Row(int number, int entry, int level, String name, int loyalty, int slot) {
    }

    private List<Row> stable(Creature master, int bought) {
        send(Opcodes.MSG_LIST_STABLED_PETS, master.guid);
        WowBuffer b = new WowBuffer(client.payload(Opcodes.MSG_LIST_STABLED_PETS));
        assertEquals(master.guid, b.getU64());
        int count = b.getU8();
        assertEquals(bought, b.getU8());
        List<Row> rows = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            rows.add(new Row(b.getU32(), b.getU32(), b.getU32(), b.getCString(), b.getU32(), b.getU8()));
        }
        assertEquals(0, b.remaining());
        return rows;
    }

    private int answer() {
        return client.payload(Opcodes.SMSG_STABLE_RESULT)[0];
    }

    private Creature master() {
        Creature c = npc(35, 2);
        c.npcFlags = 1 | Stables.UNIT_NPC_FLAG_STABLEMASTER;
        world.objectMgr.gossipOptions.put(MENU, List.of(
                new GossipMenuItem(MENU, 0, 0, "Stable", 14, Stables.UNIT_NPC_FLAG_STABLEMASTER, 0, 0, "", 0)));
        world.objectMgr.gossipMenuIds.put(c.entry, MENU);
        return c;
    }

    /** TP-SL34-553 */
    @Test
    void aStableMasterKeepsTwoBeasts() {
        Pet truffle = call(PetCare.MOOD);
        truffle.loyalty = 4;
        Creature master = master();
        client.gossipHello(world, master.guid);
        client.gossipSelect(world, master.guid, MENU, 0);
        assertTrue(client.saw(Opcodes.MSG_LIST_STABLED_PETS));
        send(Opcodes.CMSG_STABLE_PET, master.guid);
        assertEquals(6, answer(), "no place yet");
        p.setMoney(499);
        send(Opcodes.CMSG_BUY_STABLE_SLOT, master.guid);
        assertEquals(1, answer());
        p.setMoney(50_500);
        send(Opcodes.CMSG_BUY_STABLE_SLOT, master.guid);
        assertEquals(10, answer());
        assertEquals(50_000, p.money);
        send(Opcodes.CMSG_BUY_STABLE_SLOT, master.guid);
        assertEquals(0, p.money);
        send(Opcodes.CMSG_BUY_STABLE_SLOT, master.guid);
        assertEquals(6, answer(), "there are two");

        assertEquals(List.of(new Row(Guid.low(p.guid), BOAR, LEVEL, "Truffle", 4, 1)), stable(master, 2));
        send(Opcodes.CMSG_STABLE_PET, master.guid);
        assertEquals(8, answer());
        assertNull(p.pet);
        assertFalse(map.creatures.containsKey(boar.guid));
        assertTrue(client.saw(Opcodes.SMSG_DESTROY_OBJECT));

        relog();
        assertNull(p.pet, "it stays in the stable");
        master = master();
        call(PetCare.MOOD).name = "Acorn";
        List<Row> rows = stable(master, 2);
        assertEquals(List.of("Acorn", "Truffle"), rows.stream().map(Row::name).toList());
        assertEquals(List.of(1, 2), rows.stream().map(Row::slot).toList());

        send(Opcodes.CMSG_STABLE_SWAP_PET, master.guid, rows.get(1).number());
        assertEquals(9, answer());
        StockPets.attend(world, p);
        assertEquals("Truffle", p.pet.name);
        assertEquals(4, p.pet.loyalty);
        assertTrue(map.creatures.containsKey(p.pet.guid));
        assertFalse(map.creatures.containsKey(boar.guid));
        send(Opcodes.CMSG_STABLE_PET, master.guid);
        rows = stable(master, 2);
        assertEquals(List.of(2, 3), rows.stream().map(Row::slot).toList());
        send(Opcodes.CMSG_UNSTABLE_PET, master.guid, rows.get(0).number());
        StockPets.attend(world, p);
        assertEquals("Acorn", p.pet.name);
        assertEquals(1, map.creatures.values().stream().filter(c -> c.playerControlledPet).count());
    }

    /** TP-SL34-553 */
    @Test
    void theStableNeedsItsMasterALivingBeastAndAHunter() {
        call(PetCare.MOOD);
        p.stableSlots = 1;
        Creature other = npc(35, 2);
        send(Opcodes.CMSG_STABLE_PET, other.guid);
        assertEquals(6, answer());
        Creature master = master();
        send(Opcodes.CMSG_UNSTABLE_PET, master.guid, 12);
        assertEquals(6, answer());
        boar.setHealth(0);
        StockPets.attend(world, p);
        send(Opcodes.CMSG_STABLE_PET, master.guid);
        assertEquals(6, answer());
        assertEquals(10, client.payload(Opcodes.SMSG_PET_TAME_FAILURE)[0]);
        p.clazz = Player.CLASS_MAGE;
        send(Opcodes.MSG_LIST_STABLED_PETS, master.guid);
        assertFalse(client.saw(Opcodes.MSG_LIST_STABLED_PETS));
    }

    /** TP-SL34-554 */
    @Test
    void anAbandonedBeastIsGoneForGood() {
        call(PetCare.MOOD);
        send(Opcodes.CMSG_PET_ABANDON, 12);
        assertNotNull(p.pet);
        send(Opcodes.CMSG_PET_ABANDON, boar.guid);
        assertNull(p.pet);
        assertFalse(map.creatures.containsKey(boar.guid));
        relog();
        assertNull(p.pet);
    }

    /** TP-SL34-555 */
    @Test
    void theBeastStaysWhileACompanionIsOut() {
        Pet pet = call(PetCare.MOOD);
        boar.setHealth(300);
        world.characters.save(world.characters.create(client.session().account().id(), "Helper", 1, 1, 0, 1, 1, 1, 1, 0,
                world.objectMgr));
        world.companions.summon(world, p, "Helper");
        assertNotNull(p.companion);
        assertTrue(map.creatures.containsKey(boar.guid));
        assertSame(pet, p.ownPet());
        send(Opcodes.CMSG_PET_ABANDON, p.companion.pet().guid);
        assertNotNull(p.companion, "a companion is no pet to abandon");
        run(1_000);

        world.companions.dismiss(world, p);
        run(100);
        StockPets.attend(world, p);
        assertSame(pet, p.pet);
        boar = map.creatures.get(pet.guid);
        assertEquals(300, boar.health(), 70);

        world.companions.summon(world, p, "Helper");
        relog();
        assertEquals("Truffle", p.ownPet().name, "nor is it lost at a logout");
    }

    /** TP-SL34-556 */
    @Test
    void aBeastThatDiesIsLessHappy() {
        call(PetCare.MOOD * 2);
        boar.setHealth(0);
        StockPets.attend(world, p);
        StockPets.attend(world, p);
        assertEquals(PetCare.MOOD, happiness());
        assertEquals(PetCare.MOOD, client.valuesField(boar.guid, HAPPINESS));
    }
}
