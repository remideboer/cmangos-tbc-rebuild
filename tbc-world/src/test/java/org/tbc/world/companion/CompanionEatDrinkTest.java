package org.tbc.world.companion;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.Content;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PacketSink;
import org.tbc.world.session.WorldSession;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.Account;
import org.tbc.world.world.AuraPulseService;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-COMP-022 — out of combat, a companion eats or drinks from its own bags.
 */
class CompanionEatDrinkTest {
    private static final Account ACC =
            new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    private static final int STACK = 5;

    @BeforeEach
    void resetConfig() {
        CompanionConfig.reset();
    }

    @AfterEach
    void reset() {
        CompanionConfig.reset();
    }

    @Test
    void tpComp022WhenHealthBelowFortyShouldEatAndRestore() {
        Party party = party(Player.CLASS_MAGE);
        Item jerky = bag(party, Content.ITEM_TOUGH_JERKY, 0, Player.INVENTORY_SLOT_ITEM_START, STACK);
        setPools(party, 1_000, 300, 1_000, 1_000);
        party.snap.dirty = false;
        CompanionBehavior.tick(party.world, party.owner, 50);
        assertEquals(STACK - 1, jerky.count);
        assertTrue(party.snap.dirty);
        assertTrue(party.body.posture.isSitState());
        assertTrue(hasSpell(party.body, SpellEngine.SPELL_FOOD));
        int afterBite = party.body.health();
        party.world.advanceMs(SpellEngine.FOOD_AMPLITUDE_MS);
        AuraPulseService.pulseCompanions(party.owner, party.world.nowMs(), party.world.spells, party.world::map);
        CompanionBehavior.tick(party.world, party.owner, 50);
        assertTrue(party.body.health() > afterBite);
        assertEquals(party.body.health(), party.snap.health());
        assertEquals(STACK - 1, jerky.count);
    }

    @Test
    void tpComp022WhenManaBelowTwentyFiveShouldDrinkAndRestore() {
        Party party = party(Player.CLASS_MAGE);
        Item water = bag(party, Content.ITEM_REFRESHING_SPRING_WATER, 0, Player.INVENTORY_SLOT_ITEM_START, STACK);
        setPools(party, 1_000, 1_000, 1_000, 100);
        CompanionBehavior.tick(party.world, party.owner, 50);
        assertEquals(STACK - 1, water.count);
        assertTrue(party.body.posture.isSitState());
        assertTrue(hasSpell(party.body, SpellEngine.SPELL_DRINK));
        int afterSip = party.body.power();
        party.world.advanceMs(SpellEngine.FOOD_AMPLITUDE_MS);
        AuraPulseService.pulseCompanions(party.owner, party.world.nowMs(), party.world.spells, party.world::map);
        CompanionBehavior.tick(party.world, party.owner, 50);
        assertTrue(party.body.power() > afterSip);
        assertEquals(party.body.power(), party.snap.power());
        assertEquals(STACK - 1, water.count);
    }

    @Test
    void tpComp022WhenHealthAndManaAreBothLowShouldEatAndDrink() {
        Party party = party(Player.CLASS_MAGE);
        Item jerky = bag(party, Content.ITEM_TOUGH_JERKY, 0, Player.INVENTORY_SLOT_ITEM_START, STACK);
        Item water = bag(party, Content.ITEM_REFRESHING_SPRING_WATER, 0, Player.INVENTORY_SLOT_ITEM_START + 1, STACK);
        setPools(party, 1_000, 300, 1_000, 100);
        CompanionBehavior.tick(party.world, party.owner, 50);
        assertEquals(STACK - 1, jerky.count);
        assertEquals(STACK - 1, water.count);
        assertTrue(hasSpell(party.body, SpellEngine.SPELL_FOOD));
        assertTrue(hasSpell(party.body, SpellEngine.SPELL_DRINK));
    }

    @Test
    void tpComp022WhenHealthAndManaAreHalfShouldNotConsume() {
        Party party = party(Player.CLASS_MAGE);
        Item jerky = bag(party, Content.ITEM_TOUGH_JERKY, 0, Player.INVENTORY_SLOT_ITEM_START, STACK);
        Item water = bag(party, Content.ITEM_REFRESHING_SPRING_WATER, 0, Player.INVENTORY_SLOT_ITEM_START + 1, STACK);
        setPools(party, 1_000, 500, 1_000, 500);
        CompanionBehavior.tick(party.world, party.owner, 50);
        assertEquals(STACK, jerky.count);
        assertEquals(STACK, water.count);
        assertTrue(party.body.posture.isStanding());
    }

