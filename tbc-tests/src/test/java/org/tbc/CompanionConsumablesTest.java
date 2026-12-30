package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.world.Deviation;
import org.tbc.world.companion.CompanionBehavior;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.PersistedAuraRestore;
import org.tbc.world.spell.SpellEngine;

import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-1205 to 1216, 1242 and 1243: a companion uses the potions, elixirs and food in its bags. */
class CompanionConsumablesTest extends CompanionBagsFixture {
    private static final int POTION_COOLDOWN = 4;
    private static final int STONE_COOLDOWN = 1153;
    private static final int SCROLL = 4;
    private static final int FLASK = 3;
    private static final int FOOD = 5;
    private static final int KARAZHAN = 532;
    private static final int SPIRIT_STAT = 4;
    private static final int STRENGTH_STAT = 0;

    private static final int HEAL_SPELL = 99_201;
    private static final int STONE_SPELL = 99_202;
    private static final int MANA_SPELL = 99_203;
    private static final int GREAT_MANA_SPELL = 99_204;
    private static final int SCROLL_SPELL = 99_205;
    private static final int FLASK_SPELL = 99_206;
    private static final int MEAL = 99_207;
    /** Both are Battle Elixirs in spell-groups.txt. */
    private static final int ELIXIR_SPELL = 2367;
    private static final int GREATER_ELIXIR_SPELL = 28490;
    /** Of the group Well Fed. */
    private static final int WELL_FED = 33256;
    private static final int CRAWDAD_FED = 33257;
    private static final int CRAWDAD = 33258;
    private static final int OTHER_MEAL = 33255;
    private static final int WELL_FED_MS = 1_800_000;
    private static final int STAMINA_STAT = 2;

    private Creature foe;

    @BeforeEach
    void things() {
        spell(HEAL_SPELL, SpellEngine.EFFECT_HEAL, 0, 300);
        spell(STONE_SPELL, SpellEngine.EFFECT_HEAL, 0, 100);
        spell(MANA_SPELL, SpellEngine.EFFECT_ENERGIZE, 0, 200);
        spell(GREAT_MANA_SPELL, SpellEngine.EFFECT_ENERGIZE, 0, 5_000);
        stat(SCROLL_SPELL, STRENGTH_STAT, 5);
        stat(FLASK_SPELL, STRENGTH_STAT, 50);
        stat(ELIXIR_SPELL, STRENGTH_STAT, 10);
        stat(GREATER_ELIXIR_SPELL, STRENGTH_STAT, 20);
        stat(WELL_FED, STRENGTH_STAT, 20);
        world.spells.catalog.putTemplate(MEAL, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_REGEN, 1, 0, 100, 100, 0f,
                0, 0, 0, 30_000, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_PERIODIC_TRIGGER_SPELL, 0, 0,
                0, 0, 0, 0, 0, WELL_FED, 0, 0, 0, 5_000, 10_000, 0);
        world.spells.rules.endings.putFlags(world.spells, MEAL, SpellEngine.AURA_INTERRUPT_FLAG_STANDING_CANCELS);
    }

    /** TP-SL34-1205 */
    @Test
    void lowHealthInAFightMakesItDrinkAPotion() {
        summon(Player.CLASS_PALADIN);
        ItemTemplate potion = usable("Potion", POTION, HEAL_SPELL, POTION_COOLDOWN);
        have(snap, potion, 5);
        fight();
        health(400);
        run(500);
        assertEquals(5, carried(snap, potion), "40 percent is no need");
        health(300);
        run(100);
        assertEquals(4, carried(snap, potion));
        assertEquals(1, casts(body, HEAL_SPELL), "the player sees it drink");
        assertEquals(1, packets(Opcodes.SMSG_SPELLHEALLOG).size());
        assertTrue(body.health() >= 600);
        health(300);
        run(2_000);
        assertEquals(4, carried(snap, potion), "potions share a cooldown");
    }

