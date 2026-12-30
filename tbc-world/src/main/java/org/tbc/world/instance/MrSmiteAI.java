package org.tbc.world.instance;

import org.tbc.world.ai.EventAi;
import org.tbc.world.ai.MotionMaster;
import org.tbc.world.ai.UnitAI;
import org.tbc.world.dbscript.BroadcastText;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Posture;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.CreatureCasts;

/**
 * boss_mr_smite: below two thirds and below one third of his health he stuns everyone around him, runs to his chest
 * and comes back with other weapons. spec/05-domain/scripts/deadmines.md
 *
 * <p>Changes when: the fight with Mr. Smite has to go in another way.
 * <p>Works with: {@link InstanceBosses} (gives it to the creature by script name), {@link MotionMaster} (the walk to
 * his chest), {@link CreatureCasts} (casts, and shows the other weapons).
 */
final class MrSmiteAI implements UnitAI {
    static final int GO_SMITE_CHEST = 144111;
    static final int ITEM_AXE = 2183;
    static final int ITEM_HAMMER = 10756;
    static final int SPELL_NIMBLE_REFLEXES = 6433;
    static final int SPELL_STOMP = 6432;
    static final int SPELL_THRASH = 12787;
    static final int SPELL_HAMMER = 6436;
    static final int SPELL_SLAM = 6435;
    /** SpellRadius.dbc 11. */
    private static final double STOMP_RANGE = 45;
    private static final int AXE_PERCENT = 66;
    private static final int HAMMER_PERCENT = 33;
    private static final int AFTER_STOMP_MS = 2_500;
    private static final int KNEEL_MS = 3_000;
    private static final int RISE_MS = 1_000;
    private static final int FIRST_SLAM_MS = 9_000;
    private static final int SLAM_MS = 11_000;
    private static final float CONTACT = 1f;
    private static final int SHEATH_UNARMED = 0;
    private static final int SHEATH_MELEE = 1;
    private static final BroadcastText TOUGH = new BroadcastText(1344,
            "You land lubbers are tougher than I thought! I'll have to improvise!", "", 0, 0, 5778, 21);
    private static final BroadcastText ANGRY = new BroadcastText(1345,
            "D'ah! Now you're making me angry!", "", 0, 0, 5779, 15);

    private enum Step { SWORD, AXES, HAMMER, STOMPED, RUNNING, KNEELING, RISING }

    private Step step = Step.SWORD;
    private int waitMs;
    private int slamMs = FIRST_SLAM_MS;

    @Override
    public String aiName() {
        return "ScriptedAI";
    }

    private boolean fighting() {
        return step.ordinal() <= Step.HAMMER.ordinal();
    }

    @Override
    public boolean meleeEnabled() {
        return fighting();
    }

    @Override
    public boolean aggroOnSight() {
        return true;
    }

    @Override
    public void update(Creature c, Unit victim, int diffMs, EventAi.SpellCast cast, Runnable evade) {
        if (!(cast instanceof CreatureCasts act)) {
            return;
        }
        if (!c.inCombat) {
            reset(c, act);
            return;
        }
        if (fighting()) {
            fight(c, victim, diffMs, act);
            return;
        }
        waitMs -= diffMs;
        if (step == Step.RUNNING ? c.motion.type() == MotionMaster.POINT : waitMs > 0) {
            return;
        }
        switch (step) {
            case STOMPED -> runToChest(c, act);
            case RUNNING -> kneel(c, act);
            case KNEELING -> rise(c, act);
            default -> resume(c, victim, act, evade);
        }
    }

    private void reset(Creature c, CreatureCasts act) {
        if (step != Step.SWORD) {
            step = Step.SWORD;
            c.combatMovement = true;
            posture(c, act, Posture.UNIT_STAND_STATE_STAND, SHEATH_MELEE);
            act.removeAura(c, SPELL_THRASH);
            act.removeAura(c, SPELL_HAMMER);
            act.equipDefault(c);
        }
        slamMs = FIRST_SLAM_MS;
        if (!c.evading && !c.hasAura(SPELL_NIMBLE_REFLEXES)) {
            act.cast(c, c, SPELL_NIMBLE_REFLEXES);
        }
    }

