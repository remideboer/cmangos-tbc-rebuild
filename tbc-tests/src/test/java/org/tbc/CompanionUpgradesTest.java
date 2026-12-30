package org.tbc;

import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.Deviation;
import org.tbc.world.companion.CompanionPartyAddon;
import org.tbc.world.companion.role.CompanionRole;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.loot.AreaLoot;
import org.tbc.world.loot.LootSlot;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.TradeHandler;
import org.tbc.world.spell.ItemSets;
import org.tbc.world.spell.WeaponEnchants;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-1217 to 1231 and 1236: a companion puts on gear that is better for it, and bound gear goes to whom it helps most. */
class CompanionUpgradesTest extends CompanionBagsFixture {
    private static final int ONE_HAND = 13;
    private static final int TWO_HANDS = 17;
    private static final int SHIELD_TYPE = 14;
    private static final int TRINKET = 12;
    private static final int SWORD = 7;
    private static final int DAGGER = 15;
    private static final int TWO_HANDED_SWORD = 8;
    private static final int SHIELD = 6;
    private static final int PLATE = 4;
    private static final int MAIN = Player.EQUIPMENT_SLOT_MAINHAND;
    private static final int OFF = Player.EQUIPMENT_SLOT_OFFHAND;
    private static final int RANGED = Player.EQUIPMENT_SLOT_RANGED;
    private static final int PROC = 99_301;
    private static final int STAB = 99_302;
    private static final int PLATE_SKILL = 1 << PLATE;

    /** TP-SL34-1217: by trade, the way that gear reaches a companion by hand. */
    @Test
    void betterGearFromATradeGoesOnAndShows() {
        summon(Player.CLASS_PALADIN);
        ItemTemplate old = chest("Old Vest", STRENGTH, 10);
        ItemTemplate better = chest("Better Vest", STRENGTH, 20);
        put(snap, old, 1, CHEST_SLOT);
        run(100);
        int health = body.maxHealth();
        better.statType[1] = STAMINA;
        better.statValue[1] = 10;
        trade(better);
        assertEquals(better.entry, worn(CHEST_SLOT));
        assertEquals(1, carried(snap, old), "the old one is in the bag");
        assertEquals(1, told("Helper puts on Better Vest."));
        assertEquals(health + 100, body.maxHealth(), "it fights with the stamina");
        List<byte[]> looks = packets(Opcodes.SMSG_MIRRORIMAGE_DATA);
        assertEquals(1, looks.size());
        assertEquals(better.displayId, chestOf(looks.get(0)), "the player sees the new vest");
    }

    /** TP-SL34-1236: the add-on sends this when the player drops something on the companion or its portrait. */
    @Test
    void betterGearDroppedOnTheCompanionGoesOn() {
        summon(Player.CLASS_PALADIN);
        ItemTemplate old = chest("Old Vest", STRENGTH, 10);
        ItemTemplate better = chest("Better Vest", STRENGTH, 20);
        put(snap, old, 1, CHEST_SLOT);
        Item it = have(p, better, 1);
        CompanionPartyAddon.handleInbound(client.session(), world, "CompanionBar\tenable");
        body.relocate(p.x + 1, p.y, p.z, 0f);
        CompanionPartyAddon.handleInbound(client.session(), world, "CompanionBar\tGive;1;0;" + it.slot + ";0");
        run(500);
        assertEquals(0, carried(p, better));
        assertEquals(better.entry, worn(CHEST_SLOT));
        assertEquals(1, told("Helper puts on Better Vest."));
    }

    /** TP-SL34-1218 */
    @Test
    void whatIsHardlyBetterStaysInTheBag() {
        summon(Player.CLASS_PALADIN);
        ItemTemplate old = chest("Old Vest", STRENGTH, 100);
        ItemTemplate same = chest("Same Vest", STRENGTH, 109);
        ItemTemplate spirit = chest("Spirit Vest", 6, 500);
        put(snap, old, 1, CHEST_SLOT);
        trade(same);
        trade(spirit);
        assertEquals(old.entry, worn(CHEST_SLOT));
        assertEquals(1, carried(snap, same));
        assertEquals(1, carried(snap, spirit), "no use to who fights with weapons");
    }

