package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.companion.CompanionBehavior;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PetHandler;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellResists;

import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-331..338: resistance of players and creatures against spells, over the wire. */
class SpellResistTest extends NpcScriptFixture {
    private static final int FIRE = 0x04;
    private static final int FROST = 0x10;
    private static final int FIREBALL = 99_201;
    private static final int CHILL = 99_202;
    private static final int BURN = 99_203;
    private static final int ENEMY = 6;
    private static final int RESIST = 2;
    private static final int MAGIC = 1;
    private static final int DISPEL_MAGIC = 1;
    /** With 75% from resistance it is certain, whatever the dice. */
    private static final int HALF = 50;

    private Creature enemy;

    @BeforeEach
    void enemies() {
        magic(FIREBALL, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, FIRE, 100, 0, 0);
        magic(CHILL, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_DECREASE_SPEED, FROST, -40, 0, DISPEL_MAGIC);
        magic(BURN, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_PERIODIC_DAMAGE, FIRE, 100, 1_000, 0);
        p.level = 70;
        enemy = npc(MONSTER, 5);
        enemy.level = 70;
        client.clear();
    }

    /** TP-SL34-331 */
    @Test
    void aSlowAgainstFrostResistanceIsResistedAndStillStartsTheFight() {
        resist(enemy, FROST, 350);
        enemy.applyDebuffResistanceMod(DISPEL_MAGIC, HALF, true);
        client.castSpell(world, CHILL, 1, enemy.guid);

        assertFalse(enemy.hasAura(CHILL));
        assertEquals(RESIST, goMiss(CHILL, enemy.guid));
        assertEquals(RESIST, missLogged(CHILL, enemy.guid));
        assertTrue(enemy.inCombat, "an enemy that resists is angry all the same");
    }

    /** TP-SL34-331: without resistance the same spell lands. */
    @Test
    void theSameSlowLandsOnWhoResistsNothing() {
        client.castSpell(world, CHILL, 1, enemy.guid);
        assertTrue(enemy.hasAura(CHILL));
        assertTrue(packets(Opcodes.SMSG_SPELLLOGMISS).isEmpty());
    }

    /** TP-SL34-332: the log shows "(20 resisted)". */
    @Test
    void aFireballAgainstFireResistanceDoesLess() {
        resist(enemy, FIRE, 350);
        client.castSpell(world, FIREBALL, 1, enemy.guid);
        assertHurt(enemy, 80, 20);
    }

    /** TP-SL34-332: a negative resistance is a weakness. */
    @Test
    void whoIsVulnerableToFireLosesMore() {
        resist(enemy, FIRE, -70);
        client.castSpell(world, FIREBALL, 1, enemy.guid);
        assertHurt(enemy, 120, -20);
    }

    /** TP-SL34-333 */
    @Test
    void theGearOfAPlayerHelpsAgainstTheBoltOfAnEnemy() {
        resist(p, FIRE, 350);
        int health = p.health();
        world.creatureCast(enemy, p, FIREBALL);
        assertEquals(health - 80, p.health());
        assertHurt(p, 80, 20);
    }

    /** TP-SL34-333 */
    @Test
    void theSlowOfAnEnemyIsResisted() {
        resist(p, FROST, 350);
        p.applyDebuffResistanceMod(DISPEL_MAGIC, HALF, true);
        world.creatureCast(enemy, p, CHILL);
        assertFalse(p.hasAura(CHILL));
        assertEquals(RESIST, goMiss(CHILL, p.guid));
        assertEquals(RESIST, missLogged(CHILL, p.guid));
    }

    /** TP-SL34-334: a tick of an enemy never comes through in full above 54 percent. */
    @Test
    void aBurnTicksForLess() {
        world.creatureCast(enemy, p, BURN);
        assertTrue(p.hasAura(BURN));
        resist(p, FIRE, 350);
        client.clear();
        world.spells.tickPeriodic(enemy, p, world.spells.info(BURN), (op, b) -> client.send(op, b));
        byte[] log = client.payload(Opcodes.SMSG_PERIODICAURALOG);
        assertEquals(20, org.tbc.bdd.WowClientDouble.u32le(log, log.length - 4));
    }

