package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.content.Content;
import org.tbc.world.entity.Corpse;
import org.tbc.world.combat.GearWear;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Posture;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.map.GraveyardManager;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.pvp.AvBattlefield;
import org.tbc.world.pvp.PvpObjectives;
import org.tbc.world.spell.AuraRemoval;
import org.tbc.world.spell.AuraSlots;
import org.tbc.world.spell.Rebirth;
import org.tbc.world.spell.SpellCastPackets;
import org.tbc.world.spell.SpellCastTargets;
import org.tbc.world.world.Broadcaster;
import org.tbc.world.world.DeathAuras;
import org.tbc.world.world.Teleports;
import org.tbc.world.world.World;

/**
 * From death to life for a player: leaving the body, the way to the graveyard, the ghost, the walk back, the spirit
 * healer, and an offer of a priest or a stone. Layout: spec/03-protocol/packets/death.md
 *
 * <p>Changes when: the rules for dying, for the ghost or for coming back change.
 * <p>Works with: {@link Corpse} (the body that stays behind), {@link GraveyardManager} (the nearest graveyard),
 * {@link Rebirth} (Soulstone, Ankh and other ways to get up at once), {@link AuraSlots} (which auras a death takes),
 * {@link PvpObjectives} (the auras of a ghost and of resurrection sickness).
 */
public final class DeathHandler {
    /** CMaNGOS defaultGraveyardA — WorldSafeLocs id 4 when no area/zone/map link. */
    public static final int GY_ELWYNN_MAP = 0;
    public static final float GY_ELWYNN_X = -9115.27f;
    public static final float GY_ELWYNN_Y = 423.261f;
    public static final float GY_ELWYNN_Z = 92.5f;
    public static final int CORPSE_RECLAIM_DELAY_FIRST_MS = 30_000;
    public static final float CORPSE_RECLAIM_RADIUS = 39f;
    /** Player::KillPlayer — 6 × MINUTE × IN_MILLISECONDS. */
    public static final int DEATH_TIMER_MS = 6 * 60 * 1000;

    private DeathHandler() {}

    public static void register(OpcodeTable t) {
        t.register(Opcodes.CMSG_REPOP_REQUEST, (s, w, in) -> repop(s, w))
                .register(Opcodes.MSG_CORPSE_QUERY, (s, w, in) -> query(s, w))
                .register(Opcodes.CMSG_RECLAIM_CORPSE, DeathHandler::reclaim)
                .register(Opcodes.CMSG_SELF_RES, (s, w, in) -> selfRes(s, w))
                .register(Opcodes.CMSG_RESURRECT_RESPONSE, DeathHandler::resurrectResponse)
                .register(Opcodes.CMSG_SPIRIT_HEALER_ACTIVATE, DeathHandler::spiritHealerActivate)
                .register(Opcodes.CMSG_AREA_SPIRIT_HEALER_QUEUE, (s, w, in) -> spiritHealer(s, w))
                .register(Opcodes.CMSG_AREA_SPIRIT_HEALER_QUERY, DeathHandler::areaSpiritQuery);
    }

    /** PLAYER_FIELD_BYTES byte 0 (OFFSET_FLAGS): display time till auto release spirit. */
    public static final int PLAYER_FIELD_BYTE_RELEASE_TIMER = 0x08;

    /**
     * Player::KillPlayer — SendMoveRoot(true), release-timer byte on non-instance maps,
     * 6-minute death timer; no corpse yet. Callable on a unit already at 0 HP (JUST_DIED).
     */
    public static void killPlayer(WorldSession s, World world) {
        killPlayer(s, world, true);
    }