    /** TP-SL34-1219 */
    @Test
    void anEmptyPlaceIsAlwaysFilled() {
        summon(Player.CLASS_PALADIN);
        ItemTemplate spirit = chest("Spirit Vest", 6, 1);
        trade(spirit);
        assertEquals(spirit.entry, worn(CHEST_SLOT));
    }

    /** TP-SL34-1220: the button Wear upgrades of the add-on. */
    @Test
    void whatBindsWaitsForThePlayer() {
        summon(Player.CLASS_PALADIN);
        ItemTemplate old = chest("Old Vest", STRENGTH, 10);
        ItemTemplate binds = chest("Binding Vest", STRENGTH, 50);
        binds.bonding = 2;
        put(snap, old, 1, CHEST_SLOT);
        trade(binds);
        assertEquals(old.entry, worn(CHEST_SLOT));
        assertEquals(1, told("could use Binding Vest"));
        run(5_000);
        assertEquals(1, told("could use Binding Vest"), "says so once");
        button();
        assertEquals(binds.entry, worn(CHEST_SLOT));
        assertTrue(snap.itemAt(0, CHEST_SLOT).soulbound);
        client.clear();
        button();
        assertEquals(1, told("nothing better"));
    }

    /** TP-SL34-1221: with free equipment it still only takes what its class wears well. */
    @Test
    void whatItNeverLearnedStaysInTheBag() {
        summon(Player.CLASS_PRIEST);
        snap.addArmorProficiency(1 << 1);
        ItemTemplate plate = gear("Plate", Player.ITEM_CLASS_ARMOR, PLATE, CHEST, t -> t.armor = 5_000);
        trade(plate);
        assertEquals(0, worn(CHEST_SLOT));
        snap.addArmorProficiency(PLATE_SKILL);
        button();
        assertEquals(plate.entry, worn(CHEST_SLOT));
    }

    /** TP-SL34-1222 */
    @Test
    void aTwoHanderCountsAgainstBothHands() {
        summon(Player.CLASS_PALADIN);
        ItemTemplate sword = weapon("Sword", SWORD, ONE_HAND, 20);
        ItemTemplate shield = shield("Shield", 50);
        ItemTemplate small = weapon("Small Claymore", TWO_HANDED_SWORD, TWO_HANDS, 22);
        ItemTemplate great = weapon("Great Claymore", TWO_HANDED_SWORD, TWO_HANDS, 60);
        put(snap, sword, 1, MAIN);
        put(snap, shield, 1, OFF);
        trade(small);
        assertEquals(sword.entry, worn(MAIN));
        trade(great);
        assertEquals(great.entry, worn(MAIN));
        assertEquals(0, worn(OFF));
        assertEquals(1, carried(snap, shield));
        assertEquals(great.displayId, body.getInt(UpdateFields.UNIT_VIRTUAL_ITEM_SLOT_DISPLAY));
        trade(shield("Other Shield", 500));
        assertEquals(0, worn(OFF), "both hands are full");
    }

    /** TP-SL34-1223 */
    @Test
    void aTankKeepsItsShield() {
        summon(Player.CLASS_PALADIN);
        world.companions.setRole(p, 0, CompanionRole.TANK);
        ItemTemplate sword = weapon("Sword", SWORD, ONE_HAND, 20);
        ItemTemplate shield = shield("Shield", 50);
        put(snap, sword, 1, MAIN);
        put(snap, shield, 1, OFF);
        trade(weapon("Great Claymore", TWO_HANDED_SWORD, TWO_HANDS, 600));
        assertEquals(sword.entry, worn(MAIN));
        assertEquals(shield.entry, worn(OFF));
    }

    /** TP-SL34-1224: Backstab needs its dagger. */
    @Test
    void itKeepsTheWeaponThatItsBarNeeds() {
        summon(Player.CLASS_ROGUE);
        world.spells.rules.weapons.put(STAB, 1 << DAGGER);
        p.companion.pet().actionBar[3] = STAB | 0x81 << 24;
        ItemTemplate dagger = weapon("Dagger", DAGGER, ONE_HAND, 20);
        put(snap, dagger, 1, MAIN);
        trade(weapon("Sword", SWORD, 21, 60));
        assertEquals(dagger.entry, worn(MAIN));
        p.companion.pet().actionBar[3] = 0;
        button();
        assertTrue(dagger.entry != worn(MAIN));
    }

