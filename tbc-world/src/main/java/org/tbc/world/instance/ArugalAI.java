package org.tbc.world.instance;

import org.tbc.world.ai.EventAi;
import org.tbc.world.ai.RangedMode;
import org.tbc.world.ai.UnitAI;
import org.tbc.world.combat.MeleeReach;
import org.tbc.world.dbscript.BroadcastText;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.world.CreatureCasts;

import java.util.concurrent.ThreadLocalRandom;

/**
 * boss_arugal: throws Void Bolts from afar, jumps between three places of his room and turns one of his enemies into
 * a worgen on his side. spec/05-domain/scripts/shadowfang-keep.md
 *
 * <p>Changes when: the fight with Arugal has to go in another way.
 * <p>Works with: {@link InstanceBosses} (gives it to the creature by script name), {@link EventAi} (its spell timers),
 * {@link CreatureCasts} (casts), {@link RangedMode} (keeps its distance).
 */
final class ArugalAI implements UnitAI {
    static final int SPELL_VOID_BOLT = 7588;
    static final int SPELL_THUNDERSHOCK = 7803;
    static final int SPELL_CURSE = 7621;
    private static final int SPAWN_LEDGE = 0;
    private static final int UPPER_LEDGE = 1;
    /** Shadow Port to the spawn ledge, the upper ledge and the stairs. */
    static final int[] SHADOW_PORT = {7586, 7587, 7136};
    private static final int CAST_DISTANCE = 50;
    /** SpellRadius.dbc 8. */
    private static final double THUNDERSHOCK_RANGE = 5;
    private static final BroadcastText AGGRO = yell(6115, "You, too, shall serve!", 5793);
    private static final BroadcastText KILLED = yell(6116, "Another falls!", 5795);
    private static final BroadcastText CURSE = yell(6535, "Release your rage!", 5797);

    private final RangedMode ranged = new RangedMode();
    private boolean fighting;
    private int place = SPAWN_LEDGE;
    private int portMs;
    private int curseMs;
    private int boltMs;
    private int shockMs;

    ArugalAI() {
        ranged.addMainSpell(SPELL_VOID_BOLT);
        ranged.addMainSpell(SPELL_THUNDERSHOCK);
        timers();
    }

    private static BroadcastText yell(int id, String line, int sound) {
        return new BroadcastText(id, line, "", 1, 0, sound, 0);
    }

    private static int random(int min, int max) {
        return ThreadLocalRandom.current().nextInt(min, max + 1);
    }

    private void timers() {
        portMs = random(22_000, 26_000);
        curseMs = random(20_000, 30_000);
        boltMs = 1_000;
        shockMs = 1_000;
    }

    @Override
    public String aiName() {
        return "ScriptedAI";
    }

    @Override
    public void killed(Creature c, Player victim, EventAi.SpellCast cast) {
        if (cast instanceof CreatureCasts act) {
            act.say(c, null, KILLED);
        }
    }

    @Override
    public void update(Creature c, Unit victim, int diffMs, EventAi.SpellCast cast, Runnable evade) {
        if (!(cast instanceof CreatureCasts act)) {
            return;
        }
        if (!c.inCombat) {
            fighting = false;
            place = SPAWN_LEDGE;
            ranged.set(c, null, RangedMode.FULL_CASTER, CAST_DISTANCE);
            ranged.reset(c);
            timers();
            return;
        }
        if (victim == null) {
            return;
        }
        if (!fighting) {
            fighting = true;
            ranged.set(c, victim, RangedMode.FULL_CASTER, CAST_DISTANCE);
            act.say(c, null, AGGRO);
            tryCast(c, victim, victim, SPELL_VOID_BOLT, act);
        }
        portMs -= diffMs;
        curseMs -= diffMs;
        boltMs -= diffMs;
        shockMs -= diffMs;
        if (portMs <= 0) {
            port(c, act);
        }
        if (curseMs <= 0) {
            curse(c, victim, act);
        }
        if (boltMs <= 0 && tryCast(c, victim, victim, SPELL_VOID_BOLT, act)) {
            boltMs = random(2_900, 4_800);
        }
        if (shockMs <= 0 && MeleeReach.canReachWithMeleeAttack(c, victim)
                && act.tryCastAround(c, THUNDERSHOCK_RANGE, SPELL_THUNDERSHOCK)) {
            shockMs = random(30_000, 38_000);
        }
    }

    private boolean tryCast(Creature c, Unit victim, Unit target, int spell, CreatureCasts act) {
        EventAi.CastResult result = act.tryCast(c, target, spell);
        ranged.casted(c, victim, spell, result);
        return result == EventAi.CastResult.OK;
    }

    private void curse(Creature c, Unit victim, CreatureCasts act) {
        Unit other = act.pick(c, victim, EventAi.TARGET_HOSTILE_RANDOM_NOT_TOP);
        if (other != null && act.tryCast(c, other, SPELL_CURSE) == EventAi.CastResult.OK) {
            act.say(c, null, CURSE);
            curseMs = random(20_000, 35_000);
        }
    }

    /** Staying on the upper ledge is allowed, so that he never leaves the tank alone for long. */
    private void port(Creature c, CreatureCasts act) {
        int next = random(0, SHADOW_PORT.length - 1);
        if (next == place && place != UPPER_LEDGE) {
            portMs = random(10_000, 15_000);
            return;
        }
        act.stopCasting(c);
        if (act.tryCast(c, c, SHADOW_PORT[next]) == EventAi.CastResult.OK) {
            place = next;
            portMs = next == UPPER_LEDGE ? random(2_000, 2_200) : random(48_000, 55_000);
        }
    }
}
