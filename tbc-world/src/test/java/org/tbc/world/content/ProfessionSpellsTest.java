package org.tbc.world.content;

import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A SkillLineAbility row with learnOnGet 1 joins the spellbook when that gather skill is learned. */
class ProfessionSpellsTest {
    /** Spell.dbc Herb Gathering, used only as the seeded row's spell id. */
    private static final int HERB_GATHERING = 2366;

    @Test
    void grantWhenLearnOnGetShouldAddTheGatherSpellAndSkipOtherProfessions() {
        SkillLineAbility sla = new SkillLineAbility();
        sla.put(HERB_GATHERING, Content.SKILL_HERBALISM, 1, 75, 0, 0, SkillLineAbility.LEARN_ON_GET_PROFESSION, 2383);
        sla.put(Content.SPELL_APPRENTICE_BLACKSMITH, Content.SKILL_BLACKSMITHING, 1, 75, 0, 0,
                SkillLineAbility.LEARN_ON_GET_PROFESSION);
        sla.put(2383, Content.SKILL_HERBALISM, 1, 75, 0, 0, 0);
        Player p = new Player();
        p.skills.learnSkill(Content.SKILL_HERBALISM, 1, 75, 1);
        List<Integer> opcodes = new ArrayList<>();
        List<Integer> spells = new ArrayList<>();
        ProfessionSpells.grantKnown(p, sla, (op, payload) -> {
            opcodes.add(op);
            spells.add(new WowBuffer(payload).getU32());
        });
        assertTrue(p.spells.contains(HERB_GATHERING));
        assertFalse(p.spells.contains(Content.SPELL_APPRENTICE_BLACKSMITH));
        assertFalse(p.spells.contains(2383));
        assertEquals(List.of(Opcodes.SMSG_LEARNED_SPELL), opcodes);
        assertEquals(List.of(HERB_GATHERING), spells);
        ProfessionSpells.grantKnown(p, sla, (op, payload) -> opcodes.add(op));
        assertEquals(1, opcodes.size());
    }

    @Test
    void grantWhenSkillMissingShouldLeaveTheBookUntouched() {
        SkillLineAbility sla = new SkillLineAbility();
        sla.put(HERB_GATHERING, Content.SKILL_HERBALISM, 1, 75, 0, 0, SkillLineAbility.LEARN_ON_GET_PROFESSION);
        Player p = new Player();
        ProfessionSpells.grantKnown(p, sla, (op, payload) -> {
            throw new AssertionError("no packet");
        });
        assertTrue(p.spells.isEmpty());
        ProfessionSpells.grant(null, Content.SKILL_HERBALISM, sla, null);
        ProfessionSpells.grant(p, Content.SKILL_HERBALISM, null, null);
        ProfessionSpells.grantKnown(null, sla, null);
    }

    @Test
    void grantWhenSkinningSkillShouldTeachTheBaseCastNotTheNextRank() {
        SkillLineAbility sla = new SkillLineAbility();
        sla.put(8613, Content.SKILL_SKINNING, 0, 0, 0, 0, 0, 8617);
        sla.put(8617, Content.SKILL_SKINNING, 0, 0, 0, 0, 0, 8618);
        Player p = new Player();
        p.skills.learnSkill(Content.SKILL_SKINNING, 1, 5, 0);
        ProfessionSpells.grantKnown(p, sla, null);
        assertTrue(p.spells.contains(8613));
        assertFalse(p.spells.contains(8617));
        assertEquals(ProfessionSpells.APPRENTICE_MAX, p.skills.skillMax(Content.SKILL_SKINNING));
        assertEquals(1, p.skills.skillValue(Content.SKILL_SKINNING));
    }
}
