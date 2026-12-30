package org.tbc.world.companion;

import org.tbc.world.combat.Combat;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellInfo;
import org.tbc.world.spell.SpellPowerCost;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * Keeps the health, mana, rage and energy of a companion: regenerates them, takes what a spell costs, and keeps the
 * sheet of the companion and its body on the map equal.
 *
 * <p>Changes when: a companion regains or spends power in another way.
 */
public final class CompanionPower {
    /**
     * Player-like regen on the companion snapshot (CMaNGOS Player::RegenerateAll), mirrored to the
     * visible pet body so HP/mana/rage/energy stay aligned with a live player.
     */
    static void regenerateCompanion(World world, Player owner, Companion companion, Creature body,
                                            int diff) {
        Player snap = companion.snapshot();
        if (snap == null || !body.alive()) {
            return;
        }
        int shown = snap.rageGains.rage();
        // The buffs on the body raise what it regenerates to.
        int health = snap.maxHealth();
        int mana = snap.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1);
        snap.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, Math.max(health, body.maxHealth()));
        snap.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, Math.max(mana, body.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1)));
        syncBodyPowersToSnapshot(body, snap);
        // A blow made it angry since the last tick.
        boolean angrier = snap.rageGains.rage() > shown;
        snap.inCombat = body.inCombat;
        int[] changed = snap.recovery.regenerateAll(diff);
        snap.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, health);
        snap.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, mana);
        if (changed.length == 0 && !angrier) {
            return;
        }
        List<Integer> bodyFields = new ArrayList<>();
        if (angrier) {
            bodyFields.add(UpdateFields.UNIT_FIELD_POWER2);
        }
        for (int field : changed) {
            if (field == UpdateFields.UNIT_FIELD_HEALTH) {
                body.setHealth(snap.health());
                bodyFields.add(UpdateFields.UNIT_FIELD_HEALTH);
            } else if (field == UpdateFields.UNIT_FIELD_POWER1) {
                mirrorPower(body, snap, UpdateFields.UNIT_FIELD_POWER1, UpdateFields.UNIT_FIELD_MAXPOWER1,
                        bodyFields, true);
            } else if (field == UpdateFields.UNIT_FIELD_POWER2) {
                mirrorPower(body, snap, UpdateFields.UNIT_FIELD_POWER2, UpdateFields.UNIT_FIELD_MAXPOWER2,
                        bodyFields, false);
            } else if (field == UpdateFields.UNIT_FIELD_POWER3) {
                mirrorPower(body, snap, UpdateFields.UNIT_FIELD_POWER3, UpdateFields.UNIT_FIELD_MAXPOWER3,
                        bodyFields, false);
            } else if (field == UpdateFields.UNIT_FIELD_POWER4) {
                mirrorPower(body, snap, UpdateFields.UNIT_FIELD_POWER4, UpdateFields.UNIT_FIELD_MAXPOWER4,
                        bodyFields, false);
            }
        }
        if (bodyFields.isEmpty()) {
            return;
        }
        int[] fields = bodyFields.stream().mapToInt(Integer::intValue).toArray();
        var vis = UpdateBuilder.maybeCompress(UpdateBuilder.values(body, fields));
        LinkedHashMap<Long, Player> viewers = new LinkedHashMap<>();
            if (owner.session != null) {
            viewers.put(owner.guid, owner);
        }
        for (Player pl : world.map(owner.mapId, owner.instanceId).nearbyPlayers(body, GameMap.VISIBILITY)) {
            viewers.putIfAbsent(pl.guid, pl);
        }
        for (Player pl : viewers.values()) {
            if (pl.session != null) {
                pl.session.send(vis.opcode(), vis.payload());
            }
        }
        if (owner.session != null && owner.session.companionPartyAddonEnabled()) {
            CompanionPartyAddon.pushVitals(owner.session, world);
        }
    }

    /** SpellPowerCost after spell mods. Returns the power actually removed, for a later refund. */
    static int takePowerSpent(Player snap, SpellInfo sp) {
        int field = UpdateFields.UNIT_FIELD_POWER1;
        if (sp != null && sp.powerType() == Player.POWER_RAGE) {
            field = UpdateFields.UNIT_FIELD_POWER2;
        } else if (sp != null && sp.powerType() == Player.POWER_ENERGY) {
            field = UpdateFields.UNIT_FIELD_POWER4;
        }
        int before = snap.getInt(field);
        SpellPowerCost.takePower(snap, sp, null);
        return Math.max(0, before - snap.getInt(field));
    }

    /** After SpellPowerCost.TakePower on the snap, mirror the spent pool onto the pet body + addon. */
    static void mirrorSpentPowerToBody(World world, Player owner, Creature body, Player snap,
                                               SpellInfo sp) {
        if (body == null || snap == null || sp == null || SpellPowerCost.powerCost(snap, sp) <= 0) {
            return;
        }
        int pt = sp.powerType();
        int powerField;
        int maxField;
        if (pt == Player.POWER_RAGE) {
            powerField = UpdateFields.UNIT_FIELD_POWER2;
            maxField = UpdateFields.UNIT_FIELD_MAXPOWER2;
        } else if (pt == Player.POWER_ENERGY) {
            powerField = UpdateFields.UNIT_FIELD_POWER4;
            maxField = UpdateFields.UNIT_FIELD_MAXPOWER4;
        } else {
            powerField = UpdateFields.UNIT_FIELD_POWER1;
            maxField = UpdateFields.UNIT_FIELD_MAXPOWER1;
        }
        int max = snap.getInt(maxField);
        if (max > 0) {
            if (pt == 0 && body.getInt(maxField) <= 0) {
                body.applyMana(max);
            } else {
                body.setInt(maxField, max);
            }
            body.setInt(powerField, snap.getInt(powerField));
            var vis = UpdateBuilder.maybeCompress(UpdateBuilder.values(body, powerField, maxField));
            LinkedHashMap<Long, Player> viewers = new LinkedHashMap<>();
            if (owner != null && owner.session != null) {
                viewers.put(owner.guid, owner);
            }
            if (world != null && owner != null) {
                for (Player pl : world.map(owner.mapId, owner.instanceId)
                        .nearbyPlayers(body, GameMap.VISIBILITY)) {
                    viewers.putIfAbsent(pl.guid, pl);
                }
            }
            for (Player pl : viewers.values()) {
                if (pl.session != null) {
                    pl.session.send(vis.opcode(), vis.payload());
                }
            }
        }
        if (owner != null && owner.session != null && owner.session.companionPartyAddonEnabled()) {
            CompanionPartyAddon.pushVitals(owner.session, world);
        }
    }

    /** Combat/damage hits the Creature body — pull HP and powers into the offline snap before regen. */
    static void syncBodyPowersToSnapshot(Creature body, Player snap) {
        if (body == null || snap == null) {
            return;
        }
        snap.setHealth(body.health());
        copyPowerIfPresent(body, snap, UpdateFields.UNIT_FIELD_POWER1, UpdateFields.UNIT_FIELD_MAXPOWER1);
        copyPowerIfPresent(body, snap, UpdateFields.UNIT_FIELD_POWER2, UpdateFields.UNIT_FIELD_MAXPOWER2);
        copyPowerIfPresent(body, snap, UpdateFields.UNIT_FIELD_POWER3, UpdateFields.UNIT_FIELD_MAXPOWER3);
        copyPowerIfPresent(body, snap, UpdateFields.UNIT_FIELD_POWER4, UpdateFields.UNIT_FIELD_MAXPOWER4);
    }

    private static void copyPowerIfPresent(Creature body, Player snap, int powerField, int maxField) {
        int max = body.getInt(maxField);
        if (max <= 0) {
            return;
        }
        if (snap.getInt(maxField) <= 0) {
            snap.setInt(maxField, max);
        }
        snap.setInt(powerField, body.getInt(powerField));
    }

    private static void mirrorPower(Creature body, Player snap, int powerField, int maxField,
                                    List<Integer> bodyFields, boolean manaApply) {
        int max = snap.getInt(maxField);
        if (max <= 0) {
            return;
        }
        if (manaApply && body.getInt(maxField) <= 0) {
            body.applyMana(max);
        }
        body.setInt(powerField, snap.getInt(powerField));
        bodyFields.add(powerField);
        bodyFields.add(maxField);
    }

    private CompanionPower() {
    }
}
