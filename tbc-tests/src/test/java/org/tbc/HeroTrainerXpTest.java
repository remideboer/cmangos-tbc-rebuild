package org.tbc;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.classless.ClasslessConfig;
import org.tbc.world.classless.HeroClassUnlock;
import org.tbc.world.classless.HeroTrainerXp;
import org.tbc.world.content.Content;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Experience;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** docs/features/hero-trainer-xp-and-tiers.md: what a Hero sees and pays at a class trainer. */
class HeroTrainerXpTest {
    private static final Account ACC = new Account(1, "PLAYER", new byte[40], 0, 1, "Win", "x86");
    private static final int RED = 1;
    private static final int GREEN = 0;
    /** Battle Shout rank 2: required level 12, so tier 2 and 24 XP. */
    private static final int SPELL = Content.SPELL_BATTLE_SHOUT_RANK2;
    private static final int WARRIOR = 1;

    private World world;
    private WowClientDouble client;
    private Player p;
    private Creature trainer;

    private record Offer(int state, int copper) {}

    private record Option(int index, String text, int boxMoney, String boxText) {}

    @BeforeEach
    void heroAtTheWarriorTrainer() {
        HeroTrainerXp.setEnabled(true);
        world = World.inMemory();
        client = new WowClientDouble();
        client.connect(ACC);
        enter(ClasslessConfig.CLASS_CLASSLESS, "Learner");
        p.rewardedQuests.add(HeroClassUnlock.QUEST_HEROS_FIRST_LESSON);
        p.rewardedQuests.add(HeroClassUnlock.QUEST_RALLY_THE_LINE);
        p.spells.add(Content.SPELL_BATTLE_SHOUT);
        p.level = 12;
        p.setMoney(0);
    }

    @AfterEach
    void off() {
        HeroTrainerXp.setEnabled(false);
    }

    @Test
    void openTierThenLearnShouldSpendXpFromTheBarAndNoCopper() {
        xp(130);
        assertNull(list().get(SPELL), "levels 10-19 are not open yet");
        Option tier = tierOption();
        assertEquals("Open training for levels 10-19 (100 XP)", tier.text());
        assertFalse(tier.boxText().isEmpty(), "the client asks for confirmation");

        select(tier);
        assertEquals(30, client.valuesField(p.guid, UpdateFields.PLAYER_XP));
        assertEquals(new Offer(GREEN, 0), offers().get(SPELL));
        assertTrue(greeting().startsWith("You have 30 XP. A spell costs 2 XP per required level"), greeting());

        client.clear();
        buy();
        assertTrue(client.saw(Opcodes.SMSG_TRAINER_BUY_SUCCEEDED));
        assertEquals(6, client.valuesField(p.guid, UpdateFields.PLAYER_XP));
        assertTrue(greeting().startsWith("You have 6 XP."), "the list is sent again");
        assertTrue(p.spells.contains(SPELL));
        assertEquals(12, p.level);
        assertEquals(0, p.money);
    }

