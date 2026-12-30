package org.tbc.world.spell;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.ReputationRules;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-684 to 689: trinkets, necks, relics and bags of which the tooltip promises a script did nothing. */
class ItemProcsTest {
    private static final int MAGE = 3;
    private static final int DRUID = 7;
    private static final int PALADIN = 10;
    private static final int POTION = 13;
    private static final int ALDOR = 932;
    private static final int SCRYERS = 934;
    private static final int CASTER_NECK = 45481;
    private static final int TANK_NECK = 45483;
    private static final int LIGHTS_WRATH = 45479;
    private static final int ARCANE_BOLT = 45429;
    private static final int ARCANE_INSIGHT = 45431;
    private static final int EQUILIBRIUM = 40442;
    private static final int STARFIRE = 2912;
    private static final int REJUVENATION = 774;
    private static final int REMULOS = 40445;
    private static final int ELUNE = 40446;
    private static final int ZEAL = 40470;
    private static final int ENDURING_JUDGEMENT = 40472;
    private static final int SEAL = 21082;
    private static final int JUDGED = 21183;
    private static final int IMPROVED_JUDGEMENT = 37188;
    private static final int JUDGEMENT_MANA = 43838;
    private static final int OBSIDIAN_ARMOR = 27539;
    private static final int FIRE_RESISTANCE = 27533;
    private static final int WARDING = 28764;
    private static final int WARDING_FIRE = 28765;
    private static final int MAGE_ARMOR = 6117;
    private static final int MADNESS = 39446;
    private static final int CHARM = 24658;
    private static final int UNSTABLE_POWER = 24659;
    private static final int LIFEGIVING_GEM = 23725;
    private static final int GIFT_OF_LIFE = 23782;
    private static final int NIGH_INVULNERABILITY = 30458;
    private static final int INVULNERABLE = 30456;
    private static final int VULNERABLE = 30457;
    private static final int DEMON_BAG = 14537;
    private static final int FIREBALL = 15662;
    private static final int POLYMORPH = 14621;
    private static final int ALCHEMISTS_STONE = 17619;
    private static final int FIRE = 4;
    private static final int PHYSICAL = 1;
    private static final int ANY_MAGIC = 126;
    private static final int BOLT = 70_001;
    private static final int HEAL = 70_002;
    private static final int SELF = 1;
    private static final int FOE = 6;
    private static final int AURA = SpellEngine.EFFECT_APPLY_AURA;
    private static final int HEALTH = 100_000;

    private double roll = 1.0;
    private final SpellEngine spells = new SpellEngine(() -> roll, SpellWiring.defaults().alwaysSucceedSkillRolls());
    private final Player p = new Player();
    private final Creature foe = new Creature();
    private final GameMap map = new GameMap(0, 0);
    private long now = 1_000;

