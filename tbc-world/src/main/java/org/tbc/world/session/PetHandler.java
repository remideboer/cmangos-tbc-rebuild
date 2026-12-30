package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.combat.CombatPackets;
import org.tbc.world.companion.Companion;
import org.tbc.world.companion.CompanionBehavior;
import org.tbc.world.companion.CompanionService;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraRemoval;
import org.tbc.world.spell.AuraSlots;
import org.tbc.world.spell.SpellCastTargets;
import org.tbc.world.world.Broadcaster;
import org.tbc.world.world.World;

/**
 * The player gives orders to a pet, a demon or a companion through the pet bar: attack, follow, stay, cast, automatic
 * casts, rename and dismiss. Also takes away a totem. Layout: spec/03-protocol/packets/pet.md
 *
 * <p>Changes when: the pet bar or its orders change. How a pet fights is in {@code StockPets}, how a companion does in
 * the `companion` package.
 * <p>Works with: {@link Pet} (the bar, and what it knows), {@code StockPets} (carries out the orders of a real pet),
 * {@link CompanionService} and {@link CompanionBehavior} (the same for a companion), {@code PetCombat} (casts at the
 * order of the owner).
 */
public final class PetHandler {
    public static final int ACT_COMMAND = 0x07;
    public static final int ACT_REACTION = 0x06;
    public static final int ACT_ENABLED = 0xC1;
    public static final int ACT_DISABLED = 0x81;
    public static final int ACT_PASSIVE = 0x01;
    public static final int COMMAND_STAY = 0;
    public static final int COMMAND_FOLLOW = 1;
    public static final int COMMAND_ATTACK = 2;
    public static final int COMMAND_DISMISS = 3;
    public static final int REACT_PASSIVE = 0;
    public static final int REACT_DEFENSIVE = 1;
    public static final int REACT_AGGRESSIVE = 2;
    public static final int MAX_ACTION_BAR = 10;
    public static final int CLASS_HUNTER = 3;
    public static final int FEEDBACK_PET_DEAD = 1;

    private PetHandler() {}

    public static void register(OpcodeTable t) {
        t.register(Opcodes.CMSG_PET_ACTION, PetHandler::action)
                .register(Opcodes.CMSG_PET_SET_ACTION, (s, w, in) -> {
                    setAction(s, in);
                    w.companions.onPetBarChanged(s.player());
                })
                .register(Opcodes.CMSG_PET_SPELL_AUTOCAST, (s, w, in) -> {
                    spellAutocast(s, in);
                    w.companions.onPetBarChanged(s.player());
                })
                .register(Opcodes.CMSG_PET_CAST_SPELL, PetHandler::castSpell)
                .register(Opcodes.CMSG_PET_STOP_ATTACK, PetHandler::stopAttack)
                .register(Opcodes.CMSG_PET_CANCEL_AURA, PetHandler::cancelAura)
                .register(Opcodes.CMSG_REQUEST_PET_INFO, (s, w, in) -> requestPetInfo(s))
                .register(Opcodes.CMSG_PET_RENAME, PetHandler::rename)
                .register(Opcodes.CMSG_TOTEM_DESTROYED, PetHandler::destroyTotem);
        StableHandler.register(t);
    }

    public static void action(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        long petGuid = in.remaining() >= 8 ? in.getU64() : 0;
        int data = in.remaining() >= 4 ? in.getU32() : 0;
        long target = in.remaining() >= 8 ? in.getU64() : 0;
        Companion matched = petGuid != 0 ? CompanionService.companionByPetGuid(p, petGuid) : null;
        if (matched != null) {
            CompanionService.acting(p, matched, () -> command(s, world, matched, petGuid, data, target));
        } else {
            command(s, world, null, petGuid, data, target);
        }
    }

