package org.tbc.world.spell;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL34-029..034: weapon abilities roll to hit, crit and lose damage to armor, and poisons go off. Every assertion
 * reads the packets the 8606 client is sent. Rolls are queued; without a queued roll it is 1.0 (hit, no crit, maximum
 * weapon damage).
 */
class MeleeAbilityTest {
    private static final int SINISTER_STRIKE = 26862;
    private static final int ARCANE_SHOT = 27019;
    private static final int AIMED_SHOT = 27065;
    private static final int EXECUTE = 5308;
    private static final int EXECUTE_DAMAGE = 20647;
    private static final int SHIV = 5938;
    private static final int SHIV_HIT = 5940;
    private static final int INSTANT_POISON = 8679;
    private static final int INSTANT_POISON_HIT = 8680;
    private static final int INSTANT_ENCHANT = 323;
    private static final int DEADLY_POISON_HIT = 2818;
    private static final int DEADLY_ENCHANT = 7;
    private static final int DISCOUNT_ON_MISS = 0x08000200;
    private static final int MISS = 1;
    private static final int DODGE = 3;
    private static final int PARRY = 4;
    private static final int CRIT = 2;
    private static final double LAND = 0.99;
    private static final double NO_CRIT = 0.99;

    private final Deque<Double> rolls = new ArrayDeque<>();
    private final SpellEngine engine = new SpellEngine(() -> rolls.isEmpty() ? 1.0 : rolls.poll());
    private final List<Sent> sent = new ArrayList<>();
    private Player rogue;
    private Creature target;
    private GameMap map;

    private record Sent(int opcode, byte[] payload) {
    }

    private record Damage(int spellId, int amount, int hitInfo) {
    }

