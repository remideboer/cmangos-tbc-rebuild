package org.tbc.world.spell;

import org.tbc.common.WowBuffer;
import org.tbc.world.combat.Combat;
import org.tbc.world.companion.PetHandlerBar;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;

/**
 * Tame Beast 1515 / trigger 13481. CMaNGOS Hunter.cpp {@code TameBeast}, Spell.cpp CheckCast
 * {@code SPELL_EFFECT_TAMECREATURE}, SpellEffects.cpp {@code EffectTameCreature}.
 */
final class HunterTame {
    static final int TAME_BEAST = 1515;
    static final int TAME_BEAST_TRIGGER = 13481;
    static final int TAME_DURATION_MS = 20_000;
    static final int TAME_THREAT = 1000;
    static final int CREATURE_TYPE_BEAST = 1;
    static final int TYPE_FLAG_TAMEABLE = 0x00000001;
    static final int SPELL_FAILED_HIGHLEVEL = 0x22;
    static final int SPELL_FAILED_DONT_REPORT = 0x19;
    private static final int SPELL_FAILED_ALREADY_HAVE_SUMMON = 0x06;
    private static final int SPELL_FAILED_NO_PET = 0x4F;
    static final int PETTAME_INVALIDCREATURE = 1;
    static final int PETTAME_CREATUREALREADYOWNED = 3;
    static final int PETTAME_NOTTAMEABLE = 4;
    static final int PETTAME_ANOTHERSUMMONACTIVE = 5;
    static final int PETTAME_UNITSCANTTAME = 6;
    static final int PETTAME_TOOHIGHLEVEL = 9;
    static final int PETTAME_DEAD = 10;
    private static final int PETTAME_NOTDEAD = 11;
    /** CMaNGOS Pet::CreateBaseAtCreature starting happiness. */
    static final int PET_HAPPINESS = 166500;
    /** SharedDefines.h POWER_FOCUS / POWER_HAPPINESS; Unit.h create defaults. */
    static final int POWER_FOCUS = 2;
    static final int POWER_FOCUS_DEFAULT = 100;
    static final int POWER_HAPPINESS_DEFAULT = 1_000_000;
    static final int GENDER_NONE = 2;
    static final int SHEATH_STATE_MELEE = 1;

    private HunterTame() {
    }

