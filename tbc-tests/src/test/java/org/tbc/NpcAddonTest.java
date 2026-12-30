package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.ai.EventAi;
import org.tbc.world.content.CreatureAddon;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.content.Spawn;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.MovementInfo;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraRemoval;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.SpellEngine;

import java.util.List;
import java.util.stream.IntStream;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-143 to 145: creature_addon and creature_template_addon, as the client of the player sees them. */
class NpcAddonTest extends NpcScriptFixture {
    private static final int SMITH = 62_000;
    private static final int FRIENDLY = 35;
    private static final int SITS = 1;
    private static final int KNEELS = 8;
    private static final int HAMMERS = 233;
    private static final int HORSE = 2_404;
    private static final int GLOW = 99_301;
    private static final int GHOST_LOOK = 99_302;
    private static final int UNSEEN = 99_303;
    private static final int GHOST = 5_555;
    private static final int FIRE_SHIELD = 99_304;
    private static final int BURN = 99_305;
    /** SpellDuration.dbc row of -1. */
    private static final int UNTIL_CANCELLED = 21;

    @BeforeEach
    void rows() {
        world.objectMgr.creatures.put(SMITH, new CreatureTemplate(SMITH, "Smith", 100, FRIENDLY, HEALTH, 1, 0, "", "", 0));
        world.spells.catalog.putTemplate(GLOW, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_RESISTANCE, 1, 0, 50, 50,
                100f, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0);
        world.spells.catalog.putTemplate(UNSEEN, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_INVISIBILITY, 1, 0, 1, 1,
                100f, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    /** TP-SL34-143: the first thing the client hears of the NPC already has its pose, mount, emote and buff. */
    @Test
    void anNpcStandsAsItsRowSays() {
        addon(new CreatureAddon(HORSE, SITS, 1, HAMMERS, List.of(GLOW)));
        Creature c = smith(20);
        client.session().revealNearby(world);
        assertEquals(HORSE, seen(c, UpdateFields.UNIT_FIELD_MOUNTDISPLAYID));
        assertEquals(SITS, seen(c, UpdateFields.UNIT_FIELD_BYTES_1) & 0xFF);
        assertEquals(1, seen(c, UpdateFields.UNIT_FIELD_BYTES_2) & 0xFF);
        assertEquals(HAMMERS, seen(c, UpdateFields.UNIT_NPC_EMOTESTATE));
        assertEquals(GLOW, seen(c, UpdateFields.UNIT_FIELD_AURA));
        run(200);
        assertEquals(1, c.auras.stream().filter(a -> a.spellId() == GLOW).count());
    }

    /** The row of the spawn counts as a whole: nothing of the template row is left. */
    @Test
    void theRowOfTheSpawnReplacesThatOfTheTemplate() {
        addon(new CreatureAddon(HORSE, SITS, 1, HAMMERS, List.of(GLOW)));
        world.objectMgr.models.addons.bySpawn.put(777_001, new CreatureAddon(0, KNEELS, 0, 0, List.of()));
        Creature c = world.objectMgr.spawnCreature(new Spawn(777_001, SMITH, p.mapId, p.x + 5, p.y, p.z, 0), world.scripts);
        map.add(c);
        client.session().revealNearby(world);
        run(200);
        assertEquals(KNEELS, seen(c, UpdateFields.UNIT_FIELD_BYTES_1) & 0xFF);
        assertEquals(0, seen(c, UpdateFields.UNIT_FIELD_MOUNTDISPLAYID));
        assertEquals(0, seen(c, UpdateFields.UNIT_NPC_EMOTESTATE));
        assertFalse(c.hasAura(GLOW));
    }

    /** TP-SL34-144: it gets up, dismounts and stops hammering to fight, and goes on with all of it back home. */
    @Test
    void itGetsUpToFightAndSitsDownAgainAtHome() {
        addon(new CreatureAddon(HORSE, SITS, 1, HAMMERS, List.of(GLOW)));
        Creature c = smith(2);
        run(300);
        world.engage(c, p);
        run(200);
        assertEquals(0, seen(c, UpdateFields.UNIT_FIELD_BYTES_1) & 0xFF);
        assertEquals(0, seen(c, UpdateFields.UNIT_FIELD_MOUNTDISPLAYID));
        assertEquals(0, seen(c, UpdateFields.UNIT_NPC_EMOTESTATE));
        assertTrue(c.hasAura(GLOW));

        AuraRemoval.cancel(c, GLOW);
        AuraRemoval.unapply(world.spells, c, GLOW);
        c.relocate(p.x + 4, p.y, p.z, 0);
        world.enterEvadeMode(map, c, org.tbc.world.ai.EventAi.NOOP);
        run(100);
        assertEquals(0, seen(c, UpdateFields.UNIT_FIELD_BYTES_1) & 0xFF, "still on its way");
        run(6_000);
        assertEquals(SITS, seen(c, UpdateFields.UNIT_FIELD_BYTES_1) & 0xFF);
        assertEquals(HORSE, seen(c, UpdateFields.UNIT_FIELD_MOUNTDISPLAYID));
        assertEquals(HAMMERS, seen(c, UpdateFields.UNIT_NPC_EMOTESTATE));
        assertTrue(c.hasAura(GLOW));
        assertEquals(50, c.getInt(UpdateFields.UNIT_FIELD_RESISTANCES));
    }

    /** What a script made of it stays: only its own pose ends with the fight. */
    @Test
    void aPoseOfAScriptIsLeftAlone() {
        addon(new CreatureAddon(0, SITS, 1, HAMMERS, List.of()));
        Creature c = smith(2);
        c.posture.applyStandState(KNEELS);
        c.setInt(UpdateFields.UNIT_NPC_EMOTESTATE, 69);
        world.engage(c, p);
        run(200);
        assertEquals(KNEELS, c.posture.standState());
        assertEquals(69, c.getInt(UpdateFields.UNIT_NPC_EMOTESTATE));
    }

    /** TP-SL34-145: a ghost that died is a ghost again after its respawn, with its aura applied once. */
    @Test
    void afterItsRespawnItLooksTheSame() {
        world.spells.catalog.putTemplate(GHOST_LOOK, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_TRANSFORM, 1, 0, 1, 1,
                100f, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, SMITH + 1, 0, 0);
        world.objectMgr.creatures.put(SMITH + 1, new CreatureTemplate(SMITH + 1, "Ghost", GHOST, MONSTER, HEALTH, 1, 0, "",
                "", 0));
        addon(new CreatureAddon(0, SITS, 1, 0, List.of(GLOW, GHOST_LOOK)));
        Creature c = smith(2);
        c.respawnDelayMs = 5_000;
        c.corpseDelayMs = 60_000;
        run(300);
        int look = seen(c, UpdateFields.UNIT_FIELD_DISPLAYID);
        world.engage(c, p);
        run(200);
        c.setHealth(0);
        world.onCreatureKilledBySpell(p, c);
        run(7_000);
        assertTrue(c.alive());
        assertEquals(look, seen(c, UpdateFields.UNIT_FIELD_DISPLAYID));
        assertEquals(SITS, seen(c, UpdateFields.UNIT_FIELD_BYTES_1) & 0xFF);
        assertEquals(1, c.auras.stream().filter(a -> a.spellId() == GLOW).count());
        assertEquals(50, c.getInt(UpdateFields.UNIT_FIELD_RESISTANCES));
    }

    @Test
    void anInvisibleNpcStaysOutOfView() {
        addon(new CreatureAddon(0, 0, 1, 0, List.of(UNSEEN, 98_765)));
        Creature c = smith(2);
        run(300);
        assertTrue(c.hasAura(UNSEEN));
        assertFalse(client.session().hasSeen(c.guid));
    }

    /** TP-SL34-146: the fire shield burns the one it fights, never the creature itself. */
    @Test
    void aFireShieldBurnsTheEnemyAndNotItsOwner() {
        world.spells.catalog.putTemplate(FIRE_SHIELD, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_PERIODIC_TRIGGER_SPELL, 1,
                0, 0, 0, 100f, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, BURN, 0, 0, 0, 3_000, 0, 0);
        world.spells.rules.noteDuration(FIRE_SHIELD, UNTIL_CANCELLED);
        spell(BURN, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 20);
        world.spells.rules.auraTargets.put(BURN, new AuraTargets.Row(0, 0, 0, new int[] {2, 0, 0}, new int[] {22, 0, 0},
                new int[] {15, 0, 0}));
        addon(new CreatureAddon(0, 0, 1, 0, List.of(FIRE_SHIELD)));
        Creature c = smith(2);
        int health = p.health();
        run(7_000);
        assertEquals(HEALTH, c.health());
        assertEquals(health, p.health(), "nobody fights yet");
        world.engage(c, p);
        p.victim = 0;
        c.setFloat(UpdateFields.UNIT_FIELD_MINDAMAGE, 0);
        c.setFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE, 0);
        client.clear();
        run(45_000);
        assertEquals(HEALTH, c.health());
        assertTrue(casts(c, BURN) >= 14, "the client sees the flames strike as long as the fight lasts");
        assertTrue(p.health() < health);
    }

    /** TP-SL34-379: a fire shield that burned for ten minutes with nobody near strikes the newcomer at its own pace. */
    @Test
    void whatAnAuraMissedWhileNobodyWasNearIsNotMadeUpFor() {
        world.spells.catalog.putTemplate(FIRE_SHIELD, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_PERIODIC_TRIGGER_SPELL, 1,
                0, 0, 0, 100f, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, BURN, 0, 0, 0, 3_000, 0, 0);
        world.spells.rules.noteDuration(FIRE_SHIELD, UNTIL_CANCELLED);
        spell(BURN, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 20);
        world.spells.rules.auraTargets.put(BURN, new AuraTargets.Row(0, 0, 0, new int[] {2, 0, 0}, new int[] {22, 0, 0},
                new int[] {15, 0, 0}));
        addon(new CreatureAddon(0, 0, 1, 0, List.of(FIRE_SHIELD)));
        Creature c = smith(2);
        run(3_500);
        world.advanceMs(600_000);
        world.engage(c, p);
        client.clear();
        run(9_000);
        long struck = casts(c, BURN);
        assertTrue(struck >= 3 && struck <= 4, "one every three seconds, not " + struck);
    }

    /** TP-SL34-148: a buff that EventAI casts at the spawn is there from the first sight, stays, and is back after a respawn. */
    @Test
    void aBuffFromTheSpawnStaysOn() {
        world.spells.rules.noteDuration(GLOW, UNTIL_CANCELLED);
        world.objectMgr.creatures.put(SMITH, new CreatureTemplate(SMITH, "Smith", 100, FRIENDLY, HEALTH, 1, 0, "EventAI",
                "", 0));
        world.objectMgr.eventAiStore.put(SMITH, row(EventAi.EVENT_SPAWNED, 0, 0, 0, 0, 0,
                act(EventAi.ACTION_CAST, GLOW, EventAi.TARGET_SELF, EventAi.CAST_TRIGGERED | EventAi.CAST_AURA_NOT_PRESENT)));
        Creature c = smith(20);
        assertEquals(GLOW, seen(c, UpdateFields.UNIT_FIELD_AURA));
        run(40_000);
        assertEquals(GLOW, seen(c, UpdateFields.UNIT_FIELD_AURA));
        c.respawnDelayMs = 5_000;
        c.corpseDelayMs = 60_000;
        c.setHealth(0);
        world.onCreatureKilledBySpell(p, c);
        run(7_000);
        assertTrue(c.alive());
        assertEquals(GLOW, seen(c, UpdateFields.UNIT_FIELD_AURA));
        assertEquals(50, c.getInt(UpdateFields.UNIT_FIELD_RESISTANCES));
    }

    private void addon(CreatureAddon row) {
        world.objectMgr.models.addons.byEntry.put(SMITH, row);
    }

    private Creature smith(float away) {
        Creature c = world.objectMgr.spawnCreature(SMITH, p.mapId, p.x + away, p.y, p.z, (float) Math.PI, world.scripts);
        map.add(c);
        client.session().revealNearby(world);
        return c;
    }

    /** What the client shows: the last update of the field, or else the create. */
    private int seen(Creature c, int field) {
        for (int i = client.opcodes.size() - 1; i >= 0; i--) {
            byte[] raw = update(client.opcodes.get(i), client.payloads.get(i));
            Integer value = raw == null ? null : field(new WowBuffer(raw), c.guid, field);
            if (value != null) {
                return value;
            }
        }
        throw new AssertionError("the client never heard of this creature");
    }

    private static byte[] update(int opcode, byte[] payload) {
        if (opcode != Opcodes.SMSG_COMPRESSED_UPDATE_OBJECT) {
            return opcode == Opcodes.SMSG_UPDATE_OBJECT ? payload : null;
        }
        byte[] raw = new byte[WowClientDouble.u32le(payload, 0)];
        Inflater zip = new Inflater();
        zip.setInput(payload, 4, payload.length - 4);
        try {
            zip.inflate(raw);
        } catch (DataFormatException e) {
            throw new AssertionError(e);
        } finally {
            zip.end();
        }
        return raw;
    }

    /** Null when the packet is about something else, or an update that leaves the field alone. */
    private static Integer field(WowBuffer b, long guid, int field) {
        b.getU32();
        b.getU8();
        int type = b.getU8();
        boolean create = type == UpdateBuilder.UPDATETYPE_CREATE_OBJECT2;
        if (!create && type != UpdateBuilder.UPDATETYPE_VALUES || b.getPackedGuid() != guid) {
            return null;
        }
        if (create) {
            b.getU8();
            int flags = b.getU8();
            if ((flags & Unit.UPDATEFLAG_LIVING) != 0) {
                MovementInfo.readC2s(b);
                IntStream.range(0, 8).forEach(speed -> b.getFloat());
            }
            if ((flags & Unit.UPDATEFLAG_HIGHGUID) != 0) {
                b.getU32();
            }
        }
        int[] mask = new int[b.getU8()];
        for (int k = 0; k < mask.length; k++) {
            mask[k] = b.getU32();
        }
        Integer value = create ? 0 : null;
        for (int f = 0; f < mask.length * 32; f++) {
            if ((mask[f / 32] & 1 << f % 32) != 0) {
                int v = b.getU32();
                value = f == field ? Integer.valueOf(v) : value;
            }
        }
        return value;
    }
}
