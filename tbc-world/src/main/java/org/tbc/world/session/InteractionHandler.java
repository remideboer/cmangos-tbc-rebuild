package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.dbscript.GoScripts;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.loot.CorpseLoot;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.DuelService;
import org.tbc.world.world.Teleports;
import org.tbc.world.world.World;
import org.tbc.world.map.GameMap;
import org.tbc.world.pvp.AbBattlefield;
import org.tbc.world.pvp.AvBattlefield;
import org.tbc.world.pvp.PvpObjectives;
import org.tbc.world.spell.GameObjectUse;
import org.tbc.world.spell.Gathering;

/**
 * What a player does with things and with other players that has no handler of its own: use an object, inspect, duel,
 * switch PvP on, answer a summons, forget a skill (CMaNGOS MiscHandler, DuelHandler).
 *
 * <p>Changes when: one of these packets changes. It is a collection by nature: a subject that grows deserves a handler
 * of its own.
 * <p>Works with: {@link GameObjectUse} and {@link GoScripts} (what using an object does), {@link Gathering} (herbs,
 * ore and locks), {@link PvpObjectives} (flags and banners of a battleground), {@link DuelService} (ends a duel).
 */
public final class InteractionHandler {
    private InteractionHandler() {}

    public static void register(OpcodeTable t) {
        t.register(Opcodes.CMSG_UNLEARN_SKILL, InteractionHandler::unlearnSkill)
                .register(Opcodes.CMSG_GET_MIRRORIMAGE_DATA, InteractionHandler::mirrorImage)
                .register(Opcodes.CMSG_FAR_SIGHT, InteractionHandler::farSight)
                .register(Opcodes.CMSG_SUMMON_RESPONSE, InteractionHandler::summonResponse)
                .register(Opcodes.CMSG_GAMEOBJ_USE, InteractionHandler::gameObjectUse)
                .register(Opcodes.CMSG_INSPECT, InteractionHandler::inspect)
                .register(Opcodes.CMSG_DUEL_ACCEPTED, InteractionHandler::duelAccepted)
                .register(Opcodes.CMSG_DUEL_CANCELLED, InteractionHandler::duelCancelled)
                .register(Opcodes.CMSG_TOGGLE_PVP, InteractionHandler::togglePvp);
    }

    public static void unlearnSkill(WorldSession s, World world, WowBuffer in) {
        Player player = s.player();
        if (player == null || in.remaining() < 4) {
            return;
        }
        int skill = in.getU32();
        org.tbc.world.content.SkillRanks.forget(player, world.objectMgr.skillLineAbilities, skill, s::send);
        player.skills.unlearnSkill(skill);
    }

    /** spell.md CMSG_GET_MIRRORIMAGE_DATA — SMSG_MIRRORIMAGE_DATA (CMaNGOS HandleGetMirrorimageData). */
    public static void mirrorImage(WorldSession s, World world, WowBuffer in) {
        Player player = s.player();
        if (player == null || in.remaining() < 8) {
            return;
        }
        long guid = in.getU64();
        Creature clone = world.map(player.mapId, player.instanceId).creatures.get(guid);
        if (clone == null) {
            return;
        }
        if (clone.auras.stream().noneMatch(a -> a.spellId() == WorldSession.SPELL_MIRROR_IMAGE)) {
            return;
        }
        Player caster = org.tbc.world.companion.CompanionAppearance.resolveAppearanceSource(player, clone, world);
        if (caster == null) {
            caster = world.maps.playerByGuid(clone.mirrorImageCasterGuid);
        }
        WowBuffer out = new WowBuffer(68);
        out.putU64(guid);
        out.putU32(clone.getInt(UpdateFields.UNIT_FIELD_DISPLAYID));
        int bytes0 = clone.getInt(UpdateFields.UNIT_FIELD_BYTES_0);
        out.putU8(bytes0 & 0xFF);
        out.putU8((bytes0 >> 16) & 0xFF);
        if (caster != null) {
            out.putU8(caster.skin & 0xFF);
            out.putU8(caster.face & 0xFF);
            out.putU8(caster.hairStyle & 0xFF);
            out.putU8(caster.hairColor & 0xFF);
            out.putU8(caster.facialHair & 0xFF);
            out.putU32(caster.guildId);
            int[] displays = org.tbc.world.companion.CompanionAppearance.mirrorEquipmentDisplays(
                    caster, world.objectMgr);
            for (int display : displays) {
                out.putU32(display);
            }
        } else {
            out.putU8(0);
            out.putU8(0);
            out.putU8(0);
            out.putU8(0);
            out.putU8(0);
            out.putU32(0);
            for (int i = 0; i < 11; i++) {
                out.putU32(0);
            }
        }
        s.send(Opcodes.SMSG_MIRRORIMAGE_DATA, out.array());
    }

