package org.tbc.world.loot;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.LongFunction;
import java.util.function.Predicate;

/**
 * Need, greed or pass on one item of a corpse: who voted what, and who wins. CMaNGOS GroupLootRoll; layout in
 * spec/03-protocol/packets/loot.md.
 *
 * <p>Changes when: the rules or the packets of a roll change.
 * <p>Works with: {@link SharedLoot} (starts it and gives the item to the winner).
 */
public final class LootRoll {
    public static final int TIMEOUT_MS = 60_000;
    public static final int PASS = 0;
    public static final int NEED = 1;
    public static final int GREED = 2;
    public static final int MASK_ALL = 1 << PASS | 1 << NEED | 1 << GREED;
    /** As a number and as a kind of roll: "passed on". */
    private static final int PASSED = 128;

    /** {@code number} is 0 for a pass. */
    private record Vote(int kind, int number) {
    }

    private final long lootGuid;
    private final LootSlot item;
    private final List<Long> voters;
    private final LongFunction<Player> online;
    private final long endsAt;
    private final Map<Long, Vote> votes = new LinkedHashMap<>();

    /** Asks everyone in {@code asked}, who all play now; who {@code mayNeed} refuses can only choose greed. */
    LootRoll(long lootGuid, LootSlot item, List<Player> asked, LongFunction<Player> online, long nowMs,
            Predicate<Player> mayNeed) {
        this.lootGuid = lootGuid;
        this.item = item;
        this.voters = asked.stream().map(p -> p.guid).toList();
        this.online = online;
        this.endsAt = nowMs + TIMEOUT_MS;
        for (Player p : asked) {
            WowBuffer b = header(33);
            b.putU32(TIMEOUT_MS);
            b.putU8(mayNeed.test(p) ? MASK_ALL : MASK_ALL & ~(1 << NEED));
            p.session.send(Opcodes.SMSG_LOOT_START_ROLL, b.array());
        }
    }

    /** One vote each; the client shows the number only when everyone has chosen. */
    void vote(Player p, int kind) {
        if (kind > GREED || !voters.contains(p.guid) || votes.containsKey(p.guid)) {
            return;
        }
        votes.put(p.guid, new Vote(kind, kind == PASS ? 0 : ThreadLocalRandom.current().nextInt(1, 101)));
        rolled(p.guid, kind == NEED ? 0 : PASSED, kind == PASS ? PASSED : kind == NEED ? 0 : GREED);
    }

    /** Everyone who still plays has chosen, or time is up. */
    boolean over(long nowMs) {
        return nowMs >= endsAt || voters.stream().allMatch(p -> votes.containsKey(p) || online.apply(p) == null);
    }

    /** Who has the highest need, else the highest greed, else 0. Tells everyone. */
    long finish() {
        long best = 0;
        Vote won = new Vote(PASS, 0);
        for (long p : voters) {
            Vote v = votes.getOrDefault(p, new Vote(PASS, 0));
            boolean better = v.kind == won.kind ? v.number > won.number : v.kind == NEED || won.kind == PASS;
            if (better) {
                best = p;
                won = v;
            }
        }
        if (best == 0) {
            passAll();
            return 0;
        }
        for (long p : voters) {
            Vote v = votes.get(p);
            if (v == null) {
                rolled(p, PASSED, PASSED);
            } else if (v.kind == won.kind) {
                rolled(p, v.number, v.kind);
            }
        }
        WowBuffer b = header(34);
        b.putU64(best);
        b.putU8(won.number);
        b.putU8(won.kind);
        tell(Opcodes.SMSG_LOOT_ROLL_WON, b.array());
        return best;
    }

    void passAll() {
        tell(Opcodes.SMSG_LOOT_ALL_PASSED, header(24).array());
    }

    private void rolled(long who, int number, int kind) {
        WowBuffer b = new WowBuffer(35);
        b.putU64(lootGuid);
        b.putU32(item.slot());
        b.putU64(who);
        b.putU32(item.itemId());
        b.putU32(item.seed());
        b.putU32(item.property());
        b.putU8(number);
        b.putU8(kind);
        b.putU8(0);
        tell(Opcodes.SMSG_LOOT_ROLL, b.array());
    }

    private WowBuffer header(int size) {
        WowBuffer b = new WowBuffer(size);
        b.putU64(lootGuid);
        b.putU32(item.slot());
        b.putU32(item.itemId());
        b.putU32(item.seed());
        b.putU32(item.property());
        return b;
    }

    private void tell(int opcode, byte[] payload) {
        for (long voter : voters) {
            Player p = online.apply(voter);
            if (p != null) {
                p.session.send(opcode, payload);
            }
        }
    }
}
