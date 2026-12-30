package org.tbc;

import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.Content;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Posture;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.MovementInfo;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Slice 7 spell P0 wire beyond the Gherkin: kill path parity, cast timer, cooldowns, auras. */
class Slice07P0Test {
    private static final Account ACC =
            new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    private static final int FIREBALL = 133;

    /** Fireball rank 1: Spell.dbc CastingTimeIndex 16 → SpellCastTimes.dbc 1500 ms. */
    private static final int FIREBALL_CAST_MS = 1500;

    /**
     * TP-COMP-016 — CMaNGOS SendMessageToSet: a nearby observer receives SPELL_GO + SPELLNONMELEEDAMAGELOG
     * for the caster's Fireball (not caster-session-only).
     */
    @Test
    void tpComp016NearbyObserverWhenCasterFireballShouldReceiveSpellGoAndDamageLog() {
        World world = World.inMemory();
        WowClientDouble caster = new WowClientDouble();
        WowClientDouble observer = new WowClientDouble();
        Player p = mageWithFireball(world, caster);
        Account accB = new Account(2, "WATCH", new byte[40], 3, 1, "Win", "x86");
        observer.connect(accB);
        Player createdB = world.characters.create(accB.id(), "Watch", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        observer.login(world, createdB.guid);
        Player watch = observer.session().player();
        float ox = watch.x;
        float oy = watch.y;
        watch.relocate(p.x + 2f, p.y, p.z, p.o);
        world.map(p.mapId, p.instanceId).reindex(watch, ox, oy);
        Creature c = kobold(world, p);
        caster.clear();
        observer.clear();
        caster.castSpell(world, FIREBALL, 1, c.guid);
        world.tick(FIREBALL_CAST_MS);
        assertTrue(caster.saw(Opcodes.SMSG_SPELL_GO));
        assertTrue(caster.saw(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG));
        assertTrue(observer.saw(Opcodes.SMSG_SPELL_GO), "nearby observer must see SPELL_GO");
        assertTrue(observer.saw(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG),
                "nearby observer must see combat log damage line");
    }

    /**
     * TP-SL07-003 — Spell::prepare sends SMSG_SPELL_START with the cast timer and only Spell::update
     * (SPELL_STATE_PREPARING, m_timer reaches 0) runs cast(): TakePower, effects, SMSG_SPELL_GO, damage log.
     */
    @Test
    void tpSl07CastTimeDelaysSpellGo() {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        Player p = mageWithFireball(world, client);
        Creature c = kobold(world, p);
        int manaBefore = p.power();
        int hpBefore = c.health();
        client.clear();
        client.castSpell(world, FIREBALL, 1, c.guid);
        byte[] start = client.payload(Opcodes.SMSG_SPELL_START);
        int off = WowClientDouble.skipPackedGuid(start, 0);
        off = WowClientDouble.skipPackedGuid(start, off);
        assertEquals(FIREBALL, WowClientDouble.u32le(start, off));
        assertEquals(FIREBALL_CAST_MS, WowClientDouble.u32le(start, off + 4 + 1 + 2));
        assertFalse(client.saw(Opcodes.SMSG_SPELL_GO));
        assertEquals(manaBefore, p.power());
        world.tick(FIREBALL_CAST_MS - 100);
        assertFalse(client.saw(Opcodes.SMSG_SPELL_GO));
        assertEquals(hpBefore, c.health());
        world.tick(100);
        assertTrue(client.saw(Opcodes.SMSG_SPELL_GO));
        assertTrue(client.saw(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG));
        assertTrue(c.health() < hpBefore);
        assertEquals(manaBefore - 30, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_POWER1));
    }

    /**
     * TP-SL07-013 — Unit::DealDamage / AttackedBy: a harmful spell hit puts the creature in combat
     * (SMSG_ATTACKSTART creature→player) and switches AI from wander to chase.
     */
    @Test
    void tpSl07SpellHitShouldEngageCreature() {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        Player p = mageWithFireball(world, client);
        Creature c = kobold(world, p);
        assertFalse(c.inCombat);
        client.clear();
        client.castSpell(world, FIREBALL, 1, c.guid);
        world.tick(FIREBALL_CAST_MS);
        assertTrue(c.alive());
        assertTrue(c.health() < c.maxHealth());
        assertTrue(c.inCombat);
        assertEquals(p.guid, c.victim);
        assertTrue(c.threatManager.threatOf(p) > 0f);
        boolean sawCreatureStart = false;
        for (int i = 0; i < client.opcodes.size(); i++) {
            if (client.opcodes.get(i) != Opcodes.SMSG_ATTACKSTART) {
                continue;
            }
            byte[] payload = client.payloads.get(i);
            if (payload.length >= 16
                    && WowClientDouble.u64le(payload, 0) == c.guid
                    && WowClientDouble.u64le(payload, 8) == p.guid) {
                sawCreatureStart = true;
            }
        }
        assertTrue(sawCreatureStart);
        assertEquals(org.tbc.world.ai.MotionMaster.CHASE, c.motion.type());
    }

    /** TP-SL07-011 — Unit::DealDamage → Unit::Kill for spell damage too: XP log, PLAYER_XP, lootable corpse. */
    @Test
    void tpSl07SpellKillRewardsAndLoots() {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        Player p = mageWithFireball(world, client);
        Creature c = kobold(world, p);
        c.setHealth(1);
        client.clear();
        client.castSpell(world, FIREBALL, 1, c.guid);
        world.tick(FIREBALL_CAST_MS);
        assertFalse(c.alive());
        byte[] log = client.payload(Opcodes.SMSG_LOG_XPGAIN);
        assertEquals(22, log.length);
        assertEquals(c.guid, WowClientDouble.u64le(log, 0));
        assertEquals(3, WowClientDouble.u32le(log, 8));
        assertEquals(3, client.valuesField(p.guid, UpdateFields.PLAYER_XP));
        client.clear();
        client.loot(world, c.guid);
        assertTrue(client.saw(Opcodes.SMSG_LOOT_RESPONSE));
    }

