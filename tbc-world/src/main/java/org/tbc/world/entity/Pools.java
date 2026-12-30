package org.tbc.world.entity;

import org.tbc.world.net.wow8606.UpdateFields;

/**
 * How much health and mana a character can have: from its level, stamina, intellect and gear. Also what it had left
 * when it logged out.
 *
 * <p>Changes when: something else counts for the maximum of health or mana.
 */
public final class Pools {
    private final Player player;
    /** ITEM_MOD_HEALTH and ITEM_MOD_MANA of the equipment. */
    int gearHealth;
    int gearMana;
    int createHealth;
    int createMana;
    private int savedHealth;
    private int savedMana;

    Pools(Player player) {
        this.player = player;
    }

    /**
     * Max health for a stamina total using this character's create health.
     * Returns 0 when create health was never set.
     */
    public int healthPoolForStamina(int stamina) {
        if (createHealth == 0) {
            return 0;
        }
        int max = createHealth + healthBonusFromStamina(Math.max(0, stamina));
        return Math.max(1, max);
    }

    /**
     * Max mana for an intellect total using this character's create mana.
     * Returns 0 when create mana was never set.
     */
    public int manaPoolForIntellect(int intellect) {
        if (createMana == 0) {
            return 0;
        }
        return Math.max(0, createMana + manaBonusFromIntellect(Math.max(0, intellect)));
    }

    /** CMaNGOS Unit::UpdateMaxHealth after stamina mods (create HP + bonus from current STAT_STAMINA). */
    public void recalculateMaxHealthFromStamina() {
        if (createHealth == 0) {
            return;
        }
        player.base(UpdateFields.UNIT_FIELD_MAXHEALTH, Math.max(1,
                createHealth + healthBonusFromStamina(player.getInt(UpdateFields.UNIT_FIELD_STAT2)) + gearHealth));
        if (player.health() > player.maxHealth()) {
            player.setHealth(player.maxHealth());
        }
    }

    /** CMaNGOS UpdateMaxPower(POWER_MANA) after intellect mods. */
    public void recalculateMaxManaFromIntellect() {
        if (createMana == 0) {
            return;
        }
        player.base(UpdateFields.UNIT_FIELD_MAXPOWER1, Math.max(0,
                createMana + manaBonusFromIntellect(player.getInt(UpdateFields.UNIT_FIELD_STAT3)) + gearMana));
        int max = player.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1);
        if (player.getInt(UpdateFields.UNIT_FIELD_POWER1) > max) {
            player.setInt(UpdateFields.UNIT_FIELD_POWER1, max);
        }
    }

    /** CMaNGOS Unit::GetHealthBonusFromStamina: first 20 stamina 1 hp each, then 10 hp per point. */
    static int healthBonusFromStamina(int stamina) {
        int base = Math.min(stamina, 20);
        return base + (stamina - base) * 10;
    }

    /** CMaNGOS Unit::GetManaBonusFromIntellect: first 20 intellect 1 mana each, then 15 per point. */
    static int manaBonusFromIntellect(int intellect) {
        int base = Math.min(intellect, 20);
        return base + (intellect - base) * 15;
    }

    public void restoreResourcePercent(int oldHp, int oldMaxHp, int oldMana, int oldMaxMana) {
        if (oldMaxHp > 0) {
            player.setHealth(Math.max(1, Math.round(oldHp * (float) player.maxHealth() / oldMaxHp)));
        }
        int newMaxMana = player.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1);
        if (oldMaxMana > 0 && newMaxMana > 0) {
            player.setInt(UpdateFields.UNIT_FIELD_POWER1,
                    Math.min(newMaxMana, Math.round(oldMana * (float) newMaxMana / oldMaxMana)));
        }
    }

    /**
     * Before {@link Player#applyCreateFields}, which cuts health and mana down to what the level alone gives. What was
     * remembered while loading stands: it has been cut down since.
     */
    public void rememberPools() {
        if (savedHealth == 0) {
            rememberPools(player.health(), player.getInt(UpdateFields.UNIT_FIELD_POWER1));
        }
    }

    /** What the character had when it was saved, until {@link #restorePools}. */
    public void rememberPools(int health, int mana) {
        savedHealth = health;
        savedMana = mana;
    }

    /** A copy made between loading and logging in still has to get them back. */
    public void rememberPoolsOf(Player other) {
        rememberPools(other.pools.savedHealth, other.pools.savedMana);
    }

    /** Gear, auras and talents have raised the maximum again. */
    public void restorePools() {
        if (savedHealth > 0 && player.alive()) {
            player.setHealth(Math.min(savedHealth, player.maxHealth()));
            player.setInt(UpdateFields.UNIT_FIELD_POWER1, Math.min(savedMana, player.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1)));
        }
        savedHealth = 0;
    }
}
