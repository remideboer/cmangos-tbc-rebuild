package org.tbc.world.content;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;

import java.util.function.BiConsumer;

/** Teaches gather spells when herbalism, mining, or skinning is learned. */
public final class ProfessionSpells {
    private ProfessionSpells() {}

    public static void grantKnown(Player p, SkillLineAbility catalog, BiConsumer<Integer, byte[]> send) {
        if (p == null) {
            return;
        }
        grant(p, Content.SKILL_HERBALISM, catalog, send);
        grant(p, Content.SKILL_MINING, catalog, send);
        grant(p, Content.SKILL_SKINNING, catalog, send);
    }

    public static void grant(Player p, int skillId, SkillLineAbility catalog, BiConsumer<Integer, byte[]> send) {
        if (p == null || catalog == null || p.skillValue(skillId) < 1) {
            return;
        }
        if (skillId != Content.SKILL_HERBALISM && skillId != Content.SKILL_MINING
                && skillId != Content.SKILL_SKINNING) {
            return;
        }
        for (int spellId : catalog.learnedOnProfessionGet(skillId)) {
            if (spellId <= 0 || p.spells.contains(spellId)) {
                continue;
            }
            p.spells.add(spellId);
            if (send != null) {
                WowBuffer learned = new WowBuffer(4);
                learned.putU32(spellId);
                send.accept(Opcodes.SMSG_LEARNED_SPELL, learned.array());
            }
        }
    }
}
