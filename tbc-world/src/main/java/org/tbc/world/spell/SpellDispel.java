package org.tbc.world.spell;

import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.function.BiConsumer;
import java.util.function.DoubleSupplier;

/**
 * CMaNGOS Spell::ProcessDispelList — remove up to max holders with
 * SPELL_AURA_MOD_DISPEL_RESIST miss_chance on the buff caster.
 */
final class SpellDispel {
    private SpellDispel() {}

    static int process(SpellEngine eng, Unit target, int max, DoubleSupplier missRoll,
                       BiConsumer<Integer, byte[]> send) {
        if (target == null) {
            return 0;
        }
        int n = Math.max(1, max);
        int removed = 0;
        int attempts = 0;
        int auraCount = target.auras.size();
        while (removed < n && !target.auras.isEmpty() && attempts < auraCount) {
            attempts++;
            int idx = target.auras.size() - 1;
            Unit.Aura a = target.auras.get(idx);
            int missChance = 0;
            long casterGuid = a.casterGuid();
            if (casterGuid == 0 || casterGuid == target.guid) {
                missChance += target.dispelResistBonus();
            }
            if (missChance > 0 && missRoll.getAsDouble() * 100 < missChance) {
                target.auras.remove(idx);
                target.auras.add(0, a);
                continue;
            }
            target.auras.remove(idx);
            int spellId = a.spellId();
            eng.unapplyAura(target, spellId);
            eng.sendUnapplyAuraValues(target, spellId, send);
            int slot = AuraSlots.slotOf(target, spellId);
            if (slot >= 0) {
                AuraSlots.clearVisible(target, slot);
                if (send != null) {
                    var upd = UpdateBuilder.maybeCompress(UpdateBuilder.values(target,
                            UpdateFields.UNIT_FIELD_AURA + slot,
                            UpdateFields.UNIT_FIELD_AURAFLAGS + slot / 4,
                            UpdateFields.UNIT_FIELD_AURALEVELS + slot / 4,
                            UpdateFields.UNIT_FIELD_AURAAPPLICATIONS + slot / 4));
                    send.accept(upd.opcode(), upd.payload());
                }
            }
            removed++;
        }
        return removed;
    }
}
