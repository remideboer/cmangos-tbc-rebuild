package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.ai.EventAi.Script;
import org.tbc.world.entity.Concealment;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Posture;
import org.tbc.world.net.wow8606.MovementInfo;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEndings;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraSlots;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.SpellEngine;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What ends a buff or debuff besides time: the AuraInterruptFlags of spell_template, for every rank of a spell. */
class AuraEndingsTest extends NpcScriptFixture {
    private static final int STEALTH = 1785;
    private static final int AMBUSH = 99_601;
    private static final int SPRINT = 99_602;
    private static final int MEAL = 99_603;
    private static final int MELD = 99_604;
    private static final int MOUNT = 99_605;
    private static final int SHEEP = 99_606;
    private static final int DISGUISE = 99_607;
    private static final int BURN = 99_608;
    private static final int WEAKEN = 99_609;
    private static final int STEALTH_ENDS = 0x3C06;
    private static final int STANDING_UP = 0x40000;
    private static final int DISPEL_STEALTH = 5;
    private static final int WHILE_STEALTHED = 0x20;

    @BeforeEach
    void spells() {
        aura(STEALTH, AuraEngine.SPELL_AURA_MOD_STEALTH, STEALTH_ENDS);
        world.spells.rules.endings.put(STEALTH, DISPEL_STEALTH, 0, 0);
        aura(MEAL, AuraEngine.SPELL_AURA_MOD_REGEN, STANDING_UP | AuraEndings.UNDERWATER);
        aura(MELD, AuraEngine.SPELL_AURA_MOD_STEALTH, AuraEndings.MOVING);
        aura(MOUNT, AuraEngine.SPELL_AURA_MOUNTED, AuraEndings.UNDERWATER);
        aura(SHEEP, AuraEngine.SPELL_AURA_MOD_RESISTANCE, SpellEngine.AURA_INTERRUPT_FLAG_DAMAGE);
        aura(DISGUISE, AuraEngine.SPELL_AURA_MOD_RESISTANCE, AuraEndings.HOSTILE_ACTION | AuraEndings.MOUNTING);
        world.spells.rules.breaks.putAlways(SHEEP);
        spell(AMBUSH, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 20);
        spell(SPRINT, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_RESISTANCE, 1);
        world.spells.rules.endings.put(SPRINT, 0, WHILE_STEALTHED, 0);
        p.spells.addAll(List.of(STEALTH, AMBUSH, SPRINT, MEAL, MELD, MOUNT, SHEEP, DISGUISE));
    }

    private void aura(int spell, int aura, int ends) {
        spell(spell, SpellEngine.EFFECT_APPLY_AURA, aura, 50);
        world.spells.rules.endings.putFlags(world.spells, spell, ends);
    }

    /** TP-SL34-279: a cast ends every rank of Stealth, and Sprint does not. */
    @Test
    void anAbilityEndsStealthUnlessItIsMeantForIt() {
        Creature foe = npc(MONSTER, 3);
        cast(STEALTH, 0);
        cast(SPRINT, 0);
        assertEquals(Concealment.Visibility.GROUP_STEALTH, p.concealment.visibility(), "Sprint may be used while stealthed");
        ends(STEALTH, () -> cast(AMBUSH, foe.guid));
        assertEquals(Concealment.Visibility.ON, p.concealment.visibility());
    }

    /** TP-SL34-280: a swing of the weapon ends it too, and so does a potion. */
    @Test
    void anAttackAndAPotionEndStealth() {
        Creature foe = npc(MONSTER, 2);
        cast(STEALTH, 0);
        ends(STEALTH, () -> {
            hit(foe);
            run(200);
        });
        cast(STEALTH, 0);
        ends(STEALTH, () -> world.spells.castFromItem(p, map, world.nowMs(), BUFF, 1, new WowBuffer(new byte[4]),
                client.session()::send, () -> { }));
    }

    /** TP-SL34-281: a meal of any rank makes the player sit, and ends when it gets up. */
    @Test
    void aMealEndsWhenThePlayerStandsUp() {
        p.setHealth(1_000);
        cast(MEAL, 0);
        assertTrue(p.posture.isSitState());
        run(1_000);
        assertTrue(p.health() > 1_000 && p.health() < 1_050, "a fifth of the first helping: " + p.health());
        ends(MEAL, () -> {
            WowBuffer b = new WowBuffer(4);
            b.putU32(Posture.UNIT_STAND_STATE_STAND);
            client.handle(world, Opcodes.CMSG_STANDSTATECHANGE, b.array());
        });
    }