    /** TP-SL34-335: creature_template says what a creature resists and with what it hits. */
    @Test
    void aFireElementalResistsFireAndHitsWithIt() {
        int entry = 60_900;
        world.objectMgr.creatures.put(entry, new CreatureTemplate(entry, "Elemental", 1, MONSTER, HEALTH, 70, 0,
                "EventAI", "", 0));
        world.objectMgr.models.elements.put(entry, 2, 0, 350, 0, 0, 0, 0);
        Creature elemental = place(entry, 3);
        elemental.setFloat(UpdateFields.UNIT_FIELD_MINDAMAGE, 100f);
        elemental.setFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE, 100f);
        client.castSpell(world, FIREBALL, 1, elemental.guid);
        assertHurt(elemental, 80, 20);

        resist(p, FIRE, 350);
        client.clear();
        run(3_000);
        WowBuffer blow = new WowBuffer(packets(Opcodes.SMSG_ATTACKERSTATEUPDATE).stream()
                .filter(b -> fromTo(b, elemental, p)).findFirst().orElseThrow());
        assertTrue((blow.getU32() & 0x40) != 0, "HITINFO_RESIST");
        blow.getPackedGuid();
        blow.getPackedGuid();
        int damage = blow.getU32();
        blow.getU8();
        assertEquals(FIRE, blow.getU32());
        blow.getU32();
        blow.getU32();
        blow.getU32();
        assertEquals(20, blow.getU32());
        assertEquals(80, damage);
    }

    /** TP-SL34-336: ALWAYS_HIT, and Taunt with the hit chance of a weapon, need no spell hit. */
    @Test
    void anUnavoidableSpellIgnoresTheMissChanceButNotTheResistance() {
        p.adjustSpellHitChance(-200f);
        resist(enemy, FIRE, 350);
        client.castSpell(world, FIREBALL, 1, enemy.guid);
        assertEquals(RESIST, goMiss(FIREBALL, enemy.guid));
        client.clear();
        rules(FIREBALL, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 0x40000, 0);
        client.castSpell(world, FIREBALL, 1, enemy.guid);
        assertHurt(enemy, 80, 20);
        client.clear();
        rules(FIREBALL, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 0, 0x80000000);
        client.castSpell(world, FIREBALL, 1, enemy.guid);
        assertHurt(enemy, 80, 20);
    }

    /** TP-SL34-453: Elemental Precision. */
    @Test
    void aTalentCanMakeSpellsOfASchoolHitMoreOften() {
        int talent = 99_204;
        p.adjustSpellHitChance(-200f);
        resist(enemy, FIRE, 350);
        resist(enemy, FROST, 350);
        world.spells.putTemplate(talent, SpellEngine.EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_INCREASES_SPELL_PCT_TO_HIT, 1, 0, 200, 200, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, FIRE, 0, 0);
        world.spells.apply(p, p, world.spells.info(talent), world.nowMs());
        client.castSpell(world, CHILL, 1, enemy.guid);
        assertEquals(RESIST, goMiss(CHILL, enemy.guid), "frost is another school");
        client.clear();
        client.castSpell(world, FIREBALL, 1, enemy.guid);
        assertHurt(enemy, 80, 20);
    }

    /** TP-SL34-336: a spell for a friend is never resisted. */
    @Test
    void whatHelpsIsNeverResisted() {
        resist(enemy, FROST, 350);
        enemy.applyDebuffResistanceMod(DISPEL_MAGIC, HALF, true);
        world.spells.rules.auraTargets.put(CHILL, new AuraTargets.Row(0, 0, 0,
                new int[] {SpellEngine.EFFECT_APPLY_AURA, 0, 0}, new int[] {21, 0, 0}, new int[3]));
        client.castSpell(world, CHILL, 1, enemy.guid);
        assertTrue(enemy.hasAura(CHILL));
    }

    /** TP-SL34-337 */
    @Test
    void theSpellOfAPetIsResistedToo() {
        WowBuffer call = new WowBuffer(20);
        call.putU64(0);
        call.putU32(PetHandler.COMMAND_ATTACK | (PetHandler.ACT_COMMAND << 24));
        call.putU64(0);
        client.handle(world, Opcodes.CMSG_PET_ACTION, call.array());
        p.pet.learnSpell(CHILL);
        p.pet.learnSpell(FIREBALL);
        map.creatures.get(p.pet.guid).level = 70;
        resist(enemy, FIRE, 350);
        petCast(FIREBALL);
        assertHurt(enemy, 80, 20);
        resist(enemy, FROST, 350);
        enemy.applyDebuffResistanceMod(DISPEL_MAGIC, HALF, true);
        client.clear();
        petCast(CHILL);
        assertFalse(enemy.hasAura(CHILL));
        assertEquals(RESIST, goMiss(CHILL, enemy.guid));
        assertEquals(RESIST, missLogged(CHILL, enemy.guid));
    }

    /** TP-SL34-337: and so is the spell of a companion. */
    @Test
    void theSpellOfACompanionIsResistedToo() {
        Player alt = world.characters.create(ACC.id(), "Fighter", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        alt.spells.add(FIREBALL);
        alt.actionButtons[0] = FIREBALL;
        world.characters.save(alt);
        world.companions.summon(world, p, "Fighter");
        p.companion.worldBody().level = 70;
        resist(enemy, FIRE, 350);
        p.victim = enemy.guid;
        client.clear();
        companionActs();
        assertHurt(enemy, 80, 20);

        // The same button, now with a spell that lands as one and that this enemy always resists.
        world.spells.rules.resists.put(FIREBALL, MAGIC, DISPEL_MAGIC, 0, 0, 0,
                new SpellResists.Effect(SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, ENEMY, 0, 0),
                new SpellResists.Effect(SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_DECREASE_SPEED, ENEMY, 0, 0));
        enemy.applyDebuffResistanceMod(DISPEL_MAGIC, HALF, true);
        client.clear();
        companionActs();
        assertTrue(packets(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG).isEmpty());
        assertEquals(RESIST, missLogged(FIREBALL, enemy.guid));
        assertEquals(RESIST, goMiss(FIREBALL, enemy.guid));
    }

    private void companionActs() {
        for (int i = 0; i < 4; i++) {
            world.advanceMs(1_500);
            CompanionBehavior.tick(world, p, 1_500);
        }
    }

    private void petCast(int spell) {
        WowBuffer b = new WowBuffer(32);
        b.putU64(p.pet.guid);
        b.putU32(spell);
        b.putU32(2);
        b.putPackedGuid(enemy.guid);
        client.handle(world, Opcodes.CMSG_PET_CAST_SPELL, b.array());
    }

    private void magic(int id, int effect, int aura, int school, int amount, int everyMs, int dispel) {
        p.spells.add(id);
        world.spells.putTemplate(id, effect, aura, school, 0, amount, amount, 100f, 0, 0, 0, 60_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, everyMs, 0, 0);
        world.spells.rules.auraTargets.put(id, new AuraTargets.Row(0, 0, 0, new int[] {effect, 0, 0},
                new int[] {ENEMY, 0, 0}, new int[3]));
        world.spells.rules.resists.put(id, MAGIC, dispel, 0, 0, 0, new SpellResists.Effect(effect, aura, ENEMY, 0, 0));
    }

    private void rules(int id, int effect, int aura, int ex3, int ex5) {
        world.spells.rules.resists.put(id, MAGIC, 0, 0, ex3, ex5, new SpellResists.Effect(effect, aura, ENEMY, 0, 0));
    }

    private static void resist(Unit who, int mask, int amount) {
        who.setInt(UpdateFields.UNIT_FIELD_RESISTANCES + Integer.numberOfTrailingZeros(mask), amount);
    }

    private static boolean fromTo(byte[] payload, Unit from, Player to) {
        WowBuffer b = new WowBuffer(payload);
        b.getU32();
        return b.getPackedGuid() == from.guid && b.getPackedGuid() == to.guid;
    }

    /** SMSG_SPELLNONMELEEDAMAGELOG: target, caster, spell, damage, school, absorbed, resisted. */
    private void assertHurt(Unit who, int damage, int resisted) {
        WowBuffer b = new WowBuffer(client.payload(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG));
        assertEquals(who.guid, b.getPackedGuid());
        b.getPackedGuid();
        assertEquals(FIREBALL, b.getU32());
        assertEquals(damage, b.getU32());
        b.getU8();
        assertEquals(0, b.getU32());
        assertEquals(resisted, b.getU32());
    }

    private int missLogged(int spell, long target) {
        WowBuffer b = new WowBuffer(client.payload(Opcodes.SMSG_SPELLLOGMISS));
        assertEquals(spell, b.getU32());
        b.getU64();
        b.getU8();
        assertEquals(1, b.getU32());
        assertEquals(target, b.getU64());
        return b.getU8();
    }

    /** The reason on the miss list of SMSG_SPELL_GO. */
    private int goMiss(int spell, long target) {
        WowBuffer b = new WowBuffer(client.payload(Opcodes.SMSG_SPELL_GO));
        b.getPackedGuid();
        b.getPackedGuid();
        assertEquals(spell, b.getU32());
        b.getU16();
        b.getU32();
        assertEquals(0, b.getU8());
        assertEquals(1, b.getU8());
        assertEquals(target, b.getU64());
        return b.getU8();
    }
}
