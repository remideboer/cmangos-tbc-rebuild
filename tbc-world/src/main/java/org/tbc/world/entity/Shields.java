package org.tbc.world.entity;

import org.tbc.world.spell.AppliedAuras;

import java.util.ArrayList;
import java.util.List;

/**
 * What stands between a blow and the health of a unit: shields that absorb it, shields that pay with mana, and allies
 * that take a part of it.
 *
 * <p>Changes when: a new kind of shield appears, or the order in which they work changes.
 */
public final class Shields {
    private final Unit unit;

    Shields(Unit unit) {
        this.unit = unit;
    }

    /** SPELL_AURA_SCHOOL_ABSORB stacks — Unit::CalculateAbsorbAndResist. */
    private final java.util.ArrayList<SchoolAbsorb> schoolAbsorbs = new java.util.ArrayList<>();
    /** SPELL_AURA_MANA_SHIELD — absorb burns mana × multiplier. */
    private final java.util.ArrayList<ManaShield> manaShields = new java.util.ArrayList<>();
    private final java.util.ArrayList<Unit.Aura> spentShields = new java.util.ArrayList<>();
    /** SPELL_AURA_SPLIT_DAMAGE_PCT stacks — CalculateAbsorbAndResist split loop. */
    private final java.util.ArrayList<SplitDamagePct> splitDamagePcts = new java.util.ArrayList<>();
    /** SPELL_AURA_SPLIT_DAMAGE_FLAT stacks — CalculateAbsorbAndResist flat split loop. */
    private final java.util.ArrayList<SplitDamageFlat> splitDamageFlats = new java.util.ArrayList<>();
    /** Set along with the aura; without a world only the health of the bearer goes down. */
    public Sharing sharing = (bearer, spellId, damage, schoolMask) -> {
        bearer.setHealth(bearer.health() - damage);
        return true;
    };

    /** What happens to the part of the damage that another unit takes. */
    @FunctionalInterface
    public interface Sharing {
        /** False when {@code bearer} is not there to take it. */
        boolean takes(Unit bearer, int spellId, int damage, int schoolMask);
    }

    /** One SPLIT_DAMAGE_PCT aura (pct of remaining → alive caster). */
    public record SplitDamagePct(int spellId, int pct, int schoolMask, Unit caster) {
    }

    /** One SPLIT_DAMAGE_FLAT aura (flat of remaining → alive caster). */
    public record SplitDamageFlat(int spellId, int amount, int schoolMask, Unit caster) {
    }

    /**
     * One MANA_SHIELD aura — amount depletes; mana cost = absorbed × manaMultiplier.
     */
    public static final class ManaShield {
        private final int spellId;
        private int amount;
        private final int schoolMask;
        private float manaMultiplier;

        public ManaShield(int spellId, int amount, int schoolMask, float manaMultiplier) {
            this.spellId = spellId;
            this.amount = amount;
            this.schoolMask = schoolMask;
            this.manaMultiplier = manaMultiplier;
        }

        public int spellId() {
            return spellId;
        }

        public int amount() {
            return amount;
        }

        public int schoolMask() {
            return schoolMask;
        }

        public float manaMultiplier() {
            return manaMultiplier;
        }

        public int take(int damage) {
            int absorbed = Math.min(amount, damage);
            amount -= absorbed;
            return absorbed;
        }
    }

    /**
     * One SCHOOL_ABSORB aura entry — amount depletes in place (CMaNGOS mod->m_amount).
     */
    public static final class SchoolAbsorb {
        private final int spellId;
        private int amount;
        private final int schoolMask;

        public SchoolAbsorb(int spellId, int amount, int schoolMask) {
            this.spellId = spellId;
            this.amount = amount;
            this.schoolMask = schoolMask;
        }

        public int spellId() {
            return spellId;
        }

        public int amount() {
            return amount;
        }

        public int schoolMask() {
            return schoolMask;
        }

        /** Absorb up to {@code damage}; returns absorbed and reduces remaining pool. */
        public int take(int damage) {
            int absorbed = Math.min(amount, damage);
            amount -= absorbed;
            return absorbed;
        }
    }

    /** CMaNGOS GetAurasByType(SPELL_AURA_SCHOOL_ABSORB) — oldest first; amounts mutate. */
    public java.util.List<SchoolAbsorb> schoolAbsorbs() {
        return java.util.List.copyOf(schoolAbsorbs);
    }

    public void addSchoolAbsorb(int spellId, int amount, int schoolMask) {
        if (amount <= 0 || schoolMask == 0) {
            return;
        }
        schoolAbsorbs.add(new SchoolAbsorb(spellId, amount, schoolMask));
    }

