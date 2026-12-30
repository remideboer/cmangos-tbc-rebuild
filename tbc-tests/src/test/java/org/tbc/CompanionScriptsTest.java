package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.companion.CompanionBehavior;
import org.tbc.world.companion.role.CompanionRole;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.entity.AuraStates;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PetHandler;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellInterrupts;
import org.tbc.world.spell.SpellRules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-610 to 621, 1014: script spells of a companion, the cast it stops, and the enemy it finishes. */
class CompanionScriptsTest extends NpcScriptFixture {
    private static final int EXECUTE = 25236;
    private static final int EXECUTE_HIT = 20647;
    private static final int HOLY_SHOCK = 33072;
    private static final int SHOCK_HARMS = 33073;
    private static final int SHOCK_HEALS = 33074;
    private static final int LIFE_TAP = 27222;
    private static final int LAST_STAND = 12975;
    private static final int LAST_STAND_AURA = 12976;
    private static final int PREPARATION = 14185;
    private static final int RIGHTEOUS_DEFENSE = 31789;
    private static final int TAUNT = 31790;
    private static final int SHIV = 5938;
    private static final int SHIV_HIT = 5940;
    private static final int SOULSHATTER = 29858;
    private static final int CANNIBALIZE = 20577;
    private static final int FEAST = 20578;
    private static final int KICK = 70_800;
    private static final int STUN = 70_801;
    private static final int SLOW_BOLT = 70_802;
    private static final int EXORCISM = 70_803;
    private static final int ROGUE_TRICK = 70_804;
    private static final int KICK_SHUT = 70_805;
    private static final int DUMMY = SpellEngine.EFFECT_DUMMY;
    private static final int SELF = 1;
    private static final int FOE = 6;
    private static final int FRIEND = 21;
    private static final int ANYBODY = 25;
    private static final int FULL = 1_000;
    private static final int MECHANIC_STUN = 12;
    private static final int UNDEAD_ONLY = 1 << 5;
    private static final int COST = 150;
    /** SPELL_ATTR_EX_DISCOUNT_POWER_ON_MISS. */
    private static final int REFUNDED = 0x08000000;
    private static final int FIZZLE = 0x1F;
    private static final int FAMILY_ROGUE = 8;
    private static final long TRICKS = 0x20L;

    private Creature foe;
    private Creature body;
    private Player snap;

