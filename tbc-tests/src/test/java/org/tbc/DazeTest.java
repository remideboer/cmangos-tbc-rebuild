package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tbc.common.Conf;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.training.TravelDonkey;
import org.tbc.world.world.MeleeHitService;
import org.tbc.world.world.World;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-858 to 861 (D-66): a blow in the back dazes whoever runs away. */
class DazeTest extends NpcScriptFixture {
    private static final int DAZED = 1604;
    private static final int MOUNTED = 21;
    private static final int BLOWS = 400;
    private static final float WEST = (float) Math.PI;
    private static final float EAST = 0f;

    @TempDir
    Path dir;
    private Creature foe;

    /** With the dice of the real server. */
    @Override
    World create() {
        try {
            Path conf = Files.writeString(dir.resolve("world.conf"), "TickMetrics = 0\n");
            return new World(Conf.load(conf, null), null, null, null);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The foe stands east of the player. */
    @BeforeEach
    void dazed() {
        world.spells.catalog.putTemplate(DAZED, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_DECREASE_SPEED, 1, 0,
                -50, -50, 100f, 0, 0, 0, 4_000, SpellEngine.EFFECT_DISPEL_MECHANIC, 0, 0, 0, 0, 0, 0, 0, 0, 0,
                0, MOUNTED, 0);
        foe = npc(MONSTER, 2);
        foe.level = 60;
        p.level = 60;
    }

    /** TP-SL34-858: the client shows the debuff and runs at half speed. */
    @Test
    void aBlowInTheBackDazes() {
        look(WEST);
        assertTrue(blowsUntilDazed() < BLOWS);
        assertEquals(1, casts(foe, DAZED));
        assertEquals(3.5f, runSpeed(), 0.01f);
        map.remove(foe);
        run(4_500);
        assertFalse(p.hasAura(DAZED));
        assertEquals(7f, runSpeed(), 0.01f);
    }

    /** TP-SL34-859: not from the front, and not by a creature that a player controls. */
    @Test
    void whoFacesTheEnemyIsNotDazed() {
        look(EAST);
        assertEquals(BLOWS, blowsUntilDazed());
        look(WEST);
        foe.setInt(UpdateFields.UNIT_FIELD_FLAGS, Unit.UNIT_FLAG_PLAYER_CONTROLLED);
        assertEquals(BLOWS, blowsUntilDazed());
    }

    /** TP-SL34-860: blows alone do not end a ride; the first daze throws the rider off. */
    @Test
    void aDazedRiderFallsOffTheDonkey() {
        look(EAST);
        p.spells.add(TravelDonkey.SPELL);
        map.remove(foe);
        client.castSpell(world, TravelDonkey.SPELL, 1, 0);
        run(TravelDonkey.CAST_MS + 200);
        assertTrue(p.mounted);
        map.add(foe);
        assertEquals(BLOWS, blowsUntilDazed());
        assertTrue(p.mounted);
        look(WEST);
        client.clear();
        assertTrue(blowsUntilDazed() < BLOWS);
        assertFalse(p.mounted);
        assertFalse(p.hasAura(TravelDonkey.SPELL));
        assertEquals(p.guid, new WowBuffer(client.payload(Opcodes.SMSG_DISMOUNT)).getPackedGuid());
        run(100);
        assertEquals(0, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_MOUNTDISPLAYID));
        assertEquals(3.5f, runSpeed(), 0.01f);
    }

    /** TP-SL34-861: a companion is dazed like a player; another creature is not. */
    @Test
    void aCompanionIsDazedToo() {
        Creature body = npc(1, 0);
        body.level = 60;
        body.o = WEST;
        body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 500_000);
        body.setHealth(500_000);
        for (int i = 0; i < BLOWS; i++) {
            MeleeHitService.applyCreatureVsCreature(world, foe, body);
        }
        assertFalse(body.hasAura(DAZED));
        body.representedCharacter = p;
        int i = 0;
        for (; i < BLOWS && !body.hasAura(DAZED); i++) {
            body.o = WEST;
            MeleeHitService.applyCreatureVsCreature(world, foe, body);
        }
        assertTrue(i < BLOWS);
        assertEquals(1, casts(foe, DAZED));
    }

    private void look(float orientation) {
        client.heartbeat(world, p.x, p.y, p.z, orientation);
    }

    private int blowsUntilDazed() {
        for (int i = 0; i < BLOWS; i++) {
            MeleeHitService.applyCreatureVsPlayer(world, foe, p);
            if (p.hasAura(DAZED)) {
                return i;
            }
        }
        return BLOWS;
    }

    private float runSpeed() {
        List<byte[]> all = packets(Opcodes.SMSG_FORCE_RUN_SPEED_CHANGE);
        byte[] last = all.getLast();
        return org.tbc.bdd.WowClientDouble.floatle(last, last.length - 4);
    }
}
