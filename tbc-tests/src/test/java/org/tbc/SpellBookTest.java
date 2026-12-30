package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.Content;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL35-073..075: a rank that SkillLineAbility.dbc replaces leaves the book when the next one is known. */
class SpellBookTest {
    private static final Account ACC = new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    private static final int DEVOTION_1 = 465;
    private static final int DEVOTION_2 = 10290;
    private static final int DEVOTION_3 = 643;
    private static final int HOLY_LIGHT_1 = 635;
    private static final int HOLY_LIGHT_2 = 639;
    private static final int SKILL_PROTECTION = 267;
    private static final int ITEM_BUTTON = 0x80 << 24 | DEVOTION_1;

    private World world;
    private WowClientDouble client;

    @BeforeEach
    void ranks() {
        world = World.inMemory();
        rank(DEVOTION_1, DEVOTION_2);
        rank(DEVOTION_2, DEVOTION_3);
        rank(DEVOTION_3, 0);
        rank(HOLY_LIGHT_1, 0);
        rank(HOLY_LIGHT_2, 0);
        rank(Content.SPELL_BATTLE_SHOUT, Content.SPELL_BATTLE_SHOUT_RANK2);
        rank(Content.SPELL_BATTLE_SHOUT_RANK2, 0);
        client = new WowClientDouble();
        client.connect(ACC);
    }

    /** TP-SL35-073: the stance bar has ten buttons; every aura in the book takes one. */
    @Test
    void loginShowsOnlyTheHighestAuraButEveryHealRank() {
        Player created = world.characters.create(ACC.id(), "Ranks", 1, 2, 0, 1, 1, 1, 1, 0, world.objectMgr);
        client.login(world, created.guid);
        Player p = client.session().player();
        p.spells.addAll(List.of(DEVOTION_1, DEVOTION_2, DEVOTION_3, HOLY_LIGHT_1, HOLY_LIGHT_2));
        p.actionButtons[3] = DEVOTION_1;
        p.actionButtons[4] = ITEM_BUTTON;
        p.actionButtons[5] = HOLY_LIGHT_1;
        client.session().logout(world, true);
        client = new WowClientDouble();
        client.connect(ACC);
        client.login(world, created.guid);

        List<Integer> book = initialSpells();
        assertTrue(book.contains(DEVOTION_3));
        assertFalse(book.contains(DEVOTION_1) || book.contains(DEVOTION_2), "lower ranks stay out");
        assertTrue(book.contains(HOLY_LIGHT_1) && book.contains(HOLY_LIGHT_2), "a heal keeps its ranks");
        byte[] bar = client.payload(Opcodes.SMSG_ACTION_BUTTONS);
        assertEquals(DEVOTION_3, WowClientDouble.u32le(bar, 3 * 4), "the button has the rank from the book");
        assertEquals(ITEM_BUTTON, WowClientDouble.u32le(bar, 4 * 4));
        assertEquals(HOLY_LIGHT_1, WowClientDouble.u32le(bar, 5 * 4));
        assertTrue(client.session().player().spells.contains(DEVOTION_1), "still known, as the trainer asks for it");
    }

    /** TP-SL35-074 */
    @Test
    void aHigherRankFromTheTrainerReplacesTheOldOne() {
        Player p = warriorAtTrainer();
        client.clear();
        buy(Content.SPELL_BATTLE_SHOUT_RANK2);
        assertTrue(client.saw(Opcodes.SMSG_TRAINER_BUY_SUCCEEDED));
        assertTrue(p.spells.contains(Content.SPELL_BATTLE_SHOUT_RANK2));
        WowBuffer want = new WowBuffer(4);
        want.putU16(Content.SPELL_BATTLE_SHOUT);
        want.putU16(Content.SPELL_BATTLE_SHOUT_RANK2);
        assertArrayEquals(want.array(), client.payload(Opcodes.SMSG_SUPERCEDED_SPELL), "old rank, new rank");
        assertFalse(client.saw(Opcodes.SMSG_LEARNED_SPELL), "not added beside it");
    }

    /** TP-SL35-075 */
    @Test
    void aFirstRankIsSimplyLearned() {
        Player p = warriorAtTrainer();
        p.spells.remove(Integer.valueOf(Content.SPELL_BATTLE_SHOUT));
        client.clear();
        buy(Content.SPELL_BATTLE_SHOUT);
        assertEquals(Content.SPELL_BATTLE_SHOUT,
                WowClientDouble.u32le(client.payload(Opcodes.SMSG_LEARNED_SPELL), 0));
        assertFalse(client.saw(Opcodes.SMSG_SUPERCEDED_SPELL));
    }

    private Player warriorAtTrainer() {
        client.login(world, world.characters
                .create(ACC.id(), "Shouter", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr).guid);
        Player p = client.session().player();
        Creature llane = llane();
        p.relocate(llane.x, llane.y, llane.z, llane.o);
        p.level = 12;
        p.setMoney(50_000);
        if (!p.spells.contains(Content.SPELL_BATTLE_SHOUT)) {
            p.spells.add(Content.SPELL_BATTLE_SHOUT);
        }
        return p;
    }

    private Creature llane() {
        return world.map(0, 0).creatures.values().stream()
                .filter(c -> c.entry == Content.NPC_LLANE_BESHERE).findFirst().orElseThrow();
    }

    private void buy(int spell) {
        WowBuffer b = new WowBuffer(12);
        b.putU64(llane().guid);
        b.putU32(spell);
        client.handle(world, Opcodes.CMSG_TRAINER_BUY_SPELL, b.array());
    }

    private void rank(int spell, int next) {
        world.objectMgr.skillLineAbilities.put(spell, SKILL_PROTECTION, 0, 0, 0, 0, 0, next);
    }

    private List<Integer> initialSpells() {
        WowBuffer b = new WowBuffer(client.payload(Opcodes.SMSG_INITIAL_SPELLS));
        b.getU8();
        int count = b.getU16();
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            out.add(b.getU16());
            b.getU16();
        }
        return out;
    }
}
