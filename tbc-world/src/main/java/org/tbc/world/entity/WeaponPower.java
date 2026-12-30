package org.tbc.world.entity;

import org.tbc.world.content.CombatRatings;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.ArrayList;

/**
 * What the weapons of a character are worth: their damage with attack power and buffs, and the expertise in them.
 *
 * <p>Changes when: something else counts for the damage of a weapon, or for how it shows on the character sheet. Bows
 * and guns are in {@link RangedWeapon}.
 */
public final class WeaponPower {
    public static final int EVERY_WEAPON = 7;
    private final Player player;
    /** SPELL_AURA_MOD_EXPERTISE (240) item-neutral total for UpdateExpertise. */
    private int expertiseAuraMod;
    /** Weapon-gated MOD_EXPERTISE — [amount, equippedItemClass, subClassMask]. */
    private final java.util.ArrayList<int[]> weaponExpertiseAuras = new java.util.ArrayList<>();
    /** CMaNGOS base weapon damage kept separately from AP-derived UNIT_FIELD damage. */
    private float baseMainhandMinDamage = 1.0f;
    private float baseMainhandMaxDamage = 3.0f;
    private float mainhandDamageMultiplier = 1.0f;
    private float baseOffhandMinDamage;
    private float baseOffhandMaxDamage;
    /** Unit::Unit: UNIT_MOD_DAMAGE_OFFHAND starts at half. */
    private float offhandDamageMultiplier = 0.5f;
    private int mainhandDamageFlat;
    private int equippedAttackPowerBonus;
    private int attackPowerAuraBonus;
    /** SPELL_AURA_MOD_RANGED_ATTACK_POWER_OF_STAT_PERCENT — [stat, amount, appliedBonus]. */
    private final java.util.ArrayList<int[]> rangedApOfStatPercentMods = new java.util.ArrayList<>();

    WeaponPower(Player player) {
        this.player = player;
    }

    /**
     * CMaNGOS SetBaseWeaponDamage + UpdateDamagePhysical(Unit.BASE_ATTACK).
     * Weapon damage remains fixed while AP contributes {@code AP / 14 * attack time}.
     */
    public void setBaseMainhandWeapon(float minDamage, float maxDamage, int attackTimeMs) {
        baseMainhandMinDamage = minDamage;
        baseMainhandMaxDamage = maxDamage;
        player.attackTimes.arm(Unit.BASE_ATTACK, attackTimeMs);
        updateMainhandDamage();
    }

    /** A shield or an empty hand is 0 to 0 and strikes for nothing. */
    public void setBaseOffhandWeapon(float minDamage, float maxDamage, int attackTimeMs) {
        baseOffhandMinDamage = minDamage;
        baseOffhandMaxDamage = maxDamage;
        player.attackTimes.arm(Player.OFF_ATTACK, attackTimeMs);
        updateOffhandDamage();
    }

    /** UNIT_MOD_DAMAGE_OFFHAND TOTAL_PCT. */
    public void modifyOffhandDamagePercent(float amount, boolean apply) {
        float factor = (100.0f + amount) / 100.0f;
        offhandDamageMultiplier *= apply ? factor : 1.0f / factor;
        updateOffhandDamage();
    }

    /** What the main-hand weapon, or the claws of a form, does without attack power and auras. */
    public float baseMainhandMinDamage() {
        return player.attackTimes.claws() ? clawDamage(0.85f) : baseMainhandMinDamage;
    }

    public float baseMainhandMaxDamage() {
        return player.attackTimes.claws() ? clawDamage(1.25f) : baseMainhandMaxDamage;
    }

    /** Player::CalculateMinMaxDamage: claws grow until level 60. */
    private float clawDamage(float share) {
        return Math.min(player.level, 60) * share * player.attackTimes.weapon(Unit.BASE_ATTACK) / 1000.0f;
    }

    /** Both hands and the ranged weapon, after attack power changed. */
    public void updateWeaponDamage() {
        updateMainhandDamage();
        updateOffhandDamage();
        player.ranged.show();
    }

    private void updateOffhandDamage() {
        float power = baseOffhandMaxDamage <= 0f ? 0f : player.totalAttackPowerValue() / 14.0f * player.attackTimes.weapon(Player.OFF_ATTACK) / 1000.0f
                + player.gear.weaponDamage(Player.EQUIPMENT_SLOT_OFFHAND) + mainhandDamageFlat;
        player.setFloat(UpdateFields.UNIT_FIELD_MINOFFHANDDAMAGE, Math.max(0f, baseOffhandMinDamage + power) * offhandDamageMultiplier);
        player.setFloat(UpdateFields.UNIT_FIELD_MAXOFFHANDDAMAGE, Math.max(0f, baseOffhandMaxDamage + power) * offhandDamageMultiplier);
    }

