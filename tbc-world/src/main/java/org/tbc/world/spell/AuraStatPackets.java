package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * Sends the numbers of the character sheet that an aura changed when it came or went.
 *
 * <p>Changes when: an aura changes a field that the client does not get yet.
 * <p>Works with: {@link SpellEngine} (calls it), {@link AuraEngine} (the kinds of auras), {@link UpdateBuilder}
 * (writes the fields).
 */
public final class AuraStatPackets {
    private AuraStatPackets() {}

    /**
     * After EFFECT_APPLY_AURA / unapply — push sheet UNIT_FIELD_* the aura mutator touched
     * (CMaNGOS ApplyModifier → HandleStatModifier; Frost Armor resist, Battle Shout AP, …).
     */
    public static void send(Unit target, SpellEngine.SpellInfo sp, BiConsumer<Integer, byte[]> send) {
        if (target == null || sp == null || send == null) {
            return;
        }
        int aura = sp.aura();
        if (aura == SpellEngine.SPELL_AURA_MOD_RESISTANCE) {
            sendResistance(target, sp, send);
            return;
        }
        if (aura == AuraEngine.SPELL_AURA_MOD_SHAPESHIFT) {
            // The client reads the stance from this byte: its icon, its action bar and what can be cast.
            sendOne(target, UpdateFields.UNIT_FIELD_BYTES_2, send);
            return;
        }
        if (aura == AuraEngine.SPELL_AURA_MOD_ATTACK_POWER) {
            var upd = UpdateBuilder.maybeCompress(
                    UpdateBuilder.values(target,
                            UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS,
                            UpdateFields.UNIT_FIELD_MINDAMAGE,
                            UpdateFields.UNIT_FIELD_MAXDAMAGE));
            send.accept(upd.opcode(), upd.payload());
            return;
        }
        if (aura == AuraEngine.SPELL_AURA_MOD_ATTACK_POWER_PCT) {
            var upd = UpdateBuilder.maybeCompress(
                    UpdateBuilder.values(target,
                            UpdateFields.UNIT_FIELD_ATTACK_POWER_MULTIPLIER,
                            UpdateFields.UNIT_FIELD_MINDAMAGE,
                            UpdateFields.UNIT_FIELD_MAXDAMAGE));
            send.accept(upd.opcode(), upd.payload());
            return;
        }
        if (aura == AuraEngine.SPELL_AURA_MOD_ATTACKSPEED) {
            var upd = UpdateBuilder.maybeCompress(
                    UpdateBuilder.values(target,
                            UpdateFields.UNIT_FIELD_BASEATTACKTIME,
                            UpdateFields.UNIT_FIELD_MINDAMAGE,
                            UpdateFields.UNIT_FIELD_MAXDAMAGE));
            send.accept(upd.opcode(), upd.payload());
            return;
        }
        if (aura == AuraEngine.SPELL_AURA_MOD_RANGED_ATTACK_POWER) {
            var upd = UpdateBuilder.maybeCompress(
                    UpdateBuilder.values(target, UpdateFields.UNIT_FIELD_RANGED_ATTACK_POWER_MODS,
                            UpdateFields.UNIT_FIELD_MINRANGEDDAMAGE, UpdateFields.UNIT_FIELD_MAXRANGEDDAMAGE));
            send.accept(upd.opcode(), upd.payload());
            return;
        }
        if (aura == AuraEngine.SPELL_AURA_MOD_INCREASE_HEALTH
                || aura == AuraEngine.SPELL_AURA_MOD_INCREASE_HEALTH_PERCENT
                || aura == AuraEngine.SPELL_AURA_MOD_INCREASE_MAX_HEALTH) {
            var upd = UpdateBuilder.maybeCompress(
                    UpdateBuilder.values(target, UpdateFields.UNIT_FIELD_MAXHEALTH, UpdateFields.UNIT_FIELD_HEALTH));
            send.accept(upd.opcode(), upd.payload());
            return;
        }
        if (aura == AuraEngine.SPELL_AURA_MOD_STAT) {
            sendModStat(target, sp, send);
            return;
        }
        if (aura == AuraEngine.SPELL_AURA_TRACK_RESOURCES && target instanceof Player) {
            sendOne(target, UpdateFields.PLAYER_TRACK_RESOURCES, send);
            return;
        }
        if (aura == AuraEngine.SPELL_AURA_TRACK_CREATURES && target instanceof Player) {
            sendOne(target, UpdateFields.PLAYER_TRACK_CREATURES, send);
        }
    }

    private static void sendOne(Unit target, int field, BiConsumer<Integer, byte[]> send) {
        var upd = UpdateBuilder.maybeCompress(UpdateBuilder.values(target, field));
        send.accept(upd.opcode(), upd.payload());
    }

    /** MOD_STAT — STAT/POSSTAT sheet + max health/mana when stamina/intellect change. */
    private static void sendModStat(Unit target, SpellEngine.SpellInfo sp, BiConsumer<Integer, byte[]> send) {
        int misc = sp.misc();
        List<Integer> fields = new ArrayList<>();
        for (int i = 0; i < AuraEngine.MAX_STATS; i++) {
            if (misc >= 0 && misc != i) {
                continue;
            }
            fields.add(UpdateFields.UNIT_FIELD_STAT0 + i);
            int amount = (sp.minDmg() + sp.maxDmg()) / 2;
            int buffBase = amount >= 0
                    ? UpdateFields.UNIT_FIELD_POSSTAT0
                    : UpdateFields.UNIT_FIELD_NEGSTAT0;
            fields.add(buffBase + i);
            if (i == 2) {
                fields.add(UpdateFields.UNIT_FIELD_MAXHEALTH);
                fields.add(UpdateFields.UNIT_FIELD_HEALTH);
            }
            if (i == 3) {
                fields.add(UpdateFields.UNIT_FIELD_MAXPOWER1);
                fields.add(UpdateFields.UNIT_FIELD_POWER1);
            }
        }
        if (fields.isEmpty()) {
            return;
        }
        var upd = UpdateBuilder.maybeCompress(
                UpdateBuilder.values(target, fields.stream().mapToInt(Integer::intValue).toArray()));
        send.accept(upd.opcode(), upd.payload());
    }

    /** MOD_RESISTANCE — UNIT_FIELD_RESISTANCES (+ buff-mod columns). */
    private static void sendResistance(Unit target, SpellEngine.SpellInfo sp, BiConsumer<Integer, byte[]> send) {
        int mask = sp.misc();
        if (mask == 0) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        ArrayList<Integer> fields = new ArrayList<>();
        for (int i = 0; i < AuraEngine.MAX_SPELL_SCHOOL; i++) {
            if ((mask & (1 << i)) == 0) {
                continue;
            }
            fields.add(UpdateFields.UNIT_FIELD_RESISTANCES + i);
            fields.add(amount >= 0
                    ? UpdateFields.UNIT_FIELD_RESISTANCEBUFFMODSPOSITIVE + i
                    : UpdateFields.UNIT_FIELD_RESISTANCEBUFFMODSNEGATIVE + i);
        }
        if (fields.isEmpty()) {
            return;
        }
        int[] arr = new int[fields.size()];
        for (int i = 0; i < arr.length; i++) {
            arr[i] = fields.get(i);
        }
        var upd = UpdateBuilder.maybeCompress(UpdateBuilder.values(target, arr));
        send.accept(upd.opcode(), upd.payload());
    }
}
