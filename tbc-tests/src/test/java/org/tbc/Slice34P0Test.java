package org.tbc;

import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellRules;
import org.tbc.world.spell.WeaponEnchants;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL34-002..018 — player spells whose visible effect is SPELL_EFFECT_DUMMY (3) or SCRIPT_EFFECT (77).
 * Template values are the spell_template rows; every assertion reads what the 8606 client is sent.
 */
class Slice34P0Test {
    private static final Account ACC =
            new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    private static final int DUMMY = SpellEngine.EFFECT_DUMMY;
    private static final int SCRIPT = SpellEngine.EFFECT_SCRIPT;
    private static final int EXECUTE = 5308;
    private static final int EXECUTE_DAMAGE = 20647;
    private static final int RAGE = 1;
    /** AURA_STATE_HEALTHLESS_20_PERCENT is state 2: bit 1 of UNIT_FIELD_AURASTATE. */
    private static final int BELOW_20_PCT = 0x2;

    private World world;
    private WowClientDouble client;
    private Player p;

    @BeforeEach
    void login() {
        world = World.inMemory();
        client = new WowClientDouble();
        client.connect(ACC);
        Player created = world.characters.create(ACC.id(), "Dummy", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        client.login(world, created.guid);
        p = client.session().player();
        p.level = 70;
    }

    /** TP-SL34-002: 125 + 0.3 per tenth of rage left after the 15 rage cost; the hit empties the bar. */
    @Test
    void tpSl34ExecuteDealsRageScaledDamageAndEmptiesRage() {
        Creature c = target(10_000, 1_900);
        learn(EXECUTE);
        p.rageGains.setRage(500);
        client.clear();
        client.castSpell(world, EXECUTE, 1, c.guid);
        assertEquals(125 + 105, damageLogged(EXECUTE_DAMAGE));
        assertEquals(1_900 - 230, client.valuesField(c.guid, UpdateFields.UNIT_FIELD_HEALTH));
        assertEquals(0, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_POWER2));
        assertTrue(client.opcodes.indexOf(Opcodes.SMSG_SPELL_GO)
                < client.opcodes.indexOf(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG));
    }

    /** TP-SL34-003: higher ranks run the same script with their own base and DmgMultiplier. */
    @Test
    void tpSl34ExecuteHighestRankUsesItsOwnMultiplier() {
        Creature c = target(100_000, 10_000);
        world.spells.catalog.putTemplate(25236, DUMMY, 0, 1, 150, 925, 925, 5f, 0, 1500, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, RAGE);
        world.spells.rules.put(25236, new SpellRules.Row(4, 0x20000000L, 2, 2.1f, 0f, 70, 0));
        learn(25236);
        p.rageGains.setRage(1000);
        client.clear();
        client.castSpell(world, 25236, 1, c.guid);
        assertEquals(925 + 1784, damageLogged(EXECUTE_DAMAGE));
    }

    /** TP-SL34-004: the server refuses Execute above 20% health and takes no rage. */
    @Test
    void tpSl34ExecuteAboveTwentyPercentShouldFailWithTargetAuraState() {
        Creature c = target(10_000, 2_000);
        learn(EXECUTE);
        p.rageGains.setRage(500);
        client.clear();
        client.castSpell(world, EXECUTE, 1, c.guid);
        assertEquals(0x6A, client.payload(Opcodes.SMSG_CAST_RESULT)[4] & 0xFF);
        assertFalse(client.saw(Opcodes.SMSG_SPELL_GO));
        assertEquals(500, p.rageGains.rage());
        assertEquals(2_000, c.health());
    }

