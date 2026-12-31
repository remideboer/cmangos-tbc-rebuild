package org.tbc;

import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.Content;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.loot.AreaLoot;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.GuildBankHandler;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.SpellEngine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** TP-SL34-357 and 358 (D-39): the purse on the screen follows the money of the character. */
class PurseTest extends NpcScriptFixture {
    private static final int PICK_POCKET = 921;
    private static final int AN_ENEMY = 6;
    private static final int COPPER = 350;
    private static final int EMBLEM = 100_000;

    private int purse() {
        return client.valuesField(p.guid, UpdateFields.PLAYER_FIELD_COINAGE);
    }

    private Creature corpse(int copper) {
        Creature c = npc(MONSTER, 2);
        c.setHealth(0);
        c.lootable = true;
        c.lootGold = copper;
        c.taggedBy = p.guid;
        return c;
    }

    @Test
    void pickPocketShouldFillThePurse() {
        spell(PICK_POCKET, SpellEngine.EFFECT_PICKPOCKET, 0, 0);
        world.spells.rules.auraTargets.put(PICK_POCKET, new AuraTargets.Row(0, 0, 0,
                new int[] {SpellEngine.EFFECT_PICKPOCKET, 0, 0}, new int[] {AN_ENEMY, 0, 0}, new int[3]));
        p.spells.add(PICK_POCKET);
        Creature c = npc(MONSTER, 3);
        world.objectMgr.loot.pocketsOf.put(c.entry, 1);
        p.setMoney(5);
        client.castSpell(world, PICK_POCKET, 1, c.guid);
        c.pockets.gold = COPPER;
        client.lootMoney(world);
        assertEquals(5 + COPPER, purse());
    }

    @Test
    void moneyOfACorpseShouldFillThePurse() {
        p.setMoney(5);
        Creature c = corpse(COPPER);
        client.loot(world, c.guid);
        client.lootMoney(world);
        assertEquals(5 + COPPER, purse());

        Creature closed = corpse(COPPER);
        client.loot(world, closed.guid);
        client.lootRelease(world, closed.guid);
        assertEquals(5 + 2 * COPPER, purse(), "what is left goes along when the window closes");
    }

    @Test
    void moneyTheGroupPicksUpShouldFillThePurse() {
        Player alt = world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.characters.save(alt);
        world.companions.summon(world, p, "Alt");
        corpse(COPPER);
        corpse(COPPER);
        p.setMoney(5);
        client.clear();
        AreaLoot.tick(world, p, AreaLoot.INTERVAL_MS);
        assertEquals(5 + 2 * COPPER, purse(), "both corpses are the player's");
    }

    @Test
    void whatAGuildCostsShouldLeaveThePurse() {
        Creature registrar = place(Content.NPC_REBECCA_LAUGHLIN, 1);
        p.setMoney(Content.GUILD_CHARTER_COST + 7);
        client.petitionBuy(world, registrar.guid, "Plates", 1);
        assertEquals(7, purse());

        client.guildCreate(world, "Plates");
        p.setMoney(EMBLEM + GuildBankHandler.TAB_PRICE + 7);
        WowBuffer emblem = new WowBuffer(32);
        emblem.putU64(registrar.guid);
        for (int i = 0; i < 5; i++) {
            emblem.putU32(1);
        }
        client.handle(world, Opcodes.MSG_SAVE_GUILD_EMBLEM, emblem.array());
        assertEquals(GuildBankHandler.TAB_PRICE + 7, purse());
        client.handle(world, Opcodes.CMSG_GUILD_BANK_BUY_TAB, new byte[9]);
        assertEquals(7, purse());
    }

    /** TP-SL34-375: a tab costs what the client says, and nothing goes when the purse holds less. */
    @Test
    void tabOfTheGuildBankShouldCostItsPriceOrNothing() {
        client.guildCreate(world, "Plates");
        p.setMoney(GuildBankHandler.TAB_PRICE - 1);
        client.clear();
        buyTab(0);
        assertEquals(GuildBankHandler.TAB_PRICE - 1, p.money);
        assertFalse(client.saw(Opcodes.SMSG_GUILD_BANK_LIST));

        p.setMoney(1_000_000 + 2_500_000 + 7);
        buyTab(1);
        assertEquals(3_500_007, p.money, "the first tab comes first");
        buyTab(0);
        assertEquals(2_500_007, purse());
        byte[] bank = client.payload(Opcodes.SMSG_GUILD_BANK_LIST);
        assertEquals(1, bank[14], "one tab at once");
        buyTab(1);
        assertEquals(7, purse());
    }

    private void buyTab(int tab) {
        WowBuffer b = new WowBuffer(9);
        b.putU64(1);
        b.putU8(tab);
        client.handle(world, Opcodes.CMSG_GUILD_BANK_BUY_TAB, b.array());
    }
}
