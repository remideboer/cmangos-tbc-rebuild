package org.tbc.world.content;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.training.PrimaryProfessions;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;

/** Apprentice to master in a profession or in riding. CMaNGOS Player::SetSkillStep. */
public final class SkillRanks {
    /** CMaNGOS MAX_SKILL_STEP. */
    public static final int MAX_STEP = 16;
    /** SkillTiers.dbc: 75, 150, 225, 300 and 375 for all of these. */
    private static final int PER_STEP = 75;
    /** SkillRaceClassInfo.dbc SKILL_FLAG_CAN_UNLEARN: the primary professions. */
    public static final Set<Integer> PRIMARY = Set.of(164, 165, 171, 182, 186, 197, 202, 333, 393, 755);
    private static final Set<Integer> SECONDARY = Set.of(Content.SKILL_FIRST_AID, Content.SKILL_COOKING,
            Content.SKILL_FISHING, CreateSecondaries.SKILL_RIDING);

    private SkillRanks() {
    }

    /**
     * The player may now learn up to the end of {@code step}. What was practised stays, riding is known at once, and a
     * lower rank takes nothing away.
     *
     * @return the PLAYER_SKILL_INFO fields that changed
     */
    public static List<Integer> raise(Player p, int skill, int step) {
        if (step <= 0 || step > MAX_STEP || !PRIMARY.contains(skill) && !SECONDARY.contains(skill)) {
            return List.of();
        }
        int max = step * PER_STEP;
        int now = p.skills.skillStep(skill);
        if (now >= step && now <= MAX_STEP && p.skills.skillMax(skill) >= max) {
            return List.of();
        }
        int value = skill == CreateSecondaries.SKILL_RIDING ? max : Math.max(1, p.skills.skillValue(skill));
        p.skills.learnSkill(skill, value, Math.max(max, now > MAX_STEP ? 0 : p.skills.skillMax(skill)), step, PRIMARY.contains(skill));
        List<Integer> fields = new ArrayList<>(p.skills.skillFields(skill));
        if (PrimaryProfessions.refresh(p)) {
            fields.add(UpdateFields.PLAYER_CHARACTER_POINTS2);
        }
        return fields;
    }

    /** Player::UpdateSkillTrainedSpells: what everybody in the profession can make or do, such as Disenchant. */
    public static void grant(Player p, SkillLineAbility catalog, int rankSpell, BiConsumer<Integer, byte[]> send) {
        SkillLineAbility.Rank rank = catalog.ranks.get(rankSpell);
        if (rank == null) {
            return;
        }
        for (int spell : catalog.learnedOnProfessionGet(rank.skill())) {
            if (!p.spells.contains(spell)) {
                p.spells.add(spell);
                if (send != null) {
                    SpellBook.sendLearned(p, catalog, spell, send);
                }
            }
        }
    }

    /** CMSG_UNLEARN_SKILL: a primary profession goes with everything that was learned in it. */
    public static void forget(Player p, SkillLineAbility catalog, int skill, BiConsumer<Integer, byte[]> send) {
        List<Integer> fields = new ArrayList<>(p.skills.skillFields(skill));
        if (!PRIMARY.contains(skill) || fields.isEmpty()) {
            return;
        }
        p.skills.learnSkill(skill, p.skills.skillValue(skill), p.skills.skillMax(skill), p.skills.skillStep(skill), true);
        p.skills.unlearnSkill(skill);
        for (int spell : catalog.spellsOf(skill)) {
            if (p.spells.contains(spell)) {
                p.removeSpell(spell);
                WowBuffer gone = new WowBuffer(2);
                gone.putU16(spell);
                send.accept(Opcodes.SMSG_REMOVED_SPELL, gone.array());
            }
        }
        if (PrimaryProfessions.refresh(p)) {
            fields.add(UpdateFields.PLAYER_CHARACTER_POINTS2);
        }
        var bars = UpdateBuilder.maybeCompress(
                UpdateBuilder.values(p, fields.stream().mapToInt(Integer::intValue).toArray()));
        send.accept(bars.opcode(), bars.payload());
        p.dirty = true;
    }

    /** At login: characters who paid for a rank before ranks did anything still get what belongs to it. */
    public static void known(Player p, SkillLineAbility catalog) {
        for (int spell : List.copyOf(p.spells)) {
            SkillLineAbility.Rank rank = catalog.ranks.get(spell);
            if (rank != null && !raise(p, rank.skill(), rank.step()).isEmpty()) {
                p.dirty = true;
            }
            grant(p, catalog, spell, null);
        }
    }
}
