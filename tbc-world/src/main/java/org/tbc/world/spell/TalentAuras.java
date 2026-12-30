package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.combat.CritRules;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateFields;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Talents that give an aura for as long as something else lasts: a pet at your side (spell_pet_auras,
 * Pet::CastPetAuras), the Bestial Wrath of that pet, or stealth. And Cheat Death and Spirit of Redemption, which wait
 * for a deadly blow.
 *
 * <p>Changes when: a talent of this kind is added or corrected.
 * <p>Works with: {@link SpellRules} (holds it), {@link PetSpells} (the pet at your side), {@link SetBonuses} (set
 * bonuses that work this way), {@link SchoolAbsorbs} and {@code SpiritOfRedemption} (the deadly blow),
 * {@link TriggeredSpells} (what it is worth).
 */
public final class TalentAuras {
    private static final Logger log = LoggerFactory.getLogger(TalentAuras.class);
    /** Cast on the pet; the others are passive. */
    static final int SOUL_LINK = 19028;
    private static final int DEMONIC_KNOWLEDGE = 35696;
    private static final Map<Integer, Integer> KNOWLEDGE_PERCENT = Map.of(35691, 4, 35692, 8, 35693, 12);
    private static final int STAMINA = 2;
    private static final int INTELLECT = 3;

    private static final int BESTIAL_WRATH = 19574;
    private static final int THE_BEAST_WITHIN = 34692;
    private static final int BEAST_WITHIN = 34471;

    /** Best rank first. */
    private static final List<Integer> MASTER_OF_SUBTLETY = List.of(31223, 31222, 31221);
    private static final int SUBTLETY = 31665;
    private static final int SUBTLETY_LASTS_MS = 6_000;

    private static final List<Integer> CHEAT_DEATH = List.of(31230, 31229, 31228);
    private static final int CHEATING_DEATH = 45182;
    private static final int CHEAT_DEATH_PAUSE_MS = 60_000;
    private static final int CHEATING_DEATH_MOST = 90;
    private static final float PER_RESILIENCE = 8f;

    public static final int SPIRIT_OF_REDEMPTION = 20711;
    /** What the priest becomes for fifteen seconds. */
    public static final int SPIRIT = 27827;

    public static final int VIPER = 34074;
    /** Mana for the hunter, of the amount it is cast with. */
    private static final int VIPER_MANA = 34075;
    private static final int VIPER_SET = 38390;
    private static final int VIPER_SET_PERCENT = 5;
    private static final int VIPER_EVERY_MS = 5_000;

    /** {@code pet} 0 is every kind of pet; {@code line} is the same for all ranks. */
    private record Row(String line, int spell, int pet, int aura) {
    }

    private final List<Row> rows = new ArrayList<>();
    private final Set<Integer> auras = new HashSet<>();

    public void put(String line, int spell, int pet, int aura) {
        rows.add(new Row(line, spell, pet, aura));
        auras.add(aura);
    }

