package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Group;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AreaTargets;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.World;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-409 to 416: the totems of a shaman. */
class TotemTest extends NpcScriptFixture {
    private static final int FIRE = 63;
    private static final int EARTH = 81;
    private static final int WATER = 82;
    private static final int AIR = 83;
    private static final int LASTS_MS = 20_000;
    private static final int STONESKIN = 73_001;
    private static final int EARTHBIND = 73_002;
    private static final int STREAM = 73_003;
    private static final int MAGMA = 73_004;
    private static final int SEARING = 73_005;
    private static final int GROUNDING = 73_006;
    private static final int FLAME = 73_007;
    private static final int RECALL = 73_008;
    private static final int GROUNDING_TOTEM = 5925;
    private static final int SKIN_AURA = 73_101;
    private static final int BIND_AURA = 73_102;
    private static final int BIND = 73_103;
    private static final int HEAL_AURA = 73_104;
    private static final int MAGMA_AURA = 73_105;
    private static final int MAGMA_BLAST = 73_106;
    private static final int BOLT_OF_FIRE = 73_107;
    private static final int MAGNET = 73_108;
    private static final int FLAME_AURA = 73_109;
    private static final int FLAME_HAND = 73_110;
    private static final int ENCHANT = 124;
    private static final int PARTY = SpellEngine.EFFECT_APPLY_AREA_AURA_PARTY;
    private static final int AURA = SpellEngine.EFFECT_APPLY_AURA;
    private static final int TICK = AuraEngine.SPELL_AURA_PERIODIC_TRIGGER_SPELL;
    private static final int SELF = 1;
    private static final int ENEMY = 6;
    private static final int AROUND = 22;
    private static final int FOES = 15;
    private static final int GROUP = 20;
    private static final int FIRE_SCHOOL = 4;
    private static final int MISC_ARMOR = 1;

    @BeforeEach
    void spells() {
        totem(STONESKIN, 73_201, EARTH, SKIN_AURA);
        totem(EARTHBIND, 73_202, EARTH, BIND_AURA);
        totem(STREAM, 73_203, WATER, HEAL_AURA);
        totem(MAGMA, 73_204, FIRE, MAGMA_AURA);
        totem(SEARING, 73_205, FIRE, BOLT_OF_FIRE);
        totem(GROUNDING, GROUNDING_TOTEM, AIR, MAGNET);
        totem(FLAME, 73_207, FIRE, FLAME_AURA);
        put(SKIN_AURA, PARTY, AuraEngine.SPELL_AURA_MOD_RESISTANCE, 50, 0, 0, 0, MISC_ARMOR, SELF);
        put(HEAL_AURA, PARTY, AuraEngine.SPELL_AURA_PERIODIC_HEAL, 6, 0, 2_000, 0, 0, SELF);
        put(MAGNET, PARTY, AuraEngine.SPELL_AURA_SPELL_MAGNET, 1, 0, 0, 0, 0, SELF);
        for (int aura : new int[] {SKIN_AURA, HEAL_AURA, MAGNET}) {
            world.spells.rules.area.putPartyAura(aura, 20f);
        }
        put(BIND_AURA, AURA, TICK, 1, 0, 3_000, BIND, 0, SELF);
        put(MAGMA_AURA, AURA, TICK, 1, 0, 2_000, MAGMA_BLAST, 0, SELF);
        put(FLAME_AURA, AURA, TICK, 1, 0, 5_000, FLAME_HAND, 0, SELF);
        put(BIND, AURA, AuraEngine.SPELL_AURA_MOD_DECREASE_SPEED, -50, 0, 0, 0, 0, AROUND);
        put(MAGMA_BLAST, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 22, 0, 0, 0, 0, AROUND);
        put(BOLT_OF_FIRE, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 10, 2_200, 0, 0, 0, ENEMY);
        put(FLAME_HAND, SpellEngine.EFFECT_ENCHANT_HELD_ITEM, 0, 0, 0, 0, 0, ENCHANT, GROUP);
        area(BIND, AROUND, FOES);
        area(MAGMA_BLAST, AROUND, FOES);
        area(FLAME_HAND, GROUP, 0);
        put(RECALL, SpellEngine.EFFECT_DESTROY_ALL_TOTEMS, 0, 25, 0, 0, 0, 0, SELF);
        p.spells.add(RECALL);
    }

    private void totem(int spell, int entry, int property, int... casts) {
        world.objectMgr.creatures.put(entry, new CreatureTemplate(entry, "Totem " + spell, 1, 35, 200, 1, 0, "", "", 0));
        world.spells.catalog.putTemplate(spell, SpellEngine.EFFECT_SUMMON, 0, 8, 0, 5, 5, 0f, 0, 0, 0, LASTS_MS,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, entry, 0, 0, 0, 0, 0, 0);
        world.spells.rules.summons.bind(spell, entry, property);
        world.spells.rules.totems.put(entry, casts);
        p.spells.add(spell);
    }

