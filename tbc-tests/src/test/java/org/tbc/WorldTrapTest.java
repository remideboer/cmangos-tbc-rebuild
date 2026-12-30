package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.Conf;
import org.tbc.common.WowBuffer;
import org.tbc.world.combat.FactionTemplate;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.content.GameObjectTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.spell.AreaTargets;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.GameObjectUse;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellRules;
import org.tbc.world.world.CreatureCasts;
import org.tbc.world.world.World;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-533 to 541: campfires, eggs, flowers and the traps of creatures. */
class WorldTrapTest extends NpcScriptFixture {
    private static final int FLAMES = 74_001;
    private static final int HATCH = 74_002;
    private static final int COMFORT = 74_003;
    private static final int CAUGHT = 74_004;
    private static final int LAYS_TRAP = 74_005;
    private static final int GLORY = 28_698;
    private static final int GLORY_POLLEN = 28_694;
    private static final int WHELP = 74_101;
    private static final int HUNTER_TRAP = 74_006;
    private static final int HUNTER_FROST = 74_007;
    private static final int ENTRAPMENT = 19_388;
    private static final int ENTRAPMENT_ROOTS = 19_185;
    private static final int SCRIPT_EFFECT = 77;
    private static final int KIND = 6;
    private static final int FRIENDLY = 9_035;
    private static final int FULL = 500_000;
    private static final int BURN = 12;
    private static final int DIAMETER = 6;
    private static final int SELF = 1;
    private static final int FOE = 6;
    private static final int AROUND = 22;
    private static final int FOES = 15;
    private static final int HUNTER_LOCK = 12;
    private static final int RESPAWN_MS = 5_000;
    private static final int MANY = 150;

    private long nextGuid = 9_300;
    private int nextObject = 74_300;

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
    void spells() {
        world.factions.add(new FactionTemplate(new FactionTemplate.Identity(FRIENDLY, FRIENDLY, 0),
                new FactionTemplate.GroupMasks(0, FactionTemplate.GROUP_PLAYER, 0), FactionTemplate.FactionLists.empty()));
        does(FLAMES, SpellEngine.EFFECT_ENVIRONMENTAL_DAMAGE, 0, BURN, AROUND, 0);
        // SPELL_DAMAGE_CLASS_NONE: fire does not miss.
        world.spells.rules.resists.put(FLAMES, 0, 0, 0, 0, 0);
        does(HATCH, SpellEngine.EFFECT_SUMMON, 0, 1, SELF, WHELP);
        does(COMFORT, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_RESISTANCE, 5, SELF, 0);
        does(CAUGHT, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_ROOT, 0, SELF, 0);
        does(GLORY, SCRIPT_EFFECT, 0, 0, SELF, 0);
        does(GLORY_POLLEN, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_RESISTANCE, 5, SELF, 0);
        does(HUNTER_FROST, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_DECREASE_SPEED, -30, FOE, 0);
        does(ENTRAPMENT_ROOTS, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_ROOT, 0, FOE, 0);
        world.objectMgr.creatures.put(WHELP, new CreatureTemplate(WHELP, "Whelp", 1, MONSTER, HEALTH, 1, 0, "", "", 0));
    }

    private void does(int spell, int effect, int aura, int amount, int target, int misc) {
        world.spells.catalog.putTemplate(spell, effect, aura, 4, 0, amount, amount, 100f, 0, 0, 0, 20_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, misc, 0, 0);
        world.spells.rules.auraTargets.put(spell, new AuraTargets.Row(0, 0, 0, new int[] {effect, 0, 0},
                new int[] {target, 0, 0}, new int[] {target == AROUND ? FOES : 0, 0, 0}));
        world.spells.rules.area.put(spell, new AreaTargets.Row(new int[] {target, 0, 0},
                new int[] {target == AROUND ? FOES : 0, 0, 0}, new float[] {target == AROUND ? DIAMETER : 0f, 0f, 0f}, new int[3], new float[] {1f, 1f, 1f}, 0, false, false));
        world.spells.rules.put(spell, new SpellRules.Row(0, 0L, 0, 1f, 0f, 0, 0));
    }

    /** gameobject_template of a trap. */
    private int trap(int spell, int diameter, int charges, int cooldown, int faction, int trigger, boolean animates) {
        int[] data = new int[24];
        data[2] = diameter;
        data[3] = spell;
        data[4] = charges;
        data[5] = cooldown;
        return template(KIND, data, faction, trigger, animates);
    }

