package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.Passives;
import org.tbc.world.spell.SpellEngine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-212 to 217: talents and racial traits that change the sheet of their owner. */
class PassivesTest extends NpcScriptFixture {
    private static final int TALENT = 70_800;
    private static final int TALENT_2 = 70_801;
    private static final int SWORD = 70_850;
    private static final int DAGGER = 70_851;
    private static final int BOW = 70_852;
    private static final int SWORDS = 1 << 7;
    private static final int DAGGERS = 1 << 15;
    private static final int ALL = -1;
    private static final int STAMINA = 2;
    private static final int INTELLECT = 3;
    private static final int BEAR = 5;

    @BeforeEach
    void settle() {
        item(SWORD, 7, 10);
        item(DAGGER, 15, 10);
        item(BOW, 2, 10);
        run(100);
    }

    @Test
    void aRacialTraitShowsOnTheSheetAndGoesWithTheSpell() {
        float dodge = p.getFloat(UpdateFields.PLAYER_DODGE_PERCENTAGE);
        client.clear();
        passive(TALENT, AuraEngine.SPELL_AURA_MOD_DODGE_PERCENT, 1, 0, ALL, 0, 0);
        assertEquals(dodge + 1, p.getFloat(UpdateFields.PLAYER_DODGE_PERCENTAGE), 0.001f);
        assertEquals(Float.floatToIntBits(dodge + 1), client.valuesField(p.guid, UpdateFields.PLAYER_DODGE_PERCENTAGE));
        assertFalse(p.hasAura(TALENT), "no icon");
        p.spells.remove(Integer.valueOf(TALENT));
        run(100);
        assertEquals(dodge, p.getFloat(UpdateFields.PLAYER_DODGE_PERCENTAGE), 0.001f);
    }

    @Test
    void staminaOfATalentGivesHealth() {
        int health = p.maxHealth();
        int stamina = p.getInt(UpdateFields.UNIT_FIELD_STAT0 + STAMINA);
        passive(TALENT, AuraEngine.SPELL_AURA_MOD_TOTAL_STAT_PERCENTAGE, 100, STAMINA, ALL, 0, 0);
        assertEquals(stamina * 2, p.getInt(UpdateFields.UNIT_FIELD_STAT0 + STAMINA));
        assertEquals(health + 10 * stamina, p.maxHealth());
        p.spells.remove(Integer.valueOf(TALENT));
        run(100);
        assertEquals(health, p.maxHealth());
    }

