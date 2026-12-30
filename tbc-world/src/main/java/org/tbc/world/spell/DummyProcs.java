package org.tbc.world.spell;

import org.tbc.world.combat.MeleeReach;
import org.tbc.world.entity.AuraStates;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.ProcTriggers.Cast;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Talents, buffs and set bonuses whose first aura is a dummy: the row says when they answer, and only the server knows
 * with what. From CMaNGOS Unit::HandleDummyAuraProc, Unit::HandleHasteAuraProc (Blade Flurry) and SoulLeech::OnProc.
 *
 * <p>Changes when: a talent, buff or set bonus of this kind is added or corrected.
 * <p>Works with: {@link Procs} (calls it when the row answers), {@link ProcRules} (when that is), {@link ProcTriggers}
 * (what a cast looks like), {@link ItemProcs} (the same for trinkets), {@link ScriptedAmounts} (numbers that belong
 * together).
 */
final class DummyProcs {
    private static final int COMBUSTION = 11129;
    private static final int COMBUSTION_BONUS = 28682;
    private static final int IGNITE_BURNS = 12654;
    private static final int MANA_OF_ELEMENTS = 29077;
    private static final int MANA_OF_ABSORPTION = 29442;
    private static final int SOUL_LEECHED = 30294;
    private static final int ENERGY_BACK = 31663;
    private static final int THRILL = 34720;
    private static final int THRILL_PERCENT = 40;
    private static final int ATTUNED = 31786;
    private static final int EYE_FOR_AN_EYE = 25997;
    private static final int SECOND_BLADE = 12723;
    private static final int SECOND_BLADE_NORMALIZED = 26654;
    private static final int BLADE_FLURRY = 22482;
    private static final int RETALIATION = 20230;
    private static final int RETALIATES = 20240;
    private static final int WHIRLWIND = 1680;
    private static final int PET_HEALING = 37381;
    private static final int HEALTH_LINK = 37382;
    private static final int SHADOWEAVE = 39372;
    private static final int SHADOWMEND = 39373;
    private static final int ORACLE = 26169;
    private static final int ORACULAR_HEAL = 26170;
    private static final int ORACLE_PERCENT = 10;
    private static final int DREAMWALKER = 28719;
    private static final int DREAMWALKER_MANA = 28742;
    private static final int DREAMWALKER_PERCENT = 30;
    /** Dreamwalker Raiment: now and then what the healed one fights with, for each tick of Rejuvenation. */
    private static final int REJUVENATED = 28716;
    private static final int REJUVENATED_PERCENT = 50;
    private static final Map<Integer, Integer> REJUVENATES = Map.of(Player.POWER_MANA, 28722, Player.POWER_RAGE, 28723,
            Player.POWER_ENERGY, 28724);
    /** Corruptor Raiment: a Shadow Bolt makes Corruption hurt more, a fire spell Immolate. */
    private static final int CORRUPTOR = 37384;
    private static final int SHADOW = 32;
    private static final int ACUMEN = 40438;
    private static final int ACUMEN_HEALS = 40440;
    private static final int ACUMEN_HARMS = 40441;
    private static final long SHADOW_WORD_PAIN = 0x8000L;
    private static final int FROST_OR_SHADOW = 48;

    private static final int SEAL_OF_VENGEANCE = 31801;
    static final int HOLY_VENGEANCE = 31803;
    private static final int FULL_VENGEANCE = 42463;
    private static final int VENGEANCE_STACKS = 5;
    /** The blow of Seal of Blood. */
    static final int SEAL_OF_BLOOD = 31893;
    static final int SEAL_OF_BLOOD_COSTS = 32221;
    static final int SEAL_OF_BLOOD_PERCENT = 10;

    private static final float SWEEP_YARDS = 5f;
    private static final int ROOT_OR_STUN = 1 << 7 - 1 | 1 << 12 - 1;
    private static final float BEHIND = (float) Math.PI;