    private void fight(Creature c, Unit victim, int diffMs, CreatureCasts act) {
        int percent = c.health() * 100 / Math.max(1, c.maxHealth());
        if (step == Step.SWORD && percent < AXE_PERCENT || step == Step.AXES && percent < HAMMER_PERCENT) {
            act.castAround(c, STOMP_RANGE, SPELL_STOMP);
            act.say(c, null, percent < HAMMER_PERCENT ? ANGRY : TOUGH);
            act.removeAura(c, step == Step.SWORD ? SPELL_NIMBLE_REFLEXES : SPELL_THRASH);
            step = Step.STOMPED;
            waitMs = AFTER_STOMP_MS;
            c.combatMovement = false;
            c.motion.moveIdle();
        } else if (step == Step.HAMMER && victim != null) {
            slamMs -= diffMs;
            if (slamMs <= 0) {
                slamMs = SLAM_MS;
                act.cast(c, victim, SPELL_SLAM);
            }
        }
    }

    private void runToChest(Creature c, CreatureCasts act) {
        step = Step.RUNNING;
        for (GameObject go : act.map().gameObjects.values()) {
            if (go.entry == GO_SMITE_CHEST) {
                double angle = Math.atan2(c.y - go.y, c.x - go.x);
                c.motion.movePoint(go.x + CONTACT * (float) Math.cos(angle), go.y + CONTACT * (float) Math.sin(angle),
                        go.z, Float.NaN, UpdateBuilder.RUN);
                return;
            }
        }
    }

    private void kneel(Creature c, CreatureCasts act) {
        step = Step.KNEELING;
        waitMs = KNEEL_MS;
        posture(c, act, Posture.UNIT_STAND_STATE_KNEEL, SHEATH_UNARMED);
        act.equip(c, 0, 0);
    }

    private void rise(Creature c, CreatureCasts act) {
        step = Step.RISING;
        waitMs = RISE_MS;
        if (c.health() * 100 / Math.max(1, c.maxHealth()) < HAMMER_PERCENT) {
            act.equip(c, ITEM_HAMMER, 0);
            act.cast(c, c, SPELL_HAMMER);
        } else {
            act.equip(c, ITEM_AXE, ITEM_AXE);
        }
        posture(c, act, Posture.UNIT_STAND_STATE_STAND, SHEATH_UNARMED);
    }

    private void resume(Creature c, Unit victim, CreatureCasts act, Runnable evade) {
        c.combatMovement = true;
        if (victim == null || !victim.alive()) {
            evade.run();
            return;
        }
        posture(c, act, Posture.UNIT_STAND_STATE_STAND, SHEATH_MELEE);
        step = c.health() * 100 / Math.max(1, c.maxHealth()) < HAMMER_PERCENT ? Step.HAMMER : Step.AXES;
        if (step == Step.AXES) {
            act.cast(c, c, SPELL_THRASH);
        }
        c.motion.moveChase(victim);
    }

    /** UNIT_FIELD_BYTES_1 byte 0 and UNIT_FIELD_BYTES_2 byte 0. */
    private static void posture(Creature c, CreatureCasts act, int stand, int sheath) {
        c.setInt(UpdateFields.UNIT_FIELD_BYTES_1, c.getInt(UpdateFields.UNIT_FIELD_BYTES_1) & ~0xFF | stand);
        c.setInt(UpdateFields.UNIT_FIELD_BYTES_2, c.getInt(UpdateFields.UNIT_FIELD_BYTES_2) & ~0xFF | sheath);
        act.show(c, UpdateFields.UNIT_FIELD_BYTES_1, UpdateFields.UNIT_FIELD_BYTES_2);
    }
}