    /** TP-SL34-1225 */
    @Test
    void whatNoWeightCanCountIsNotReplaced() {
        summon(Player.CLASS_PALADIN);
        ItemTemplate better = chest("Better Vest", STRENGTH, 500);
        ItemTemplate chance = chest("Chance Vest", STRENGTH, 1);
        chance.spellId[0] = PROC;
        chance.spellTrigger[0] = 2;
        Item worn = put(snap, chance, 1, CHEST_SLOT);
        trade(better);
        assertEquals(chance.entry, worn(CHEST_SLOT));

        ItemTemplate piece = chest("Set Vest", STRENGTH, 1);
        piece.itemSet = 900;
        world.spells.rules.sets.put(900, new ItemSets.Set(0, 0, List.of(new ItemSets.Bonus(PROC, 1))));
        snap.items.values().remove(worn);
        worn = put(snap, piece, 1, CHEST_SLOT);
        button();
        assertEquals(piece.entry, worn(CHEST_SLOT));

        ItemTemplate plain = chest("Plain Vest", STRENGTH, 1);
        world.spells.rules.enchants.put(901, new WeaponEnchants.Proc(PROC, 5));
        snap.items.values().remove(worn);
        worn = put(snap, plain, 1, CHEST_SLOT);
        worn.enchant = 901;
        button();
        assertEquals(plain.entry, worn(CHEST_SLOT));
        worn.enchant = 0;
        button();
        assertEquals(better.entry, worn(CHEST_SLOT));

        ItemTemplate trinket = gear("Trinket", Player.ITEM_CLASS_ARMOR, 0, TRINKET, t -> { });
        ItemTemplate rich = gear("Rich Trinket", Player.ITEM_CLASS_ARMOR, 0, TRINKET, t -> t.armor = 9_000);
        put(snap, trinket, 1, 12);
        put(snap, trinket, 1, 13);
        trade(rich);
        assertEquals(1, carried(snap, rich));
        assertEquals(trinket.entry, worn(12));
        assertEquals(trinket.entry, worn(13));
    }

    /** TP-SL34-1226 */
    @Test
    void aHunterOnlyTakesAGunWithBulletsInItsBags() {
        summon(Player.CLASS_HUNTER);
        ItemTemplate bow = weapon("Bow", 2, 15, 10);
        ItemTemplate gun = weapon("Gun", 3, 26, 100);
        put(snap, bow, 1, RANGED);
        trade(gun);
        assertEquals(bow.entry, worn(RANGED));
        ItemTemplate bullets = template("Bullets", 6, 3);
        bullets.stackable = 200;
        have(snap, bullets, 200);
        button();
        assertEquals(gun.entry, worn(RANGED));
        assertEquals(bullets.entry, snap.getInt(UpdateFields.PLAYER_AMMO_ID));
    }