    /**
     * TP-SL07-004 / TP-SL07-012 — Spell::update: caster position differs from the cast position while the
     * timer runs and SPELL_INTERRUPT_FLAG_MOVEMENT is set → cancel(): SendInterrupted (SMSG_SPELL_FAILURE +
     * SMSG_SPELL_FAILED_OTHER to the set) and SendCastResult(SPELL_FAILED_INTERRUPTED) to the caster.
     */
    @Test
    void tpSl07MovingCancelsCastBar() {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        Player p = mageWithFireball(world, client);
        Creature c = kobold(world, p);
        int manaBefore = p.power();
        int hpBefore = c.health();
        client.clear();
        client.castSpell(world, FIREBALL, 1, c.guid);
        world.tick(500);
        client.heartbeat(world, p.x + 1f, p.y, p.z, p.o);
        world.tick(100);

        byte[] res = client.payload(Opcodes.SMSG_CAST_RESULT);
        assertEquals(FIREBALL, WowClientDouble.u32le(res, 0));
        assertEquals(SPELL_FAILED_INTERRUPTED, res[4] & 0xFF);
        assertEquals(1, res[5] & 0xFF, "castCount echoed");
        byte[] fail = client.payload(Opcodes.SMSG_SPELL_FAILURE);
        int off = WowClientDouble.skipPackedGuid(fail, 0);
        assertEquals(FIREBALL, WowClientDouble.u32le(fail, off));
        assertEquals(SPELL_FAILED_INTERRUPTED, fail[off + 4] & 0xFF);
        assertEquals(off + 5, fail.length);
        byte[] other = client.payload(Opcodes.SMSG_SPELL_FAILED_OTHER);
        int off2 = WowClientDouble.skipPackedGuid(other, 0);
        assertEquals(FIREBALL, WowClientDouble.u32le(other, off2));
        assertEquals(off2 + 4, other.length, "no result byte");

        world.tick(FIREBALL_CAST_MS);
        assertFalse(client.saw(Opcodes.SMSG_SPELL_GO), "cancelled cast never lands");
        assertEquals(manaBefore, p.power());
        assertEquals(hpBefore, c.health());
    }

    /**
     * TP-SL07-010 — HandleCancelCastOpcode: InterruptNonMeleeSpells while SPELL_STATE_PREPARING
     * → same cancel() as movement (CAST_RESULT INTERRUPTED + SPELL_FAILURE, no GO).
     */
    @Test
    void tpSl07CancelCast() {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        Player p = mageWithFireball(world, client);
        Creature c = kobold(world, p);
        int manaBefore = p.power();
        int hpBefore = c.health();
        client.clear();
        client.castSpell(world, FIREBALL, 1, c.guid);
        world.tick(500);
        org.tbc.common.WowBuffer cancel = new org.tbc.common.WowBuffer(4);
        cancel.putU32(FIREBALL);
        client.handle(world, Opcodes.CMSG_CANCEL_CAST, cancel.array());

        byte[] res = client.payload(Opcodes.SMSG_CAST_RESULT);
        assertEquals(FIREBALL, WowClientDouble.u32le(res, 0));
        assertEquals(SPELL_FAILED_INTERRUPTED, res[4] & 0xFF);
        assertTrue(client.saw(Opcodes.SMSG_SPELL_FAILURE));
        world.tick(FIREBALL_CAST_MS);
        assertFalse(client.saw(Opcodes.SMSG_SPELL_GO), "cancelled cast never lands");
        assertEquals(manaBefore, p.power());
        assertEquals(hpBefore, c.health());
    }

    /**
     * TP-SL07-010 — HandleCancelAutoRepeatSpellOpcode: InterruptSpell(CURRENT_AUTOREPEAT_SPELL).
     * Do not send SMSG_CANCEL_AUTO_REPEAT (client would loop). Spell.dbc 5019 Shoot is the armed wand repeat.
     */
    @Test
    void tpSl07CancelAutoRepeatSpellStopsRepeatWithoutReply() {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        Player p = mageWithFireball(world, client);
        world.spells.armAutoRepeat(p.guid);
        assertTrue(world.spells.hasAutoRepeat(p.guid));
        client.clear();
        client.handle(world, Opcodes.CMSG_CANCEL_AUTO_REPEAT_SPELL, new byte[0]);
        assertFalse(world.spells.hasAutoRepeat(p.guid), "CURRENT_AUTOREPEAT_SPELL cleared");
        assertFalse(client.saw(Opcodes.SMSG_CANCEL_AUTO_REPEAT),
                "do not send SMSG_CANCEL_AUTO_REPEAT");
    }

