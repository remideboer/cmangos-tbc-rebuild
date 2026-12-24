package org.tbc.world.combat;

import org.tbc.world.entity.GearPower;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.function.BiConsumer;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/** Every field of the character sheet that a change of gear or enchants can move. */
public final class GearFields {
    private static final int SCHOOLS = 7;
    private static final int STATS = 5;
    private static final int[] SINGLE = {UpdateFields.UNIT_FIELD_MINDAMAGE, UpdateFields.UNIT_FIELD_MAXDAMAGE,
        UpdateFields.UNIT_FIELD_MINOFFHANDDAMAGE, UpdateFields.UNIT_FIELD_MAXOFFHANDDAMAGE,
        UpdateFields.UNIT_FIELD_BASEATTACKTIME, UpdateFields.UNIT_FIELD_BASEATTACKTIME + 1,
        UpdateFields.UNIT_FIELD_RANGEDATTACKTIME, UpdateFields.UNIT_FIELD_MINRANGEDDAMAGE,
        UpdateFields.UNIT_FIELD_MAXRANGEDDAMAGE,
        UpdateFields.UNIT_FIELD_MAXHEALTH, UpdateFields.UNIT_FIELD_MAXPOWER1, UpdateFields.UNIT_FIELD_ATTACK_POWER,
        UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS, UpdateFields.UNIT_FIELD_RANGED_ATTACK_POWER,
        UpdateFields.UNIT_FIELD_RANGED_ATTACK_POWER_MODS, UpdateFields.PLAYER_SHIELD_BLOCK,
        UpdateFields.PLAYER_FIELD_MOD_HEALING_DONE_POS, UpdateFields.PLAYER_FIELD_MOD_TARGET_RESISTANCE,
        UpdateFields.PLAYER_FIELD_MOD_TARGET_PHYSICAL_RESISTANCE, UpdateFields.PLAYER_FIELD_MOD_MANA_REGEN,
        UpdateFields.PLAYER_FIELD_MOD_MANA_REGEN_INTERRUPT, UpdateFields.PLAYER_EXPERTISE,
        UpdateFields.PLAYER_OFFHAND_EXPERTISE};
    // The client only clears a bonus when it is told about the zero.
    private static final int[] ALL = Stream.of(IntStream.of(SINGLE),
                    IntStream.range(0, STATS).map(i -> UpdateFields.UNIT_FIELD_STAT0 + i),
                    IntStream.range(0, SCHOOLS).map(i -> UpdateFields.UNIT_FIELD_RESISTANCES + i),
                    IntStream.range(0, SCHOOLS).map(i -> UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_POS + i),
                    IntStream.range(1, SCHOOLS).map(i -> UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_NEG + i),
                    IntStream.range(1, GearPower.RATINGS).map(i -> UpdateFields.PLAYER_FIELD_COMBAT_RATING_1 + i))
            .flatMapToInt(s -> s).toArray();

    private GearFields() {
    }

    public static int[] all() {
        return ALL.clone();
    }

    public static void send(Player p, BiConsumer<Integer, byte[]> send) {
        if (send != null) {
            var upd = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, ALL));
            send.accept(upd.opcode(), upd.payload());
        }
    }
}