    /** UNIT_MOD_DAMAGE_MAINHAND TOTAL_PCT, retained across AP and equipment refreshes. */
    public void modifyMainhandDamagePercent(float amount, boolean apply) {
        float factor = (100.0f + amount) / 100.0f;
        mainhandDamageMultiplier *= apply ? factor : 1.0f / factor;
        updateMainhandDamage();
    }

    /** An aura on the physical school: every weapon. */
    public void modifyWeaponDamagePercent(float amount, boolean apply) {
        modifyWeaponDamagePercent(amount, apply, EVERY_WEAPON);
    }

    /** {@code weapons} has a bit for each attack type. */
    public void modifyWeaponDamagePercent(float amount, boolean apply, int weapons) {
        if ((weapons & 1 << Unit.BASE_ATTACK) != 0) {
            modifyMainhandDamagePercent(amount, apply);
        }
        if ((weapons & 1 << Player.OFF_ATTACK) != 0) {
            modifyOffhandDamagePercent(amount, apply);
        }
        if ((weapons & 1 << Player.RANGED_ATTACK) != 0) {
            float factor = (100.0f + amount) / 100.0f;
            player.ranged.scale(apply ? factor : 1.0f / factor);
        }
    }

    /** What {@link #modifyWeaponDamagePercent} made of a weapon, in the off hand half of it. */
    public float weaponDamagePercent(int hand) {
        return hand == Player.RANGED_ATTACK ? player.ranged.percent() : hand == Player.OFF_ATTACK ? offhandDamageMultiplier
                : mainhandDamageMultiplier;
    }

    /** UNIT_MOD_DAMAGE_MAINHAND and UNIT_MOD_DAMAGE_RANGED TOTAL_VALUE. */
    public void modifyMainhandDamageFlat(int delta) {
        mainhandDamageFlat += delta;
        player.ranged.addFlat(delta);
        updateWeaponDamage();
    }

    /** Keep ON_EQUIP AP separate so an equipment refresh cannot erase active AP auras. */
    public void setEquippedAttackPowerBonus(int amount) {
        equippedAttackPowerBonus = amount;
        updateAttackPowerMods();
    }

    public int equippedAttackPowerBonus() {
        return equippedAttackPowerBonus;
    }

    /** CMaNGOS HandleAuraModAttackPower → TOTAL_VALUE followed by physical damage refresh. */
    public void modifyAttackPowerAuraBonus(int delta) {
        attackPowerAuraBonus += delta;
        updateAttackPowerMods();
    }