    @BeforeEach
    void spells() {
        world.spells.catalog.putTemplate(EXECUTE, DUMMY, 0, 1, COST, 900, 900, 30f, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, Player.POWER_RAGE);
        world.spells.rules.auraTargets.put(EXECUTE, new AuraTargets.Row(0, 0, 0, new int[] {DUMMY, 0, 0},
                new int[] {FOE, 0, 0}, new int[3]));
        world.spells.rules.put(EXECUTE, new SpellRules.Row(4, 0x20000000L, AuraStates.AURA_STATE_HEALTHLESS_20_PERCENT, 2f, 0f, 0, 0));
        put(EXECUTE_HIT, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 1, FOE, 0);
        put(HOLY_SHOCK, DUMMY, 0, 1, ANYBODY, 15_000);
        put(SHOCK_HARMS, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 120, FOE, 0);
        put(SHOCK_HEALS, SpellEngine.EFFECT_HEAL, 0, 150, FRIEND, 0);
        put(LIFE_TAP, DUMMY, 0, 200, SELF, 0);
        put(LAST_STAND, DUMMY, 0, 1, SELF, 480_000);
        put(LAST_STAND_AURA, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_INCREASE_HEALTH, 1, SELF, 0);
        put(PREPARATION, DUMMY, 0, 1, SELF, 600_000);
        put(RIGHTEOUS_DEFENSE, DUMMY, 0, 1, FRIEND, 15_000);
        put(TAUNT, SpellEngine.EFFECT_ATTACK_ME, 0, 1, FOE, 0);
        put(SHIV, DUMMY, 0, 1, FOE, 0);
        put(SHIV_HIT, SpellEngine.EFFECT_WEAPON_PERCENT_DAMAGE, 0, 100, FOE, 0);
        put(SOULSHATTER, DUMMY, 0, 1, SELF, 300_000);
        put(BOLT, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 20, FOE, 0);
        put(KICK, SpellEngine.EFFECT_INTERRUPT_CAST, 0, 0, FOE, 10_000);
        put(STUN, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_STUN, 0, FOE, 60_000);
        put(EXORCISM, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 70, FOE, 0);
        world.spells.rules.targets.put(EXORCISM, UNDEAD_ONLY, false);
        spell(SLOW_BOLT, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 30, 5_000);
        foe = npc(MONSTER, 3);
        foe.setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME, 600_000);
    }

    /** TP-SL34-610 */
    @Test
    void executeWaitsForAWeakEnemyAndThenGoesFirst() {
        summon(Player.CLASS_WARRIOR, BOLT, EXECUTE);
        rage(400);
        fight(3_000);
        assertEquals(0, casts(body, EXECUTE));
        assertTrue(casts(body, BOLT) > 0);
        foe.setHealth(HEALTH / 5);
        rage(400);
        float hated = foe.threatManager.threatOf(body);
        client.clear();
        fight(1_600);
        assertEquals(1, casts(body, EXECUTE));
        assertEquals(EXECUTE_HIT, spellOf(client.payload(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG)));
        assertTrue(foe.health() <= HEALTH / 5 - 900 - 2 * (400 - COST), "the rage counts too: " + foe.health());
        assertEquals(foe.health(), client.valuesField(foe.guid, UpdateFields.UNIT_FIELD_HEALTH));
        assertTrue(foe.threatManager.threatOf(body) - hated >= 1_100, "the companion is hated for it");
        assertTrue(client.valuesField(body.guid, UpdateFields.UNIT_FIELD_POWER2) < 100, "its rage bar empties");
    }

    /** TP-SL34-611 */
    @Test
    void aTankKeepsItsOrderAndAKillByExecuteIsRewarded() {
        summon(Player.CLASS_WARRIOR, BOLT, EXECUTE);
        p.companion.setRole(CompanionRole.TANK);
        rage(400);
        foe.setHealth(500);
        world.engage(foe, p);
        int xp = p.experience.xp;
        fight(200);
        assertFalse(foe.alive());
        assertEquals(1, casts(body, EXECUTE), "a weapon attack goes before a spell for a tank");
        assertTrue(p.experience.xp > xp);
        assertEquals(0, p.pet.victim);
    }

    /** TP-SL34-612 */
    @Test
    void aMissedExecuteKeepsMostOfTheRage() {
        summon(Player.CLASS_WARRIOR, EXECUTE, 0);
        foe.setHealth(HEALTH / 10);
        rage(400);
        foe.level = 60;
        world.spells.rules.putAbility(EXECUTE, new SpellRules.Ability(true, 0, REFUNDED, 0, 0, 2, 0, true));
        fight(200);
        assertEquals(1, casts(body, EXECUTE));
        assertTrue(SpellGo.missed(client) != 0);
        assertEquals(HEALTH / 10, foe.health());
        assertEquals(400 - COST + COST * 8 / 10, client.valuesField(body.guid, UpdateFields.UNIT_FIELD_POWER2));
    }

    /** TP-SL34-613 */
    @Test
    void holyShockHarmsAnEnemyByItselfAndHealsAFriendOnOrder() {
        summon(Player.CLASS_PALADIN, HOLY_SHOCK, 0);
        fight(200);
        assertEquals(SHOCK_HARMS, spellOf(client.payload(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG)));
        assertTrue(foe.threatManager.threatOf(body) >= 120);
        world.advanceMs(20_000);
        p.pet.victim = 0;
        p.setHealth(300);
        click(HOLY_SHOCK, p.guid);
        fight(2_000);
        assertTrue(client.saw(Opcodes.SMSG_SPELLHEALLOG));
        assertEquals(450, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_HEALTH));
    }

    /** TP-SL34-614 */
    @Test
    void lifeTapTurnsItsHealthIntoManaUnlessItWouldDie() {
        summon(Player.CLASS_WARLOCK, LIFE_TAP, 0);
        mana(1_000, 100);
        snap.recovery.noteManaUse(); // no mana from spirit for five seconds
        fight(2_000);
        assertEquals(0, casts(body, LIFE_TAP), "never by itself");
        click(LIFE_TAP, p.guid);
        fight(2_000);
        assertEquals(1, casts(body, LIFE_TAP));
        assertEquals(FULL - 200, client.valuesField(body.guid, UpdateFields.UNIT_FIELD_HEALTH));
        assertEquals(300, client.valuesField(body.guid, UpdateFields.UNIT_FIELD_POWER1));
        assertEquals(300, snap.getInt(UpdateFields.UNIT_FIELD_POWER1));
        body.setHealth(200);
        click(LIFE_TAP, p.guid);
        assertEquals(FIZZLE, refusal());
        assertEquals(200, body.health());
    }

    /** TP-SL34-615 */
    @Test
    void lastStandGivesHealthToTheBodyAlsoWhenItFlees() {
        summon(Player.CLASS_WARRIOR, LAST_STAND, 0);
        body.setHealth(200);
        click(LAST_STAND, p.guid);
        fight(2_000);
        assertEquals(500, body.health());
        assertEquals(1_300, client.valuesField(body.guid, UpdateFields.UNIT_FIELD_MAXHEALTH));
    }

    /** TP-SL34-616 */
    @Test
    void preparationMakesOtherSpellsReadyAgainButNotItself() {
        summon(Player.CLASS_ROGUE, PREPARATION, ROGUE_TRICK);
        put(ROGUE_TRICK, DUMMY, 0, 1, SELF, 60_000);
        world.spells.rules.put(ROGUE_TRICK, new SpellRules.Row(FAMILY_ROGUE, TRICKS, 0, 1f, 0f, 0, 0));
        snap.cooldowns.addSpell(ROGUE_TRICK, 60_000, world.nowMs());
        click(PREPARATION, p.guid);
        fight(200);
        byte[] ready = client.payload(Opcodes.SMSG_CLEAR_COOLDOWN);
        assertEquals(ROGUE_TRICK, WowClientDouble.u32le(ready, 0));
        assertEquals((int) body.guid, WowClientDouble.u32le(ready, 4));
        click(PREPARATION, p.guid);
        assertEquals(SpellEngine.SPELL_FAILED_NOT_READY, refusal());
    }

    /** TP-SL34-617 */
    @Test
    void righteousDefenseTakesTheAttackersOfThePlayer() {
        summon(Player.CLASS_PALADIN, RIGHTEOUS_DEFENSE, 0);
        click(RIGHTEOUS_DEFENSE, p.guid);
        assertTrue(client.saw(Opcodes.SMSG_PET_CAST_FAILED), "nobody attacks the player");
        world.engage(foe, p);
        foe.threatManager.add(p, 500f);
        foe.victim = p.guid;
        click(RIGHTEOUS_DEFENSE, p.guid);
        fight(200);
        assertEquals(1, casts(body, TAUNT));
        assertEquals(body.guid, foe.victim);
    }

    /** TP-SL34-618 */
    @Test
    void shivStrikesWithTheOffHandAndSoulshatterHalvesTheHate() {
        summon(Player.CLASS_ROGUE, SHIV, SOULSHATTER);
        for (Unit u : new Unit[] {snap, body}) {
            u.setFloat(UpdateFields.UNIT_FIELD_MINOFFHANDDAMAGE, 40f);
            u.setFloat(UpdateFields.UNIT_FIELD_MAXOFFHANDDAMAGE, 40f);
        }
        fight(200);
        assertEquals(0, casts(body, SHIV), "never by itself");
        click(SHIV, foe.guid);
        fight(2_000);
        assertEquals(SHIV_HIT, spellOf(client.payload(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG)));
        foe.threatManager.add(body, 1_000f);
        float hated = foe.threatManager.threatOf(body);
        p.pet.victim = 0;
        p.pet.actionBar[3] = 0;
        click(SOULSHATTER, p.guid);
        fight(2_000);
        assertEquals(1, casts(body, SOULSHATTER));
        assertTrue(foe.threatManager.threatOf(body) < hated);
    }

    /** TP-SL34-1014 */
    @Test
    void cannibalizeOfACompanionIsAChannelThatABlowEnds() {
        summon(Player.CLASS_WARLOCK, CANNIBALIZE, 0);
        put(CANNIBALIZE, DUMMY, 0, 1, SELF, 0);
        world.spells.catalog.putTemplate(FEAST, SpellEngine.EFFECT_APPLY_AURA, 20, 1, 0, 7, 7, 0f, 0, 0, 0, 10_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 2_000, 0, 0);
        world.spells.rules.noteChannel(FEAST, 0x40);
        world.spells.rules.channels.put(FEAST, 0x3C0E, SELF);
        world.objectMgr.creatures.put(foe.entry, humanoid(foe.entry));
        foe.setHealth(0);
        p.pet.victim = 0;
        fight(300);
        body.setHealth(500);
        float x = body.x;
        click(CANNIBALIZE, p.guid);
        fight(200);
        assertEquals(FEAST, client.valuesField(body.guid, UpdateFields.UNIT_CHANNEL_SPELL));
        p.relocate(p.x - 15, p.y, p.z, 0f);
        fight(9_000);
        assertEquals(x, body.x, "it stays with its meal");
        assertEquals(4, packets(Opcodes.SMSG_PERIODICAURALOG).size());
        fight(1_500);
        assertEquals(0, client.valuesField(body.guid, UpdateFields.UNIT_CHANNEL_SPELL));
        assertFalse(body.hasAura(FEAST));

        body.relocate(foe.x - 2, foe.y, foe.z, 0f);
        click(CANNIBALIZE, p.guid);
        fight(200);
        assertTrue(body.hasAura(FEAST));
        Creature other = npc(MONSTER, 4);
        world.spells.apply(other, body, world.spells.catalog.info(BOLT), world.nowMs());
        fight(100);
        assertEquals(0, client.valuesField(body.guid, UpdateFields.UNIT_CHANNEL_SPELL));
        assertFalse(body.hasAura(FEAST));
    }

    private static CreatureTemplate humanoid(int entry) {
        return new CreatureTemplate(entry, "Kobold Vermin", 1, 7, 42, 1, 0, "", "", 0,
                "", "", 0, 0, 0, 0, 7, 0, 0, 0, 1f, 1f, 0);
    }

    /** TP-SL34-619 */
    @Test
    void aCastIsInterruptedFirstAndStunnedWhenTheKickIsNotReady() {
        summon(Player.CLASS_ROGUE, STUN, KICK);
        fight(3_000);
        assertEquals(0, casts(body, KICK) + casts(body, STUN), "nothing to stop");
        enemyCasts();
        fight(300);
        assertEquals(1, casts(body, KICK));
        assertEquals(0, casts(body, STUN));
        assertEquals(0, foe.castingSpell());
        fight(5_000);
        assertEquals(0, casts(foe, SLOW_BOLT), "the player is not hit");
        enemyCasts();
        fight(300);
        assertEquals(1, casts(body, STUN));
        assertTrue(foe.hasAura(STUN));
        fight(5_000);
        assertEquals(0, casts(foe, SLOW_BOLT));
    }

    /** TP-SL34-620 */
    @Test
    void whatCannotStopTheCastIsNotWasted() {
        summon(Player.CLASS_ROGUE, STUN, 0);
        world.spells.rules.immunity.putSpell(STUN, false, MECHANIC_STUN);
        world.spells.rules.immunity.putCreature(foe.entry, 1 << MECHANIC_STUN - 1, 0);
        enemyCasts();
        fight(300);
        assertEquals(0, casts(body, STUN), "it is immune to stuns");
        world.spells.rules.immunity.putCreature(foe.entry, 0, 0);
        world.spells.rules.interrupts.put(SLOW_BOLT, new SpellInterrupts.Row(0, 0, false));
        fight(300);
        assertEquals(0, casts(body, STUN), "nothing stops this cast");
        world.spells.rules.interrupts.put(SLOW_BOLT, new SpellInterrupts.Row(0x0F, 1, false));
        body.relocate(foe.x - 40, foe.y, foe.z, 0f);
        fight(100);
        assertEquals(0, casts(body, STUN), "too far away");
        body.relocate(foe.x - 2, foe.y, foe.z, 0f);
        fight(100);
        assertEquals(1, casts(body, STUN));
    }

    /** TP-SL34-621 */
    @Test
    void aSpellForUndeadIsLeftAloneAgainstABeast() {
        summon(Player.CLASS_PALADIN, EXORCISM, BOLT);
        foe.creatureType = 1;
        fight(3_000);
        assertEquals(0, casts(body, EXORCISM));
        assertTrue(casts(body, BOLT) > 0);
        click(EXORCISM, foe.guid);
        assertEquals(SpellEngine.SPELL_FAILED_BAD_TARGETS, refusal());
        foe.creatureType = 6;
        fight(3_000);
        assertTrue(casts(body, EXORCISM) > 0);
    }

    private void enemyCasts() {
        foe.castInterrupted = false;
        world.engage(foe, p);
        foe.casting = new Creature.Casting(SLOW_BOLT, p.guid, world.nowMs() + 4_000);
        p.pet.victim = foe.guid;
        client.clear();
    }

    private static int spellOf(byte[] damageLog) {
        WowBuffer b = new WowBuffer(damageLog);
        b.getPackedGuid();
        b.getPackedGuid();
        return b.getU32();
    }

    private void rage(int tenths) {
        snap.rageGains.setRage(tenths);
        body.setInt(UpdateFields.UNIT_FIELD_POWER2, tenths);
    }

    private void mana(int max, int now) {
        for (Unit u : new Unit[] {snap, body}) {
            u.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, max);
            u.setInt(UpdateFields.UNIT_FIELD_POWER1, now);
        }
    }

    private void fight(int ms) {
        for (int t = 0; t < ms; t += 100) {
            run(100);
            CompanionBehavior.tick(world, p, 100);
        }
    }

    private void click(int spell, long target) {
        client.clear();
        WowBuffer b = new WowBuffer(20);
        b.putU64(p.pet.guid);
        b.putU32(spell | PetHandler.ACT_ENABLED << 24);
        b.putU64(target);
        client.handle(world, Opcodes.CMSG_PET_ACTION, b.array());
    }

    private int refusal() {
        return client.payload(Opcodes.SMSG_PET_CAST_FAILED)[4] & 0xFF;
    }

    private void summon(int clazz, int first, int second) {
        Player alt = world.characters.create(client.session().account().id(), "Helper", 1, clazz, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        int slot = 0;
        for (int spell : new int[] {first, second}) {
            if (spell != 0) {
                alt.spells.add(spell);
                alt.actionButtons[slot++] = spell;
            }
        }
        world.characters.save(alt);
        world.companions.summon(world, p, "Helper");
        body = p.companion.worldBody();
        snap = p.companion.snapshot();
        body.relocate(foe.x - 2, foe.y, foe.z, 0f);
        for (Unit u : new Unit[] {body, p}) {
            u.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, FULL);
            u.setHealth(FULL);
        }
        body.meleeCooldownMs = 600_000;
        p.pet.victim = foe.guid;
        client.clear();
    }

    private void put(int id, int effect, int aura, int amount, int target, int recoveryMs) {
        world.spells.catalog.putTemplate(id, effect, aura, 1, 0, amount, amount, 30f, 0, 0, recoveryMs, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.rules.auraTargets.put(id, new AuraTargets.Row(0, 0, 0, new int[] {effect, 0, 0},
                new int[] {target, 0, 0}, new int[3]));
    }
}
