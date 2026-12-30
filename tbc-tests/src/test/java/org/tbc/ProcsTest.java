package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.AuraSlots;
import org.tbc.world.spell.ProcRules;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellRules;
import org.tbc.world.world.CreatureCasts;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-199 to 204: trinkets, buffs and talents answer a blow, a spell, a heal or a kill. */
class ProcsTest extends NpcScriptFixture {
    private static final int TRINKET = 70_030;
    private static final int SWORD = 70_031;
    private static final int TRINKET_SLOT_1 = 12;
    private static final int TRINKET_SLOT_2 = 13;
    private static final int LINE = 70_600;
    private static final int LINE_2 = 70_601;
    private static final int STRIKE = 70_610;
    private static final int MEND = 70_611;
    private static final int MANA = 70_612;
    private static final int POWER = 70_613;
    private static final int HEAL = 70_620;
    private static final int EARTH_SHIELD = 974;
    private static final int EARTH_HEAL = 379;
    private static final int FOE = 6;
    private static final int SELF = 1;
    private static final int FRIEND = 21;
    private static final int MAGE = 3;
    private static final int SHIELD = 6;
    private static final int SWORDS = 1 << 7;
    private static final ProcRules.Event NO_EVENT = ProcRules.Event.NONE;

    private Creature foe;

