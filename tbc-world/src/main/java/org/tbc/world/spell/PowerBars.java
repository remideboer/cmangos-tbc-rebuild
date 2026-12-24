package org.tbc.world.spell;

import org.tbc.world.classless.ClasslessCharacterPolicy;
import org.tbc.world.classless.ClasslessPowerAddon;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.function.BiConsumer;

/** The power bars of a unit before a spell, to tell the client which of them the spell filled (Unit::SetPower). */
record PowerBars(Unit unit, int[] before) {

    static PowerBars of(Unit unit) {
        int[] now = new int[AuraEngine.MAX_POWERS];
        for (int power = 0; power < now.length; power++) {
            now[power] = unit.getInt(UpdateFields.UNIT_FIELD_POWER1 + power);
        }
        return new PowerBars(unit, now);
    }

    int gained(int power) {
        return power < 0 || power >= before.length ? 0
                : unit.getInt(UpdateFields.UNIT_FIELD_POWER1 + power) - before[power];
    }

    void send(BiConsumer<Integer, byte[]> sink) {
        for (int power = 0; power < before.length; power++) {
            if (gained(power) != 0) {
                int field = UpdateFields.UNIT_FIELD_POWER1 + power;
                var bar = UpdateBuilder.maybeCompress(UpdateBuilder.values(unit, field));
                sink.accept(bar.opcode(), bar.payload());
                if (unit instanceof Player p && p.session != null && ClasslessCharacterPolicy.isClassless(p)) {
                    ClasslessPowerAddon.pushIfPowerFields(p.session, new int[] {field});
                }
            }
        }
    }
}
