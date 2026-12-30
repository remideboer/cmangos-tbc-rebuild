package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Speeds;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraSlots;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-102..107: every effect of an enemy spell lands, shows as a debuff and ends. */
class EnemyDebuffTest {
    private static final Account ACC = new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    private static final int FROSTBOLT = 99_041;
    private static final int STUN = 99_042;
    private static final int WEAKNESS = 99_043;
    private static final int SUNDER = 99_044;
    private static final int DRAIN = 99_045;
    private static final int CHILL = 99_046;
    private static final int BUFF = 99_047;
    private static final int SELF_AND_FOE = 99_048;
    private static final int AURA = SpellEngine.EFFECT_APPLY_AURA;
    private static final int DAMAGE = SpellEngine.EFFECT_SCHOOL_DAMAGE;
    private static final int FROST = 16;
    private static final int SELF = 1;
    private static final int ENEMY = 6;
    private static final int FIRST_DEBUFF_SLOT = Player.PLAYER_CONTROLLED_DEBUFF_LIMIT;
    private static final int LASTS = 4_000;

    private World world;
    private WowClientDouble client;
    private Player p;
    private Creature c;

    @BeforeEach
    void login() {
        world = World.inMemory();
        client = new WowClientDouble();
        client.connect(ACC);
        client.login(world, world.characters
                .create(ACC.id(), "Frosty", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr).guid);
        p = client.session().player();
        float x = p.x;
        p.relocate(x + 2_000, p.y, p.z, p.o);
        world.mapOf(p).reindex(p, x, p.y);
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 50_000);
        p.setHealth(50_000);
        c = new Creature();
        c.guid = 0xF130_0000_0000_4242L;
        c.applyTemplate(474, "Rogue Wizard", 1, 14, 5_000, 5);
        c.relocate(p.x + 5, p.y, p.z, 0f);
        world.mapOf(p).add(c);
        spell(FROSTBOLT, DAMAGE, 0, 20, AURA, AuraEngine.SPELL_AURA_MOD_DECREASE_SPEED, -40, 0, ENEMY, ENEMY);
        spell(CHILL, AURA, AuraEngine.SPELL_AURA_MOD_DECREASE_SPEED, -20, 0, 0, 0, 0, ENEMY, 0);
        spell(STUN, AURA, AuraEngine.SPELL_AURA_MOD_STUN, 0, 0, 0, 0, 0, ENEMY, 0);
        spell(WEAKNESS, AURA, AuraEngine.SPELL_AURA_MOD_DAMAGE_DONE, -3, AURA, AuraEngine.SPELL_AURA_MOD_STAT, -5, 1,
                ENEMY, ENEMY);
        spell(SUNDER, AURA, SpellEngine.SPELL_AURA_MOD_RESISTANCE, -10, 0, 0, 0, 1, ENEMY, 0);
        spell(DRAIN, DAMAGE, 0, 20, AURA, AuraEngine.SPELL_AURA_MOD_ATTACK_POWER, 30, 0, ENEMY, SELF);
        spell(SELF_AND_FOE, AURA, AuraEngine.SPELL_AURA_MOD_ATTACK_POWER, 30, DAMAGE, 0, 25, 0, SELF, ENEMY);
        spell(BUFF, AURA, AuraEngine.SPELL_AURA_MOD_ATTACK_POWER, 30, 0, 0, 0, 0, SELF, 0);
    }

    /** TP-SL34-102 */
    @Test
    void frostboltHurtsAndSlowsForItsWholeDuration() {
        cast(FROSTBOLT);
        assertEquals(49_980, p.health());
        assertEquals(Speeds.BASE_RUN_SPEED * 0.6f, sentSpeed(), 0.01f);
        assertEquals(FIRST_DEBUFF_SLOT, AuraSlots.slotOf(p, FROSTBOLT));
        WowBuffer bar = new WowBuffer(client.payload(Opcodes.SMSG_UPDATE_AURA_DURATION));
        assertEquals(FIRST_DEBUFF_SLOT, bar.getU8());
        assertEquals(LASTS, bar.getU32());

        client.clear();
        run(LASTS - 500);
        assertFalse(client.opcodes.contains(Opcodes.SMSG_FORCE_RUN_SPEED_CHANGE), "still slow");
        run(1_000);
        assertEquals(Speeds.BASE_RUN_SPEED, sentSpeed(), 0.01f);
        assertEquals(0, p.getInt(UpdateFields.UNIT_FIELD_AURA + FIRST_DEBUFF_SLOT));
    }

    /** TP-SL34-102 */
    @Test
    void aSecondFrostboltStartsTheSlowAgain() {
        cast(FROSTBOLT);
        run(LASTS - 1_000);
        cast(FROSTBOLT);
        run(LASTS - 1_000);
        assertEquals(Speeds.BASE_RUN_SPEED * 0.6f, p.runSpeed(), 0.01f);
        run(1_500);
        assertEquals(Speeds.BASE_RUN_SPEED, p.runSpeed(), 0.01f);
    }

    /** TP-SL34-102: GetMaxNegativeAuraModifier. */
    @Test
    void theStrongestSlowCountsAndTheWeakerOneRemainsAfterIt() {
        cast(FROSTBOLT);
        run(LASTS / 2);
        cast(CHILL);
        assertEquals(Speeds.BASE_RUN_SPEED * 0.6f, p.runSpeed(), 0.01f);
        run(LASTS / 2 + 200);
        assertEquals(Speeds.BASE_RUN_SPEED * 0.8f, p.runSpeed(), 0.01f);
    }

    /** TP-SL34-103 */
    @Test
    void aDebuffCannotBeClickedAwayAndABuffCan() {
        world.sendEventAiCast(world.mapOf(p), p, p, BUFF);
        cast(FROSTBOLT);
        int buff = AuraSlots.slotOf(p, BUFF);
        assertTrue(buff >= 0 && buff < FIRST_DEBUFF_SLOT);
        assertEquals(AuraSlots.AFLAG_CANCELABLE, flags(p, buff) & 0x30);
        assertEquals(AuraSlots.AFLAG_NOT_CANCELABLE, flags(p, FIRST_DEBUFF_SLOT) & 0x30);
    }

    /** TP-SL34-103: a creature shows its buffs as buffs and its debuffs as debuffs. */
    @Test
    void aCreatureHoldsDebuffsFromSlotSixteen() {
        world.sendEventAiCast(world.mapOf(p), c, c, BUFF);
        world.sendEventAiCast(world.mapOf(p), p, c, FROSTBOLT);
        assertEquals(0, AuraSlots.slotOf(c, BUFF));
        assertEquals(Creature.CREATURE_DEBUFF_LIMIT, AuraSlots.slotOf(c, FROSTBOLT));
        assertEquals(Creature.CREATURE_DEBUFF_LIMIT, c.getInt(UpdateFields.UNIT_FIELD_BYTES_2) >>> 8 & 0xFF);
    }

    /** TP-SL34-104 */
    @Test
    void aStunThatIsRenewedStillEnds() {
        cast(STUN);
        run(1_000);
        cast(STUN);
        assertTrue(p.rooted());
        run(LASTS + 200);
        assertFalse(p.rooted());
        assertEquals(0, p.control.stunAuraCount());
        assertNotNull(client.payload(Opcodes.SMSG_FORCE_MOVE_UNROOT));
    }

    /** TP-SL34-104: also when the player renews a buff of its own. */
    @Test
    void aRenewedBuffCountsOnceAndLeavesNothingBehind() {
        p.spells.add(BUFF);
        int before = p.getInt(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS);
        client.castSpell(world, BUFF, 1, p.guid);
        run(500);
        client.castSpell(world, BUFF, 2, p.guid);
        run(500);
        assertEquals(before + 30, p.getInt(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS));
        run(LASTS);
        assertEquals(before, p.getInt(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS));
    }

    /** TP-SL34-104: Sunder Armor. */
    @Test
    void aStackingDebuffAddsUpToItsLimitAndComesOffWhole() {
        world.spells.rules.enchants.putStackLimit(SUNDER, 3);
        int armor = p.getInt(UpdateFields.UNIT_FIELD_RESISTANCES);
        for (int i = 0; i < 5; i++) {
            cast(SUNDER);
            run(100);
        }
        assertEquals(armor - 30, p.getInt(UpdateFields.UNIT_FIELD_RESISTANCES));
        assertEquals(2, packed(p, UpdateFields.UNIT_FIELD_AURAAPPLICATIONS, FIRST_DEBUFF_SLOT));
        run(LASTS);
        assertEquals(armor, p.getInt(UpdateFields.UNIT_FIELD_RESISTANCES));
    }

    /** TP-SL34-104: armor taken away completely comes back completely. */
    @Test
    void armorReducedToNothingComesBack() {
        spell(SUNDER, AURA, AuraEngine.SPELL_AURA_MOD_RESISTANCE_PCT, -100, 0, 0, 0, 1, ENEMY, 0);
        int armor = p.getInt(UpdateFields.UNIT_FIELD_RESISTANCES);
        cast(SUNDER);
        assertEquals(0, p.getInt(UpdateFields.UNIT_FIELD_RESISTANCES));
        run(LASTS + 200);
        assertEquals(armor, p.getInt(UpdateFields.UNIT_FIELD_RESISTANCES));
    }

    /** TP-SL34-104: a flat and a percentage debuff overlap and end in the order they came. */
    @Test
    void armorDebuffsOfTwoKindsNeverLeaveMoreArmorThanBefore() {
        int pierce = 99_049;
        spell(pierce, AURA, AuraEngine.SPELL_AURA_MOD_RESISTANCE_PCT, -50, 0, 0, 0, 1, ENEMY, 0);
        p.setInt(UpdateFields.UNIT_FIELD_RESISTANCES, 100);
        cast(SUNDER);
        run(LASTS / 2);
        cast(pierce);
        assertEquals(45, p.getInt(UpdateFields.UNIT_FIELD_RESISTANCES));
        run(LASTS / 2 + 200);
        assertEquals(50, p.getInt(UpdateFields.UNIT_FIELD_RESISTANCES));
        run(LASTS / 2);
        assertEquals(100, p.getInt(UpdateFields.UNIT_FIELD_RESISTANCES));
        assertEquals(0, p.getInt(UpdateFields.UNIT_FIELD_RESISTANCEBUFFMODSNEGATIVE));
    }

    /** TP-SL34-105 */
    @Test
    void theCharacterSheetFollowsAWeakeningDebuffAndItsEnd() {
        int agility = p.getInt(UpdateFields.UNIT_FIELD_STAT0 + 1);
        float hit = p.getFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE);
        cast(WEAKNESS);
        assertEquals(agility - 5, p.getInt(UpdateFields.UNIT_FIELD_STAT0 + 1));
        assertEquals(agility - 5, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_STAT0 + 1));
        assertEquals(-3, client.valuesField(p.guid, UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_NEG));
        client.clear();
        run(LASTS + 200);
        assertEquals(agility, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_STAT0 + 1));
        assertEquals(0, client.valuesField(p.guid, UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_NEG));
        assertEquals(agility, p.getInt(UpdateFields.UNIT_FIELD_STAT0 + 1));
        assertEquals(hit, p.getFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE), 0.01f);
    }

    /** TP-SL34-106 */
    @Test
    void theHalfThatStrengthensTheEnemyStaysWithTheEnemy() {
        int mine = p.getInt(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS);
        cast(DRAIN);
        assertEquals(49_980, p.health());
        assertEquals(mine, p.getInt(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS));
        assertEquals(30, c.getInt(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS));
        assertFalse(p.hasAura(DRAIN));
        run(LASTS + 200);
        assertEquals(0, c.getInt(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS));
    }

    /** TP-SL34-106: the other way around, with the damage logged on the player. */
    @Test
    void theHarmfulHalfOfASpellOnItselfHitsWhomItFights() {
        c.victim = p.guid;
        world.sendEventAiCast(world.mapOf(p), c, c, SELF_AND_FOE);
        assertTrue(c.hasAura(SELF_AND_FOE));
        assertFalse(p.hasAura(SELF_AND_FOE));
        assertEquals(49_975, p.health());
        WowBuffer log = new WowBuffer(client.payload(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG));
        assertEquals(p.guid, log.getPackedGuid());
        assertEquals(c.guid, log.getPackedGuid());
    }

    /** TP-SL34-107: Unit::RemoveAllAurasOnDeath. */
    @Test
    void deathEndsEveryDebuff() {
        cast(CHILL);
        cast(STUN);
        cast(WEAKNESS);
        int agility = p.getInt(UpdateFields.UNIT_FIELD_STAT0 + 1);
        p.setHealth(10);
        cast(FROSTBOLT);
        assertFalse(p.alive());
        assertTrue(p.auras.stream().noneMatch(a -> a.spellId() == CHILL || a.spellId() == STUN
                || a.spellId() == WEAKNESS || a.spellId() == FROSTBOLT));
        assertEquals(Speeds.BASE_RUN_SPEED, p.runSpeed(), 0.01f);
        assertEquals(0, p.control.stunAuraCount());
        assertEquals(agility + 5, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_STAT0 + 1));
        assertEquals(0, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_AURA + FIRST_DEBUFF_SLOT));
    }

    private void cast(int spell) {
        client.clear();
        world.sendEventAiCast(world.mapOf(p), c, p, spell);
    }

    private float sentSpeed() {
        WowBuffer b = new WowBuffer(client.payload(Opcodes.SMSG_FORCE_RUN_SPEED_CHANGE));
        assertEquals(p.guid, b.getPackedGuid());
        b.getU32();
        b.getU8();
        return b.getFloat();
    }

    private static int flags(Unit u, int slot) {
        return packed(u, UpdateFields.UNIT_FIELD_AURAFLAGS, slot);
    }

    private static int packed(Unit u, int field, int slot) {
        return u.getInt(field + slot / 4) >>> slot % 4 * 8 & 0xFF;
    }

    private void spell(int id, int effect, int aura, int amount, int effect2, int aura2, int amount2, int misc,
                       int target, int target2) {
        world.spells.catalog.putTemplate(id, effect, aura, FROST, 0, amount, amount, 30f, 0, 0, 0, LASTS,
                effect2, aura2, amount2, amount2, 0, 0, 0, 0, 0, 0, misc, misc, 0);
        world.spells.rules.auraTargets.put(id, new AuraTargets.Row(0, 0, 0, new int[]{effect, effect2},
                new int[]{target, target2}, new int[2]));
    }

    private void run(int ms) {
        for (int t = 0; t < ms; t += 100) {
            world.advanceMs(100);
            world.tick(100);
            client.session().tick(world, 100);
        }
    }
}
