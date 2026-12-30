package org.tbc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Item;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.DeathHandler;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.SpellEngine;

/** TP-SL34-808 (D-58): a dead player casts nothing and pays nothing, except for what is meant for the dead. */
class DeadCasterTest extends NpcScriptFixture {
    private static final int HEAL = 99_808;
    private static final int POTION = 70_808;
    private static final int WHILE_DEAD = 0x0080_0000;
    private static final int CASTER_DEAD = 0x15;
    private static final int YOU_ARE_DEAD = 38;
    private static final int COST = 30;

    @BeforeEach
    void learn() {
        world.spells.catalog.putTemplate(HEAL, SpellEngine.EFFECT_HEAL, 0, 1, COST, 50, 50, 100f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        p.spells.add(HEAL);
        p.setInt(UpdateFields.UNIT_FIELD_BYTES_0, p.getInt(UpdateFields.UNIT_FIELD_BYTES_0) & 0x00FF_FFFF);
        p.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 100);
        p.setInt(UpdateFields.UNIT_FIELD_POWER1, 100);
    }

    private void die(boolean released) {
        DeathHandler.killPlayer(client.session(), world);
        if (released) {
            client.handle(world, Opcodes.CMSG_REPOP_REQUEST, new byte[0]);
        }
        p.setInt(UpdateFields.UNIT_FIELD_POWER1, 100);
        client.clear();
    }

    private int mana() {
        return p.getInt(UpdateFields.UNIT_FIELD_POWER1);
    }

    /** TP-SL34-808 */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void theDeadShouldBeRefusedAndKeepTheirMana(boolean released) {
        die(released);
        int health = p.health();
        client.castSpell(world, HEAL, 1, p.guid);
        assertEquals(CASTER_DEAD, client.payload(Opcodes.SMSG_CAST_RESULT)[4] & 0xFF);
        assertFalse(client.saw(Opcodes.SMSG_SPELL_START) || client.saw(Opcodes.SMSG_SPELL_GO));
        assertEquals(100, mana());
        assertEquals(health, p.health());
    }

    /** TP-SL34-808 */
    @Test
    void theSameSpellShouldWorkAgainAfterTheResurrection() {
        die(true);
        DeathHandler.reviveAtEntrance(client.session(), world);
        p.setInt(UpdateFields.UNIT_FIELD_POWER1, 100);
        client.clear();
        client.castSpell(world, HEAL, 1, p.guid);
        assertTrue(client.saw(Opcodes.SMSG_SPELL_GO));
        assertEquals(100 - COST, mana());
    }

    /** TP-SL34-808: Use Soulstone, Reincarnation. */
    @Test
    void aSpellForTheDeadShouldStillWork() {
        world.spells.rules.auraTargets.put(HEAL, new AuraTargets.Row(WHILE_DEAD, 0, 0,
                new int[] {SpellEngine.EFFECT_HEAL, 0, 0}, new int[] {1, 0, 0}, new int[3]));
        die(false);
        client.castSpell(world, HEAL, 1, p.guid);
        assertTrue(client.saw(Opcodes.SMSG_SPELL_GO));
    }

    /** TP-SL34-808: Player::CanUseItem. */
    @Test
    void theDeadShouldNotDrinkAPotion() {
        ItemTemplate t = new ItemTemplate();
        t.entry = POTION;
        t.spellId[0] = HEAL;
        world.objectMgr.items.put(POTION, t);
        Item it = new Item(world.nextItemGuid(), POTION);
        it.slot = 23;
        p.items.put((int) it.guid, it);
        die(false);
        WowBuffer b = new WowBuffer(48);
        b.putU8(255);
        b.putU8(it.slot);
        b.putU8(0);
        b.putU8(1);
        b.putU64(UpdateBuilder.itemGuid(it));
        b.putU32(0);
        client.handle(world, Opcodes.CMSG_USE_ITEM, b.array());
        assertEquals(YOU_ARE_DEAD, client.payload(Opcodes.SMSG_INVENTORY_CHANGE_FAILURE)[0] & 0xFF);
        assertFalse(client.saw(Opcodes.SMSG_SPELL_GO));
        assertTrue(p.items.containsValue(it));
        assertFalse(p.alive());
    }

    /** TP-SL34-808: a Heroic Strike that waited for the next swing dies with the warrior. */
    @Test
    void aWaitingStrikeShouldNotSurviveDeath() {
        p.nextSwing.queueNextMeleeSpell(HEAL, 1, 10);
        DeathHandler.killPlayer(client.session(), world);
        client.clear();
        run(100);
        assertEquals(SpellEngine.SPELL_FAILED_INTERRUPTED, client.payload(Opcodes.SMSG_CAST_RESULT)[4] & 0xFF);
        assertFalse(p.nextSwing.hasNextMeleeSpellQueued());
    }
}