    private static final Map<Integer, Integer> IGNITE = Map.of(11119, 4, 11120, 8, 12846, 12, 12847, 16, 12848, 20);
    private static final Map<Integer, Integer> SECOND_WIND = Map.of(29834, 29841, 29838, 29842);
    private static final Set<Integer> MASTER_OF_ELEMENTS = Set.of(29074, 29075, 29076);
    private static final Set<Integer> MAGIC_ABSORPTION = Set.of(29441, 29444, 29445, 29446, 29447);
    private static final Set<Integer> SOUL_LEECH = Set.of(30293, 30295, 30296);
    private static final Set<Integer> QUICK_RECOVERY = Set.of(31244, 31245);
    private static final Set<Integer> THRILL_OF_THE_HUNT = Set.of(34497, 34498, 34499);
    private static final Set<Integer> SPIRITUAL_ATTUNEMENT = Set.of(31785, 33776);
    private static final Set<Integer> LIGHTNING_OVERLOAD = Set.of(30675, 30678, 30679, 30680, 30681);
    /** Its first number is the chance, for each tick of Mend Pet. */
    private static final Set<Integer> IMPROVED_MEND_PET = Set.of(19572, 19573);
    private static final int MEND_PET_CURES = 24406;
    private static final Set<Integer> EYES = Set.of(9799, 25988);
    private static final Set<Integer> SWEEPING_STRIKES = Set.of(12328, 18765, 35429);
    private static final Set<Integer> BLADE_FLURRIES = Set.of(13877, 33735);
    /** Lightning Bolt and Chain Lightning, each with the free half that follows it. */
    private static final Map<Integer, Integer> OVERLOADS = Map.ofEntries(Map.entry(403, 45284), Map.entry(529, 45286),
            Map.entry(548, 45287), Map.entry(915, 45288), Map.entry(943, 45289), Map.entry(6041, 45290),
            Map.entry(10391, 45291), Map.entry(10392, 45292), Map.entry(15207, 45293), Map.entry(15208, 45294),
            Map.entry(25448, 45295), Map.entry(25449, 45296), Map.entry(421, 45297), Map.entry(930, 45298),
            Map.entry(2860, 45299), Map.entry(10605, 45300), Map.entry(25439, 45301), Map.entry(25442, 45302));
    /** Nightfall and the set bonuses that always cast the same spell on the one who has them. */
    private static final Map<Integer, Integer> ON_SELF = Map.of(18094, 17941, 18095, 17941, 37377, 37379, 39437, 37378,
            28847, 28848, 37288, 37238, 37295, 37238);
    /** Vestments of Faith: armor for the one who was healed. Seal of Blood: a second blow. Dreamwalker: Blessing of the Claw. */
    private static final Map<Integer, Integer> ON_OTHER = Map.of(28809, 28810, 31892, SEAL_OF_BLOOD, 38008, SEAL_OF_BLOOD,
            28744, 28750);

    /** These count their own charges: only what they really answered costs one. */
    private static final Set<Integer> COUNTS = Set.of(COMBUSTION, 12328, 18765, 35429, RETALIATION);
    private static final Set<Integer> ALL = all();

    private DummyProcs() {
    }

    private static Set<Integer> all() {
        Set<Integer> all = new HashSet<>(Set.of(SEAL_OF_VENGEANCE, PET_HEALING, SHADOWEAVE, ORACLE, DREAMWALKER, ACUMEN,
                REJUVENATED, CORRUPTOR));
        List.of(MASTER_OF_ELEMENTS, MAGIC_ABSORPTION, SOUL_LEECH, QUICK_RECOVERY, THRILL_OF_THE_HUNT,
                SPIRITUAL_ATTUNEMENT, LIGHTNING_OVERLOAD, IMPROVED_MEND_PET, EYES, BLADE_FLURRIES, COUNTS, ItemProcs.IDS).forEach(all::addAll);
        List.of(IGNITE, SECOND_WIND, ON_SELF, ON_OTHER).forEach(m -> all.addAll(m.keySet()));
        return Set.copyOf(all);
    }

    static boolean handles(int spell) {
        return ALL.contains(spell);
    }

    static boolean countsItself(int spell) {
        return COUNTS.contains(spell);
    }

    /** The ids for the WHERE of the loader. */
    static String ids() {
        return ALL.stream().map(String::valueOf).collect(Collectors.joining(", "));
    }