    /** {@code gearSuffers}: false for a fall out of the world. */
    public static void killPlayer(WorldSession s, World world, boolean gearSuffers) {
        Player p = s.player();
        if (p.ghost || p.deathTimerEndsAtMs != 0) {
            return;
        }
        p.setHealth(0);
        p.laidDown = true;
        if (gearSuffers) {
            gearSuffers(s, p);
        }
        DeathAuras.clear(world, p);
        p.sendMoveRoot(true);
        // Non-instance maps only (death.md); continents 0/1/530.
        if (p.mapId == 0 || p.mapId == 1 || p.mapId == 530) {
            p.deathTimerEndsAtMs = world.nowMs() + DEATH_TIMER_MS;
            p.setInt(UpdateFields.PLAYER_FIELD_BYTES,
                    p.getInt(UpdateFields.PLAYER_FIELD_BYTES) | PLAYER_FIELD_BYTE_RELEASE_TIMER);
            var upd = UpdateBuilder.maybeCompress(
                    UpdateBuilder.values(p, UpdateFields.UNIT_FIELD_HEALTH, UpdateFields.PLAYER_FIELD_BYTES));
            s.send(upd.opcode(), upd.payload());
        } else {
            p.deathTimerEndsAtMs = 0;
        }
        // BattleGroundAV::HandleKillPlayer — UpdateScore(victim team, -1).
        if (p.mapId == 30) {
            int team = p.team == 469 ? AvBattlefield.TEAM_ALLIANCE : AvBattlefield.TEAM_HORDE;
            world.av.onPlayerDeath(team);
            for (int[] ws : world.av.drainWorldStates()) {
                WowBuffer buf = new WowBuffer(8);
                buf.putU32(ws[0]);
                buf.putU32(ws[1]);
                s.send(Opcodes.SMSG_UPDATE_WORLD_STATE, buf.array());
            }
        }
    }

    /** Ten percent off everything the dead player wears. */
    public static void gearSuffers(WorldSession s, Player p) {
        boolean lostDurability = false;
        for (int slot = 0; slot < Player.EQUIPMENT_SLOT_END; slot++) {
            Item it = p.itemAt(0, slot);
            if (it == null || it.maxDurability <= 0) {
                continue;
            }
            int before = it.durability;
            p.durability.durabilityLoss(it, 0.10);
            if (it.durability == before) {
                continue;
            }
            lostDurability = true;
            var itemUpd = UpdateBuilder.maybeCompress(
                    UpdateBuilder.valuesItem(it, UpdateFields.ITEM_FIELD_DURABILITY));
            s.send(itemUpd.opcode(), itemUpd.payload());
        }
        if (lostDurability) {
            s.send(Opcodes.SMSG_DURABILITY_DAMAGE_DEATH, new byte[0]);
        }
    }

    /** Player Update: m_deathTimer expired → BuildPlayerRepop + RepopAtGraveyard. */
    public static void tickDeathTimers(World world) {
        long now = world.nowMs();
        for (Player p : world.maps.playersOnline()) {
            if (p.session == null || p.deathTimerEndsAtMs == 0 || now < p.deathTimerEndsAtMs) {
                continue;
            }
            if (p.ghost || p.alive()) {
                p.deathTimerEndsAtMs = 0;
                continue;
            }
            repop(p.session, world);
        }
    }

    public static void repop(WorldSession s, World world) {
        Player p = s.player();
        if (p.alive() || p.ghost) {
            return;
        }
        p.deathTimerEndsAtMs = 0;
        float deathX = p.x;
        float deathY = p.y;
        float deathZ = p.z;
        p.setGhost(true);
        p.ghostTimeMs = world.nowMs();
        p.setHealth(1);
        p.posture.stand();
        p.posture.setBytes1MiscFlags(Posture.UNIT_BYTE1_FLAG_ALWAYS_STAND);
        // BuildPlayerRepop: clear the release timer byte; unroot unless still immobilized
        // (UNIT_STAT_ROOT / stun from auras — KillPlayer's force-root packet alone does not set it).
        p.setInt(UpdateFields.PLAYER_FIELD_BYTES,
                p.getInt(UpdateFields.PLAYER_FIELD_BYTES) & ~PLAYER_FIELD_BYTE_RELEASE_TIMER);
        if (!p.rooted()) {
            p.sendMoveRoot(false);
        }
        Corpse corpse = new Corpse();
        corpse.ownerGuid = p.guid;
        corpse.mapId = p.mapId;
        corpse.relocate(deathX, deathY, deathZ, p.o);
        corpse.expireAtMs = world.nowMs() + Corpse.RESURRECTABLE_MS;
        p.corpse = corpse;
        world.corpses.put(p.guid, corpse);
        if (p.auras.stream().noneMatch(a -> a.spellId() == PvpObjectives.GHOST_AURA)) {
            p.auras.add(new Unit.Aura(PvpObjectives.GHOST_AURA, 0, 1));
        }
        toGraveyard(s, world);
        sendWaterWalk(s, true);
        sendGhostValues(s, p);
        WowBuffer delay = new WowBuffer(4);
        delay.putU32(CORPSE_RECLAIM_DELAY_FIRST_MS);
        s.send(Opcodes.SMSG_CORPSE_RECLAIM_DELAY, delay.array());
        query(s, world);
        s.send(Opcodes.SMSG_SPELL_GO, SpellCastPackets.encodeGo(
                p.guid, p.guid, PvpObjectives.GHOST_AURA, world.nowMs(), new SpellCastTargets()));
    }

