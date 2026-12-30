package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraRemoval;
import org.tbc.world.spell.MeleeAbility;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellRules;
import org.tbc.world.spell.SpellTraits;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-710 to 720: class abilities whose tooltip says more than their template does. */
class AftermathTest extends NpcScriptFixture {
    private static final int MAGE = 3;
    private static final int WARRIOR = 4;
    private static final int PRIEST = 6;
    private static final int DRUID = 7;
    private static final int ROGUE = 8;
    private static final int WEAPON_DAMAGE = SpellEngine.EFFECT_WEAPON_DAMAGE_NOSCHOOL;
    private static final int MANGLE = 33983;
    private static final int SHRED = 27002;
    private static final int RIP = 27008;
    private static final int HEMORRHAGE = 26864;
    private static final int SHIELD_SLAM = 30356;
    private static final int HEROIC_STRIKE = 29707;
    private static final int DAZED = 1604;
    private static final int DEVASTATE = 30022;
    private static final int SUNDER_ARMOR = 25225;
    private static final int MUTILATE = 34419;
    private static final int DEADLY_POISON = 27187;
    private static final int BLEED = 15;
    private static final int POISON = 4;
    private static final int AURA_BOUNCED = 0x08;
    private static final int NOTHING_TO_DISPEL = 0x51;
    private static final int NOT_ON_MOUNTED = 0x9A;
    private static final int WHILE_MOUNTED = 0x01000000;

    private Creature foe;