    public void removeSchoolAbsorb(int spellId, int schoolMask) {
        for (int i = 0; i < schoolAbsorbs.size(); i++) {
            SchoolAbsorb s = schoolAbsorbs.get(i);
            if (s.spellId() == spellId && s.schoolMask() == schoolMask) {
                schoolAbsorbs.remove(i);
                return;
            }
        }
    }

    /** What to keep of {@code aura} when unit unit logs out. */
    public AppliedAuras.Saved worthOf(Unit.Aura aura) {
        return unit.applied.worth(aura.spellId(), aura.stacks(), effect -> switch (effect.aura()) {
            case org.tbc.world.spell.AuraEngine.SPELL_AURA_SCHOOL_ABSORB -> schoolAbsorbs.stream()
                    .filter(s -> s.spellId() == effect.id()).mapToInt(SchoolAbsorb::amount).sum();
            case org.tbc.world.spell.AuraEngine.SPELL_AURA_MANA_SHIELD -> manaShields.stream()
                    .filter(s -> s.spellId() == effect.id()).mapToInt(ManaShield::amount).sum();
            default -> -1;
        });
    }

    public java.util.List<ManaShield> manaShields() {
        return java.util.List.copyOf(manaShields);
    }

    public void addManaShield(int spellId, int amount, int schoolMask, float manaMultiplier) {
        if (amount <= 0 || schoolMask == 0 || manaMultiplier <= 0f) {
            return;
        }
        manaShields.add(new ManaShield(spellId, amount, schoolMask, manaMultiplier));
    }

    /** Mana for each point that the shield {@code spellId} absorbs from now on. */
    public void manaShieldCost(int spellId, float manaMultiplier) {
        manaShields.stream().filter(s -> s.spellId() == spellId).forEach(s -> s.manaMultiplier = manaMultiplier);
    }

    public void removeManaShield(int spellId, int schoolMask) {
        for (int i = 0; i < manaShields.size(); i++) {
            ManaShield s = manaShields.get(i);
            if (s.spellId() == spellId && s.schoolMask() == schoolMask) {
                manaShields.remove(i);
                return;
            }
        }
    }

    /**
     * CMaNGOS mana-shield loop in CalculateAbsorbAndResist — burn mana × multiplier.
     */
    public int absorbManaShieldDamage(int schoolMask, int damage) {
        if (damage <= 0 || schoolMask == 0) {
            return 0;
        }
        int remaining = damage;
        int absorbed = 0;
        for (int i = 0; i < manaShields.size() && remaining > 0; ) {
            ManaShield shield = manaShields.get(i);
            if ((shield.schoolMask() & schoolMask) == 0) {
                i++;
                continue;
            }
            if (shield.amount() <= 0) {
                manaShields.remove(i);
                shieldSpent(shield.spellId());
                continue;
            }
            int maxByMana = (int) (unit.power() / shield.manaMultiplier());
            int current = Math.min(remaining, Math.min(shield.amount(), maxByMana));
            if (current <= 0) {
                i++;
                continue;
            }
            int took = shield.take(current);
            unit.setPower(unit.power() - (int) (took * shield.manaMultiplier()));
            absorbed += took;
            remaining -= took;
            if (shield.amount() <= 0) {
                manaShields.remove(i);
                shieldSpent(shield.spellId());
            } else {
                i++;
            }
        }
        return absorbed;
    }

    private void shieldSpent(int spellId) {
        for (Unit.Aura a : unit.auras) {
            if (a.spellId() == spellId) {
                spentShields.add(a);
            }
        }
        unit.auras.removeIf(a -> a.spellId() == spellId);
    }

    /** Shields that took all they could since the last call. Their icon and other effects still have to go. */
    public java.util.List<Unit.Aura> takeSpentShields() {
        if (spentShields.isEmpty()) {
            return java.util.List.of();
        }
        java.util.List<Unit.Aura> spent = spentShields.stream().filter(a -> !unit.hasAura(a.spellId())).toList();
        spentShields.clear();
        return spent;
    }

    /** CMaNGOS GetAurasByType(SPELL_AURA_SPLIT_DAMAGE_PCT) — oldest first. */
    public java.util.List<SplitDamagePct> splitDamagePcts() {
        return java.util.List.copyOf(splitDamagePcts);
    }

    public void addSplitDamagePct(int spellId, int pct, int schoolMask, Unit caster) {
        if (pct <= 0 || schoolMask == 0 || caster == null) {
            return;
        }
        splitDamagePcts.add(new SplitDamagePct(spellId, pct, schoolMask, caster));
    }

