package org.tbc.world.spell;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellEngine.SpellInfo;
import org.tbc.world.spell.effects.UnitEffects;

import java.util.List;
import java.util.function.BiConsumer;

/** Talents whose row only has a number: the class scripts of CMaNGOS know what to do with it. */
final class ClassTalents {
    /** Best rank first, here and below. */
    private static final List<Integer> IMPROVED_DRAIN_SOUL = List.of(18372, 18213);
    private static final int DRAINED_SOUL = 18371;
    /** Mana Feed changes the second effect of Drain Mana and Life Tap, which is worth nothing without it. */
    private static final int FOR_THE_PET = 1;
    static final int FED_BY_DRAIN = 32554;
    static final int FED_BY_TAP = 32553;

    private static final int MAGE = 3;
    private static final int FIRE = 0x4;
    private static final int FROST = 0x10;
    private static final List<Integer> MOLTEN_SHIELDS = List.of(13043, 11094);
    private static final List<Integer> FROST_WARDING = List.of(28332, 11189);

    private ClassTalents() {
    }

    /** Improved Drain Soul: the target died while {@code p} drained its soul. */
    static void soulDrained(SpellEngine e, Player p) {
        int percent = effect(e, p, IMPROVED_DRAIN_SOUL, 2);
        int mana = p.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1) * percent / 100;
        if (mana > 0) {
            energize(e, p, p, DRAINED_SOUL, mana, Procs.wire(p));
        }
    }

    /** Mana Feed: the demon gets a part of the {@code mana} that {@code sp} gave its master. */
    static void feed(SpellEngine e, Unit caster, SpellInfo sp, int mana, int with, BiConsumer<Integer, byte[]> send) {
        Creature body = caster instanceof Player p ? PetSpells.bodyOf(p) : null;
        int share = body == null ? 0 : mana * SpellMods.value(caster, sp.id(), FOR_THE_PET, 0) / 100;
        if (share > 0 && body.alive()) {
            energize(e, caster, body, with, share, send);
        }
    }

    /** Molten Shields and Frost Warding: the ward of a mage also sends spells back. */
    static SpellInfo ward(SpellEngine e, Unit caster, SpellInfo sp) {
        if (sp.aura() != AuraEngine.SPELL_AURA_REFLECT_SPELLS_SCHOOL || !(caster instanceof Player p)
                || e.rules.of(sp.id()).family() != MAGE) {
            return sp;
        }
        int more = sp.misc() == FIRE ? effect(e, p, MOLTEN_SHIELDS, 0)
                : sp.misc() == FROST ? effect(e, p, FROST_WARDING, 1) : 0;
        return more == 0 ? sp : TriggeredSpells.exactly(sp, TriggeredSpells.worth(sp) + more);
    }

    /** What the best known rank says in its effect {@code index}, 0 without the talent. */
    static int effect(SpellEngine e, Player p, List<Integer> ranks, int index) {
        SpellInfo talent = ranks.stream().filter(p.spells::contains).findFirst().map(e::info).orElse(null);
        if (talent == null || index == 0) {
            return talent == null ? 0 : TriggeredSpells.worth(talent);
        }
        List<SpellInfo> more = e.extraEffectsOf(talent.id());
        return more == null || more.size() < index ? 0 : TriggeredSpells.worth(more.get(index - 1));
    }

    private static void energize(SpellEngine e, Unit from, Unit to, int with, int mana, BiConsumer<Integer, byte[]> send) {
        UnitEffects.energize(to, mana, Player.POWER_MANA);
        send.accept(Opcodes.SMSG_SPELLENERGIZELOG,
                SpellCastPackets.encodeEnergizeLog(to.guid, from.guid, with, Player.POWER_MANA, mana));
        var power = UpdateBuilder.maybeCompress(UpdateBuilder.values(to, UpdateFields.UNIT_FIELD_POWER1));
        send.accept(power.opcode(), power.payload());
    }
}