    @Test
    void tierWhenXpIsShortShouldStayClosedAndSayWhy() {
        xp(99);
        select(tierOption());
        assertEquals(99, p.experience.xp);
        String chat = new String(client.payload(Opcodes.SMSG_MESSAGECHAT), java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(chat.contains("Levels 10-19 cost 100 XP; you have 99."), chat);
        assertNull(list().get(SPELL));
        client.clear();
        buy();
        assertFalse(client.saw(Opcodes.SMSG_TRAINER_BUY_SUCCEEDED), "a closed tier cannot be bought past the list");
    }

    @Test
    void spellWhenXpIsShortShouldBeRedAndRefused() {
        p.hero.heroTrainerTiers.open(WARRIOR, 2);
        xp(23);
        assertEquals(new Offer(RED, 0), list().get(SPELL));
        client.clear();
        buy();
        assertFalse(client.saw(Opcodes.SMSG_TRAINER_BUY_SUCCEEDED));
        assertEquals(23, p.experience.xp);
    }

    @Test
    void tierWhenLevelIsTooLowShouldNotBeOffered() {
        p.level = 9;
        xp(390);
        assertNull(tierOption());
    }

    /** Trainers in a starting area teach up to level 6 only; a tier bought there would open an empty list. */
    @Test
    void tierWhenTrainerHasNoSpellsBeyondShouldNotBeOffered() {
        p.hero.heroTrainerTiers.open(WARRIOR, 6);
        p.level = 60;
        xp(900);
        assertNull(tierOption());
    }

    @Test
    void tierWhenHeroAlreadyKnowsASpellOfItShouldBeOpenForFree() {
        p.spells.add(SPELL);
        xp(0);
        assertNotNull(list().get(SPELL));
    }

    @Test
    void levelCapShouldAskTheOrdinaryCopperPrice() {
        p.level = Experience.MAX_LEVEL;
        Option tier = tierOption();
        assertEquals(100_000, tier.boxMoney());
        p.setMoney(1_000_000);
        select(tier);
        assertEquals(900_000, p.money);
        int copper = list().get(SPELL).copper();
        assertTrue(copper > 0);
        client.clear();
        buy();
        assertTrue(p.spells.contains(SPELL));
        assertEquals(900_000 - copper, p.money);
    }

    @Test
    void heroWhenTheRuleIsOffShouldPayCopperWithoutTiers() {
        HeroTrainerXp.setEnabled(false);
        xp(390);
        assertNull(tierOption());
        assertTrue(list().get(SPELL).copper() > 0);
        p.setMoney(1_000_000);
        buy();
        assertTrue(p.spells.contains(SPELL));
        assertEquals(390, p.experience.xp);
    }

    @Test
    void ordinaryWarriorShouldPayCopperWithoutTiers() {
        client = new WowClientDouble();
        client.connect(new Account(2, "WAR", new byte[40], 0, 1, "Win", "x86"));
        enter(WARRIOR, "Ordinary");
        p.level = 12;
        xp(390);
        assertNull(tierOption());
        assertTrue(list().get(SPELL).copper() > 0);
    }

    private void enter(int clazz, String name) {
        int account = client.session().account().id();
        Player created = world.characters.create(account, name, 1, clazz, 0, 1, 1, 1, 1, 0, world.objectMgr);
        client.login(world, created.guid);
        p = client.session().player();
        trainer = world.map(0, 0).creatures.values().stream()
                .filter(c -> c.entry == Content.NPC_LLANE_BESHERE).findFirst().orElseThrow();
        p.relocate(trainer.x, trainer.y, trainer.z, trainer.o);
    }

    private void xp(int amount) {
        p.experience.xp = amount;
        p.setInt(UpdateFields.PLAYER_XP, amount);
    }

    private Map<Integer, Offer> list() {
        client.clear();
        client.handle(world, Opcodes.CMSG_TRAINER_LIST, guid().array());
        return offers();
    }

    private void buy() {
        WowBuffer b = guid();
        b.putU32(SPELL);
        client.handle(world, Opcodes.CMSG_TRAINER_BUY_SPELL, b.array());
    }

    private WowBuffer guid() {
        WowBuffer b = new WowBuffer(20);
        b.putU64(trainer.guid);
        return b;
    }

    private Map<Integer, Offer> offers() {
        Map<Integer, Offer> out = new HashMap<>();
        readList(out);
        return out;
    }

    private String greeting() {
        return readList(new HashMap<>());
    }

    /** SMSG_TRAINER_LIST, spec/03-protocol/packets/trainer.md. */
    private String readList(Map<Integer, Offer> out) {
        WowBuffer in = new WowBuffer(client.payload(Opcodes.SMSG_TRAINER_LIST));
        in.skip(12);
        int count = in.getU32();
        for (int i = 0; i < count; i++) {
            int spell = in.getU32();
            int state = in.getU8();
            out.put(spell, new Offer(state, in.getU32()));
            in.skip(4 + 4 + 1 + 5 * 4);
        }
        return in.getCString();
    }

    private Option tierOption() {
        client.clear();
        client.handle(world, Opcodes.CMSG_GOSSIP_HELLO, guid().array());
        WowBuffer in = new WowBuffer(client.payload(Opcodes.SMSG_GOSSIP_MESSAGE));
        in.skip(16);
        int count = in.getU32();
        for (int i = 0; i < count; i++) {
            int index = in.getU32();
            in.skip(2);
            int boxMoney = in.getU32();
            Option o = new Option(index, in.getCString(), boxMoney, in.getCString());
            if (o.text().startsWith("Open training")) {
                return o;
            }
        }
        return null;
    }

    private void select(Option option) {
        WowBuffer hello = new WowBuffer(client.payload(Opcodes.SMSG_GOSSIP_MESSAGE));
        hello.skip(8);
        WowBuffer b = guid();
        b.putU32(hello.getU32());
        b.putU32(option.index());
        client.clear();
        client.handle(world, Opcodes.CMSG_GOSSIP_SELECT_OPTION, b.array());
    }
}
