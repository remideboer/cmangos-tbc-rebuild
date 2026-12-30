package org.tbc.world;

import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.classless.HeroClassUnlock;
import org.tbc.world.companion.role.CompanionRole;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PacketSink;
import org.tbc.world.session.PetHandler;
import org.tbc.world.session.WorldSession;
import org.tbc.world.spell.SpellCastTargets;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Measurement fight for combat-log coverage. Prints opcode counts and first-packet structure
 * for player / pet / companion / mob. Does not assert a full CMaNGOS log.
 */
class CombatLogCoverageMeasureTest {
    private static final Account ACC =
            new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    private static final Account WATCH =
            new Account(2, "WATCH", new byte[40], 3, 1, "Win", "x86");
    /** Blood Elf Arcane Torrent — SpellBuiltinSeed EFFECT_ENERGIZE 28730. */
    private static final int ARCANE_TORRENT = 28730;
    private static final int FIGHT_MS = 30_000;
    private static final int TICK_MS = 50;

    @Test
    void scriptedFightShouldDumpCombatLogOpcodeCoverage() {
        World world = World.inMemory();
        Sink owner = login(world, ACC, "Hunt", 3, Player.CLASS_HUNTER);
        Player hunter = owner.session.player();
        hunter.spells.add(HeroClassUnlock.SPELL_ARCANE_SHOT);
        hunter.spells.add(HeroClassUnlock.SPELL_SERPENT_STING);
        hunter.spells.add(SpellEngine.HUNTERS_MARK);
        hunter.spells.add(ARCANE_TORRENT);
        hunter.setInt(UpdateFields.UNIT_FIELD_POWER1, 2000);
        hunter.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 2000);
        hunter.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 400);
        hunter.setHealth(200);

        summonDummyPet(owner, world);
        assertNotNull(hunter.pet, "dummy pet");
        hunter.pet.learnSpell(SpellEngine.FIREBALL);
        long petGuid = hunter.pet.guid;

        Player alt = world.characters.create(ACC.id(), "Heal", 1, Player.CLASS_PALADIN, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        alt.spells.add(SpellEngine.HOLY_LIGHT);
        alt.spells.add(SpellEngine.POWER_WORD_FORTITUDE);
        alt.setInt(UpdateFields.UNIT_FIELD_POWER1, 2000);
        alt.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 2000);
        world.characters.save(alt);
        world.companions.summon(world, hunter, "Heal");
        world.companions.setRole(hunter, 0, CompanionRole.HEALER);
        Creature companion = hunter.companion.worldBody();
        assertNotNull(companion, "companion body");
        companion.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 2000);
        companion.setInt(UpdateFields.UNIT_FIELD_POWER1, 2000);

        Sink watch = login(world, WATCH, "Watch", 1, 1);
        Player watcher = watch.session.player();
        float ox = watcher.x;
        float oy = watcher.y;
        watcher.relocate(hunter.x + 2f, hunter.y, hunter.z, hunter.o);
        world.map(hunter.mapId, hunter.instanceId).reindex(watcher, ox, oy);

        Creature prey = world.objectMgr.spawnCreature(6, hunter.mapId, hunter.x + 2f, hunter.y, hunter.z, hunter.o,
                world.scripts);
        world.map(hunter.mapId, hunter.instanceId).add(prey);
        prey.relocate(hunter.x + 2f, hunter.y, hunter.z, hunter.o + (float) Math.PI);
        prey.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 8000);
        prey.setHealth(8000);
        hunter.relocate(hunter.x, hunter.y, hunter.z, 0f);
        world.map(hunter.mapId, hunter.instanceId).reindex(prey, prey.x, prey.y);

        owner.clear();
        watch.clear();

        select(owner, world, prey.guid);
        attack(owner, world, prey.guid);
        petAction(owner, world, petGuid, PetHandler.COMMAND_ATTACK, prey.guid);
        petCast(owner, world, petGuid, SpellEngine.FIREBALL, prey.guid);
        cast(owner, world, SpellEngine.HUNTERS_MARK, prey.guid);
        step(owner, watch, world, 1500);
        cast(owner, world, HeroClassUnlock.SPELL_SERPENT_STING, prey.guid);
        step(owner, watch, world, 1500);
        cast(owner, world, HeroClassUnlock.SPELL_ARCANE_SHOT, prey.guid);
        step(owner, watch, world, 1500);
        hunter.setInt(UpdateFields.UNIT_FIELD_POWER1, 0);
        cast(owner, world, ARCANE_TORRENT, hunter.guid);

        int elapsed = 0;
        while (elapsed < FIGHT_MS && prey.alive() && hunter.alive()) {
            step(owner, watch, world, TICK_MS);
            elapsed += TICK_MS;
        }

        dump("owner", owner, hunter.guid, petGuid, companion.guid, prey.guid);
        dump("nearby", watch, hunter.guid, petGuid, companion.guid, prey.guid);
        System.out.println("FIGHT elapsedMs=" + elapsed + " preyHp=" + prey.health()
                + " hunterHp=" + hunter.health() + " preyAlive=" + prey.alive()
                + " petGuid=" + Long.toHexString(petGuid)
                + " companionGuid=" + Long.toHexString(companion.guid)
                + " petVictim=" + Long.toHexString(hunter.pet == null ? 0 : hunter.pet.victim)
                + " companionVictim=" + Long.toHexString(companion.victim)
                + " hunterVictim=" + Long.toHexString(hunter.victim)
                + " companionHp=" + companion.health() + "/" + companion.maxHealth());
        Creature petBody = world.map(hunter.mapId, hunter.instanceId).creatures.get(petGuid);
        System.out.println("OWNERSHIP companion SUMMONEDBY="
                + Long.toHexString(companion.getGuid(UpdateFields.UNIT_FIELD_SUMMONEDBY))
                + " CREATEDBY=" + Long.toHexString(companion.getGuid(UpdateFields.UNIT_FIELD_CREATEDBY))
                + " pet SUMMONEDBY=" + Long.toHexString(
                        petBody == null ? 0 : petBody.getGuid(UpdateFields.UNIT_FIELD_SUMMONEDBY))
                + " pet CREATEDBY=" + Long.toHexString(
                        petBody == null ? 0 : petBody.getGuid(UpdateFields.UNIT_FIELD_CREATEDBY))
                + " player SUMMON=" + Long.toHexString(hunter.getGuid(UpdateFields.UNIT_FIELD_SUMMON)));

        assertTrue(owner.count(Opcodes.SMSG_ATTACKERSTATEUPDATE) > 0
                        || owner.count(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG) > 0,
                "fight must emit some combat packet");
    }

    private static void dump(String who, Sink sink, long player, long pet, long companion, long mob) {
        System.out.println("=== RECIPIENT " + who + " ===");
        int[] ops = {
                Opcodes.SMSG_ATTACKERSTATEUPDATE,
                Opcodes.SMSG_SPELL_START,
                Opcodes.SMSG_SPELL_GO,
                Opcodes.SMSG_SPELLNONMELEEDAMAGELOG,
                Opcodes.SMSG_SPELLLOGMISS,
                Opcodes.SMSG_SPELLHEALLOG,
                Opcodes.SMSG_SPELLENERGIZELOG,
                Opcodes.SMSG_PERIODICAURALOG,
                Opcodes.SMSG_SPELLLOGEXECUTE,
                Opcodes.SMSG_SPELLDAMAGESHIELD,
                Opcodes.SMSG_UPDATE_AURA_DURATION,
                Opcodes.SMSG_SET_EXTRA_AURA_INFO,
                Opcodes.SMSG_PARTYKILLLOG,
                Opcodes.SMSG_ATTACKSTART,
                Opcodes.SMSG_ATTACKSTOP,
                Opcodes.SMSG_CAST_RESULT
        };
        for (int op : ops) {
            System.out.println("COUNT " + Opcodes.name(op) + " " + sink.count(op));
        }
        classifyAttackers(sink, player, pet, companion, mob);
        classifySpellLogs(sink, player, pet, companion, mob);
        firstStruct(sink);
    }

    private static void classifyAttackers(Sink sink, long player, long pet, long companion, long mob) {
        Map<String, Integer> by = new LinkedHashMap<>();
        by.put("player", 0);
        by.put("pet", 0);
        by.put("companion", 0);
        by.put("mob", 0);
        by.put("other", 0);
        for (byte[] p : sink.all(Opcodes.SMSG_ATTACKERSTATEUPDATE)) {
            long atk = packedAfterHitInfo(p);
            if (atk == player) {
                by.merge("player", 1, Integer::sum);
            } else if (atk == pet) {
                by.merge("pet", 1, Integer::sum);
            } else if (atk == companion) {
                by.merge("companion", 1, Integer::sum);
            } else if (atk == mob) {
                by.merge("mob", 1, Integer::sum);
            } else {
                by.merge("other", 1, Integer::sum);
                System.out.println("ATTACKER other guid=" + Long.toHexString(atk));
            }
        }
        System.out.println("MELEE_BY " + by);
    }

    private static void classifySpellLogs(Sink sink, long player, long pet, long companion, long mob) {
        Map<String, Integer> dmg = emptySrc();
        for (byte[] p : sink.all(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG)) {
            int off = skipPacked(p, 0);
            long atk = packedAt(p, off);
            bump(dmg, atk, player, pet, companion, mob);
        }
        System.out.println("SPELLDMG_BY " + dmg);
        Map<String, Integer> heal = emptySrc();
        for (byte[] p : sink.all(Opcodes.SMSG_SPELLHEALLOG)) {
            int off = skipPacked(p, 0);
            long caster = packedAt(p, off);
            bump(heal, caster, player, pet, companion, mob);
        }
        System.out.println("HEAL_BY " + heal);
        Map<String, Integer> dots = emptySrc();
        for (byte[] p : sink.all(Opcodes.SMSG_PERIODICAURALOG)) {
            int off = skipPacked(p, 0);
            long caster = packedAt(p, off);
            bump(dots, caster, player, pet, companion, mob);
        }
        System.out.println("PERIODIC_BY " + dots);
        Map<String, Integer> starts = emptySrc();
        for (byte[] p : sink.all(Opcodes.SMSG_SPELL_START)) {
            long caster = packedAt(p, 0);
            bump(starts, caster, player, pet, companion, mob);
        }
        System.out.println("START_BY " + starts);
        Map<String, Integer> gos = emptySrc();
        for (byte[] p : sink.all(Opcodes.SMSG_SPELL_GO)) {
            long caster = packedAt(p, 0);
            bump(gos, caster, player, pet, companion, mob);
        }
        System.out.println("GO_BY " + gos);
    }

    private static void firstStruct(Sink sink) {
        byte[] melee = sink.first(Opcodes.SMSG_ATTACKERSTATEUPDATE);
        if (melee != null) {
            WowBuffer b = new WowBuffer(melee);
            int hit = b.getU32();
            long atk = b.getPackedGuid();
            long tgt = b.getPackedGuid();
            int dmg = b.getU32();
            int lines = b.getU8();
            System.out.println("STRUCT ATTACKERSTATE hitInfo=0x" + Integer.toHexString(hit)
                    + " atk=" + Long.toHexString(atk) + " tgt=" + Long.toHexString(tgt)
                    + " dmg=" + dmg + " lines=" + lines + " size=" + melee.length);
        }
        byte[] dmg = sink.first(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG);
        if (dmg != null) {
            WowBuffer b = new WowBuffer(dmg);
            long tgt = b.getPackedGuid();
            long atk = b.getPackedGuid();
            int spell = b.getU32();
            int amount = b.getU32();
            int school = b.getU8();
            System.out.println("STRUCT SPELLDMG tgt=" + Long.toHexString(tgt) + " atk=" + Long.toHexString(atk)
                    + " spell=" + spell + " amount=" + amount + " school=" + school + " size=" + dmg.length
                    + " remain=" + b.remaining());
        }
        byte[] heal = sink.first(Opcodes.SMSG_SPELLHEALLOG);
        if (heal != null) {
            WowBuffer b = new WowBuffer(heal);
            System.out.println("STRUCT HEAL tgt=" + Long.toHexString(b.getPackedGuid())
                    + " caster=" + Long.toHexString(b.getPackedGuid())
                    + " spell=" + b.getU32() + " amount=" + b.getU32()
                    + " crit=" + b.getU8() + " unused=" + b.getU8() + " size=" + heal.length
                    + " remain=" + b.remaining());
        }
        byte[] per = sink.first(Opcodes.SMSG_PERIODICAURALOG);
        if (per != null) {
            WowBuffer b = new WowBuffer(per);
            System.out.println("STRUCT PERIODIC tgt=" + Long.toHexString(b.getPackedGuid())
                    + " caster=" + Long.toHexString(b.getPackedGuid())
                    + " spell=" + b.getU32() + " count=" + b.getU32()
                    + " aura=" + b.getU32() + " size=" + per.length);
        }
        byte[] start = sink.first(Opcodes.SMSG_SPELL_START);
        if (start != null) {
            WowBuffer b = new WowBuffer(start);
            System.out.println("STRUCT START c1=" + Long.toHexString(b.getPackedGuid())
                    + " c2=" + Long.toHexString(b.getPackedGuid())
                    + " spell=" + b.getU32() + " size=" + start.length);
        }
        byte[] miss = sink.first(Opcodes.SMSG_SPELLLOGMISS);
        if (miss != null) {
            WowBuffer b = new WowBuffer(miss);
            System.out.println("STRUCT MISS spell=" + b.getU32() + " casterRaw=" + Long.toHexString(b.getU64())
                    + " size=" + miss.length);
        }
        byte[] kill = sink.first(Opcodes.SMSG_PARTYKILLLOG);
        if (kill != null) {
            WowBuffer b = new WowBuffer(kill);
            System.out.println("STRUCT PARTYKILL killer=" + Long.toHexString(b.getU64())
                    + " victim=" + Long.toHexString(b.getU64()) + " size=" + kill.length);
        }
        for (byte[] fail : sink.all(Opcodes.SMSG_CAST_RESULT)) {
            WowBuffer b = new WowBuffer(fail);
            System.out.println("STRUCT CAST_RESULT size=" + fail.length + " hex=" + hex(fail));
        }
        byte[] nrg = sink.first(Opcodes.SMSG_SPELLENERGIZELOG);
        if (nrg != null) {
            WowBuffer b = new WowBuffer(nrg);
            System.out.println("STRUCT ENERGIZE tgt=" + Long.toHexString(b.getPackedGuid())
                    + " caster=" + Long.toHexString(b.getPackedGuid())
                    + " spell=" + b.getU32() + " size=" + nrg.length);
        }
    }

    private static Map<String, Integer> emptySrc() {
        Map<String, Integer> by = new LinkedHashMap<>();
        by.put("player", 0);
        by.put("pet", 0);
        by.put("companion", 0);
        by.put("mob", 0);
        by.put("other", 0);
        return by;
    }

    private static void bump(Map<String, Integer> by, long guid, long player, long pet, long companion, long mob) {
        if (guid == player) {
            by.merge("player", 1, Integer::sum);
        } else if (guid == pet) {
            by.merge("pet", 1, Integer::sum);
        } else if (guid == companion) {
            by.merge("companion", 1, Integer::sum);
        } else if (guid == mob) {
            by.merge("mob", 1, Integer::sum);
        } else {
            by.merge("other", 1, Integer::sum);
        }
    }

    private static long packedAfterHitInfo(byte[] p) {
        WowBuffer b = new WowBuffer(p);
        b.getU32();
        return b.getPackedGuid();
    }

    private static long packedAt(byte[] p, int off) {
        WowBuffer b = new WowBuffer(p);
        int skip = off;
        while (skip-- > 0) {
            b.getU8();
        }
        return b.getPackedGuid();
    }

    private static int skipPacked(byte[] p, int off) {
        int mask = p[off] & 0xFF;
        int i = off + 1;
        for (int bit = 0; bit < 8; bit++) {
            if ((mask & (1 << bit)) != 0) {
                i++;
            }
        }
        return i;
    }

    private static void step(Sink owner, Sink watch, World world, int ms) {
        world.advanceMs(ms);
        owner.session.tick(world, ms);
        watch.session.tick(world, ms);
        world.tick(ms);
    }

    private static String hex(byte[] p) {
        StringBuilder sb = new StringBuilder();
        for (byte v : p) {
            sb.append(String.format("%02x", v & 0xFF));
        }
        return sb.toString();
    }

    private static Sink login(World world, Account acc, String name, int race, int clazz) {
        Sink sink = new Sink();
        WorldSession s = new WorldSession(sink, 1);
        s.injectAccount(acc);
        Player created = world.characters.create(acc.id(), name, race, clazz, 0, 1, 1, 1, 1, 0, world.objectMgr);
        WowBuffer g = new WowBuffer(8);
        g.putU64(created.guid);
        s.handle(world, Opcodes.CMSG_PLAYER_LOGIN, g.array());
        world.addSession(s);
        sink.session = s;
        return sink;
    }

    private static void summonDummyPet(Sink client, World world) {
        WowBuffer summon = new WowBuffer(20);
        summon.putU64(0);
        summon.putU32(PetHandler.COMMAND_ATTACK | (PetHandler.ACT_COMMAND << 24));
        summon.putU64(0);
        client.session.handle(world, Opcodes.CMSG_PET_ACTION, summon.array());
    }

    private static void petAction(Sink client, World world, long petGuid, int cmd, long target) {
        WowBuffer act = new WowBuffer(20);
        act.putU64(petGuid);
        act.putU32(cmd | (PetHandler.ACT_COMMAND << 24));
        act.putU64(target);
        client.session.handle(world, Opcodes.CMSG_PET_ACTION, act.array());
    }

    private static void petCast(Sink client, World world, long petGuid, int spellId, long target) {
        WowBuffer b = new WowBuffer(32);
        b.putU64(petGuid);
        b.putU32(spellId);
        b.putU32(SpellCastTargets.UNIT);
        b.putPackedGuid(target);
        client.session.handle(world, Opcodes.CMSG_PET_CAST_SPELL, b.array());
    }

    private static void select(Sink client, World world, long guid) {
        WowBuffer b = new WowBuffer(8);
        b.putU64(guid);
        client.session.handle(world, Opcodes.CMSG_SET_SELECTION, b.array());
    }

    private static void attack(Sink client, World world, long guid) {
        WowBuffer b = new WowBuffer(8);
        b.putU64(guid);
        client.session.handle(world, Opcodes.CMSG_ATTACKSWING, b.array());
    }

    private static void cast(Sink client, World world, int spellId, long target) {
        WowBuffer b = new WowBuffer(24);
        b.putU32(spellId);
        b.putU8(1);
        b.putU32(target == client.session.player().guid ? 0 : SpellCastTargets.UNIT);
        if (target != client.session.player().guid) {
            b.putPackedGuid(target);
        }
        client.session.handle(world, Opcodes.CMSG_CAST_SPELL, b.array());
    }

    private static final class Sink implements PacketSink {
        final List<Integer> ops = new ArrayList<>();
        final List<byte[]> payloads = new ArrayList<>();
        WorldSession session;

        void clear() {
            ops.clear();
            payloads.clear();
        }

        int count(int opcode) {
            int n = 0;
            for (int op : ops) {
                if (op == opcode) {
                    n++;
                }
            }
            return n;
        }

        byte[] first(int opcode) {
            for (int i = 0; i < ops.size(); i++) {
                if (ops.get(i) == opcode) {
                    return payloads.get(i);
                }
            }
            return null;
        }

        List<byte[]> all(int opcode) {
            List<byte[]> out = new ArrayList<>();
            for (int i = 0; i < ops.size(); i++) {
                if (ops.get(i) == opcode) {
                    out.add(payloads.get(i));
                }
            }
            return out;
        }

        @Override
        public void send(int opcode, byte[] payload) {
            ops.add(opcode);
            payloads.add(payload == null ? new byte[0] : payload);
        }

        @Override
        public void close() {
        }
    }
}