    /** Rebuild the published main-hand range consumed by white melee and the 8606 character sheet. */
    public void updateMainhandDamage() {
        float attackTimeSeconds = player.attackTimes.weapon(Unit.BASE_ATTACK) / 1000.0f;
        float attackPowerDamage = player.totalAttackPowerValue() / 14.0f * attackTimeSeconds
                + (player.attackTimes.claws() ? 0f : player.gear.weaponDamage(Player.EQUIPMENT_SLOT_MAINHAND));
        player.setFloat(UpdateFields.UNIT_FIELD_MINDAMAGE,
                Math.max(0f, baseMainhandMinDamage() + attackPowerDamage + mainhandDamageFlat) * mainhandDamageMultiplier);
        player.setFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE,
                Math.max(0f, baseMainhandMaxDamage() + attackPowerDamage + mainhandDamageFlat) * mainhandDamageMultiplier);
    }

    /**
     * Unit::GetAPMultiplier: an instant attack counts a weapon as fast as the average of its kind. This is what that
     * adds to, or takes from, the damage on the sheet.
     */
    public float normalizedDamage(boolean offhand) {
        int hand = offhand ? Player.OFF_ATTACK : Unit.BASE_ATTACK;
        return player.totalAttackPowerValue() / 14.0f * (weaponSeconds(hand, true) - weaponSeconds(hand, false))
                * (offhand ? offhandDamageMultiplier : mainhandDamageMultiplier);
    }

    /** The speed that attack power counts for: of the weapon itself, or the average of its kind. */
    public float weaponSeconds(int hand, boolean normalized) {
        if (!normalized) {
            return player.attackTimes.weapon(hand) / 1000.0f;
        }
        if (hand == Player.RANGED_ATTACK) {
            return RangedWeapon.NORMALIZED_SECONDS;
        }
        Item weapon = player.durability.usable(Player.EQUIPMENT_SLOT_MAINHAND + hand);
        return weapon == null ? 2.4f : weapon.inventoryType == Player.INVTYPE_2HWEAPON ? 3.3f
                : weapon.subClass == Player.SUBCLASS_DAGGER ? 1.7f : 2.4f;
    }

    private void updateAttackPowerMods() {
        player.setInt(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS,
                equippedAttackPowerBonus + attackPowerAuraBonus);
        updateWeaponDamage();
    }

    /**
     * CMaNGOS HandleAuraModExpertise → UpdateExpertise(Unit.BASE_ATTACK) + UpdateExpertise(Unit.OFF_ATTACK).
     * Item-neutral ({@code EquippedItemClass == -1}) amounts.
     */
    public void applyExpertiseMod(int amount, boolean apply) {
        expertiseAuraMod += apply ? amount : -amount;
        updateExpertise();
    }

    /**
     * CMaNGOS UpdateExpertise weapon-dependent auras — tracked until equip changes;
     * {@link #updateExpertise()} applies only when the hand weapon fits.
     */
    public void applyWeaponExpertiseMod(int amount, int equippedItemClass, int subClassMask, boolean apply) {
        if (amount == 0) {
            return;
        }
        if (apply) {
            weaponExpertiseAuras.add(new int[]{amount, equippedItemClass, subClassMask});
        } else {
            for (int i = 0; i < weaponExpertiseAuras.size(); i++) {
                int[] row = weaponExpertiseAuras.get(i);
                if (row[0] == amount && row[1] == equippedItemClass && row[2] == subClassMask) {
                    weaponExpertiseAuras.remove(i);
                    break;
                }
            }
        }
        updateExpertise();
    }

    /**
     * CMaNGOS Player::UpdateExpertise — rating + item-neutral + per-hand weapon-fit auras; clamp ≥ 0.
     */
    public void updateExpertise() {
        int base = (int) player.ratingBonus(CombatRatings.CR_EXPERTISE) + expertiseAuraMod;
        player.setInt(UpdateFields.PLAYER_EXPERTISE, Math.max(0, base + weaponExpertiseForHand(false)));
        player.setInt(UpdateFields.PLAYER_OFFHAND_EXPERTISE, Math.max(0, base + weaponExpertiseForHand(true)));
    }

    private int weaponExpertiseForHand(boolean offhand) {
        Item weapon = player.itemAt(0, offhand ? Player.EQUIPMENT_SLOT_OFFHAND : Player.EQUIPMENT_SLOT_MAINHAND);
        if (weapon == null || (offhand && weapon.itemClass != Player.ITEM_CLASS_WEAPON)) {
            return 0;
        }
        int sum = 0;
        for (int[] row : weaponExpertiseAuras) {
            if (weapon.isFitToSpellRequirements(row[1], row[2])) {
                sum += row[0];
            }
        }
        return sum;
    }

    /**
     * CMaNGOS UpdateAttackPowerAndDamage(true) RAP-of-stat portion:
     * GetStat(misc) * amount / 100 into UNIT_FIELD_RANGED_ATTACK_POWER_MODS.
     */
    public void applyRangedAttackPowerOfStatPercentMod(int stat, int amount, boolean apply) {
        if (amount == 0 || stat < 0 || stat > 4 || player.isWandUser()) {
            return;
        }
        if (apply) {
            int bonus = (int) (player.getInt(UpdateFields.UNIT_FIELD_STAT0 + stat) * amount / 100.0f);
            rangedApOfStatPercentMods.add(new int[]{stat, amount, bonus});
            player.setInt(UpdateFields.UNIT_FIELD_RANGED_ATTACK_POWER_MODS,
                    player.getInt(UpdateFields.UNIT_FIELD_RANGED_ATTACK_POWER_MODS) + bonus);
            player.ranged.show();
            return;
        }
        for (int i = 0; i < rangedApOfStatPercentMods.size(); i++) {
            int[] m = rangedApOfStatPercentMods.get(i);
            if (m[0] == stat && m[1] == amount) {
                player.setInt(UpdateFields.UNIT_FIELD_RANGED_ATTACK_POWER_MODS,
                        player.getInt(UpdateFields.UNIT_FIELD_RANGED_ATTACK_POWER_MODS) - m[2]);
                rangedApOfStatPercentMods.remove(i);
                player.ranged.show();
                return;
            }
        }
    }
}