    /** TP-SL34-1227 */
    @Test
    void duringAFightItWaits() {
        summon(Player.CLASS_PALADIN);
        Creature foe = npc(MONSTER, 3);
        foe.setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME, 600_000);
        hit(foe);
        run(300);
        ItemTemplate vest = chest("Vest", STRENGTH, 10);
        trade(vest);
        assertEquals(0, worn(CHEST_SLOT));
        button();
        assertEquals(0, worn(CHEST_SLOT));
        assertEquals(1, told("can't change gear now"));
    }

    /** TP-SL34-1228 */
    @Test
    void withTheSettingOffNothingChanges() {
        Deviation.COMPANION_UPGRADES.set(false);
        summon(Player.CLASS_PALADIN);
        trade(chest("Vest", STRENGTH, 10));
        assertEquals(0, worn(CHEST_SLOT));
    }

    /** TP-SL34-1229: whoever's turn it is. */
    @Test
    void boundGearOnACorpseGoesToWhomItHelpsMost() {
        summon(Player.CLASS_PRIEST);
        world.companions.setRole(p, 0, CompanionRole.HEALER);
        ItemTemplate cloth = chest("Robe of Thought", INTELLECT, 30);
        cloth.bonding = 1;
        put(p, chest("Cuirass", STRENGTH, 100), 1, CHEST_SLOT);
        Creature corpse = corpse(cloth);
        AreaLoot.tick(world, p, AreaLoot.INTERVAL_MS);
        assertEquals(0, carried(p, cloth));
        assertEquals(1, carried(snap, cloth));
        assertFalse(corpse.lootable);
        run(200);
        assertEquals(cloth.entry, worn(CHEST_SLOT));
    }

    /** TP-SL34-1230 */
    @Test
    void whatHelpsThePlayerMostStaysOnTheCorpse() {
        summon(Player.CLASS_PRIEST);
        ItemTemplate mail = chest("Vest of Force", STRENGTH, 80);
        mail.bonding = 1;
        Creature corpse = corpse(mail);
        for (int i = 0; i < 4; i++) {
            AreaLoot.tick(world, p, AreaLoot.INTERVAL_MS);
        }
        assertEquals(0, carried(p, mail));
        assertEquals(0, carried(snap, mail));
        assertTrue(corpse.lootable);
        assertEquals(1, told("Vest of Force is an upgrade for you"));
    }

    /** TP-SL34-1231: what helps nobody goes by turns, as before. */
    @Test
    void boundGearThatHelpsNobodyGoesByTurns() {
        summon(Player.CLASS_PRIEST);
        ItemTemplate vest = chest("Good Vest", STAMINA, 100);
        put(p, vest, 1, CHEST_SLOT);
        put(snap, vest, 1, CHEST_SLOT);
        ItemTemplate junk = chest("Poor Vest", STAMINA, 1);
        junk.bonding = 1;
        corpse(junk);
        AreaLoot.tick(world, p, AreaLoot.INTERVAL_MS);
        assertEquals(1, carried(p, junk));
    }

    private Creature corpse(ItemTemplate t) {
        Creature c = npc(MONSTER, 3);
        c.setHealth(0);
        c.lootable = true;
        c.taggedBy = p.guid;
        c.lootItems.add(new LootSlot(0, t.entry, 1, 0));
        return c;
    }

    /** From the bag of the player, through the trade window of the add-on. */
    private void trade(ItemTemplate t) {
        Item it = have(p, t, 1);
        CompanionPartyAddon.handleInbound(client.session(), world, "CompanionBar\tenable");
        body.relocate(p.x + 1, p.y, p.z, 0f);
        TradeHandler.openCompanionTrade(client.session(), world, 0);
        assertTrue(TradeHandler.setOwnerTradeItem(client.session(), 0, it.slot, 0));
        CompanionPartyAddon.handleInbound(client.session(), world, "CompanionBar\tTradeAccept");
        assertEquals(1, carried(snap, t));
        run(300);
    }

    private void button() {
        CompanionPartyAddon.handleInbound(client.session(), world, "CompanionBar\tenable");
        CompanionPartyAddon.handleInbound(client.session(), world, "CompanionBar\tWearUpgrades;1");
        run(100);
    }

    private ItemTemplate weapon(String name, int subClass, int type, int damage) {
        return gear(name, Player.ITEM_CLASS_WEAPON, subClass, type, t -> {
            t.dmgMin[0] = damage;
            t.dmgMax[0] = damage;
            t.delay = 2_000;
        });
    }

    private ItemTemplate shield(String name, int armor) {
        return gear(name, Player.ITEM_CLASS_ARMOR, SHIELD, SHIELD_TYPE, t -> t.armor = armor);
    }

    /** SMSG_MIRRORIMAGE_DATA: guid, display, race, gender, five parts of the face, guild, then head, shoulders, shirt, chest. */
    private static int chestOf(byte[] look) {
        WowBuffer in = new WowBuffer(look);
        in.getU64();
        in.getU32();
        for (int i = 0; i < 7; i++) {
            in.getU8();
        }
        for (int i = 0; i < 4; i++) {
            in.getU32();
        }
        return in.getU32();
    }
}
