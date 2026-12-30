package org.tbc;

import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.companion.CompanionBehavior;
import org.tbc.world.companion.role.CompanionRole;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PetHandler;
import org.tbc.world.spell.SpellCastTargets;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellInfo;
import org.tbc.world.spell.SpellRules;
import org.tbc.world.spell.effects.SummonEffects;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Companion / pet / guardian / totem combat log: owner and nearby observer see CLEU packets
 * with the companion GUID (CMaNGOS SendMessageToSet). Client My pet needs SUMMONEDBY/CREATEDBY.
 */
class CombatLogCompanionTest {
    private static final Account ACC =
            new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    private static final Account WATCH =
            new Account(2, "WATCH", new byte[40], 3, 1, "Win", "x86");

    private static final int WEAPON_ABILITY = 3009;

    @Test
    void companionMeleeWhenOwnerAndNearbyShouldSeeAttackerStateFromPetGuid() {
        World world = World.inMemory();
        WowClientDouble ownerClient = login(world, ACC, "Owner", 1, 1);
        Player owner = ownerClient.session().player();
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.companions.summon(world, owner, "Alt");
        Creature body = owner.companion.worldBody();
        assertNotNull(body);
        assertEquals(owner.guid, body.getGuid(UpdateFields.UNIT_FIELD_SUMMONEDBY));
        assertEquals(owner.guid, body.getGuid(UpdateFields.UNIT_FIELD_CREATEDBY));
        WowClientDouble watch = nearbyWatcher(world, owner);
        Creature prey = prey(world, owner);
        owner.victim = prey.guid;
        ownerClient.clear();
        watch.clear();

        CompanionBehavior.tick(world, owner, 50);

        assertAttacker(ownerClient, body.guid, "owner");
        assertAttacker(watch, body.guid, "nearby");
    }

    @Test
    void petMeleeWhenCommandAttackShouldBroadcastAttackerStateToOwnerAndNearby() {
        World world = World.inMemory();
        WowClientDouble hunterClient = login(world, ACC, "HuntAtk", 1, Player.CLASS_HUNTER);
        Player hunter = hunterClient.session().player();
        summonDummyPet(hunterClient, world);
        long petGuid = hunter.pet.guid;
        WowClientDouble watch = nearbyWatcher(world, hunter);
        Creature prey = prey(world, hunter);
        hunterClient.clear();
        watch.clear();
        petAction(hunterClient, world, petGuid, PetHandler.COMMAND_ATTACK, prey.guid);
        live(world, 500);

        assertAttacker(hunterClient, petGuid, "owner");
        assertAttacker(watch, petGuid, "nearby");
    }

    @Test
    void petSpellWhenFireballShouldBroadcastDamageLogFromPetGuid() {
        World world = World.inMemory();
        WowClientDouble hunterClient = login(world, ACC, "PetCast", 1, Player.CLASS_HUNTER);
        Player hunter = hunterClient.session().player();
        summonDummyPet(hunterClient, world);
        hunter.pet.learnSpell(SpellEngine.FIREBALL);
        long petGuid = hunter.pet.guid;
        WowClientDouble watch = nearbyWatcher(world, hunter);
        Creature prey = prey(world, hunter);
        hunterClient.clear();
        watch.clear();
        hunterClient.handle(world, Opcodes.CMSG_PET_CAST_SPELL,
                petCastPayload(petGuid, SpellEngine.FIREBALL, prey.guid));
        live(world, 4_000);

        assertDamageLog(hunterClient, petGuid, prey.guid, SpellEngine.FIREBALL, "owner");
        assertDamageLog(watch, petGuid, prey.guid, SpellEngine.FIREBALL, "nearby");
    }