    private int template(int type, int[] data, int faction, int trigger, boolean animates) {
        int entry = nextObject++;
        world.objectMgr.gameObjects.put(entry, new GameObjectTemplate(entry, type, 1, "Object", "", "", "", data, 1f, 0,
                faction, trigger, animates));
        return entry;
    }

    private GameObject stands(int entry, float away) {
        GameObject go = new GameObject();
        go.guid = Guid.HIGH_GAMEOBJECT | nextGuid++;
        go.entry = entry;
        go.type = world.objectMgr.gameObject(entry).type;
        go.respawnDelayMs = RESPAWN_MS;
        go.relocate(p.x + away, p.y, p.z, 0f);
        go.mapId = p.mapId;
        map.add(go);
        return go;
    }

    private void walk(float yards) {
        client.heartbeat(world, p.x + yards, p.y, p.z, p.o);
    }

    private long whelps() {
        return map.creatures.values().stream().filter(c -> c.entry == WHELP).count();
    }

    /** TP-SL34-533 */
    @Test
    void whoeverStandsInACampfireBurnsEveryThreeSeconds() {
        stands(trap(FLAMES, DIAMETER, 0, 3, 0, GameObjectTemplate.TRIGGER_FOES, false), 20);
        run(1_000);
        assertEquals(0, burns());
        walk(20);
        run(200);
        assertEquals(FULL - BURN, p.health());
        assertEquals(1, burns(), "the client shows the number");
        run(2_000);
        assertEquals(1, burns());
        run(1_200);
        assertEquals(2, burns());
        walk(20);
        run(6_000);
        assertEquals(2, burns());
    }