    @Test
    void tpComp022WhenBagIsEmptyShouldStayStanding() {
        Party party = party(Player.CLASS_MAGE);
        setPools(party, 1_000, 300, 1_000, 100);
        CompanionBehavior.tick(party.world, party.owner, 50);
        assertTrue(party.body.posture.isStanding());
        assertFalse(hasSpell(party.body, SpellEngine.SPELL_FOOD));
        assertFalse(hasSpell(party.body, SpellEngine.SPELL_DRINK));
    }

    @Test
    void tpComp022WhenInCombatShouldNotEat() {
        Party party = party(Player.CLASS_MAGE);
        Item jerky = bag(party, Content.ITEM_TOUGH_JERKY, 0, Player.INVENTORY_SLOT_ITEM_START, STACK);
        setPools(party, 1_000, 300, 1_000, 1_000);
        engage(party);
        CompanionBehavior.tick(party.world, party.owner, 50);
        assertEquals(STACK, jerky.count);
        assertFalse(party.body.posture.isSitState());
    }

    @Test
    void tpComp022WhenFoodBuffIsUpShouldNotConsumeAnother() {
        Party party = party(Player.CLASS_MAGE);
        Item jerky = bag(party, Content.ITEM_TOUGH_JERKY, 0, Player.INVENTORY_SLOT_ITEM_START, STACK);
        setPools(party, 1_000, 300, 1_000, 1_000);
        CompanionBehavior.tick(party.world, party.owner, 50);
        assertEquals(STACK - 1, jerky.count);
        CompanionBehavior.tick(party.world, party.owner, 50);
        assertEquals(STACK - 1, jerky.count);
    }

    @Test
    void tpComp022WhenWarriorShouldNotDrink() {
        Party party = party(Player.CLASS_WARRIOR);
        Item water = bag(party, Content.ITEM_REFRESHING_SPRING_WATER, 0, Player.INVENTORY_SLOT_ITEM_START, STACK);
        setPools(party, 1_000, 1_000, 1_000, 100);
        int bytes0 = party.body.getInt(UpdateFields.UNIT_FIELD_BYTES_0);
        party.body.setInt(UpdateFields.UNIT_FIELD_BYTES_0,
                (bytes0 & 0x00FFFFFF) | (Unit.POWER_MANA << 24));
        CompanionBehavior.tick(party.world, party.owner, 50);
        assertEquals(STACK, water.count);
        assertFalse(hasSpell(party.body, SpellEngine.SPELL_DRINK));
    }

    @Test
    void tpComp022WhenFoodIsInEquippedBagShouldConsumeIt() {
        Party party = party(Player.CLASS_MAGE);
        Item pouch = bag(party, 5576, 0, Player.INVENTORY_SLOT_BAG_START, 1);
        pouch.containerSlots = 6;
        Item jerky = bag(party, Content.ITEM_TOUGH_JERKY, Player.INVENTORY_SLOT_BAG_START, 0, 1);
        setPools(party, 1_000, 300, 1_000, 1_000);
        CompanionBehavior.tick(party.world, party.owner, 50);
        assertNull(party.snap.itemAt(Player.INVENTORY_SLOT_BAG_START, 0));
        assertTrue(party.body.posture.isSitState());
        assertTrue(jerky.count == 0);
    }

    @Test
    void tpComp022WhenFoodIsInBankShouldNotConsume() {
        Party party = party(Player.CLASS_MAGE);
        Item jerky = bag(party, Content.ITEM_TOUGH_JERKY, 0, Player.BANK_SLOT_ITEM_START, STACK);
        setPools(party, 1_000, 300, 1_000, 1_000);
        CompanionBehavior.tick(party.world, party.owner, 50);
        assertEquals(STACK, jerky.count);
        assertTrue(party.body.posture.isStanding());
    }

