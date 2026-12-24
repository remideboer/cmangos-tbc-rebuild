package org.tbc.world.spell;

import org.tbc.common.WowBuffer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpellCastTargetsTest {
    @Test
    void readAndWriteSides() {
        assertEquals(0, SpellCastTargets.read(new WowBuffer(new byte[2])).mask);
        WowBuffer self = new WowBuffer(8);
        self.putU32(0);
        assertEquals(0, SpellCastTargets.read(self).mask);

        WowBuffer unit = new WowBuffer(16);
        unit.putU32(SpellCastTargets.UNIT);
        unit.putPackedGuid(0xABC);
        SpellCastTargets t = SpellCastTargets.read(unit);
        assertEquals(SpellCastTargets.UNIT, t.mask);
        assertEquals(0xABCL, t.unitGuid);

        WowBuffer enemy = new WowBuffer(16);
        enemy.putU32(SpellCastTargets.UNIT_ENEMY);
        enemy.putPackedGuid(7);
        assertEquals(7L, SpellCastTargets.read(enemy).unitGuid);
        WowBuffer miniIn = new WowBuffer(16);
        miniIn.putU32(SpellCastTargets.UNIT_MINIPET);
        miniIn.putPackedGuid(3);
        assertEquals(3L, SpellCastTargets.read(miniIn).unitGuid);

        WowBuffer truncated = new WowBuffer(8);
        truncated.putU32(SpellCastTargets.UNIT);
        assertEquals(0L, SpellCastTargets.read(truncated).unitGuid);

        WowBuffer raid = new WowBuffer(8);
        raid.putU32(0x4);
        assertEquals(0x4, SpellCastTargets.read(raid).mask);
        assertEquals(0L, SpellCastTargets.read(new WowBuffer(raid.array())).unitGuid);

        WowBuffer out = new WowBuffer(16);
        t.write(out);
        SpellCastTargets minipet = new SpellCastTargets();
        minipet.mask = SpellCastTargets.UNIT_MINIPET;
        WowBuffer mp = new WowBuffer(8);
        minipet.write(mp);
        assertEquals(5, mp.size());
        SpellCastTargets none = new SpellCastTargets();
        WowBuffer z = new WowBuffer(8);
        none.write(z);
        assertEquals(4, z.size());
    }

    @Test
    void readWhenGameObjectOrLockedShouldKeepThePackedGuid() {
        WowBuffer go = new WowBuffer(16);
        go.putU32(SpellCastTargets.GAMEOBJECT);
        go.putPackedGuid(0xF11000000000004DL);
        SpellCastTargets read = SpellCastTargets.read(go);
        assertEquals(0xF11000000000004DL, read.gameObjectGuid);
        WowBuffer locked = new WowBuffer(16);
        locked.putU32(SpellCastTargets.LOCKED);
        locked.putPackedGuid(9);
        assertEquals(9L, SpellCastTargets.read(locked).gameObjectGuid);
        WowBuffer both = new WowBuffer(24);
        both.putU32(SpellCastTargets.UNIT | SpellCastTargets.GAMEOBJECT);
        both.putPackedGuid(3);
        both.putPackedGuid(4);
        SpellCastTargets pair = SpellCastTargets.read(both);
        assertEquals(3L, pair.unitGuid);
        assertEquals(4L, pair.gameObjectGuid);
        WowBuffer truncated = new WowBuffer(4);
        truncated.putU32(SpellCastTargets.GAMEOBJECT);
        assertEquals(0L, SpellCastTargets.read(truncated).gameObjectGuid);
        WowBuffer lockedShort = new WowBuffer(4);
        lockedShort.putU32(SpellCastTargets.LOCKED);
        assertEquals(0L, SpellCastTargets.read(lockedShort).gameObjectGuid);
        SpellCastTargets out = new SpellCastTargets();
        out.mask = SpellCastTargets.GAMEOBJECT;
        out.gameObjectGuid = 0xF11000000000004DL;
        WowBuffer written = new WowBuffer(16);
        out.write(written);
        assertEquals(0xF11000000000004DL, SpellCastTargets.read(new WowBuffer(written.array())).gameObjectGuid);
    }

    @Test
    void readAndWriteWhenUnitTargetIncludesDestinationShouldKeepTheFloats() {
        WowBuffer in = new WowBuffer(40);
        in.putU32(SpellCastTargets.UNIT | SpellCastTargets.DEST_LOCATION);
        in.putPackedGuid(0xF13000000000D6C8L);
        in.putFloat(10357.6f);
        in.putFloat(-6369.56f);
        in.putFloat(36.1091f);
        SpellCastTargets t = SpellCastTargets.read(in);
        assertEquals(0, in.remaining());
        assertEquals(0xF13000000000D6C8L, t.unitGuid);
        assertEquals(10357.6f, t.destX, 0.01f);
        assertEquals(-6369.56f, t.destY, 0.01f);
        assertEquals(36.1091f, t.destZ, 0.01f);
        WowBuffer out = new WowBuffer(40);
        t.write(out);
        WowBuffer againIn = new WowBuffer(out.array());
        SpellCastTargets again = SpellCastTargets.read(againIn);
        assertEquals(0, againIn.remaining());
        assertEquals(t.unitGuid, again.unitGuid);
        assertEquals(t.destX, again.destX, 0.01f);
        assertEquals(t.destY, again.destY, 0.01f);
        assertEquals(t.destZ, again.destZ, 0.01f);
        assertTrue((again.mask & SpellCastTargets.DEST_LOCATION) != 0);
    }

    @Test
    void readAndWriteWhenCastCarriesItemSourceAndStringShouldRoundTrip() {
        WowBuffer in = new WowBuffer(64);
        in.putU32(SpellCastTargets.ITEM | SpellCastTargets.SOURCE_LOCATION | SpellCastTargets.STRING);
        in.putPackedGuid(0x4000000000000011L);
        in.putFloat(1.5f);
        in.putFloat(2.5f);
        in.putFloat(3.5f);
        in.putCString("glyph");
        SpellCastTargets t = SpellCastTargets.read(in);
        assertEquals(0, in.remaining());
        assertEquals(0x4000000000000011L, t.itemGuid);
        assertEquals(1.5f, t.srcX, 0.01f);
        assertEquals("glyph", t.targetString);
        WowBuffer out = new WowBuffer(64);
        t.write(out);
        SpellCastTargets again = SpellCastTargets.read(new WowBuffer(out.array()));
        assertEquals(t.itemGuid, again.itemGuid);
        assertEquals(t.srcZ, again.srcZ, 0.01f);
        assertEquals("glyph", again.targetString);

        SpellCastTargets emptyItem = new SpellCastTargets();
        emptyItem.mask = SpellCastTargets.TRADE_ITEM;
        WowBuffer zero = new WowBuffer(8);
        emptyItem.write(zero);
        assertEquals(5, zero.size());

        SpellCastTargets unnamed = new SpellCastTargets();
        unnamed.mask = SpellCastTargets.STRING;
        unnamed.targetString = null;
        WowBuffer blank = new WowBuffer(8);
        unnamed.write(blank);
        assertEquals("", SpellCastTargets.read(new WowBuffer(blank.array())).targetString);

        WowBuffer shortDest = new WowBuffer(8);
        shortDest.putU32(SpellCastTargets.DEST_LOCATION);
        shortDest.putU32(1);
        assertEquals(0f, SpellCastTargets.read(shortDest).destX, 0f);
        WowBuffer shortSrc = new WowBuffer(8);
        shortSrc.putU32(SpellCastTargets.SOURCE_LOCATION);
        assertEquals(0f, SpellCastTargets.read(shortSrc).srcY, 0f);
        WowBuffer shortItem = new WowBuffer(4);
        shortItem.putU32(SpellCastTargets.ITEM);
        assertEquals(0L, SpellCastTargets.read(shortItem).itemGuid);
        WowBuffer shortText = new WowBuffer(4);
        shortText.putU32(SpellCastTargets.STRING);
        assertEquals("", SpellCastTargets.read(shortText).targetString);
    }

    /** Flamestrike and its second spell burn the same spot; a spell without a spot does not invent one. */
    @Test
    void aTriggeredSpellKeepsTheSpot() {
        SpellCastTargets aimed = new SpellCastTargets();
        aimed.dest(1f, 2f, 3f);
        SpellCastTargets next = aimed.passedOn(9L);
        assertEquals(9L, next.unitGuid);
        assertEquals(SpellCastTargets.UNIT | SpellCastTargets.DEST_LOCATION, next.mask);
        assertEquals(3f, next.destZ, 0f);
        assertEquals(SpellCastTargets.UNIT, new SpellCastTargets().passedOn(9L).mask);
    }

    @Test
    void aCopyWritesTheSameBlock() {
        SpellCastTargets aimed = new SpellCastTargets().passedOn(9L);
        aimed.source(4f, 5f, 6f);
        aimed.dest(1f, 2f, 3f);
        WowBuffer first = new WowBuffer(64);
        aimed.write(first);
        WowBuffer second = new WowBuffer(64);
        aimed.copy().write(second);
        org.junit.jupiter.api.Assertions.assertArrayEquals(first.array(), second.array());
    }
}
