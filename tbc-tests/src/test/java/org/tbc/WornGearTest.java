package org.tbc;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tbc.common.Conf;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.Content;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.content.WeaponSkills;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.DeathHandler;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellRules;
import org.tbc.world.world.Account;
import org.tbc.world.world.CreatureCasts;
import org.tbc.world.world.World;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-193 to 196: what the weapon in the hand is worth, how fighting trains and wears it, and what broken gear does. */
class WornGearTest extends NpcScriptFixture {
    private static final int WEAPON = 70_010;
    private static final int CHEST = 70_011;
    private static final int STRIKE = 70_511;
    private static final int PLAIN = 70_512;
    private static final int BONUS = 5;
    private static final int COMBAT_RANGE = 2;
    private static final int CHEST_SLOT = 4;
    private static final int DAGGER = 15;
    private static final int SWORD = 7;
    private static final int GREATSWORD = 8;
    private static final int ONE_HAND = 13;
    private static final int TWO_HAND = 17;
    private static final int SHIELD = 14;
    private static final int POWER = 1_400;
    private static final int BLOWS = 6_000;

    /** With 1400 attack power every second of weapon speed is worth 100 damage. */
    @Test
    void anInstantAttackCountsAttackPowerByTheKindOfWeapon() {
        abilities();
        Creature foe = target();
        wield(DAGGER, ONE_HAND, 2_600);
        assertEquals(10 + 170 + BONUS, struck(foe, STRIKE));
        wield(SWORD, ONE_HAND, 1_500);
        assertEquals(10 + 240 + BONUS, struck(foe, STRIKE));
        assertEquals(10 + 150 + BONUS, struck(foe, PLAIN), "an ability without that effect uses the real speed");
        wield(GREATSWORD, TWO_HAND, 3_800);
        assertEquals(10 + 330 + BONUS, struck(foe, STRIKE));
        assertEquals(10 + 380 + BONUS, struck(foe, PLAIN));
    }

    @Test
    void anAbilityTrainsTheWeaponAndTheOneItHitsTheDefense() {
        abilities();
        Creature foe = target();
        wield(SWORD, ONE_HAND, 2_000);
        p.skills.learnSkill(WeaponSkills.SKILL_SWORDS, 1, 50, 0);
        p.skills.learnSkill(WeaponSkills.SKILL_DEFENSE, 1, 50, 0);
        struck(foe, STRIKE);
        assertEquals(2, shown(WeaponSkills.SKILL_SWORDS));
        assertEquals(1, p.skills.skillValue(WeaponSkills.SKILL_DEFENSE));
        client.clear();
        new CreatureCasts(world, map).cast(foe, p, STRIKE);
        assertEquals(2, shown(WeaponSkills.SKILL_DEFENSE));

        foe.creatureType = Creature.CREATURE_TYPE_CRITTER;
        struck(foe, STRIKE);
        world.meleeHit(p, foe);
        assertEquals(2, p.skills.skillValue(WeaponSkills.SKILL_SWORDS), "a rabbit teaches nothing");
    }

    @Test
    void brokenGearGivesNothingUntilItIsRepaired() {
        int armor = p.getInt(UpdateFields.UNIT_FIELD_RESISTANCES);
        Item weapon = wield(SWORD, ONE_HAND, 1_500);
        Item chest = wear(armorPiece(5, 300, 40), CHEST_SLOT);
        assertEquals(armor + 300, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_RESISTANCES));
        int strength = p.getInt(UpdateFields.UNIT_FIELD_STAT0);
        client.clear();

