package org.tbc.world.entity;

import org.tbc.common.WowBuffer;
import org.tbc.world.companion.PetHandlerBar;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;

/**
 * The unit that a character has under its control, by Mind Control or Eyes of the Beast, with its action bar, and the
 * eyes that the player looks through.
 *
 * <p>Changes when: control over another unit starts, shows or ends in another way.
 */
public final class Charms {
    private final Player player;
    /** Camera viewpoint guid; 0 = self (CMSG_FAR_SIGHT / Camera::SetView). */
    private long cameraViewGuid;
    /** Advertised charm (possess / Mind Control) — Unit::GetCharmGuid. */
    private long charmGuid;
    /** The charm is a possession: the client moves that unit instead of this one. */
    private boolean possessing;
    /** The possessed creature that the client named in CMSG_SET_ACTIVE_MOVER; 0 = it moves this player itself. */
    public long possessedMover;

    Charms(Player player) {
        this.player = player;
    }

    /** PLAYER_FARSIGHT — set by SPELL_EFFECT_ADD_FARSIGHT; CMSG_FAR_SIGHT reads it. */
    public long farSightGuid() {
        return player.getGuid(UpdateFields.PLAYER_FARSIGHT);
    }

    /** The client moves its camera when this field changes. */
    public void setFarSightGuid(long guid) {
        player.setGuid(UpdateFields.PLAYER_FARSIGHT, guid);
        if (player.session != null) {
            var values = UpdateBuilder.maybeCompress(UpdateBuilder.values(player, UpdateFields.PLAYER_FARSIGHT,
                    UpdateFields.PLAYER_FARSIGHT + 1));
            player.session.send(values.opcode(), values.payload());
        }
    }

    /** This player moves the unit with this guid, by Mind Control or Eyes of the Beast. */
    public boolean steers(long guid) {
        return possessing && charmGuid == guid;
    }

    public long cameraViewGuid() {
        return cameraViewGuid;
    }

    /** Camera::SetView / ResetView with update_far_sight_field=false (CMSG_FAR_SIGHT). */
    public void setCameraViewGuid(long guid) {
        cameraViewGuid = guid;
    }

    /** CMaNGOS GetCharmGuid — possessed / charmed unit under client control. */
    public long charmGuid() {
        return charmGuid;
    }

    /**
     * CMaNGOS Unit::TakePossessOf — FLAG_POSSESSED + PLAYER_CONTROLLED, camera,
     * {@code SMSG_CLIENT_CONTROL_UPDATE} enable, empty possess {@code SMSG_PET_SPELLS}.
     */
    public boolean takePossessOf(Unit possessed) {
        if (possessed == null || !possessed.alive() || possessed.guid == player.guid) {
            return false;
        }
        if (charmGuid != 0) {
            return false;
        }
        int flags = possessed.getInt(UpdateFields.UNIT_FIELD_FLAGS);
        flags |= Unit.UNIT_FLAG_POSSESSED;
        if ((player.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Player.UNIT_FLAG_PLAYER_CONTROLLED) != 0) {
            flags |= Player.UNIT_FLAG_PLAYER_CONTROLLED;
        }
        possessed.setInt(UpdateFields.UNIT_FIELD_FLAGS, flags);
        charmGuid = possessed.guid;
        possessing = true;
        // The client takes the unit that its camera follows as the one it moves.
        setFarSightGuid(possessed.guid);
        setCameraViewGuid(possessed.guid);
        updateClientControl(possessed, true);
        // CMaNGOS: PossessSpellInitialize only when not possessing own pet.
        boolean ownPet = possessed instanceof Creature c && c.pet
                && player.pet != null && player.pet.guid == possessed.guid;
        if (!ownPet) {
            possessSpellInitialize(possessed);
        }
        return true;
    }