    /** TP-SL34-035: a pet's weapon ability is one hit: weapon damage plus bonus, less the prey's armor. */
    @Test
    void petWeaponAbilityWhenItLandsShouldAddWeaponDamageLoseArmorAndTakeThreat() {
        World world = World.inMemory();
        WowClientDouble hunterClient = login(world, ACC, "PetClaw", 1, Player.CLASS_HUNTER);
        Player hunter = hunterClient.session().player();
        summonDummyPet(hunterClient, world);
        weaponAbility(world);
        hunter.pet.learnSpell(WEAPON_ABILITY);
        Creature body = world.map(hunter.mapId, hunter.instanceId).creatures.get(hunter.pet.guid);
        body.level = 10;
        body.setFloat(UpdateFields.UNIT_FIELD_MINDAMAGE, 100f);
        body.setFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE, 100f);
        Creature prey = prey(world, hunter);
        prey.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 1_000);
        prey.setHealth(1_000);
        prey.setInt(UpdateFields.UNIT_FIELD_RESISTANCES, 663);
        hunterClient.clear();
        hunterClient.handle(world, Opcodes.CMSG_PET_CAST_SPELL,
                petCastPayload(body.guid, WEAPON_ABILITY, prey.guid));

        assertDamageLog(hunterClient, body.guid, prey.guid, WEAPON_ABILITY, "owner");
        // 100 + 50, less 34.66% for 663 armor at level 10.
        assertEquals(1_000 - 98, prey.health());
        assertEquals(98f, prey.threatManager.threatOf(body), 0.5f);
        assertEquals(body.guid, prey.victim);

        prey.setHealth(1);
        hunterClient.clear();
        hunterClient.handle(world, Opcodes.CMSG_PET_CAST_SPELL,
                petCastPayload(body.guid, WEAPON_ABILITY, prey.guid));
        assertTrue(hunterClient.saw(Opcodes.SMSG_PARTYKILLLOG), "the owner gets the kill");
    }

    @Test
    void companionWeaponAbilityWhenItLandsShouldAddWeaponDamageAndLoseArmor() {
        World world = World.inMemory();
        WowClientDouble ownerClient = login(world, ACC, "Owner", 1, 1);
        Player owner = ownerClient.session().player();
        weaponAbility(world);
        Player alt = world.characters.create(ACC.id(), "Fighter", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        alt.spells.add(WEAPON_ABILITY);
        alt.actionButtons[0] = WEAPON_ABILITY;
        world.characters.save(alt);
        world.companions.summon(world, owner, "Fighter");
        Creature body = owner.companion.worldBody();
        Creature prey = prey(world, owner);
        prey.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 1_000);
        prey.setHealth(1_000);
        owner.victim = prey.guid;
        ownerClient.clear();
        CompanionBehavior.tick(world, owner, 50);
        CompanionBehavior.tick(world, owner, 1_500);

        assertDamageLog(ownerClient, body.guid, prey.guid, WEAPON_ABILITY, "owner");
        assertTrue(prey.health() < 1_000 - 50, "bonus and weapon damage");
        assertTrue(prey.threatManager.threatOf(body) > 50f);
    }

    /** Free, instant, weapon damage + 50. */
    private static void weaponAbility(World world) {
        world.spells.catalog.putTemplate(WEAPON_ABILITY, SpellEngine.EFFECT_WEAPON_DAMAGE, 0, 1, 0, 50, 50, 5f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.rules.putAbility(WEAPON_ABILITY, SpellRules.Ability.plain());
    }

    @Test
    void companionHealAndBuffWhenHealerShouldLogCasterPetGuidForOwnerAndNearby() {
        World world = World.inMemory();
        WowClientDouble ownerClient = login(world, ACC, "Owner", 1, 1);
        Player owner = ownerClient.session().player();
        Player alt = world.characters.create(ACC.id(), "Healer", 1, Player.CLASS_PALADIN, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        alt.spells.add(SpellEngine.HOLY_LIGHT);
        alt.spells.add(SpellEngine.POWER_WORD_FORTITUDE);
        alt.actionButtons[0] = SpellEngine.HOLY_LIGHT;
        alt.actionButtons[1] = SpellEngine.POWER_WORD_FORTITUDE;
        alt.setInt(UpdateFields.UNIT_FIELD_POWER1, 2000);
        alt.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 2000);
        world.characters.save(alt);
        world.companions.summon(world, owner, "Healer");
        world.companions.setRole(owner, 0, CompanionRole.HEALER);
        Creature body = owner.companion.worldBody();
        body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        body.setHealth(200);
        body.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 2000);
        body.setInt(UpdateFields.UNIT_FIELD_POWER1, 2000);
        owner.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        owner.setHealth(40);
        WowClientDouble watch = nearbyWatcher(world, owner);
        ownerClient.clear();
        watch.clear();

        CompanionBehavior.tick(world, owner, 50);
        if (owner.companion.isCasting()) {
            CompanionBehavior.tick(world, owner, world.spells.catalog.info(SpellEngine.HOLY_LIGHT).castTimeMs());
        }

        assertHealLog(ownerClient, body.guid, "owner");
        assertHealLog(watch, body.guid, "nearby");

        owner.setHealth(200);
        body.setInt(UpdateFields.UNIT_FIELD_POWER1, 2000);
        owner.companion.snapshot().setInt(UpdateFields.UNIT_FIELD_POWER1, 2000);
        ownerClient.clear();
        watch.clear();
        CompanionBehavior.tick(world, owner, 1500);
        if (owner.companion.isCasting()) {
            CompanionBehavior.tick(world, owner, 50);
        }
        assertTrue(ownerClient.saw(Opcodes.SMSG_SPELL_GO), "owner sees companion buff SPELL_GO");
        assertEquals(body.guid, packedGuid(ownerClient.payload(Opcodes.SMSG_SPELL_GO), 0),
                "buff SPELL_GO caster is companion");
        assertTrue(watch.saw(Opcodes.SMSG_SPELL_GO), "nearby sees companion buff SPELL_GO");
        assertEquals(body.guid, packedGuid(watch.payload(Opcodes.SMSG_SPELL_GO), 0));
    }

    @Test
    void warlockVoidwalkerWhenSummonedShouldMeleeAndLogForOwnerAndNearby() {
        World world = World.inMemory();
        WowClientDouble lockClient = login(world, ACC, "Lock", 1, Player.CLASS_WARLOCK);
        Player lock = lockClient.session().player();
        SpellInfo voidwalker = new SpellInfo(
                697, SpellEngine.EFFECT_SUMMON_PET, 0, 0, 0, 0, 0, 0f, 1860);
        world.spells.bindEffectMap(world.map(lock.mapId, lock.instanceId));
        world.spells.apply(lock, lock, voidwalker);
        assertNotNull(lock.pet);
        assertTrue(lock.pet.guid != 0, "warlock pet needs a GUID");
        Creature body = world.map(lock.mapId, lock.instanceId).creatures.get(lock.pet.guid);
        assertNotNull(body, "warlock pet body in world");
        assertEquals(lock.guid, body.getGuid(UpdateFields.UNIT_FIELD_SUMMONEDBY));
        assertEquals(lock.guid, body.getGuid(UpdateFields.UNIT_FIELD_CREATEDBY));
        WowClientDouble watch = nearbyWatcher(world, lock);
        Creature prey = prey(world, lock);
        lockClient.clear();
        watch.clear();
        petAction(lockClient, world, lock.pet.guid, PetHandler.COMMAND_ATTACK, prey.guid);
        live(world, 500);

        assertAttacker(lockClient, lock.pet.guid, "owner");
        assertAttacker(watch, lock.pet.guid, "nearby");
    }

    @Test
    void guardianWhenSummonedShouldMeleeAndLogForOwnerAndNearby() {
        World world = World.inMemory();
        WowClientDouble mageClient = login(world, ACC, "Mage", 1, Player.CLASS_MAGE);
        Player mage = mageClient.session().player();
        world.spells.bindEffectMap(world.map(mage.mapId, mage.instanceId));
        SummonEffects.summon(world.spells, mage, 4277);
        Creature guardian = mage.lastSummon();
        assertNotNull(guardian);
        assertTrue(world.map(mage.mapId, mage.instanceId).creatures.containsKey(guardian.guid),
                "guardian body on map");
        assertEquals(mage.guid, guardian.getGuid(UpdateFields.UNIT_FIELD_CREATEDBY));
        WowClientDouble watch = nearbyWatcher(world, mage);
        Creature prey = prey(world, mage);
        world.engage(guardian, prey);
        mageClient.clear();
        watch.clear();
        world.tick(2500);

        assertAttacker(mageClient, guardian.guid, "owner");
        assertAttacker(watch, guardian.guid, "nearby");
    }

    @Test
    void totemWhenPulsingShouldLogSpellDamageFromTotemGuidForOwnerAndNearby() {
        World world = World.inMemory();
        WowClientDouble shamanClient = login(world, ACC, "Shaman", 2, Player.CLASS_SHAMAN);
        Player shaman = shamanClient.session().player();
        Creature totem = world.objectMgr.spawnCreature(6, shaman.mapId, shaman.x, shaman.y, shaman.z, shaman.o,
                world.scripts);
        totem.totem = true;
        totem.setGuid(UpdateFields.UNIT_FIELD_CREATEDBY, shaman.guid);
        totem.setGuid(UpdateFields.UNIT_FIELD_SUMMONEDBY, shaman.guid);
        world.map(shaman.mapId, shaman.instanceId).add(totem);
        shaman.totems[0] = totem.guid;
        totem.totemSpell = SpellEngine.FIREBALL;
        totem.setFaction(shaman.faction);
        totem.setInt(UpdateFields.UNIT_FIELD_FLAGS, Unit.UNIT_FLAG_PLAYER_CONTROLLED);
        assertEquals(shaman.guid, totem.getGuid(UpdateFields.UNIT_FIELD_CREATEDBY));
        WowClientDouble watch = nearbyWatcher(world, shaman);
        prey(world, shaman);
        shamanClient.clear();
        watch.clear();
        world.tick(50);
        world.advanceMs(4_000);
        world.tick(50);

        assertDamageLog(shamanClient, totem.guid, SpellEngine.FIREBALL, "owner");
        assertDamageLog(watch, totem.guid, SpellEngine.FIREBALL, "nearby");
    }

    private static void assertAttacker(WowClientDouble client, long attacker, String who) {
        assertTrue(client.saw(Opcodes.SMSG_ATTACKERSTATEUPDATE), who + " must see SMSG_ATTACKERSTATEUPDATE");
        boolean found = false;
        for (int i = 0; i < client.opcodes.size(); i++) {
            if (client.opcodes.get(i) != Opcodes.SMSG_ATTACKERSTATEUPDATE) {
                continue;
            }
            if (packedGuid(client.payloads.get(i), 4) == attacker) {
                found = true;
                break;
            }
        }
        assertTrue(found, who + " attacker GUID is the companion");
    }

    private static void assertDamageLog(WowClientDouble client, long attacker, long target, int spellId, String who) {
        assertTrue(client.saw(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG),
                who + " must see SMSG_SPELLNONMELEEDAMAGELOG");
        byte[] pkt = client.payload(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG);
        assertEquals(target, packedGuid(pkt, 0), who + " damage target");
        int off = WowClientDouble.skipPackedGuid(pkt, 0);
        assertEquals(attacker, packedGuid(pkt, off), who + " damage attacker is the companion");
        off = WowClientDouble.skipPackedGuid(pkt, off);
        assertEquals(spellId, WowClientDouble.u32le(pkt, off));
    }

    private static void assertDamageLog(WowClientDouble client, long attacker, int spellId, String who) {
        assertTrue(client.saw(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG),
                who + " must see SMSG_SPELLNONMELEEDAMAGELOG");
        byte[] pkt = client.payload(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG);
        int off = WowClientDouble.skipPackedGuid(pkt, 0);
        assertEquals(attacker, packedGuid(pkt, off), who + " damage attacker is the totem");
        off = WowClientDouble.skipPackedGuid(pkt, off);
        assertEquals(spellId, WowClientDouble.u32le(pkt, off));
    }

    private static void assertHealLog(WowClientDouble client, long caster, String who) {
        assertTrue(client.saw(Opcodes.SMSG_SPELLHEALLOG), who + " must see SMSG_SPELLHEALLOG");
        byte[] pkt = client.payload(Opcodes.SMSG_SPELLHEALLOG);
        int off = WowClientDouble.skipPackedGuid(pkt, 0);
        assertEquals(caster, packedGuid(pkt, off), who + " heal caster is the companion");
    }

    private static WowClientDouble login(World world, Account acc, String name, int race, int clazz) {
        WowClientDouble client = new WowClientDouble();
        client.connect(acc);
        Player created = world.characters.create(acc.id(), name, race, clazz, 0, 1, 1, 1, 1, 0, world.objectMgr);
        client.login(world, created.guid);
        return client;
    }

    private static WowClientDouble nearbyWatcher(World world, Player near) {
        WowClientDouble watch = login(world, WATCH, "Watch", 1, 1);
        Player pl = watch.session().player();
        float ox = pl.x;
        float oy = pl.y;
        pl.relocate(near.x + 2f, near.y, near.z, near.o);
        world.map(near.mapId, near.instanceId).reindex(pl, ox, oy);
        return watch;
    }

    private static Creature prey(World world, Player p) {
        Creature prey = world.objectMgr.spawnCreature(6, p.mapId, p.x, p.y, p.z, p.o, world.scripts);
        world.map(p.mapId, p.instanceId).add(prey);
        prey.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 500);
        prey.setHealth(500);
        return prey;
    }

    private static void summonDummyPet(WowClientDouble client, World world) {
        WowBuffer summon = new WowBuffer(20);
        summon.putU64(0);
        summon.putU32(PetHandler.COMMAND_ATTACK | (PetHandler.ACT_COMMAND << 24));
        summon.putU64(0);
        client.handle(world, Opcodes.CMSG_PET_ACTION, summon.array());
    }

    /** The pet acts in its own update, not on the click. */
    private static void live(World world, int ms) {
        for (int t = 0; t < ms; t += 100) {
            world.advanceMs(100);
            world.tick(100);
        }
    }

    private static void petAction(WowClientDouble client, World world, long petGuid, int cmd, long target) {
        WowBuffer act = new WowBuffer(20);
        act.putU64(petGuid);
        act.putU32(cmd | (PetHandler.ACT_COMMAND << 24));
        act.putU64(target);
        client.handle(world, Opcodes.CMSG_PET_ACTION, act.array());
    }

    private static byte[] petCastPayload(long petGuid, int spellId, long target) {
        WowBuffer b = new WowBuffer(32);
        b.putU64(petGuid);
        b.putU32(spellId);
        b.putU32(SpellCastTargets.UNIT);
        b.putPackedGuid(target);
        return b.array();
    }

    private static long packedGuid(byte[] p, int off) {
        int mask = p[off] & 0xFF;
        long guid = 0;
        int i = off + 1;
        for (int bit = 0; bit < 8; bit++) {
            if ((mask & (1 << bit)) != 0) {
                guid |= ((long) (p[i++] & 0xFF)) << (8 * bit);
            }
        }
        return guid;
    }
}