    /** {@code matched}: the companion that gets the command and stands in {@code p.pet} now; null for the own pet. */
    private static void command(WorldSession s, World world, Companion matched, long petGuid, int data, long target) {
        Player p = s.player();
        int cmd = data & 0xFFFFFF;
        int type = (data >>> 24) & 0xFF;
        if (p.pet == null) {
            p.pet = new Pet();
            p.pet.summoned = true;
            p.pet.name = "Pet";
            p.pet.guid = org.tbc.world.spell.PetBodies.nextPetGuid();
            if (p.clazz == CLASS_HUNTER) {
                p.pet.petType = Pet.HUNTER_PET;
                p.pet.canRename = true;
            }
            org.tbc.world.spell.PetBodies.placeControlled(world, p, p.pet);
        } else if (petGuid != 0 && p.pet.guid != 0 && p.pet.guid != petGuid) {
            return;
        }
        if (!p.pet.alive) {
            s.send(Opcodes.SMSG_PET_ACTION_FEEDBACK, new byte[]{(byte) FEEDBACK_PET_DEAD});
            return;
        }
        if (p.pet.possessed && (type == ACT_REACTION
                || type == ACT_COMMAND && cmd != COMMAND_ATTACK && cmd != COMMAND_DISMISS)) {
            return;
        }
        if (type == ACT_COMMAND && cmd == COMMAND_DISMISS && (p.pet.possessed || p.clazz != CLASS_HUNTER)) {
            if (matched != null || acting(p) != null) {
                int slot = CompanionService.slotOf(p, matched != null ? matched : acting(p));
                if (slot >= 0) {
                    world.companions.dismiss(world, p, slot);
                } else {
                    world.companions.dismiss(world, p);
                }
                return;
            }
            boolean enslaved = p.pet.enslaved;
            org.tbc.world.world.StockPets.dismiss(world, p);
            if (enslaved) {
                return;
            }
            p.setOwnPet(null);
            WowBuffer hide = new WowBuffer(8);
            hide.putU64(0);
            s.send(Opcodes.SMSG_PET_SPELLS, hide.array());
            return;
        }
        if (p.pet != null && p.pet.guid == 0) {
            p.pet.guid = petGuid != 0 ? petGuid : org.tbc.world.spell.PetBodies.nextPetGuid();
            org.tbc.world.spell.PetBodies.placeControlled(world, p, p.pet);
        }
        if (type == ACT_COMMAND && (cmd == COMMAND_STAY || cmd == COMMAND_FOLLOW)) {
            p.pet.commandState = cmd;
            p.pet.retreating = cmd == COMMAND_FOLLOW;
            stopCompanionAttack(world, p);
        } else if (type == ACT_COMMAND && cmd == COMMAND_ATTACK) {
            p.pet.retreating = false;
            WowBuffer atk = new WowBuffer(16);
            atk.putU64(p.pet.guid);
            atk.putU64(target);
            s.send(Opcodes.SMSG_ATTACKSTART, atk.array());
            Creature prey = world.map(p.mapId, p.instanceId).creatures.get(target);
            if (prey != null && prey.alive()) {
                p.pet.victim = target;
                if (acting(p) != null && p.companion.worldBody() != null) {
                    p.companion.orderedFoe = target;
                    // Companion: first swing via World.companionAssistMelee on next tick — no raw setHealth.
                    world.companionAssistMelee(p, p.companion.worldBody(), prey);
                } else if (org.tbc.world.world.PetCombat.body(world, p, p.pet) == null) {
                    org.tbc.world.world.PetCombat.melee(world, p, p.pet, prey);
                }
            }
        } else if (type == ACT_REACTION && cmd >= REACT_PASSIVE && cmd <= REACT_AGGRESSIVE) {
            p.pet.reactState = cmd;
            if (cmd == REACT_PASSIVE) {
                stopCompanionAttack(world, p);
            }
        } else if ((type == ACT_ENABLED || type == ACT_DISABLED || type == ACT_PASSIVE)
                && cmd != 0 && p.pet.spells.contains(cmd)) {
            SpellCastTargets targets = new SpellCastTargets();
            if (target != 0) {
                targets.mask = SpellCastTargets.UNIT;
                targets.unitGuid = target;
            }
            castKnownSpell(s, world, p, p.pet, cmd, targets);
        }
        // Only the one on the bar: a companion with a bar of its own must not take the bar of the own pet.
        if (matched == null || onBar(p, p.pet)) {
            s.send(Opcodes.SMSG_PET_SPELLS, encodeBar(p.pet));
        }
    }

    /** The companion that {@code p.pet} stands for, null for the own pet. */
    private static Companion acting(Player p) {
        return p.companion != null && p.companion.pet() == p.pet ? p.companion : null;
    }

    private static boolean onBar(Player p, Pet pet) {
        return p.getGuid(UpdateFields.UNIT_FIELD_SUMMON) == pet.guid || p.waitingPet == null || !p.waitingPet.summoned;
    }

