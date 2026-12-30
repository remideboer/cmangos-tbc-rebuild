package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Guid;
import org.tbc.common.WowBuffer;
import org.tbc.world.companion.CompanionBehavior;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.content.GameObjectTemplate;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PetHandler;
import org.tbc.world.spell.AreaTargets;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.SpellEngine;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-625 to 632: totems, traps and weapon enchants of a companion. */
class CompanionToolsTest extends NpcScriptFixture {
    private static final int STONESKIN = 73_301;
    private static final int STRENGTH = 73_302;
    private static final int SEARING = 73_303;
    private static final int ELEMENTAL = 73_304;
    private static final int RECALL = 73_305;
    private static final int TRAP = 73_306;
    private static final int FLAMETONGUE = 73_307;
    private static final int WINDFURY_TOTEM = 73_308;
    private static final int IMP = 73_309;
    private static final int ROCKBITER = 25485;
    private static final int SKIN_AURA = 73_401;
    private static final int STRENGTH_AURA = 73_402;
    private static final int FIRE_BOLT = 73_403;
    private static final int BLAST = 73_404;
    private static final int HAND_AURA = 73_405;
    private static final int HAND = 73_406;
    private static final int ROCKBITER_ENCHANT = 36502;
    private static final int EARTH = 81;
    private static final int FIRE = 63;
    private static final int AIR = 83;
    private static final int LASTS_MS = 20_000;
    private static final int COST = 50;
    private static final int MANA = 1_000;
    private static final int ENCHANT = 2634;
    private static final int STONE = 2633;
    private static final int GUST = 2639;
    private static final int SECONDS = 60;
    private static final int SELF = 1;
    private static final int FOE = 6;
    private static final int GROUP = 20;
    private static final int AROUND = 22;
    private static final int THERE = 15;
    private static final int TRAP_OBJECT = 80_900;
    private static final int TRAP_YARDS = 5;
    private static final int SWORD = 99_601;
    private static final int DAGGER = 99_602;
    private static final int PARTY = SpellEngine.EFFECT_APPLY_AREA_AURA_PARTY;

    private Creature foe;
    private Creature body;
    private Player snap;