    @Test
    void aSpecializationCountsForItsOwnWeaponOnly() {
        wear(Player.EQUIPMENT_SLOT_MAINHAND, SWORD);
        wear(Player.EQUIPMENT_SLOT_OFFHAND, DAGGER);
        wear(Player.EQUIPMENT_SLOT_RANGED, BOW);
        float main = p.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE);
        float off = p.getFloat(UpdateFields.UNIT_FIELD_MINOFFHANDDAMAGE);
        float bow = p.getFloat(UpdateFields.UNIT_FIELD_MINRANGEDDAMAGE);
        float crit = p.getFloat(UpdateFields.PLAYER_CRIT_PERCENTAGE);
        float hit = p.weaponHitChance(Unit.OFF_ATTACK);
        passive(TALENT, AuraEngine.SPELL_AURA_MOD_DAMAGE_PERCENT_DONE, 10, 1, 2, SWORDS, 0);
        passive(TALENT_2, AuraEngine.SPELL_AURA_MOD_CRIT_PERCENT, 5, 0, 2, DAGGERS, 0);
        passive(TALENT + 2, AuraEngine.SPELL_AURA_MOD_HIT_CHANCE, 3, 0, 2, DAGGERS, 0);
        assertEquals(main * 1.1f, p.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE), 0.01f);
        assertEquals(off, p.getFloat(UpdateFields.UNIT_FIELD_MINOFFHANDDAMAGE), 0.01f);
        assertEquals(bow, p.getFloat(UpdateFields.UNIT_FIELD_MINRANGEDDAMAGE), 0.01f);
        assertEquals(crit, p.getFloat(UpdateFields.PLAYER_CRIT_PERCENTAGE), 0.001f);
        assertEquals(crit + 5, p.getFloat(UpdateFields.PLAYER_OFFHAND_CRIT_PERCENTAGE), 0.001f);
        assertEquals(crit, p.getFloat(UpdateFields.PLAYER_RANGED_CRIT_PERCENTAGE), 0.5f);
        assertEquals(hit + 3, p.weaponHitChance(Unit.OFF_ATTACK), 0.001f);
        assertEquals(hit, p.weaponHitChance(Unit.BASE_ATTACK), 0.001f);

        wear(Player.EQUIPMENT_SLOT_MAINHAND, DAGGER);
        assertEquals(main, p.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE), 0.01f);
        assertEquals(crit + 5, p.getFloat(UpdateFields.PLAYER_CRIT_PERCENTAGE), 0.001f);
        assertEquals(crit + 5, p.getFloat(UpdateFields.PLAYER_OFFHAND_CRIT_PERCENTAGE), 0.001f);
        assertEquals(hit + 3, p.weaponHitChance(Unit.BASE_ATTACK), 0.001f);
    }

    @Test
    void aTalentOfAFormWaitsForThatForm() {
        float crit = p.getFloat(UpdateFields.PLAYER_CRIT_PERCENTAGE);
        passive(TALENT, AuraEngine.SPELL_AURA_MOD_CRIT_PERCENT, 2, 0, ALL, 0, 1 << BEAR - 1);
        assertEquals(crit, p.getFloat(UpdateFields.PLAYER_CRIT_PERCENTAGE), 0.001f);
        int before = p.shapeshiftForm();
        p.setShapeshiftForm(BEAR);
        run(100);
        assertEquals(crit + 2, p.getFloat(UpdateFields.PLAYER_CRIT_PERCENTAGE), 0.001f);
        p.setShapeshiftForm(before);
        run(100);
        assertEquals(crit, p.getFloat(UpdateFields.PLAYER_CRIT_PERCENTAGE), 0.001f);
    }

    @Test
    void spellPowerFollowsTheStatOfTheTalent() {
        int fire = p.spellBaseDamageBonusDone(4);
        world.spells.catalog.putTemplate(TALENT, SpellEngine.EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_SPELL_DAMAGE_OF_STAT_PERCENT, 1, 0, 50, 50, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 126, 0, 0);
        world.spells.rules.passives.put(TALENT, new Passives.Row("Mind Mastery:3", 1, ALL, 0, 0, INTELLECT, 0, 0));
        p.spells.add(TALENT);
        run(100);
        assertEquals(fire + p.getInt(UpdateFields.UNIT_FIELD_STAT0 + INTELLECT) / 2, p.spellBaseDamageBonusDone(4));
    }

    @Test
    void theDeadGetTheirTraitsBackWithTheirLife() {
        float dodge = p.getFloat(UpdateFields.PLAYER_DODGE_PERCENTAGE);
        int health = p.health();
        p.setHealth(0);
        passive(TALENT, AuraEngine.SPELL_AURA_MOD_DODGE_PERCENT, 1, 0, ALL, 0, 0);
        assertTrue(p.passives.isEmpty());
        p.setHealth(health);
        run(100);
        assertEquals(dodge + 1, p.getFloat(UpdateFields.PLAYER_DODGE_PERCENTAGE), 0.001f);
    }

    @Test
    void healthOfTalentsIsStillThereAfterLoggingInAgain() {
        relog();
        int plain = p.maxHealth();
        passive(TALENT, AuraEngine.SPELL_AURA_MOD_INCREASE_HEALTH_PERCENT, 50, 0, ALL, 0, 0);
        int most = p.maxHealth();
        assertEquals(plain * 1.5, most, 1);
        p.setHealth(most - 1);
        relog();
        assertEquals(most, p.maxHealth());
        assertEquals(most - 1, p.health());
    }

    /** TP-SL34-267: a mage with more mana from talents logs in with the mana it logged out with. */
    @Test
    void manaOfTalentsIsStillThereAfterLoggingInAgain() {
        client.session().logout(world, true);
        client.login(world, world.characters.create(ACC.id(), "Arcanist", 1, Player.CLASS_MAGE, 0, 1, 1, 1, 1, 0,
                world.objectMgr).guid);
        p = client.session().player();
        int before = p.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1);
        passive(TALENT, AuraEngine.SPELL_AURA_MOD_INCREASE_ENERGY_PERCENT, 50, 0, ALL, 0, 0);
        run(200);
        int max = p.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1);
        assertTrue(max > before, "the talent gives mana");
        p.setInt(UpdateFields.UNIT_FIELD_POWER1, max);

        relog();

        assertEquals(max, p.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1));
        assertEquals(max, p.getInt(UpdateFields.UNIT_FIELD_POWER1));
    }

    private void relog() {
        client.session().logout(world, true);
        client.login(world, p.guid);
        p = client.session().player();
        run(100);
    }

    /** {@code kind} and {@code subClasses}: the weapon it asks for. */
    private void passive(int id, int aura, int amount, int misc, int kind, int subClasses, int stances) {
        world.spells.catalog.putTemplate(id, SpellEngine.EFFECT_APPLY_AURA, aura, 1, 0, amount, amount, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, misc, 0, 0);
        world.spells.rules.passives.put(id, new Passives.Row("line " + id, 1, kind, subClasses, stances));
        p.spells.add(id);
        run(100);
    }

    private void item(int entry, int subClass, int damage) {
        ItemTemplate t = new ItemTemplate();
        t.entry = entry;
        t.itemClass = Player.ITEM_CLASS_WEAPON;
        t.subClass = subClass;
        t.inventoryType = 13;
        t.delay = 2_000;
        t.dmgMin[0] = damage;
        t.dmgMax[0] = damage;
        world.objectMgr.items.put(entry, t);
    }

    private void wear(int slot, int entry) {
        p.items.values().removeIf(i -> i.bag == 0 && i.slot == slot);
        Item item = new Item(world.nextItemGuid(), entry);
        item.slot = slot;
        item.itemClass = Player.ITEM_CLASS_WEAPON;
        item.subClass = world.objectMgr.items.get(entry).subClass;
        p.items.put(Guid.low(item.guid), item);
        p.gearStale = true;
        run(100);
    }
}
