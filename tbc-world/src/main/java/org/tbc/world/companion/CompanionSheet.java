package org.tbc.world.companion;

import org.tbc.world.combat.SheetAttackPower;
import org.tbc.world.combat.SheetChances;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.map.GameMap;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.Forms;
import org.tbc.world.spell.WeaponEnchants;
import org.tbc.world.world.Broadcaster;
import org.tbc.world.world.SheetDiff;
import org.tbc.world.world.World;

/**
 * The character sheet behind a companion. Gear, talents and racial traits change the sheet of the character, as they
 * do for a player; what changes there goes to the body, which fights. The buffs are on the body, and what their stats
 * are worth to this character is added here.
 *
 * <p>Changes when: something else about the character has to count for the body that fights.
 * <p>Works with: {@link Companion} (whose sheet it is), {@link CompanionService} (prepares it at the summons),
 * {@link SheetAttackPower}, {@link SheetChances} and {@link Forms} (the same rules as for a player), {@link SheetDiff}
 * (shows what changed).
 */
final class CompanionSheet {
    private static final int STATS = 5;
    private static final int STAMINA = 2;
    private static final int INTELLECT = 3;
    private static final int HANDS = 3;
    private static final int ARMOR_PER_AGILITY = 2;
    private static final float POWER_PER_DAMAGE = 14f;
    /** The three attack times and the cast speed. */
    private static final int SPEEDS = 4;

    private static final int[] FIELDS = {UpdateFields.UNIT_FIELD_RESISTANCES, UpdateFields.UNIT_FIELD_RESISTANCES + 1,
        UpdateFields.UNIT_FIELD_RESISTANCES + 2, UpdateFields.UNIT_FIELD_RESISTANCES + 3,
        UpdateFields.UNIT_FIELD_RESISTANCES + 4, UpdateFields.UNIT_FIELD_RESISTANCES + 5,
        UpdateFields.UNIT_FIELD_RESISTANCES + 6, UpdateFields.UNIT_FIELD_MAXHEALTH, UpdateFields.UNIT_FIELD_MAXPOWER1,
        UpdateFields.UNIT_FIELD_MAXPOWER4};
    /** The least and the most of each hand and the ranged weapon. */
    private static final int[] DAMAGE = {UpdateFields.UNIT_FIELD_MINDAMAGE, UpdateFields.UNIT_FIELD_MAXDAMAGE,
        UpdateFields.UNIT_FIELD_MINOFFHANDDAMAGE, UpdateFields.UNIT_FIELD_MAXOFFHANDDAMAGE,
        UpdateFields.UNIT_FIELD_MINRANGEDDAMAGE, UpdateFields.UNIT_FIELD_MAXRANGEDDAMAGE};

    /** Stats: what buffs in percent (Blessing of Kings) make of the own ones, and talents in percent of those of the buffs. */
    private final int[] ofPercent = new int[STATS];
    /** The damage of each hand that the buffs give. */
    private final float[] ofPower = new float[HANDS];
    private int ofAgility;

