package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.world.content.GameObjectTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.GameObject;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.spell.AreaTargets;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellRules;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-523 to 528: what a hunter lays down waits for an enemy and then does what its own spell says. */
class HunterTrapTest extends NpcScriptFixture {
    private static final int FREEZING = 14311;
    private static final int EXPLOSIVE = 27025;
    private static final int LANTERN = 99_310;
    private static final int FROZEN = 14309;
    private static final int BLAST = 27026;
    private static final int TRAP = 6;
    private static final int GENERIC = 5;
    private static final int HUNTER_LOCK = 12;
    private static final int RADIUS = 5;
    private static final int LASTS_MS = 60_000;
    private static final int FOE = 6;
    private static final int FOES_AROUND = 22;
    private static final int THERE = 15;
    private static final int DAMAGE = 200;

    @BeforeEach
    void traps() {
        lays(FREEZING, SpellEngine.EFFECT_SUMMON_OBJECT_SLOT1, object(TRAP, FROZEN), LASTS_MS);
        lays(EXPLOSIVE, SpellEngine.EFFECT_SUMMON_OBJECT_SLOT1, object(TRAP, BLAST), LASTS_MS);
        lays(LANTERN, SpellEngine.EFFECT_SUMMON_OBJECT_WILD, object(GENERIC, 0), LASTS_MS);
        does(FROZEN, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_STUN, 0, FOE, 0, 0f);
        does(BLAST, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, DAMAGE, FOES_AROUND, THERE, 10f);
    }

    /** gameobject_template: a trap of a hunter works once and is armed two seconds after it is laid in a fight. */
    private int object(int type, int spell) {
        int[] data = new int[24];
        if (type == TRAP) {
            data[0] = HUNTER_LOCK;
            data[2] = RADIUS;
            data[3] = spell;
            data[4] = 1;
            data[7] = 2;
        }
        int entry = 80_000 + spell;
        world.objectMgr.gameObjects.put(entry, new GameObjectTemplate(entry, type, 1, "Object", "", "", "", data, 1f));
        return entry;
    }

    private void lays(int spell, int effect, int entry, int lastsMs) {
        world.spells.catalog.putTemplate(spell, effect, 0, 1, 0, 0, 0, 0f, 0, 0, 0, lastsMs,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, entry, 0, 0);
        p.spells.add(spell);
    }

    private void does(int spell, int effect, int aura, int amount, int a, int b, float radius) {
        world.spells.catalog.putTemplate(spell, effect, aura, 1, 0, amount, amount, 100f, 0, 0, 0, 20_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.rules.auraTargets.put(spell, new AuraTargets.Row(0, 0, 0, new int[] {effect, 0, 0},
                new int[] {a, 0, 0}, new int[] {b, 0, 0}));
        world.spells.rules.area.put(spell, new AreaTargets.Row(new int[] {a, 0, 0}, new int[] {b, 0, 0},
                new float[] {radius, 0f, 0f}, new int[3], new float[] {1f, 1f, 1f}, 0, false, false));
        world.spells.rules.put(spell, new SpellRules.Row(0, 0L, 0, 1f, 0f, 0, 0));
    }

    private GameObject lay(int spell) {
        List<GameObject> before = List.copyOf(map.gameObjects.values());
        client.castSpell(world, spell, 1, p.guid);
        List<GameObject> laid = map.gameObjects.values().stream().filter(o -> !before.contains(o)).toList();
        assertEquals(1, laid.size());
        return laid.get(0);
    }

    private boolean stands(GameObject o) {
        return map.gameObjects.get(o.guid) == o;
    }

    private void away(float yards) {
        client.heartbeat(world, p.x - yards, p.y, p.z, p.o);
        client.clear();
    }

    /** TP-SL34-523 */
    @Test
    void anEnemyThatComesNearIsCaughtAndTheTrapIsSpent() {
        GameObject trap = lay(FREEZING);
        assertEquals(p.x, trap.x, 0.1f);
        Creature foe = npc(MONSTER, RADIUS + 2);
        foe.relocate(trap.x + RADIUS + 2, p.y, p.z, 0f);
        world.spells.rules.update(world.spells, world.nowMs());
        assertFalse(foe.hasAura(FROZEN), "not at seven yards");
        assertTrue(stands(trap));
        foe.relocate(trap.x + RADIUS - 1, p.y, p.z, 0f);
        run(200);
        assertTrue(foe.hasAura(FROZEN));
        assertFalse(stands(trap));
        assertTrue(packets(Opcodes.SMSG_GAMEOBJECT_CUSTOM_ANIM).stream()
                .anyMatch(b -> WowClientDouble.u64le(b, 0) == trap.guid), "it springs before the eyes of the hunter");
    }

    /** TP-SL34-524 */
    @Test
    void aBlastHappensWhereTheTrapLiesNotAroundTheHunter() {
        GameObject trap = lay(EXPLOSIVE);
        away(15);
        Creature near = npc(MONSTER, 0);
        near.relocate(trap.x + 3, trap.y, trap.z, 0f);
        Creature further = npc(MONSTER, 0);
        further.relocate(trap.x + 8, trap.y, trap.z, 0f);
        Creature atHunter = npc(MONSTER, 0);
        atHunter.relocate(p.x - 3, p.y, p.z, 0f);
        run(100);
        assertEquals(HEALTH - DAMAGE, near.health());
        assertEquals(HEALTH - DAMAGE, further.health());
        assertEquals(HEALTH, atHunter.health());
        assertFalse(stands(trap));
    }

    /** TP-SL34-525 */
    @Test
    void theSecondTrapTakesThePlaceOfTheFirst() {
        GameObject first = lay(FREEZING);
        client.clear();
        GameObject second = lay(EXPLOSIVE);
        assertFalse(stands(first));
        assertTrue(stands(second));
        assertTrue(packets(Opcodes.SMSG_DESTROY_OBJECT).stream().anyMatch(b -> WowClientDouble.u64le(b, 0) == first.guid));
    }

    /** TP-SL34-526 */
    @Test
    void inAFightATrapNeedsTwoSecondsBeforeItWorks() {
        Creature foe = npc(MONSTER, 3);
        p.inCombat = true;
        lay(FREEZING);
        run(1_500);
        assertFalse(foe.hasAura(FROZEN));
        run(700);
        assertTrue(foe.hasAura(FROZEN));
    }

    /** TP-SL34-527 */
    @Test
    void aTrapNobodyComesNearIsGoneAfterItsTimeOrWithTheHunter() {
        GameObject trap = lay(FREEZING);
        run(LASTS_MS - 1_000);
        assertTrue(stands(trap));
        run(1_200);
        assertFalse(stands(trap));
        GameObject next = lay(FREEZING);
        client.session().logout(world, true);
        world.spells.rules.update(world.spells, world.nowMs());
        assertFalse(stands(next));
    }

    /** TP-SL34-528 */
    @Test
    void anObjectOfASpellIsThereForEverybodyAndHasATimeToo() {
        GameObject lantern = lay(LANTERN);
        GameObject other = lay(LANTERN);
        assertTrue(stands(lantern), "a second one leaves the first");
        assertTrue(client.sawCreateObject(lantern.guid));
        npc(MONSTER, 3);
        run(1_000);
        assertTrue(stands(lantern), "not a trap");
        run(LASTS_MS);
        assertFalse(stands(lantern));
        assertFalse(stands(other));
    }
}
