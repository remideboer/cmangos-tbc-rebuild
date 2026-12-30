package org.tbc.world.companion;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.session.WorldSession;
import org.tbc.world.world.StockPets;
import org.tbc.world.world.World;

/**
 * The player goes on as one of the companions: the old character leaves, the client gets a loading screen
 * ({@code SMSG_TRANSFER_PENDING}, {@code SMSG_NEW_WORLD}), and after {@code MSG_MOVE_WORLDPORT_ACK} the companion is
 * the player and the former player a companion. On the same map there is a loading screen too, so that the 8606 client
 * forgets all objects.
 *
 * <p>Changes when: the change from one character to the other needs another step.
 * <p>Works with: {@link CompanionPartyAddon} (where the player asks for it), {@link CompanionService} (sends one away
 * and summons the other), {@link WorldSession} (enters as the other character), {@link StockPets} (the pet of who
 * leaves).
 */
public final class CompanionIdentityTransfer {
    public static final String OK = "Playing as companion.";
    public static final String ERR_DISABLED = "Companions are disabled.";
    public static final String ERR_NONE = "No companion in that slot.";
    public static final String ERR_BUSY = "Cannot switch while transferring.";
    public static final String ERR_STATE = "Cannot switch in the current state.";
    public static final String ERR_LOAD = "Could not load companion character.";

    private CompanionIdentityTransfer() {
    }

    /** Begin transfer into the companion at {@code slot} (0-based). */
    public static String begin(World world, WorldSession session, int slot) {
        if (!CompanionConfig.get().enabled()) {
            return ERR_DISABLED;
        }
        if (world == null || session == null) {
            return ERR_STATE;
        }
        Player from = session.player();
        if (from == null || from.teleportPending || session.identityTransferPending()) {
            return ERR_BUSY;
        }
        if (!from.alive() || from.ghost) {
            return ERR_STATE;
        }
        Companion c = CompanionService.companionAt(from, slot);
        if (c == null) {
            return ERR_NONE;
        }
        stampLineup(from);
        long targetGuid = c.sourceGuid();
        String formerName = from.name;
        int account = from.accountId;
        int playedLineup = c.snapshot() != null && c.snapshot().lineupSet
                ? c.snapshot().lineupIndex : from.lineupIndex;
        int[] keptFrom = new int[CompanionService.MAX_SLOTS];
        int keptCount = 0;
        for (int i = 0; i < CompanionService.MAX_SLOTS; i++) {
            if (i != slot && CompanionService.companionAt(from, i) != null) {
                keptFrom[keptCount++] = i;
            }
        }
        if (!CompanionService.OK_DISMISS.equals(world.companions.dismiss(world, from, slot))) {
            return ERR_STATE;
        }
        Player to = world.characters.load(account, targetGuid, world.objectMgr);
        if (to == null || to.ghost || !to.alive()) {
            return ERR_LOAD;
        }
        to.lineupIndex = playedLineup;
        to.lineupSet = true;
        to.companionRaid = from.companionRaid;
        for (int k = 0; k < keptCount; k++) {
            CompanionService.giveCompanion(from, to, keptFrom[k], k);
        }
        if (from.group != null) {
            from.group.replace(from, to);
        }
        StockPets.leaveWorld(world, from);
        world.characters.save(from);
        world.map(from.mapId, from.instanceId).remove(from);
        world.characters.setOnline(from, false);
        from.online = false;
        from.session = null;
        to.movement.moveFlags = 0;
        to.movement.moveFlags2 = 0;
        to.movement.fallTime = 0;
        session.armIdentityTransfer(to, formerName);
        sendLoadingScreen(session, to);
        return OK;
    }

    private static void sendLoadingScreen(WorldSession session, Player to) {
        WowBuffer pending = new WowBuffer(4);
        pending.putU32(to.mapId);
        session.send(Opcodes.SMSG_TRANSFER_PENDING, pending.array());
        WowBuffer nw = new WowBuffer(20);
        nw.putU32(to.mapId);
        nw.putFloat(to.x);
        nw.putFloat(to.y);
        nw.putFloat(to.z);
        nw.putFloat(to.o);
        session.send(Opcodes.SMSG_NEW_WORLD, nw.array());
        session.forgetSeen();
    }

    /** After WORLDPORT_ACK, summon the former player into the slot that keeps the line. */
    public static void summonFormer(World world, Player owner, String formerName) {
        CompanionPartyAddon.pushPlayed(owner == null ? null : owner.session);
        if (world == null || owner == null || formerName == null) {
            return;
        }
        int formerIndex = owner.lineupIndex + 1;
        for (Player listed : world.characters.enumAccount(owner.accountId, world.objectMgr)) {
            if (listed != null && formerName.equalsIgnoreCase(listed.name) && listed.lineupSet) {
                formerIndex = listed.lineupIndex;
                break;
            }
        }
        int slot = 0;
        for (int i = 0; i < CompanionService.MAX_SLOTS; i++) {
            Companion other = CompanionService.companionAt(owner, i);
            if (other != null && other.snapshot() != null && other.snapshot().lineupSet
                    && other.snapshot().lineupIndex < formerIndex) {
                slot = i + 1;
            }
        }
        if (slot >= CompanionService.maxSlots(owner) || CompanionService.companionAt(owner, slot) != null) {
            int free = -1;
            for (int i = 0; i < CompanionService.maxSlots(owner); i++) {
                if (CompanionService.companionAt(owner, i) == null) {
                    free = i;
                    break;
                }
            }
            if (free < 0) {
                return;
            }
            slot = free;
        }
        world.companions.summon(world, owner, formerName, slot);
    }

    private static void stampLineup(Player owner) {
        if (!owner.lineupSet) {
            owner.lineupIndex = 0;
            owner.lineupSet = true;
        }
        for (int i = 0; i < CompanionService.MAX_SLOTS; i++) {
            Companion c = CompanionService.companionAt(owner, i);
            if (c == null || c.snapshot() == null || c.snapshot().lineupSet) {
                continue;
            }
            int delta = CompanionService.flankSteps(i);
            c.snapshot().lineupIndex = owner.lineupIndex + delta;
            c.snapshot().lineupSet = true;
        }
    }
}
