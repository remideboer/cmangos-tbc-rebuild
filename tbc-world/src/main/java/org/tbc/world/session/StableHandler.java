package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.content.Content;
import org.tbc.world.content.Stables;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.PetCare;
import org.tbc.world.spell.PetSpells;
import org.tbc.world.world.StockPets;
import org.tbc.world.world.World;

/**
 * The stable of a hunter, and a beast that has to forget its skills or is sent away (CMaNGOS NPCHandler.cpp,
 * PetHandler.cpp).
 *
 * <p>Changes when: the rules of the stable or its packets change.
 * <p>Works with: {@link Stables} (which beasts stand where), {@link Pet} (the beast), {@link PetCare} and
 * {@link PetSpells} (what it has learned, and what forgetting costs), {@link StockPets} (takes a beast out of the
 * world, or brings it back).
 */
final class StableHandler {
    static final int NO_MONEY = 0x01;
    static final int FAILED = 0x06;
    static final int STABLED = 0x08;
    static final int UNSTABLED = 0x09;
    static final int BOUGHT = 0x0A;
    private static final int PETTAME_DEAD = 10;
    /** ItemPrototype.h BUY_ERR_NOT_ENOUGHT_MONEY. */
    private static final int NOT_ENOUGH_MONEY = 2;

    private StableHandler() {
    }

    static void register(OpcodeTable t) {
        t.register(Opcodes.MSG_LIST_STABLED_PETS, StableHandler::list)
                .register(Opcodes.CMSG_STABLE_PET, StableHandler::stable)
                .register(Opcodes.CMSG_UNSTABLE_PET, StableHandler::unstable)
                .register(Opcodes.CMSG_STABLE_SWAP_PET, StableHandler::unstable)
                .register(Opcodes.CMSG_BUY_STABLE_SLOT, StableHandler::buy)
                .register(Opcodes.CMSG_PET_ABANDON, StableHandler::abandon)
                .register(Opcodes.CMSG_PET_UNLEARN, StableHandler::unlearn);
    }

    private static Creature master(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        Creature c = in.remaining() < 8 ? null : world.content.npcs.find(p, world.map(p.mapId, p.instanceId), in.getU64(),
                Stables.UNIT_NPC_FLAG_STABLEMASTER);
        return p.alive() && p.clazz == Player.CLASS_HUNTER ? c : null;
    }

    private static void list(WorldSession s, World world, WowBuffer in) {
        Creature master = master(s, world, in);
        if (master != null) {
            Stables.sendList(s.player(), master, s::send);
        }
    }

    private static void stable(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        Pet own = p.ownPet();
        if (master(s, world, in) == null || own == null || own.petType != Pet.HUNTER_PET || dead(s, own)) {
            result(s, FAILED);
            return;
        }
        int free = 0;
        while (free < p.stableSlots && p.stabled[free] != null) {
            free++;
        }
        if (free >= p.stableSlots) {
            result(s, FAILED);
            return;
        }
        leave(s, world, own);
        p.stabled[free] = own;
        stay(p, null);
        result(s, STABLED);
    }

    /** Out of the stable, or in place of the one that goes in. */
    private static void unstable(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        Creature master = master(s, world, in);
        int number = in.remaining() < 4 ? 0 : in.getU32();
        int slot = 0;
        while (slot < p.stabled.length && (p.stabled[slot] == null || Stables.number(p, slot + 1) != number)) {
            slot++;
        }
        Pet own = p.ownPet();
        if (master == null || slot == p.stabled.length || own != null && dead(s, own)) {
            result(s, FAILED);
            return;
        }
        if (own != null) {
            leave(s, world, own);
        }
        Pet next = p.stabled[slot];
        p.stabled[slot] = own;
        // It is there at the next step.
        next.returns = true;
        stay(p, next);
        result(s, UNSTABLED);
    }

    private static boolean dead(WorldSession s, Pet pet) {
        if (!pet.alive) {
            s.send(Opcodes.SMSG_PET_TAME_FAILURE, new byte[]{(byte) PETTAME_DEAD});
        }
        return !pet.alive;
    }

    private static void leave(WorldSession s, World world, Pet own) {
        Player p = s.player();
        if (p.pet == own) {
            StockPets.putAway(world, p);
            p.setGuid(UpdateFields.UNIT_FIELD_SUMMON, 0);
            p.setControllingPet(false);
            s.send(Opcodes.SMSG_PET_SPELLS, new byte[8]);
            show(s, UpdateFields.UNIT_FIELD_SUMMON, UpdateFields.UNIT_FIELD_SUMMON + 1, UpdateFields.PLAYER_FIELD_BYTES);
        }
        own.returns = false;
    }

    private static void stay(Player p, Pet pet) {
        p.setOwnPet(pet);
        p.saveSelf();
    }

    private static void buy(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        if (master(s, world, in) == null || p.stableSlots >= Player.STABLE_SLOTS) {
            result(s, FAILED);
            return;
        }
        int price = Stables.PRICES[p.stableSlots];
        if (p.money < price) {
            result(s, NO_MONEY);
            return;
        }
        p.stableSlots++;
        p.setMoney(p.money - price);
        show(s, UpdateFields.PLAYER_FIELD_COINAGE);
        p.saveSelf();
        result(s, BOUGHT);
    }

    /** "Abandon": the beast is gone for good, and a demon is dismissed. A companion is not a pet to abandon. */
    private static void abandon(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        Creature body = PetSpells.bodyOf(p);
        if (in.remaining() >= 8 && body != null && body.guid == in.getU64()) {
            StockPets.dismiss(world, p);
            p.saveSelf();
        }
    }

    /** CMSG_PET_UNLEARN: the player accepted the price. */
    private static void unlearn(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        Pet pet = PetCare.unlearner(p);
        if (in.remaining() < 8 || pet == null || pet.guid != in.getU64()) {
            return;
        }
        long now = System.currentTimeMillis() / 1000;
        int cost = PetCare.unlearnCost(pet, now);
        if (p.money < cost) {
            PetitionHandler.buyFailed(s, 0, 0, NOT_ENOUGH_MONEY);
            return;
        }
        world.spells.rules.petSpells.forget(world.spells, p, pet, PetSpells.bodyOf(p));
        pet.unlearnCost = cost;
        pet.unlearnSec = now;
        p.setMoney(p.money - cost);
        show(s, UpdateFields.PLAYER_FIELD_COINAGE);
        s.send(Opcodes.SMSG_PET_SPELLS, PetHandler.encodeBar(pet));
        p.saveSelf();
    }

    private static void show(WorldSession s, int... fields) {
        var pkt = UpdateBuilder.maybeCompress(UpdateBuilder.values(s.player(), fields));
        s.send(pkt.opcode(), pkt.payload());
    }

    private static void result(WorldSession s, int code) {
        s.send(Opcodes.SMSG_STABLE_RESULT, new byte[]{(byte) code});
    }
}