    /**
     * TP-SL07-010 — HandleUseItemOpcode / CastItemUseSpell: Hearthstone item 6948 ON_USE spell 8690.
     * Spell.dbc CastingTimeIndex 7 → SpellCastTimes.dbc 10000 ms on SMSG_SPELL_START. The player does
     * not know 8690; item use is not CMSG_CAST_SPELL.
     */
    @Test
    void tpSl07UseItemHearthstone() {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        Player p = mageWithFireball(world, client);
        int slot = p.firstFreeBagSlot();
        Item hs = new Item(world.nextItemGuid(), HEARTHSTONE_ITEM);
        hs.slot = slot;
        p.items.put((int) hs.guid, hs);

        client.clear();
        WowBuffer use = new WowBuffer(20);
        use.putU8(INVENTORY_SLOT_BAG_0);
        use.putU8(slot);
        use.putU8(0);
        use.putU8(1);
        use.putU64(UpdateBuilder.itemGuid(hs));
        use.putU32(0);
        client.handle(world, Opcodes.CMSG_USE_ITEM, use.array());

        assertTrue(client.saw(Opcodes.SMSG_SPELL_START));
        byte[] start = client.payload(Opcodes.SMSG_SPELL_START);
        int off = WowClientDouble.skipPackedGuid(start, 0);
        off = WowClientDouble.skipPackedGuid(start, off);
        assertEquals(HEARTHSTONE_SPELL, WowClientDouble.u32le(start, off));
        assertEquals(1, start[off + 4] & 0xFF);
        assertEquals(HEARTHSTONE_CAST_MS, WowClientDouble.u32le(start, off + 4 + 1 + 2));
        assertFalse(client.saw(Opcodes.SMSG_SPELL_GO), "10 s bar still running");
    }

    /**
     * TP-SL07-010 complete — after the 10 s bar, SPELL_GO + MSG_MOVE_TELEPORT_ACK to homebind
     * (Spell::cast TakeCastItem / NearTeleportTo). Same-map hearth.
     */
    @Test
    void tpSl07UseItemHearthstoneCompletesToHomebind() {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        Player p = mageWithFireball(world, client);
        p.setHomebindToLocation(p.mapId, 12, -9115.27f, 423.261f, 92.5f);
        p.relocate(-9000f, 100f, 80f, 0f);
        int slot = p.firstFreeBagSlot();
        Item hs = new Item(world.nextItemGuid(), HEARTHSTONE_ITEM);
        hs.slot = slot;
        p.items.put((int) hs.guid, hs);

        client.clear();
        WowBuffer use = new WowBuffer(20);
        use.putU8(INVENTORY_SLOT_BAG_0);
        use.putU8(slot);
        use.putU8(0);
        use.putU8(1);
        use.putU64(UpdateBuilder.itemGuid(hs));
        use.putU32(0);
        client.handle(world, Opcodes.CMSG_USE_ITEM, use.array());
        assertTrue(client.saw(Opcodes.SMSG_SPELL_START));
        assertFalse(client.saw(Opcodes.SMSG_SPELL_GO));

        world.advanceMs(HEARTHSTONE_CAST_MS);
        world.tick(HEARTHSTONE_CAST_MS);

        assertTrue(client.saw(Opcodes.SMSG_SPELL_GO));
        assertTrue(client.saw(Opcodes.MSG_MOVE_TELEPORT_ACK));
        assertEquals(-9115.27f, p.x, 0.01f);
        assertEquals(423.261f, p.y, 0.01f);
        assertEquals(92.5f, p.z, 0.01f);
        assertTrue(p.items.containsKey((int) hs.guid), "hearthstone charges 0 — not consumed");
    }

    /**
     * CMSG_USE_ITEM Tough Jerky 117 → Food 433 APPLY_AURA MOD_REGEN; expendable charges −1 consumes
     * one from the stack; first Amplitude heals (+17).
     */
    @Test
    void tpSl07UseItemToughJerkyConsumesAndHeals() {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        Player p = mageWithFireball(world, client);
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        p.setHealth(40);
        int slot = p.firstFreeBagSlot();
        Item jerky = new Item(world.nextItemGuid(), Content.ITEM_TOUGH_JERKY);
        jerky.slot = slot;
        jerky.count = 3;
        p.items.put((int) jerky.guid, jerky);

        client.clear();
        WowBuffer use = new WowBuffer(20);
        use.putU8(INVENTORY_SLOT_BAG_0);
        use.putU8(slot);
        use.putU8(0);
        use.putU8(1);
        use.putU64(UpdateBuilder.itemGuid(jerky));
        use.putU32(0);
        client.handle(world, Opcodes.CMSG_USE_ITEM, use.array());

        assertTrue(client.saw(Opcodes.SMSG_SPELL_GO));
        assertEquals(2, jerky.count);
        assertEquals(1, p.auras.stream().filter(a -> a.spellId() == SpellEngine.SPELL_FOOD).count());

        world.advanceMs(2_000);
        world.tick(2_000);
        assertEquals(46, p.health(), "17 per 5s is 6 health after 2s, not the whole tick");
        world.advanceMs(3_000);
        world.tick(3_000);
        assertEquals(57, p.health());
    }

