package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.Conf;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellRules;
import org.tbc.world.world.World;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-417 to 419: Windfury, Flametongue and Rockbiter Weapon. */
class ShamanWeaponsTest extends NpcScriptFixture {
    private static final int HAMMER = 90_001;
    private static final int SPEED = 2_000;
    private static final int WINDFURY_ENCHANT = 283;
    private static final int WINDFURY = 33757;
    private static final int WINDFURY_ATTACK = 25504;
    private static final int FLAME_ENCHANT = 5;
    private static final int FLAME = 10400;
    private static final int FLAME_ATTACK = 10444;
    private static final int ROCKBITER = 8017;
    private static final int ROCK_SPELL = 36744;
    private static final int ROCK_ENCHANT = 29;
    private static final int DUMMY_AURA = 4;
    private Item hammer;

    @TempDir
    Path dir;

    /** With a configuration, so that every roll is a roll. */
    @Override
    World create() {
        try {
            Path conf = Files.writeString(dir.resolve("world.conf"), "TickMetrics = 0\n");
            return new World(Conf.load(conf, null), null, null, null);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @BeforeEach
    void shaman() {
        p.clazz = Player.CLASS_SHAMAN;
        ItemTemplate t = new ItemTemplate();
        t.entry = HAMMER;
        t.name = "Hammer";
        t.itemClass = Player.ITEM_CLASS_WEAPON;
        t.inventoryType = 13;
        t.delay = SPEED;
        t.dmgMin[0] = 10;
        t.dmgMax[0] = 10;
        world.objectMgr.items.put(HAMMER, t);
        hammer = new Item(world.nextItemGuid(), HAMMER);
        hammer.itemClass = Player.ITEM_CLASS_WEAPON;
        hammer.delay = SPEED;
        hammer.slot = Player.EQUIPMENT_SLOT_MAINHAND;
        p.items.put((int) hammer.guid, hammer);
        world.objectMgr.applyEquippedMelee(p);
        put(WINDFURY, SpellEngine.EFFECT_APPLY_AURA, DUMMY_AURA, 1, 70, 0f);
        put(WINDFURY_ATTACK, SpellEngine.EFFECT_WEAPON_DAMAGE, 0, 1, 0, 5f);
        put(FLAME, SpellEngine.EFFECT_APPLY_AURA, DUMMY_AURA, 4, 1_000, 0f);
        put(FLAME_ATTACK, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 4, 1, 5f);
        world.spells.rules.putAbility(WINDFURY_ATTACK, SpellRules.Ability.plain());
        world.spells.rules.put(FLAME, new SpellRules.Row(11, 0x200000L, 0, 1f, 0f, 0, 0));
        ItemTemplate burns = new ItemTemplate();
        burns.spellId[0] = FLAME;
        world.spells.rules.enchants.putGear(FLAME_ENCHANT, burns);
        world.spells.catalog.putTemplate(ROCKBITER, 0, 0, 1, 0, 0, 0, 0f, 0, 0, 0, 0,
                3, 0, 2, 2, 0, 0, 0, 0, 0, 0);
        world.spells.catalog.putTemplate(ROCK_SPELL, SpellEngine.EFFECT_ENCHANT_ITEM_TEMPORARY, 0, 1, 0, 1_800, 1_800, 0f, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, ROCK_ENCHANT, 0, 0);
        world.spells.rules.enchants.putPerSecond(ROCK_ENCHANT, 5);
        p.spells.add(ROCKBITER);
    }

    private void put(int id, int effect, int aura, int school, int amount, float range) {
        world.spells.catalog.putTemplate(id, effect, aura, school, 0, amount, amount, range, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    /** Fights for a while and returns the damage of every hit of {@code spell}. */
    private List<Integer> fight(int spell, int ms) {
        Creature foe = npc(MONSTER, 2);
        foe.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 1_000_000);
        foe.setHealth(1_000_000);
        client.clear();
        WowBuffer swing = new WowBuffer(8);
        swing.putU64(foe.guid);
        client.handle(world, Opcodes.CMSG_ATTACKSWING, swing.array());
        run(ms);
        List<Integer> hits = new ArrayList<>();
        for (byte[] log : packets(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG)) {
            WowBuffer b = new WowBuffer(log);
            b.getPackedGuid();
            if (b.getPackedGuid() == p.guid && b.getU32() == spell) {
                hits.add((int) b.getU32());
            }
        }
        return hits;
    }

    @Test
    void windfuryStrikesTwiceNowAndThenAndRestsForThreeSeconds() {
        hammer.tempEnchant = WINDFURY_ENCHANT;
        List<Integer> hits = fight(WINDFURY_ATTACK, 120_000);
        assertTrue(hits.size() >= 2, "a fifth of the blows");
        assertTrue(hits.size() <= 80, "never more often than every three seconds");
        assertTrue(hits.stream().anyMatch(h -> h > 10), "with the attack power of the rank");
    }

    @Test
    void flametongueBurnsWithEveryBlowAndMoreWithASlowWeapon() {
        hammer.tempEnchant = FLAME_ENCHANT;
        List<Integer> hits = fight(FLAME_ATTACK, 60_000);
        assertTrue(hits.size() >= 2);
        assertTrue(hits.contains(20), "ten for each second of the weapon: " + hits);
    }

    @Test
    void rockbiterAddsDamageToTheWeaponForHalfAnHour() {
        float bare = p.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE);
        client.clear();
        client.castSpell(world, ROCKBITER, 1, p.guid);
        run(500);
        assertEquals(ROCK_ENCHANT, hammer.tempEnchant);
        assertEquals(1_800, WowClientDouble.u32le(client.payload(Opcodes.SMSG_ITEM_ENCHANT_TIME_UPDATE), 12));
        assertEquals(bare + 10, p.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE), 0.01f, "five for each second");
        p.clazz = Player.CLASS_WARRIOR;
        world.objectMgr.applyEquippedMelee(p);
        assertTrue(p.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE) < bare + 5, "for a shaman alone");
    }
}
