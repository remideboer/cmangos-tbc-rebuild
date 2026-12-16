package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.combat.MeleeTable;
import org.tbc.world.companion.Companion;
import org.tbc.world.companion.CompanionBehavior;
import org.tbc.world.companion.CompanionService;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraSlots;
import org.tbc.world.spell.SpellCastTargets;
import org.tbc.world.world.World;

/** Pet bar, stable, totem. Layout: spec/03-protocol/packets/pet.md */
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
    public static final int STABLE_OK = 0x08;
    public static final int UNSTABLE_OK = 0x09;
    public static final int BUY_SLOT_OK = 0x0A;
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
                .register(Opcodes.CMSG_PET_RENAME, (s, w, in) -> rename(s, in))
                .register(Opcodes.CMSG_PET_ABANDON, (s, w, in) -> abandon(s, in))
                .register(Opcodes.CMSG_TOTEM_DESTROYED, (s, w, in) -> destroyTotem(s, in))
                .register(Opcodes.CMSG_STABLE_PET, (s, w, in) -> stablePet(s))
                .register(Opcodes.CMSG_UNSTABLE_PET, (s, w, in) -> unstablePet(s))
                .register(Opcodes.CMSG_BUY_STABLE_SLOT, (s, w, in) -> buyStableSlot(s));
    }

    public static void action(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        long petGuid = in.remaining() >= 8 ? in.getU64() : 0;
        int data = in.remaining() >= 4 ? in.getU32() : 0;
        long target = in.remaining() >= 8 ? in.getU64() : 0;
        int cmd = data & 0xFFFFFF;
        int type = (data >>> 24) & 0xFF;
        Companion matched = petGuid != 0 ? CompanionService.companionByPetGuid(p, petGuid) : null;
        Pet stockPet = p.pet;
        Companion stockAlias = p.companion;
        boolean swappedCompanion = false;
        if (matched != null && matched.pet() != null) {
            p.pet = matched.pet();
            p.companion = matched;
            swappedCompanion = true;
        } else if (p.pet == null) {
            p.pet = new Pet();
            p.pet.summoned = true;
            p.pet.name = "Pet";
            p.pet.guid = Guid.HIGH_CREATURE | (p.guid & 0xFFFFFF);
            if (p.clazz == CLASS_HUNTER) {
                p.pet.petType = Pet.HUNTER_PET;
                p.pet.canRename = true;
            }
        } else if (petGuid != 0 && p.pet.guid != 0 && p.pet.guid != petGuid) {
            return;
        }
        if (!p.pet.alive) {
            s.send(Opcodes.SMSG_PET_ACTION_FEEDBACK, new byte[]{(byte) FEEDBACK_PET_DEAD});
            if (swappedCompanion) {
                restoreStockPet(p, stockPet, stockAlias);
            }
            return;
        }
        if (type == ACT_COMMAND && cmd == COMMAND_DISMISS && p.clazz != CLASS_HUNTER) {
            if (matched != null || p.companion != null) {
                int slot = matched != null
                        ? CompanionService.slotOf(p, matched)
                        : CompanionService.slotOf(p, p.companion);
                if (slot >= 0) {
                    world.companions.dismiss(world, p, slot);
                } else {
                    world.companions.dismiss(world, p);
                }
                return;
            }
            p.pet = null;
            WowBuffer hide = new WowBuffer(8);
            hide.putU64(0);
            s.send(Opcodes.SMSG_PET_SPELLS, hide.array());
            return;
        }
        if (p.pet != null && p.pet.guid == 0) {
            p.pet.guid = petGuid != 0 ? petGuid : (Guid.HIGH_CREATURE | (p.guid & 0xFFFFFF));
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
                if (p.companion != null && p.companion.worldBody() != null) {
                    // Companion: first swing via World.companionAssistMelee on next tick — no raw setHealth.
                    world.companionAssistMelee(p, p.companion.worldBody(), prey);
                } else {
                    Unit petUnit = new Unit(UpdateFields.UNIT_END, Unit.TYPEID_UNIT);
                    petUnit.guid = p.pet.guid;
                    int dmg = Math.max(1, (int) petUnit.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE));
                    prey.setHealth(Math.max(0, prey.health() - dmg));
                    MeleeTable.Result hit = new MeleeTable.Result(MeleeTable.Outcome.HIT, dmg, dmg);
                    s.send(Opcodes.SMSG_ATTACKERSTATEUPDATE, world.combat.encodeAttack(petUnit, prey, hit));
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
            if (p.companion != null && target != 0) {
                p.companion.requestSpell(cmd, target);
                p.pet.victim = target;
            } else {
                castKnownSpell(s, world, p, p.pet, cmd, targets);
            }
        }
        s.send(Opcodes.SMSG_PET_SPELLS, encodeBar(p.pet));
        if (swappedCompanion) {
            restoreStockPet(p, stockPet, stockAlias);
        }
    }

    /** After acting on a non-stock companion pet, restore UNIT_FIELD_SUMMON link preference. */
    private static void restoreStockPet(Player p, Pet stockPet, Companion stockAlias) {
        if (p == null) {
            return;
        }
        if (CompanionService.companionCount(p) == 0) {
            p.pet = stockPet;
            p.companion = null;
            return;
        }
        Companion link = CompanionService.companionAt(p, 0);
        if (link == null) {
            for (Companion c : p.companions) {
                if (c != null) {
                    link = c;
                    break;
                }
            }
        }
        p.companion = p.companions[0];
        p.pet = link != null ? link.pet() : stockPet;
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
        if (p.companion != null) {
            p.companion.clearRequestedSpell();
        }
        if (p.companion == null || p.companion.worldBody() == null) {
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
    public static void rename(WorldSession s, WowBuffer in) {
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
        Unit u = new Unit(UpdateFields.UNIT_END, Unit.TYPEID_UNIT);
        u.guid = pet.guid;
        u.setInt(UpdateFields.UNIT_FIELD_PET_NAME_TIMESTAMP, pet.nameTimestamp);
        u.setInt(UpdateFields.UNIT_FIELD_BYTES_2, pet.unitBytes2());
        var pkt = UpdateBuilder.maybeCompress(UpdateBuilder.values(
                u, UpdateFields.UNIT_FIELD_PET_NAME_TIMESTAMP, UpdateFields.UNIT_FIELD_BYTES_2));
        s.send(pkt.opcode(), pkt.payload());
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
        if (p.companion != null) {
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
        s.send(Opcodes.SMSG_PET_SPELLS, encodeBar(pet));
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
                : (p.companion != null ? p.companion.worldBody() : null);
        if (body != null) {
            org.tbc.world.companion.CompanionBehavior.leaveCombat(world, p, body, victim);
            return;
        }
        pet.victim = 0;
        s.send(Opcodes.SMSG_ATTACKSTOP, world.combat.encodeAttackStop(pet.guid, victim, false));
    }

    /** HandlePetCancelAuraOpcode — RemoveAurasDueToSpell; dead → FEEDBACK_PET_DEAD. */
    public static void cancelAura(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        long guid = in.remaining() >= 8 ? in.getU64() : 0;
        int spellId = in.remaining() >= 4 ? in.getU32() : 0;
        Pet pet = p.pet;
        if (pet == null || pet.guid != guid || spellId == 0 || world.spells.info(spellId) == null) {
            return;
        }
        if (!pet.alive) {
            s.send(Opcodes.SMSG_PET_ACTION_FEEDBACK, new byte[]{(byte) FEEDBACK_PET_DEAD});
            return;
        }
        Unit u = pet.asUnit();
        int slot = AuraSlots.slotOf(u, spellId);
        world.spells.cancelAura(u, spellId);
        world.spells.unapplyAura(u, spellId);
        world.spells.sendUnapplyAuraValues(u, spellId, s::send);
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
        Pet pet = p.pet;
        if (pet == null || pet.guid != guid) {
            return;
        }
        castKnownSpell(s, world, p, pet, spellId, targets);
    }

    private static void castKnownSpell(WorldSession s, World world, Player p, Pet pet, int spellId,
            SpellCastTargets targets) {
        if (pet == null || spellId == 0 || !pet.spells.contains(spellId)) {
            return;
        }
        var sp = world.spells.info(spellId);
        if (sp == null) {
            return;
        }
        if (p.companion != null) {
            Player snap = p.companion.snapshot();
            if (sp.mana() > 0) {
                int power = snap.getInt(UpdateFields.UNIT_FIELD_POWER1);
                if (power < sp.mana()) {
                    return;
                }
                snap.setInt(UpdateFields.UNIT_FIELD_POWER1, power - sp.mana());
            }
        }
        s.send(Opcodes.SMSG_SPELL_START, world.spells.encodeStart(pet.guid, spellId, 0, sp.castTimeMs(), targets));
        if (sp.castTimeMs() == 0) {
            long hit = targets.unitGuid != 0 ? targets.unitGuid : pet.guid;
            s.send(Opcodes.SMSG_SPELL_GO, world.spells.encodeGo(pet.guid, hit, spellId, world.nowMs(), targets));
        }
    }

    public static void abandon(WorldSession s, WowBuffer in) {
        if (in.remaining() >= 8) {
            in.getU64();
        }
        Player p = s.player();
        if (p.clazz != CLASS_HUNTER) {
            p.pet = null;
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

    public static void destroyTotem(WorldSession s, WowBuffer in) {
        Player p = s.player();
        int slot = in.remaining() > 0 ? in.getU8() : 0;
        if (slot < 0 || slot >= p.totems.length) {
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

    public static void buyStableSlot(WorldSession s) {
        s.send(Opcodes.SMSG_STABLE_RESULT, new byte[]{(byte) BUY_SLOT_OK});
    }

    public static void stablePet(WorldSession s) {
        s.send(Opcodes.SMSG_STABLE_RESULT, new byte[]{(byte) STABLE_OK});
    }

    public static void unstablePet(WorldSession s) {
        s.send(Opcodes.SMSG_STABLE_RESULT, new byte[]{(byte) UNSTABLE_OK});
    }

    static byte[] encodeBar(Pet pet) {
        int spellCount = pet.spells == null ? 0 : pet.spells.size();
        WowBuffer b = new WowBuffer(64 + spellCount * 4);
        b.putU64(pet.guid);
        b.putU32(0);
        b.putU8(pet.reactState);
        b.putU8(pet.commandState);
        b.putU16(0);
        for (int i = 0; i < 10; i++) {
            b.putU32(pet.actionBar[i]);
        }
        b.putU8(spellCount);
        if (pet.spells != null) {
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