    /** TP-SL34-282: Shadowmeld ends at the first step, and a turn on the spot does it no harm. */
    @Test
    void aStepEndsShadowmeldAndATurnDoesNot() {
        cast(MELD, 0);
        move(0, 0, 1f);
        assertTrue(p.hasAura(MELD));
        ends(MELD, () -> move(0, 1, 1f));
    }

    /** TP-SL34-283: a mount does not swim, and nobody rides in disguise. */
    @Test
    void deepWaterEndsTheRideAndTheRideEndsTheDisguise() {
        cast(DISGUISE, 0);
        ends(DISGUISE, () -> cast(MOUNT, 0));
        assertTrue(p.isMounted());
        move(0, 1, 0);
        assertTrue(p.isMounted());
        ends(MOUNT, () -> move(MovementInfo.MOVEFLAG_SWIMMING, 1, 0));
        assertFalse(p.isMounted());
    }

    /** TP-SL34-284: a bolt or a burn ends Polymorph on a player. One that keeps only its own burn stays as it is. */
    @Test
    void spellDamageAndBurnsWakeAPlayer() {
        Creature mage = npc(MONSTER, 10, casts(BOLT));
        world.engage(mage, p);
        world.spells.apply(mage, p, world.spells.catalog.info(SHEEP), world.nowMs());
        run(500);
        ends(SHEEP, () -> run(1_000));

        world.spells.catalog.putTemplate(BURN, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_PERIODIC_DAMAGE, 1, 0, 5, 5,
                100f, 0, 0, 0, 60_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1_000, 0, 0);
        world.spells.rules.breaks.putAlways(BURN);
        world.spells.apply(mage, p, world.spells.catalog.info(SHEEP), world.nowMs());
        run(100);
        world.spells.apply(mage, p, world.spells.catalog.info(BURN), world.nowMs());
        ends(SHEEP, () -> run(1_500));
    }

    /** TP-SL34-285: a harmful spell sees through a disguise, also one that does not hurt. */
    @Test
    void aCurseEndsTheDisguise() {
        spell(WEAKEN, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_RESISTANCE, -5);
        world.spells.rules.auraTargets.put(WEAKEN, new AuraTargets.Row(0, 0, 0, new int[] {6, 0, 0}, new int[] {6, 0, 0},
                new int[3]));
        Creature witch = npc(MONSTER, 10, casts(WEAKEN));
        world.engage(witch, p);
        cast(DISGUISE, 0);
        ends(DISGUISE, () -> run(1_500));
    }

    /** TP-SL34-286: who talks to someone or searches a body is seen. */
    @Test
    void talkingAndLootingEndStealth() {
        Creature smith = npc(35, 2);
        cast(STEALTH, 0);
        ends(STEALTH, () -> client.gossipHello(world, smith.guid));
        cast(STEALTH, 0);
        ends(STEALTH, () -> client.loot(world, smith.guid));
    }

    /** EVENT_T_TIMER_IN_COMBAT, after a second: ACTION_T_CAST on its victim. */
    private static Script casts(int spell) {
        return row(0, 0, 1_000, 1_000, 0, 0, act(11, spell, 1, 0));
    }

    private void cast(int spell, long target) {
        p.cooldowns.clearIf(id -> true);
        client.castSpell(world, spell, 1, target);
    }

    private void move(int flags, float north, float o) {
        WowBuffer b = new WowBuffer(48);
        b.putU32(flags);
        b.putU8(0);
        b.putU32(0);
        b.putFloat(p.x + north);
        b.putFloat(p.y);
        b.putFloat(p.z);
        b.putFloat(o);
        if (flags != 0) {
            b.putFloat(0);
        }
        b.putU32(0);
        client.handle(world, Opcodes.MSG_MOVE_HEARTBEAT, b.array());
    }

    /** {@code act} takes the icon of {@code spell} off the player's own bar. */
    private void ends(int spell, Runnable act) {
        assertTrue(p.hasAura(spell), "it is on");
        int slot = AuraSlots.slotOf(p, spell);
        assertNotEquals(-1, slot);
        client.clear();
        act.run();
        assertFalse(p.hasAura(spell));
        assertNotEquals(spell, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_AURA + slot));
    }
}
