package org.tbc.world.spell;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-1213, D-98: food that leaves Well Fed does so once in a meal, ten seconds after the first bite. */
class WellFedTest {
    private static final int MEAL = 99_401;
    private static final int PLAIN = 99_402;
    private static final int SLOW = 99_403;
    private static final int BROKEN = 99_404;
    /** Both of the group Well Fed in spell-groups.txt. */
    private static final int WELL_FED = 33256;
    private static final int BETTER_FED = 33254;
    /** The clock never stands at 0. */
    private static final long START = 1_000;
    private static final int STRENGTH = 0;
    private static final int STAMINA = 2;

    private final World world = World.inMemory();
    private final SpellEngine spells = world.spells;
    private final List<Integer> sent = new ArrayList<>();
    private Player eater;

    @BeforeEach
    void table() {
        eater = new Player();
        eater.guid = 1;
        eater.level = 60;
        eater.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 1_000);
        eater.setHealth(1_000);
        food(MEAL, AuraEngine.SPELL_AURA_PERIODIC_TRIGGER_SPELL, 10_000, WELL_FED);
        food(PLAIN, AuraEngine.SPELL_AURA_MOD_STAT, 10_000, WELL_FED);
        food(SLOW, AuraEngine.SPELL_AURA_PERIODIC_TRIGGER_SPELL, 0, WELL_FED);
        food(BROKEN, AuraEngine.SPELL_AURA_PERIODIC_TRIGGER_SPELL, 10_000, 99_499);
        buff(WELL_FED, 20);
        buff(BETTER_FED, 30);
    }

    @Test
    void itLandsAfterTenSecondsAndOnceInAMeal() {
        Unit.Aura meal = eat(MEAL, 0);
        feed(meal, 9_999);
        assertFalse(eater.hasAura(WELL_FED));
        feed(meal, 10_000);
        assertTrue(eater.hasAura(WELL_FED));
        assertFalse(sent.isEmpty(), "the client gets the icon and the stats");
        assertEquals(20, eater.getInt(UpdateFields.UNIT_FIELD_POSSTAT0 + STRENGTH));
        assertEquals(20, eater.getInt(UpdateFields.UNIT_FIELD_POSSTAT0 + STAMINA), "the second effect counts too");
        long until = until();
        feed(meal, 15_000);
        assertEquals(until, until());
        feed(eat(MEAL, 30_000), 40_000);
        assertEquals(until + 30_000, until(), "the next meal starts it over");
    }

    @Test
    void onlyFoodWithTheEffectLeavesIt() {
        assertNotNull(EatDrink.wellFed(spells, MEAL));
        for (int food : new int[] {PLAIN, SLOW, BROKEN, SpellEngine.SPELL_FOOD}) {
            assertNull(EatDrink.wellFed(spells, food));
            feed(eat(food, 0), 20_000);
        }
        assertFalse(eater.hasAura(WELL_FED));
    }

    @Test
    void theDeadAreNotFed() {
        Unit.Aura meal = eat(MEAL, 0);
        eater.setHealth(0);
        feed(meal, 10_000);
        assertFalse(eater.hasAura(WELL_FED));
    }

    @Test
    void whoHasNoClientIsFedToo() {
        EatDrink.feed(spells, eater, eat(MEAL, 0), START + 10_000, null);
        assertTrue(eater.hasAura(WELL_FED));
    }

    @Test
    void aBuffOfOneStatIsEnough() {
        spells.catalog.putTemplate(BETTER_FED, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_STAT, 1, 0, 9, 9, 0f,
                0, 0, 0, 1_800_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, STRENGTH, 0, 0);
        food(MEAL, AuraEngine.SPELL_AURA_PERIODIC_TRIGGER_SPELL, 10_000, BETTER_FED);
        feed(eat(MEAL, 0), 10_000);
        assertTrue(eater.hasAura(BETTER_FED));
        assertFalse(sent.isEmpty());
    }

    @Test
    void aBetterMealIsNotReplaced() {
        spells.apply(eater, eater, spells.catalog.info(BETTER_FED), 1_000);
        feed(eat(MEAL, 0), 10_000);
        assertTrue(eater.hasAura(BETTER_FED));
        assertFalse(eater.hasAura(WELL_FED));
        assertEquals(0, eater.getInt(UpdateFields.UNIT_FIELD_POSSTAT0 + STAMINA), "nor a part of it");
        assertTrue(sent.isEmpty());
    }

    private void feed(Unit.Aura meal, long now) {
        EatDrink.feed(spells, eater, meal, START + now, (op, bytes) -> sent.add(op));
    }

    private Unit.Aura eat(int food, long now) {
        spells.apply(eater, eater, spells.catalog.info(food), START + now);
        return eater.auras.stream().filter(a -> a.spellId() == food).findFirst().orElseThrow();
    }

    private long until() {
        return eater.auras.stream().filter(a -> a.spellId() == WELL_FED).findFirst().orElseThrow().expireAtMs();
    }

    private void food(int id, int secondAura, int amplitude, int leaves) {
        spells.catalog.putTemplate(id, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_REGEN, 1, 0, 100, 100, 0f,
                0, 0, 0, 30_000, SpellEngine.EFFECT_APPLY_AURA, secondAura, 0, 0, 0, 0, 0, 0, 0, leaves, 0, 0, 0,
                5_000, amplitude, 0);
    }

    private void buff(int id, int amount) {
        spells.catalog.putTemplate(id, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_STAT, 1, 0, amount, amount, 0f,
                0, 0, 0, 1_800_000, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_STAT, amount, amount,
                0, 0, 0, 0, 0, 0, STRENGTH, STAMINA, 0);
    }
}