    /** Player::RepopAtGraveyard: to the graveyard nearest to where the player is, dead or alive. */
    public static void toGraveyard(WorldSession s, World world) {
        Player p = s.player();
        p.deathTimerEndsAtMs = 0;
        int flag = world.terrain.area(p.mapId, p.x, p.y);
        int areaId = world.areas.areaId(flag);
        int zoneId = world.areas.zoneId(flag);
        if (areaId == 0 && p.zoneClient != 0) {
            areaId = world.areas.areaId(p.zoneClient);
            zoneId = world.areas.zoneId(p.zoneClient);
        }
        // createinfo.zone is often a sub-area (Sunstrider 3431); resolve parent for AREALINK.
        if (zoneId == 0 && p.zoneId != 0) {
            zoneId = world.areas.zoneId(p.zoneId);
            if (zoneId == 0) {
                zoneId = p.zoneId;
            }
            if (areaId == 0) {
                areaId = world.areas.areaId(p.zoneId);
                if (areaId == 0) {
                    areaId = p.zoneId;
                }
            }
        }
        GraveyardManager.Loc gy = world.graveyards.closest(p.mapId, p.x, p.y, p.z, p.team,
                areaId, zoneId);
        if (gy != null) {
            // CMaNGOS Player::RepopAtGraveyard → TeleportTo(safe_loc xyz); do not re-snap Z via maps
            // (Teldrassil/platform graves can sample a lower cloud layer).
            Teleports.teleport(world, p, gy.map(), gy.x(), gy.y(), gy.z(), gy.o());
            if (p.alive() && !p.ghost) {
                return; // the spirit healer on the minimap is for the dead
            }
            WowBuffer loc = new WowBuffer(16);
            loc.putU32(gy.map());
            loc.putFloat(gy.x());
            loc.putFloat(gy.y());
            loc.putFloat(gy.z());
            s.send(Opcodes.SMSG_DEATH_RELEASE_LOC, loc.array());
        }
    }

    /** Relog while {@link Player#ghost}: recreate BuildPlayerRepop visuals before create-self. */
    public static void restoreGhostOnLogin(WorldSession s) {
        Player p = s.player();
        if (!p.ghost) {
            return;
        }
        p.setGhost(true);
        p.setHealth(1);
        p.posture.stand();
        p.posture.setBytes1MiscFlags(Posture.UNIT_BYTE1_FLAG_ALWAYS_STAND);
        if (p.auras.stream().noneMatch(a -> a.spellId() == PvpObjectives.GHOST_AURA)) {
            p.auras.add(new Unit.Aura(PvpObjectives.GHOST_AURA, 0, 1));
            AuraSlots.applyVisible(p, PvpObjectives.GHOST_AURA, Math.max(1, p.level), 1);
        }
        WowBuffer delay = new WowBuffer(4);
        delay.putU32(CORPSE_RECLAIM_DELAY_FIRST_MS);
        s.send(Opcodes.SMSG_CORPSE_RECLAIM_DELAY, delay.array());
    }

    /** HandlePlayerLogin after Map::Add: CastSpell(8326) + SetWaterWalk so the client enters ghost view. */
    public static void castGhostAfterCreateSelf(WorldSession s, World world) {
        Player p = s.player();
        if (!p.ghost) {
            return;
        }
        s.send(Opcodes.SMSG_SPELL_GO, SpellCastPackets.encodeGo(
                p.guid, p.guid, PvpObjectives.GHOST_AURA, world.nowMs(), new SpellCastTargets()));
        sendWaterWalk(s, true);
    }