    private void put(int id, int effect, int aura, int amount, int castMs, int everyMs, int trigger, int misc, int target) {
        world.spells.catalog.putTemplate(id, effect, aura, FIRE_SCHOOL, 0, amount, amount, 20f, castMs, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, trigger, misc, 0, 0, everyMs, 0, 0, 0);
        world.spells.rules.auraTargets.put(id, new AuraTargets.Row(0, 0, 0, new int[] {effect, 0, 0},
                new int[] {target, 0, 0}, new int[] {target == AROUND ? FOES : 0, 0, 0}));
    }

    private void area(int id, int a, int b) {
        world.spells.rules.area.put(id, new AreaTargets.Row(new int[] {a, 0, 0}, new int[] {b, 0, 0},
                new float[] {10f, 0f, 0f}, new int[3], new float[] {1f, 1f, 1f}, 0, false, false));
    }

    private SpellGo aim(int spell) {
        return SpellGo.all(client).stream().filter(go -> go.spell() == spell).findFirst().orElseThrow();
    }

    /** TP-SL34-796: a spell around the totem names a target too, or nobody sees it fly. */
    @Test
    void theFireOfMagmaTotemHasATarget() {
        npc(MONSTER, 8);
        Creature totem = drop(MAGMA);
        run(3_000);
        assertEquals(totem.guid, aim(MAGMA_BLAST).aimedAt());
        assertFalse(aim(MAGMA_BLAST).hits().isEmpty());
    }

    private Creature drop(int spell) {
        client.castSpell(world, spell, 1, p.guid);
        return map.creatures.values().stream().filter(c -> c.getInt(UpdateFields.UNIT_CREATED_BY_SPELL) == spell)
                .findFirst().orElseThrow();
    }

    private int armor(Unit unit) {
        return unit.getInt(UpdateFields.UNIT_FIELD_RESISTANCES);
    }

    private Player friend() {
        Player ally = enter(new World.Account(2, "FRIEND", new byte[40], 0, 1, "Win", "x86"), "Ally", 1).session().player();
        Group party = new Group();
        party.members.addAll(List.of(p, ally));
        p.group = party;
        ally.group = party;
        return ally;
    }

    @Test
    void aTotemStandsInItsSlotForAsLongAsTheSpellSays() {
        client.clear();
        Creature totem = drop(STONESKIN);
        WowBuffer b = new WowBuffer(client.payload(Opcodes.SMSG_TOTEM_CREATED));
        assertEquals(1, b.getU8(), "the earth button");
        assertEquals(totem.guid, b.getU64());
        assertEquals(LASTS_MS, b.getU32(), "the clock on the button");
        assertEquals(STONESKIN, b.getU32());
        assertEquals(5, totem.maxHealth(), "one blow takes it down");
        assertEquals(p.level, totem.level);
        assertEquals(p.faction, totem.faction);
        assertTrue(client.session().hasSeen(totem.guid));
        assertTrue(totem.distance2d(p) > 1f, "beside the shaman");
        run(LASTS_MS - 1_000);
        assertTrue(map.creatures.containsKey(totem.guid));
        client.clear();
        run(2_000);
        assertFalse(map.creatures.containsKey(totem.guid));
        assertEquals(totem.guid, WowClientDouble.u64le(client.payload(Opcodes.SMSG_DESTROY_OBJECT), 0));
        assertEquals(0, p.totems[1]);
    }

    @Test
    void oneTotemOfEachElement() {
        Creature skin = drop(STONESKIN);
        Creature stream = drop(STREAM);
        Creature bind = drop(EARTHBIND);
        assertFalse(map.creatures.containsKey(skin.guid), "a new earth totem takes the place of the old one");
        assertTrue(map.creatures.containsKey(stream.guid));
        assertEquals(bind.guid, p.totems[1]);
        assertEquals(stream.guid, p.totems[2]);
    }

    /**
     * TP-SL34-794 (D-55): the client keeps a totem per button, and answers the loss of the one there with
     * CMSG_TOTEM_DESTROYED. So it has to know of the new one first.
     */
    @Test
    void theClientDoesNotClearTheButtonOfANewTotem() {
        Creature skin = drop(STONESKIN);
        client.clear();
        Creature bind = drop(EARTHBIND);
        long button = skin.guid;
        for (int i = 0; i < client.opcodes.size(); i++) {
            byte[] payload = client.payloads.get(i);
            if (client.opcodes.get(i) == Opcodes.SMSG_TOTEM_CREATED) {
                button = WowClientDouble.u64le(payload, 1);
            } else if (client.opcodes.get(i) == Opcodes.SMSG_DESTROY_OBJECT) {
                assertEquals(skin.guid, WowClientDouble.u64le(payload, 0));
                assertTrue(button != skin.guid, "the button still showed the old totem");
            }
        }
        assertEquals(bind.guid, button);
        assertTrue(client.saw(Opcodes.SMSG_DESTROY_OBJECT));
        run(1_000);
        assertTrue(map.creatures.containsKey(bind.guid));
    }

