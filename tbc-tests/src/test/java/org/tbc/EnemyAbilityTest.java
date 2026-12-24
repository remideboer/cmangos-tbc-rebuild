package org.tbc;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tbc.common.Conf;
import org.tbc.common.WowBuffer;
import org.tbc.world.combat.AbilityTable;
import org.tbc.world.entity.Creature;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.Shots;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellRules;
import org.tbc.world.spell.SpellTraits;
import org.tbc.world.world.CreatureCasts;
import org.tbc.world.world.World;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-188, 189: a Strike or Shoot of an enemy did only its own few points, and could not be dodged. */
class EnemyAbilityTest extends NpcScriptFixture {
    private static final int STRIKE = 70_501;
    private static final int SHOOT = 70_502;
    private static final int BONUS = 5;
    private static final int COMBAT_RANGE = 2;
    private static final int TRIES = 60;

    @Test
    void aStrikeAddsTheWeaponOfTheEnemy() {
        abilities(world);
        Creature foe = npc(MONSTER, 3);
        arm(foe);
        cast(foe, STRIKE);
        assertEquals(40 + BONUS, logged());
        assertEquals(p.health(), client.valuesField(p.guid, UpdateFields.UNIT_FIELD_HEALTH));
    }

    @Test
    void anArcherShootsWithItsBow() {
        abilities(world);
        Creature foe = npc(MONSTER, 20);
        arm(foe);
        cast(foe, SHOOT);
        assertEquals(40 + BONUS, logged(), "without a bow in creature_template it hits as hard as in melee");
        world.spells.rules.shots.putBow(foe.entry, new Shots.Bow(70, 90));
        cast(foe, SHOOT);
        assertEquals(90 + BONUS, logged());
    }

    /** Overpower-like answers of the player, such as Revenge, light up after a dodge. */
    @Test
    void thePlayerCanDodgeAStrikeButNotAnArrow(@TempDir Path dir) throws Exception {
        world = new World(Conf.load(Files.writeString(dir.resolve("world.conf"), "TickMetrics = 0\n"), null), null, null,
                null);
        client = enter(new World.Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86"), "Dodger", 1);
        p = client.session().player();
        map = world.map(p.mapId, p.instanceId);
        abilities(world);
        Creature foe = npc(MONSTER, 3);
        arm(foe);
        p.relocate(p.x, p.y, p.z, (float) Math.atan2(foe.y - p.y, foe.x - p.x));
        p.setFloat(UpdateFields.PLAYER_DODGE_PERCENTAGE, 200f);
        assertTrue(IntStream.range(0, TRIES).anyMatch(i -> cast(foe, STRIKE) == AbilityTable.DODGE));
        assertFalse(client.saw(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG));
        assertTrue((p.getInt(UpdateFields.UNIT_FIELD_AURASTATE) & 1) != 0, "Revenge lights up");
        assertFalse(IntStream.range(0, TRIES).anyMatch(i -> cast(foe, SHOOT) == AbilityTable.DODGE));
    }

    /** SpellMissInfo in SMSG_SPELLLOGMISS, or 0. */
    private int cast(Creature foe, int spell) {
        client.clear();
        p.setHealth(p.maxHealth());
        p.setInt(UpdateFields.UNIT_FIELD_RESISTANCES, 0);
        new CreatureCasts(world, map).cast(foe, p, spell);
        if (!client.saw(Opcodes.SMSG_SPELLLOGMISS)) {
            return 0;
        }
        byte[] miss = client.payload(Opcodes.SMSG_SPELLLOGMISS);
        return miss[miss.length - 1];
    }

    private int logged() {
        WowBuffer log = new WowBuffer(client.payload(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG));
        log.getPackedGuid();
        log.getPackedGuid();
        log.getU32();
        return log.getU32();
    }

    private static void arm(Creature foe) {
        foe.setFloat(UpdateFields.UNIT_FIELD_MINDAMAGE, 30);
        foe.setFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE, 40);
    }

    private static void abilities(World world) {
        world.spells.putTemplate(STRIKE, SpellEngine.EFFECT_WEAPON_DAMAGE, 0, 1, 0, BONUS, BONUS, 5f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.putTemplate(SHOOT, SpellEngine.EFFECT_WEAPON_DAMAGE, 0, 1, 0, BONUS, BONUS, 30f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.rules.putAbility(STRIKE, new SpellRules.Ability(true, 0, 0, 0, 0, COMBAT_RANGE, 0, false));
        world.spells.rules.traits.put(SHOOT, new SpellTraits.Trait(SpellTraits.RANGED, 0x2, 0, 0));
        world.spells.rules.auraTargets.put(STRIKE, foeOnly());
        world.spells.rules.auraTargets.put(SHOOT, foeOnly());
    }

    private static AuraTargets.Row foeOnly() {
        return new AuraTargets.Row(0, 0, 0, new int[] {SpellEngine.EFFECT_WEAPON_DAMAGE, 0, 0},
                new int[] {6, 0, 0}, new int[3]);
    }
}
