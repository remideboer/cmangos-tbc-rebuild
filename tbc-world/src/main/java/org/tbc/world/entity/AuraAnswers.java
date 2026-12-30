package org.tbc.world.entity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * Auras that do something back when something happens to a unit: thorns, reflected spells, a totem that draws a spell,
 * the soul shard of a drained enemy, and the scripts that a talent switches on.
 *
 * <p>Changes when: an aura has to answer another event. Auras with a chance on a blow are in {@code Procs}.
 */
public final class AuraAnswers {
    /** SPELL_AURA_OVERRIDE_CLASS_SCRIPTS — misc script id → applying spell id. */
    private final java.util.HashMap<Integer, Integer> classScripts = new java.util.HashMap<>();
    /** SPELL_AURA_SPELL_MAGNET — SelectMagnetTarget redirects magic to aura caster. */
    private final java.util.ArrayList<Unit> spellMagnets = new java.util.ArrayList<>();
    /** SPELL_AURA_ADD_CASTER_HIT_TRIGGER — SelectMagnetTarget melee/ranged path. */
    private final java.util.ArrayList<CasterHitTrigger> casterHitTriggers = new java.util.ArrayList<>();
    /** SPELL_AURA_DAMAGE_SHIELD stacks — DealMeleeDamage reflect. */
    private final java.util.ArrayList<DamageShield> damageShields = new java.util.ArrayList<>();
    /** CMaNGOS GetTotalAuraModifier(SPELL_AURA_REFLECT_SPELLS). */
    private int reflectSpellsChance;
    /** SPELL_AURA_REFLECT_SPELLS_SCHOOL — GetTotalAuraModifierByMiscMask. */
    private final java.util.ArrayList<int[]> reflectSpellsSchoolMods = new java.util.ArrayList<>();
    /** SPELL_AURA_PROC_TRIGGER_DAMAGE stacks — HandleProcTriggerDamageAuraProc. */
    private final java.util.ArrayList<ProcTriggerDamage> procTriggerDamages = new java.util.ArrayList<>();
    /** SPELL_AURA_CHANNEL_DEATH_ITEM — create item for caster on death remove. */
    private final java.util.ArrayList<ChannelDeathItem> channelDeathItems = new java.util.ArrayList<>();

    /** Chance percent to redirect physical hit to {@code caster}. */
    public record CasterHitTrigger(Unit caster, int chance) {}

    /** One DAMAGE_SHIELD aura entry (spellId, amount, schoolMask). */
    public record DamageShield(int spellId, int amount, int schoolMask) {
    }

    /** One PROC_TRIGGER_DAMAGE aura entry (spellId, amount, schoolMask). */
    public record ProcTriggerDamage(int spellId, int amount, int schoolMask) {
    }

    /** One CHANNEL_DEATH_ITEM aura (itemId × count → caster on death). */
    public record ChannelDeathItem(int spellId, int itemId, int count, Unit caster) {
    }

    /** CMaNGOS SPELL_AURA_SPELL_MAGNET apply/unapply (magnet = aura caster). */
    public void applySpellMagnet(Unit magnetCaster, boolean apply) {
        if (apply) {
            if (magnetCaster != null) {
                spellMagnets.add(magnetCaster);
            }
            return;
        }
        if (magnetCaster != null) {
            spellMagnets.remove(magnetCaster);
            return;
        }
        if (!spellMagnets.isEmpty()) {
            spellMagnets.remove(0);
        }
    }

    /**
     * CMaNGOS SelectMagnetTarget + UseMagnet — first alive magnet caster, consumed.
     */
    public Unit takeSpellMagnet() {
        while (!spellMagnets.isEmpty()) {
            Unit magnet = spellMagnets.remove(0);
            if (magnet != null && magnet.alive()) {
                return magnet;
            }
        }
        return null;
    }

    /** Peek without consume — true when any magnet is registered. */
    public boolean hasSpellMagnet() {
        return !spellMagnets.isEmpty();
    }

    /** CMaNGOS SPELL_AURA_ADD_CASTER_HIT_TRIGGER apply/unapply. */
    public void applyCasterHitTrigger(Unit magnetCaster, int chance, boolean apply) {
        if (apply) {
            if (magnetCaster != null) {
                casterHitTriggers.add(new CasterHitTrigger(magnetCaster, chance));
            }
            return;
        }
        if (magnetCaster != null) {
            casterHitTriggers.removeIf(t -> t.caster() == magnetCaster);
            return;
        }
        if (!casterHitTriggers.isEmpty()) {
            casterHitTriggers.remove(0);
        }
    }

    /**
     * CMaNGOS SelectMagnetTarget melee path — first alive trigger that passes chance, consumed.
     * Failed rolls leave the trigger for a later hit.
     */
    public Unit takeCasterHitTrigger() {
        var it = casterHitTriggers.iterator();
        while (it.hasNext()) {
            CasterHitTrigger t = it.next();
            if (t.caster() == null || !t.caster().alive()) {
                it.remove();
                continue;
            }
            if (t.chance() <= 0) {
                continue;
            }
            if (t.chance() < 100
                    && java.util.concurrent.ThreadLocalRandom.current().nextInt(100) >= t.chance()) {
                continue;
            }
            it.remove();
            return t.caster();
        }
        return null;
    }

