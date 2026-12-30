package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.companion.CompanionIdentityTransfer;
import org.tbc.world.companion.CompanionService;
import org.tbc.world.content.Content;
import org.tbc.world.entity.Player;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.World;

import java.util.Arrays;

/** Seeds the interactive baseline. Both failed swap sequences are for offline replay only. */
public final class CompanionSwapLab {
    private final World world;
    private final int account;
    private final long warrior;
    private final long mage;
    private final boolean wireReplay;

    public CompanionSwapLab(World world, int account) {
        this(world, account, false);
    }

    /** Preserve the original packet comparison without exposing it to the loopback realm. */
    public static CompanionSwapLab wireReplay(World world, int account) {
        if (world.login != null) {
            throw new IllegalArgumentException("The failed round trip is for offline replay only");
        }
        return new CompanionSwapLab(world, account, true);
    }

    private CompanionSwapLab(World world, int account, boolean wireReplay) {
        if (world.charsDb != null || world.worldDb != null || !world.characters.enumAccount(account, world.objectMgr).isEmpty()) {
            throw new IllegalArgumentException("Requires an empty, in-memory character store");
        }
        this.world = world;
        this.account = account;
        this.wireReplay = wireReplay;
        warrior = seed("Alder", Player.CLASS_WARRIOR, 101, SpellEngine.HEROIC_STRIKE);
        mage = seed("Beryl", Player.CLASS_MAGE, 202, SpellEngine.FIREBALL);
    }

    private long seed(String name, int clazz, int copper, int spell) {
        // Keep the original two-human comparison intact for the offline replay.
        boolean gnomeMage = !wireReplay && clazz == Player.CLASS_MAGE;
        Player p = world.characters.create(account, name, gnomeMage ? 7 : 1, clazz, gnomeMage ? 1 : 0,
                1, 1, 1, 1, 0, world.objectMgr);
        p.cinematic = 1;
        p.setMoney(copper);
        p.spells.add(spell);
        if (gnomeMage) {
            Arrays.fill(p.actionButtons, 0, 12, 0);
            p.actionButtons[5] = spell;
        } else {
            p.actionButtons[0] = spell;
        }
        int item = clazz == Player.CLASS_MAGE ? Content.ITEM_SEERS_ROBE : Content.ITEM_BRACKWATER_VEST;
        world.objectMgr.storeNewItem(p, item, 1, world::nextItemGuid);
        if (clazz == Player.CLASS_MAGE) {
            p.questLogId[0] = Content.QUEST_A_THREAT_WITHIN;
        }
        world.characters.save(p);
        return p.guid;
    }

    public void presentMage() {
        if (world.login != null) {
            throw new IllegalStateException("Swap disabled after 8606 cleanup crashes; offline replay only");
        }
        Player owner = world.maps.playerByGuid(warrior);
        var companion = CompanionService.companionAt(owner, 0);
        if (companion == null || companion.sourceGuid() != mage || CompanionService.companionCount(owner) != 1) {
            throw new IllegalStateException("Log in as Alder and summon only Beryl");
        }
        // Dismiss synchronizes the body to this snapshot. Do not reload a stale copy.
        if (!CompanionService.OK_DISMISS.equals(world.companions.dismiss(world, owner))) {
            throw new IllegalStateException("Could not remove the lab companion");
        }
        present(owner, companion.snapshot());
    }

    /**
     * Loading-screen identity handoff: {@code SMSG_NEW_WORLD} resets the client object manager,
     * then {@code MSG_MOVE_WORLDPORT_ACK} enters Beryl and summons Alder. No character select.
     */
    public void transferPlayIntoMage() {
        Player owner = world.maps.playerByGuid(warrior);
        if (owner == null || owner.session == null) {
            throw new IllegalStateException("Log in as Alder first");
        }
        var companion = CompanionService.companionAt(owner, 0);
        if (companion == null || companion.sourceGuid() != mage) {
            throw new IllegalStateException("Log in as Alder and summon Beryl");
        }
        String result = CompanionIdentityTransfer.begin(world, owner.session, 0);
        if (!CompanionIdentityTransfer.OK.equals(result)) {
            throw new IllegalStateException(result);
        }
    }

    public void returnToWarrior() {
        if (!wireReplay) {
            throw new IllegalStateException("Return disabled: Alder may still be cached by the client");
        }
        present(world.maps.playerByGuid(mage), world.characters.load(account, warrior, world.objectMgr));
    }

    private void present(Player from, Player to) {
        if (from == null || to == null || from.session == null || from.session.account().id() != account
                || to.accountId != account || to.online || from.mapId != to.mapId || from.instanceId != to.instanceId
                || CompanionService.companionCount(from) != 0) {
            throw new IllegalStateException("Expected one active lab player and an offline peer on the same map");
        }
        WorldSession session = from.session;
        world.characters.save(from);
        world.map(from.mapId, from.instanceId).remove(from);
        world.characters.setOnline(from, false);
        from.session = null;

        session.enterWorld(world, to);
        if (wireReplay) {
            WowBuffer destroy = new WowBuffer(8);
            destroy.putU64(from.guid);
            session.destroyObject(from.guid, destroy.array());
        }
    }
}
