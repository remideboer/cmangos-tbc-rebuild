package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.effects.PetEffects;
import org.tbc.world.world.World;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** D-90: Spell::EffectTameCreature ends with ForcedDespawn, so the spawn of a tamed beast fills again. */
class TamedBeastReturnsTest extends NpcScriptFixture {
    private static final int BOAR = 60_700;
    private static final int SUICIDE = 99_555;
    private static final int LEVEL = 20;
    private static final int RESPAWN_MS = 20_000;

    @BeforeEach
    void hunter() {
        p.clazz = Player.CLASS_HUNTER;
        p.level = LEVEL;
        world.objectMgr.creatures.put(BOAR, new CreatureTemplate(BOAR, "Boar", 1, MONSTER, 40, 1, 0, "", "", 0,
                "", "", 0, 0, 0, 1, 1, 5, 0, 0, 1f, 1f, 0));
        world.spells.bindEffectMap(map);
    }

    /** TP-SL34-1146 */
    @Test
    void anotherOneStandsThereAfterTheRespawnTime() {
        WowClientDouble friend = enter(new World.Account(2, "SECOND", new byte[40], 0, 1, "Win", "x86"), "Friend", 1);
        Player other = friend.session().player();
        other.relocate(p.x, p.y, p.z, 0);
        map.reindex(other, other.x, other.y);
        Creature wild = wild();
        friend.session().revealCreature(wild, 0);
        float x = wild.spawnX;

        PetEffects.tameCreature(world.spells, p, wild);
        long mine = p.ownPet().guid;
        assertFalse(client.session().hasSeen(wild.guid), "gone for the hunter");
        assertFalse(friend.session().hasSeen(wild.guid), "and for everybody else");
        run(RESPAWN_MS - 1_000);
        assertEquals(List.of(mine), livingBoars(), "not before its time");
        assertFalse(client.session().hasSeen(wild.guid));

        run(2_000);
        assertEquals(2, livingBoars().size());
        assertTrue(client.session().hasSeen(wild.guid), "the client gets the new one");
        assertTrue(friend.session().hasSeen(wild.guid));
        assertEquals(x, wild.spawnX);
        assertTrue(wild.health() > wild.maxHealth() / 2, "alive and well");
        assertNotEquals(mine, wild.guid);
        assertEquals(mine, p.ownPet().guid, "the tamed one stays with its hunter");
        assertTrue(map.creatures.get(mine).alive());
    }

    /** TP-SL34-1147 */
    @Test
    void neverMoreThanOneComesBack() {
        Creature wild = wild();
        for (int time = 0; time < 3; time++) {
            p.setOwnPet(null);
            map.creatures.values().stream().filter(c -> c.pet).toList().forEach(map::remove);
            PetEffects.tameCreature(world.spells, p, wild);
            run(3 * RESPAWN_MS);
            assertEquals(1, livingBoars().stream().filter(g -> g != p.ownPet().guid).count());
            assertEquals(2, livingBoars().size());
        }
    }

    /** TP-SL34-1148 */
    @Test
    void theNewOneHasNoGrudge() {
        Creature wild = wild();
        hit(wild);
        run(500);
        assertTrue(wild.inCombat);
        assertTrue(wild.threatManager.contains(p.guid));

        PetEffects.tameCreature(world.spells, p, wild);
        assertFalse(wild.threatManager.contains(p.guid));
        p.relocate(p.x + 60, p.y, p.z, 0);
        map.reindex(p, p.x, p.y);
        run(RESPAWN_MS + 1_000);
        assertTrue(wild.alive());
        assertFalse(wild.inCombat);
        assertEquals(0L, wild.victim);
        assertEquals(0, p.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_IN_COMBAT, "nothing holds the hunter");
    }

    /** TP-SL34-1147 */
    @Test
    void aBeastThatAScriptCalledStaysAway() {
        Creature called = org.tbc.world.dbscript.SpawnCommands.summon(world, map, BOAR, p.x + 3, p.y, p.z, 0, 0);
        called.level = LEVEL;
        called.respawnDelayMs = RESPAWN_MS;
        PetEffects.tameCreature(world.spells, p, called);
        run(3 * RESPAWN_MS);
        assertEquals(List.of(p.ownPet().guid), livingBoars());
    }

    /** TP-SL34-1149 */
    @Test
    void aCreatureThatKillsItselfWithASpellComesBack() {
        spell(SUICIDE, SpellEngine.EFFECT_INSTAKILL, 0, 0);
        Creature npc = npc(MONSTER, 3);
        npc.respawnDelayMs = RESPAWN_MS;
        npc.corpseDelayMs = 5_000;
        world.sendEventAiCast(map, npc, npc, SUICIDE);
        assertFalse(npc.alive());
        run(6_000);
        assertFalse(client.session().hasSeen(npc.guid), "its corpse decays");
        run(RESPAWN_MS);
        assertTrue(npc.alive());
        assertTrue(client.session().hasSeen(npc.guid));
    }

    private Creature wild() {
        Creature wild = place(BOAR, 3);
        wild.level = LEVEL;
        wild.respawnDelayMs = RESPAWN_MS;
        return wild;
    }

    private List<Long> livingBoars() {
        return map.creatures.values().stream().filter(c -> c.entry == BOAR && c.alive()).map(c -> c.guid).toList();
    }
}
