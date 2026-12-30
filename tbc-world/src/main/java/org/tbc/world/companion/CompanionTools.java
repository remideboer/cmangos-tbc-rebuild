package org.tbc.world.companion;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellInfo;
import org.tbc.world.spell.Totems;
import org.tbc.world.spell.WeaponEnchants;
import org.tbc.world.world.World;

import java.util.Set;

/** What a companion does for itself or puts down where it stands: totems, traps, enchants of its weapons. */
final class CompanionTools {
    private static final int SPELL_FAILED_ALREADY_HAVE_SUMMON = 0x06;
    private static final int SPELL_FAILED_EQUIPPED_ITEM_CLASS = 0x1B;
    private static final Set<Integer> PETS = Set.of(SpellEngine.EFFECT_SUMMON_PET, SpellEngine.EFFECT_TAME_CREATURE,
            SpellEngine.EFFECT_SUMMON_DEAD_PET, SpellEngine.EFFECT_CREATE_PET);

    private CompanionTools() {
    }

    /** Neither an enemy nor a friend is needed for {@code sp}. */
    static boolean needsNobody(World world, SpellInfo sp) {
        return Totems.element(world.spells, sp) != 0 || sp.effect() == SpellEngine.EFFECT_SUMMON_OBJECT_SLOT1
                || sp.effect() == SpellEngine.EFFECT_DESTROY_ALL_TOTEMS || WeaponEnchants.imbues(sp);
    }

    /** Why the companion cannot use {@code sp}, 0 when it can. It is in the place of a pet, so it has none itself. */
    static int refusal(World world, Player snap, SpellInfo sp) {
        if (PETS.contains(sp.effect())) {
            return SPELL_FAILED_ALREADY_HAVE_SUMMON;
        }
        if (world.spells.rules.shieldStops(snap, sp)) {
            return org.tbc.world.spell.SpellRules.SPELL_FAILED_EQUIPPED_ITEM;
        }
        return WeaponEnchants.imbues(sp) && world.spells.rules.enchants.toImbue(world.spells, snap, sp) == null
                ? SPELL_FAILED_EQUIPPED_ITEM_CLASS : 0;
    }

    /** The effects of {@code sp} on {@code ally}, or on the weapon of the companion. */
    static void apply(World world, Player snap, Creature body, Unit ally, SpellInfo sp) {
        world.spells.bindEffectMap(world.mapOf(body));
        if (!world.spells.rules.enchants.imbue(world.spells, snap, sp, world.nowMs())) {
            world.spells.apply(body, ally, sp, world.nowMs());
        }
    }
}