    /** TP-SL34-1206: the healthstone has its own cooldown, so both can save it. */
    @Test
    void aHealthstoneGoesBeforeThePotion() {
        summon(Player.CLASS_PALADIN);
        ItemTemplate potion = usable("Potion", POTION, HEAL_SPELL, POTION_COOLDOWN);
        ItemTemplate stone = usable("Healthstone", 8, STONE_SPELL, STONE_COOLDOWN);
        have(snap, potion, 1);
        have(snap, stone, 1);
        fight();
        health(250);
        run(100);
        assertEquals(0, carried(snap, stone));
        assertEquals(1, told("the last Healthstone"));
        health(250);
        run(100);
        assertEquals(0, carried(snap, potion));
        assertEquals(1, told("the last Potion"));
    }

    /** TP-SL34-1207 */
    @Test
    void lowManaMakesItDrinkTheManaPotionThatFits() {
        summon(Player.CLASS_PALADIN);
        ItemTemplate small = usable("Mana Potion", POTION, MANA_SPELL, POTION_COOLDOWN);
        ItemTemplate great = usable("Great Mana Potion", POTION, GREAT_MANA_SPELL, POTION_COOLDOWN);
        have(snap, small, 2);
        have(snap, great, 2);
        fight();
        mana(1_000, 100);
        foe.setHealth(HEALTH / 5);
        run(300);
        assertEquals(2, carried(snap, small), "the fight is as good as over");
        foe.setHealth(HEALTH);
        mana(1_000, 100);
        run(100);
        assertEquals(1, carried(snap, small));
        assertEquals(2, carried(snap, great), "most of that would go to waste");
        assertTrue(body.power() >= 300);
    }

    /** TP-SL34-1208: out of a fight it eats, as before. */
    @Test
    void outOfAFightItSavesThePotion() {
        summon(Player.CLASS_PALADIN);
        ItemTemplate potion = usable("Potion", POTION, HEAL_SPELL, POTION_COOLDOWN);
        have(snap, potion, 1);
        health(200);
        run(3_000);
        assertEquals(1, carried(snap, potion));
    }

    /** TP-SL34-1209: in the open world too, as the player chose. */
    @Test
    void beforeAFightItTakesTheElixirAndTheScrollOfItsRole() {
        summon(Player.CLASS_PALADIN);
        stat(BUFF, SPIRIT_STAT, 50);
        ItemTemplate weak = usable("Weak", ELIXIR, ELIXIR_SPELL, 0);
        ItemTemplate strong = usable("Strong", ELIXIR, GREATER_ELIXIR_SPELL, 0);
        ItemTemplate spirit = usable("Spirit", ELIXIR, BUFF, 0);
        ItemTemplate scroll = usable("Scroll", SCROLL, SCROLL_SPELL, 0);
        for (ItemTemplate each : new ItemTemplate[] {weak, strong, spirit, scroll}) {
            have(snap, each, 3);
        }
        run(8_000);
        assertEquals(2, carried(snap, strong), "one, and not again while it lasts");
        assertEquals(3, carried(snap, weak), "of the same kind and weaker");
        assertEquals(3, carried(snap, spirit), "no use to who fights with weapons");
        assertEquals(2, carried(snap, scroll));
        assertTrue(body.hasAura(GREATER_ELIXIR_SPELL));
        assertEquals(1, casts(body, GREATER_ELIXIR_SPELL));
    }

    /** TP-SL34-1210 */
    @Test
    void aFlaskWaitsForARaid() {
        summon(Player.CLASS_PALADIN);
        ItemTemplate flask = usable("Flask", FLASK, FLASK_SPELL, 0);
        have(snap, flask, 1);
        run(5_000);
        assertEquals(1, carried(snap, flask));
        p.mapId = KARAZHAN;
        world.advanceMs(5_000);
        CompanionBehavior.tick(world, p, 50);
        assertEquals(0, carried(snap, flask));
        assertTrue(body.hasAura(FLASK_SPELL));
    }