    /** HandleCorpseQueryOpcode: a ghost outside is pointed to the entrance of the dungeon its corpse lies in. */
    public static void query(WorldSession s, World world) {
        Player p = s.player();
        if (p.corpse == null) {
            s.send(Opcodes.MSG_CORPSE_QUERY, new byte[]{0});
            return;
        }
        Corpse corpse = p.corpse;
        WowBuffer q = new WowBuffer(32);
        q.putU8(1);
        GraveyardManager.Loc at = p.mapId == corpse.mapId ? null : world.instances.entrance(corpse.mapId);
        if (at == null) {
            at = new GraveyardManager.Loc(0, corpse.mapId, corpse.x, corpse.y, corpse.z, 0f);
        }
        q.putU32(at.map());
        q.putFloat(at.x());
        q.putFloat(at.y());
        q.putFloat(at.z());
        q.putU32(corpse.mapId);
        s.send(Opcodes.MSG_CORPSE_QUERY, q.array());
    }

    /** ObjectAccessor::RemoveOldCorpses. world-loop.md WUPDATE_CORPSES. */
    public static void removeOldCorpses(World world) {
        long now = world.nowMs();
        var it = world.corpses.entrySet().iterator();
        while (it.hasNext()) {
            var e = it.next();
            Corpse corpse = e.getValue();
            if (corpse == null || !corpse.expired(now)) {
                continue;
            }
            Player owner = world.maps.playerByGuid(e.getKey());
            if (owner != null && owner.corpse == corpse) {
                owner.corpse = null;
            }
            it.remove();
        }
    }