    @BeforeEach
    void fighters() {
        p.guid = 7L;
        p.race = 1;
        p.clazz = 8;
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, HEALTH);
        p.setHealth(HEALTH / 2);
        p.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 100_000);
        foe.guid = 20L;
        foe.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, HEALTH);
        foe.setHealth(HEALTH);
        map.add(p);
        map.add(foe);
        spell(BOLT, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, FIRE, 10, FOE);
        spell(HEAL, SpellEngine.EFFECT_HEAL, 0, 2, 10, 21);
    }

    /** TP-SL34-684 */
    @Test
    void aShatteredSunPendantServesWhoIsExaltedWithAldorOrScryers() {
        buff(LIGHTS_WRATH);
        buff(ARCANE_INSIGHT);
        spell(ARCANE_BOLT, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 64, 333, FOE);
        wear(CASTER_NECK);
        blow(BOLT, foe);
        assertFalse(p.hasAura(LIGHTS_WRATH));
        assertEquals(HEALTH, foe.health(), "neither side knows this one");

        p.modifyReputation(SCRYERS, 42_000);
        blow(BOLT, foe);
        assertEquals(HEALTH - 333, foe.health());
        blow(HEAL, p);
        assertEquals(HEALTH - 333, foe.health(), "a heal, and nobody to throw it at");
        p.selection = foe.guid;
        blow(HEAL, p);
        assertEquals(HEALTH - 666, foe.health());
        wear(TANK_NECK);
        blow(BOLT, foe);
        assertTrue(p.hasAura(ARCANE_INSIGHT));

        p.modifyReputation(ALDOR, 38_500);
        wear(CASTER_NECK);
        blow(BOLT, foe);
        assertFalse(p.hasAura(LIGHTS_WRATH), "revered");
        ReputationRules rules = new ReputationRules();
        rules.put(new ReputationRules.Faction(ALDOR, 58, new int[] {255, 1024, 512, 0}, new int[4],
                new int[] {0, 3500, -3500, 0}, new int[] {80, 80, 80, 0}, 0, 0, 0, 7));
        p.reputations.begin(rules, 11, 2, true);
        blow(BOLT, foe);
        assertTrue(p.hasAura(LIGHTS_WRATH), "a draenei starts 3500 ahead");
        p.reputations.begin(rules, 10, 2, true);
        p.modifyReputation(SCRYERS, -42_000);
        int before = foe.health();
        blow(BOLT, foe);
        assertEquals(before, foe.health(), "a blood elf starts 3500 behind with the Aldor");
    }

    /** TP-SL34-685 */
    @Test
    void theAshtongueTalismansAnswerTheSpellsOfTheirClass() {
        buff(REMULOS);
        buff(ELUNE);
        family(STARFIRE, DRUID, 0x4L);
        family(REJUVENATION, DRUID, 0x10L);
        wear(EQUILIBRIUM);
        roll = 0.25;
        blow(STARFIRE, foe);
        assertFalse(p.hasAura(REMULOS));
        roll = 0.24;
        blow(BOLT, foe);
        assertFalse(p.hasAura(REMULOS), "no spell of a druid");
        blow(STARFIRE, foe);
        assertTrue(p.hasAura(REMULOS));
        assertFalse(p.hasAura(ELUNE));
        blow(REJUVENATION, p);
        assertTrue(p.hasAura(ELUNE));
    }

    /** TP-SL34-685 */
    @Test
    void aJudgementGivesManaAndLeavesItsMark() {
        buff(SEAL);
        spell(JUDGED, AURA, SpellEngine.SPELL_AURA_DUMMY, 2, 10, FOE);
        spell(JUDGEMENT_MANA, SpellEngine.EFFECT_ENERGIZE, 0, 2, 50, SELF);
        spell(ENDURING_JUDGEMENT, AURA, SpellEngine.SPELL_AURA_PERIODIC_DAMAGE, 2, 120, FOE);
        spells.apply(p, p, spells.catalog.info(SEAL), now);
        Judgement.apply(spells, p, foe, now);
        assertEquals(0, p.getInt(UpdateFields.UNIT_FIELD_POWER1));
        p.gear.spells.addAll(List.of(IMPROVED_JUDGEMENT, ZEAL));
        roll = 0.5;
        Judgement.apply(spells, p, foe, now);
        assertEquals(50, p.getInt(UpdateFields.UNIT_FIELD_POWER1));
        assertFalse(foe.hasAura(ENDURING_JUDGEMENT));
        roll = 0.49;
        Judgement.apply(spells, p, foe, now);
        assertTrue(foe.hasAura(ENDURING_JUDGEMENT));
    }

    /** TP-SL34-686 */
    @Test
    void armorAdaptsToTheSchoolThatStrikes() {
        buff(FIRE_RESISTANCE);
        buff(WARDING_FIRE);
        buff(MAGE_ARMOR);
        family(MAGE_ARMOR, MAGE, 0x10000000L);
        wear(OBSIDIAN_ARMOR);
        struck(PHYSICAL);
        assertFalse(p.hasAura(FIRE_RESISTANCE));
        struck(FIRE);
        assertTrue(p.hasAura(FIRE_RESISTANCE));
        wear(WARDING);
        struck(FIRE);
        assertFalse(p.hasAura(WARDING_FIRE), "only with Mage Armor");
        spells.apply(p, p, spells.catalog.info(MAGE_ARMOR), now);
        struck(FIRE);
        assertTrue(p.hasAura(WARDING_FIRE));
    }

    /** TP-SL34-686 */
    @Test
    void aKillDrivesTheOwnerOfTheMadnessCardMadInTheWayOfTheClass() {
        for (int spell : List.of(39511, 40997, 40998, 40999, 41002, 41005, 41009, 41011, 41406, 41409)) {
            buff(spell);
        }
        wear(MADNESS);
        for (int[] expected : new int[][] {{1, 39511}, {2, 39511}, {3, 40997}, {4, 39511}, {8, 40999}, {11, 39511}}) {
            p.clazz = expected[0];
            roll = 0;
            spells.rules.procs.fire(spells, map, Procs.kill(p, foe), now);
            assertTrue(p.hasAura(expected[1]), "class " + expected[0]);
            AuraRemoval.cancel(p, expected[1]);
        }
        roll = 1.0;
        p.clazz = 8;
        spells.rules.procs.fire(spells, map, Procs.kill(p, foe), now);
        assertTrue(p.hasAura(41409));
    }

    /** TP-SL34-687 */
    @Test
    void theZandalarianCharmBeginsAtItsMostAndWearsDown() {
        spells.catalog.putTemplate(UNSTABLE_POWER, AURA, AuraEngine.SPELL_AURA_MOD_HEALING_DONE, 1, 0, 17, 17, 0f, 0, 0, 0, 20_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, ANY_MAGIC, 0, 0);
        spells.rules.enchants.putStackLimit(UNSTABLE_POWER, 12);
        buff(CHARM);
        spells.rules.procRules.put(rule(CHARM, ProcRules.DEAL_HARMFUL_SPELL));
        int healing = healingPower();
        spells.apply(p, p, spells.catalog.info(CHARM), now);
        assertEquals(12, stacks());
        assertEquals(healing + 204, healingPower());
        blow(BOLT, foe);
        assertEquals(11, stacks());
        assertEquals(healing + 187, healingPower());
        AuraRemoval.drop(spells, p, CHARM, null);
        assertFalse(p.hasAura(UNSTABLE_POWER));
        assertEquals(healing, healingPower());
        blow(BOLT, foe);
        assertFalse(p.hasAura(UNSTABLE_POWER));
    }

    /** TP-SL34-688 */
    @Test
    void itemsThatOnlyNameAScriptDoWhatTheySay() {
        buff(GIFT_OF_LIFE);
        buff(INVULNERABLE);
        buff(VULNERABLE);
        spell(FIREBALL, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, FIRE, 150, FOE);
        buff(POLYMORPH);
        use(LIFEGIVING_GEM, p);
        assertTrue(p.hasAura(GIFT_OF_LIFE));
        roll = 0.85;
        use(NIGH_INVULNERABILITY, p);
        assertTrue(p.hasAura(INVULNERABLE));
        assertFalse(p.hasAura(VULNERABLE));
        roll = 0.86;
        use(NIGH_INVULNERABILITY, p);
        assertTrue(p.hasAura(VULNERABLE));
        roll = 0.24;
        use(DEMON_BAG, foe);
        assertEquals(HEALTH - 150, foe.health());
        roll = 0.97;
        use(DEMON_BAG, foe);
        assertTrue(p.hasAura(POLYMORPH), "it backfired");
    }

    /** TP-SL34-689 */
    @Test
    void anAlchemistsStoneAddsTwoFifthsToAPotion() {
        spell(17534, SpellEngine.EFFECT_HEAL, 0, 1, 1_000, SELF);
        spell(17531, SpellEngine.EFFECT_ENERGIZE, 0, 1, 1_000, SELF);
        family(17534, POTION, 0L);
        family(17531, POTION, 0L);
        assertEquals(1_000, drink(17534));
        p.gear.spells.add(ALCHEMISTS_STONE);
        assertEquals(1_400, drink(17534));
        assertEquals(10, drink(HEAL), "not a potion");
        spells.apply(p, p, spells.catalog.info(17531), now);
        assertEquals(1_400, p.getInt(UpdateFields.UNIT_FIELD_POWER1));
    }

    private int drink(int spell) {
        int before = p.health();
        spells.apply(p, p, spells.catalog.info(spell), now);
        return p.health() - before;
    }

    /** On the sheet of the client. */
    private int healingPower() {
        return p.getInt(UpdateFields.PLAYER_FIELD_MOD_HEALING_DONE_POS);
    }

    private int stacks() {
        return p.auras.stream().filter(a -> a.spellId() == UNSTABLE_POWER).mapToInt(Unit.Aura::stacks).sum();
    }

    private void wear(int id) {
        spells.rules.procRules.put(rule(id, id == MADNESS ? ProcRules.KILL : ProcRules.DEAL_HARMFUL_SPELL
                | ProcRules.DEAL_HELPFUL_SPELL | ProcRules.TAKE_HARMFUL_SPELL));
        p.gear.spells.clear();
        p.gear.spells.add(id);
    }

    private static ProcRules.Rule rule(int id, int flags) {
        return new ProcRules.Rule(id, "item " + id, 0, true, flags, 100, 0, 0, -1, 0,
                List.of(new ProcRules.Effect(SpellEngine.SPELL_AURA_DUMMY, 0, 0, 0L)), ProcRules.Event.NONE);
    }

    private void buff(int id) {
        spell(id, AURA, SpellEngine.SPELL_AURA_DUMMY, 1, 1, SELF);
    }

    private void spell(int id, int effect, int aura, int school, int amount, int target) {
        spells.catalog.putTemplate(id, effect, aura, school, 0, amount, amount, 40f, 0, 0, 0, effect == AURA ? 20_000 : 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        spells.rules.auraTargets.put(id, new AuraTargets.Row(0, 0, 0, new int[] {effect, 0, 0},
                new int[] {target, 0, 0}, new int[3]));
    }

    private void family(int id, int family, long flags) {
        if (spells.catalog.info(id) == null) {
            spell(id, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 8, 10, FOE);
        }
        spells.rules.put(id, new SpellRules.Row(family, flags, 0, 1f, 0f, 0, 0));
    }

    private void blow(int spell, Unit target) {
        SpellInfo sp = spells.catalog.info(spell);
        spells.rules.procs.fire(spells, map, target == p ? Procs.help(spells, p, p, sp, 10, 10, false, false)
                : Procs.harm(spells, p, target, sp, 10, 0, false, false), now);
    }

    private void struck(int school) {
        spell(BOLT, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, school, 10, FOE);
        spells.rules.procs.fire(spells, map, Procs.harm(spells, foe, p, spells.catalog.info(BOLT), 10, 0, false, false), now);
    }

    private void use(int spell, Unit target) {
        spell(spell, SpellEngine.EFFECT_DUMMY, 0, 1, 0, target == p ? SELF : FOE);
        p.spells.add(spell);
        WowBuffer at = new WowBuffer(16);
        at.putU32(SpellCastTargets.UNIT);
        at.putPackedGuid(target.guid);
        now += 2_000;
        assertTrue(spells.cast(p, map, now, spell, 1, at, (op, payload) -> { }));
    }
}