    public boolean hasCasterHitTrigger() {
        return !casterHitTriggers.isEmpty();
    }

    /** CMaNGOS Unit::RegisterOverrideScriptAura / HasOverrideScript / GetOverrideScript. */
    public void registerOverrideScriptAura(int scriptId, int spellId, boolean apply) {
        if (scriptId == 0) {
            return;
        }
        if (apply) {
            classScripts.put(scriptId, spellId);
        } else {
            classScripts.remove(scriptId);
        }
    }

    public boolean hasOverrideScript(int scriptId) {
        return classScripts.containsKey(scriptId);
    }

    public int overrideScriptSpellId(int scriptId) {
        return classScripts.getOrDefault(scriptId, 0);
    }

    /** CMaNGOS SPELL_AURA_REFLECT_SPELLS apply/unapply — feed {@link #reflectChance()}. */
    public void applyReflectSpells(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        reflectSpellsChance += apply ? amount : -amount;
    }

    /** CMaNGOS SPELL_AURA_REFLECT_SPELLS_SCHOOL apply/unapply. */
    public void applyReflectSpellsSchool(int schoolMask, int amount, boolean apply) {
        if (schoolMask == 0 || amount == 0) {
            return;
        }
        if (apply) {
            reflectSpellsSchoolMods.add(new int[]{schoolMask, amount});
            return;
        }
        for (int i = 0; i < reflectSpellsSchoolMods.size(); i++) {
            int[] m = reflectSpellsSchoolMods.get(i);
            if (m[0] == schoolMask && m[1] == amount) {
                reflectSpellsSchoolMods.remove(i);
                return;
            }
        }
    }

    /** CMaNGOS GetTotalAuraModifier(SPELL_AURA_REFLECT_SPELLS) portion of GetReflectChance. */
    public int reflectChance() {
        return reflectSpellsChance;
    }

    /**
     * CMaNGOS GetReflectChance(schoolMask) — REFLECT_SPELLS + REFLECT_SPELLS_SCHOOL by mask.
     */
    public int reflectChance(int schoolMask) {
        if (schoolMask == 0) {
            return reflectSpellsChance;
        }
        int sum = reflectSpellsChance;
        for (int[] m : reflectSpellsSchoolMods) {
            if ((m[0] & schoolMask) != 0) {
                sum += m[1];
            }
        }
        return sum;
    }

    /** CMaNGOS GetAurasByType(SPELL_AURA_DAMAGE_SHIELD) — oldest first. */
    public java.util.List<DamageShield> damageShields() {
        return java.util.List.copyOf(damageShields);
    }

    /** CMaNGOS GetAurasByType(SPELL_AURA_PROC_TRIGGER_DAMAGE) — oldest first. */
    public java.util.List<ProcTriggerDamage> procTriggerDamages() {
        return java.util.List.copyOf(procTriggerDamages);
    }

    /** CMaNGOS GetAurasByType(SPELL_AURA_CHANNEL_DEATH_ITEM). */
    public java.util.List<ChannelDeathItem> channelDeathItems() {
        return java.util.List.copyOf(channelDeathItems);
    }

    public void addChannelDeathItem(int spellId, int itemId, int count, Unit caster) {
        if (itemId <= 0 || count <= 0 || caster == null) {
            return;
        }
        channelDeathItems.add(new ChannelDeathItem(spellId, itemId, count, caster));
    }

    public void removeChannelDeathItem(int spellId, int itemId, int count, Unit caster) {
        for (int i = 0; i < channelDeathItems.size(); i++) {
            ChannelDeathItem c = channelDeathItems.get(i);
            if (c.spellId() == spellId && c.itemId() == itemId && c.count() == count
                    && c.caster() == caster) {
                channelDeathItems.remove(i);
                return;
            }
        }
    }

    public void clearChannelDeathItems() {
        channelDeathItems.clear();
    }

    public void addProcTriggerDamage(int spellId, int amount, int schoolMask) {
        if (amount <= 0) {
            return;
        }
        procTriggerDamages.add(new ProcTriggerDamage(spellId, amount, schoolMask));
    }

    public void removeProcTriggerDamage(int spellId, int amount, int schoolMask) {
        for (int i = 0; i < procTriggerDamages.size(); i++) {
            ProcTriggerDamage p = procTriggerDamages.get(i);
            if (p.spellId() == spellId && p.amount() == amount && p.schoolMask() == schoolMask) {
                procTriggerDamages.remove(i);
                return;
            }
        }
    }

    public void addDamageShield(int spellId, int amount, int schoolMask) {
        if (amount <= 0) {
            return;
        }
        damageShields.add(new DamageShield(spellId, amount, schoolMask));
    }

    public void removeDamageShield(int spellId, int amount, int schoolMask) {
        for (int i = 0; i < damageShields.size(); i++) {
            DamageShield s = damageShields.get(i);
            if (s.spellId() == spellId && s.amount() == amount && s.schoolMask() == schoolMask) {
                damageShields.remove(i);
                return;
            }
        }
    }
}
