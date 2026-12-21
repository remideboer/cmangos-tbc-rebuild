package org.tbc.world.spell;

import org.junit.jupiter.api.Test;
import org.tbc.world.content.ItemTemplate;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** CMaNGOS Player::AddCooldown / WorldObject::IsSpellReady with Spell.dbc Category and item_template overrides. */
class SpellCategoryCooldownTest {
    private static final long NOW = 1_000_000L;
    private static final int SPELL_A = 100;
    private static final int SPELL_B = 200;
    private static final int CATEGORY = 7;

    @Test
    void categoryCooldownBlocksEverySpellOfThatCategory() {
        SpellCategories cats = new SpellCategories();
        cats.put(SPELL_A, CATEGORY, 10_000);
        cats.put(SPELL_B, CATEGORY, 10_000);
        SpellCooldowns cd = new SpellCooldowns();

        cd.add(cats.forSpell(SPELL_A, 0), NOW);

        assertTrue(cd.isSpellReady(SPELL_A, NOW), "no RecoveryTime of its own");
        assertFalse(cd.isSpellReady(SPELL_A, CATEGORY, NOW + 1));
        assertFalse(cd.isSpellReady(SPELL_B, cats.category(SPELL_B), NOW + 9_999), "shared category");
        assertTrue(cd.isSpellReady(SPELL_B, cats.category(SPELL_B), NOW + 10_000));
        assertTrue(cd.isSpellReady(300, 0, NOW + 1), "no category");
    }

    @Test
    void recoveryTimeStillChecksPerSpell() {
        SpellCooldowns cd = new SpellCooldowns();
        cd.addSpell(SPELL_A, 5_000, 0, 0, 0, NOW);
        assertFalse(cd.isSpellReady(SPELL_A, 0, NOW + 1));
        assertTrue(cd.isSpellReady(SPELL_B, 0, NOW + 1));
        cd.addSpell(SPELL_B, 0, CATEGORY, 0, 0, NOW);
        assertTrue(cd.isSpellReady(SPELL_B, CATEGORY, NOW + 1), "zero category time adds nothing");
    }

    @Test
    void itemSlotOverridesSpellCooldowns() {
        SpellCategories cats = new SpellCategories();
        cats.put(SPELL_A, 3, 1_000);
        ItemTemplate potion = new ItemTemplate();
        potion.entry = 118;
        potion.spellId[0] = SPELL_A;
        potion.spellCategory[0] = 4;
        potion.spellCategoryCooldown[0] = 120_000;

        SpellCategories.Cooldown c = cats.forItem(potion, SPELL_A, 500);

        assertEquals(new SpellCategories.Cooldown(SPELL_A, 500, 4, 120_000, 118), c);
        assertEquals(4, cats.categoryForItem(potion, SPELL_A));
        assertEquals(cats.category(SPELL_B), cats.categoryForItem(potion, SPELL_B), "slot not on the item");

        ItemTemplate plain = new ItemTemplate();
        plain.entry = 5;
        plain.spellId[1] = SPELL_A;
        assertEquals(new SpellCategories.Cooldown(SPELL_A, 500, 3, 1_000, 5), cats.forItem(plain, SPELL_A, 500),
                "-1 / 0 columns keep Spell.dbc values");
        assertEquals(0, cats.categoryForItem(plain, SPELL_A), "item slot category replaces the spell's");
        assertEquals(cats.forSpell(SPELL_A, 500), cats.forItem(null, SPELL_A, 500));
        assertEquals(cats.forSpell(SPELL_A, 500), cats.forItem(new ItemTemplate(), SPELL_A, 500));
        assertEquals(3, cats.categoryForItem(null, SPELL_A));
        assertEquals(3, cats.categoryForItem(new ItemTemplate(), SPELL_A));
    }

    @Test
    void categoriesTableDefaultsAndRemoval() {
        SpellCategories cats = new SpellCategories();
        assertEquals(0, cats.category(SPELL_A));
        assertEquals(0, cats.categoryRecoveryMs(SPELL_A));
        cats.put(SPELL_A, CATEGORY, -5);
        assertEquals(CATEGORY, cats.category(SPELL_A));
        assertEquals(0, cats.categoryRecoveryMs(SPELL_A));
        cats.put(SPELL_A, 0, 0);
        assertEquals(0, cats.category(SPELL_A));
    }

    @Test
    void rowsPersistAndRestoreCategoryCooldowns() {
        SpellCooldowns cd = new SpellCooldowns();
        cd.addSpell(SPELL_A, 5_000, CATEGORY, 20_000, 118, NOW);
        cd.addSpell(SPELL_B, 3_000, NOW);

        List<SpellCooldowns.Row> rows = cd.unexpiredRows(NOW + 1);
        assertEquals(List.of(
                new SpellCooldowns.Row(SPELL_A, NOW + 5_000, CATEGORY, NOW + 20_000, 118),
                new SpellCooldowns.Row(SPELL_B, NOW + 3_000, 0, 0, 0)), rows);

        List<SpellCooldowns.RemainingSpell> remain = cd.remainingSpells(NOW + 1);
        assertEquals(new SpellCooldowns.RemainingSpell(SPELL_A, 118, CATEGORY, 4_999, 19_999), remain.get(0));

        SpellCooldowns loaded = new SpellCooldowns();
        for (SpellCooldowns.Row r : rows) {
            loaded.restoreSpell(r.spellId(), r.spellExpireMs(), NOW + 1);
            loaded.restoreCategory(r.category(), r.categoryExpireMs(), r.spellId(), r.itemId(), NOW + 1);
        }
        assertFalse(loaded.isSpellReady(999, CATEGORY, NOW + 10_000), "category survives save/load");
        loaded.restoreCategory(9, NOW, SPELL_A, 0, NOW + 1);
        assertTrue(loaded.isSpellReady(999, 9, NOW + 1), "expired category row skipped");

        SpellCooldowns copy = new SpellCooldowns();
        copy.copyFrom(cd);
        assertFalse(copy.isSpellReady(999, CATEGORY, NOW + 1), "in-memory copy keeps categories");

        SpellCooldowns catOnly = new SpellCooldowns();
        catOnly.addSpell(SPELL_A, 0, CATEGORY, 2_000, 0, NOW);
        assertEquals(List.of(new SpellCooldowns.RemainingSpell(SPELL_A, 0, CATEGORY, 0, 1_999)),
                catOnly.remainingSpells(NOW + 1));
        assertTrue(catOnly.unexpiredRows(NOW + 2_000).isEmpty(), "expired category not saved");
    }
}