    void load(Connection c) {
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT s.SpellName, a.spell, a.pet, a.aura "
                + "FROM spell_pet_auras a JOIN spell_template s ON s.Id = a.spell")) {
            while (rs.next()) {
                put(rs.getString(1), rs.getInt(2), rs.getInt(3), rs.getInt(4));
            }
        } catch (SQLException e) {
            log.warn("talents that strengthen a pet do nothing: {}", e.getMessage());
        }
    }

    /** Once per world step for every player. */
    public void tick(SpellEngine e, GameMap map, Player p, long nowMs) {
        ofPet(e, map, p, nowMs);
        beastWithin(e, map, p, nowMs);
        subtlety(e, map, p, nowMs);
        viper(e, map, p, nowMs);
        SetBonuses.step(e, map, p, nowMs);
        int chance = CHEAT_DEATH.stream().filter(p.spells::contains).findFirst().map(e.catalog::info).map(TriggeredSpells::worth)
                .orElse(0);
        p.deathWard = chance > 0 ? left -> cheatDeath(e, map, p, left, chance)
                : p.spells.contains(SPIRIT_OF_REDEMPTION) && e.catalog.info(SPIRIT) != null ? left -> redeemed(p, left) : null;
    }

    /** The pet has the aura, and its owner a copy of the effects that are for both. */
    private void ofPet(SpellEngine e, GameMap map, Player p, long nowMs) {
        // An enslaved demon is no pet, so the talents do nothing for it.
        Pet pet = p.controlledPet();
        Creature body = pet != null && pet.enslaved ? null : PetSpells.bodyOf(p);
        boolean near = body != null && body.alive() && p.alive() && map.creatures.get(body.guid) == body;
        Map<Integer, Integer> due = near ? due(p, body) : Map.of();
        if (body != null) {
            body.auras.stream().map(Unit.Aura::spellId).filter(auras::contains)
                    .filter(id -> !due.containsKey(id) || !due.get(id).equals(pet.talents.get(id))).toList()
                    .forEach(id -> {
                        PartyAreaAuraUpdate.dropCopy(e, map, body, body, id);
                        p.auras.stream().filter(a -> a.spellId() == id).findFirst()
                                .ifPresent(a -> PartyAreaAuraUpdate.dropCopy(e, map, body, p, id));
                    });
        }
        for (Unit.Aura copy : List.copyOf(p.auras)) {
            if (auras.contains(copy.spellId()) && (!near || copy.casterGuid() != body.guid
                    || !due.containsKey(copy.spellId()))) {
                PartyAreaAuraUpdate.dropCopy(e, map, p, p, copy.spellId());
            }
        }
        due.forEach((aura, amount) -> {
            pet.talents.put(aura, amount);
            for (Unit unit : List.of(body, p)) {
                if (e.catalog.info(aura) != null && !unit.hasAura(aura)) {
                    share(e, map, body, unit, aura, amount, nowMs);
                }
            }
        });
    }

    private void share(SpellEngine e, GameMap map, Creature body, Unit unit, int aura, int amount, long nowMs) {
        List<SpellInfo> effects = new ArrayList<>(List.of(e.catalog.info(aura)));
        if (e.catalog.extraEffectsOf(aura) != null) {
            effects.addAll(e.catalog.extraEffectsOf(aura));
        }
        for (int i = 0; i < effects.size(); i++) {
            SpellInfo sp = effects.get(i);
            // An effect that is not for an area stays with the pet: Focused Fire gives it nothing in the end.
            if (unit == body || AuraLanding.APPLY_AREA_AURA_EFFECTS.contains(sp.effect())) {
                e.apply(body, unit, aura == DEMONIC_KNOWLEDGE ? TriggeredSpells.exactly(sp, amount) : sp, nowMs);
            }
        }
        if (unit.hasAura(aura)) {
            PartyAreaAuraUpdate.publishApply(map, body, unit, effects.get(0));
        }
    }

    /** The aura of each talent or set bonus, with what its amount depends on. */
    private Map<Integer, Integer> due(Player p, Creature body) {
        Map<String, Row> best = new TreeMap<>();
        for (Row row : rows) {
            if ((row.pet == 0 || row.pet == body.entry) && (row.spell == SOUL_LINK ? p.controlledPet().soulLinked
                    : p.spells.contains(row.spell) || p.gear.spells.contains(row.spell))) {
                best.merge(row.line, row, (a, b) -> a.spell > b.spell ? a : b);
            }
        }
        Map<Integer, Integer> due = new HashMap<>();
        best.values().forEach(row -> due.put(row.aura, row.aura != DEMONIC_KNOWLEDGE ? body.level
                : KNOWLEDGE_PERCENT.getOrDefault(row.spell, 0) * (body.getInt(UpdateFields.UNIT_FIELD_STAT0 + STAMINA)
                        + body.getInt(UpdateFields.UNIT_FIELD_STAT0 + INTELLECT)) / 100));
        return due;
    }

    /** The hunter rages as long as the beast does. */
    private static void beastWithin(SpellEngine e, GameMap map, Player p, long nowMs) {
        Creature body = PetSpells.bodyOf(p);
        boolean due = p.spells.contains(THE_BEAST_WITHIN) && body != null && body.alive() && body.hasAura(BESTIAL_WRATH);
        if (due != p.hasAura(BEAST_WITHIN)) {
            if (due) {
                give(e, map, p, BEAST_WITHIN, 0, nowMs);
            } else {
                AuraRemoval.drop(e, p, BEAST_WITHIN, Procs.wire(p));
            }
        }
    }

    /** Master of Subtlety: more damage in stealth and for six seconds after it. */
    private static void subtlety(SpellEngine e, GameMap map, Player p, long nowMs) {
        int talent = MASTER_OF_SUBTLETY.stream().filter(p.spells::contains).findFirst().orElse(0);
        if (talent == 0 || e.catalog.info(talent) == null) {
            return;
        }
        boolean hidden = p.auras.stream().anyMatch(a -> Forms.gives(e, a, AuraEngine.SPELL_AURA_MOD_STEALTH));
        Unit.Aura held = p.auras.stream().filter(a -> a.spellId() == SUBTLETY).findFirst().orElse(null);
        if (hidden && (held == null || held.expireAtMs() > 0)) {
            if (held != null) {
                AuraRemoval.drop(e, p, SUBTLETY, Procs.wire(p));
            }
            give(e, map, p, SUBTLETY, TriggeredSpells.worth(e.catalog.info(talent)), nowMs);
        } else if (!hidden && held != null && held.expireAtMs() == 0) {
            p.auras.set(p.auras.indexOf(held), new Unit.Aura(SUBTLETY, SUBTLETY_LASTS_MS, held.stacks(), held.mechanic(),
                    nowMs + SUBTLETY_LASTS_MS, held.amplitudeMs(), held.nextTickAtMs(), held.casterGuid()));
            AuraSlots.sendApply(p, p, SUBTLETY, SUBTLETY_LASTS_MS, SUBTLETY_LASTS_MS, Procs.wire(p));
        }
    }

    /** Aspect of the Viper: 10 percent of the intellect at full mana up to 55 without any, and a part of the level. */
    private static void viper(SpellEngine e, GameMap map, Player p, long nowMs) {
        if (!p.alive() || !p.hasAura(VIPER)) {
            p.procReadyAt.remove(VIPER);
            return;
        }
        if (p.procReadyAt.computeIfAbsent(VIPER, id -> nowMs + VIPER_EVERY_MS) > nowMs) {
            return;
        }
        p.procReadyAt.put(VIPER, nowMs + VIPER_EVERY_MS);
        int most = p.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1);
        int mana = p.getInt(UpdateFields.UNIT_FIELD_POWER1);
        if (mana < most) {
            int percent = 10 + (int) ((1 - (float) mana / most) * 45)
                    + (p.gear.spells.contains(VIPER_SET) ? VIPER_SET_PERCENT : 0);
            give(e, map, p, VIPER_MANA, (p.getInt(UpdateFields.UNIT_FIELD_STAT0 + INTELLECT) * percent
                    + p.level * 35) / 100, nowMs);
        }
    }

    /** What the talent takes off a deadly blow: all but what leaves a tenth of the health. */
    private static int cheatDeath(SpellEngine e, GameMap map, Player p, int left, int chance) {
        long nowMs = e.rules.endings.steppedMs();
        if (!p.alive() || p.procReadyAt.getOrDefault(CHEATING_DEATH, 0L) > nowMs
                || chance < 100 && e.missRoll.getAsDouble() * 100 >= chance) {
            return 0;
        }
        p.procReadyAt.put(CHEATING_DEATH, nowMs + CHEAT_DEATH_PAUSE_MS);
        give(e, map, p, CHEATING_DEATH, 0, nowMs);
        return left - Math.max(0, p.health() - p.maxHealth() / 10);
    }

    /** The blow leaves one health; the end of the step makes a spirit of the priest. */
    private static int redeemed(Player p, int left) {
        if (!p.alive() || p.ghost || p.duel.duelOpponent != null) {
            return 0;
        }
        p.redemption = p.redemption == Player.Redemption.NONE ? Player.Redemption.STRUCK : p.redemption;
        return left - Math.max(0, p.health() - 1);
    }

    /** Cheating Death: eight percent less damage for each percent of resilience. */
    static float cheating(Unit victim) {
        return !victim.hasAura(CHEATING_DEATH) ? 1f
                : 1f - Math.min(CHEATING_DEATH_MOST, PER_RESILIENCE * CritRules.meleeResilience(victim)) / 100f;
    }

    public static void give(SpellEngine e, GameMap map, Player p, int spell, int amount, long nowMs) {
        if (e.catalog.info(spell) != null) {
            e.rules.enchants.land(e, p, map, p, TriggeredSpells.worth(e.catalog.info(spell), amount), nowMs, Procs.wire(p));
        }
    }
}