    @BeforeEach
    void enemy() {
        foe = npc(MONSTER, 3);
        foe.setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME, 600_000);
        foe.setInt(UpdateFields.UNIT_FIELD_RESISTANCES, 0);
        p.setFloat(UpdateFields.UNIT_FIELD_MINDAMAGE, 0f);
        p.setFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE, 0f);
    }

    /** TP-SL34-710 */
    @Test
    void mangleAndHemorrhageShouldGiveAComboPoint() {
        strike(MANGLE, DRUID, 0x40000000000L, 100);
        strike(HEMORRHAGE, ROGUE, 0x2000000L, 100);
        cast(MANGLE, foe);
        assertEquals(1, p.combo.comboPoints());
        cast(HEMORRHAGE, foe);
        assertEquals(2, p.combo.comboPoints());
    }

    /** TP-SL34-711 */
    @Test
    void aMangledEnemyShouldTakeMoreFromShredAndFromBleeds() {
        world.spells.catalog.putTemplate(MANGLE, WEAPON_DAMAGE, 0, 1, 0, 100, 100, 5f, 0, 0, 0, 12_000,
                SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_DUMMY, 30, 30, 0, 0, 0, 0, 0, 0);
        melee(MANGLE, DRUID, 0x40000000000L);
        strike(SHRED, DRUID, 0x8000L, 200);
        lasting(RIP, SpellEngine.SPELL_AURA_PERIODIC_DAMAGE, 50, 12_000);
        family(RIP, DRUID, 0x800000L);
        world.spells.rules.immunity.putSpell(RIP, false, BLEED);
        int plain = harm(SHRED);
        cast(RIP, foe);
        assertEquals(50, nextTick());
        cast(MANGLE, foe);
        assertEquals(65, nextTick(), "a bleed that was there before counts too");
        assertEquals(plain * 130 / 100, harm(SHRED));
    }

    /** TP-SL34-712 */
    @Test
    void shieldSlamShouldAddTheBlockValueOfTheShield() {
        spell(SHIELD_SLAM, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 400);
        melee(SHIELD_SLAM, WARRIOR, 0x100000000L);
        int bare = harm(SHIELD_SLAM);
        p.setInt(UpdateFields.PLAYER_SHIELD_BLOCK, 250);
        assertEquals(bare + 250, harm(SHIELD_SLAM));
    }

    /** TP-SL34-713 */
    @Test
    void heroicStrikeShouldHitADazedEnemyHarder() {
        strike(HEROIC_STRIKE, WARRIOR, 0x40L, 176);
        lasting(DAZED, AuraEngine.SPELL_AURA_MOD_DECREASE_SPEED, -50, 8_000);
        world.spells.rules.shots.putDaze(DAZED);
        int plain = ability(HEROIC_STRIKE);
        world.spells.apply(p, foe, world.spells.catalog.info(DAZED), world.nowMs());
        assertEquals(plain + 175, ability(HEROIC_STRIKE));
    }

    /** TP-SL34-714 */
    @Test
    void devastateShouldSunderAndCountEverySunder() {
        world.spells.catalog.putTemplate(DEVASTATE, 0, 0, 1, 0, 0, 0, 5f, 0, 0, 0, 0,
                SpellEngine.EFFECT_WEAPON_PERCENT_DAMAGE, 0, 50, 50,
                SpellEngine.EFFECT_NORMALIZED_WEAPON_DMG, 0, 35, 35, 0, 0);
        melee(DEVASTATE, WARRIOR, 0x4000L);
        lasting(SUNDER_ARMOR, AuraEngine.SPELL_AURA_MOD_RESISTANCE, -520, 30_000);
        family(SUNDER_ARMOR, WARRIOR, 0x4000L);
        world.spells.rules.enchants.putStackLimit(SUNDER_ARMOR, 5);
        p.spells.add(SUNDER_ARMOR);
        int first = harm(DEVASTATE);
        assertEquals(1, sunders());
        assertEquals(first + 35, harm(DEVASTATE));
        assertEquals(2, sunders());
        for (int i = 0; i < 4; i++) {
            cast(DEVASTATE, foe);
        }
        assertEquals(5, sunders());
        assertEquals(first + 4 * 35, harm(DEVASTATE));
    }

    /** TP-SL34-715 */
    @Test
    void mutilateShouldHurtAPoisonedEnemyHalfAsMuchMore() {
        strike(MUTILATE, ROGUE, 0x200000000L, 100);
        lasting(DEADLY_POISON, SpellEngine.SPELL_AURA_PERIODIC_DAMAGE, 1, 12_000);
        world.spells.rules.immunity.putDispel(DEADLY_POISON, POISON);
        int plain = ability(MUTILATE);
        world.spells.apply(p, foe, world.spells.catalog.info(DEADLY_POISON), world.nowMs());
        assertEquals(plain * 3 / 2, ability(MUTILATE));
    }

    /** TP-SL34-716 */
    @Test
    void arcaneBlastShouldCostMoreEachTimeAndStopAtThree() {
        spell(30451, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 100);
        family(30451, MAGE, 0x20000000L);
        world.spells.catalog.putTemplate(36032, SpellEngine.EFFECT_APPLY_AURA, 108, 64, 0, 75, 75, 0f, 0, 0, 0, 60_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 14, 0, 0);
        world.spells.rules.enchants.putStackLimit(36032, 3);
        for (int percent : new int[] {175, 250, 325, 325, 325}) {
            cast(30451, foe);
            assertEquals(percent, p.spellMods().apply(30451, 14, 100));
        }
    }

    /** TP-SL34-717 */
    @Test
    void berserkingShouldHasteMoreWhenHurtAndEnrageShouldTakeArmor() {
        spell(26297, SpellEngine.EFFECT_DUMMY, 0, 5);
        lasting(26635, AuraEngine.SPELL_AURA_MOD_MELEE_HASTE, 10, 10_000);
        assertEquals(10, hasteAt(100));
        assertEquals(20, hasteAt(70));
        assertEquals(30, hasteAt(40));
        assertEquals(30, hasteAt(5));

        world.spells.catalog.putTemplate(5229, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_DUMMY, 1, 0, 20, 20, 0f,
                0, 0, 0, 10_000, SpellEngine.EFFECT_DUMMY, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.catalog.putTemplate(25503, 0, 0, 1, 0, 0, 0, 0f, 0, 0, 0, 10_000, SpellEngine.EFFECT_APPLY_AURA, 101,
                -26, -26, 0, 0, 0, 0, 0, 0, 0, 1, 0);
        p.setInt(UpdateFields.UNIT_FIELD_RESISTANCES, 1_000);
        cast(5229, p);
        assertTrue(p.hasAura(25503));
        assertEquals(730, p.getInt(UpdateFields.UNIT_FIELD_RESISTANCES));
    }

    /** TP-SL34-718 */
    @Test
    void exposeWeaknessShouldFollowAgilityAndCrusaderShouldFadeAfterSixty() {
        lasting(34501, AuraEngine.SPELL_AURA_RANGED_ATTACK_POWER_ATTACKER_BONUS, 25, 7_000);
        p.setInt(UpdateFields.UNIT_FIELD_STAT1, 600);
        world.spells.apply(p, foe, world.spells.catalog.info(34501), world.nowMs());
        assertEquals(150, worth(foe, 34501));

        lasting(20007, AuraEngine.SPELL_AURA_MOD_STAT, 100, 15_000);
        assertEquals(100, crusaderAt(60));
        assertEquals(60, crusaderAt(70));
    }

    /** TP-SL34-719 */
    @Test
    void priestAndHunterSpellsShouldBeRefusedWhenTheyCannotWork() {
        spell(32676, SpellEngine.EFFECT_DUMMY, 0, 1);
        lasting(1243, AuraEngine.SPELL_AURA_MOD_STAT, 3, 60_000);
        family(1243, PRIEST, 0x8L);
        cast(32676, p);
        assertEquals(NOTHING_TO_DISPEL, refused());
        world.spells.apply(p, p, world.spells.catalog.info(1243), world.nowMs());
        cast(32676, p);
        assertFalse(client.saw(Opcodes.SMSG_CAST_RESULT));
        assertFalse(p.hasAura(1243), "Consume Magic takes a buff of the priest");

        lasting(10060, SpellEngine.SPELL_AURA_DUMMY, 20, 15_000);
        lasting(12042, SpellEngine.SPELL_AURA_DUMMY, 30, 15_000);
        world.spells.apply(p, p, world.spells.catalog.info(12042), world.nowMs());
        cast(10060, p);
        assertEquals(AURA_BOUNCED, refused());

        lasting(34477, SpellEngine.SPELL_AURA_DUMMY, 1, 30_000);
        lasting(35079, SpellEngine.SPELL_AURA_DUMMY, 1, 30_000);
        p.mounted = true;
        world.spells.rules.traits.put(34477, new SpellTraits.Trait(SpellTraits.MAGIC, WHILE_MOUNTED, 0, 0));
        cast(34477, p);
        assertEquals(NOT_ON_MOUNTED, refused());
        p.mounted = false;
        world.spells.apply(p, p, world.spells.catalog.info(35079), world.nowMs());
        cast(34477, p);
        assertEquals(AURA_BOUNCED, refused());
    }

    /** TP-SL34-720 */
    @Test
    void painSuppressionShouldTakeThreatFromWhoeverItProtects() {
        lasting(33206, AuraEngine.SPELL_AURA_MOD_DAMAGE_PERCENT_TAKEN, -40, 8_000);
        foe.threatManager.add(p, 1_000f);
        cast(33206, p);
        assertEquals(950f, foe.threatManager.threatOf(p), 0.5f);
    }

    private int hasteAt(int health) {
        AuraRemoval.unapply(world.spells, p, 26635);
        p.auras.clear();
        p.setHealth(p.maxHealth() * health / 100);
        cast(26297, p);
        return worth(p, 26635);
    }

    private int crusaderAt(int level) {
        p.level = level;
        world.spells.apply(p, p, world.spells.catalog.info(20007), world.nowMs());
        return worth(p, 20007);
    }

    private static int worth(Unit unit, int spell) {
        return unit.shields.worthOf(unit.auras.stream().filter(a -> a.spellId() == spell).findFirst().orElseThrow()).values()[0];
    }

    private int sunders() {
        return foe.auras.stream().filter(a -> a.spellId() == SUNDER_ARMOR).mapToInt(Unit.Aura::stacks).sum();
    }

    private void strike(int id, int family, long flags, int amount) {
        spell(id, WEAPON_DAMAGE, 0, amount);
        melee(id, family, flags);
    }

    private void melee(int id, int family, long flags) {
        world.spells.rules.putAbility(id, SpellRules.Ability.plain());
        family(id, family, flags);
    }

    private void lasting(int id, int aura, int amount, int lastsMs) {
        world.spells.catalog.putTemplate(id, SpellEngine.EFFECT_APPLY_AURA, aura, 1, 0, amount, amount, 40f, 0, 0, 0, lastsMs,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, aura == SpellEngine.SPELL_AURA_PERIODIC_DAMAGE ? 3_000 : 0, 0, 0);
    }

    private void family(int id, int family, long flags) {
        world.spells.rules.put(id, new SpellRules.Row(family, flags, 0, 1f, 0f, 0, 0));
    }

    private int harm(int spell) {
        foe.setHealth(HEALTH);
        cast(spell, foe);
        return HEALTH - foe.health();
    }

    /** One hit of an ability that the client does not cast by itself. */
    private int ability(int spell) {
        return MeleeAbility.strike(world.spells, p, foe, world.spells.catalog.info(spell), world.nowMs()).damage();
    }

    private int nextTick() {
        foe.setHealth(HEALTH);
        run(3_000);
        return HEALTH - foe.health();
    }

    private void cast(int spell, Unit target) {
        p.spells.add(spell);
        world.advanceMs(1_600);
        client.clear();
        client.castSpell(world, spell, 1, target.guid);
    }

    private int refused() {
        WowBuffer b = new WowBuffer(client.payload(Opcodes.SMSG_CAST_RESULT));
        b.getU32();
        return b.getU8();
    }
}
