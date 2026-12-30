package org.tbc.world.entity;

import org.tbc.common.WowBuffer;
import org.tbc.world.classless.ClasslessCharacterPolicy;
import org.tbc.world.classless.ClasslessPowerAddon;
import org.tbc.world.content.LevelStats;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.ArrayList;
import java.util.List;

/**
 * The experience of a character and what a new level brings.
 *
 * <p>Changes when: experience counts in another way, or a level brings something new. How much a kill is worth is in
 * {@code KillRewardService}, the bonus of a rested character in {@link Rest}.
 */
public final class Experience {
    public static final int MAX_LEVEL = 70;
    /** CalculateTalentsPoints: talents start at level 10, one per level. */
    private static final int TALENT_START_LEVEL = 10;
    private static final int[] LEVEL_UP_FIELDS = {
        UpdateFields.UNIT_FIELD_LEVEL, UpdateFields.PLAYER_NEXT_LEVEL_XP,
        UpdateFields.UNIT_FIELD_BASE_HEALTH, UpdateFields.UNIT_FIELD_BASE_MANA,
        UpdateFields.UNIT_FIELD_STAT0, UpdateFields.UNIT_FIELD_STAT1, UpdateFields.UNIT_FIELD_STAT2,
        UpdateFields.UNIT_FIELD_STAT3, UpdateFields.UNIT_FIELD_STAT4, UpdateFields.UNIT_FIELD_RESISTANCES,
        UpdateFields.UNIT_FIELD_MAXHEALTH, UpdateFields.UNIT_FIELD_HEALTH,
        UpdateFields.UNIT_FIELD_MAXPOWER1, UpdateFields.UNIT_FIELD_POWER1,
        UpdateFields.UNIT_FIELD_MAXPOWER2, UpdateFields.UNIT_FIELD_POWER2,
        UpdateFields.UNIT_FIELD_MAXPOWER4, UpdateFields.UNIT_FIELD_POWER4,
        UpdateFields.PLAYER_FIELD_MOD_MANA_REGEN, UpdateFields.PLAYER_CHARACTER_POINTS1,
    };
    private final Player player;
    public int xp;
    int nextLevelXp;
    /** SPELL_AURA_MOD_XP_PCT — summed percent for GiveXP (single-aura product). */
    private int xpPctBonus;

    Experience(Player player) {
        this.player = player;
    }

    /**
     * CMaNGOS Player::GiveXP: SendLogXPGain, add rested bonus (kills only), GiveLevel while the total
     * passes PLAYER_NEXT_LEVEL_XP. Returns the update fields that changed so the caller can send VALUES.
     */
    public int[] giveXp(int amount, Creature victim) {
        return giveXp(amount, victim, 1.0f);
    }

    /**
     * CMaNGOS Player::GiveXP: SendLogXPGain, add rested bonus (kills only), GiveLevel while the total
     * passes PLAYER_NEXT_LEVEL_XP. Returns the update fields that changed so the caller can send VALUES.
     */
    public int[] giveXp(int amount, Creature victim, float groupRate) {
        if (amount < 1 || !player.alive() || player.level >= MAX_LEVEL || player.levelStats == null) {
            return new int[0];
        }
        int rest = 0;
        List<Integer> changed = new ArrayList<>();
        if (victim != null) {
            rest = player.rest.getXpRestBonus(amount);
            addUnique(changed, UpdateFields.PLAYER_BYTES_2);
            addUnique(changed, UpdateFields.PLAYER_REST_STATE_EXPERIENCE);
        }
        sendLogXpGain(amount, victim, rest, groupRate);
        changed.add(UpdateFields.PLAYER_XP);
        int newXp = xp + amount + rest;
        while (nextLevelXp > 0 && newXp >= nextLevelXp && player.level < MAX_LEVEL) {
            newXp -= nextLevelXp;
            giveLevel(player.level + 1, changed);
        }
        xp = newXp;
        player.setInt(UpdateFields.PLAYER_XP, xp);
        return changed.stream().mapToInt(Integer::intValue).toArray();
    }

    private static void addUnique(List<Integer> fields, int field) {
        if (!fields.contains(field)) {
            fields.add(field);
        }
    }

    /** Player::SendLogXPGain: victim guid, total xp, type (0 kill / 1 other), [xp without rest, group rate], RaF. */
    private void sendLogXpGain(int amount, Creature victim, int rest, float groupRate) {
        if (player.session == null) {
            return;
        }
        WowBuffer b = new WowBuffer(22);
        b.putU64(victim != null ? victim.guid : 0);
        b.putU32(amount + rest);
        b.putU8(victim != null ? 0 : 1);
        if (victim != null) {
            b.putU32(amount);
            b.putFloat(groupRate);
        }
        b.putU8(0);
        player.session.send(Opcodes.SMSG_LOG_XPGAIN, b.array());
    }

    /**
     * Player::GiveLevel: SMSG_LEVELUP_INFO with the deltas to the new create values, then level, stats,
     * PLAYER_NEXT_LEVEL_XP, full health/mana (InitStatsForLevel) and InitTalentForLevel (+1 from level 10).
     */
    private void giveLevel(int newLevel, List<Integer> changed) {
        LevelStats.ClassLevel cl = player.levelStats.classLevel(player.clazz, newLevel);
        LevelStats.Stats st = player.levelStats.stats(player.race, player.clazz, newLevel);
        boolean hero = ClasslessCharacterPolicy.isClassless(player);
        if (player.session != null) {
            WowBuffer b = new WowBuffer(48);
            b.putU32(newLevel);
            if (hero) {
                for (int i = 0; i < 11; i++) {
                    b.putU32(0);
                }
            } else {
                b.putU32(cl.baseHealth() - player.pools.createHealth);
                b.putU32(cl.baseMana() - player.pools.createMana);
                for (int i = 1; i < 5; i++) {
                    b.putU32(0);
                }
                for (int i = 0; i < 5; i++) {
                    b.putU32(st.stat(i) - player.createStats[i]);
                }
            }
            player.session.send(Opcodes.SMSG_LEVELUP_INFO, b.array());
        }
        int fromLevel = player.level;
        int[] skillWordsBefore = player.skills.skillInfoWords();
        player.level = newLevel;
        player.setInt(UpdateFields.UNIT_FIELD_LEVEL, player.level);
        if (hero) {
            player.hero.heroStats.awardGain(player.levelStats, player.race, fromLevel, newLevel);
            ClasslessCharacterPolicy.applyStartingStats(player, player.levelStats);
            ClasslessCharacterPolicy.refreshCombatSkillMax(player);
            // Immediate StatUpdate so the character-pane addon shows new unspent without relog.
            ClasslessPowerAddon.pushStats(player.session);
        } else {
            player.initStatsForLevel(player.levelStats);
        }
        // GiveLevel → SetLevel → UpdateSkillsForLevel (player.cpp). Hero refresh above may also add lines.
        player.skills.updateSkillsForLevel();
        player.skills.addChangedSkillFields(skillWordsBefore, changed);
        if (player.level >= TALENT_START_LEVEL) {
            player.setInt(UpdateFields.PLAYER_CHARACTER_POINTS1, player.getInt(UpdateFields.PLAYER_CHARACTER_POINTS1) + 1);
        }
        for (int f : LEVEL_UP_FIELDS) {
            if (!changed.contains(f)) {
                changed.add(f);
            }
        }
    }

    /** CMaNGOS SPELL_AURA_MOD_XP_PCT apply/unapply for GiveXP. */
    public void applyXpPctMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        xpPctBonus += apply ? amount : -amount;
    }

    public int xpPctBonus() {
        return xpPctBonus;
    }
}