        p.durability.durabilityPointsLoss(chest, 100);
        p.durability.durabilityPointsLoss(weapon, 99);
        run(100);
        assertEquals(armor, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_RESISTANCES));
        assertEquals(strength - 40, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_STAT0));
        assertEquals(1_500, p.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME), "one point left is enough");

        p.durability.durabilityPointsLoss(weapon, 1);
        run(100);
        assertEquals(2_000, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_BASEATTACKTIME), "bare hands");
        assertEquals(WeaponSkills.SKILL_UNARMED, p.skills.weaponSkillIdForAttack(0));

        p.setMoney(1_000_000);
        repairAll();
        run(100);
        assertEquals(1_500, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_BASEATTACKTIME));
        assertEquals(armor + 300, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_RESISTANCES));
        assertEquals(strength, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_STAT0));
    }

    @Test
    void aBrokenOffhandNeitherStrikesNorBlocks() {
        wield(SWORD, ONE_HAND, 1_500);
        Item off = wear(weapon(SWORD, ONE_HAND, 1_500), Player.EQUIPMENT_SLOT_OFFHAND);
        assertTrue(p.hasOffhandWeapon());
        p.durability.durabilityPointsLoss(off, 100);
        run(100);
        assertFalse(p.hasOffhandWeapon());
        assertEquals(0f, p.getFloat(UpdateFields.UNIT_FIELD_MAXOFFHANDDAMAGE));

        Item shield = wear(armorPiece(SHIELD, 100, 0), Player.EQUIPMENT_SLOT_OFFHAND);
        p.setCanBlock(true);
        run(100);
        assertTrue(p.getFloat(UpdateFields.PLAYER_BLOCK_PERCENTAGE) > 0);
        p.durability.durabilityPointsLoss(shield, 100);
        run(100);
        assertEquals(0f, p.getFloat(UpdateFields.PLAYER_BLOCK_PERCENTAGE));
    }

    /** DurabilityLossChance.Damage: 0.5% for the one who hits and for the one who is hit, on one of the 19 slots. */
    @Test
    void fightingWearsTheGearOfBothSides(@TempDir Path dir) throws Exception {
        world = new World(Conf.load(Files.writeString(dir.resolve("world.conf"),
                "DurabilityLossChance.Damage = 100\n"), null), null, null, null);
        client = enter(new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86"), "Worn", 1);
        p = client.session().player();
        map = world.map(p.mapId, p.instanceId);
        Creature foe = target();
        p.items.clear();
        Item chest = wear(armorPiece(5, 300, 0), CHEST_SLOT);
        chest.maxDurability = BLOWS;
        chest.durability = BLOWS;
        client.clear();
        for (int i = 0; i < 400; i++) {
            foe.setHealth(HEALTH);
            world.meleeHit(p, foe);
        }
        foe.setFloat(UpdateFields.UNIT_FIELD_MINDAMAGE, 50);
        foe.setFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE, 50);
        int given = BLOWS - chest.durability;
        assertTrue(given > 3 && given < 45, "about one hit in 19 lands on the chest: " + given);
        assertEquals(chest.durability, client.valuesField(UpdateBuilder.itemGuid(chest),
                UpdateFields.ITEM_FIELD_DURABILITY));
        for (int i = 0; i < 400; i++) {
            p.setHealth(p.maxHealth());
            world.creatureMeleeHit(foe, p);
        }
        assertTrue(BLOWS - chest.durability > given);
    }

    @Test
    void theSpiritHealerShowsAQuarterOfTheMaximumLost() {
        Item weapon = wield(SWORD, ONE_HAND, 1_500);
        p.durability.durabilityPointsLoss(weapon, 50);
        client.clear();
        DeathHandler.spiritHealer(client.session(), world);
        assertEquals(25, client.valuesField(UpdateBuilder.itemGuid(weapon), UpdateFields.ITEM_FIELD_DURABILITY));
    }

    private void repairAll() {
        Creature smith = npc(35, 2);
        smith.npcFlags |= Content.UNIT_NPC_FLAG_REPAIR;
        WowBuffer b = new WowBuffer(17);
        b.putU64(smith.guid);
        b.putU64(0);
        b.putU8(0);
        client.handle(world, Opcodes.CMSG_REPAIR_ITEM, b.array());
    }

    private int shown(int skill) {
        for (int i = 0; i < 127; i++) {
            int field = UpdateFields.PLAYER_SKILL_INFO_1_1 + i * 3;
            if ((p.getInt(field) & 0xFFFF) == skill) {
                return client.valuesField(p.guid, field + 1) & 0xFFFF;
            }
        }
        return 0;
    }

    private Creature target() {
        Creature foe = npc(MONSTER, 3);
        foe.setInt(UpdateFields.UNIT_FIELD_RESISTANCES, 0);
        return foe;
    }

    private int struck(Creature foe, int spell) {
        foe.setHealth(HEALTH);
        client.castSpell(world, spell, 1, foe.guid);
        return HEALTH - foe.health();
    }

    private void abilities() {
        ability(STRIKE, SpellEngine.EFFECT_NORMALIZED_WEAPON_DMG);
        ability(PLAIN, SpellEngine.EFFECT_WEAPON_DAMAGE);
    }

    private void ability(int id, int effect) {
        world.spells.catalog.putTemplate(id, effect, 0, 1, 0, BONUS, BONUS, 5f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.rules.putAbility(id, new SpellRules.Ability(true, 0, 0, 0, 0, COMBAT_RANGE, 0, false));
        p.spells.add(id);
    }

    private Item wield(int subClass, int inventoryType, int delay) {
        Item item = wear(weapon(subClass, inventoryType, delay), Player.EQUIPMENT_SLOT_MAINHAND);
        p.weaponPower.modifyAttackPowerAuraBonus(POWER - (int) p.totalAttackPowerValue());
        return item;
    }

    private static ItemTemplate weapon(int subClass, int inventoryType, int delay) {
        ItemTemplate t = new ItemTemplate();
        t.entry = WEAPON;
        t.itemClass = Player.ITEM_CLASS_WEAPON;
        t.subClass = subClass;
        t.inventoryType = inventoryType;
        t.delay = delay;
        t.dmgMin[0] = 10;
        t.dmgMax[0] = 10;
        t.maxDurability = 100;
        t.itemLevel = 2;
        t.quality = 1;
        return t;
    }

    private static ItemTemplate armorPiece(int inventoryType, int armor, int strength) {
        ItemTemplate t = new ItemTemplate();
        t.entry = CHEST;
        t.itemClass = Player.ITEM_CLASS_ARMOR;
        t.subClass = inventoryType == SHIELD ? 6 : 1;
        t.inventoryType = inventoryType;
        t.armor = armor;
        t.statType[0] = 4;
        t.statValue[0] = strength;
        t.maxDurability = 100;
        t.itemLevel = 2;
        t.quality = 1;
        return t;
    }

    private Item wear(ItemTemplate t, int slot) {
        world.objectMgr.items.put(t.entry, t);
        p.items.values().removeIf(i -> i.bag == 0 && i.slot == slot);
        Item item = new Item(world.nextItemGuid(), t.entry);
        item.slot = slot;
        item.durability = t.maxDurability;
        item.maxDurability = t.maxDurability;
        item.itemClass = t.itemClass;
        item.subClass = t.subClass;
        item.inventoryType = t.inventoryType;
        p.items.put(Guid.low(item.guid), item);
        p.gearStale = true;
        run(100);
        return item;
    }
}