    /** spell.md CMSG_FAR_SIGHT — Camera SetView/ResetView, do not rewrite PLAYER_FARSIGHT. */
    public static void farSight(WorldSession s, World world, WowBuffer in) {
        Player player = s.player();
        if (player == null || in.remaining() < 1) {
            return;
        }
        int op = in.getU8() & 0xFF;
        long far = player.charms.farSightGuid();
        if (far == 0) {
            return;
        }
        Creature obj = world.map(player.mapId, player.instanceId).creatures.get(far);
        if (obj == null) {
            return;
        }
        switch (op) {
            case 0 -> player.charms.setCameraViewGuid(0);
            case 1 -> player.charms.setCameraViewGuid(far);
            default -> {
            }
        }
    }

    /** movement.md CMSG_SUMMON_RESPONSE — SummonIfPossible then TeleportTo. */
    public static void summonResponse(WorldSession s, World world, WowBuffer in) {
        Player player = s.player();
        if (player == null || !player.alive() || player.inCombat) {
            return;
        }
        if (in.remaining() < 9) {
            return;
        }
        long summoner = in.getU64();
        boolean agree = (in.getU8() & 0xFF) != 0;
        if (!player.summonOffer.summonIfPossible(agree, summoner, world.nowMs())) {
            return;
        }
        Teleports.teleport(world, player, player.summonOffer.summonMapId, player.summonOffer.summonX, player.summonOffer.summonY, player.summonOffer.summonZ, player.o);
    }

