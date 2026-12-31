package org.tbc.world.companion;

import org.tbc.world.ai.Waypoint;
import org.tbc.world.companion.role.CompanionRole;
import org.tbc.world.companion.role.HealRestraint;
import org.tbc.world.entity.CastClock;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;

import java.util.List;

/**
 * One companion of a player: a character of the same account that is not logged in, and plays along through the pet
 * protocol. Its {@code snapshot} is the character, a Player without a connection; its {@code worldBody} is a Creature
 * near the owner, which moves and fights.
 *
 * <p>Changes when: a companion has to remember something else while it is out. What it does is in
 * {@link CompanionBehavior}.
 * <p>Works with: {@link CompanionService} (summons it and sends it away), {@link CompanionBehavior} (plays it),
 * {@link CompanionSheet} (keeps the stats of the body right), {@link CompanionRole} (tank, healer or damage),
 * {@link CastClock} (its running cast).
 */
public final class Companion {
    private final long sourceGuid;
    private final Player snapshot;
    private final Pet pet;
    private final int[] companionBar = new int[PetHandlerBar.MAX];
    private Creature worldBody;
    final CompanionSheet sheet = new CompanionSheet();
    /** Last position sent via SMSG_MONSTER_MOVE (follow throttle). */
    public float lastBroadcastX;
    public float lastBroadcastY;
    public float lastBroadcastZ;
    public boolean hasBroadcastPos;
    /** Speed baked into the spline the client is already playing. */
    public float followSplineSpeed;
    /** A wall or hole stopped the last follow step; the client was told to stop once. */
    public boolean followBlocked;
    /** World time the current follow block started (stuck recovery). */
    public long followBlockedSinceMs;
    /** Global GCD-style gate for companion auto-cast (ms remaining). */
    public int castCooldownMs;
    /** World ms until which no way around an obstacle to the enemy is searched again. */
    public long noWayUntilMs;
    /** Enemies of this fight that it cannot get to. */
    final OutOfReach outOfReach = new OutOfReach();
    /** World ms until which a healer does not look for a place out of the blows again. */
    long noPlaceUntilMs;
    /** The enemy that the player sent it to with Attack, 0 for none. A healer fights only this one by hand. */
    public long orderedFoe;
    /** A healer that keeps out of the blows of this fight. */
    boolean standsBack;
    /** The enemies that are after a healer now; see {@link HealerUnderAttack}. */
    List<Creature> hunters = List.of();
    /** Who keeps the enemies busy, or null. */
    Unit tank;
    /** The last tank of this fight. */
    long tankGuid;
    /** Where a healer waits until somebody frees it, or null. */
    Waypoint refuge;
    boolean onItsWay;
    /** World ms until which it does not look for such a place again. */
    long noRefugeUntilMs;
    public HealRestraint restraint = HealRestraint.NONE;
    /** Near-death escape: already launched flee motion. */
    public boolean fleeing;
    /** Off the map: on the way with its owner, to the inn or on a flight path. A change of map does not send it home. */
    boolean leaving;
    /** On the new map, where it waits for the loading screen of its owner. */
    boolean arriving;
    /** Low mana / health / ammo warnings to the owner (CompanionCallouts). */
    public final CompanionCallouts.State callouts = new CompanionCallouts.State();
    final CompanionConsumables.State consumables = new CompanionConsumables.State();
    /** Gear that it got and has not compared yet. */
    final java.util.Set<Item> newGear = new java.util.LinkedHashSet<>();
    /** World time the AI last skipped a bar spell for lack of mana (CompanionCallouts "Out of mana!"). */
    public long manaShortAtMs;
    /** Pending non-instant cast (CMaNGOS PetAI SpellStart with real cast time). */
    private int pendingSpellId;
    private long pendingTargetGuid;
    /** null = no cast bar. */
    private CastClock clock;
    private int pendingManaCost;
    private int requestedSpellId;
    private long requestedSpellTarget;
    /** Party role — Tank / Healer / DPS ability selection. Default DPS. */
    private CompanionRole role = CompanionRole.DPS;

    public Companion(long sourceGuid, Player snapshot, Pet pet) {
        this.sourceGuid = sourceGuid;
        this.snapshot = snapshot;
        this.pet = pet;
    }

    public CompanionRole role() {
        return role == null ? CompanionRole.DPS : role;
    }

    public void setRole(CompanionRole role) {
        this.role = role == null ? CompanionRole.DPS : role;
    }

    public long sourceGuid() {
        return sourceGuid;
    }

    public Player snapshot() {
        return snapshot;
    }

    public Pet pet() {
        return pet;
    }

    public Creature worldBody() {
        return worldBody;
    }

    public void setWorldBody(Creature body) {
        this.worldBody = body;
    }

    public int[] companionBar() {
        return companionBar;
    }

    public void syncBarFromPet() {
        System.arraycopy(pet.actionBar, 0, companionBar, 0, companionBar.length);
    }

    public void applyBarToPet() {
        System.arraycopy(companionBar, 0, pet.actionBar, 0, companionBar.length);
    }

    public void requestSpell(int spellId, long targetGuid) {
        requestedSpellId = spellId;
        requestedSpellTarget = targetGuid;
    }

    public int requestedSpellId() {
        return requestedSpellId;
    }

    public long requestedSpellTarget() {
        return requestedSpellTarget;
    }

    public void clearRequestedSpell() {
        requestedSpellId = 0;
        requestedSpellTarget = 0;
    }

    public boolean isCasting() {
        return pendingSpellId != 0 && pendingRemainMs() > 0;
    }

    public int pendingSpellId() {
        return pendingSpellId;
    }

    public long pendingTargetGuid() {
        return pendingTargetGuid;
    }

    public int pendingRemainMs() {
        return clock == null ? 0 : clock.leftMs();
    }

    public int pendingManaCost() {
        return pendingManaCost;
    }

    public void beginCast(int spellId, long targetGuid, int castTimeMs, int manaCost) {
        pendingSpellId = spellId;
        pendingTargetGuid = targetGuid;
        clock = new CastClock(castTimeMs);
        pendingManaCost = Math.max(0, manaCost);
        if (worldBody != null) {
            // What an enemy sees when it looks for something to interrupt.
            worldBody.casting = new Creature.Casting(spellId, targetGuid, Long.MAX_VALUE);
            worldBody.castClock = clock;
        }
    }

    public void advanceCast(int diff) {
        if (clock != null) {
            clock.pass(diff);
        }
    }

    public void clearPendingCast() {
        pendingSpellId = 0;
        pendingTargetGuid = 0;
        clock = null;
        pendingManaCost = 0;
        if (worldBody != null) {
            worldBody.casting = null;
            worldBody.castClock = null;
        }
    }
}
