package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.spell.ProcTriggers.Cast;
import org.tbc.world.spell.SpellEngine.SpellInfo;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Trinkets, necks, relics and set bonuses that are a dummy: the row says when they answer, and only the server knows with
 * what. From CMaNGOS Unit::HandleDummyAuraProc, PaladinTier6Trinket and Judgement::OnEffectExecute.
 */
final class ItemProcs {
    private static final int CASTER_NECK = 45481;
    private static final int MELEE_NECK = 45482;
    private static final int TANK_NECK = 45483;
    private static final int HEALER_NECK = 45484;
    private static final int ALDOR = 932;
    private static final int SCRYERS = 934;
    private static final int EXALTED = 42_000;
    /** Faction.dbc: draenei start as friends of the Aldor, blood elves of the Scryers. */
    private static final int HEAD_START = 3500;
    private static final int BLOOD_ELF = 10;
    private static final int DRAENEI = 11;
    /** What each neck casts for the Aldor, and for the Scryers. */
    private static final Map<Integer, int[]> NECKS = Map.of(CASTER_NECK, new int[] {45479, 45429},
            MELEE_NECK, new int[] {45480, 45428}, TANK_NECK, new int[] {45432, 45431},
            HEALER_NECK, new int[] {45478, 45430});

    /** The Ashtongue Talismans. */
    private static final int EQUILIBRIUM = 40442;
    private static final int VISION = 40463;
    private static final int ZEAL = 40470;
    private static final int ZEAL_HEALS = 40471;
    private static final int ZEAL_JUDGES = 40472;
    private static final int ZEAL_ON_HEAL = 15;
    private static final int ZEAL_ON_JUDGEMENT = 50;
    private static final long FLASH_OR_HOLY_LIGHT = 0xC0000000L;
    /** The spells that a talisman hears, with the chance and the spell it answers with. */
    private record Answer(long family, int percent, int spell) {
    }

    private static final Map<Integer, List<Answer>> TALISMANS = Map.of(
            EQUILIBRIUM, List.of(new Answer(0x4L, 25, 40445), new Answer(0x10L, 25, 40446),
                    new Answer(0x44000000000L, 40, 40452)),
            VISION, List.of(new Answer(0x1L, 15, 40465), new Answer(0x80L, 10, 40465),
                    new Answer(0x1000000000L, 50, 40466)));

    private static final int IMPROVED_JUDGEMENT = 37188;
    private static final int IMPROVED_JUDGEMENT_MANA = 43838;

    /** Gloves of the rogue and the druid: Deadly Throw and Maim interrupt. */
    private static final Set<Integer> INTERRUPTING = Set.of(32748, 44835);
    private static final int INTERRUPT = 32747;
    private static final int FLOWING_WATER = 28849;
    private static final int FLOWING_WATER_MANA = 28850;

    private static final int OBSIDIAN_ARMOR = 27539;
    private static final int ADAPTIVE_WARDING = 28764;
    private static final long MAGE_ARMOR = 0x10000000L;
    private static final int MAGE = 3;
    /** By SpellSchoolMask. */
    private static final Map<Integer, Integer> OBSIDIAN = Map.of(2, 27536, 4, 27533, 8, 27538, 16, 27534, 32, 27535,
            64, 27540);
    private static final Map<Integer, Integer> WARDING = Map.of(4, 28765, 8, 28768, 16, 28766, 32, 28769, 64, 28770);

    private static final int MADNESS = 39446;
    private static final List<Integer> MAD_HYBRID = List.of(39511, 40997, 40998, 40999, 41002, 41005, 41009, 41011, 41409);
    private static final List<Integer> MAD_FIGHTER = List.of(39511, 40997, 40998, 41002, 41005, 41011);
    private static final List<Integer> MAD_CASTER = List.of(40999, 41002, 41005, 41009, 41011, 41406, 41409);
    private static final List<Integer> MAD_HUNTER = List.of(40997, 40999, 41002, 41005, 41009, 41011, 41406, 41409);
    private static final int CLASS_WARRIOR = 1;
    private static final int CLASS_PALADIN = 2;
    private static final int CLASS_HUNTER = 3;
    private static final int CLASS_ROGUE = 4;
    private static final int CLASS_DRUID = 11;

    /** The Zandalarian charms and the power that every spell or blow wears down. */
    private static final Map<Integer, Integer> CHARMS = Map.of(24658, 24659, 24661, 24662);

    static final Set<Integer> IDS = ids();

    private ItemProcs() {
    }

    private static Set<Integer> ids() {
        Set<Integer> all = new HashSet<>(Set.of(ZEAL, FLOWING_WATER, OBSIDIAN_ARMOR, ADAPTIVE_WARDING, MADNESS));
        all.addAll(NECKS.keySet());
        all.addAll(TALISMANS.keySet());
        all.addAll(INTERRUPTING);
        all.addAll(CHARMS.keySet());
        return Set.copyOf(all);
    }