    public static void gameObjectUse(WorldSession s, World world, WowBuffer in) {
        Player player = s.player();
        if (player == null || in.remaining() < 8) {
            return;
        }
        long guid = in.getU64();
        if (player.ghost || world.spells.rules.fishing.clicked(world, player,
                world.map(player.mapId, player.instanceId), guid, s::send) || world.spells.rules.rituals.clicked(
                world.spells, player, world.map(player.mapId, player.instanceId), guid, world.nowMs())) {
            return;
        }
        if (player.selection != 0 && player.selection != player.guid) {
            WowBuffer d = new WowBuffer(16);
            d.putU64(guid);
            d.putU64(player.guid);
            Player other = world.maps.playerByGuid(player.selection);
            if (other != null && other.session != null) {
                other.session.send(Opcodes.SMSG_DUEL_REQUESTED, d.array());
                player.duel.duelOpponent = other;
                other.duel.duelOpponent = player;
                player.duel.duelArbiterGuid = guid;
                other.duel.duelArbiterGuid = guid;
            }
        }
        if (player.mapId == 489) {
            BattlegroundHandler.worldState(s, 1545, 1);
            player.auras.add(new org.tbc.world.entity.Unit.Aura(23333, 0, 1));
        }
        if (player.mapId == 530) {
            s.bgQueue().markEotsWorldStatesSent();
            BattlegroundHandler.worldState(s, 2480, 1);
            BattlegroundHandler.worldState(s, 2476, 1);
            BattlegroundHandler.worldState(s, 2478, 1);
        }
        if (player.mapId == 529) {
            if (guid == PvpObjectives.AB_BLACKSMITH) {
                world.ab.assaultBlacksmith(AbBattlefield.TEAM_ALLIANCE, world.nowMs());
            } else if (guid == PvpObjectives.AB_FARM) {
                world.ab.assaultNode(AbBattlefield.NODE_FARM, AbBattlefield.TEAM_ALLIANCE, world.nowMs());
            } else if (guid == PvpObjectives.AB_LUMBER_MILL) {
                world.ab.assaultNode(AbBattlefield.NODE_LUMBER, AbBattlefield.TEAM_ALLIANCE, world.nowMs());
            } else if (guid == PvpObjectives.AB_GOLD_MINE) {
                world.ab.assaultNode(AbBattlefield.NODE_GOLD, AbBattlefield.TEAM_ALLIANCE, world.nowMs());
            } else {
                world.ab.assaultStables(AbBattlefield.TEAM_ALLIANCE, world.nowMs());
            }
            BattlegroundHandler.worldStates(s, world.ab.drainWorldStates());
        }
        if (player.mapId == 30) {
            if (guid == PvpObjectives.GO_AV_IRONDEEP || guid == PvpObjectives.GO_AV_COLDTOOTH) {
                world.av.claimMine(AvBattlefield.TEAM_ALLIANCE, world.nowMs());
            } else {
                world.av.assaultGraveyard(AvBattlefield.NODE_SNOWFALL, AvBattlefield.TEAM_ALLIANCE, true, world.nowMs());
            }
        }
        if (player.mapId == 566) {
            boolean carrying = player.auras.stream().anyMatch(a -> a.spellId() == PvpObjectives.EY_FLAG_AURA);
            if (!carrying) {
                world.ey.pickupFlag(player);
                if (world.ey.towersAlliance() <= 0) {
                    world.ey.setTowersOwned(1);
                }
                BattlegroundHandler.worldStates(s, world.ey.drainWorldStates());
            } else {
                world.ey.scoreFlagAtOwnedTower(player);
                BattlegroundHandler.worldStates(s, world.ey.drainWorldStates());
            }
        }
        if (player.zoneId == 1377) {
            world.outdoorPvp.deliverSilithyst(player, 200, true);
            BattlegroundHandler.worldStates(s, world.outdoorPvp.drainWorldStates());
        }
        if (guid == PvpObjectives.GO_EP_NORTHPASS) {
            world.outdoorPvp.captureNorthpass(true);
            BattlegroundHandler.worldStates(s, world.outdoorPvp.drainWorldStates());
        }
        if (guid == PvpObjectives.GO_EP_CROWNGUARD) {
            world.outdoorPvp.captureCrownguard(true);
            BattlegroundHandler.worldStates(s, world.outdoorPvp.drainWorldStates());
        }
        if (guid == PvpObjectives.GO_EP_EASTWALL) {
            world.outdoorPvp.captureEastwall(true);
            BattlegroundHandler.worldStates(s, world.outdoorPvp.drainWorldStates());
        }
        if (guid == PvpObjectives.GO_EP_PLAGUEWOOD) {
            world.outdoorPvp.capturePlaguewood(true);
            BattlegroundHandler.worldStates(s, world.outdoorPvp.drainWorldStates());
        }
        if (guid == PvpObjectives.GO_ZM_EAST) {
            world.outdoorPvp.captureZmEast(true);
            BattlegroundHandler.worldStates(s, world.outdoorPvp.drainWorldStates());
        }
        if (guid == PvpObjectives.GO_ZM_WEST) {
            world.outdoorPvp.captureZmWest(true);
            BattlegroundHandler.worldStates(s, world.outdoorPvp.drainWorldStates());
        }
        if (guid == PvpObjectives.GO_ZM_CENTER_N) {
            if (world.outdoorPvp.claimZmGraveyard(player, true)) {
                BattlegroundHandler.worldStates(s, world.outdoorPvp.drainWorldStates());
            }
        }
        if (guid == PvpObjectives.GO_HALAA_BANNER) {
            world.outdoorPvp.captureHalaa(player, true);
            BattlegroundHandler.worldStates(s, world.outdoorPvp.drainWorldStates());
        }
        if (PvpObjectives.isTfTower(guid)) {
            world.outdoorPvp.captureTfTower(player, guid, true);
            BattlegroundHandler.worldStates(s, world.outdoorPvp.drainWorldStates());
        }
        GameMap map = world.map(player.mapId, player.instanceId);
        org.tbc.world.entity.GameObject go = map.gameObjects.get(guid);
        if (go != null && GameObjectUse.isMoTransport(go)) {
            player.boardMoTransport(go);
            return;
        }
        if (go != null && !GameObjectUse.isChest(go)) {
            GoScripts.clicked(world, map, player, go);
        }
        if (go != null && (org.tbc.world.dbscript.Doors.opens(go) || go.type == GameObjectUse.TYPE_SPELLCASTER)) {
            return;
        }
        if (go != null && GameObjectUse.isChest(go)) {
            if (!world.spells.rules.locks.byHand(world.objectMgr, go)) {
                return;
            }
            if (!Gathering.canOpen(world, player, go)) {
                Gathering.quench(world, player, go, s::send);
                return;
            }
            GameObjectUse.openLock(go);
            s.send(Opcodes.SMSG_LOOT_RESPONSE, Gathering.openChest(world, player, go));
            GoScripts.clicked(world, map, player, go);
            return;
        }
        if (go != null && world.content.useGameObject(player, map, go, s::send)) {
            return;
        }
        s.send(Opcodes.SMSG_LOOT_RESPONSE, CorpseLoot.encodeLoot(guid, 0, 0));
    }