    /**
     * TP-SL07-022 — Food 433 AuraInterruptFlags STANDING_CANCELS: use sits; stand cancels aura
     * (CMaNGOS SetStandState → RemoveAurasWithInterruptFlags); ticks stop.
     */
    @Test
    void tpSl07FoodSitAndStandShouldCancelAura() {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        Player p = mageWithFireball(world, client);
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        p.setHealth(40);
        int slot = p.firstFreeBagSlot();
        Item jerky = new Item(world.nextItemGuid(), Content.ITEM_TOUGH_JERKY);
        jerky.slot = slot;
        jerky.count = 1;
        p.items.put((int) jerky.guid, jerky);

        client.clear();
        WowBuffer use = new WowBuffer(20);
        use.putU8(INVENTORY_SLOT_BAG_0);
        use.putU8(slot);
        use.putU8(0);
        use.putU8(1);
        use.putU64(UpdateBuilder.itemGuid(jerky));
        use.putU32(0);
        client.handle(world, Opcodes.CMSG_USE_ITEM, use.array());

        assertEquals(Posture.UNIT_STAND_STATE_SIT, p.posture.standState());
        assertEquals(Posture.UNIT_STAND_STATE_SIT,
                client.valuesField(p.guid, UpdateFields.UNIT_FIELD_BYTES_1) & 0xFF);
        assertEquals(Posture.UNIT_STAND_STATE_SIT, client.payload(Opcodes.SMSG_STANDSTATE_UPDATE)[0] & 0xFF);
        assertTrue(p.auras.stream().anyMatch(a -> a.spellId() == SpellEngine.SPELL_FOOD));

        WowBuffer stand = new WowBuffer(4);
        stand.putU32(Posture.UNIT_STAND_STATE_STAND);
        client.handle(world, Opcodes.CMSG_STANDSTATECHANGE, stand.array());

        assertTrue(p.posture.isStanding());
        assertFalse(p.auras.stream().anyMatch(a -> a.spellId() == SpellEngine.SPELL_FOOD));
        int hpAfterStand = p.health();
        world.advanceMs(SpellEngine.FOOD_AMPLITUDE_MS);
        world.tick(SpellEngine.FOOD_AMPLITUDE_MS);
        assertEquals(hpAfterStand, p.health());
    }

    /**
     * TP-SL07-022 — Sitting while eating; MOVEFLAG_FORWARD stands and cancels food
     * (CMaNGOS MovementHandler SetStandState STAND).
     */
    @Test
    void tpSl07FoodMoveShouldStandAndCancelAura() {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        Player p = mageWithFireball(world, client);
        int slot = p.firstFreeBagSlot();
        Item jerky = new Item(world.nextItemGuid(), Content.ITEM_TOUGH_JERKY);
        jerky.slot = slot;
        jerky.count = 1;
        p.items.put((int) jerky.guid, jerky);

        WowBuffer use = new WowBuffer(20);
        use.putU8(INVENTORY_SLOT_BAG_0);
        use.putU8(slot);
        use.putU8(0);
        use.putU8(1);
        use.putU64(UpdateBuilder.itemGuid(jerky));
        use.putU32(0);
        client.handle(world, Opcodes.CMSG_USE_ITEM, use.array());
        assertEquals(Posture.UNIT_STAND_STATE_SIT, p.posture.standState());

        WowBuffer hb = new WowBuffer(64);
        hb.putU32(MovementInfo.MOVEFLAG_FORWARD);
        hb.putU8(0);
        hb.putU32(1);
        hb.putFloat(p.x + 1f);
        hb.putFloat(p.y);
        hb.putFloat(p.z);
        hb.putFloat(p.o);
        hb.putU32(0);
        client.handle(world, Opcodes.MSG_MOVE_HEARTBEAT, hb.array());

        assertTrue(p.posture.isStanding());
        assertFalse(p.auras.stream().anyMatch(a -> a.spellId() == SpellEngine.SPELL_FOOD));
    }

    /**
     * CMSG_USE_ITEM Refreshing Spring Water 159 → Drink 430 MOD_POWER_REGEN; last stack destroys the item.
     */
    @Test
    void tpSl07UseItemWaterConsumesLastAndRestoresMana() {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        Player p = mageWithFireball(world, client);
        p.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 200);
        p.setPower(10);
        int slot = p.firstFreeBagSlot();
        Item water = new Item(world.nextItemGuid(), Content.ITEM_REFRESHING_SPRING_WATER);
        water.slot = slot;
        water.count = 1;
        p.items.put((int) water.guid, water);

        client.clear();
        WowBuffer use = new WowBuffer(20);
        use.putU8(INVENTORY_SLOT_BAG_0);
        use.putU8(slot);
        use.putU8(0);
        use.putU8(1);
        use.putU64(UpdateBuilder.itemGuid(water));
        use.putU32(0);
        client.handle(world, Opcodes.CMSG_USE_ITEM, use.array());

        assertTrue(client.saw(Opcodes.SMSG_SPELL_GO));
        assertEquals(Posture.UNIT_STAND_STATE_SIT,
                client.valuesField(p.guid, UpdateFields.UNIT_FIELD_BYTES_1) & 0xFF);
        assertEquals(Posture.UNIT_STAND_STATE_SIT, client.payload(Opcodes.SMSG_STANDSTATE_UPDATE)[0] & 0xFF);
        assertFalse(p.items.containsKey((int) water.guid));