    static List<Cast> of(SpellEngine e, GameMap map, int id, Unit owner, Unit other, Procs.Blow blow) {
        SpellInfo by = blow.spell();
        long family = by == null ? 0 : e.rules.of(by.id()).familyFlags();
        if (NECKS.containsKey(id)) {
            return neck(e, map, id, owner, other);
        }
        if (TALISMANS.containsKey(id)) {
            return TALISMANS.get(id).stream().filter(a -> (a.family() & family) != 0).findFirst()
                    .filter(a -> chance(e, a.percent())).map(a -> onSelf(a.spell())).orElse(List.of());
        }
        if (INTERRUPTING.contains(id)) {
            return other == owner ? List.of() : List.of(new Cast(INTERRUPT, 0, false));
        }
        if (CHARMS.containsKey(id)) {
            wearDown(e, map, owner, CHARMS.get(id));
            return List.of();
        }
        return switch (id) {
            case ZEAL -> (family & FLASH_OR_HOLY_LIGHT) != 0 && chance(e, ZEAL_ON_HEAL)
                    ? List.of(new Cast(ZEAL_HEALS, 0, false)) : List.of();
            case FLOWING_WATER -> onSelf(FLOWING_WATER_MANA);
            case OBSIDIAN_ARMOR -> bySchool(OBSIDIAN, by);
            case ADAPTIVE_WARDING -> owner.auras.stream().map(a -> e.rules.of(a.spellId()))
                    .anyMatch(r -> r.family() == MAGE && (r.familyFlags() & MAGE_ARMOR) != 0)
                    ? bySchool(WARDING, by) : List.of();
            default -> onSelf(madness(e, Procs.character(owner)));
        };
    }

    private static List<Cast> onSelf(int spell) {
        return List.of(new Cast(spell, 0, true));
    }

    private static boolean chance(SpellEngine e, int percent) {
        return e.missRoll.getAsDouble() * 100 < percent;
    }

    private static List<Cast> bySchool(Map<Integer, Integer> spells, SpellInfo by) {
        Integer spell = by == null ? null : spells.get(Integer.lowestOneBit(by.school()));
        return spell == null ? List.of() : onSelf(spell);
    }

    private static int madness(SpellEngine e, Player p) {
        List<Integer> of = switch (p.clazz) {
            case CLASS_PALADIN, CLASS_DRUID -> MAD_HYBRID;
            case CLASS_WARRIOR, CLASS_ROGUE -> MAD_FIGHTER;
            case CLASS_HUNTER -> MAD_HUNTER;
            default -> MAD_CASTER;
        };
        return of.get(Math.min(of.size() - 1, (int) (e.missRoll.getAsDouble() * of.size())));
    }

    /** The Shattered Sun Pendants serve who is exalted with the Aldor or the Scryers, and nobody else. */
    private static List<Cast> neck(SpellEngine e, GameMap map, int id, Unit owner, Unit other) {
        Player p = Procs.character(owner);
        int[] spells = NECKS.get(id);
        if (exalted(p, ALDOR, DRAENEI, BLOOD_ELF)) {
            return onSelf(spells[0]);
        }
        if (!exalted(p, SCRYERS, BLOOD_ELF, DRAENEI)) {
            return List.of();
        }
        if (id == TANK_NECK) {
            return onSelf(spells[1]);
        }
        if (id != CASTER_NECK || !e.rules.friendly(owner, other)) {
            return List.of(new Cast(spells[1], 0, false));
        }
        // A heal set it off: the bolt goes to whom the owner fights, else to whom it has selected.
        Unit foe = map == null ? null : map.creatures.get(p.victim != 0 ? p.victim : p.selection);
        return foe == null || e.rules.friendly(owner, foe) ? List.of() : List.of(new Cast(spells[1], 0, false, foe));
    }

    private static boolean exalted(Player p, int faction, int liked, int disliked) {
        int start = p.race == liked ? HEAD_START : p.race == disliked ? -HEAD_START : 0;
        return start + p.reputationStanding(faction) >= EXALTED;
    }

    /** Unstable Power and Restless Strength begin at their most. */
    static void begin(SpellEngine e, Unit target, int spell, long nowMs) {
        SpellInfo power = CHARMS.containsKey(spell) ? e.info(CHARMS.get(spell)) : null;
        if (power == null) {
            return;
        }
        for (int i = 1; i < e.rules.enchants.stackLimit(power.id()); i++) {
            TriggeredSpells.land(e, target, target, power, nowMs);
        }
        e.rules.enchants.land(e, target, e.effectMap, target, power, nowMs, Procs.wire(target));
    }

    /** The charm is over, and with it what is left of its power. */
    static void ended(SpellEngine e, Unit target, int spell) {
        Integer power = CHARMS.get(spell);
        if (power != null && target.hasAura(power)) {
            AuraRemoval.drop(e, target, power, Procs.wire(target));
        }
    }

    private static void wearDown(SpellEngine e, GameMap map, Unit owner, int power) {
        if (!owner.hasAura(power)) {
            return;
        }
        GameMap before = e.effectMap;
        e.effectMap = map;
        try {
            SpellDispel.take(e, owner, power);
        } finally {
            e.effectMap = before;
        }
    }

    /** {@code caster} judged {@code target}: mana of the Justicar set, and the talisman of the paladin. */
    static void judged(SpellEngine e, Unit caster, Unit target, long nowMs) {
        Player p = Procs.character(caster);
        if (p == null) {
            return;
        }
        if (p.gear.spells.contains(IMPROVED_JUDGEMENT)) {
            Procs.cast(e, e.effectMap, new Cast(IMPROVED_JUDGEMENT_MANA, 0, true), caster, target, nowMs);
        }
        if (p.gear.spells.contains(ZEAL) && chance(e, ZEAL_ON_JUDGEMENT)) {
            Procs.cast(e, e.effectMap, new Cast(ZEAL_JUDGES, 0, false), caster, target, nowMs);
        }
    }
}
