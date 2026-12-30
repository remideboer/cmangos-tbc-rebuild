package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.world.combat.AbilityTable;
import org.tbc.world.companion.CompanionBehavior;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraRemoval;
import org.tbc.world.spell.Passives;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellModifiers;
import org.tbc.world.spell.SpellTraits;
import org.tbc.world.world.CreatureCasts;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-870 to 877: the passive talents and racial traits of a companion count, and the stats of its buffs. */
class CompanionTalentsTest extends NpcScriptFixture {
    private static final int TALENT = 70_060;
    private static final int BUFF = 70_061;
    private static final int SWORD = 70_062;
    private static final int STRENGTH = 0;
    private static final int AGILITY = 1;
    private static final int STAMINA = 2;
    private static final int INTELLECT = 3;
    private static final int ALL_STATS = -1;
    private static final int PHYSICAL = 1;
    private static final int SHADOW = 32;
    private static final int SCHOOLS = 127;
    private static final int MAGIC = 1;
    private static final int CAST_TIME = 10;

    private Creature foe;
    private Creature body;
    private Player snap;

    @BeforeEach
    void bolt() {
        world.spells.catalog.putTemplate(BOLT, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, SHADOW, 0, 200, 200, 100f, 3_000, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.rules.traits.put(BOLT, new SpellTraits.Trait(MAGIC, 0, 0, 0));
        foe = npc(MONSTER, 3);
        foe.setInt(UpdateFields.UNIT_FIELD_RESISTANCES, 0);
        foe.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100_000);
        foe.setHealth(100_000);
        foe.setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME, 60_000);
        summon("Helper");
    }

    /** TP-SL34-870: the health in the party frame, from the first moment. */
    @Test
    void healthOfTalentsIsThereFromTheStart() {
        int health = body.maxHealth();
        assertEquals(health, body.health());
        talent(AuraEngine.SPELL_AURA_MOD_TOTAL_STAT_PERCENTAGE, STAMINA, 100);
        assertEquals(health + 10 * stamina() / 2, body.maxHealth());
        forget();
        assertEquals(health, body.maxHealth());
        assertEquals(health, body.health());

        effect(TALENT, AuraEngine.SPELL_AURA_MOD_TOTAL_STAT_PERCENTAGE, STAMINA, 100);
        world.companions.dismiss(world, p);
        summon("Twin", TALENT);
        assertEquals(health + 10 * stamina() / 2, body.maxHealth());
        assertEquals(body.maxHealth(), body.health());
    }

    /** TP-SL34-871: once, not once for the character and once for the body. */
    @Test
    void damageOfTalentsCountsOnce() {
        sword();
        int swing = swing();
        int bolt = cast();
        talent(AuraEngine.SPELL_AURA_MOD_DAMAGE_PERCENT_DONE, SHADOW, 10);
        assertEquals(swing, swing());
        assertEquals(bolt * 1.1, cast(), 1);
        forget();
        assertEquals(bolt, cast());

        float least = body.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE);
        effect(TALENT, AuraEngine.SPELL_AURA_MOD_DAMAGE_PERCENT_DONE, PHYSICAL, 100);
        world.spells.rules.passives.put(TALENT, new Passives.Row("Talent", 1, Player.ITEM_CLASS_WEAPON, 0, 0));
        snap.spells.add(TALENT);
        CompanionBehavior.tick(world, p, 50);
        assertEquals(least * 2, body.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE), 0.01f);
        assertEquals(swing * 2, swing(), 1);
        assertEquals(bolt, cast(), "only its weapon");
    }

    /** TP-SL34-872: Cruelty, Precision, and Heart of the Wild or Defiance on the side of the victim. */
    @Test
    void critHitAndProtectionOfTalentsCount() {
        double crit = AbilityTable.critChance(body, foe, false);
        float hit = body.weaponHitChance(Unit.BASE_ATTACK);
        talent(AuraEngine.SPELL_AURA_MOD_CRIT_PERCENT, 0, 5);
        assertEquals(crit + 0.05, AbilityTable.critChance(body, foe, false), 0.0001);
        forget();
        talent(AuraEngine.SPELL_AURA_MOD_HIT_CHANCE, 0, 3);
        assertEquals(hit + 3, body.weaponHitChance(Unit.BASE_ATTACK), 0.0001);
        forget();
        talent(AuraEngine.SPELL_AURA_MOD_DAMAGE_PERCENT_TAKEN, SCHOOLS, -10);
        assertEquals(0.9f, body.damageTaken.damageTakenPctMultiplier(PHYSICAL), 0.0001);
        forget();
        assertEquals(1f, body.damageTaken.damageTakenPctMultiplier(PHYSICAL), 0.0001);
    }

    /** TP-SL34-873: Improved Shadow Bolt and its like. The talent is on the character that casts. */
    @Test
    void aShorterCastOfATalentCounts() {
        assertEquals(3_000, castMs());
        talent(SpellModifiers.SPELLMOD_FLAT, CAST_TIME, -500);
        assertEquals(2_500, castMs());
        forget();
        assertEquals(3_000, castMs());
    }

    /** TP-SL34-874: Strength of Earth Totem and Blessing of Might make its blows harder, and those of a hunter its shots. */
    @Test
    void strengthOfABuffGivesAttackPower() {
        float power = body.totalAttackPowerValue();
        float least = body.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE);
        buff(AuraEngine.SPELL_AURA_MOD_STAT, STRENGTH, 70);
        assertEquals(power + 140, body.totalAttackPowerValue(), 0.01);
        assertEquals(least + 10 * snap.weaponPower.weaponSeconds(Unit.BASE_ATTACK, false),
                body.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE), 0.01);
        unbuff();
        assertEquals(power, body.totalAttackPowerValue(), 0.01);
        assertEquals(least, body.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE), 0.01);
    }

    /** TP-SL34-875: Blessing of Kings: a tenth of its own stats, with the health and the attack power of them. */
    @Test
    void aBlessingInPercentCountsForItsOwnStats() {
        int health = body.maxHealth();
        int armor = body.getInt(UpdateFields.UNIT_FIELD_RESISTANCES);
        int mana = body.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1);
        float power = body.totalAttackPowerValue();
        int strength = snap.getInt(UpdateFields.UNIT_FIELD_STAT0);
        int agility = snap.getInt(UpdateFields.UNIT_FIELD_STAT0 + AGILITY);
        buff(AuraEngine.SPELL_AURA_MOD_TOTAL_STAT_PERCENTAGE, ALL_STATS, 100);
        assertEquals(health + 10 * stamina(), body.maxHealth());
        assertEquals(mana + 15 * snap.getInt(UpdateFields.UNIT_FIELD_STAT0 + INTELLECT),
                body.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1));
        assertEquals(power + 2 * strength, body.totalAttackPowerValue(), 1);
        assertEquals(armor + 2 * agility, body.getInt(UpdateFields.UNIT_FIELD_RESISTANCES));
        unbuff();
        assertEquals(health, body.maxHealth());
        assertEquals(mana, body.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1));
        assertEquals(power, body.totalAttackPowerValue(), 0.01);
        assertEquals(armor, body.getInt(UpdateFields.UNIT_FIELD_RESISTANCES));
    }

    /** TP-SL34-876: it rests until the health and the mana that the buffs give are full too. */
    @Test
    void itRecoversTheHealthAndManaOfItsBuffs() {
        buff(AuraEngine.SPELL_AURA_MOD_STAT, STAMINA, 50);
        int most = body.maxHealth();
        assertTrue(most > snap.maxHealth());
        snap.gear.hp5 = 1_000;
        snap.gear.mp5 = 1_000;
        body.setHealth(1);
        rest();
        assertEquals(most, body.health());
        unbuff();
        buff(AuraEngine.SPELL_AURA_MOD_STAT, INTELLECT, 50);
        int mana = body.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1);
        assertTrue(mana > snap.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1));
        body.setInt(UpdateFields.UNIT_FIELD_POWER1, 0);
        rest();
        assertEquals(mana, body.getInt(UpdateFields.UNIT_FIELD_POWER1));
        assertEquals(mana, body.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1));
    }

    private int castMs() {
        return world.spells.rules.traits.castMs(body, world.spells.catalog.info(BOLT));
    }

    /** TP-SL34-877: Unleashed Rage and Mental Quickness: what a talent makes of attack power counts for a Battle Shout too. */
    @Test
    void talentsInPercentCountForTheBuffs() {
        sword();
        float power = body.totalAttackPowerValue();
        talent(AuraEngine.SPELL_AURA_MOD_ATTACK_POWER_PCT, 0, 10);
        assertEquals(power * 1.1, body.totalAttackPowerValue(), 1);
        float least = body.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE);
        buff(AuraEngine.SPELL_AURA_MOD_ATTACK_POWER, 0, 140);
        assertEquals((power + 140) * 1.1, body.totalAttackPowerValue(), 1);
        assertEquals(least + 11 * snap.weaponPower.weaponSeconds(Unit.BASE_ATTACK, false),
                body.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE), 0.2);
        forget();
        assertEquals(power + 140, body.totalAttackPowerValue(), 1);
        talent(AuraEngine.SPELL_AURA_MOD_SPELL_DAMAGE_OF_ATTACK_POWER, 126, 50);
        assertEquals((power + 140) / 2, body.spellBaseDamageBonusDone(SHADOW), 1);
        unbuff();
        assertEquals(power / 2, body.spellBaseDamageBonusDone(SHADOW), 1);
    }

    private void rest() {
        for (int i = 0; i < 10; i++) {
            CompanionBehavior.tick(world, p, 2_000);
        }
    }

    private int stamina() {
        return snap.getInt(UpdateFields.UNIT_FIELD_STAT0 + STAMINA);
    }

    /** The damage in SMSG_ATTACKERSTATEUPDATE. */
    private int swing() {
        body.relocate(foe.x - 2, foe.y, foe.z, 0f);
        body.meleeCooldownMs = 0;
        int before = foe.health();
        client.clear();
        world.companionAssistMelee(p, body, foe);

        return before - foe.health();
    }

    private int cast() {
        int before = foe.health();
        CreatureCasts.answer(world, map, body, foe, BOLT);
        return before - foe.health();
    }

    private void talent(int aura, int misc, int amount) {
        effect(TALENT, aura, misc, amount);
        world.spells.rules.passives.put(TALENT, new Passives.Row("Talent", 1, -1, 0, 0));
        snap.spells.add(TALENT);
        CompanionBehavior.tick(world, p, 50);
    }

    private void forget() {
        snap.spells.remove(Integer.valueOf(TALENT));
        CompanionBehavior.tick(world, p, 50);
    }

    private void buff(int aura, int misc, int amount) {
        effect(BUFF, aura, misc, amount);
        world.spells.apply(body, body, world.spells.catalog.info(BUFF), world.nowMs());
        CompanionBehavior.tick(world, p, 50);
        CompanionBehavior.tick(world, p, 50);
    }

    private void unbuff() {
        AuraRemoval.unapply(world.spells, body, BUFF);
        body.auras.removeIf(a -> a.spellId() == BUFF);
        CompanionBehavior.tick(world, p, 50);
    }

    private void effect(int id, int aura, int misc, int amount) {
        world.spells.catalog.putTemplate(id, SpellEngine.EFFECT_APPLY_AURA, aura, 1, 0, amount, amount, 100f, 0, 0, 0, 600_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, misc, 0, 0);
    }

    private void sword() {
        ItemTemplate t = new ItemTemplate();
        t.entry = SWORD;
        t.itemClass = Player.ITEM_CLASS_WEAPON;
        t.subClass = 7;
        t.inventoryType = 13;
        t.delay = 2_000;
        t.dmgMin[0] = 100;
        t.dmgMax[0] = 100;
        world.objectMgr.items.put(SWORD, t);
        Item item = new Item(world.nextItemGuid(), SWORD);
        item.slot = Player.EQUIPMENT_SLOT_MAINHAND;
        snap.items.values().removeIf(i -> i.bag == 0 && i.slot == item.slot);
        snap.items.put(Guid.low(item.guid), item);
        snap.gearStale = true;
        CompanionBehavior.tick(world, p, 50);
    }

    private void summon(String name, int... talents) {
        snap = world.characters.create(client.session().account().id(), name, 1, Player.CLASS_PALADIN, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        for (int talent : talents) {
            snap.spells.add(talent);
        }
        world.characters.save(snap);
        world.companions.summon(world, p, name);
        body = p.companion.worldBody();
        snap = p.companion.snapshot();
        body.relocate(foe.x - 2, foe.y, foe.z, 0f);
    }
}