    /**
     * Before there is a body, as at a login: the sheet starts over from the level, and gear, talents and racial traits come on
     * top. Who was full without the talents is full with them.
     */
    static void prepare(World world, Player snap) {
        snap.pools.rememberPools();
        Forms.forget(snap);
        snap.applyCreateFields();
        world.objectMgr.applyEquippedMelee(snap);
        int mostHealth = snap.maxHealth();
        int mostMana = snap.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1);
        settle(world, snap, snap);
        snap.pools.restorePools();
        if (snap.health() == mostHealth) {
            snap.setHealth(snap.maxHealth());
        }
        if (snap.getInt(UpdateFields.UNIT_FIELD_POWER1) == mostMana) {
            snap.setInt(UpdateFields.UNIT_FIELD_POWER1, snap.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1));
        }
    }

    /** Every tick. Cheap when nothing changed. */
    void refresh(World world, Player snap, Creature body) {
        snap.standIn = body;
        int[] fields = ints(snap);
        float[] damage = floats(snap);
        float[] speeds = speeds(snap);
        SheetDiff shown = body.shapeshiftForm() == snap.shapeshiftForm() ? null : SheetDiff.of(body);
        if (shown != null) {
            shift(world, snap, body);
        }
        WeaponEnchants.expire(snap, world.nowMs());
        if (snap.gearStale) {
            world.objectMgr.applyEquippedMelee(snap);
        }
        ofPercent(snap, body);
        settle(world, snap, body);
        int[] now = ints(snap);
        for (int i = 0; i < FIELDS.length; i++) {
            if (now[i] != fields[i]) {
                body.applied.scaled.add(body, FIELDS[i], now[i] - fields[i]);
            }
        }
        float[] blows = floats(snap);
        for (int i = 0; i < DAMAGE.length; i++) {
            if (blows[i] != damage[i]) {
                body.setFloat(DAMAGE[i], body.getFloat(DAMAGE[i]) + blows[i] - damage[i]);
            }
        }
        haste(snap, body, speeds);
        power(snap, body);
        if (body.health() > body.maxHealth()) {
            body.setHealth(body.maxHealth());
        }
        if (shown != null) {
            shown.send(world.mapOf(body));
        }
    }

    /** Another form: the claws or the weapons again, another power, and the look of it. What else changes, the sheet sees. */
    private static void shift(World world, Player snap, Creature body) {
        int[] before = {snap.attackTimes.weapon(Unit.BASE_ATTACK), snap.attackTimes.weapon(Unit.OFF_ATTACK)};
        world.spells.rules.forms.follow(world.spells, snap, body,
                Broadcaster.nearbyAndSelfSink(world.mapOf(body), body, GameMap.VISIBILITY));
        for (int hand = 0; hand < before.length; hand++) {
            int field = UpdateFields.UNIT_FIELD_BASEATTACKTIME + hand;
            body.setInt(field, Math.max(1, Math.round(body.getInt(field) * (float) snap.attackTimes.weapon(hand) / before[hand])));
        }
        for (int field : new int[] {UpdateFields.UNIT_FIELD_BYTES_0, UpdateFields.UNIT_FIELD_POWER2,
            UpdateFields.UNIT_FIELD_MAXPOWER2, UpdateFields.UNIT_FIELD_POWER4}) {
            body.setInt(field, snap.getInt(field));
        }
        CompanionAppearance.dress(body, snap, world.objectMgr);
    }

    private static void settle(World world, Player snap, Unit buffed) {
        world.spells.rules.passives.refresh(world.spells, snap);
        SheetChances.refresh(snap, buffed, world.objectMgr.levelStats, null);
        SheetAttackPower.refresh(snap, null);
    }

    private void ofPercent(Player snap, Creature body) {
        int stamina = body.getInt(UpdateFields.UNIT_FIELD_STAT0 + STAMINA);
        int intellect = body.getInt(UpdateFields.UNIT_FIELD_STAT0 + INTELLECT);
        boolean changed = false;
        for (int i = 0; i < STATS; i++) {
            int field = UpdateFields.UNIT_FIELD_STAT0 + i;
            float factor = body.applied.scaled.factor(field);
            int flat = body.applied.scaled.raw(body, field) - ofPercent[i];
            int due = Math.round(flat * (snap.applied.scaled.factor(field) - 1f)
                    + (factor <= 0f ? 0 : snap.getInt(field) * (factor - 1f) / factor));
            if (due != ofPercent[i]) {
                body.applied.scaled.add(body, field, due - ofPercent[i]);
                ofPercent[i] = due;
                changed = true;
            }
        }
        if (changed) {
            AuraEngine.fitCompanionPools(body, stamina, intellect);
        }
    }

    /** Attack power on the body is that of the character with the stats of the buffs; the auras of the body come on top. */
    private void power(Player snap, Creature body) {
        int strength = snap.getInt(UpdateFields.UNIT_FIELD_STAT0);
        int agility = snap.getInt(UpdateFields.UNIT_FIELD_STAT1);
        int stronger = strength + body.getInt(UpdateFields.UNIT_FIELD_STAT0);
        int nimbler = agility + body.getInt(UpdateFields.UNIT_FIELD_STAT1);
        int form = snap.shapeshiftForm();
        float melee = snap.totalAttackPowerValue();
        float ranged = snap.totalRangedAttackPowerValue();
        float share = snap.getFloat(UpdateFields.UNIT_FIELD_ATTACK_POWER_MULTIPLIER);
        float shots = snap.getFloat(UpdateFields.UNIT_FIELD_RANGED_ATTACK_POWER_MULTIPLIER);
        int mods = body.getInt(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS);
        int rangedMods = body.getInt(UpdateFields.UNIT_FIELD_RANGED_ATTACK_POWER_MODS);
        // A talent in percent counts for the attack power of the buffs too.
        body.setInt(UpdateFields.UNIT_FIELD_ATTACK_POWER, Math.round(melee + mods * share + (1f + share)
                * (SheetAttackPower.melee(snap.clazz, snap.level, stronger, nimbler, form)
                - SheetAttackPower.melee(snap.clazz, snap.level, strength, agility, form))));
        body.setInt(UpdateFields.UNIT_FIELD_RANGED_ATTACK_POWER, Math.round(ranged + rangedMods * shots + (1f + shots)
                * (SheetAttackPower.ranged(snap.clazz, snap.level, nimbler, form)
                - SheetAttackPower.ranged(snap.clazz, snap.level, agility, form))));
        float more = body.totalAttackPowerValue() - Math.round(melee);
        float[] extra = {more, more, body.totalRangedAttackPowerValue() - Math.round(ranged)};
        for (int hand = 0; hand < HANDS; hand++) {
            float due = snap.getFloat(DAMAGE[hand * 2 + 1]) <= 0f ? 0f : extra[hand] / POWER_PER_DAMAGE
                    * snap.weaponPower.weaponSeconds(hand, false) * snap.weaponPower.weaponDamagePercent(hand);
            if (hand == Unit.BASE_ATTACK) {
                // An aura of attack power is in the damage of the main hand from the moment it lands.
                due -= mods / POWER_PER_DAMAGE * snap.weaponPower.weaponSeconds(hand, false);
            }
            if (due != ofPower[hand]) {
                body.setFloat(DAMAGE[hand * 2], body.getFloat(DAMAGE[hand * 2]) + due - ofPower[hand]);
                body.setFloat(DAMAGE[hand * 2 + 1], body.getFloat(DAMAGE[hand * 2 + 1]) + due - ofPower[hand]);
                ofPower[hand] = due;
            }
        }
        int armor = body.getInt(UpdateFields.UNIT_FIELD_STAT1) * ARMOR_PER_AGILITY;
        if (armor != ofAgility) {
            body.applied.scaled.add(body, UpdateFields.UNIT_FIELD_RESISTANCES, armor - ofAgility);
            ofAgility = armor;
        }
    }

    /** What haste of gear and talents changed on the sheet goes to the swings and casts of the body. */
    private static void haste(Player snap, Creature body, float[] before) {
        float[] after = speeds(snap);
        for (int i = 0; i < SPEEDS; i++) {
            if (after[i] == before[i]) {
                continue;
            }
            float change = after[i] / before[i];
            if (i < HANDS) {
                int field = UpdateFields.UNIT_FIELD_BASEATTACKTIME + i;
                body.setInt(field, Math.max(1, Math.round(body.getInt(field) * change)));
            } else {
                body.setFloat(UpdateFields.UNIT_MOD_CAST_SPEED, body.getFloat(UpdateFields.UNIT_MOD_CAST_SPEED) * change);
            }
        }
    }

    private static float[] speeds(Player p) {
        return new float[] {p.attackTimes.factor(Unit.BASE_ATTACK), p.attackTimes.factor(Unit.OFF_ATTACK),
            p.attackTimes.factor(Unit.RANGED_ATTACK), p.getFloat(UpdateFields.UNIT_MOD_CAST_SPEED)};
    }

    private static int[] ints(Player p) {
        int[] values = new int[FIELDS.length];
        for (int i = 0; i < values.length; i++) {
            values[i] = p.getInt(FIELDS[i]);
        }
        return values;
    }

    private static float[] floats(Player p) {
        float[] values = new float[DAMAGE.length];
        for (int i = 0; i < values.length; i++) {
            values[i] = p.getFloat(DAMAGE[i]);
        }
        return values;
    }
}