    /** TP-SL34-1211 */
    @Test
    void whileThePlayerStandsStillItEatsUntilItIsWellFed() {
        summon(Player.CLASS_PALADIN);
        ItemTemplate meal = usable("Stew", FOOD, MEAL, 0);
        have(snap, meal, 3);
        run(2_500);
        assertEquals(3, carried(snap, meal), "the player may walk on");
        run(3_000);
        assertEquals(2, carried(snap, meal));
        assertTrue(body.posture.isSitState());
        assertFalse(body.hasAura(WELL_FED));
        run(11_000);
        assertTrue(body.hasAura(WELL_FED));
        assertTrue(body.posture.isStanding(), "more food adds nothing");
        run(5_000);
        assertEquals(2, carried(snap, meal));
    }

    /** TP-SL34-1212 */
    @Test
    void ordinaryHungerLeavesTheStatFoodInTheBag() {
        summon(Player.CLASS_PALADIN);
        stat(WELL_FED, SPIRIT_STAT, 20);
        ItemTemplate meal = usable("Stew", FOOD, MEAL, 0);
        ItemTemplate bread = usable("Bread", FOOD, SpellEngine.SPELL_FOOD, 0);
        have(snap, meal, 1);
        have(snap, bread, 1);
        health(300);
        run(300);
        assertEquals(1, carried(snap, meal));
        assertEquals(0, carried(snap, bread));
    }

    /** TP-SL34-1213: D-98, for the player as well. */
    @Test
    void thePlayerIsWellFedAfterTenSeconds() {
        world.spells.apply(p, p, world.spells.catalog.info(MEAL), world.nowMs());
        run(9_000);
        assertFalse(p.hasAura(WELL_FED));
        run(2_000);
        assertTrue(p.hasAura(WELL_FED));
        long until = lands(p);
        run(5_000);
        assertEquals(until, lands(p), "once in a meal");
        world.spells.apply(p, p, world.spells.catalog.info(MEAL), world.nowMs());
        run(11_000);
        assertTrue(lands(p) > until, "the next meal starts it over");
    }

    /** TP-SL34-1242: D-102. The numbers of Spicy Crawdad (33257), and then another meal that is as good. */
    @Test
    void wellFedGivesThePlayerAllItsStats() {
        meals();
        List<Integer> before = statsOf(p);
        endsAsItBegan(p, before);

        eat(p, CRAWDAD);
        eat(p, OTHER_MEAL);
        assertFalse(p.hasAura(CRAWDAD_FED));
        assertEquals(List.of(30, 0, 20), gained(p, before), "the other meal takes its place");

        client.session().logout(world, true);
        client = new WowClientDouble();
        client.connect(ACC);
        client.login(world, p.guid);
        p = client.session().player();
        assertEquals(List.of(30, 0, 20), gained(p, before), "after the next login");
        world.advanceMs(WELL_FED_MS);
        run(1_000);
        assertEquals(List.of(0, 0, 0), gained(p, before));
    }

    /** TP-SL34-1243: D-102, and the character behind the companion keeps them. */
    @Test
    void wellFedGivesACompanionAllItsStats() {
        summon(Player.CLASS_PALADIN);
        meals();
        endsAsItBegan(body, statsOf(body));

        eat(body, CRAWDAD);
        world.companions.dismiss(world, p);
        Player character = world.characters.load(ACC.id(), snap.guid, world.objectMgr);
        List<Integer> bare = statsOf(character);
        PersistedAuraRestore.restore(world.spells, character, world.nowMs());
        assertEquals(List.of(0, 30, 20), gained(character, bare), "when the player logs in with it");
    }

    private void meals() {
        meal(CRAWDAD, CRAWDAD_FED, STAMINA_STAT, 30);
        meal(OTHER_MEAL, WELL_FED, STRENGTH_STAT, 30);
    }

