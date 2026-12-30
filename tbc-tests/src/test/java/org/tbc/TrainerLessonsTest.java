package org.tbc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.Content;
import org.tbc.world.content.SkillLineAbility;
import org.tbc.world.content.SkillRanks;
import org.tbc.world.content.SpellChainNode;
import org.tbc.world.content.TrainerSpell;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.spell.Judgement;
import org.tbc.world.training.TrainerLessons;

/** TP-SL34-1051 to 1053: a trainer's learn spell gives all that it teaches (D-76). */
class TrainerLessonsTest extends NpcScriptFixture {
    private static final int SEAL = 20154;
    private static final int SECOND_SEAL = 21084;
    private static final int SEAL_LEVEL_10 = 20287;
    private static final int MINING = 186;
    private static final int APPRENTICE = 2575;
    private static final int JOURNEYMAN = 2576;
    private static final int JOURNEYMAN_MINER = 2582;
    private static final int GREEN = 0;
    private static final int RED = 1;
    private static final int GRAY = 2;

    private Creature trainer;

    @BeforeEach
    void trainer() {
        SkillLineAbility catalog = world.objectMgr.skillLineAbilities;
        catalog.put(SEAL, 594, 0, 0, 0, 0, 0, SECOND_SEAL);
        catalog.put(SECOND_SEAL, 594, 0, 0);
        catalog.put(APPRENTICE, MINING, 0, 0, 0, 0, 0, JOURNEYMAN);
        catalog.put(JOURNEYMAN, MINING, 0, 0);
        catalog.ranks.put(APPRENTICE, new SkillLineAbility.Rank(MINING, 1));
        catalog.ranks.put(JOURNEYMAN, new SkillLineAbility.Rank(MINING, 2));
        world.objectMgr.spellChain.put(SEAL_LEVEL_10, new SpellChainNode(SEAL_LEVEL_10, SECOND_SEAL, SEAL, 3, 0));
        trainer = npc(85, 2);
        trainer.npcFlags = Content.UNIT_NPC_FLAG_TRAINER;
        p.clazz = Player.CLASS_PALADIN;
        p.level = 10;
        p.spells.add(SEAL);
        p.setMoney(100_000);
    }

    private void teaches(int type, TrainerSpell... rows) {
        world.objectMgr.trainerTypeByEntry.put(trainer.entry, type);
        world.objectMgr.trainerClass.put(trainer.entry, Player.CLASS_PALADIN);
        world.objectMgr.trainerSpells.put(trainer.entry, List.of(rows));
    }

    private void paladinTrainer() {
        teaches(0, new TrainerSpell(Judgement.TRAINER_SPELL, 100, 4).teaching(List.of(Judgement.SPELL, SECOND_SEAL)),
                new TrainerSpell(SEAL_LEVEL_10, 300, 10));
    }

    /** The colour of {@code spell} in the list that the client gets. */
    private int shown(int spell) {
        client.clear();
        WowBuffer ask = new WowBuffer(8);
        ask.putU64(trainer.guid);
        client.handle(world, Opcodes.CMSG_TRAINER_LIST, ask.array());
        WowBuffer b = new WowBuffer(client.payload(Opcodes.SMSG_TRAINER_LIST));
        b.getU64();
        b.getU32();
        int rows = b.getU32();
        for (int i = 0; i < rows; i++) {
            int id = b.getU32();
            int state = b.getU8();
            b.getBytes(33);
            if (id == spell) {
                return state;
            }
        }
        return -1;
    }

    private void buy(int spell) {
        WowBuffer b = new WowBuffer(12);
        b.putU64(trainer.guid);
        b.putU32(spell);
        client.clear();
        client.handle(world, Opcodes.CMSG_TRAINER_BUY_SPELL, b.array());
    }

    /** TP-SL34-1051 */
    @Test
    void judgementBringsTheSealThatTheNextRankAsksFor() {
        paladinTrainer();
        assertEquals(GREEN, shown(Judgement.SPELL));
        assertEquals(RED, shown(SEAL_LEVEL_10));
        buy(Judgement.SPELL);
        assertEquals(99_900, p.money);
        assertEquals(Judgement.SPELL, new WowBuffer(client.payload(Opcodes.SMSG_LEARNED_SPELL)).getU32());
        WowBuffer replaced = new WowBuffer(client.payload(Opcodes.SMSG_SUPERCEDED_SPELL));
        assertEquals(SEAL, replaced.getU16());
        assertEquals(SECOND_SEAL, replaced.getU16());
        assertEquals(GRAY, shown(Judgement.SPELL));
        assertEquals(GREEN, shown(SEAL_LEVEL_10));
        buy(SEAL_LEVEL_10);
        assertTrue(p.spells.contains(SEAL_LEVEL_10));
        assertEquals(99_600, p.money);
    }

    /** TP-SL34-1052 */
    @Test
    void aJourneymanMinerCanMineUpTo150() {
        teaches(2, new TrainerSpell(JOURNEYMAN_MINER, 500, 0, MINING, 50).teaching(List.of(JOURNEYMAN)));
        p.spells.add(APPRENTICE);
        p.skills.learnSkill(MINING, 60, 75, 1);
        buy(JOURNEYMAN_MINER);
        assertEquals(60, p.skills.skillValue(MINING));
        assertEquals(150, p.skills.skillMax(MINING));
        assertFalse(p.spells.contains(JOURNEYMAN_MINER), "the learn spell is not in the book");
        assertTrue(client.saw(Opcodes.SMSG_SUPERCEDED_SPELL));
        assertEquals(GRAY, shown(JOURNEYMAN_MINER));
    }

    /** TP-SL34-1053 */
    @Test
    void whoPaidBeforeGetsTheRestAtLogin() {
        paladinTrainer();
        world.objectMgr.trainerTemplateSpells.put(1010,
                List.of(new TrainerSpell(JOURNEYMAN_MINER, 500, 0, MINING, 50).teaching(List.of(JOURNEYMAN))));
        TrainerLessons.catchUp(p, world.objectMgr);
        assertFalse(p.spells.contains(SECOND_SEAL), "no Judgement yet");
        p.spells.addAll(List.of(Judgement.SPELL, APPRENTICE, JOURNEYMAN_MINER));
        p.skills.learnSkill(MINING, 60, 75, 1);
        p.dirty = false;
        TrainerLessons.catchUp(p, world.objectMgr);
        SkillRanks.known(p, world.objectMgr.skillLineAbilities);
        assertTrue(p.dirty);
        assertEquals(150, p.skills.skillMax(MINING));
        assertFalse(p.spells.contains(JOURNEYMAN_MINER));
        assertEquals(GREEN, shown(SEAL_LEVEL_10));
        p.dirty = false;
        TrainerLessons.catchUp(p, world.objectMgr);
        assertFalse(p.dirty, "once is enough");
    }
}