    @Test
    void tpComp022WhenFoodRequiresHigherLevelShouldSkip() {
        Party party = party(Player.CLASS_MAGE);
        Item jerky = bag(party, Content.ITEM_TOUGH_JERKY, 0, Player.INVENTORY_SLOT_ITEM_START, STACK);
        setPools(party, 1_000, 300, 1_000, 1_000);
        ItemTemplate tpl = party.world.objectMgr.item(Content.ITEM_TOUGH_JERKY);
        int previous = tpl.requiredLevel;
        tpl.requiredLevel = 80;
        try {
            CompanionBehavior.tick(party.world, party.owner, 50);
            assertEquals(STACK, jerky.count);
            assertTrue(party.body.posture.isStanding());
        } finally {
            tpl.requiredLevel = previous;
        }
    }

    @Test
    void tpComp022WhenCombatStartsWhileEatingShouldStand() {
        Party party = party(Player.CLASS_MAGE);
        Item jerky = bag(party, Content.ITEM_TOUGH_JERKY, 0, Player.INVENTORY_SLOT_ITEM_START, STACK);
        setPools(party, 1_000, 300, 1_000, 1_000);
        CompanionBehavior.tick(party.world, party.owner, 50);
        assertTrue(party.body.posture.isSitState());
        assertEquals(STACK - 1, jerky.count);
        engage(party);
        CompanionBehavior.tick(party.world, party.owner, 50);
        assertTrue(party.body.posture.isStanding());
        assertFalse(hasSpell(party.body, SpellEngine.SPELL_FOOD));
        assertEquals(STACK - 1, jerky.count);
    }

    private static Party party(int clazz) {
        World world = World.inMemory();
        world.advanceMs(1);
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Alt", 1, clazz, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.companions.summon(world, owner, "Alt");
        return new Party(world, owner, owner.companion.snapshot(), owner.companion.worldBody());
    }

    private static void setPools(Party party, int maxHp, int hp, int maxMana, int mana) {
        party.body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, maxHp);
        party.snap.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, maxHp);
        party.body.setHealth(hp);
        party.body.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, maxMana);
        party.snap.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, maxMana);
        party.body.setInt(UpdateFields.UNIT_FIELD_POWER1, mana);
        party.snap.setInt(UpdateFields.UNIT_FIELD_POWER1, mana);
    }

    private static Item bag(Party party, int entry, int bag, int slot, int count) {
        Item it = new Item(party.world.nextItemGuid(), entry);
        it.bag = bag;
        it.slot = slot;
        it.count = count;
        it.ownerGuid = Guid.low(party.snap.guid);
        party.snap.items.put(Guid.low(it.guid), it);
        return it;
    }

    private static void engage(Party party) {
        Creature mob = new Creature();
        mob.guid = 0xF130000000000099L;
        mob.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 500);
        mob.setHealth(500);
        mob.mapId = party.owner.mapId;
        mob.x = party.owner.x;
        mob.y = party.owner.y;
        mob.z = party.owner.z;
        party.body.x = party.owner.x;
        party.body.y = party.owner.y;
        party.body.z = party.owner.z;
        party.world.map(party.owner.mapId, party.owner.instanceId).creatures.put(mob.guid, mob);
        party.owner.victim = mob.guid;
    }

    private static boolean hasSpell(Unit unit, int spellId) {
        for (Unit.Aura aura : unit.auras) {
            if (aura.spellId() == spellId) {
                return true;
            }
        }
        return false;
    }

    private static Sink login(World world, String name) {
        Sink sink = new Sink();
        WorldSession session = new WorldSession(sink, ACC.id());
        session.injectAccount(ACC);
        Player created = world.characters.create(ACC.id(), name, 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        WowBuffer login = new WowBuffer(8);
        login.putU64(created.guid);
        session.handle(world, Opcodes.CMSG_PLAYER_LOGIN, login.array());
        sink.session = session;
        return sink;
    }

    private static final class Party {
        final World world;
        final Player owner;
        final Player snap;
        final Creature body;

        Party(World world, Player owner, Player snap, Creature body) {
            this.world = world;
            this.owner = owner;
            this.snap = snap;
            this.body = body;
        }
    }

    private static final class Sink implements PacketSink {
        final List<Integer> ops = new ArrayList<>();
        final Map<Integer, byte[]> last = new HashMap<>();
        WorldSession session;

        @Override
        public void send(int opcode, byte[] payload) {
            ops.add(opcode);
            last.put(opcode, payload);
        }

        @Override
        public void close() {
        }
    }
}