    /** TP-SL34-795 (D-56): Spell::EffectEnvironmentalDMG, the least of the damage and never a critical hit. */
    @Test
    void theClientShowsWhatACampfireDoes() {
        world.spells.catalog.putTemplate(FLAMES, SpellEngine.EFFECT_ENVIRONMENTAL_DAMAGE, 0, 4, 0, BURN, BURN + 60, 100f, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        stands(trap(FLAMES, DIAMETER, 0, 3, 0, GameObjectTemplate.TRIGGER_FOES, false), 0);
        run(31_000);
        assertTrue(burns() >= 10);
        assertEquals(burns(), packets(Opcodes.SMSG_ENVIRONMENTALDAMAGELOG).size());
        for (byte[] packet : packets(Opcodes.SMSG_ENVIRONMENTALDAMAGELOG)) {
            WowBuffer log = new WowBuffer(packet);
            assertEquals(p.guid, log.getU64());
            assertEquals(5, log.getU8(), "fire");
            assertEquals(BURN, log.getU32());
        }
        assertTrue(p.health() < FULL);
    }

    private int burns() {
        return packets(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG).size();
    }

    /** TP-SL34-534 */
    @Test
    void aGameMasterAndAGhostWalkThroughFire() {
        stands(trap(FLAMES, DIAMETER, 0, 3, 0, GameObjectTemplate.TRIGGER_ALL, false), 0);
        p.gmMode = true;
        run(500);
        assertEquals(FULL, p.health());
        p.gmMode = false;
        p.ghost = true;
        run(500);
        assertEquals(FULL, p.health());
        p.ghost = false;
        run(200);
        assertEquals(FULL - BURN, p.health());
    }

    /** TP-SL34-541 */
    @Test
    void aCompanionDoesNotSetOffWhatThePlayerStaysAwayFrom() {
        Player alt = world.characters.create(client.session().account().id(), "Helper", 1, 1, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        world.characters.save(alt);
        world.companions.summon(world, p, "Helper");
        Creature body = p.companion.worldBody();
        GameObject egg = stands(trap(HATCH, DIAMETER, 1, 0, 0, GameObjectTemplate.TRIGGER_FOES, false), 30);
        body.relocate(egg.x, egg.y, egg.z, 0f);
        run(200);
        assertEquals(0, whelps());
        assertTrue(egg.spawned);
    }

    /** TP-SL34-535 */
    @Test
    void anEggHatchesOnceAndIsThereAgainLater() {
        GameObject egg = stands(trap(HATCH, DIAMETER, 1, 0, 0, GameObjectTemplate.TRIGGER_FOES, true), 0);
        client.clear();
        run(200);
        assertEquals(1, whelps());
        assertFalse(egg.spawned);
        assertTrue(packets(Opcodes.SMSG_GAMEOBJECT_CUSTOM_ANIM).stream()
                .anyMatch(b -> WowClientDouble.u64le(b, 0) == egg.guid), "it breaks before the eyes of the player");
        run(3_000);
        assertEquals(1, whelps());
        run(RESPAWN_MS);
        assertEquals(2, whelps(), "the new egg hatches too");
    }

    /** TP-SL34-536 */
    @Test
    void aFireOfFriendsComfortsAndDoesNotBurn() {
        stands(trap(COMFORT, DIAMETER, 0, 3, FRIENDLY, GameObjectTemplate.TRIGGER_FRIENDS, false), 0);
        stands(trap(FLAMES, DIAMETER, 0, 3, FRIENDLY, GameObjectTemplate.TRIGGER_FOES, false), 0);
        run(200);
        assertTrue(p.hasAura(COMFORT));
        assertEquals(FULL, p.health());
    }

    /** TP-SL34-537 */
    @Test
    void whatIsHiddenInAnObjectComesOutWhenItIsUsed() {
        int[] data = new int[24];
        data[12] = trap(HATCH, 0, 0, 0, 0, GameObjectTemplate.TRIGGER_FOES, false);
        GameObject crate = stands(template(GameObjectUse.TYPE_GOOBER, data, 0, 0, false), 1);
        run(1_000);
        assertEquals(0, whelps());
        WowBuffer use = new WowBuffer(8);
        use.putU64(crate.guid);
        client.handle(world, Opcodes.CMSG_GAMEOBJ_USE, use.array());
        run(200);
        assertEquals(1, whelps());
        run(5_000);
        assertEquals(1, whelps(), "once for each use");
    }

    /** TP-SL34-538 */
    @Test
    void dreamingGloryLeavesItsPollenOnWhoeverPicksIt() {
        stands(trap(GLORY, DIAMETER, 0, 3, 0, GameObjectTemplate.TRIGGER_FOES, false), 0);
        run(200);
        assertTrue(p.hasAura(GLORY_POLLEN));
        assertFalse(p.hasAura(GLORY));
    }

    /** TP-SL34-539 */
    @Test
    void theTrapOfACreatureCatchesThePlayer() {
        int object = trap(CAUGHT, DIAMETER, 1, 0, 0, GameObjectTemplate.TRIGGER_FOES, false);
        does(LAYS_TRAP, SpellEngine.EFFECT_SUMMON_OBJECT_SLOT1, 0, 0, SELF, object);
        Creature foe = npc(MONSTER, 30);
        new CreatureCasts(world, map).cast(foe, foe, LAYS_TRAP);
        GameObject trap = map.gameObjects.values().stream().filter(o -> o.entry == object).findFirst().orElseThrow();
        run(500);
        assertFalse(p.hasAura(CAUGHT));
        assertFalse(foe.hasAura(CAUGHT), "it is not caught in its own trap");
        walk(trap.x - p.x);
        run(200);
        assertTrue(p.hasAura(CAUGHT));
        assertEquals(p.guid, SpellGo.all(client).getLast().aimedAt(), "TP-SL34-796");
        assertFalse(map.gameObjects.containsKey(trap.guid), "it works once");
    }

    /** TP-SL34-540 */
    @Test
    void entrapmentNowAndThenHoldsWhoeverSetsOffATrap() {
        assertEquals(0, rootedIn(MANY));
        p.spells.add(ENTRAPMENT);
        int rooted = rootedIn(MANY);
        assertTrue(rooted > 0 && rooted < MANY / 2, rooted + " of " + MANY);
    }

    private int rootedIn(int times) {
        int[] data = new int[24];
        data[0] = HUNTER_LOCK;
        data[2] = 5;
        data[3] = HUNTER_FROST;
        data[4] = 1;
        does(HUNTER_TRAP, SpellEngine.EFFECT_SUMMON_OBJECT_SLOT1, 0, 0, SELF, template(KIND, data, 0, 0, false));
        p.spells.add(HUNTER_TRAP);
        int rooted = 0;
        for (int i = 0; i < times; i++) {
            Creature foe = npc(MONSTER, 3);
            client.castSpell(world, HUNTER_TRAP, 1, p.guid);
            world.advanceMs(3_000);
            world.spells.rules.update(world.spells, world.nowMs());
            rooted += foe.hasAura(ENTRAPMENT_ROOTS) ? 1 : 0;
            map.remove(foe);
        }
        return rooted;
    }
}
