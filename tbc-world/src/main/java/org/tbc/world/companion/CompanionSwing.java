package org.tbc.world.companion;

import org.tbc.world.combat.CombatPackets;
import org.tbc.world.combat.MeleeTable;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellCastPackets;
import org.tbc.world.spell.SpellCastTargets;
import org.tbc.world.spell.SpellInfo;
import org.tbc.world.spell.SpellPowerCost;
import org.tbc.world.world.Broadcaster;
import org.tbc.world.world.CompanionBlows;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * What follows from a blow of a companion that has been struck: the combat log, the ability that was waiting for the
 * next swing, and the rage.
 *
 * <p>Changes when: a swing of a companion has to bring about something else. The blow itself is in
 * {@code MeleeHitService}.
 */
public final class CompanionSwing {
    /**
     * White ATTACKERSTATEUPDATE or next-swing yellow SPELLNONMELEEDAMAGELOG to CLEU viewers.
     */
    public static void emitAssistSwingCleU(World world, Player owner, Creature body, Creature prey,
                                           MeleeTable.Result r, GameMap hitMap, boolean offhand) {
        if (world == null || owner == null || body == null || prey == null || r == null) {
            return;
        }
        Player snap = owner.companion != null ? owner.companion.snapshot() : null;
        if (snap == null) {
            Companion c = CompanionService.companionAt(owner, CompanionService.slotOfBody(owner, body));
            snap = c != null ? c.snapshot() : null;
        }
        if (!offhand && snap != null && snap.nextSwing.hasNextMeleeSpellQueued()) {
            int spellId = snap.nextSwing.peekNextMeleeSpellId();
            snap.nextSwing.consumeNextMeleeSwing();
            SpellInfo sp = world.spells.catalog.info(spellId);
            if (sp != null) {
                SpellPowerCost.takePower(snap, sp, null);
                CompanionPower.mirrorSpentPowerToBody(world, owner, body, snap, sp);
                SpellCastTargets targets = new SpellCastTargets();
                targets.mask = SpellCastTargets.UNIT;
                targets.unitGuid = prey.guid;
                List<Runnable> others = new ArrayList<>();
                List<Unit> struck = CompanionBlows.cleave(world, hitMap, owner, body, prey, sp, (op, payload) ->
                        others.add(() -> Broadcaster.messageToSet(hitMap, body, prey, GameMap.VISIBILITY, op, payload,
                                world.maps::playerByGuid)));
                Broadcaster.messageToSet(hitMap, body, prey, GameMap.VISIBILITY, Opcodes.SMSG_SPELL_GO,
                        SpellCastPackets.encodeGo(body.guid, struck, spellId, world.nowMs(), targets), world.maps::playerByGuid);
                others.forEach(Runnable::run);
                if (r.damage() > 0) {
                    byte[] dmgLog = SpellCastPackets.encodeDamageLog(prey.guid, body.guid, sp, r.damage());
                    Broadcaster.messageToSet(hitMap, body, prey, GameMap.VISIBILITY,
                            Opcodes.SMSG_SPELLNONMELEEDAMAGELOG, dmgLog, world.maps::playerByGuid);
                    if (prey.alive()) {
                        var hp = UpdateBuilder.maybeCompress(
                                UpdateBuilder.values(prey, UpdateFields.UNIT_FIELD_HEALTH));
                        Broadcaster.messageToSet(hitMap, body, prey, GameMap.VISIBILITY,
                                hp.opcode(), hp.payload(), world.maps::playerByGuid);
                    }
                }
                return;
            }
        }
        byte[] log = CombatPackets.encodeAttack(body, prey, r, false, offhand);
        Broadcaster.messageToSet(hitMap, body, prey, GameMap.VISIBILITY,
                Opcodes.SMSG_ATTACKERSTATEUPDATE, log, world.maps::playerByGuid);
        if (prey.alive()) {
            var hp = UpdateBuilder.maybeCompress(UpdateBuilder.values(prey, UpdateFields.UNIT_FIELD_HEALTH));
            Broadcaster.messageToSet(hitMap, body, prey, GameMap.VISIBILITY,
                    hp.opcode(), hp.payload(), world.maps::playerByGuid);
        }
    }

    /**
     * Player::RewardRage for companion assist white swings — rage on the offline snap, mirrored to body.
     */
    public static void awardAssistMeleeRage(World world, Player owner, Creature body, int damage, boolean crit,
                                            boolean offhand) {
        if (world == null || owner == null || body == null || damage <= 0) {
            return;
        }
        int slot = CompanionService.slotOfBody(owner, body);
        Companion companion = slot >= 0 ? CompanionService.companionAt(owner, slot) : null;
        Player snap = companion != null ? companion.snapshot() : null;
        if (snap == null) {
            return;
        }
        snap.rageGains.rewardRageFromHit(damage, crit, offhand);
        int maxRage = snap.getInt(UpdateFields.UNIT_FIELD_MAXPOWER2);
        if (maxRage <= 0) {
            return;
        }
        body.setInt(UpdateFields.UNIT_FIELD_MAXPOWER2, maxRage);
        body.setInt(UpdateFields.UNIT_FIELD_POWER2, snap.getInt(UpdateFields.UNIT_FIELD_POWER2));
        var rage = UpdateBuilder.maybeCompress(UpdateBuilder.values(body,
                UpdateFields.UNIT_FIELD_POWER2, UpdateFields.UNIT_FIELD_MAXPOWER2));
        LinkedHashMap<Long, Player> viewers = new LinkedHashMap<>();
        if (owner.session != null) {
            viewers.put(owner.guid, owner);
        }
        for (Player pl : world.map(owner.mapId, owner.instanceId).nearbyPlayers(body, GameMap.VISIBILITY)) {
            viewers.putIfAbsent(pl.guid, pl);
        }
        for (Player pl : viewers.values()) {
            if (pl.session != null) {
                pl.session.send(rage.opcode(), rage.payload());
            }
        }
        if (owner.session != null && owner.session.companionPartyAddonEnabled()) {
            CompanionPartyAddon.pushVitals(owner.session, world);
        }
    }

    private CompanionSwing() {
    }
}