    @BeforeEach
    void target() {
        foe = npc(MONSTER, 3);
        foe.setInt(UpdateFields.UNIT_FIELD_RESISTANCES, 0);
        foe.setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME, 60_000);
        effect(STRIKE, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 77, FOE, 0);
        effect(MEND, SpellEngine.EFFECT_HEAL, 0, 55, SELF, 0);
        effect(MANA, SpellEngine.EFFECT_ENERGIZE, 0, 30, SELF, 0);
        effect(POWER, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_STAT, 40, SELF, 0);
        effect(BOLT, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 20, FOE, 0);
        effect(HEAL, SpellEngine.EFFECT_HEAL, 0, 100, FRIEND, 0);
        p.spells.add(BOLT);
        p.spells.add(HEAL);
    }

    @Test
    void aTrinketStrikesTheOneThatWasHit() {
        rule(LINE, ProcRules.DEAL_SWING, 100, STRIKE, NO_EVENT);
        world.meleeHit(p, foe);
        assertEquals(0, casts(STRIKE), "not worn yet");
        wear(TRINKET_SLOT_1, TRINKET, LINE);
        client.clear();
        world.meleeHit(p, foe);
        assertEquals(1, casts(STRIKE));
        assertEquals(77, damage(STRIKE));
        assertEquals(foe.health(), client.valuesField(foe.guid, UpdateFields.UNIT_FIELD_HEALTH));
    }

    @Test
    void aBrokenTrinketStaysQuiet() {
        rule(LINE, ProcRules.DEAL_SWING, 100, STRIKE, NO_EVENT);
        Item trinket = wear(TRINKET_SLOT_1, TRINKET, LINE);
        trinket.maxDurability = 50;
        trinket.durability = 50;
        p.durability.durabilityPointsLoss(trinket, 50);
        run(100);
        client.clear();
        world.meleeHit(p, foe);
        assertEquals(0, casts(STRIKE));
    }

    @Test
    void healthAndManaOfATrinketShowOnTheBars() {
        p.setHealth(1_000);
        p.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 500);
        p.setInt(UpdateFields.UNIT_FIELD_POWER1, 100);
        rule(LINE, ProcRules.DEAL_SWING, 100, MEND, NO_EVENT);
        rule(LINE_2, ProcRules.DEAL_SWING, 100, MANA, NO_EVENT);
        wear(TRINKET_SLOT_1, TRINKET, LINE);
        wear(TRINKET_SLOT_2, TRINKET + 5, LINE_2);
        client.clear();
        world.meleeHit(p, foe);
        assertTrue(client.saw(Opcodes.SMSG_SPELLHEALLOG));
        assertEquals(1_055, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_HEALTH));
        assertTrue(client.saw(Opcodes.SMSG_SPELLENERGIZELOG));
        assertEquals(130, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_POWER1));
        assertEquals(0, foe.auras.size());
    }

    @Test
    void theHiddenCooldownCountsBetweenTwoProcs() {
        rule(LINE, ProcRules.DEAL_SWING, 100, STRIKE, new ProcRules.Event(0, 0, new long[3], 0, 0, 0f, 0f, 45_000));
        wear(TRINKET_SLOT_1, TRINKET, LINE);
        client.clear();
        world.meleeHit(p, foe);
        world.meleeHit(p, foe);
        assertEquals(1, casts(STRIKE));
        world.advanceMs(45_000);
        world.meleeHit(p, foe);
        assertEquals(2, casts(STRIKE));
    }

    @Test
    void theChanceFollowsTheProcsPerMinuteAndTheSpeedOfTheWeapon() {
        p.auras.add(new org.tbc.world.entity.Unit.Aura(LINE, 0, 1));
        p.setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME, 2_000);
        rule(LINE, ProcRules.DEAL_SWING, 100, STRIKE, new ProcRules.Event(0, 0, new long[3], 0, 0, 20f, 0f, 0));
        world.meleeHit(p, foe);
        assertEquals(0, casts(STRIKE), "2 seconds at 20 a minute is two in three, and the roll is the highest");
        rule(LINE, ProcRules.DEAL_SWING, 1, STRIKE, new ProcRules.Event(0, 0, new long[3], 0, 0, 30f, 0f, 0));
        world.meleeHit(p, foe);
        assertEquals(1, casts(STRIKE));
    }

    @Test
    void whatWaitsForACriticalHitIgnoresAnOrdinaryOne() {
        p.auras.add(new org.tbc.world.entity.Unit.Aura(LINE, 0, 1));
        rule(LINE, ProcRules.DEAL_SWING, 100, STRIKE,
                new ProcRules.Event(0, 0, new long[3], 0, ProcRules.CRIT, 0f, 0f, 0));
        world.meleeHit(p, foe);
        assertEquals(0, casts(STRIKE));
    }

    /** TP-SL34-391 */
    @Test
    void theIconCountsDownTheChargesOfAShield() {
        effect(LINE, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_PROC_TRIGGER_SPELL, 0, SELF, 0);
        world.spells.rules.procRules.putSpent(rule(LINE, ProcRules.TAKE_SWING, 100, STRIKE, NO_EVENT, 3));
        p.spells.add(LINE);
        client.clear();
        client.castSpell(world, LINE, 1, p.guid);
        assertEquals(3, chargesOnIcon(LINE));
        world.engage(foe, p);
        for (int left = 2; left > 0; left--) {
            client.clear();
            world.creatureMeleeHit(foe, p);
            run(100);
            assertEquals(left, chargesOnIcon(LINE));
        }
        client.clear();
        client.castSpell(world, LINE, 1, p.guid);
        run(100);
        assertEquals(3, chargesOnIcon(LINE), "cast anew");
    }

    /** The field holds one less than the number on the icon. */
    private int chargesOnIcon(int spell) {
        int slot = AuraSlots.slotOf(p, spell);
        return (client.valuesField(p.guid, UpdateFields.UNIT_FIELD_AURAAPPLICATIONS + slot / 4) >>> slot % 4 * 8 & 0xFF) + 1;
    }

    /** TP-SL34-392 */
    @Test
    void earthShieldHealsWhoIsStruckOnceInThreeSeconds() {
        effect(EARTH_SHIELD, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_DUMMY, 150, FRIEND, 0);
        effect(EARTH_HEAL, SpellEngine.EFFECT_HEAL, 0, 1, SELF, 0);
        world.spells.rules.procRules.putSpent(new ProcRules.Rule(EARTH_SHIELD, "Earth Shield:11", 1, false,
                ProcRules.TAKE_SWING, 100, 6, 0, -1, 0,
                List.of(new ProcRules.Effect(SpellEngine.SPELL_AURA_DUMMY, 0, 150, 0L)),
                new ProcRules.Event(0, 0, new long[3], 0, 0, 0f, 0f, 3_000)));
        p.spells.add(EARTH_SHIELD);
        client.castSpell(world, EARTH_SHIELD, 1, p.guid);
        world.engage(foe, p);
        p.setHealth(1_000);
        client.clear();
        world.creatureMeleeHit(foe, p);
        world.creatureMeleeHit(foe, p);
        List<byte[]> heals = packets(Opcodes.SMSG_SPELLHEALLOG);
        assertEquals(1, heals.size(), "the second blow comes too soon");
        WowBuffer log = new WowBuffer(heals.getFirst());
        assertEquals(p.guid, log.getPackedGuid());
        assertEquals(p.guid, log.getPackedGuid());
        assertEquals(EARTH_HEAL, log.getU32());
        assertEquals(150, log.getU32());
        run(3_100);
        client.clear();
        world.creatureMeleeHit(foe, p);
        assertEquals(1, packets(Opcodes.SMSG_SPELLHEALLOG).size());
        run(100);
        assertEquals(4, chargesOnIcon(EARTH_SHIELD));
    }

    @Test
    void aShieldOfLightningStrikesBackThreeTimes() {
        effect(LINE, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_PROC_TRIGGER_SPELL, 0, SELF, 0);
        ProcRules.Rule shield = rule(LINE, ProcRules.TAKE_SWING, 100, STRIKE, NO_EVENT, 3);
        world.spells.rules.procRules.putSpent(shield);
        p.spells.add(LINE);
        client.castSpell(world, LINE, 1, p.guid);
        world.engage(foe, p);
        client.clear();
        for (int blow = 1; blow <= 3; blow++) {
            assertTrue(p.hasAura(LINE), "blow " + blow);
            world.creatureMeleeHit(foe, p);
            if (blow < 3) {
                run(100);
            }
            assertEquals(blow, casts(STRIKE));
        }
        world.creatureMeleeHit(foe, p);
        assertEquals(3, casts(STRIKE), "a second enemy strikes in the same step");
        run(100);
        assertFalse(p.hasAura(LINE), "used up");
        assertEquals(HEALTH - 3 * 77, foe.health());
        world.creatureMeleeHit(foe, p);
        assertEquals(3, casts(STRIKE));
    }

    @Test
    void anEnemyThatDiesOfTheAnswerIsAKill() {
        rule(LINE, ProcRules.TAKE_SWING, 100, STRIKE, NO_EVENT);
        p.auras.add(new org.tbc.world.entity.Unit.Aura(LINE, 0, 1));
        world.engage(foe, p);
        foe.setHealth(50);
        client.clear();
        world.creatureMeleeHit(foe, p);
        assertFalse(foe.alive());
        assertTrue(client.saw(Opcodes.SMSG_PARTYKILLLOG));
        run(200);
        assertFalse(p.inCombat);
    }

    @Test
    void onlyTheBestRankOfATalentCountsAndOnlyWithItsWeapon() {
        talent(LINE, 2, 100);
        talent(LINE_2, 1, 100);
        client.clear();
        world.meleeHit(p, foe);
        assertEquals(0, casts(STRIKE), "Sword Specialization without a sword");
        wear(Player.EQUIPMENT_SLOT_MAINHAND, SWORD, 0);
        client.clear();
        world.meleeHit(p, foe);
        assertEquals(1, casts(STRIKE));
    }

    @Test
    void redoubtAnswersABlowOnlyWithAShield() {
        world.spells.rules.procRules.put(new ProcRules.Rule(LINE, "Redoubt:0", 1, true, ProcRules.TAKE_SWING, 100, 0, 0,
                Player.ITEM_CLASS_ARMOR, 1 << SHIELD,
                List.of(new ProcRules.Effect(SpellEngine.SPELL_AURA_PROC_TRIGGER_SPELL, POWER, 0, 0L)), NO_EVENT));
        p.spells.add(LINE);
        world.creatureMeleeHit(foe, p);
        assertFalse(p.hasAura(POWER));
        Item shield = wear(Player.EQUIPMENT_SLOT_OFFHAND, TRINKET, 0);
        shield.subClass = SHIELD;
        world.objectMgr.items.get(TRINKET).subClass = SHIELD;
        world.creatureMeleeHit(foe, p);
        assertTrue(p.hasAura(POWER));
    }

    @Test
    void aSpellAndAHealSetOffTheirOwnTrinkets() {
        rule(LINE, ProcRules.DEAL_HARMFUL_SPELL, 100, POWER, NO_EVENT);
        rule(LINE_2, ProcRules.DEAL_HELPFUL_SPELL, 100, MEND, NO_EVENT);
        wear(TRINKET_SLOT_1, TRINKET, LINE);
        wear(TRINKET_SLOT_2, TRINKET + 5, LINE_2);
        p.setHealth(1_000);
        int strength = p.getInt(UpdateFields.UNIT_FIELD_STAT0);
        client.clear();
        client.castSpell(world, HEAL, 1, p.guid);
        assertEquals(1_155, p.health());
        assertFalse(p.hasAura(POWER));
        run(1_600);
        client.castSpell(world, BOLT, 1, foe.guid);
        run(100);
        assertTrue(p.hasAura(POWER), "it helps, so it lands on the caster");
        assertFalse(foe.hasAura(POWER));
        assertEquals(strength + 40, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_STAT0));
    }

    @Test
    void aTalentForOneSpellIgnoresTheOthers() {
        p.auras.add(new org.tbc.world.entity.Unit.Aura(LINE, 0, 1));
        world.spells.rules.put(BOLT, new SpellRules.Row(MAGE, 0x20L, 0, 1f, 0f, 1, 0));
        rule(LINE, ProcRules.DEAL_HARMFUL_SPELL, 100, STRIKE,
                new ProcRules.Event(0, MAGE, new long[] {0x10L, 0, 0}, 0, 0, 0f, 0f, 0));
        client.castSpell(world, BOLT, 1, foe.guid);
        assertEquals(0, casts(STRIKE));
        rule(LINE, ProcRules.DEAL_HARMFUL_SPELL, 100, STRIKE,
                new ProcRules.Event(0, MAGE, new long[] {0x20L, 0, 0}, 0, 0, 0f, 0f, 0));
        run(1_600);
        client.castSpell(world, BOLT, 1, foe.guid);
        assertEquals(1, casts(STRIKE));
    }

    @Test
    void aSpellOfAnEnemyIsAnsweredToo() {
        rule(LINE, ProcRules.TAKE_HARMFUL_SPELL, 100, STRIKE, NO_EVENT);
        p.auras.add(new org.tbc.world.entity.Unit.Aura(LINE, 0, 1));
        world.engage(foe, p);
        new CreatureCasts(world, map).cast(foe, p, BOLT);
        assertEquals(1, casts(STRIKE));
        assertEquals(HEALTH - 77, foe.health());
    }

    @Test
    void aKillThatIsWorthSomethingGivesMana() {
        p.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 500);
        p.setInt(UpdateFields.UNIT_FIELD_POWER1, 100);
        rule(LINE, ProcRules.KILL, 100, MANA, NO_EVENT);
        p.auras.add(new org.tbc.world.entity.Unit.Aura(LINE, 0, 1));
        foe.setHealth(1);
        p.level = 60;
        world.meleeHit(p, foe);
        assertEquals(0, casts(MANA), "a gray one");
        p.level = 1;
        Creature next = npc(MONSTER, 3);
        next.setHealth(1);
        world.meleeHit(p, next);
        assertEquals(1, casts(MANA));
    }

    @Test
    void aBuffWithTwoEffectsGivesBothForItsWholeTime() {
        world.spells.catalog.putTemplate(POWER, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_STAT, 1, 0, 40, 40, 100f,
                0, 0, 0, 10_000, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_STAT, 30, 30, 0, 0, 0, 0, 0, 0,
                0, 1, 0);
        world.spells.rules.auraTargets.put(POWER, new AuraTargets.Row(0, 0, 0, new int[] {
                SpellEngine.EFFECT_APPLY_AURA, SpellEngine.EFFECT_APPLY_AURA, 0}, new int[] {SELF, SELF, 0}, new int[3]));
        int strength = p.getInt(UpdateFields.UNIT_FIELD_STAT0);
        int agility = p.getInt(UpdateFields.UNIT_FIELD_STAT1);
        rule(LINE, ProcRules.DEAL_SWING, 100, POWER, NO_EVENT);
        wear(TRINKET_SLOT_1, TRINKET, LINE);
        world.meleeHit(p, foe);
        run(5_000);
        world.meleeHit(p, foe);
        rule(LINE, 0, 100, POWER, NO_EVENT);
        run(9_000);
        assertEquals(strength + 40, p.getInt(UpdateFields.UNIT_FIELD_STAT0));
        assertEquals(agility + 30, p.getInt(UpdateFields.UNIT_FIELD_STAT1));
        run(2_000);
        assertEquals(strength, p.getInt(UpdateFields.UNIT_FIELD_STAT0));
        assertEquals(agility, p.getInt(UpdateFields.UNIT_FIELD_STAT1));
    }

    private long casts(int spell) {
        return packets(Opcodes.SMSG_SPELL_GO).stream().map(WowBuffer::new).filter(b -> {
            b.getPackedGuid();
            return b.getPackedGuid() == p.guid && b.getU32() == spell;
        }).count();
    }

    private long damage(int spell) {
        return packets(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG).stream().map(WowBuffer::new).mapToLong(b -> {
            b.getPackedGuid();
            b.getPackedGuid();
            return b.getU32() == spell ? b.getU32() : 0;
        }).sum();
    }

    private ProcRules.Rule rule(int id, int flags, float chance, int casts, ProcRules.Event event) {
        return rule(id, flags, chance, casts, event, 0);
    }

    private ProcRules.Rule rule(int id, int flags, float chance, int casts, ProcRules.Event event, int charges) {
        ProcRules.Rule rule = new ProcRules.Rule(id, "line " + id + ":0", 0, false, flags, chance, charges, 0, -1, 0,
                List.of(new ProcRules.Effect(SpellEngine.SPELL_AURA_PROC_TRIGGER_SPELL, casts, 0, 0L)), event);
        world.spells.rules.procRules.put(rule);
        return rule;
    }

    private void talent(int id, int rank, float chance) {
        world.spells.rules.procRules.put(new ProcRules.Rule(id, "Sword Specialization:0", rank, true,
                ProcRules.DEAL_SWING, chance, 0, 0, Player.ITEM_CLASS_WEAPON, SWORDS,
                List.of(new ProcRules.Effect(SpellEngine.SPELL_AURA_PROC_TRIGGER_SPELL, STRIKE, 0, 0L)), NO_EVENT));
        p.spells.add(id);
    }

    private void effect(int id, int effect, int aura, int amount, int target, int misc) {
        world.spells.catalog.putTemplate(id, effect, aura, 1, 0, amount, amount, 100f, 0, 0, 0, 10_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, misc, 0, 0);
        world.spells.rules.auraTargets.put(id, new AuraTargets.Row(0, 0, 0, new int[] {effect, 0, 0},
                new int[] {target, 0, 0}, new int[3]));
    }

    private Item wear(int slot, int entry, int line) {
        ItemTemplate t = new ItemTemplate();
        t.entry = entry;
        boolean weapon = slot == Player.EQUIPMENT_SLOT_MAINHAND;
        t.itemClass = weapon ? Player.ITEM_CLASS_WEAPON : Player.ITEM_CLASS_ARMOR;
        t.inventoryType = weapon ? 13 : 12;
        t.subClass = weapon ? 7 : 0;
        t.delay = 2_000;
        t.dmgMin[0] = 10;
        t.dmgMax[0] = 10;
        t.spellId[0] = line;
        t.spellTrigger[0] = 1;
        world.objectMgr.items.put(entry, t);
        p.items.values().removeIf(i -> i.bag == 0 && i.slot == slot);
        Item item = new Item(world.nextItemGuid(), entry);
        item.slot = slot;
        item.itemClass = t.itemClass;
        item.subClass = t.subClass;
        p.items.put(Guid.low(item.guid), item);
        p.gearStale = true;
        run(100);
        return item;
    }
}