    /** TP-SL34-005: the client lights Execute from UNIT_FIELD_AURASTATE, so it must travel with health. */
    @Test
    void tpSl34TargetDroppingBelowTwentyPercentShouldSendAuraState() {
        Creature c = target(1_000, 1_000);
        world.spells.catalog.putTemplate(99_001, SpellEngine.EFFECT_WEAPON_DAMAGE, 0, 1, 0, 700, 700, 100f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        learn(99_001);
        client.clear();
        client.castSpell(world, 99_001, 1, c.guid);
        assertEquals(0, client.valuesField(c.guid, UpdateFields.UNIT_FIELD_AURASTATE) & BELOW_20_PCT);
        c.setHealth(850);
        client.castSpell(world, 99_001, 2, c.guid);
        assertEquals(BELOW_20_PCT,
                client.valuesField(c.guid, UpdateFields.UNIT_FIELD_AURASTATE) & BELOW_20_PCT);
    }

    /** TP-SL34-006: Execute that kills runs the normal kill path. */
    @Test
    void tpSl34ExecuteKillShouldGiveKillCredit() {
        p.level = 1;
        Creature c = target(1_000, 100);
        learn(EXECUTE);
        p.rageGains.setRage(200);
        client.clear();
        client.castSpell(world, EXECUTE, 1, c.guid);
        assertFalse(c.alive());
        assertEquals(0, client.valuesField(c.guid, UpdateFields.UNIT_FIELD_HEALTH));
        assertTrue(client.saw(Opcodes.SMSG_LOG_XPGAIN));
    }

    /** TP-SL34-007: Life Tap trades health for the same amount of mana. */
    @Test
    void tpSl34LifeTapTradesHealthForMana() {
        script(1455, DUMMY, 32, 65, 0);
        world.spells.rules.put(1455, new SpellRules.Row(5, 0x40000L, 0, 1f, 1f, 16, 26));
        learn(1455);
        pools(2_000, 1_000, 1_000, 100);
        client.clear();
        client.castSpell(world, 1455, 1, p.guid);
        assertEquals(1_000 - 75, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_HEALTH));
        assertEquals(100 + 75, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_POWER1));
        assertTrue(client.saw(Opcodes.SMSG_SPELLENERGIZELOG));
    }

    /** TP-SL34-007: at too little health the cast fizzles instead of killing the caster. */
    @Test
    void tpSl34LifeTapWithoutHealthShouldFizzle() {
        script(1455, DUMMY, 32, 65, 0);
        learn(1455);
        pools(2_000, 60, 1_000, 100);
        client.clear();
        client.castSpell(world, 1455, 1, p.guid);
        assertEquals(0x1F, client.payload(Opcodes.SMSG_CAST_RESULT)[4] & 0xFF);
        assertEquals(60, p.health());
        assertEquals(100, p.power());
    }

    /** TP-SL34-008: Holy Shock hurts an enemy and heals a friend. */
    @Test
    void tpSl34HolyShockHurtsEnemyAndHealsFriend() {
        script(20473, DUMMY, 2, 1, 0);
        script(25912, SpellEngine.EFFECT_SCHOOL_DAMAGE, 2, 288, 0);
        script(25914, SpellEngine.EFFECT_HEAL, 2, 365, 0);
        learn(20473);
        Creature c = target(5_000, 5_000);
        client.clear();
        client.castSpell(world, 20473, 1, c.guid);
        assertEquals(288, damageLogged(25912));
        assertEquals(5_000 - 288, client.valuesField(c.guid, UpdateFields.UNIT_FIELD_HEALTH));
        pools(2_000, 500, 1_000, 1_000);
        p.cooldowns.resetGcd(133);
        client.clear();
        client.castSpell(world, 20473, 2, p.guid);
        assertTrue(client.saw(Opcodes.SMSG_SPELLHEALLOG));
        assertEquals(500 + 365, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_HEALTH));
    }

    /** TP-SL34-009: Charge rank 1 generates 9 rage. */
    @Test
    void tpSl34ChargeGeneratesRage() {
        world.spells.catalog.putTemplate(100, SpellEngine.EFFECT_CHARGE, 0, 1, 0, 1, 1, 25f, 0, 0, 15_000, 0,
                DUMMY, 0, 90, 90, 0, 0, 0, 0, 0, 0);
        learn(100);
        p.rageGains.setRage(0);
        Creature c = target(5_000, 5_000);
        client.clear();
        client.castSpell(world, 100, 1, c.guid);
        assertEquals(90, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_POWER2));
    }

    /** TP-SL34-010: Last Stand adds 30% health and takes it back when the aura ends. */
    @Test
    void tpSl34LastStandAddsThirtyPercentUntilItExpires() {
        script(12975, DUMMY, 1, 1, 0);
        world.spells.catalog.putTemplate(12976, SpellEngine.EFFECT_APPLY_AURA, 34, 1, 0, 1, 1, 0f, 0, 0, 0, 20_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        learn(12975);
        pools(1_000, 400, 0, 0);
        client.clear();
        client.castSpell(world, 12975, 1, p.guid);
        assertEquals(1_300, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_MAXHEALTH));
        assertEquals(700, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_HEALTH));
        client.clear();
        world.advanceMs(20_500);
        world.tick(100);
        assertEquals(1_000, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_MAXHEALTH));
        assertTrue(p.health() <= 1_000);
    }

    /** TP-SL34-011: Create Healthstone puts the stone in the bag; a second cast is refused. */
    @Test
    void tpSl34CreateHealthstoneGivesOneStone() {
        script(6201, SCRIPT, 32, 1, 0);
        learn(6201);
        client.clear();
        client.castSpell(world, 6201, 1, p.guid);
        assertTrue(client.saw(Opcodes.SMSG_ITEM_PUSH_RESULT));
        assertEquals(1, p.items.values().stream().filter(i -> i.entry == 5512).count());
        p.cooldowns.resetGcd(133);
        client.clear();
        client.castSpell(world, 6201, 2, p.guid);
        assertEquals(0x7B, client.payload(Opcodes.SMSG_CAST_RESULT)[4] & 0xFF);
    }

    /** TP-SL34-012: Cold Snap clears frost cooldowns only, and tells the client per spell. */
    @Test
    void tpSl34ColdSnapClearsFrostCooldowns() {
        script(11958, DUMMY, 16, 1, 480_000);
        script(120, SpellEngine.EFFECT_SCHOOL_DAMAGE, 16, 100, 10_000);
        script(2136, SpellEngine.EFFECT_SCHOOL_DAMAGE, 4, 100, 8_000);
        for (int id : new int[] {11958, 120, 2136}) {
            world.spells.rules.put(id, new SpellRules.Row(3, 0L, 0, 1f, 0f, 0, 0));
        }
        learn(11958);
        long now = world.nowMs();
        p.cooldowns.addSpell(120, 10_000, now);
        p.cooldowns.addSpell(2136, 8_000, now);
        client.clear();
        client.castSpell(world, 11958, 1, p.guid);
        assertTrue(p.cooldowns.isSpellReady(120, now));
        assertFalse(p.cooldowns.isSpellReady(2136, now));
        assertFalse(p.cooldowns.isSpellReady(11958, now));
        byte[] clear = client.payload(Opcodes.SMSG_CLEAR_COOLDOWN);
        assertEquals(12, clear.length);
        assertEquals(120, WowClientDouble.u32le(clear, 0));
        assertEquals(p.guid, WowClientDouble.u64le(clear, 4));
    }

    /** TP-SL34-013: Righteous Defense pulls the friend's attacker onto the paladin. */
    @Test
    void tpSl34RighteousDefenseTauntsAttackersOfTheFriend() {
        script(31789, DUMMY, 2, 1, 0);
        script(31790, SpellEngine.EFFECT_ATTACK_ME, 1, 1, 0);
        learn(31789);
        WowClientDouble friendClient = new WowClientDouble();
        Account other = new Account(2, "FRIEND", new byte[40], 3, 1, "Win", "x86");
        friendClient.connect(other);
        Player made = world.characters.create(other.id(), "Friend", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        friendClient.login(world, made.guid);
        Player friend = friendClient.session().player();
        Creature c = target(5_000, 5_000);
        client.clear();
        client.castSpell(world, 31789, 1, friend.guid);
        assertEquals(0x69, client.payload(Opcodes.SMSG_CAST_RESULT)[4] & 0xFF);
        c.threatManager.add(friend, 500);
        c.victim = friend.guid;
        client.castSpell(world, 31789, 2, friend.guid);
        assertEquals(p.guid, c.victim);
        assertTrue(c.threatManager.threatOf(p) >= 500f);
    }

    /** TP-SL34-014: Shiv strikes with the offhand weapon and gives a combo point. */
    @Test
    void tpSl34ShivHitsWithTheOffhandAndAddsAComboPoint() {
        Creature c = target(5_000, 5_000);
        script(5938, DUMMY, 1, 1, 0);
        world.spells.catalog.putTemplate(5940, SpellEngine.EFFECT_ADD_COMBO_POINTS, 0, 1, 0, 1, 1, 5f, 0, 0, 0, 0,
                SpellEngine.EFFECT_NORMALIZED_WEAPON_DMG, 0, 1, 1, 0, 0, 0, 0, 0, 0);
        world.spells.rules.putAbility(5940, new SpellRules.Ability(true, 0x240010, 0, 0, 0x1000200, 6, 0, false));
        learn(5938);
        client.castSpell(world, 5938, 1, c.guid);
        assertEquals(5_000, c.health());
        p.setFloat(UpdateFields.UNIT_FIELD_MINOFFHANDDAMAGE, 50f);
        p.setFloat(UpdateFields.UNIT_FIELD_MAXOFFHANDDAMAGE, 50f);
        client.clear();
        client.castSpell(world, 5938, 2, c.guid);
        assertEquals(50, damageLogged(5940));
        assertEquals(4_950, client.valuesField(c.guid, UpdateFields.UNIT_FIELD_HEALTH));
        assertEquals(1, p.combo.comboPoints);
    }

    /** TP-SL34-036: a white hit sets off the poison on that weapon, and a poison that kills pays out. */
    @Test
    void tpSl34PoisonGoesOffOnWhiteHitsAndCanKill() {
        script(8680, SpellEngine.EFFECT_SCHOOL_DAMAGE, 8, 20, 0);
        world.spells.rules.enchants.put(323, new WeaponEnchants.Proc(8680, 101));
        Item sword = new Item(world.nextItemGuid(), 25);
        sword.slot = Player.EQUIPMENT_SLOT_MAINHAND;
        sword.tempEnchant = 323;
        p.items.put((int) sword.guid, sword);
        Creature c = target(5_000, 5_000);
        swingAt(c);
        assertEquals(20, damageLogged(8680));
        assertTrue(c.health() < 4_980);
        assertTrue(client.opcodes.indexOf(Opcodes.SMSG_ATTACKERSTATEUPDATE)
                < client.opcodes.indexOf(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG));
        int white = 4_980 - c.health();
        c.setHealth(white + 10);
        swingAt(c);
        assertFalse(c.alive());
        assertTrue(client.saw(Opcodes.SMSG_PARTYKILLLOG));
        assertTrue(client.saw(Opcodes.SMSG_ATTACKSTOP));
    }

    private void swingAt(Creature c) {
        client.clear();
        p.setFloat(UpdateFields.UNIT_FIELD_MINDAMAGE, 40f);
        p.setFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE, 40f);
        world.meleeHit(p, c);
    }

    /** TP-SL34-015: Soulshatter halves the threat of creatures within 50 yards that fight the warlock. */
    @Test
    void tpSl34SoulshatterHalvesThreat() {
        Creature near = target(5_000, 5_000);
        Creature far = target(5_000, 5_000);
        far.relocate(p.x + 60, p.y, p.z, 0);
        near.threatManager.add(p, 800);
        far.threatManager.add(p, 800);
        script(29858, DUMMY, 32, 1, 0);
        learn(29858);
        client.castSpell(world, 29858, 1, p.guid);
        assertEquals(400f, near.threatManager.threatOf(p), 0.01);
        assertEquals(800f, far.threatManager.threatOf(p), 0.01);
    }

    /** TP-SL34-016: Cannibalize needs a humanoid or undead corpse, then puts its healing aura on the caster. */
    @Test
    void tpSl34CannibalizeNeedsACorpse() {
        script(20577, DUMMY, 1, 1, 0);
        world.spells.catalog.putTemplate(20578, SpellEngine.EFFECT_APPLY_AURA, 20, 1, 0, 7, 7, 0f, 0, 0, 0, 10_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        learn(20577);
        world.objectMgr.creatures.put(6, new CreatureTemplate(6, "Kobold Vermin", 1, 7, 42, 1, 0, "", "", 0,
                "", "", 0, 0, 0, 0, 7, 0, 0, 0, 1f, 1f, 0));
        Creature c = target(100, 100);
        client.clear();
        client.castSpell(world, 20577, 1, p.guid);
        assertTrue(client.saw(Opcodes.SMSG_CAST_RESULT));
        assertFalse(client.saw(Opcodes.SMSG_SPELL_GO));
        c.setHealth(0);
        client.castSpell(world, 20577, 2, p.guid);
        assertTrue(client.saw(Opcodes.SMSG_SPELL_GO));
        byte[] duration = client.payload(Opcodes.SMSG_UPDATE_AURA_DURATION);
        assertEquals(20578, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_AURA + duration[0]));
        assertEquals(10_000, WowClientDouble.u32le(duration, 1));
    }

    /** TP-SL34-1013: Cannibalize is a channel of ten seconds with a bar, and it heals until a step or a blow. */
    @Test
    void tpSl34CannibalizeIsAChannel() {
        world.addSession(client.session());
        Creature c = cannibalize();
        assertTrue(client.saw(Opcodes.MSG_CHANNEL_START));
        assertEquals(List.of(20578, 10_000), bar(Opcodes.MSG_CHANNEL_START, 2));
        assertEquals(20578, client.valuesField(p.guid, UpdateFields.UNIT_CHANNEL_SPELL));
        assertTrue(client.opcodes.indexOf(Opcodes.SMSG_SPELL_GO) < client.opcodes.indexOf(Opcodes.MSG_CHANNEL_START));
        ticks(10_500);
        assertEquals(5, meals());
        assertCannibalizeOver();

        cannibalize();
        ticks(2_500);
        client.heartbeat(world, p.x + 1, p.y, p.z, p.o);
        ticks(4_000);
        assertEquals(1, meals(), "a step ends it");
        assertCannibalizeOver();

        cannibalize();
        world.spells.catalog.putTemplate(99_900, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 1, 0, 1, 1, 30f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        c.setHealth(10);
        world.spells.apply(c, p, world.spells.catalog.info(99_900), world.nowMs());
        assertCannibalizeOver();
    }

    private long meals() {
        return client.opcodes.stream().filter(op -> op == Opcodes.SMSG_PERIODICAURALOG).count();
    }

    private Creature cannibalize() {
        script(20577, DUMMY, 1, 1, 0);
        world.spells.catalog.putTemplate(20578, SpellEngine.EFFECT_APPLY_AURA, 20, 1, 0, 7, 7, 0f, 0, 0, 0, 10_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 2_000, 0, 0);
        world.spells.rules.noteChannel(20578, 0x40);
        world.spells.rules.channels.put(20578, 0x3C0E, 1);
        learn(20577);
        world.objectMgr.creatures.put(6, new CreatureTemplate(6, "Kobold Vermin", 1, 7, 42, 1, 0, "", "", 0,
                "", "", 0, 0, 0, 0, 7, 0, 0, 0, 1f, 1f, 0));
        Creature c = target(100, 100);
        c.setHealth(0);
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 1_000);
        p.setHealth(100);
        world.advanceMs(2_000);
        client.clear();
        client.castSpell(world, 20577, 1, p.guid);
        return c;
    }

    private void ticks(int ms) {
        for (int t = 0; t < ms; t += 100) {
            world.advanceMs(100);
            world.tick(100);
        }
    }

    private void assertCannibalizeOver() {
        assertEquals(List.of(0), bar(Opcodes.MSG_CHANNEL_UPDATE, 1));
        assertEquals(0, client.valuesField(p.guid, UpdateFields.UNIT_CHANNEL_SPELL));
        assertFalse(p.hasAura(20578));
    }

    private List<Integer> bar(int opcode, int numbers) {
        WowBuffer b = new WowBuffer(client.payload(opcode));
        assertEquals(p.guid, b.getPackedGuid());
        return IntStream.range(0, numbers).mapToObj(i -> b.getU32()).toList();
    }

    /** TP-SL34-017: Readiness clears every other hunter cooldown. */
    @Test
    void tpSl34ReadinessClearsHunterCooldowns() {
        assertCleared(23989, 9, 0L, 0L, 19503, 9, 0L);
        assertFalse(p.cooldowns.isSpellReady(23989, world.nowMs()));
    }

    /** TP-SL34-018: Preparation clears Evasion, Sprint, Vanish and the like by family flags, not Kidney Shot. */
    @Test
    void tpSl34PreparationClearsOnlyItsOwnList() {
        assertCleared(14185, 8, 0L, 0x20L, 408, 8, 0x200000L);
    }

    /** Casting {@code spell} clears {@code 5277}; {@code other} is cleared only when it matches the script. */
    private void assertCleared(int spell, int family, long flags, long clearedFlags, int other, int otherFamily,
                               long otherFlags) {
        script(spell, DUMMY, 1, 1, 600_000);
        world.spells.rules.put(spell, new SpellRules.Row(family, flags, 0, 1f, 0f, 0, 0));
        world.spells.rules.put(5277, new SpellRules.Row(family, clearedFlags, 0, 1f, 0f, 0, 0));
        world.spells.rules.put(other, new SpellRules.Row(otherFamily, otherFlags, 0, 1f, 0f, 0, 0));
        world.spells.rules.put(100, new SpellRules.Row(4, 0x20L, 0, 1f, 0f, 0, 0));
        learn(spell);
        long now = world.nowMs();
        for (int id : new int[] {5277, other, 100}) {
            p.cooldowns.addSpell(id, 60_000, now);
        }
        client.clear();
        client.castSpell(world, spell, 1, p.guid);
        assertTrue(p.cooldowns.isSpellReady(5277, now));
        assertFalse(p.cooldowns.isSpellReady(100, now));
        assertEquals(family == 9, p.cooldowns.isSpellReady(other, now));
        assertEquals(family == 9 ? 2 : 1,
                client.opcodes.stream().filter(o -> o == Opcodes.SMSG_CLEAR_COOLDOWN).count());
    }

    private void learn(int spellId) {
        p.spells.add(spellId);
    }

    private void script(int id, int effect, int school, int amount, int recoveryMs) {
        world.spells.catalog.putTemplate(id, effect, 0, school, 0, amount, amount, 0f, 0, 0, recoveryMs, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    private void pools(int maxHealth, int health, int maxMana, int mana) {
        p.powerType = Player.POWER_MANA;
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, maxHealth);
        p.setHealth(health);
        p.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, maxMana);
        p.setPower(mana);
    }

    private Creature target(int maxHealth, int health) {
        Creature c = world.objectMgr.spawnCreature(6, 0, p.x, p.y, p.z, p.o, world.scripts);
        c.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, maxHealth);
        c.setHealth(health);
        world.map(p.mapId, p.instanceId).add(c);
        return c;
    }

    /** Damage in the last SMSG_SPELLNONMELEEDAMAGELOG, which must name {@code spellId}. */
    private int damageLogged(int spellId) {
        byte[] log = client.payload(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG);
        int off = WowClientDouble.skipPackedGuid(log, WowClientDouble.skipPackedGuid(log, 0));
        assertEquals(spellId, WowClientDouble.u32le(log, off));
        return WowClientDouble.u32le(log, off + 4);
    }
}