    public static void inspect(WorldSession s, World world, WowBuffer in) {
        long guid = in.remaining() >= 8 ? in.getU64() : 0;
        WowBuffer out = new WowBuffer(80);
        out.putPackedGuid(guid);
        out.putU32(0x3D);
        for (int i = 0; i < 61; i++) {
            out.putU8(0);
        }
        s.send(Opcodes.SMSG_INSPECT_TALENT, out.array());
    }

    public static void duelAccepted(WorldSession s, World world, WowBuffer in) {
        Player player = s.player();
        if (player == null) {
            return;
        }
        WowBuffer cd = new WowBuffer(8);
        cd.putU32(3000);
        s.send(Opcodes.SMSG_DUEL_COUNTDOWN, cd.array());
        long started = world.nowMs();
        player.duel.duelCountdownStartMs = started;
        if (player.duel.duelOpponent != null) {
            player.duel.duelOpponent.duel.duelCountdownStartMs = started;
            if (player.duel.duelOpponent.session != null) {
                player.duel.duelOpponent.session.send(Opcodes.SMSG_DUEL_COUNTDOWN, cd.array());
            }
        }
    }

    /**
     * HandleDuelCancelledOpcode when startTime is 0: DuelComplete(DUEL_INTERRUPTED).
     * SMSG_DUEL_COMPLETE uint8 0 to both; no SMSG_DUEL_WINNER. Guid is read and unused.
     */
    public static void duelCancelled(WorldSession s, World world, WowBuffer in) {
        Player player = s.player();
        if (player == null) {
            return;
        }
        if (in.remaining() >= 8) {
            in.getU64();
        }
        Player opponent = player.duel.duelOpponent;
        if (opponent == null) {
            return;
        }
        player.duel.promoteDuel(world.nowMs());
        if (player.duel.duelStartedAtMs != 0) {
            world.forfeitDuel(player);
            return;
        }
        DuelService.interrupt(player);
    }

    /** MiscHandler HandleTogglePvP — PLAYER_FLAGS_PVP_DESIRED + UpdatePvP(true). */
    public static void togglePvp(WorldSession s, World world, WowBuffer in) {
        Player player = s.player();
        if (player == null) {
            return;
        }
        // Sanctuary: AreaTable AREA_FLAG_SANCTUARY — no AreaTable yet; skip when zone marks sanctuary.
        if (player.pvpSanctuary) {
            return;
        }
        int flags = player.getInt(UpdateFields.PLAYER_FLAGS);
        if (in.remaining() == 1) {
            boolean desired = in.getU8() != 0;
            if (desired) {
                flags |= Player.PLAYER_FLAGS_PVP_DESIRED;
            } else {
                flags &= ~Player.PLAYER_FLAGS_PVP_DESIRED;
            }
        } else {
            flags ^= Player.PLAYER_FLAGS_PVP_DESIRED;
        }
        player.setInt(UpdateFields.PLAYER_FLAGS, flags);
        player.pvpFlagged = (flags & Player.PLAYER_FLAGS_PVP_DESIRED) != 0;
        if ((flags & Player.PLAYER_FLAGS_PVP_DESIRED) != 0) {
            int uf = player.getInt(UpdateFields.UNIT_FIELD_FLAGS);
            player.setInt(UpdateFields.UNIT_FIELD_FLAGS, uf | Unit.UNIT_FLAG_PVP);
        }
        var upd = UpdateBuilder.maybeCompress(
                UpdateBuilder.values(player, UpdateFields.PLAYER_FLAGS, UpdateFields.UNIT_FIELD_FLAGS));
        s.send(upd.opcode(), upd.payload());
    }
}
