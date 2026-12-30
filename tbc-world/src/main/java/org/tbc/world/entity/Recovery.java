package org.tbc.world.entity;

import org.tbc.world.net.wow8606.UpdateFields;

import java.util.ArrayList;
import java.util.List;

/**
 * How a character regains health, mana, rage and energy by itself, step by step.
 *
 * <p>Changes when: a kind of power comes back or runs down in another way. What auras change about it is in
 * {@link RegenMods} and {@link ManaAuras}.
 */
public final class Recovery {
    /** What the character sheet says about it. */
    private static final int[] MANA_REGEN = {UpdateFields.PLAYER_FIELD_MOD_MANA_REGEN,
        UpdateFields.PLAYER_FIELD_MOD_MANA_REGEN_INTERRUPT};
    private static final int INTELLECT = 3;
    private static final int SPIRIT = 4;
    public static final int REGEN_TIME_FULL = 2000;
    private static final int LAST_MANA_USE_MS = 5000;
    private final Player player;
    /**
     * PLAYER_FIELD_MOD_MANA_REGEN_INTERRUPT — spirit×Meditation% + mp5 (0 without Meditation).
     * Used in the five seconds after mana was spent, in combat and out of it.
     */
    float manaRegenInterruptPerSecond;
    /** CMaNGOS Unit::m_regenTimer / m_lastManaUseTimer (five-second rule). */
    private int regenTimerMs;
    private int lastManaUseTimerMs;
    private final float[] shownManaRegen = new float[MANA_REGEN.length];
    private float healthPer5Rest;

    Recovery(Player player) {
        this.player = player;
    }

    /** Spell::TakePower → SetLastManaUse: spirit-based mana regen pauses for 5 s (MOD_MANA_REGEN_INTERRUPT). */
    public void noteManaUse() {
        lastManaUseTimerMs = LAST_MANA_USE_MS;
    }

    /**
     * CMaNGOS Player::Update → RegenerateAll every REGEN_TIME_FULL: health and rage decay only out of
     * combat; mana uses MOD_MANA_REGEN, and MOD_MANA_REGEN_INTERRUPT under the five-second
     * rule. Returns the unit fields that changed. Ghosts/corpses skip regen.
     */
    public int[] regenerateAll(int diff) {
        if (player.ghost || !player.alive()) {
            return new int[0];
        }
        lastManaUseTimerMs = Math.max(0, lastManaUseTimerMs - diff);
        regenTimerMs += diff;
        if (regenTimerMs < REGEN_TIME_FULL) {
            return new int[0];
        }
        int d = regenTimerMs / 100 * 100;
        regenTimerMs -= d;
        List<Integer> changed = new ArrayList<>();
        // CMaNGOS: !combat || MOD_REGEN_DURING_COMBAT → RegenerateHealth; rage decay OOC only.
        if (!player.inCombat || player.regeneration.hasRegenDuringCombat() || healthPer5() != 0) {
            if (regenerateHealth(d)) {
                changed.add(UpdateFields.UNIT_FIELD_HEALTH);
            }
        }
        if (!player.inCombat) {
            // INTERRUPT_REGEN: skip OOC rage decay (Player::RegenerateAll).
            if (!player.regeneration.interruptRegen() && regenerateRage(d)) {
                changed.add(UpdateFields.UNIT_FIELD_POWER2);
            }
        }
        if (regenerateEnergy(d)) {
            changed.add(UpdateFields.UNIT_FIELD_POWER4);
        }
        if (regenerateMana(d)) {
            changed.add(UpdateFields.UNIT_FIELD_POWER1);
        }
        for (int i = 0; i < MANA_REGEN.length && player.session != null; i++) {
            float now = player.getFloat(MANA_REGEN[i]);
            if (now != shownManaRegen[i]) {
                shownManaRegen[i] = now;
                changed.add(MANA_REGEN[i]);
            }
        }
        return changed.stream().mapToInt(Integer::intValue).toArray();
    }

    /** Player::Regenerate(POWER_ENERGY): uint32(diff / 100) * Rate × MOD_POWER_REGEN_PERCENT. */
    private boolean regenerateEnergy(int diff) {
        int cur = player.getInt(UpdateFields.UNIT_FIELD_POWER4);
        int max = player.getInt(UpdateFields.UNIT_FIELD_MAXPOWER4);
        if (cur >= max) {
            return false;
        }
        int gain = (int) ((diff / 100) * player.regeneration.powerRegenPctMultiplier(3));
        if (gain == 0) {
            return false;
        }
        player.setInt(UpdateFields.UNIT_FIELD_POWER4, Math.min(max, cur + gain));
        return true;
    }

    /** SPELL_AURA_MOD_HEALTH_REGEN_IN_COMBAT of buffs and gear. */
    private int healthPer5() {
        return player.regeneration.healthRegenInCombatBonus() + player.gear.hp5;
    }