    @BeforeEach
    void setUp() {
        rogue = new Player();
        rogue.setHealth(100);
        rogue.guid = 1;
        rogue.level = 70;
        rogue.clazz = 4;
        rogue.powerType = Player.POWER_ENERGY;
        rogue.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1 + Player.POWER_ENERGY, 100);
        rogue.setInt(UpdateFields.UNIT_FIELD_POWER1 + Player.POWER_ENERGY, 100);
        rogue.setFloat(UpdateFields.UNIT_FIELD_MINDAMAGE, 100f);
        rogue.setFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE, 100f);
        rogue.setFloat(UpdateFields.UNIT_FIELD_MINOFFHANDDAMAGE, 50f);
        rogue.setFloat(UpdateFields.UNIT_FIELD_MAXOFFHANDDAMAGE, 50f);
        rogue.setFloat(UpdateFields.PLAYER_CRIT_PERCENTAGE, 20f);
        rogue.relocate(0, 0, 0, 0);
        target = new Creature();
        target.guid = 2;
        target.applyTemplate(4952, "Theramore Combat Dummy", 70, 7, 10_000, 70);
        target.relocate(2, 0, 0, (float) Math.PI);
        map = new GameMap(0, 0);
        map.add(rogue);
        map.add(target);
        // Energy cost 45, weapon damage + 98.
        put(SINISTER_STRIKE, SpellEngine.EFFECT_WEAPON_DAMAGE, 98, 45, Player.POWER_ENERGY);
        engine.rules.putAbility(SINISTER_STRIKE, new SpellRules.Ability(true, 0, DISCOUNT_ON_MISS, 0, 0, 2, 0, true));
        rogue.spells.add(SINISTER_STRIKE);
    }

    /** TP-SL34-029 */
    @Test
    void aLandedAbilityAddsWeaponDamageAndLosesArmor() {
        target.setInt(UpdateFields.UNIT_FIELD_RESISTANCES, 7_700);
        cast(SINISTER_STRIKE);
        // 198 before armor; 7700 armor against level 70 takes 42.17%.
        assertEquals(new Damage(SINISTER_STRIKE, 114, 0), damage(SINISTER_STRIKE));
        assertEquals(10_000 - 114, target.health());
        assertEquals(55, energy());
    }

    /** TP-SL34-030 */
    @Test
    void aMissSaysSoAndGivesBackFourFifthsOfTheEnergy() {
        rolls.add(0.01);
        cast(SINISTER_STRIKE);
        assertEquals(MISS, missLogged(SINISTER_STRIKE));
        assertEquals(MISS, goMiss());
        assertFalse(saw(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG));
        assertEquals(10_000, target.health());
        assertEquals(100 - 45 + 36, energy());
    }

    @Test
    void theTargetCanDodgeAndParryButOnlyParriesFromTheFront() {
        rolls.add(0.06);
        cast(SINISTER_STRIKE);
        assertEquals(DODGE, missLogged(SINISTER_STRIKE));
        rolls.add(0.11);
        cast(SINISTER_STRIKE);
        assertEquals(PARRY, missLogged(SINISTER_STRIKE));
        target.relocate(2, 0, 0, 0);
        sent.clear();
        rolls.add(0.11);
        cast(SINISTER_STRIKE);
        assertTrue(saw(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG));
    }

    /** TP-SL34-184: a shot misses with the skill of the bow, and nobody dodges or parries it. */
    @Test
    void aShotMissesButIsNeverDodgedOrParried() {
        aimedShot();
        rolls.add(0.04);
        cast(AIMED_SHOT);
        assertEquals(MISS, missLogged(AIMED_SHOT));
        assertEquals(MISS, goMiss());
        assertEquals(10_000, target.health());
        sent.clear();
        rolls.add(0.06);
        cast(AIMED_SHOT);
        assertEquals(new Damage(AIMED_SHOT, 970, 0), damage(AIMED_SHOT));
    }

    /** TP-SL34-184 */
    @Test
    void aShotCritsWithTheChanceOfTheBow() {
        aimedShot();
        rogue.setFloat(UpdateFields.PLAYER_RANGED_CRIT_PERCENTAGE, 30f);
        rolls.addAll(List.of(LAND, 1.0, 0.29));
        cast(AIMED_SHOT);
        assertEquals(new Damage(AIMED_SHOT, 1_940, CRIT), damage(AIMED_SHOT));
        sent.clear();
        rolls.addAll(List.of(LAND, 1.0, 0.31));
        cast(AIMED_SHOT);
        assertEquals(new Damage(AIMED_SHOT, 970, 0), damage(AIMED_SHOT));
    }

    /** The body of a companion shoots with the range on its own sheet. */
    @Test
    void theBodyOfACompanionShootsWithItsOwnRange() {
        aimedShot();
        Creature body = new Creature();
        body.guid = 3;
        body.playerControlledPet = true;
        body.level = 70;
        body.setFloat(UpdateFields.UNIT_FIELD_MINRANGEDDAMAGE, 50f);
        body.setFloat(UpdateFields.UNIT_FIELD_MAXRANGEDDAMAGE, 150f);
        rolls.addAll(List.of(LAND, 0.5, NO_CRIT));
        assertEquals(970, MeleeAbility.strike(engine, body, target, engine.catalog.info(AIMED_SHOT), 0).damage());
        rolls.addAll(List.of(LAND, 0.5, 0.04));
        assertEquals(1_940, MeleeAbility.strike(engine, body, target, engine.catalog.info(AIMED_SHOT), 0).damage());
    }

    /** Unit::CanCrit: only players and what fights for them. */
    @Test
    void anEnemyNeverCritsWithAnAbility() {
        aimedShot();
        engine.rules.shots.putBow(7, new Shots.Bow(50, 150));
        Creature archer = new Creature();
        archer.guid = 4;
        archer.entry = 7;
        archer.level = 70;
        rolls.addAll(List.of(LAND, 0.5, 0.0));
        assertEquals(970, MeleeAbility.strike(engine, archer, target, engine.catalog.info(AIMED_SHOT), 0).damage());
    }

    /** From rank 6 on Arcane Shot dispels first, and tbc-db gives the attack power to that first effect. */
    @Test
    void arcaneShotGrowsWithAttackPowerInEveryRank() {
        engine.catalog.putTemplate(new SpellTemplateRow(ARCANE_SHOT, SpellEngine.EFFECT_DISPEL, 0, 64, 0, 1, 1, 40f,
                0, 0, 0, 0, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 273, 273, 0, 0, 0, 0, 0, 0, 1, 0, 0,
                0, 0, 0, Player.POWER_ENERGY, 0f, 0f, 0f, 0.15f, 0f, 0f, 0, 0, 0));
        engine.rules.traits.put(ARCANE_SHOT, new SpellTraits.Trait(SpellTraits.RANGED, 0, 0, 0));
        rogue.clazz = Player.CLASS_HUNTER;
        rogue.setInt(UpdateFields.UNIT_FIELD_RANGED_ATTACK_POWER, 1_000);
        rolls.addAll(List.of(LAND, NO_CRIT));
        assertEquals(423, MeleeAbility.strike(engine, rogue, target, engine.catalog.info(ARCANE_SHOT), 0).damage());
    }

    /** Weapon damage 100, bonus 870. */
    private void aimedShot() {
        put(AIMED_SHOT, SpellEngine.EFFECT_NORMALIZED_WEAPON_DMG, 870, 0, Player.POWER_ENERGY);
        engine.rules.traits.put(AIMED_SHOT, new SpellTraits.Trait(SpellTraits.RANGED, 0, 0, 0));
        rogue.spells.add(AIMED_SHOT);
        rogue.setInt(UpdateFields.UNIT_FIELD_RANGED_ATTACK_POWER, 0);
        rogue.ranged.arm(100f, 100f, 1, 0f, 0f);
    }

    @Test
    void aStunnedTargetDoesNotDodge() {
        target.setInt(UpdateFields.UNIT_FIELD_FLAGS, org.tbc.world.entity.Unit.UNIT_FLAG_STUNNED);
        rolls.add(0.06);
        cast(SINISTER_STRIKE);
        assertTrue(saw(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG));
    }

    @Test
    void anUndodgeableAbilityCanStillMiss() {
        engine.rules.putAbility(SINISTER_STRIKE,
                new SpellRules.Ability(true, 0x00200000, 0, 0, 0, 2, 0, true));
        rolls.add(0.06);
        cast(SINISTER_STRIKE);
        assertTrue(saw(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG));
        sent.clear();
        rolls.add(0.01);
        cast(SINISTER_STRIKE);
        assertEquals(MISS, missLogged(SINISTER_STRIKE));
    }

    /** TP-SL34-031 */
    @Test
    void aCritDoublesAndTheClientIsToldSo() {
        // Hit roll, weapon damage roll, crit roll.
        rolls.addAll(List.of(LAND, 1.0, 0.0));
        cast(SINISTER_STRIKE);
        assertEquals(new Damage(SINISTER_STRIKE, 396, CRIT), damage(SINISTER_STRIKE));
    }

    /** TP-SL34-032 */
    @Test
    void executeThatMissesKeepsTheRage() {
        warrior();
        rolls.add(0.01);
        cast(EXECUTE);
        assertEquals(MISS, missLogged(EXECUTE_DAMAGE));
        assertEquals(1_000, target.health());
        // 500 - 150 for the cast, 120 back.
        assertEquals(470, rogue.rageGains.rage());
    }

    @Test
    void executeCanCritAndLosesArmor() {
        warrior();
        target.setInt(UpdateFields.UNIT_FIELD_RESISTANCES, 7_700);
        // Execute deals no weapon damage, so the second roll is the crit.
        rolls.addAll(List.of(LAND, 0.0));
        cast(EXECUTE);
        // 125 + 350 * 0.3 = 230, doubled, less 42.17%.
        assertEquals(new Damage(EXECUTE_DAMAGE, 265, CRIT), damage(EXECUTE_DAMAGE));
        assertEquals(0, rogue.rageGains.rage());
    }

    /** TP-SL34-033 */
    @Test
    void shivThatMissesStillPoisonsButGivesNoComboPoint() {
        shiv();
        offhand(INSTANT_ENCHANT);
        // The poison's own resist roll, then the miss of the hit.
        rolls.addAll(List.of(LAND, 0.01));
        cast(SHIV);
        assertEquals(new Damage(INSTANT_POISON_HIT, 20, 0), damage(INSTANT_POISON_HIT));
        assertEquals(MISS, missLogged(SHIV_HIT));
        assertEquals(0, rogue.combo.comboPoints());
        assertEquals(10_000 - 20, target.health());
    }

    @Test
    void shivThatLandsPoisonsHitsAndGivesAComboPoint() {
        shiv();
        offhand(INSTANT_ENCHANT);
        cast(SHIV);
        assertEquals(20, damage(INSTANT_POISON_HIT).amount());
        // The 1 of Shiv itself is halved in the off hand, as its weapon damage already is.
        assertEquals(50, damage(SHIV_HIT).amount());
        assertEquals(1, rogue.combo.comboPoints());
    }

    @Test
    void shivCostsMoreWithASlowOffhand() {
        shiv();
        offhand(0);
        rogue.setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME + 1, 2_600);
        cast(SHIV);
        assertEquals(100 - 20 - 26, energy());
    }

    /** TP-SL34-034 */
    @Test
    void puttingPoisonOnAWeaponShowsItAndStartsTheClock() {
        Item dagger = offhand(0);
        poisons();
        rogue.spells.add(INSTANT_POISON);
        SpellCastTargets t = new SpellCastTargets();
        t.mask = SpellCastTargets.ITEM;
        t.itemGuid = UpdateBuilder.itemGuid(dagger);
        WowBuffer out = new WowBuffer(16);
        out.putU32(t.mask);
        out.putPackedGuid(t.itemGuid);
        engine.cast(rogue, map, 1_000, INSTANT_POISON, 1, new WowBuffer(out.array()), this::capture);
        assertEquals(INSTANT_ENCHANT, dagger.tempEnchant);
        WowBuffer time = new WowBuffer(payload(Opcodes.SMSG_ITEM_ENCHANT_TIME_UPDATE));
        assertEquals(t.itemGuid, time.getU64());
        assertEquals(1, time.getU32());
        assertEquals(3_600, time.getU32());
        assertEquals(rogue.guid, time.getU64());
        int glow = UpdateFields.PLAYER_VISIBLE_ITEM_1_0 + Player.EQUIPMENT_SLOT_OFFHAND * 16 + 2;
        assertEquals(INSTANT_ENCHANT, rogue.getInt(glow));
        WeaponEnchants.expire(rogue, 3_600_999);
        assertEquals(INSTANT_ENCHANT, dagger.tempEnchant);
        WeaponEnchants.expire(rogue, 3_601_000);
        assertEquals(0, dagger.tempEnchant);
        assertEquals(0, rogue.getInt(glow));
    }

    @Test
    void poisonOnlyGoesOnAWeapon() {
        Item cloth = offhand(0);
        cloth.itemClass = 4;
        poisons();
        rogue.spells.add(INSTANT_POISON);
        WowBuffer out = new WowBuffer(16);
        out.putU32(SpellCastTargets.ITEM);
        out.putPackedGuid(UpdateBuilder.itemGuid(cloth));
        engine.cast(rogue, map, 1_000, INSTANT_POISON, 1, new WowBuffer(out.array()), this::capture);
        assertEquals(0, cloth.tempEnchant);
    }

    @Test
    void poisonRollsItsChancePerLandedHitOfItsOwnHand() {
        poisons();
        offhand(INSTANT_ENCHANT);
        engine.rules.enchants.hit(engine, rogue, map, target, false, 0, this::capture);
        assertTrue(sent.isEmpty(), "the main hand carries no poison");
        rolls.add(0.20);
        engine.rules.enchants.hit(engine, rogue, map, target, true, 0, this::capture);
        assertTrue(sent.isEmpty(), "20% chance: a roll of 0.20 is not enough");
        rolls.add(0.19);
        engine.rules.enchants.hit(engine, rogue, map, target, true, 0, this::capture);
        assertEquals(20, damage(INSTANT_POISON_HIT).amount());
    }

    @Test
    void anAbilityAlsoRollsThePoisonOfItsHand() {
        poisons();
        weapon(Player.EQUIPMENT_SLOT_MAINHAND, INSTANT_ENCHANT);
        // Hit, weapon damage, crit, block, poison chance.
        rolls.addAll(List.of(LAND, 1.0, NO_CRIT, 1.0, 0.0));
        cast(SINISTER_STRIKE);
        assertEquals(20, damage(INSTANT_POISON_HIT).amount());
    }

    @Test
    void aResistedPoisonIsReported() {
        poisons();
        offhand(INSTANT_ENCHANT);
        rolls.addAll(List.of(0.0, 0.0));
        engine.rules.enchants.hit(engine, rogue, map, target, true, 0, this::capture);
        assertEquals(SpellEngine.SPELL_MISS_RESIST, missLogged(INSTANT_POISON_HIT));
        assertEquals(10_000, target.health());
    }

    /** Deadly Poison counts up to five on the icon, and each application adds to the tick. */
    @Test
    void deadlyPoisonStacksToFive() {
        poisons();
        offhand(DEADLY_ENCHANT);
        for (int i = 0; i < 7; i++) {
            rolls.add(0.0);
            engine.rules.enchants.hit(engine, rogue, map, target, true, 1_000 + i, this::capture);
        }
        assertEquals(1, target.auras.stream().filter(a -> a.spellId() == DEADLY_POISON_HIT).count());
        int slot = AuraSlots.slotOf(target, DEADLY_POISON_HIT);
        int applications = target.getInt(UpdateFields.UNIT_FIELD_AURAAPPLICATIONS + slot / 4) >>> (slot % 4) * 8 & 0xFF;
        assertEquals(4, applications, "the client shows the byte plus one");
        PeriodicAuraTicks.tick(engine, rogue, target, engine.catalog.info(DEADLY_POISON_HIT), this::capture);
        assertEquals(10_000 - 5 * 9, target.health());
    }

    @Test
    void theDbcSaysWhichSpellAnEnchantCasts() throws Exception {
        int[] poison = new int[34];
        poison[0] = INSTANT_ENCHANT;
        poison[1] = 1;
        poison[4] = 20;
        poison[10] = INSTANT_POISON_HIT;
        int[] stat = new int[34];
        stat[0] = 1;
        stat[1] = 5;
        stat[4] = 10;
        stat[2] = 5;
        stat[11] = 7;
        java.nio.ByteBuffer b = java.nio.ByteBuffer.allocate(20 + 2 * 34 * 4 + 1)
                .order(java.nio.ByteOrder.LITTLE_ENDIAN);
        b.putInt(0x43424457).putInt(2).putInt(34).putInt(34 * 4).putInt(1);
        for (int[] row : List.of(poison, stat)) {
            for (int v : row) {
                b.putInt(v);
            }
        }
        WeaponEnchants enchants = new WeaponEnchants();
        enchants.read(org.tbc.world.net.wow8606.DbcFile.read(b.array()));
        assertEquals(List.of(new WeaponEnchants.Proc(INSTANT_POISON_HIT, 20)), enchants.of(INSTANT_ENCHANT));
        assertEquals(List.of(), enchants.of(1));
        assertEquals(10, enchants.gear(1, 0).statValue[0]);
        assertArrayEquals(new int[] {10, 21}, java.util.Arrays.copyOf(enchants.gear(1, 21).statValue, 2),
                "only an effect without an amount takes that of the suffix");
        assertNull(enchants.gear(5, 21));
    }

    private void warrior() {
        rogue.powerType = Player.POWER_RAGE;
        rogue.setInt(UpdateFields.UNIT_FIELD_MAXPOWER2, Player.POWER_RAGE_MAX);
        rogue.rageGains.setRage(500);
        rogue.spells.add(EXECUTE);
        engine.rules.putAbility(EXECUTE, new SpellRules.Ability(true, 0, DISCOUNT_ON_MISS, 0, 0, 2, 0, false));
        target.setHealth(1_000);
    }

    private void shiv() {
        put(SHIV, SpellEngine.EFFECT_DUMMY, 1, 20, Player.POWER_ENERGY);
        engine.catalog.putTemplate(SHIV_HIT, SpellEngine.EFFECT_ADD_COMBO_POINTS, 0, 1, 0, 1, 1, 5f, 0, 0, 0, 0,
                SpellEngine.EFFECT_NORMALIZED_WEAPON_DMG, 0, 1, 1, 0, 0, 0, 0, 0, 0);
        engine.rules.putAbility(SHIV_HIT,
                new SpellRules.Ability(true, 0x00240010, 0, 0, 0x01000200, 6, 0, false));
        rogue.spells.add(SHIV);
        poisons();
    }

    private void poisons() {
        engine.catalog.putTemplate(INSTANT_POISON, SpellEngine.EFFECT_ENCHANT_ITEM_TEMPORARY, 0, 1, 0, 1, 1, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, INSTANT_ENCHANT, 0, 0);
        put(INSTANT_POISON_HIT, SpellEngine.EFFECT_SCHOOL_DAMAGE, 20, 0, 0);
        engine.catalog.putTemplate(DEADLY_POISON_HIT, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_PERIODIC_DAMAGE, 8,
                0, 9, 9, 0f, 0, 0, 0, 12_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        engine.rules.enchants.put(INSTANT_ENCHANT, new WeaponEnchants.Proc(INSTANT_POISON_HIT, 20));
        engine.rules.enchants.put(DEADLY_ENCHANT, new WeaponEnchants.Proc(DEADLY_POISON_HIT, 30));
        engine.rules.enchants.putStackLimit(DEADLY_POISON_HIT, 5);
    }

    private Item offhand(int enchant) {
        return weapon(Player.EQUIPMENT_SLOT_OFFHAND, enchant);
    }

    private Item weapon(int slot, int enchant) {
        Item dagger = new Item(100 + slot, 28310);
        dagger.slot = slot;
        dagger.itemClass = Player.ITEM_CLASS_WEAPON;
        dagger.tempEnchant = enchant;
        rogue.items.put((int) dagger.guid, dagger);
        return dagger;
    }

    private void put(int id, int effect, int amount, int cost, int powerType) {
        engine.catalog.putTemplate(id, effect, 0, id == INSTANT_POISON_HIT ? 8 : 1, cost, amount, amount, 5f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, powerType);
    }

    private void cast(int spellId) {
        rogue.setInt(UpdateFields.UNIT_FIELD_POWER1 + Player.POWER_ENERGY, 100);
        WowBuffer b = new WowBuffer(16);
        b.putU32(SpellCastTargets.UNIT);
        b.putPackedGuid(target.guid);
        engine.cast(rogue, map, 1_000, spellId, 1, new WowBuffer(b.array()), this::capture);
    }

    private int energy() {
        return rogue.getInt(UpdateFields.UNIT_FIELD_POWER1 + Player.POWER_ENERGY);
    }

    private void capture(int opcode, byte[] payload) {
        sent.add(new Sent(opcode, payload));
    }

    private boolean saw(int opcode) {
        return sent.stream().anyMatch(s -> s.opcode() == opcode);
    }

    private byte[] payload(int opcode) {
        byte[] last = null;
        for (Sent s : sent) {
            last = s.opcode() == opcode ? s.payload() : last;
        }
        assertNotEquals(null, last, "packet not sent");
        return last;
    }

    private Damage damage(int spellId) {
        for (Sent s : sent) {
            if (s.opcode() == Opcodes.SMSG_SPELLNONMELEEDAMAGELOG) {
                WowBuffer b = new WowBuffer(s.payload());
                b.getPackedGuid();
                b.getPackedGuid();
                int id = b.getU32();
                int amount = b.getU32();
                b.getU8();
                b.getU32();
                b.getU32();
                b.getU8();
                b.getU8();
                b.getU32();
                int hitInfo = b.getU32();
                if (id == spellId) {
                    return new Damage(id, amount, hitInfo);
                }
            }
        }
        throw new AssertionError("no damage log of " + spellId);
    }

    /** SpellMissInfo in the SMSG_SPELL_GO of {@code spellId}, from which the client writes its combat log. */
    private int missLogged(int spellId) {
        assertFalse(saw(Opcodes.SMSG_SPELLLOGMISS), "the client takes that for a damage shield");
        for (Sent s : sent.reversed()) {
            if (s.opcode() == Opcodes.SMSG_SPELL_GO) {
                WowBuffer go = new WowBuffer(s.payload());
                go.getPackedGuid();
                go.getPackedGuid();
                if (go.getU32() == spellId) {
                    return missIn(s.payload());
                }
            }
        }
        throw new AssertionError("no SMSG_SPELL_GO of " + spellId);
    }

    private int goMiss() {
        return missIn(payload(Opcodes.SMSG_SPELL_GO));
    }

    private int missIn(byte[] packet) {
        WowBuffer go = new WowBuffer(packet);
        go.getPackedGuid();
        go.getPackedGuid();
        go.getU32();
        go.getU16();
        go.getU32();
        assertEquals(0, go.getU8(), "hit targets");
        assertEquals(1, go.getU8(), "missed targets");
        assertEquals(target.guid, go.getU64());
        return go.getU8();
    }
}