    @BeforeEach
    void spells() {
        totem(STONESKIN, 73_501, EARTH, 0, SKIN_AURA);
        totem(STRENGTH, 73_502, EARTH, 0, STRENGTH_AURA);
        totem(SEARING, 73_503, FIRE, 0, FIRE_BOLT);
        totem(ELEMENTAL, 73_504, FIRE, 1_200_000, FIRE_BOLT);
        totem(WINDFURY_TOTEM, 73_505, AIR, 0, HAND_AURA);
        put(SKIN_AURA, PARTY, AuraEngine.SPELL_AURA_MOD_RESISTANCE, 50, 0, 0, 0, 1, SELF);
        put(STRENGTH_AURA, PARTY, AuraEngine.SPELL_AURA_MOD_RESISTANCE, 30, 0, 0, 0, 1, SELF);
        world.spells.rules.area.putPartyAura(SKIN_AURA, 20f);
        world.spells.rules.area.putPartyAura(STRENGTH_AURA, 20f);
        put(FIRE_BOLT, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 10, 2_200, 0, 0, 0, FOE);
        put(BLAST, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 200, 0, 0, 0, 0, AROUND);
        put(HAND_AURA, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_PERIODIC_TRIGGER_SPELL, 1, 0, 5_000, HAND, 0, SELF);
        put(HAND, SpellEngine.EFFECT_ENCHANT_HELD_ITEM, 0, 0, 0, 0, 0, GUST, GROUP);
        area(BLAST, AROUND, THERE);
        area(HAND, GROUP, 0);
        cast(RECALL, SpellEngine.EFFECT_DESTROY_ALL_TOTEMS, 25, 0, 0, 0);
        cast(TRAP, SpellEngine.EFFECT_SUMMON_OBJECT_SLOT1, 0, TRAP_OBJECT, 30_000, LASTS_MS);
        cast(FLAMETONGUE, SpellEngine.EFFECT_ENCHANT_ITEM_TEMPORARY, SECONDS, ENCHANT, 0, 0);
        cast(ROCKBITER, 0, 0, 0, 0, 0);
        cast(ROCKBITER_ENCHANT, SpellEngine.EFFECT_ENCHANT_ITEM_TEMPORARY, SECONDS, STONE, 0, 0);
        cast(IMP, SpellEngine.EFFECT_SUMMON_PET, 0, 416, 0, 0);
        int[] data = new int[24];
        data[0] = 12;
        data[2] = TRAP_YARDS;
        data[3] = BLAST;
        data[4] = 1;
        data[7] = 2;
        world.objectMgr.gameObjects.put(TRAP_OBJECT, new GameObjectTemplate(TRAP_OBJECT, 6, 1, "Trap", "", "", "", data, 1f));
        foe = npc(MONSTER, 3);
        foe.setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME, 600_000);
    }

    /** TP-SL34-625 */
    @Test
    void anOrderedTotemStandsBesideTheCompanionAndHelpsTheGroup() {
        summon(STONESKIN, 0, false);
        int mine = p.getInt(UpdateFields.UNIT_FIELD_RESISTANCES);
        int own = body.getInt(UpdateFields.UNIT_FIELD_RESISTANCES);
        float looks = body.o;
        click(STONESKIN, foe.guid);
        fight(1_000);
        assertEquals(1, casts(body, STONESKIN));
        Creature totem = totems().get(0);
        assertTrue(totem.distance2d(body) < 3f);
        assertTrue(client.session().hasSeen(totem.guid));
        assertEquals(looks, body.o, 0.01f, "it does not turn for it");
        assertEquals(MANA - COST, client.valuesField(body.guid, UpdateFields.UNIT_FIELD_POWER1));
        assertEquals(mine + 50, p.getInt(UpdateFields.UNIT_FIELD_RESISTANCES));
        assertEquals(own + 50, body.getInt(UpdateFields.UNIT_FIELD_RESISTANCES));
        assertFalse(client.saw(Opcodes.SMSG_TOTEM_CREATED), "the buttons are those of the player");
        world.companions.dismiss(world, p);
        run(200);
        assertEquals(List.of(), totems());
        assertEquals(mine, p.getInt(UpdateFields.UNIT_FIELD_RESISTANCES));
    }

    /** TP-SL34-626 */
    @Test
    void byItselfItKeepsOneTotemOfAnElementUpWhileItFights() {
        summon(STONESKIN, STRENGTH, true);
        map.remove(foe);
        fight(3_000);
        assertEquals(List.of(), totems(), "not without a fight");
        map.add(foe);
        p.pet.victim = foe.guid;
        fight(6_000);
        assertEquals(1, casts(body, STONESKIN));
        assertEquals(0, casts(body, STRENGTH), "both are of the earth");
        fight(LASTS_MS);
        assertEquals(2, casts(body, STONESKIN), "the first one is gone");
        assertEquals(1, totems().size());
        Creature left = totems().get(0);
        left.relocate(body.x + 40, body.y, body.z, 0f);
        fight(2_000);
        assertEquals(3, casts(body, STONESKIN), "too far away to help");
        assertFalse(totems().contains(left));
    }

    /** TP-SL34-627 */
    @Test
    void whatASearingTotemKillsIsForThePlayerAndAnElementalWaitsForAnOrder() {
        summon(ELEMENTAL, SEARING, true);
        fight(4_500);
        assertEquals(0, casts(body, ELEMENTAL));
        assertEquals(1, casts(body, SEARING));
        assertTrue(foe.health() < HEALTH);
        foe.setHealth(1);
        int xp = p.experience.xp;
        fight(3_000);
        assertFalse(foe.alive());
        assertTrue(p.experience.xp > xp);
        click(ELEMENTAL, 0);
        fight(1_000);
        assertEquals(1, casts(body, ELEMENTAL));
    }

    /** TP-SL34-628 */
    @Test
    void totemicCallGivesBackAPartOfTheMana() {
        summon(STONESKIN, RECALL, false);
        click(STONESKIN, 0);
        fight(2_000);
        assertEquals(1, totems().size());
        int left = body.getInt(UpdateFields.UNIT_FIELD_POWER1);
        click(RECALL, 0);
        world.advanceMs(100);
        CompanionBehavior.tick(world, p, 100);
        assertEquals(List.of(), totems());
        assertEquals(left - COST + COST / 4, body.getInt(UpdateFields.UNIT_FIELD_POWER1));
    }

    /** TP-SL34-629 */
    @Test
    void aTrapOfTheCompanionGoesOffUnderTheEnemy() {
        summon(TRAP, 0, true);
        body.relocate(foe.x - 20, foe.y, foe.z, 0f);
        p.pet.victim = 0;
        fight(2_000);
        assertEquals(0, casts(body, TRAP), "nobody to catch");
        body.relocate(foe.x - 2, foe.y, foe.z, 0f);
        p.pet.victim = foe.guid;
        fight(1_000);
        assertEquals(1, casts(body, TRAP));
        GameObject trap = map.gameObjects.values().stream().filter(o -> o.entry == TRAP_OBJECT).findFirst().orElseThrow();
        assertEquals(HEALTH, foe.health(), "armed after two seconds in a fight");
        fight(2_000);
        assertEquals(HEALTH - 200, foe.health());
        assertEquals(1, casts(body, BLAST));
        assertTrue(foe.threatManager.threatOf(body) >= 200);
        assertEquals(0, foe.threatManager.threatOf(p), 0.1f);
        assertFalse(map.gameObjects.containsKey(trap.guid));
        foe.setHealth(1);
        int xp = p.experience.xp;
        fight(32_000);
        assertFalse(foe.alive());
        assertTrue(p.experience.xp > xp);
    }

    /** TP-SL34-630 */
    @Test
    void theCompanionKeepsAnEnchantOnBothWeapons() {
        summon(FLAMETONGUE, 0, true);
        assertEquals(0, casts(body, FLAMETONGUE), "no weapon");
        click(FLAMETONGUE, 0);
        assertEquals(0x1B, client.payload(Opcodes.SMSG_PET_CAST_FAILED)[4]);
        Item main = wear(Player.EQUIPMENT_SLOT_MAINHAND, SWORD);
        Item off = wear(Player.EQUIPMENT_SLOT_OFFHAND, DAGGER);
        p.pet.victim = 0;
        client.clear();
        fight(1_000);
        assertEquals(ENCHANT, main.tempEnchant);
        assertEquals(0, off.tempEnchant);
        fight(6_000);
        assertEquals(ENCHANT, off.tempEnchant);
        assertEquals(2, casts(body, FLAMETONGUE), "and then no more");
        assertFalse(client.saw(Opcodes.SMSG_ITEM_ENCHANT_TIME_UPDATE), "the weapon of another character");
        click(FLAMETONGUE, 0);
        fight(1_000);
        assertTrue(main.tempEnchantUntilMs > off.tempEnchantUntilMs, "an order renews the one that ends first");
        p.pet.actionBar[3] = 0;
        world.advanceMs(SECONDS * 1_000L);
        fight(100);
        assertEquals(0, main.tempEnchant);
        assertEquals(0, off.tempEnchant);
    }

    /** TP-SL34-631 */
    @Test
    void rockbiterMakesItsBlowsHeavierForAsLongAsItLasts() {
        ItemTemplate heavier = new ItemTemplate();
        heavier.dmgMin[0] = 40;
        world.spells.rules.enchants.putGear(STONE, heavier);
        summon(ROCKBITER, 0, false);
        wear(Player.EQUIPMENT_SLOT_MAINHAND, SWORD);
        fight(200);
        float before = body.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE);
        click(ROCKBITER, foe.guid);
        fight(1_000);
        assertEquals(before + 40, body.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE), 0.1f);
        world.advanceMs(SECONDS * 1_000L);
        fight(200);
        assertEquals(before, body.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE), 0.1f);
    }

    /** TP-SL34-632 */
    @Test
    void aWindfuryTotemOfThePlayerReachesTheCompanionAndACompanionHasNoPet() {
        summon(IMP, 0, true);
        Item main = wear(Player.EQUIPMENT_SLOT_MAINHAND, SWORD);
        p.spells.add(WINDFURY_TOTEM);
        p.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, MANA);
        p.setInt(UpdateFields.UNIT_FIELD_POWER1, MANA);
        client.castSpell(world, WINDFURY_TOTEM, 1, p.guid);
        fight(5_500);
        assertEquals(GUST, main.tempEnchant);
        click(IMP, 0);
        assertEquals(0x06, client.payload(Opcodes.SMSG_PET_CAST_FAILED)[4]);
        fight(2_000);
        assertEquals(0, casts(body, IMP));
    }

    private List<Creature> totems() {
        return map.creatures.values().stream().filter(c -> c.totem).toList();
    }

    private void fight(int ms) {
        for (int t = 0; t < ms; t += 100) {
            run(100);
            CompanionBehavior.tick(world, p, 100);
        }
    }

    private void click(int spell, long target) {
        client.clear();
        WowBuffer b = new WowBuffer(20);
        b.putU64(p.pet.guid);
        b.putU32(spell | PetHandler.ACT_ENABLED << 24);
        b.putU64(target);
        client.handle(world, Opcodes.CMSG_PET_ACTION, b.array());
    }

    private void summon(int first, int second, boolean byItself) {
        Player alt = world.characters.create(client.session().account().id(), "Helper", 1, Player.CLASS_SHAMAN, 0, 1, 1, 1,
                1, 0, world.objectMgr);
        alt.items.values().removeIf(i -> i.bag == 0 && i.slot >= Player.EQUIPMENT_SLOT_MAINHAND
                && i.slot <= Player.EQUIPMENT_SLOT_OFFHAND);
        int slot = 0;
        for (int spell : Stream.of(first, second).filter(s -> s != 0).toList()) {
            alt.spells.add(spell);
            alt.actionButtons[slot++] = spell;
        }
        world.characters.save(alt);
        world.companions.summon(world, p, "Helper");
        ready();
        for (int i = 3; i < 7; i++) {
            int spell = p.pet.actionBar[i] & 0xFFFFFF;
            p.pet.actionBar[i] = spell == 0 ? 0 : spell | (byItself ? PetHandler.ACT_ENABLED : 0x81) << 24;
        }
    }

    private void ready() {
        body = p.companion.worldBody();
        snap = p.companion.snapshot();
        body.relocate(foe.x - 2, foe.y, foe.z, 0f);
        for (Unit u : new Unit[] {body, snap}) {
            u.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, MANA);
            u.setInt(UpdateFields.UNIT_FIELD_POWER1, MANA);
        }
        body.meleeCooldownMs = 600_000;
        p.pet.victim = foe.guid;
        client.clear();
    }

    private Item wear(int slot, int entry) {
        ItemTemplate t = new ItemTemplate();
        t.entry = entry;
        t.itemClass = Player.ITEM_CLASS_WEAPON;
        t.inventoryType = 13;
        t.subClass = 7;
        t.delay = 2_000;
        t.dmgMin[0] = 10;
        t.dmgMax[0] = 10;
        world.objectMgr.items.put(entry, t);
        Item item = new Item(world.nextItemGuid(), entry);
        item.slot = slot;
        item.itemClass = t.itemClass;
        item.subClass = t.subClass;
        item.delay = t.delay;
        snap.items.put(Guid.low(item.guid), item);
        snap.gearStale = true;
        return item;
    }

    private void totem(int spell, int entry, int property, int recoveryMs, int... casts) {
        world.objectMgr.creatures.put(entry, new CreatureTemplate(entry, "Totem " + spell, 1, 35, 200, 1, 0, "", "", 0));
        world.spells.catalog.putTemplate(spell, SpellEngine.EFFECT_SUMMON, 0, 8, COST, 5, 5, 0f, 0, 0, recoveryMs, LASTS_MS,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, entry, 0, 0, 0, 0, 0, 0);
        world.spells.rules.summons.bind(spell, entry, property);
        world.spells.rules.totems.put(entry, casts);
    }

    private void cast(int spell, int effect, int amount, int misc, int recoveryMs, int lastsMs) {
        world.spells.catalog.putTemplate(spell, effect, 0, 8, COST, amount, amount, 0f, 0, 0, recoveryMs, lastsMs,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, misc, 0, 0, 0, 0, 0, 0);
    }

    private void put(int id, int effect, int aura, int amount, int castMs, int everyMs, int trigger, int misc, int target) {
        world.spells.catalog.putTemplate(id, effect, aura, 4, 0, amount, amount, 20f, castMs, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, trigger, misc, 0, 0, everyMs, 0, 0, 0);
        world.spells.rules.auraTargets.put(id, new AuraTargets.Row(0, 0, 0, new int[] {effect, 0, 0},
                new int[] {target, 0, 0}, new int[] {target == AROUND ? THERE : 0, 0, 0}));
    }

    private void area(int id, int a, int b) {
        world.spells.rules.area.put(id, new AreaTargets.Row(new int[] {a, 0, 0}, new int[] {b, 0, 0},
                new float[] {10f, 0f, 0f}, new int[3], new float[] {1f, 1f, 1f}, 0, false, false));
    }
}