    public static void reclaim(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() >= 8) {
            in.getU64();
        }
        Player p = s.player();
        if (!p.ghost || p.corpse == null) {
            return;
        }
        if (world.nowMs() < p.ghostTimeMs + CORPSE_RECLAIM_DELAY_FIRST_MS) {
            return;
        }
        if (p.distance2d(p.corpse) > CORPSE_RECLAIM_RADIUS) {
            return;
        }
        resurrect(s, world, p);
        int max = p.maxHealth() == 0 ? 100 : p.maxHealth();
        p.setHealth(max / 2);
    }

    /** A ghost that walks into the dungeon of its corpse gets up at the entrance, with half its health and mana. */
    public static void reviveAtEntrance(WorldSession s, World world) {
        Player p = s.player();
        if (!p.ghost || p.corpse == null || p.corpse.mapId != p.mapId) {
            return;
        }
        resurrect(s, world, p);
        reviveHalf(s, p);
    }

    public static void spiritHealer(WorldSession s, World world) {
        Player p = s.player();
        resurrect(s, world, p);
        reviveHalf(s, p);
        GearWear.spiritHealer(p);
        if (p.level >= 11) {
            p.auras.add(new Unit.Aura(PvpObjectives.SICKNESS, 0, 1));
            s.send(Opcodes.SMSG_SPELL_GO, SpellCastPackets.encodeGo(
                    p.guid, p.guid, PvpObjectives.SICKNESS, world.nowMs(), new SpellCastTargets()));
        }
    }

    /** HandleSpiritHealerActivateOpcode: the yes in the window of the healer. */
    private static void spiritHealerActivate(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        if (in.remaining() >= Long.BYTES && world.content.npcs.find(p, world.map(p.mapId, p.instanceId), in.getU64(),
                Content.UNIT_NPC_FLAG_SPIRITHEALER) != null) {
            spiritHealer(s, world);
        }
    }

    /**
     * HandleAreaSpiritHealerQueryOpcode + Creature::SendAreaSpiritHealerQueryOpcode.
     * Must be on a BG map; healer must be spirit service.
     */
    public static void areaSpiritQuery(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        int map = p.mapId;
        boolean bg = map == 489 || map == 529 || map == 30 || map == 566;
        if (!bg) {
            return;
        }
        long guid = in.remaining() >= 8 ? in.getU64() : 0;
        Creature unit = Content.creature(world.map(p.mapId, p.instanceId), guid);
        if (unit == null) {
            return;
        }
        int flags = unit.npcFlags;
        if ((flags & (UNIT_NPC_FLAG_SPIRITHEALER | UNIT_NPC_FLAG_SPIRITGUIDE)) == 0) {
            return;
        }
        // No channeled resurrect spell yet → nextResurrectMs = 0.
        WowBuffer data = new WowBuffer(12);
        data.putU64(unit.guid);
        data.putU32(0);
        s.send(Opcodes.SMSG_AREA_SPIRIT_HEALER_TIME, data.array());
    }

    static final int UNIT_NPC_FLAG_SPIRITHEALER = 0x00004000;
    static final int UNIT_NPC_FLAG_SPIRITGUIDE = 0x00008000;

    /** WorldSession::HandleSelfResOpcode — cast PLAYER_SELF_RES_SPELL then clear. */
    public static void selfRes(WorldSession s, World world) {
        Player p = s.player();
        int spellId = p.getInt(UpdateFields.PLAYER_SELF_RES_SPELL);
        if (spellId == 0 || p.alive() && !p.ghost) {
            return;
        }
        p.setInt(UpdateFields.PLAYER_SELF_RES_SPELL, 0);
        Broadcaster.nearbyAndSelf(world.mapOf(p), p, GameMap.VISIBILITY, Opcodes.SMSG_SPELL_GO, SpellCastPackets.encodeGo(
                p.guid, p.guid, spellId, world.nowMs(), new SpellCastTargets()));
        Rebirth.Life life = Rebirth.use(world.spells, p, spellId, world.nowMs(), s::send);
        if (life != null) {
            resurrect(s, world, p);
            getsUp(world, p, life);
        }
    }

    private static void getsUp(World world, Player p, Rebirth.Life life) {
        Rebirth.getsUp(p, life);
        var bars = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, UpdateFields.UNIT_FIELD_HEALTH,
                UpdateFields.UNIT_FIELD_POWER1, UpdateFields.UNIT_FIELD_POWER2, UpdateFields.UNIT_FIELD_POWER4,
                UpdateFields.UNIT_FIELD_BYTES_1));
        Broadcaster.nearbyAndSelf(world.mapOf(p), p, GameMap.VISIBILITY, bars.opcode(), bars.payload());
    }

    /** Player::SendResurrectRequest — stores pending data and emits SMSG_RESURRECT_REQUEST. */
    public static void offerResurrect(WorldSession s, long casterGuid, String name,
                                      boolean spiritHealer, int health, int mana) {
        Player p = s.player();
        p.resurrectGuid = casterGuid;
        p.resurrectMap = p.mapId;
        p.resurrectX = p.x;
        p.resurrectY = p.y;
        p.resurrectZ = p.z;
        p.resurrectHealth = health;
        p.resurrectMana = mana;
        s.send(Opcodes.SMSG_RESURRECT_REQUEST, Rebirth.request(casterGuid, name, spiritHealer, false));
    }

    /** WorldSession::HandleResurrectResponseOpcode. */
    public static void resurrectResponse(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 9) {
            return;
        }
        long guid = in.getU64();
        int status = in.getU8();
        Player p = s.player();
        // A ghost keeps one health.
        if (p.alive() && !p.ghost) {
            return;
        }
        if (status == 0) {
            clearResurrectRequest(p);
            return;
        }
        if (p.resurrectGuid != guid) {
            return;
        }
        Rebirth.Life life = new Rebirth.Life(p.resurrectHealth, p.resurrectMana);
        // Player::ResurrectUsingRequestDataInit: to the player who raises it, before anything near the corpse attacks.
        if (Guid.isPlayer(guid)) {
            Teleports.teleport(world, p, p.resurrectMap, p.resurrectX, p.resurrectY, p.resurrectZ, p.o);
        }
        resurrect(s, world, p);
        getsUp(world, p, life);
    }

    private static void reviveHalf(WorldSession s, Player p) {
        int max = p.maxHealth() == 0 ? 100 : p.maxHealth();
        p.setHealth(max / 2);
        p.setInt(UpdateFields.UNIT_FIELD_POWER1, p.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1) / 2);
        p.setInt(UpdateFields.UNIT_FIELD_POWER2, 0);
        p.setInt(UpdateFields.UNIT_FIELD_POWER4, p.getInt(UpdateFields.UNIT_FIELD_MAXPOWER4) / 2);
        var stats = UpdateBuilder.maybeCompress(UpdateBuilder.values(p,
                UpdateFields.UNIT_FIELD_HEALTH,
                UpdateFields.UNIT_FIELD_POWER1,
                UpdateFields.UNIT_FIELD_POWER2,
                UpdateFields.UNIT_FIELD_POWER4,
                UpdateFields.PLAYER_FLAGS));
        s.send(stats.opcode(), stats.payload());
    }

    private static void clearResurrectRequest(Player p) {
        p.resurrectGuid = 0;
        p.resurrectMap = 0;
        p.resurrectX = p.resurrectY = p.resurrectZ = 0;
        p.resurrectHealth = 0;
        p.resurrectMana = 0;
    }

    private static void resurrect(WorldSession s, World world, Player p) {
        // CMaNGOS ResurrectPlayer: RemoveAurasDueToSpell(8326) then AddUpdateCreateObject.
        int ghostSlot = AuraSlots.slotOf(p, PvpObjectives.GHOST_AURA);
        AuraRemoval.cancel(p, PvpObjectives.GHOST_AURA);
        AuraRemoval.unapply(world.spells, p, PvpObjectives.GHOST_AURA);
        p.auras.removeIf(a -> a.spellId() == PvpObjectives.GHOST_AURA);
        if (ghostSlot >= 0) {
            AuraSlots.clearVisible(p, ghostSlot);
            var auraUpd = UpdateBuilder.maybeCompress(UpdateBuilder.values(p,
                    UpdateFields.UNIT_FIELD_AURA + ghostSlot,
                    UpdateFields.UNIT_FIELD_AURAFLAGS + ghostSlot / 4,
                    UpdateFields.UNIT_FIELD_AURALEVELS + ghostSlot / 4,
                    UpdateFields.UNIT_FIELD_AURAAPPLICATIONS + ghostSlot / 4));
            s.send(auraUpd.opcode(), auraUpd.payload());
        }
        clearResurrectRequest(p);
        world.corpses.remove(p.guid);
        p.corpse = null;
        p.deathTimerEndsAtMs = 0;
        p.setInt(UpdateFields.PLAYER_FIELD_BYTES,
                p.getInt(UpdateFields.PLAYER_FIELD_BYTES) & ~PLAYER_FIELD_BYTE_RELEASE_TIMER);
        p.setGhost(false);
        p.posture.stand();
        p.posture.setBytes1MiscFlags(0);
        p.sendMoveRoot(false);
        WowBuffer hide = new WowBuffer(16);
        hide.putU32(0xFFFFFFFF);
        hide.putFloat(0);
        hide.putFloat(0);
        hide.putFloat(0);
        s.send(Opcodes.SMSG_DEATH_RELEASE_LOC, hide.array());
        sendWaterWalk(s, false);
        sendGhostValues(s, p);
        var self = UpdateBuilder.maybeCompress(UpdateBuilder.createUnit(p, true, (int) world.nowMs()));
        s.send(self.opcode(), self.payload());
        NearbyReveal.hideSpiritService(s, world);
    }

    private static void sendGhostValues(WorldSession s, Player p) {
        var upd = UpdateBuilder.maybeCompress(UpdateBuilder.values(p,
                UpdateFields.UNIT_FIELD_HEALTH, UpdateFields.UNIT_FIELD_BYTES_1, UpdateFields.PLAYER_FLAGS));
        s.send(upd.opcode(), upd.payload());
    }

    private static void sendWaterWalk(WorldSession s, boolean water) {
        WowBuffer b = new WowBuffer(16);
        b.putPackedGuid(s.player().guid);
        b.putU32(s.nextMoveOrder());
        s.send(water ? Opcodes.SMSG_MOVE_WATER_WALK : Opcodes.SMSG_MOVE_LAND_WALK, b.array());
    }
}