    /**
     * Drop victim and clear combat / mid-cast via {@link CompanionBehavior#leaveCombat}
     * so Follow/Stay/Passive immediately SendInterrupted (8606 casting pose).
     */
    private static void stopCompanionAttack(World world, Player p) {
        if (p.pet != null) {
            p.pet.assistVictim = 0;
            p.pet.victim = 0;
        }
        if (acting(p) == null) {
            return;
        }
        p.companion.clearRequestedSpell();
        p.companion.orderedFoe = 0;
        if (p.companion.worldBody() == null) {
            return;
        }
        Creature body = p.companion.worldBody();
        long preyGuid = body.victim != 0 ? body.victim : p.companion.pendingTargetGuid();
        boolean casting = p.companion.isCasting();
        boolean fighting = body.inCombat || body.victim != 0 || casting
                || (body.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_IN_COMBAT) != 0;
        if (fighting && world != null) {
            CompanionBehavior.leaveCombat(world, p, body, preyGuid);
            return;
        }
        body.victim = 0;
        body.inCombat = false;
        body.setGuid(UpdateFields.UNIT_FIELD_TARGET, 0);
        body.motion.moveIdle();
    }

    /** HandlePetRename — hunter pet with UNIT_CAN_BE_RENAMED only. */
    public static void rename(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        long guid = in.remaining() >= 8 ? in.getU64() : 0;
        String name = in.remaining() > 0 ? in.getCString() : "";
        if (in.remaining() > 0) {
            in.getU8();
        }
        Pet pet = p.pet;
        if (pet == null || pet.guid != guid || pet.petType != Pet.HUNTER_PET || !pet.canRename) {
            return;
        }
        int res = Pet.checkName(name);
        if (res != Pet.PET_NAME_SUCCESS) {
            WowBuffer out = new WowBuffer(8 + name.length());
            out.putU32(res);
            out.putCString(name);
            out.putU8(0);
            s.send(Opcodes.SMSG_PET_NAME_INVALID, out.array());
            return;
        }
        pet.name = name;
        pet.canRename = false;
        pet.nameTimestamp = (int) (System.currentTimeMillis() / 1000L);
        // Its body itself: who sees it later must not get the old name, nor the hunter a second chance to name it.
        Unit u = pet.asUnit();
        if (u instanceof Creature body) {
            body.name = name;
        }
        u.setInt(UpdateFields.UNIT_FIELD_PET_NAME_TIMESTAMP, pet.nameTimestamp);
        u.setInt(UpdateFields.UNIT_FIELD_BYTES_2,
                u.getInt(UpdateFields.UNIT_FIELD_BYTES_2) & 0xFF00FFFF | pet.unitBytes2());
        var pkt = UpdateBuilder.maybeCompress(UpdateBuilder.values(
                u, UpdateFields.UNIT_FIELD_PET_NAME_TIMESTAMP, UpdateFields.UNIT_FIELD_BYTES_2));
        s.send(pkt.opcode(), pkt.payload());
        world.map(p.mapId, p.instanceId).nearbyPlayers(p, GameMap.VISIBILITY)
                .forEach(other -> Broadcaster.toPlayer(other, pkt.opcode(), pkt.payload()));
    }

