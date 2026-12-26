package org.tbc.world.content;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.spell.PetCare;

import java.util.function.BiConsumer;

/** What a hunter hears from a stable master and a pet trainer: the beasts in the stable, and the price to forget. */
public final class Stables {
    public static final int UNIT_NPC_FLAG_STABLEMASTER = 0x00400000;
    /** StableSlotPrices.dbc: the first and the second place. */
    public static final int[] PRICES = {500, 50_000};
    private static final int CLIENT_CURRENT = 1;
    private static final int CLIENT_DISMISSED = 3;
    private static final int NUMBER_SHIFT = 24;
    private static final int TRAINER_TYPE_PETS = 3;

    private Stables() {
    }

    /** Which beast the client means; 0 is the one at the side of the hunter. */
    public static int number(Player p, int slot) {
        return Guid.low(p.guid) | slot << NUMBER_SHIFT;
    }

    /** MSG_LIST_STABLED_PETS. A dead beast cannot be stabled, so it is not on the list. */
    public static void sendList(Player p, Creature master, BiConsumer<Integer, byte[]> send) {
        WowBuffer rows = new WowBuffer(128);
        int count = 0;
        Pet own = p.ownPet();
        if (own != null && own.petType == Pet.HUNTER_PET && own.alive) {
            row(rows, number(p, 0), own, own.summoned || own.returns ? CLIENT_CURRENT : CLIENT_DISMISSED);
            count++;
        }
        for (int i = 0; i < p.stabled.length; i++) {
            if (p.stabled[i] != null) {
                row(rows, number(p, i + 1), p.stabled[i], i + 2);
                count++;
            }
        }
        WowBuffer b = new WowBuffer(160);
        b.putU64(master.guid);
        b.putU8(count);
        b.putU8(p.stableSlots);
        b.putBytes(rows.array());
        send.accept(Opcodes.MSG_LIST_STABLED_PETS, b.array());
    }

    private static void row(WowBuffer b, int number, Pet pet, int slot) {
        b.putU32(number);
        b.putU32(pet.entry);
        b.putU32(pet.level);
        b.putCString(pet.name);
        b.putU32(pet.loyalty);
        b.putU8(slot);
    }

    /** "I wish to unlearn my pet's skills": a hunter with a beast that can do something, at a trainer of pets. */
    static boolean unlearns(ObjectMgr mgr, Player p, Creature c) {
        return mgr.trainerType(c.entry) == TRAINER_TYPE_PETS
                && mgr.trainerClass.getOrDefault(c.entry, 0) == ObjectMgr.CLASS_HUNTER && PetCare.unlearner(p) != null;
    }

    /** What the player chose from the menu of a stable master or a pet trainer. True: it was one of these. */
    static boolean select(int option, Player p, Creature c, BiConsumer<Integer, byte[]> send) {
        if (option == ObjectMgr.GOSSIP_OPTION_STABLEPET) {
            sendList(p, c, send);
            return true;
        }
        if (option != ObjectMgr.GOSSIP_OPTION_UNLEARNPETSKILLS) {
            return false;
        }
        send.accept(Opcodes.SMSG_GOSSIP_COMPLETE, new byte[0]);
        Pet pet = PetCare.unlearner(p);
        if (pet != null) {
            WowBuffer b = new WowBuffer(12);
            b.putU64(pet.guid);
            b.putU32(PetCare.unlearnCost(pet, System.currentTimeMillis() / 1000));
            send.accept(Opcodes.SMSG_PET_UNLEARN_CONFIRM, b.array());
        }
        return true;
    }
}