        // Drink is amount/5 per second (42 mana per 5s), same as UpdateManaRegen, not one lump.
        world.advanceMs(2_000);
        world.tick(2_000);
        assertEquals(26, p.power());
        world.advanceMs(3_000);
        world.tick(3_000);
        assertEquals(52, p.power());
    }

    /** Player.h INVENTORY_SLOT_BAG_0 — backpack / equipped in CMSG_USE_ITEM bagIndex. */
    private static final int INVENTORY_SLOT_BAG_0 = 255;
    /** locales_item 6948 Hearthstone; item_template spellid_1 8690. */
    private static final int HEARTHSTONE_ITEM = 6948;
    /** Spell.dbc 8690 CastingTimeIndex 7. */
    private static final int HEARTHSTONE_SPELL = 8690;
    private static final int HEARTHSTONE_CAST_MS = 10_000;

    private static final int SPELL_FAILED_INTERRUPTED = 0x25;

    /**
     * TP-SL07-005 — Spell::prepare AddGCD(StartRecoveryCategory 133, 1500 ms) at cast start; CheckCast
     * HasGCD → SPELL_FAILED_NOT_READY (0x3F) for any spell in that category until it expires. Nothing is
     * sent for the GCD itself (Player::AddGCD updateClient=false; the client runs its own GCD timer).
     */
    @Test
    void tpSl07GlobalCooldownRefusesRecast() {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        Player p = mageWithFireball(world, client);
        p.spells.add(LESSER_HEAL);
        p.spells.add(SpellEngine.FROST_NOVA);
        client.clear();
        client.castSpell(world, SpellEngine.FROST_NOVA, 1, p.guid);
        assertTrue(client.saw(Opcodes.SMSG_SPELL_GO));
        assertFalse(client.saw(Opcodes.SMSG_SPELL_COOLDOWN), "no cooldown packet for a plain GCD");
        client.clear();
        world.advanceMs(100);
        world.tick(100);

        client.castSpell(world, LESSER_HEAL, 2, p.guid);

        byte[] res = client.payload(Opcodes.SMSG_CAST_RESULT);
        assertEquals(LESSER_HEAL, WowClientDouble.u32le(res, 0));
        assertEquals(SPELL_FAILED_NOT_READY, res[4] & 0xFF);
        assertEquals(2, res[5] & 0xFF);
        assertFalse(client.saw(Opcodes.SMSG_SPELL_START));
        world.advanceMs(1400);
        world.tick(1400);
        client.clear();
        client.castSpell(world, LESSER_HEAL, 3, p.guid);
        assertTrue(client.saw(Opcodes.SMSG_SPELL_START), "GCD over → accepted");
        assertFalse(client.saw(Opcodes.SMSG_CAST_RESULT));
    }

    private static final int LESSER_HEAL = 2050;
    private static final int FROST_NOVA = 122;
    /** Spell.dbc RecoveryTime for Frost Nova rank 1. */
    private static final int FROST_NOVA_RECOVERY_MS = 25_000;
    private static final int SPELL_FAILED_NOT_READY = 0x3F;

    /**
     * TP-SL07-005 — Spell::cast → AddCooldown(RecoveryTime); CheckCast IsSpellReady → NOT_READY.
     * No SMSG_SPELL_COOLDOWN on a normal cast (the client mirrors Spell.dbc). GCD 1500 ms is shorter
     * than the 25 s recovery, so after the GCD the spell is still blocked.
     */
    @Test
    void tpSl07RecoveryTimeRefusesRecast() {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        Player p = mageWithFireball(world, client);
        p.spells.add(FROST_NOVA);
        client.clear();
        client.castSpell(world, FROST_NOVA, 1, p.guid);
        assertTrue(client.saw(Opcodes.SMSG_SPELL_GO));
        assertFalse(client.saw(Opcodes.SMSG_SPELL_COOLDOWN), "client tracks RecoveryTime from Spell.dbc");
        world.advanceMs(org.tbc.world.spell.SpellCooldowns.GCD_NORMAL_MS);
        world.tick(org.tbc.world.spell.SpellCooldowns.GCD_NORMAL_MS);
        client.clear();
        client.castSpell(world, FROST_NOVA, 2, p.guid);
        byte[] res = client.payload(Opcodes.SMSG_CAST_RESULT);
        assertEquals(FROST_NOVA, WowClientDouble.u32le(res, 0));
        assertEquals(SPELL_FAILED_NOT_READY, res[4] & 0xFF);
        assertEquals(2, res[5] & 0xFF);
        assertFalse(client.saw(Opcodes.SMSG_SPELL_START));
        world.advanceMs(FROST_NOVA_RECOVERY_MS - org.tbc.world.spell.SpellCooldowns.GCD_NORMAL_MS);
        world.tick(FROST_NOVA_RECOVERY_MS - org.tbc.world.spell.SpellCooldowns.GCD_NORMAL_MS);
        client.clear();
        client.castSpell(world, FROST_NOVA, 3, p.guid);
        assertTrue(client.saw(Opcodes.SMSG_SPELL_GO), "RecoveryTime over → accepted");
        assertFalse(client.saw(Opcodes.SMSG_CAST_RESULT));
    }

    /**
     * TP-SL07-005 — remaining RecoveryTime survives LogoutPlayer save / login via character_spell_cooldown
     * (in-memory: PlayerPersist copy). SendInitialSpells writes the leftover ms; recast is still NOT_READY.
     */
    @Test
    void tpSl07CooldownSurvivesRelog() {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        Player p = mageWithFireball(world, client);
        p.spells.add(FROST_NOVA);
        client.castSpell(world, FROST_NOVA, 1, p.guid);
        long guid = p.guid;
        client.session().logout(world, true);
        WowClientDouble again = new WowClientDouble();
        again.connect(ACC);
        again.login(world, guid);
        byte[] spells = again.payload(Opcodes.SMSG_INITIAL_SPELLS);
        int[] cd = initialSpellCooldown(spells, FROST_NOVA);
        assertTrue(cd[0] > 0 && cd[0] <= FROST_NOVA_RECOVERY_MS, "remaining ms " + cd[0]);
        assertEquals(0, cd[1], "itemId");
        assertEquals(0, cd[2], "category");
        Player p2 = again.session().player();
        p2.spells.add(FROST_NOVA);
        again.clear();
        again.castSpell(world, FROST_NOVA, 2, p2.guid);
        byte[] res = again.payload(Opcodes.SMSG_CAST_RESULT);
        assertEquals(FROST_NOVA, WowClientDouble.u32le(res, 0));
        assertEquals(SPELL_FAILED_NOT_READY, res[4] & 0xFF);
    }

    /**
     * TP-SL07-017 — Player::_SaveAuras / _LoadAuras: persistable buffs (Frost Armor 168)
     * survive LogoutPlayer save and the next create-self (character_aura / PlayerPersist).
     */
    @Test
    void tpSl07AuraSurvivesRelog() {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        Player p = mageWithFireball(world, client);
        p.spells.add(FROST_ARMOR);
        int armorBefore = p.getInt(UpdateFields.UNIT_FIELD_RESISTANCES);
        client.castSpell(world, FROST_ARMOR, 1, p.guid);
        assertEquals(FROST_ARMOR, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_AURA));
        assertEquals(armorBefore + 30, p.getInt(UpdateFields.UNIT_FIELD_RESISTANCES));
        long expireBefore = p.auras.stream()
                .filter(a -> a.spellId() == FROST_ARMOR)
                .mapToLong(Unit.Aura::expireAtMs)
                .findFirst()
                .orElse(0L);
        assertTrue(expireBefore > world.nowMs());
        long guid = p.guid;
        client.session().logout(world, true);

        WowClientDouble again = new WowClientDouble();
        again.connect(ACC);
        again.login(world, guid);
        Player loaded = again.session().player();
        Map<Integer, Integer> self = again.selfCreateValues();
        assertEquals(FROST_ARMOR, self.getOrDefault(UpdateFields.UNIT_FIELD_AURA, 0).intValue(),
                "create-self still shows Frost Armor");
        assertTrue(loaded.hasAura(FROST_ARMOR));
        assertEquals(armorBefore + 30, loaded.getInt(UpdateFields.UNIT_FIELD_RESISTANCES));
        long expireAfter = loaded.auras.stream()
                .filter(a -> a.spellId() == FROST_ARMOR)
                .mapToLong(Unit.Aura::expireAtMs)
                .findFirst()
                .orElse(0L);
        assertEquals(expireBefore, expireAfter, "remaintime preserved across save/load");
    }

    /**
     * TP-SL07-017 — after create-self, SendAuraDuration so the buff bar shows remaining time
     * (not 0s permanent). CMaNGOS SpellAuraHolder::SendAuraDuration on load.
     */
    @Test
    void tpSl07AuraDurationSurvivesRelog() {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        Player p = mageWithFireball(world, client);
        p.spells.add(FROST_ARMOR);
        client.castSpell(world, FROST_ARMOR, 1, p.guid);
        long expireBefore = p.auras.stream()
                .filter(a -> a.spellId() == FROST_ARMOR)
                .mapToLong(Unit.Aura::expireAtMs)
                .findFirst()
                .orElse(0L);
        long remainBefore = expireBefore - world.nowMs();
        assertTrue(remainBefore > 0);
        long guid = p.guid;
        client.session().logout(world, true);

        WowClientDouble again = new WowClientDouble();
        again.connect(ACC);
        again.login(world, guid);
        assertTrue(again.saw(Opcodes.SMSG_UPDATE_AURA_DURATION),
                "login must SendAuraDuration for timed restored buffs");
        byte[] dur = again.payload(Opcodes.SMSG_UPDATE_AURA_DURATION);
        assertEquals(0, dur[0] & 0xFF, "Frost Armor slot");
        int remainWire = WowClientDouble.u32le(dur, 1);
        assertTrue(remainWire > remainBefore - 5_000 && remainWire <= remainBefore + 5_000,
                "remain ≈ " + remainBefore + " was " + remainWire);

        Player loaded = again.session().player();
        again.clear();
        world.advanceMs(remainWire + 1);
        world.tick(1);
        assertFalse(loaded.hasAura(FROST_ARMOR), "timed buff must still expire after remain");
        assertEquals(0, again.valuesField(loaded.guid, UpdateFields.UNIT_FIELD_AURA));
    }

    private static final int FROST_ARMOR = 168;
    /** SpellDuration.dbc for DurationIndex 30 (Frost Armor rank 1) — 30 minutes. */
    private static final int FROST_ARMOR_DURATION_MS = 1_800_000;
    /** SpellAuraDefines AFLAG_EFFECT_0 | AFLAG_CANCELABLE for a positive one-effect buff. */
    private static final int AFLAG_VISIBLE_CANCELABLE = 0x11;

    /**
     * TP-SL07-006 — Aura::_AddAura writes UNIT_FIELD_AURA / FLAGS / LEVELS / APPLICATIONS and
     * SendAuraDuration (SMSG_UPDATE_AURA_DURATION slot u8 + remaining ms u32) to the target.
     */
    @Test
    void tpSl07AuraSlotVisible() {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        Player p = mageWithFireball(world, client);
        p.spells.add(FROST_ARMOR);
        client.clear();
        client.castSpell(world, FROST_ARMOR, 1, p.guid);
        assertEquals(FROST_ARMOR, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_AURA));
        assertEquals(AFLAG_VISIBLE_CANCELABLE, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_AURAFLAGS) & 0xFF);
        assertEquals(p.level, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_AURALEVELS) & 0xFF);
        assertEquals(0, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_AURAAPPLICATIONS) & 0xFF);
        byte[] dur = client.payload(Opcodes.SMSG_UPDATE_AURA_DURATION);
        assertEquals(0, dur[0] & 0xFF, "slot");
        assertEquals(FROST_ARMOR_DURATION_MS, WowClientDouble.u32le(dur, 1));
    }

    /**
     * TP-SL07-007 — Unit::_UpdateSpells → holder duration reaches 0 → RemoveAura AURA_REMOVE_BY_EXPIRE.
     * Slot VALUES go back to 0; the holder is gone (modifier unapplied).
     */
    @Test
    void tpSl07AuraExpires() {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        Player p = mageWithFireball(world, client);
        p.spells.add(FROST_ARMOR);
        client.castSpell(world, FROST_ARMOR, 1, p.guid);
        assertEquals(FROST_ARMOR, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_AURA));
        client.clear();
        world.advanceMs(FROST_ARMOR_DURATION_MS);
        world.tick(FROST_ARMOR_DURATION_MS);
        assertEquals(0, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_AURA));
        assertFalse(p.hasAura(FROST_ARMOR), "holder removed (AURA_REMOVE_BY_EXPIRE)");
    }

    /**
     * TP-SL07-016 — CMSG_CANCEL_AURA (right-click buff): RemoveAura must reverse modifiers and
     * push UNIT_FIELD_RESISTANCES so the character sheet drops Frost Armor's +30 armor.
     */
    @Test
    void tpSl07CancelAuraRemovesFrostArmorStats() {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        Player p = mageWithFireball(world, client);
        p.spells.add(FROST_ARMOR);
        int armorBefore = p.getInt(UpdateFields.UNIT_FIELD_RESISTANCES);
        client.castSpell(world, FROST_ARMOR, 1, p.guid);
        assertEquals(armorBefore + 30, p.getInt(UpdateFields.UNIT_FIELD_RESISTANCES));
        assertEquals(armorBefore + 30, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_RESISTANCES));
        client.clear();
        WowBuffer cancel = new WowBuffer(4);
        cancel.putU32(FROST_ARMOR);
        client.handle(world, Opcodes.CMSG_CANCEL_AURA, cancel.array());
        assertFalse(p.hasAura(FROST_ARMOR));
        assertEquals(0, p.getInt(UpdateFields.UNIT_FIELD_AURA));
        assertEquals(armorBefore, p.getInt(UpdateFields.UNIT_FIELD_RESISTANCES),
                "server armor must reverse on cancel");
        assertEquals(armorBefore, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_RESISTANCES),
                "client sheet must receive VALUES clearing the armor buff");
    }

    /**
     * TP-SL07-021 — Cancel Battle Shout (MOD_ATTACK_POWER): reverse AP mods on the wire.
     * Same general path as Frost Armor cancel — sendAuraStatValues, not resistance-only.
     */
    @Test
    void tpSl07CancelAuraRemovesBattleShoutAttackPowerMods() {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        Player p = mageWithFireball(world, client);
        p.spells.add(SpellEngine.BATTLE_SHOUT);
        int apBefore = p.getInt(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS);
        client.castSpell(world, SpellEngine.BATTLE_SHOUT, 1, p.guid);
        assertEquals(apBefore + 305, p.getInt(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS));
        assertEquals(apBefore + 305, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS),
                "cast must push ATTACK_POWER_MODS VALUES");
        client.clear();
        WowBuffer cancel = new WowBuffer(4);
        cancel.putU32(SpellEngine.BATTLE_SHOUT);
        client.handle(world, Opcodes.CMSG_CANCEL_AURA, cancel.array());
        assertFalse(p.hasAura(SpellEngine.BATTLE_SHOUT));
        assertEquals(apBefore, p.getInt(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS),
                "server AP mods must reverse on cancel");
        assertEquals(apBefore, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS),
                "client sheet must receive VALUES clearing AP buff");
    }

    private static final int FROSTBOLT = 116;
    /** SpellDuration fallback when DurationIndex unset — matches SpellEngine.auraDurationMs. */
    private static final int DEBUFF_DURATION_FALLBACK_MS = 30_000;

    /**
     * TP-SL07-015 — Debuff on another unit (Faerie Fire / Frostbolt): caster saw UNIT_FIELD_AURA via
     * apply VALUES; on AURA_REMOVE_BY_EXPIRE the same observers must get slot cleared (not stuck at 0s).
     * Creature holders must expire too — not only players.
     */
    @Test
    void tpSl07DebuffExpireClearsAuraForCaster() {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        Player p = mageWithFireball(world, client);
        p.spells.add(FROSTBOLT);
        Creature c = kobold(world, p);
        client.castSpell(world, FROSTBOLT, 1, c.guid);
        assertEquals(FROSTBOLT, client.valuesField(c.guid, UpdateFields.UNIT_FIELD_AURA));
        assertTrue(c.hasAura(FROSTBOLT));
        client.clear();
        world.advanceMs(DEBUFF_DURATION_FALLBACK_MS);
        world.tick(1);
        assertEquals(0, client.valuesField(c.guid, UpdateFields.UNIT_FIELD_AURA),
                "caster must receive VALUES clearing the expired debuff slot");
        assertFalse(c.hasAura(FROSTBOLT));
    }

    /**
     * TP-SL07-015 — Caster also gets SMSG_CLEAR_EXTRA_AURA_INFO (packed target guid + spell id)
     * on expire — SpellAuraHolder::ClearExtraAuraInfo.
     */
    @Test
    void tpSl07DebuffExpireClearsExtraAuraInfoForCaster() {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        Player p = mageWithFireball(world, client);
        p.spells.add(FROSTBOLT);
        Creature c = kobold(world, p);
        client.castSpell(world, FROSTBOLT, 1, c.guid);
        client.clear();
        world.advanceMs(DEBUFF_DURATION_FALLBACK_MS);
        world.tick(1);
        assertTrue(client.saw(Opcodes.SMSG_CLEAR_EXTRA_AURA_INFO));
        byte[] clear = client.payload(Opcodes.SMSG_CLEAR_EXTRA_AURA_INFO);
        int off = WowClientDouble.skipPackedGuid(clear, 0);
        assertEquals(FROSTBOLT, WowClientDouble.u32le(clear, off));
    }

    private static final int UNSTABLE_AFFLICTION = 30108;

    /**
     * TP-SL07-008 — Aura::Update m_isPeriodic → PeriodicTick from Unit::_UpdateSpells in the world
     * loop (not SpellEngine.tickPeriodic from a test). combat-log.md SMSG_PERIODICAURALOG + HEALTH VALUES.
     */
    @Test
    void tpSl07PeriodicTickFromWorldLoop() {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        Player p = mageWithFireball(world, client);
        p.spells.add(UNSTABLE_AFFLICTION);
        Creature c = kobold(world, p);
        int hpBefore = c.health();
        client.castSpell(world, UNSTABLE_AFFLICTION, 1, c.guid);
        assertTrue(c.hasAura(UNSTABLE_AFFLICTION));
        client.clear();
        world.advanceMs(SpellEngine.UA_AMPLITUDE_MS);
        world.tick(SpellEngine.UA_AMPLITUDE_MS);
        assertTrue(client.saw(Opcodes.SMSG_PERIODICAURALOG));
        byte[] log = client.payload(Opcodes.SMSG_PERIODICAURALOG);
        int off = WowClientDouble.skipPackedGuid(log, 0);
        off = WowClientDouble.skipPackedGuid(log, off);
        assertEquals(UNSTABLE_AFFLICTION, WowClientDouble.u32le(log, off));
        assertEquals(1, WowClientDouble.u32le(log, off + 4));
        assertEquals(3, WowClientDouble.u32le(log, off + 8), "SPELL_AURA_PERIODIC_DAMAGE");
        assertEquals(hpBefore, client.valuesField(c.guid, UpdateFields.UNIT_FIELD_HEALTH));
    }

    private static final int DRAIN_LIFE = SpellEngine.DRAIN_LIFE;

    /**
     * TP-SL07-009 — Spell::handle_immediate channeled → SendChannelStart; cancel → SendChannelUpdate(0).
     * MSG_CHANNEL_START/UPDATE packed caster GUID (chat.md / Spell.cpp).
     */
    @Test
    void tpSl07ChannelStartAndUpdate() {
        World world = World.inMemory();
        WowClientDouble client = new WowClientDouble();
        Player p = mageWithFireball(world, client);
        p.spells.add(DRAIN_LIFE);
        Creature c = kobold(world, p);
        client.clear();
        client.castSpell(world, DRAIN_LIFE, 1, c.guid);
        assertTrue(client.saw(Opcodes.MSG_CHANNEL_START));
        byte[] start = client.payload(Opcodes.MSG_CHANNEL_START);
        int off = WowClientDouble.skipPackedGuid(start, 0);
        assertEquals(DRAIN_LIFE, WowClientDouble.u32le(start, off));
        assertEquals(SpellEngine.DRAIN_LIFE_DURATION_MS, WowClientDouble.u32le(start, off + 4));
        client.clear();
        org.tbc.common.WowBuffer cancel = new org.tbc.common.WowBuffer(4);
        cancel.putU32(DRAIN_LIFE);
        client.handle(world, Opcodes.CMSG_CANCEL_CHANNELLING, cancel.array());
        assertTrue(client.saw(Opcodes.MSG_CHANNEL_UPDATE));
        byte[] upd = client.payload(Opcodes.MSG_CHANNEL_UPDATE);
        int uoff = WowClientDouble.skipPackedGuid(upd, 0);
        assertEquals(0, WowClientDouble.u32le(upd, uoff), "time 0 on cancel");
        assertFalse(p.channeling);
    }

    /** login-burst.md SMSG_INITIAL_SPELLS: unk u8, spellCount u16, spells, cooldownCount u16, then entries. */
    private static int[] initialSpellCooldown(byte[] p, int spellId) {
        int off = 1;
        int n = p[off] & 0xFF | ((p[off + 1] & 0xFF) << 8);
        off += 2 + n * 4;
        int cdn = p[off] & 0xFF | ((p[off + 1] & 0xFF) << 8);
        off += 2;
        for (int i = 0; i < cdn; i++) {
            int id = p[off] & 0xFF | ((p[off + 1] & 0xFF) << 8);
            int item = p[off + 2] & 0xFF | ((p[off + 3] & 0xFF) << 8);
            int cat = p[off + 4] & 0xFF | ((p[off + 5] & 0xFF) << 8);
            int remain = WowClientDouble.u32le(p, off + 6);
            if (id == spellId) {
                return new int[]{remain, item, cat};
            }
            off += 14;
        }
        return new int[]{0, 0, 0};
    }

    private static Player mageWithFireball(World world, WowClientDouble client) {
        client.connect(ACC);
        Player created = world.characters.create(ACC.id(), "Pyro", 1, 8, 0, 1, 1, 1, 1, 0, world.objectMgr);
        client.login(world, created.guid);
        Player p = client.session().player();
        p.spells.add(FIREBALL);
        return p;
    }

    private static Creature kobold(World world, Player p) {
        Creature c = world.objectMgr.spawnCreature(6, 0, p.x, p.y, p.z, p.o, world.scripts);
        world.map(p.mapId, p.instanceId).add(c);
        return c;
    }
}