    /** HandlePetSetAction — bar index &lt; 10; command/reaction only via 24-byte swap. */
    public static void setAction(WorldSession s, WowBuffer in) {
        Player p = s.player();
        int size = in.size();
        long guid = in.remaining() >= 8 ? in.getU64() : 0;
        Pet pet = p.pet;
        if (pet == null || pet.guid != guid) {
            return;
        }
        int count = size == 24 ? 2 : 1;
        int[] position = new int[2];
        int[] data = new int[2];
        boolean moveCommand = false;
        for (int i = 0; i < count; i++) {
            if (in.remaining() < 8) {
                return;
            }
            position[i] = in.getU32();
            data[i] = in.getU32();
            int act = (data[i] >>> 24) & 0xFF;
            if (position[i] < 0 || position[i] >= MAX_ACTION_BAR) {
                return;
            }
            if (act == ACT_COMMAND || act == ACT_REACTION) {
                if (count == 1) {
                    return;
                }
                moveCommand = true;
            }
        }
        if (moveCommand) {
            int act0 = (data[0] >>> 24) & 0xFF;
            if (act0 == ACT_COMMAND || act0 == ACT_REACTION) {
                int other = pet.actionBar[position[1]];
                if ((other & 0xFFFFFF) != (data[0] & 0xFFFFFF)
                        || ((other >>> 24) & 0xFF) != act0) {
                    return;
                }
            }
            int act1 = (data[1] >>> 24) & 0xFF;
            if (act1 == ACT_COMMAND || act1 == ACT_REACTION) {
                int other = pet.actionBar[position[0]];
                if ((other & 0xFFFFFF) != (data[1] & 0xFFFFFF)
                        || ((other >>> 24) & 0xFF) != act1) {
                    return;
                }
            }
        }
        for (int i = 0; i < count; i++) {
            int spellId = data[i] & 0xFFFFFF;
            int act = (data[i] >>> 24) & 0xFF;
            boolean spellAct = act == ACT_ENABLED || act == ACT_DISABLED || act == ACT_PASSIVE;
            if (spellAct && spellId != 0 && !pet.spells.contains(spellId)) {
                continue;
            }
            pet.actionBar[position[i]] = data[i];
        }
        if (acting(p) != null) {
            p.companion.syncBarFromPet();
        }
        s.send(Opcodes.SMSG_PET_SPELLS, encodeBar(pet));
    }

    /** HandlePetSpellAutocastOpcode — known spell on a spell-bar slot. */
    public static void spellAutocast(WorldSession s, WowBuffer in) {
        Player p = s.player();
        long guid = in.remaining() >= 8 ? in.getU64() : 0;
        int spellId = in.remaining() >= 4 ? in.getU32() : 0;
        int state = in.remaining() > 0 ? in.getU8() : 0;
        Companion matched = guid != 0 ? CompanionService.companionByPetGuid(p, guid) : null;
        Pet pet = matched != null ? matched.pet() : p.pet;
        if (pet == null || pet.guid != guid || spellId == 0 || !pet.spells.contains(spellId)) {
            return;
        }
        int type = state != 0 ? ACT_ENABLED : ACT_DISABLED;
        boolean found = false;
        for (int i = 0; i < pet.actionBar.length; i++) {
            int packed = pet.actionBar[i];
            int act = (packed >>> 24) & 0xFF;
            if ((packed & 0xFFFFFF) != spellId) {
                continue;
            }
            if (act != ACT_ENABLED && act != ACT_DISABLED && act != ACT_PASSIVE) {
                continue;
            }
            pet.actionBar[i] = spellId | (type << 24);
            found = true;
            break;
        }
        if (!found) {
            return;
        }
        if (pet == p.pet || p.petIsCompanion()) {
            s.send(Opcodes.SMSG_PET_SPELLS, encodeBar(pet));
        }
    }

    /** HandlePetStopAttack — AttackStop if this is the player's living pet. */
    public static void stopAttack(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        long guid = in.remaining() >= 8 ? in.getU64() : 0;
        Companion matched = guid != 0 ? CompanionService.companionByPetGuid(p, guid) : null;
        Pet pet = matched != null ? matched.pet() : p.pet;
        if (pet == null || pet.guid != guid || pet.victim == 0) {
            return;
        }
        long victim = pet.victim;
        Creature body = matched != null ? matched.worldBody()
                : (acting(p) != null ? p.companion.worldBody() : null);
        if (body != null) {
            Companion fighter = matched != null ? matched : p.companion;
            CompanionService.acting(p, fighter,
                    () -> org.tbc.world.companion.CompanionBehavior.leaveCombat(world, p, body, victim));
            return;
        }
        pet.victim = 0;
        s.send(Opcodes.SMSG_ATTACKSTOP, CombatPackets.encodeAttackStop(pet.guid, victim, false));
    }