    /** Rank-1 Tame Beast when spell_template / Spell.dbc are absent (World.inMemory). */
    static void seed(SpellEngine engine) {
        if (engine == null) {
            return;
        }
        engine.putTemplate(TAME_BEAST, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_DUMMY,
                8, 0, 1, 1, 10f, 0, 1500, 0, TAME_DURATION_MS,
                SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_PERIODIC_TRIGGER_SPELL, 0, 0,
                SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_RESISTANCE_PCT, -100, -100,
                0, TAME_BEAST_TRIGGER, 0, 0, 1, 0, TAME_DURATION_MS, 0);
        engine.putTemplate(TAME_BEAST_TRIGGER, SpellEngine.EFFECT_TAME_CREATURE, 0, 8, 0, 10, 10, 10f,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        if (engine.info(org.tbc.world.HunterBeastControl.CALL_PET) == null) {
            engine.putTemplate(org.tbc.world.HunterBeastControl.CALL_PET, SpellEngine.EFFECT_SUMMON_PET, 0,
                    0, 0, 0, 0, 100f, 0, 1500, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        }
        if (engine.info(org.tbc.world.HunterBeastControl.DISMISS_PET) == null) {
            engine.putTemplate(org.tbc.world.HunterBeastControl.DISMISS_PET, SpellEngine.EFFECT_DISMISS_PET, 0,
                    0, 0, 0, 0, 100f, 0, 1500, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        }
    }

    /**
     * Call Pet and Revive Pet, and 1515 CheckCast: HIGHLEVEL, TargetCreatureType beast, SPELL_ATTR_EX2_NO_ACTIVE_PETS.
     * @return true when the cast was refused
     */
    static boolean refuseCast(SpellEngine engine, Player caster, Unit target, SpellEngine.SpellInfo sp,
                              int castCount, BiConsumer<Integer, byte[]> send) {
        if (engine == null || caster == null || sp == null) {
            return false;
        }
        if (sp.effect() == SpellEngine.EFFECT_SUMMON_DEAD_PET
                || sp.effect() == SpellEngine.EFFECT_SUMMON_PET && caster.clazz == Player.CLASS_HUNTER) {
            return refuseCall(engine, caster, sp, castCount, send);
        }
        if (sp.id() != TAME_BEAST) {
            return false;
        }
        if (target != null && target.level > caster.level) {
            engine.sendFail(send, TAME_BEAST, SPELL_FAILED_HIGHLEVEL, castCount);
            return true;
        }
        if (!isBeast(engine, target)) {
            engine.sendFail(send, TAME_BEAST, SpellEngine.SPELL_FAILED_BAD_TARGETS, castCount);
            return true;
        }
        if (caster.ownPet() != null) {
            fail(caster, send, PETTAME_ANOTHERSUMMONACTIVE);
            engine.sendFail(send, TAME_BEAST, SPELL_FAILED_DONT_REPORT, castCount);
            return true;
        }
        return false;
    }

    /** Call Pet wants a living beast that is away, Revive Pet a dead one. CheckCast of effects 56 and 109. */
    private static boolean refuseCall(SpellEngine engine, Player caster, SpellEngine.SpellInfo sp, int castCount,
                                      BiConsumer<Integer, byte[]> send) {
        Pet pet = caster.ownPet();
        boolean revive = sp.effect() == SpellEngine.EFFECT_SUMMON_DEAD_PET;
        if (pet != null && pet.alive != revive && !(pet.alive && pet.summoned)) {
            return false;
        }
        int error = SPELL_FAILED_DONT_REPORT;
        if (pet == null) {
            error = SPELL_FAILED_NO_PET;
        } else if (pet.alive && pet.summoned) {
            error = SPELL_FAILED_ALREADY_HAVE_SUMMON;
        } else {
            fail(caster, send, revive ? PETTAME_NOTDEAD : PETTAME_DEAD);
        }
        engine.sendFail(send, sp.id(), error, castCount);
        return true;
    }

    /** Extra effects 2/3 of 1515 are TARGET_UNIT_CASTER. */
    static Unit effectUnit(SpellEngine engine, int spellId, int index, Unit caster, Unit packetTarget) {
        if (spellId == TAME_BEAST && index > 0 && caster != null) {
            return caster;
        }
        Unit unit = engine.combo.effectUnit(spellId, index, caster, packetTarget);
        // The speed of Shadowstep is for the rogue, not for the enemy it steps to.
        return index > 0 && caster != null ? engine.rules.auraTargets.unitFor(spellId, index, caster, unit, null) : unit;
    }

    static void noteChannel(Player caster, Unit target) {
        if (caster != null) {
            caster.channelGuid = target == null ? 0L : target.guid;
        }
    }

    /** Dummy aura 1515 OnApply: AddThreat 1000 so the beast attacks the hunter. */
    static void onDummyApply(SpellEngine engine, Unit caster, Unit target, SpellEngine.SpellInfo sp, long nowMs) {
        if (sp == null || sp.id() != TAME_BEAST || sp.aura() != SpellEngine.SPELL_AURA_DUMMY) {
            return;
        }
        if (!(caster instanceof Player hunter) || !(target instanceof Creature beast) || !beast.alive()) {
            return;
        }
        beast.threatManager.add(hunter, TAME_THREAT);
        beastAttackHunter(hunter, beast, nowMs);
        BiConsumer<Integer, byte[]> send = engine.effectSend;
        if (send == null && hunter.session != null) {
            send = hunter.session::send;
        }
        if (send != null) {
            send.accept(Opcodes.SMSG_ATTACKSTART, new Combat().encodeAttackStart(beast.guid, hunter.guid));
        }
    }

    /**
     * Spell::update CHANNELING: XYZ change + ChannelInterruptFlags MOVING cancels Tame Beast.
     * Drain Life is left alone (out of this fix).
     */
    static void interruptOnMove(SpellEngine engine, GameMap map, Player hunter,
                                BiConsumer<Integer, byte[]> send) {
        if (engine == null || hunter == null || !hunter.channeling || !hasTameAura(hunter)) {
            return;
        }
        long beastGuid = hunter.channelGuid;
        engine.cancelChannel(hunter, send);
        dropTameAura(engine, hunter);
        if (map != null) {
            Creature beast = map.creatures.get(beastGuid);
            if (beast != null) {
                dropTameAura(engine, beast);
            }
        }
    }

    /** Periodic trigger 13481 lands on the channel beast, not the hunter holding the aura. */
    static Unit triggerTarget(SpellEngine engine, Unit caster, Unit holder, SpellEngine.SpellInfo nested) {
        if (nested == null || nested.effect() != SpellEngine.EFFECT_TAME_CREATURE) {
            return holder;
        }
        if (!(caster instanceof Player hunter) || engine.effectMap == null) {
            return holder;
        }
        Creature beast = engine.effectMap.creatures.get(hunter.channelGuid);
        return beast != null ? beast : holder;
    }

    /**
     * Effect 55. When ObjectMgr is present, run TAMECREATURE CheckCast and send
     * {@code SMSG_PET_TAME_FAILURE}. Domain unit tests with no catalog keep the previous apply.
     */
    static void complete(SpellEngine engine, Unit caster, Unit target) {
        if (!(caster instanceof Player hunter)) {
            return;
        }
        if (hunter.clazz != Player.CLASS_HUNTER) {
            fail(hunter, sendOf(engine, hunter), PETTAME_UNITSCANTTAME);
            return;
        }
        if (!(target instanceof Creature beast) || beast.entry <= 0) {
            fail(hunter, sendOf(engine, hunter), PETTAME_INVALIDCREATURE);
            return;
        }
        ObjectMgr mgr = engine.wiring().objectMgr();
        if (mgr != null) {
            int reason = tameFailure(engine, hunter, beast);
            if (reason != 0) {
                fail(hunter, sendOf(engine, hunter), reason);
                engine.cancelChannel(hunter, sendOf(engine, hunter));
                return;
            }
        }
        Pet pet = new Pet();
        pet.guid = PetBodies.nextPetGuid();
        pet.entry = beast.entry;
        pet.happiness = PET_HAPPINESS;
        pet.level = beast.level;
        pet.name = engine.rules.petCare.firstName(template(engine, beast.entry), beast);
        pet.summoned = true;
        pet.petType = Pet.HUNTER_PET;
        pet.canRename = true;
        hunter.setOwnPet(pet);
        despawnBeast(engine, hunter, beast);
        spawnPetBody(engine, hunter, pet, beast);
        engine.rules.petCare.tamed(engine, hunter, pet);
        if (pet.asUnit() instanceof Creature body) {
            PetCare.show(pet, body);
        }
        engine.rules.petSpells.shown(engine, hunter, pet);
        BiConsumer<Integer, byte[]> send = sendOf(engine, hunter);
        assignCurrent(hunter, pet, send);
        engine.cancelChannel(hunter, send);
    }

    /** CMaNGOS Player::SetPet + PetSpellInitialize after tame or Call Pet. */
    static void assignCurrent(Player hunter, Pet pet, BiConsumer<Integer, byte[]> send) {
        if (hunter == null || pet == null) {
            return;
        }
        pet.summoned = true;
        hunter.setOwnPet(pet);
        hunter.setGuid(UpdateFields.UNIT_FIELD_SUMMON, pet.guid);
        hunter.setControllingPet(true);
        seedBar(pet);
        if (send != null) {
            send.accept(Opcodes.SMSG_PET_SPELLS, encodeBar(pet));
            var pkt = UpdateBuilder.maybeCompress(UpdateBuilder.values(hunter,
                    UpdateFields.UNIT_FIELD_SUMMON, UpdateFields.UNIT_FIELD_SUMMON + 1,
                    UpdateFields.PLAYER_FIELD_BYTES));
            send.accept(pkt.opcode(), pkt.payload());
        }
    }

    /** Hunter keeps the saved pet; warlock / summon pets despawn. */
    static void dismiss(SpellEngine engine, Player owner) {
        Pet pet = owner.controlledPet();
        if (pet.enslaved) {
            Enslaving.letGo(engine, owner, pet);
            return;
        }
        if (owner.clazz == Player.CLASS_HUNTER && pet.petType == Pet.HUNTER_PET) {
            unsummonKeep(engine, owner);
            return;
        }
        unsummonKeep(engine, owner);
        owner.setOwnPet(null);
    }

    /** The next demon takes the place of the first. A companion stands apart from that. */
    static void makeRoom(SpellEngine engine, Player owner) {
        unsummonKeep(engine, owner);
    }

    /** Dismiss Pet: unsummon the body, keep the saved hunter pet for Call Pet. */
    static void unsummonKeep(SpellEngine engine, Player hunter) {
        Pet pet = hunter == null ? null : hunter.controlledPet();
        if (pet == null) {
            return;
        }
        if (pet.enslaved) {
            Enslaving.letGo(engine, hunter, pet);
            return;
        }
        if (pet.summoned) {
            pet.remember();
        }
        pet.summoned = false;
        despawnPetBody(engine, hunter, pet);
        hunter.setGuid(UpdateFields.UNIT_FIELD_SUMMON, 0);
        hunter.setControllingPet(false);
        BiConsumer<Integer, byte[]> send = sendOf(engine, hunter);
        if (send != null) {
            WowBuffer hide = new WowBuffer(8);
            hide.putU64(0);
            send.accept(Opcodes.SMSG_PET_SPELLS, hide.array());
            var pkt = UpdateBuilder.maybeCompress(UpdateBuilder.values(hunter,
                    UpdateFields.UNIT_FIELD_SUMMON, UpdateFields.UNIT_FIELD_SUMMON + 1,
                    UpdateFields.PLAYER_FIELD_BYTES));
            send.accept(pkt.opcode(), pkt.payload());
        }
    }

    /** CMaNGOS hunter EffectSummonPet → LoadPetFromDB of the current saved pet. */
    static void resummon(SpellEngine engine, Player hunter) {
        Pet pet = hunter == null ? null : hunter.ownPet();
        if (pet == null || pet.summoned) {
            return;
        }
        spawnSavedBody(engine, hunter, pet);
        assignCurrent(hunter, pet, sendOf(engine, hunter));
    }

    /** CMaNGOS EffectSummonDeadPet: the beast stands up beside its hunter with a part of its health. */
    static void revive(SpellEngine engine, Unit caster, int healthPct) {
        Pet pet = caster instanceof Player p ? p.ownPet() : null;
        if (!(caster instanceof Player hunter) || pet == null || pet.summoned && pet.alive) {
            return;
        }
        if (pet.summoned) {
            despawnPetBody(engine, hunter, pet);
        }
        pet.alive = true;
        pet.savedHealth = 0;
        spawnSavedBody(engine, hunter, pet);
        assignCurrent(hunter, pet, sendOf(engine, hunter));
        if (pet.asUnit() instanceof Creature body) {
            body.setHealth(Math.max(1, body.maxHealth() * healthPct / 100));
            engine.wiring().visibilityUpdater().accept(body);
        }
    }

    private static int tameFailure(SpellEngine engine, Player hunter, Creature beast) {
        if (beast.pet || beast.charmer) {
            return PETTAME_CREATUREALREADYOWNED;
        }
        if (beast.level > hunter.level) {
            return PETTAME_TOOHIGHLEVEL;
        }
        if (!isTameable(engine, beast)) {
            return PETTAME_NOTTAMEABLE;
        }
        if (hunter.ownPet() != null) {
            return PETTAME_ANOTHERSUMMONACTIVE;
        }
        return 0;
    }

    private static boolean isBeast(SpellEngine engine, Unit target) {
        if (!(target instanceof Creature c)) {
            return false;
        }
        CreatureTemplate t = template(engine, c.entry);
        return t != null && t.type() == CREATURE_TYPE_BEAST;
    }

    private static boolean isTameable(SpellEngine engine, Creature beast) {
        CreatureTemplate t = template(engine, beast.entry);
        return t != null && t.type() == CREATURE_TYPE_BEAST && t.family() != 0
                && (t.typeFlags() & TYPE_FLAG_TAMEABLE) != 0;
    }

    private static CreatureTemplate template(SpellEngine engine, int entry) {
        ObjectMgr mgr = engine.wiring().objectMgr();
        return mgr == null ? null : mgr.creature(entry);
    }

    private static void despawnBeast(SpellEngine engine, Player hunter, Creature beast) {
        beast.setHealth(0);
        GameMap map = engine.effectMap;
        if (map != null) {
            map.remove(beast);
        }
        BiConsumer<Integer, byte[]> send = sendOf(engine, hunter);
        if (send != null) {
            WowBuffer gone = new WowBuffer(8);
            gone.putU64(beast.guid);
            send.accept(Opcodes.SMSG_DESTROY_OBJECT, gone.array());
        }
    }

    private static void spawnPetBody(SpellEngine engine, Player hunter, Pet pet, Creature beast) {
        GameMap map = engine.effectMap;
        if (map == null) {
            return;
        }
        PetBodies.named(engine.wiring().objectMgr(), pet);
        Creature body = new Creature();
        body.guid = pet.guid;
        body.pet = true;
        body.playerControlledPet = true;
        int display = 0;
        CreatureTemplate t = template(engine, beast.entry);
        if (t != null) {
            display = t.display();
        }
        body.applyTemplate(beast.entry, pet.name, display, hunter.faction, Math.max(1, beast.maxHealth()),
                Math.max(1, pet.level));
        body.mapId = hunter.mapId;
        body.relocate(beast.x, beast.y, beast.z, hunter.o);
        body.setHealth(Math.max(1, beast.maxHealth() > 0 ? beast.maxHealth() : 1));
        bindOwner(body, hunter, pet, engine.wiring().objectMgr());
        engine.rules.pets.apply(engine, body, pet, Math.max(1, pet.level));
        engine.rules.pets.spellsOf(pet.entry).forEach(pet::learnSpell);
        map.add(body);
        pet.bindBody(body);
        engine.wiring().visibilityUpdater().accept(body);
    }

    private static void spawnSavedBody(SpellEngine engine, Player hunter, Pet pet) {
        GameMap map = engine.effectMap;
        if (map == null) {
            return;
        }
        if (pet.guid == 0) {
            pet.guid = PetBodies.nextPetGuid();
        }
        if (map.creatures.containsKey(pet.guid)) {
            return;
        }
        PetBodies.named(engine.wiring().objectMgr(), pet);
        Creature body = new Creature();
        body.guid = pet.guid;
        body.pet = true;
        body.playerControlledPet = true;
        int display = 0;
        CreatureTemplate t = template(engine, pet.entry);
        if (t != null) {
            display = t.display();
        }
        int hp = Math.max(1, pet.level * 40);
        body.applyTemplate(pet.entry, pet.name, display, hunter.faction, hp, Math.max(1, pet.level));
        body.mapId = hunter.mapId;
        PetBodies.beside(body, hunter);
        body.setHealth(hp);
        bindOwner(body, hunter, pet, engine.wiring().objectMgr());
        engine.rules.pets.apply(engine, body, pet, Math.max(1, pet.level));
        // One from before its spells were kept; a pet that forgot them on purpose does not get them back.
        if (pet.spells.isEmpty() && pet.unlearnSec == 0) {
            engine.rules.pets.spellsOf(pet.entry).forEach(pet::learnSpell);
        }
        map.add(body);
        pet.bindBody(body);
        pet.restore();
        engine.rules.petSpells.passives(engine, pet, pet.spells);
        engine.wiring().visibilityUpdater().accept(body);
    }

    private static void despawnPetBody(SpellEngine engine, Player hunter, Pet pet) {
        GameMap map = engine.effectMap;
        if (map != null) {
            Creature body = map.creatures.get(pet.guid);
            if (body != null) {
                map.remove(body);
            }
        }
        BiConsumer<Integer, byte[]> send = sendOf(engine, hunter);
        if (pet.guid != 0) {
            WowBuffer gone = new WowBuffer(8);
            gone.putU64(pet.guid);
            if (hunter.session != null) {
                // Forgets it as well, so that the client gets it anew when it is called back.
                hunter.session.destroyObject(pet.guid, gone.array());
            } else if (send != null) {
                send.accept(Opcodes.SMSG_DESTROY_OBJECT, gone.array());
            }
        }
    }

    private static void fail(Player hunter, BiConsumer<Integer, byte[]> send, int reason) {
        if (send == null) {
            return;
        }
        send.accept(Opcodes.SMSG_PET_TAME_FAILURE, new byte[]{(byte) reason});
    }

    /** CMaNGOS InitPetCreateSpells → CharmInfo::InitPetActionBar when the saved bar is empty. */
    private static void seedBar(Pet pet) {
        for (int act : pet.actionBar) {
            if (act != 0) {
                return;
            }
        }
        PetHandlerBar.seedDefaults(pet.actionBar);
        for (int i = 0; i < pet.spells.size() && i < PetHandlerBar.SPELL_SLOT_END - PetHandlerBar.SPELL_SLOT_START; i++) {
            pet.actionBar[PetHandlerBar.SPELL_SLOT_START + i] = pet.spells.get(i) | PetHandlerBar.ACT_ENABLED << 24;
        }
    }

    /** SMSG_PET_SPELLS — pet.md raw guid. */
    static byte[] encodeBar(Pet pet) {
        WowBuffer b = new WowBuffer(64);
        b.putU64(pet.guid);
        b.putU32(0);
        b.putU8(pet.reactState);
        b.putU8(pet.commandState);
        b.putU16(0);
        for (int i = 0; i < 10; i++) {
            b.putU32(pet.actionBar[i]);
        }
        b.putU8(pet.spells.size());
        for (int spell : pet.spells) {
            b.putU32(spell | PetHandlerBar.ACT_ENABLED << 24);
        }
        b.putU8(0);
        return b.array();
    }

    /** CMaNGOS AttackStart from the beast only — hunter stays off auto-attack. */
    private static void beastAttackHunter(Player hunter, Creature beast, long nowMs) {
        hunter.inCombat = true;
        hunter.setInt(UpdateFields.UNIT_FIELD_FLAGS,
                hunter.getInt(UpdateFields.UNIT_FIELD_FLAGS) | Unit.UNIT_FLAG_IN_COMBAT);
        beast.inCombat = true;
        beast.victim = hunter.guid;
        beast.setGuid(UpdateFields.UNIT_FIELD_TARGET, hunter.guid);
        beast.setInt(UpdateFields.UNIT_FIELD_FLAGS,
                beast.getInt(UpdateFields.UNIT_FIELD_FLAGS) | Unit.UNIT_FLAG_IN_COMBAT);
        hunter.addAttacker(beast);
        beast.lastMeleeMs = nowMs;
        beast.lastHitMs = nowMs;
        beast.lastRefreshX = beast.x;
        beast.lastRefreshY = beast.y;
        int swing = beast.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME);
        beast.meleeCooldownMs = swing > 0 ? swing : 2000;
        if (beast.combatStartMs == 0) {
            beast.combatStartMs = nowMs;
            beast.combatStartX = beast.x;
            beast.combatStartY = beast.y;
        }
        if (beast.combatMovement) {
            beast.motion.moveChase(hunter);
        }
    }

    private static void bindOwner(Creature body, Player hunter, Pet pet, ObjectMgr mgr) {
        body.setGuid(UpdateFields.UNIT_FIELD_SUMMONEDBY, hunter.guid);
        body.setGuid(UpdateFields.UNIT_FIELD_CREATEDBY, hunter.guid);
        body.setInt(UpdateFields.UNIT_FIELD_PETNUMBER, Guid.petNumber(pet.guid));
        body.setInt(UpdateFields.UNIT_FIELD_FLAGS,
                body.getInt(UpdateFields.UNIT_FIELD_FLAGS) | Unit.UNIT_FLAG_PLAYER_CONTROLLED);
        body.setInt(UpdateFields.UNIT_FIELD_POWER5, pet.happiness);
        PetCare.show(pet, body);
        body.setInt(UpdateFields.UNIT_FIELD_MAXPOWER5, POWER_HAPPINESS_DEFAULT);
        body.setInt(UpdateFields.UNIT_FIELD_POWER3, POWER_FOCUS_DEFAULT);
        body.setInt(UpdateFields.UNIT_FIELD_MAXPOWER3, POWER_FOCUS_DEFAULT);
        int bytes0 = (Player.CLASS_WARRIOR << 8) | (GENDER_NONE << 16) | (POWER_FOCUS << 24);
        body.setInt(UpdateFields.UNIT_FIELD_BYTES_0, bytes0);
        int bytes2 = SHEATH_STATE_MELEE | (Player.PLAYER_CONTROLLED_DEBUFF_LIMIT << 8) | pet.unitBytes2();
        body.setInt(UpdateFields.UNIT_FIELD_BYTES_2, bytes2);
        body.setInt(UpdateFields.UNIT_FIELD_PET_NAME_TIMESTAMP, pet.nameTimestamp);
        body.setInt(UpdateFields.UNIT_FIELD_PETEXPERIENCE, pet.experience);
        body.setInt(UpdateFields.UNIT_FIELD_PETNEXTLEVELEXP, mgr.levelStats.xpForLevel(pet.level) / 4);
    }

    private static boolean hasTameAura(Player hunter) {
        for (Unit.Aura a : hunter.auras) {
            if (a.spellId() == TAME_BEAST) {
                return true;
            }
        }
        return false;
    }

    private static void dropTameAura(SpellEngine engine, Unit target) {
        engine.cancelAura(target, TAME_BEAST);
        engine.unapplyAura(target, TAME_BEAST);
    }

    private static BiConsumer<Integer, byte[]> sendOf(SpellEngine engine, Player hunter) {
        if (engine.effectSend != null) {
            return engine.effectSend;
        }
        return hunter.session != null ? hunter.session::send : null;
    }
}
