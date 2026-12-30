package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.DeathHandler;
import org.tbc.bdd.WowClientDouble;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.Rebirth;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.World;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-509 to 513: a dead player gets up by a Soulstone, an Ankh, a card, or the spell of another player. */
class RebirthTest extends NpcScriptFixture {
    private static final int STONED = 27239;
    private static final int USE_STONE = 27240;
    private static final int REINCARNATION = 20608;
    private static final int ANKH_REBIRTH = 21169;
    private static final int ANKH = 17030;
    private static final int NETHER = 23701;
    private static final int NETHER_REBIRTH = 23700;
    private static final int RAISE = 25435;
    private static final int FULL = 1_000;

    @BeforeEach
    void spells() {
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, FULL);
        p.setHealth(FULL);
        p.powerType = Player.POWER_MANA;
        p.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 4 * FULL);
        rebirth(USE_STONE, -300, 330);
        rebirth(ANKH_REBIRTH, 20, 0);
        rebirth(NETHER_REBIRTH, 20, 20);
        world.spells.reagents.put(ANKH_REBIRTH, ANKH, 1);
        world.spells.categories.put(ANKH_REBIRTH, 1161, 3_600_000);
        world.spells.catalog.putTemplate(STONED, SpellEngine.EFFECT_APPLY_AURA, 4, 32, 0, 0, 0, 0f, 0, 0, 0,
                1_800_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.rules.auraTargets.put(STONED, new AuraTargets.Row(0, 0x100, 0, new int[] {6, 0, 0}, new int[] {57, 0, 0},
                new int[3]));
    }

    /** TP-SL34-509 */
    @Test
    void aSoulstoneOffersTheButtonBeforeTheDeathAndGivesItsHealthAndMana() {
        assertEquals(0, offered());
        hold(STONED);
        client.clear();
        assertEquals(USE_STONE, offered());
        assertEquals(USE_STONE, client.valuesField(p.guid, UpdateFields.PLAYER_SELF_RES_SPELL), "the client knows it before the death");
        die();
        assertFalse(p.hasAura(STONED));
        assertEquals(USE_STONE, offered(), "death took the buff, not the button");
        assertTrue(p.deathTimerEndsAtMs > 0);

        selfRes();
        assertTrue(p.alive());
        assertFalse(p.ghost);
        assertEquals(300, p.health());
        assertEquals(330, p.power());
        assertEquals(0, p.deathTimerEndsAtMs, "no graveyard afterwards");
        assertEquals(300, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_HEALTH));
        assertEquals(0, offered(), "one stone, one life");
    }

    /** TP-SL34-510 */
    @Test
    void reincarnationCostsAnAnkhAndWaitsAnHour() {
        p.spells.add(REINCARNATION);
        assertEquals(0, offered(), "no Ankh");
        Item ankhs = ankhs(2);
        assertEquals(ANKH_REBIRTH, offered());
        die();
        selfRes();
        assertEquals(200, p.health());
        assertEquals(800, p.power());
        assertEquals(1, ankhs.count);
        assertEquals(0, offered(), "an hour of waiting");
        world.advanceMs(3_600_001);
        assertEquals(ANKH_REBIRTH, offered());
    }

    /** TP-SL34-511 */
    @Test
    void theCardHelpsOneDeathInTen() {
        hold(NETHER);
        assertEquals(0, offered(), "a roll of one hundred");
        p.netherHelps = true;
        assertEquals(NETHER_REBIRTH, offered());
        die();
        selfRes();
        assertEquals(200, p.health());
        hold(NETHER);
        assertEquals(0, offered(), "asked again for the next death");
    }

    /** TP-SL34-512 */
    @Test
    void anotherPlayerRaisesWhoStillLiesThere() {
        world.spells.catalog.putTemplate(RAISE, SpellEngine.EFFECT_RESURRECT_NEW, 0, 2, 0, 1_100, 1_100, 30f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1_150, 0, 0);
        WowClientDouble priest = priest();
        Player healer = priest.session().player();
        healer.spells.add(RAISE);
        priest.castSpell(world, RAISE, 1, p.guid);
        assertEquals(0x72, priest.payload(Opcodes.SMSG_CAST_RESULT)[4] & 0xFF, "the target is not dead");

        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 5 * FULL);
        die();
        client.clear();
        priest.castSpell(world, RAISE, 2, p.guid);
        assertEquals(healer.guid, WowClientDouble.u64le(client.payload(Opcodes.SMSG_RESURRECT_REQUEST), 0));

        answer(healer.guid, 0);
        assertFalse(p.alive());
        priest.castSpell(world, RAISE, 3, p.guid);
        answer(healer.guid, 1);
        assertTrue(p.alive());
        assertEquals(1_100, p.health());
        assertEquals(1_150, p.power());
        assertEquals(0, p.deathTimerEndsAtMs);
        assertEquals(healer.x, p.x, 0.1f, "next to the healer");
        assertNull(p.corpse);
    }

    /** TP-SL34-513 */
    @Test
    void theLivingCannotUseTheirStone() {
        hold(STONED);
        offered();
        p.setHealth(FULL / 2);
        selfRes();
        assertEquals(FULL / 2, p.health());
        assertTrue(p.hasAura(STONED));
        assertEquals(USE_STONE, offered());
    }

    private void rebirth(int id, int amount, int mana) {
        world.spells.catalog.putTemplate(id, SpellEngine.EFFECT_SELF_RESURRECT, 0, 1, 0, amount, amount, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, mana, 0, 0);
    }

    private void hold(int aura) {
        p.auras.add(new Unit.Aura(aura, 0, 1));
    }

    private Item ankhs(int count) {
        Item stack = new Item(world.nextItemGuid(), ANKH);
        stack.slot = Player.INVENTORY_SLOT_ITEM_START;
        stack.count = count;
        p.items.put((int) stack.guid, stack);
        return stack;
    }

    private WowClientDouble priest() {
        WowClientDouble other = enter(new World.Account(2, "OTHER", new byte[40], 3, 1, "Win", "x86"), "Healer", 1);
        other.session().player().relocate(p.x + 8, p.y, p.z, 0);
        return other;
    }

    private int offered() {
        Rebirth.foresee(world.spells, p, world.nowMs());
        return p.getInt(UpdateFields.PLAYER_SELF_RES_SPELL);
    }

    private void die() {
        p.setHealth(0);
        DeathHandler.killPlayer(client.session(), world);
    }

    private void selfRes() {
        client.clear();
        client.handle(world, Opcodes.CMSG_SELF_RES, new byte[0]);
    }

    private void answer(long caster, int accept) {
        WowBuffer out = new WowBuffer(9);
        out.putU64(caster);
        out.putU8(accept);
        client.handle(world, Opcodes.CMSG_RESURRECT_RESPONSE, out.array());
    }
}