    static List<Cast> of(SpellEngine e, GameMap map, ProcRules.Rule rule, Unit owner, Unit other, Procs.Blow blow) {
        int id = rule.id();
        if (ItemProcs.IDS.contains(id)) {
            return ItemProcs.of(e, map, id, owner, other, blow);
        }
        SpellInfo by = blow.spell();
        int amount = SpellMods.value(owner, id, 0, rule.effects().get(0).amount());
        if (ON_SELF.containsKey(id)) {
            return List.of(new Cast(ON_SELF.get(id), 0, true));
        }
        if (ON_OTHER.containsKey(id)) {
            return List.of(new Cast(ON_OTHER.get(id), 0, false));
        }
        if (IGNITE.containsKey(id)) {
            return worth(IGNITE_BURNS, blow.amount() * IGNITE.get(id) / 100, false);
        }
        if (MASTER_OF_ELEMENTS.contains(id)) {
            return worth(MANA_OF_ELEMENTS, by == null ? 0 : SpellPowerCost.byTheBook(Procs.character(owner), by) * amount / 100, true);
        }
        if (MAGIC_ABSORPTION.contains(id)) {
            return worth(MANA_OF_ABSORPTION, owner.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1) * amount / 100, true);
        }
        if (SECOND_WIND.containsKey(id)) {
            return by != null && (blow.ex() & (ProcRules.HIT | ProcRules.CRIT)) != 0
                    && e.rules.immunity.has(by.id(), ROOT_OR_STUN)
                    ? List.of(new Cast(SECOND_WIND.get(id), 0, true)) : List.of();
        }
        if (SOUL_LEECH.contains(id)) {
            return worth(SOUL_LEECHED, blow.amount() * amount / 100, true);
        }
        if (QUICK_RECOVERY.contains(id)) {
            return worth(ENERGY_BACK, by == null ? 0 : by.mana() * amount / 100, true);
        }
        if (THRILL_OF_THE_HUNT.contains(id)) {
            return worth(THRILL, by == null ? 0 : by.mana() * THRILL_PERCENT / 100, true);
        }
        if (SPIRITUAL_ATTUNEMENT.contains(id)) {
            // Not for First Aid, and not for a heal that came too late.
            return e.rules.traits.isAbility(by.id()) ? List.of() : worth(ATTUNED, blow.gained() * amount / 100, true);
        }
        if (IMPROVED_MEND_PET.contains(id)) {
            return e.missRoll.getAsDouble() * 100 < amount ? List.of(new Cast(MEND_PET_CURES, 0, false)) : List.of();
        }
        if (LIGHTNING_OVERLOAD.contains(id)) {
            return by != null && OVERLOADS.containsKey(by.id()) ? List.of(new Cast(OVERLOADS.get(by.id()), 0, false))
                    : List.of();
        }
        if (EYES.contains(id)) {
            return by == null || !e.rules.traits.magic(by.id()) ? List.of()
                    : worth(EYE_FOR_AN_EYE, Math.min(owner.maxHealth() / 2, blow.amount() * amount / 100), false);
        }
        if (SWEEPING_STRIKES.contains(id)) {
            return sweep(e, map, owner, other, blow);
        }
        if (BLADE_FLURRIES.contains(id)) {
            Unit next = another(e, map, owner, other, BLADE_FLURRY);
            return next == null ? List.of() : List.of(new Cast(BLADE_FLURRY, blow.amount(), false, next));
        }
        return switch (id) {
            case COMBUSTION -> List.of(new Cast(COMBUSTION_BONUS, 0, true));
            case RETALIATION -> org.tbc.world.combat.MeleeReach.hasInArc(owner, other, BEHIND)
                    ? List.of(new Cast(RETALIATES, 0, false)) : List.of();
            case SEAL_OF_VENGEANCE -> JudgementAuras.holyVengeance(owner, other) < VENGEANCE_STACKS
                    ? List.of(new Cast(HOLY_VENGEANCE, 0, false))
                    : List.of(new Cast(FULL_VENGEANCE, 0, false), new Cast(HOLY_VENGEANCE, 0, false));
            case PET_HEALING -> pet(map, owner, blow.amount() * amount / 100);
            case SHADOWEAVE -> by == null || (by.school() & FROST_OR_SHADOW) == 0 ? List.of()
                    : worth(SHADOWMEND, blow.amount() * amount / 100, true);
            case ORACLE -> worth(ORACULAR_HEAL, blow.amount() * ORACLE_PERCENT / 100, true);
            case DREAMWALKER -> worth(DREAMWALKER_MANA, by == null ? 0 : by.mana() * DREAMWALKER_PERCENT / 100, true);
            case REJUVENATED -> e.missRoll.getAsDouble() * 100 < REJUVENATED_PERCENT ? rejuvenated(other) : List.of();
            case CORRUPTOR -> by == null ? List.of() : List.of(new Cast((by.school() & SHADOW) != 0
                    ? ScriptedAmounts.WORSE_CORRUPTION : ScriptedAmounts.WORSE_IMMOLATE, 0, false));
            case ACUMEN -> List.of(new Cast((e.rules.of(by.id()).familyFlags() & SHADOW_WORD_PAIN) != 0
                    ? ACUMEN_HARMS : ACUMEN_HEALS, 0, true));
            default -> List.of();
        };
    }

    private static List<Cast> rejuvenated(Unit other) {
        Integer power = REJUVENATES.get(other.getInt(UpdateFields.UNIT_FIELD_BYTES_0) >>> 24);
        return power == null ? List.of() : List.of(new Cast(power, 0, false));
    }

    private static List<Cast> worth(int spell, int value, boolean self) {
        return value <= 0 ? List.of() : List.of(new Cast(spell, value, self));
    }

    /** The same damage on a second enemy. Whirlwind, and Execute on somebody in good health, strike anew instead. */
    private static List<Cast> sweep(SpellEngine e, GameMap map, Unit owner, Unit other, Procs.Blow blow) {
        SpellInfo by = blow.spell();
        if (by != null && (by.id() == SECOND_BLADE || by.id() == SECOND_BLADE_NORMALIZED)) {
            return List.of();
        }
        Unit next = another(e, map, owner, other, SECOND_BLADE);
        if (next == null) {
            return List.of();
        }
        boolean anew = by != null && (by.id() == WHIRLWIND
                || e.rules.of(by.id()).targetAuraState() == AuraStates.AURA_STATE_HEALTHLESS_20_PERCENT
                        && !next.states.hasAuraState(AuraStates.AURA_STATE_HEALTHLESS_20_PERCENT));
        return List.of(anew ? new Cast(SECOND_BLADE_NORMALIZED, 0, false, next)
                : new Cast(SECOND_BLADE, blow.amount(), false, next));
    }

    /** Unit::SelectRandomUnfriendlyTarget. */
    private static Unit another(SpellEngine e, GameMap map, Unit owner, Unit struck, int spell) {
        SpellInfo sp = e.catalog.info(spell);
        if (map == null || sp == null) {
            return null;
        }
        List<Unit> near = e.rules.area.foes(e, map, owner, sp, AreaTargets.Point.of(owner), SWEEP_YARDS).stream()
                .filter(u -> u != struck && !(u instanceof Creature c && c.isCritter())).toList();
        return near.isEmpty() ? null : near.get(Math.min(near.size() - 1, (int) (e.missRoll.getAsDouble() * near.size())));
    }

    private static List<Cast> pet(GameMap map, Unit owner, int amount) {
        Creature pet = map == null || !(owner instanceof Player p) || p.controlledPet() == null ? null
                : map.creatures.get(p.controlledPet().guid);
        return pet == null || amount <= 0 ? List.of() : List.of(new Cast(HEALTH_LINK, amount, false, pet));
    }

    /** Combustion lasts for three critical hits; the others pay for every answer. */
    static boolean pays(int spell, Procs.Blow blow) {
        return spell != COMBUSTION || (blow.ex() & ProcRules.CRIT) != 0;
    }

    /** Unit::RemoveSpellAuraHolder: Combustion and its bonus end together, in the next tick. */
    static void endCombustion(Unit unit, int ended) {
        int partner = ended == COMBUSTION ? COMBUSTION_BONUS : ended == COMBUSTION_BONUS ? COMBUSTION : 0;
        for (int i = 0; partner != 0 && i < unit.auras.size(); i++) {
            Unit.Aura a = unit.auras.get(i);
            if (a.spellId() == partner) {
                unit.auras.set(i, new Unit.Aura(a.spellId(), a.durationMs(), a.stacks(), a.mechanic(), 1,
                        a.amplitudeMs(), a.nextTickAtMs(), a.casterGuid()));
            }
        }
    }
}