    private void endsAsItBegan(Unit eater, List<Integer> before) {
        eat(eater, CRAWDAD);
        assertEquals(List.of(0, 30, 20), gained(eater, before), "strength, stamina, spirit");
        eat(eater, CRAWDAD);
        assertEquals(List.of(0, 30, 20), gained(eater, before), "once, however often it eats");
        world.advanceMs(WELL_FED_MS);
        run(1_000);
        assertFalse(eater.hasAura(CRAWDAD_FED));
        assertEquals(List.of(0, 0, 0), gained(eater, before), "nothing is left when it ends");
    }

    private void eat(Unit eater, int food) {
        world.spells.apply(eater, eater, world.spells.catalog.info(food), world.nowMs());
        run(11_000);
    }

    private static List<Integer> statsOf(Unit unit) {
        return Stream.of(STRENGTH_STAT, STAMINA_STAT, SPIRIT_STAT).map(i -> unit.getInt(UpdateFields.UNIT_FIELD_STAT0 + i)).toList();
    }

    private static List<Integer> gained(Unit unit, List<Integer> before) {
        List<Integer> now = statsOf(unit);
        return IntStream.range(0, now.size()).mapToObj(i -> now.get(i) - before.get(i)).toList();
    }

    /** Food that leaves {@code fed} after ten seconds: one stat, and 20 spirit as its second effect. */
    private void meal(int food, int fed, int stat, int amount) {
        world.spells.catalog.putTemplate(fed, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_STAT, 1, 0, amount, amount,
                0f, 0, 0, 0, WELL_FED_MS, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_STAT, 20, 20,
                0, 0, 0, 0, 0, 0, stat, SPIRIT_STAT, 0);
        world.spells.catalog.putTemplate(food, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_REGEN, 1, 0, 100, 100, 0f,
                0, 0, 0, 30_000, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_PERIODIC_TRIGGER_SPELL, 0, 0,
                0, 0, 0, 0, 0, fed, 0, 0, 0, 5_000, 10_000, 0);
        world.spells.rules.endings.putFlags(world.spells, food, SpellEngine.AURA_INTERRUPT_FLAG_STANDING_CANCELS);
    }

    /** TP-SL34-1214 */
    @Test
    void withTheSettingOffItKeepsEverything() {
        Deviation.COMPANION_CONSUMABLES.set(false);
        summon(Player.CLASS_PALADIN);
        ItemTemplate potion = usable("Potion", POTION, HEAL_SPELL, POTION_COOLDOWN);
        ItemTemplate elixir = usable("Weak", ELIXIR, ELIXIR_SPELL, 0);
        have(snap, potion, 1);
        have(snap, elixir, 1);
        run(5_000);
        fight();
        health(300);
        run(500);
        assertEquals(1, carried(snap, potion));
        assertEquals(1, carried(snap, elixir));
    }

    /** TP-SL34-1215: a potion above its level stays shut. */
    @Test
    void itFollowsTheRulesOfThePotion() {
        summon(Player.CLASS_PALADIN);
        ItemTemplate potion = usable("Potion", POTION, HEAL_SPELL, POTION_COOLDOWN);
        potion.requiredLevel = 55;
        Item it = have(snap, potion, 1);
        fight();
        health(300);
        run(300);
        assertEquals(1, it.count);
    }

    private static long lands(Unit unit) {
        return unit.auras.stream().filter(a -> a.spellId() == WELL_FED).mapToLong(Unit.Aura::expireAtMs).findFirst().orElse(0);
    }

    private void fight() {
        foe = npc(MONSTER, 3);
        foe.setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME, 600_000);
        body.relocate(foe.x - 2, foe.y, foe.z, 0f);
        hit(foe);
        run(200);
        client.clear();
    }

    private void health(int now) {
        body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 1_000);
        body.setHealth(now);
    }

    private void mana(int most, int now) {
        body.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, most);
        body.setInt(UpdateFields.UNIT_FIELD_POWER1, now);
    }
}