    @Test
    void theGroupGetsTheAuraWhileTheTotemStandsNear() {
        Player ally = friend();
        int bare = armor(ally);
        drop(STONESKIN);
        run(500);
        assertEquals(bare + 50, armor(ally));
        assertTrue(p.hasAura(SKIN_AURA));
        ally.relocate(p.x + 60, p.y, p.z, 0);
        run(500);
        assertEquals(bare, armor(ally), "too far away");
        ally.relocate(p.x, p.y, p.z, 0);
        run(500);
        assertEquals(bare + 50, armor(ally));
        client.handle(world, Opcodes.CMSG_TOTEM_DESTROYED, new byte[] {1});
        run(500);
        assertEquals(bare, armor(ally), "the shaman clicked it away");
        assertFalse(p.hasAura(SKIN_AURA));
    }

    @Test
    void healingStreamHealsEveryTwoSeconds() {
        p.setHealth(1_000);
        drop(STREAM);
        client.clear();
        run(6_500);
        assertEquals(3, packets(Opcodes.SMSG_PERIODICAURALOG).size());
        assertTrue(p.health() >= 1_000 + 3 * 6);
    }

    @Test
    void magmaBurnsEveryoneAroundAndTheKillIsOfTheShaman() {
        Creature near = npc(MONSTER, 4);
        Creature weak = npc(MONSTER, 5);
        weak.setHealth(20);
        drop(MAGMA);
        client.clear();
        run(2_500);
        assertEquals(HEALTH - 22, near.health());
        assertTrue(near.inCombat, "it fights back");
        assertFalse(weak.alive());
        byte[] log = client.payload(Opcodes.SMSG_PARTYKILLLOG);
        assertEquals(p.guid, WowClientDouble.u64le(log, 0));
        assertEquals(weak.guid, WowClientDouble.u64le(log, 8));
    }

    @Test
    void earthbindSlowsAndAreaSpellsPassATotemBy() {
        Creature near = npc(MONSTER, 4);
        Creature totem = drop(EARTHBIND);
        run(3_500);
        assertTrue(near.hasAura(BIND));
        world.sendEventAiCast(map, near, near, MAGMA_BLAST);
        assertEquals(5, totem.health(), "area spells pass a totem by");
    }

    @Test
    void searingTotemCastsAtTheNearestEnemy() {
        Creature near = npc(MONSTER, 8);
        Creature far = npc(MONSTER, 60);
        Creature totem = drop(SEARING);
        client.clear();
        run(5_000);
        assertTrue(casts(totem, BOLT_OF_FIRE) >= 1);
        assertTrue(near.health() < HEALTH);
        assertEquals(near.guid, aim(BOLT_OF_FIRE).aimedAt(), "TP-SL34-796: where the missile flies");
        assertEquals(HEALTH, far.health());
        assertTrue(near.threatManager.contains(totem.guid));
    }

    @Test
    void aGroundingTotemTakesOneSpell() {
        Creature mage = npc(MONSTER, 8);
        Creature totem = drop(GROUNDING);
        run(500);
        int health = p.health();
        client.clear();
        world.sendEventAiCast(map, mage, p, BOLT_OF_FIRE);
        assertEquals(totem.guid, aim(BOLT_OF_FIRE).aimedAt());
        assertEquals(health, p.health());
        run(500);
        assertFalse(map.creatures.containsKey(totem.guid));
        world.sendEventAiCast(map, mage, p, BOLT_OF_FIRE);
        assertEquals(health - 10, p.health());
    }

    @Test
    void aTotemPutsItsFlameOnTheWeaponForTenSeconds() {
        Item sword = new Item(world.nextItemGuid(), 25);
        sword.slot = Player.EQUIPMENT_SLOT_MAINHAND;
        p.items.put((int) sword.guid, sword);
        drop(FLAME);
        run(5_500);
        assertEquals(ENCHANT, sword.tempEnchant);
        assertTrue(client.saw(Opcodes.SMSG_ITEM_ENCHANT_TIME_UPDATE));
        client.handle(world, Opcodes.CMSG_TOTEM_DESTROYED, new byte[] {0});
        run(10_500);
        assertEquals(0, sword.tempEnchant);
    }

    @Test
    void totemsGoWithTheirShaman() {
        Creature totem = drop(STONESKIN);
        p.setHealth(0);
        run(200);
        assertFalse(map.creatures.containsKey(totem.guid));
    }

    @Test
    void totemicCallTakesThemAllBack() {
        drop(STONESKIN);
        drop(STREAM);
        client.castSpell(world, RECALL, 1, p.guid);
        assertTrue(map.creatures.values().stream().noneMatch(c -> c.totem));
        assertNotEquals(0, p.health());
    }
}
