package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.entity.GearPower;
import org.tbc.world.spell.SpellEngine.SpellInfo;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Reads the amounts out of the spells behind "Equip:" lines (CMaNGOS Player::ApplyEquipSpell). Only effects that are a
 * plain sum are read here.
 *
 * <p>Changes when: another line of an item has to count.
 * <p>Works with: {@link Passives} (puts on the other lines), {@code WornAuras} (asks for the sums), {@link GearPower}
 * (where it adds them).
 */
public final class EquipSpells {
    private static final Logger log = LoggerFactory.getLogger(EquipSpells.class);
    private static final int NORMAL = 1;
    private static final int STATS = 5;

    /** The auras that {@link #add} makes a sum of. */
    static final Set<Integer> SUMMED = Set.of(AuraEngine.SPELL_AURA_MOD_DAMAGE_DONE,
            AuraEngine.SPELL_AURA_MOD_HEALING_DONE, AuraEngine.SPELL_AURA_MOD_ATTACK_POWER,
            AuraEngine.SPELL_AURA_MOD_RANGED_ATTACK_POWER, AuraEngine.SPELL_AURA_MOD_POWER_REGEN,
            AuraEngine.SPELL_AURA_MOD_SHIELD_BLOCKVALUE, AuraEngine.SPELL_AURA_MOD_RANGED_AMMO_HASTE,
            AuraEngine.SPELL_AURA_MOD_RATING, SpellEngine.SPELL_AURA_MOD_RESISTANCE,
            AuraEngine.SPELL_AURA_MOD_TARGET_RESISTANCE, AuraEngine.SPELL_AURA_MOD_STAT,
            AuraEngine.SPELL_AURA_MOD_HEALTH_REGEN_IN_COMBAT);

    /** Part of the numbers of the gear, so never an aura of its own. */
    public static boolean sums(int aura) {
        return SUMMED.contains(aura);
    }

    /** Spell id to the shapeshift mask it is limited to (spell_template Stances). */
    private final Map<Integer, Integer> forms = new HashMap<>();

    public void putForms(int spellId, int mask) {
        forms.put(spellId, mask);
    }

    void load(Connection c) {
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT Id, Stances FROM spell_template WHERE Stances <> 0")) {
            while (rs.next()) {
                putForms(SpellTemplateLoader.sqlInt(rs, "Id"), SpellTemplateLoader.sqlInt(rs, "Stances"));
            }
        } catch (Exception e) {
            log.warn("spell_template Stances load failed: {}", e.getMessage());
        }
    }

    /** Adds every effect of {@code spellId} that is a plain sum to {@code into}. */
    public void add(SpellEngine engine, int spellId, GearPower into) {
        add(engine, spellId, into, 0);
    }

    /** {@code amount} replaces that of every effect; 0 keeps them. */
    public void add(SpellEngine engine, int spellId, GearPower into, int amount) {
        SpellInfo first = engine.info(spellId);
        if (first == null) {
            return;
        }
        add(first, into, amount);
        List<SpellInfo> extras = engine.extraEffectsOf(spellId);
        if (extras != null) {
            extras.forEach(x -> add(x, into, amount));
        }
    }

    private void add(SpellInfo sp, GearPower into, int given) {
        if (sp.effect() != SpellEngine.EFFECT_APPLY_AURA) {
            return;
        }
        int amount = given != 0 ? given : (sp.minDmg() + sp.maxDmg()) / 2;
        int misc = sp.misc();
        switch (sp.aura()) {
            case AuraEngine.SPELL_AURA_MOD_DAMAGE_DONE -> into.addDamage(misc, amount);
            case AuraEngine.SPELL_AURA_MOD_HEALING_DONE -> into.healing += amount;
            case AuraEngine.SPELL_AURA_MOD_ATTACK_POWER ->
                    into.addAttackPower(forms.getOrDefault(sp.id(), 0), amount);
            case AuraEngine.SPELL_AURA_MOD_RANGED_ATTACK_POWER -> into.rangedAttackPower += amount;
            case AuraEngine.SPELL_AURA_MOD_POWER_REGEN -> into.mp5 += misc == 0 ? amount : 0;
            case AuraEngine.SPELL_AURA_MOD_HEALTH_REGEN_IN_COMBAT -> into.hp5 += amount;
            case AuraEngine.SPELL_AURA_MOD_SHIELD_BLOCKVALUE -> into.block += amount;
            case AuraEngine.SPELL_AURA_MOD_RANGED_AMMO_HASTE -> into.ammoHaste = Math.max(into.ammoHaste, amount);
            case AuraEngine.SPELL_AURA_MOD_RATING -> addToBits(into.ratings, misc, amount);
            case SpellEngine.SPELL_AURA_MOD_RESISTANCE -> addToBits(into.resistances, misc, amount);
            case AuraEngine.SPELL_AURA_MOD_TARGET_RESISTANCE -> {
                into.targetArmor += (misc & NORMAL) != 0 ? amount : 0;
                into.targetResistance += (misc & AuraEngine.SPELL_SCHOOL_MASK_SPELL) == AuraEngine.SPELL_SCHOOL_MASK_SPELL
                        ? amount : 0;
            }
            case AuraEngine.SPELL_AURA_MOD_STAT -> addStat(into.stats, misc, amount);
            default -> { }
        }
    }

    private static void addToBits(int[] sums, int mask, int amount) {
        for (int i = 0; i < sums.length; i++) {
            if ((mask & 1 << i) != 0) {
                sums[i] += amount;
            }
        }
    }

    /** Misc -1 is every stat. */
    private static void addStat(int[] sums, int stat, int amount) {
        for (int i = 0; i < STATS; i++) {
            if (stat == i || stat == -1) {
                sums[i] += amount;
            }
        }
    }
}