    public void removeSplitDamagePct(int spellId, int pct, int schoolMask, Unit caster) {
        for (int i = 0; i < splitDamagePcts.size(); i++) {
            SplitDamagePct s = splitDamagePcts.get(i);
            if (s.spellId() == spellId && s.pct() == pct && s.schoolMask() == schoolMask
                    && (caster == null || s.caster() == caster)) {
                splitDamagePcts.remove(i);
                return;
            }
        }
    }

    /** CMaNGOS GetAurasByType(SPELL_AURA_SPLIT_DAMAGE_FLAT) — oldest first. */
    public java.util.List<SplitDamageFlat> splitDamageFlats() {
        return java.util.List.copyOf(splitDamageFlats);
    }

    public void addSplitDamageFlat(int spellId, int amount, int schoolMask, Unit caster) {
        if (amount <= 0 || schoolMask == 0 || caster == null) {
            return;
        }
        splitDamageFlats.add(new SplitDamageFlat(spellId, amount, schoolMask, caster));
    }

    public void removeSplitDamageFlat(int spellId, int amount, int schoolMask, Unit caster) {
        for (int i = 0; i < splitDamageFlats.size(); i++) {
            SplitDamageFlat s = splitDamageFlats.get(i);
            if (s.spellId() == spellId && s.amount() == amount && s.schoolMask() == schoolMask
                    && (caster == null || s.caster() == caster)) {
                splitDamageFlats.remove(i);
                return;
            }
        }
    }

    /**
     * CMaNGOS CalculateAbsorbAndResist SPLIT_DAMAGE_FLAT — redirect flat of remaining to
     * each alive aura caster (not self); returns remaining on unit unit.
     */
    public int applySplitDamageFlat(int schoolMask, int damage) {
        if (damage <= 0 || schoolMask == 0) {
            return damage;
        }
        int remaining = damage;
        for (SplitDamageFlat s : splitDamageFlats()) {
            if (remaining <= 0) {
                break;
            }
            if ((s.schoolMask() & schoolMask) == 0) {
                continue;
            }
            Unit caster = s.caster();
            if (caster == null || caster == unit || !caster.alive()) {
                continue;
            }
            int splitted = Math.min(remaining, s.amount());
            remaining -= sharing.takes(caster, s.spellId(), splitted, schoolMask) ? splitted : 0;
        }
        return remaining;
    }

    /**
     * CMaNGOS CalculateAbsorbAndResist SPLIT_DAMAGE_PCT — redirect pct of remaining to
     * each alive aura caster (not self); returns remaining on unit unit.
     */
    public int applySplitDamagePct(int schoolMask, int damage) {
        if (damage <= 0 || schoolMask == 0) {
            return damage;
        }
        int remaining = damage;
        for (SplitDamagePct s : splitDamagePcts()) {
            if (remaining <= 0) {
                break;
            }
            if ((s.schoolMask() & schoolMask) == 0) {
                continue;
            }
            Unit caster = s.caster();
            if (caster == null || caster == unit || !caster.alive()) {
                continue;
            }
            int splitted = remaining * s.pct() / 100;
            remaining -= sharing.takes(caster, s.spellId(), splitted, schoolMask) ? splitted : 0;
        }
        return remaining;
    }

    /**
     * CMaNGOS CalculateAbsorbAndResist SCHOOL_ABSORB loop — deplete matching shields;
     * remove broken holders from {@link Unit#auras}.
     */
    public int absorbSchoolDamage(int schoolMask, int damage) {
        unit.soaked.clear();
        if (damage <= 0 || schoolMask == 0) {
            return 0;
        }
        int remaining = damage;
        int absorbed = 0;
        for (int i = 0; i < schoolAbsorbs.size() && remaining > 0; ) {
            SchoolAbsorb shield = schoolAbsorbs.get(i);
            if ((shield.schoolMask() & schoolMask) == 0) {
                i++;
                continue;
            }
            if (shield.amount() <= 0) {
                schoolAbsorbs.remove(i);
                shieldSpent(shield.spellId());
                continue;
            }
            int took = shield.take(remaining);
            unit.soaked.merge(shield.spellId(), took, Integer::sum);
            absorbed += took;
            remaining -= took;
            if (shield.amount() <= 0) {
                schoolAbsorbs.remove(i);
                shieldSpent(shield.spellId());
            } else {
                i++;
            }
        }
        return absorbed;
    }
}