    /**
     * CMaNGOS Unit::TakeCharmOf (advertised) — charmGuid + CharmSpellInitialize pet bar;
     * no Unit.UNIT_FLAG_POSSESSED / no client-control handoff.
     */
    public boolean takeCharmOf(Unit charmed) {
        if (charmed == null || !charmed.alive() || charmed.guid == player.guid) {
            return false;
        }
        if (charmGuid != 0) {
            return false;
        }
        int flags = charmed.getInt(UpdateFields.UNIT_FIELD_FLAGS);
        if ((player.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Player.UNIT_FLAG_PLAYER_CONTROLLED) != 0) {
            flags |= Player.UNIT_FLAG_PLAYER_CONTROLLED;
        } else {
            flags &= ~Player.UNIT_FLAG_PLAYER_CONTROLLED;
        }
        charmed.setInt(UpdateFields.UNIT_FIELD_FLAGS, flags);
        charmGuid = charmed.guid;
        charmSpellInitialize(charmed);
        return true;
    }

    /** CMaNGOS Unit::Uncharm for possess/charm — clear flags, revoke control, hide pet bar. */
    public void uncharm(Unit target) {
        if (target == null || charmGuid == 0 || charmGuid != target.guid) {
            return;
        }
        int flags = target.getInt(UpdateFields.UNIT_FIELD_FLAGS);
        flags &= ~Unit.UNIT_FLAG_POSSESSED;
        boolean ownPet = player.pet != null && player.pet.guid == target.guid && !player.pet.enslaved;
        if (!ownPet && !(target instanceof Player)) {
            flags &= ~Player.UNIT_FLAG_PLAYER_CONTROLLED;
        }
        target.setInt(UpdateFields.UNIT_FIELD_FLAGS, flags);
        charmGuid = 0;
        if (possessing) {
            setFarSightGuid(0);
        }
        possessing = false;
        setCameraViewGuid(0);
        updateClientControl(target, false);
        hidePetActionBar();
    }

    /** CMaNGOS Player::UpdateClientControl → SMSG_CLIENT_CONTROL_UPDATE. */
    public void updateClientControl(Unit target, boolean enabled) {
        if (player.session == null || target == null) {
            return;
        }
        WowBuffer b = new WowBuffer(16);
        b.putPackedGuid(target.guid);
        b.putU8(enabled ? 1 : 0);
        player.session.send(Opcodes.SMSG_CLIENT_CONTROL_UPDATE, b.array());
    }

    /**
     * CMaNGOS Player::PossessSpellInitialize — pet bar for possessed unit
     * (react/command packed 0, empty action bar, spellCount 0).
     */
    public void possessSpellInitialize(Unit charm) {
        if (player.session == null || charm == null) {
            return;
        }
        WowBuffer b = new WowBuffer(8 + 4 + 4 + 40 + 2);
        b.putU64(charm.guid);
        b.putU32(0);
        b.putU32(0);
        for (int i = 0; i < 10; i++) {
            b.putU32(0);
        }
        b.putU8(0);
        b.putU8(0);
        player.session.send(Opcodes.SMSG_PET_SPELLS, b.array());
    }

    /**
     * CMaNGOS Player::CharmSpellInitialize — pet bar with DEFENSIVE/FOLLOW + InitPetActionBar.
     */
    public void charmSpellInitialize(Unit charm) {
        if (player.session == null || charm == null) {
            return;
        }
        int[] bar = new int[PetHandlerBar.MAX];
        PetHandlerBar.seedDefaults(bar);
        WowBuffer b = new WowBuffer(8 + 4 + 4 + 40 + 2);
        b.putU64(charm.guid);
        b.putU32(0);
        // Unit.h ReactStates DEFENSIVE / CommandStates FOLLOW (PetHandler constants).
        b.putU8(1);
        b.putU8(1);
        b.putU16(0);
        for (int i = 0; i < 10; i++) {
            b.putU32(bar[i]);
        }
        b.putU8(0);
        b.putU8(0);
        player.session.send(Opcodes.SMSG_PET_SPELLS, b.array());
    }

    /** CMaNGOS RemovePetActionBar — SMSG_PET_SPELLS guid 0. */
    public void hidePetActionBar() {
        if (player.session == null) {
            return;
        }
        WowBuffer b = new WowBuffer(8);
        b.putU64(0);
        player.session.send(Opcodes.SMSG_PET_SPELLS, b.array());
    }
}