    /** HandlePetCancelAuraOpcode — RemoveAurasDueToSpell; dead → FEEDBACK_PET_DEAD. */
    public static void cancelAura(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        long guid = in.remaining() >= 8 ? in.getU64() : 0;
        int spellId = in.remaining() >= 4 ? in.getU32() : 0;
        Companion matched = CompanionService.companionByPetGuid(p, guid);
        Pet pet = matched != null ? matched.pet() : p.pet;
        if (pet == null || pet.guid != guid || spellId == 0 || world.spells.catalog.info(spellId) == null) {
            return;
        }
        if (!pet.alive) {
            s.send(Opcodes.SMSG_PET_ACTION_FEEDBACK, new byte[]{(byte) FEEDBACK_PET_DEAD});
            return;
        }
        Unit u = pet.asUnit();
        int slot = AuraSlots.slotOf(u, spellId);
        AuraRemoval.cancel(u, spellId);
        AuraRemoval.unapply(world.spells, u, spellId);
        AuraRemoval.sendValues(world.spells, u, spellId, s::send);
        if (slot >= 0) {
            AuraSlots.clearVisible(u, slot);
            var upd = UpdateBuilder.maybeCompress(UpdateBuilder.values(u,
                    UpdateFields.UNIT_FIELD_AURA + slot,
                    UpdateFields.UNIT_FIELD_AURAFLAGS + slot / 4,
                    UpdateFields.UNIT_FIELD_AURALEVELS + slot / 4,
                    UpdateFields.UNIT_FIELD_AURAAPPLICATIONS + slot / 4));
            s.send(upd.opcode(), upd.payload());
        }
    }

    /** HandlePetCastSpellOpcode — learned catalog spell; START caster is the pet. */
    public static void castSpell(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        long guid = in.remaining() >= 8 ? in.getU64() : 0;
        int spellId = in.remaining() >= 4 ? in.getU32() : 0;
        SpellCastTargets targets = SpellCastTargets.read(in);
        Companion matched = CompanionService.companionByPetGuid(p, guid);
        if (matched != null) {
            CompanionService.acting(p, matched, () -> castKnownSpell(s, world, p, matched.pet(), spellId, targets));
        } else if (p.pet != null && p.pet.guid == guid) {
            castKnownSpell(s, world, p, p.pet, spellId, targets);
        }
    }

    private static void castKnownSpell(WorldSession s, World world, Player p, Pet pet, int spellId,
            SpellCastTargets targets) {
        if (pet == null || spellId == 0 || !pet.spells.contains(spellId)) {
            return;
        }
        var sp = world.spells.catalog.info(spellId);
        if (sp == null) {
            return;
        }
        if (p.companion != null && p.companion.pet() == pet) {
            org.tbc.world.companion.CompanionOrders.give(world, p, spellId, targets.unitGuid);
            return;
        }
        var body = org.tbc.world.world.PetCombat.body(world, p, pet);
        if (body != null && acting(p) == null) {
            org.tbc.world.world.StockPets.order(world, p, body, spellId, targets);
        } else {
            org.tbc.world.world.PetCombat.cast(world, p, pet, spellId, targets);
        }
    }

    /** HandleRequestPetInfoOpcode — PetSpellInitialize resends the bar. */
    public static void requestPetInfo(WorldSession s) {
        Pet pet = s.player().pet;
        if (pet == null) {
            return;
        }
        s.send(Opcodes.SMSG_PET_SPELLS, encodeBar(pet));
    }

    public static void destroyTotem(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        int slot = in.remaining() > 0 ? in.getU8() : 0;
        if (slot < 0 || slot >= p.totems.length) {
            return;
        }
        if (world.spells.rules.totems.dismiss(world.spells, p, slot)) {
            return;
        }
        long guid = p.totems[slot];
        p.totems[slot] = 0;
        if (guid != 0) {
            WowBuffer d = new WowBuffer(8);
            d.putU64(guid);
            s.send(Opcodes.SMSG_DESTROY_OBJECT, d.array());
        }
    }

    static byte[] encodeBar(Pet pet) {
        int spellCount = pet.spells == null || pet.possessed ? 0 : pet.spells.size();
        WowBuffer b = new WowBuffer(64 + spellCount * 4);
        b.putU64(pet.guid);
        b.putU32(0);
        b.putU8(pet.possessed ? 0 : pet.reactState);
        b.putU8(pet.possessed ? 0 : pet.commandState);
        b.putU16(0);
        for (int i = 0; i < 10; i++) {
            b.putU32(pet.actionBar[i]);
        }
        b.putU8(spellCount);
        if (spellCount > 0) {
            for (int spellId : pet.spells) {
                // CMaNGOS PetSpellInitialize: spellId | (ACT_ENABLED << 24) for known pet spells.
                b.putU32(spellId | (ACT_ENABLED << 24));
            }
        }
        b.putU8(0); // cooldown count
        return b.array();
    }

    /** Public encode for companion / GM summon paths outside this package. */
    public static byte[] encodeBarPublic(Pet pet) {
        return encodeBar(pet);
    }
}