    /**
     * Player::RegenerateHealth: OCTRegenHPPerSpirit * (OOC MOD_HEALTH_REGEN_PERCENT or in-combat
     * MOD_REGEN_DURING_COMBAT / 100) * diff / 1000 (×1.5 while sitting).
     */
    private boolean regenerateHealth(int diff) {
        int cur = player.health();
        if (cur >= player.maxHealth()) {
            return false;
        }
        float add = player.levelStats == null ? 0f : player.levelStats.hpRegenPerSpirit(player.clazz, player.level, player.statWorth(SPIRIT));
        if (!player.inCombat) {
            add *= player.regeneration.healthRegenPctMultiplier();
        } else if (player.regeneration.hasRegenDuringCombat()) {
            add *= player.regeneration.regenDuringCombatBonus() / 100.0f;
        } else {
            add = 0f;
        }
        if (!player.posture.isStanding()) {
            add *= 1.5f;
        }
        // The tooltip says every 5 seconds; a small amount would round away in every step without the rest.
        healthPer5Rest += healthPer5() * diff / 5000f;
        int bonus = (int) healthPer5Rest;
        healthPer5Rest -= bonus;
        int gain = (int) (add * diff / 1000f) + bonus;
        if (gain == 0) {
            return false;
        }
        player.setHealth(cur + gain);
        return true;
    }

    /**
     * Player::Regenerate(POWER_MANA): MOD_MANA_REGEN; MOD_MANA_REGEN_INTERRUPT under the five-second
     * rule (TakePower / noteManaUse). A fight makes no difference.
     */
    private boolean regenerateMana(int diff) {
        updateManaRegen();
        if (player.getInt(UpdateFields.UNIT_FIELD_POWER1) >= player.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1)) {
            return false;
        }
        boolean interrupted = lastManaUseTimerMs > 0;
        float fromStat = manaRegenFromStatPerSecond();
        float percent = player.regeneration.powerRegenPctMultiplier(0) * (player.standIn == null ? 1f : player.standIn.regeneration.powerRegenPctMultiplier(0));
        // Spirit × MOD_POWER_REGEN_PERCENT; from-stat mp5 is additive (CMaNGOS UpdateManaRegen).
        float rate = interrupted
                ? fromStat + (manaRegenInterruptPerSecond - fromStat) * percent
                : spiritMana() * percent + fromStat;
        int gain = (int) (rate * (diff / 1000));
        if (gain == 0) {
            return false;
        }
        player.gainMana(gain);
        return true;
    }

    /** Player::Regenerate(POWER_RAGE): uint32(diff / 200) * 2.5 stored rage lost per tick, floor 0. */
    private boolean regenerateRage(int diff) {
        int cur = player.rageGains.rage();
        if (cur == 0) {
            return false;
        }
        float loss = (diff / 200) * 2.5f * player.regeneration.powerRegenPctMultiplier(1);
        player.rageGains.setRage(Math.max(0, cur - (int) loss));
        return true;
    }

    /** CMaNGOS SPELL_AURA_MOD_MANA_REGEN_INTERRUPT apply/unapply → UpdateManaRegen. */
    public void applyManaRegenInterruptMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        player.manaAuras.whileCasting(amount, apply);
        updateManaRegen();
    }

    /** CMaNGOS GetTotalAuraModifier(SPELL_AURA_MOD_MANA_REGEN_INTERRUPT). */
    public int manaRegenInterruptBonus() {
        return player.manaAuras.whileCasting();
    }

    /**
     * CMaNGOS SPELL_AURA_MOD_MANA_REGEN_FROM_STAT apply/unapply → UpdateManaRegen
     * ({@code GetStat(stat) * amount / 500} into mp5).
     */
    public void applyManaRegenFromStatMod(int stat, int amount, boolean apply) {
        if (amount == 0 || stat < 0 || stat > 4) {
            return;
        }
        player.manaAuras.fromStat(stat, amount, apply);
        updateManaRegen();
    }

    /** Mana per second of gear, plus {@code GetStat * amount / 500} from MOD_MANA_REGEN_FROM_STAT auras. */
    public float manaRegenFromStatPerSecond() {
        return player.gear.mp5 / 5.0f + player.manaAuras.perSecond(player) + (player.standIn == null ? 0f : player.standIn.manaAuras.perSecond(player));
    }

    /** OCTRegenMPPerSpirit: with the gear, the talents and the buffs of now. */
    private float spiritMana() {
        return player.levelStats == null ? 0f : (float) Math.sqrt(Math.max(0, player.statWorth(INTELLECT)))
                * player.levelStats.manaRegenPerSpirit(player.clazz, player.level, player.statWorth(SPIRIT));
    }

    /**
     * CMaNGOS Player::UpdateManaRegen — spirit base + from-stat mp5 into
     * {@code PLAYER_FIELD_MOD_MANA_REGEN}; interrupt = mp5 + spirit×Meditation%.
     */
    public void updateManaRegen() {
        float fromStat = manaRegenFromStatPerSecond();
        float spirit = spiritMana();
        player.setFloat(UpdateFields.PLAYER_FIELD_MOD_MANA_REGEN, spirit + fromStat);
        int pct = Math.min(100, player.manaAuras.whileCasting() + (player.standIn == null ? 0 : player.standIn.manaAuras.whileCasting()));
        manaRegenInterruptPerSecond = fromStat + spirit * pct / 100.0f;
        player.setFloat(UpdateFields.PLAYER_FIELD_MOD_MANA_REGEN_INTERRUPT, manaRegenInterruptPerSecond);
    }
}
