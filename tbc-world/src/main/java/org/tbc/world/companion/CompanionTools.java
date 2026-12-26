package org.tbc.world.companion;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellEngine;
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
    /** What the weapons and their enchants give. */
    private static final int[] WEAPON_DAMAGE = {UpdateFields.UNIT_FIELD_MINDAMAGE, UpdateFields.UNIT_FIELD_MAXDAMAGE,
        UpdateFields.UNIT_FIELD_MINOFFHANDDAMAGE, UpdateFields.UNIT_FIELD_MAXOFFHANDDAMAGE};

    private CompanionTools() {
    }

    /** Neither an enemy nor a friend is needed for {@code sp}. */
    static boolean needsNobody(World world, SpellEngine.SpellInfo sp) {
        return Totems.element(world.spells, sp) != 0 || sp.effect() == SpellEngine.EFFECT_SUMMON_OBJECT_SLOT1
                || sp.effect() == SpellEngine.EFFECT_DESTROY_ALL_TOTEMS || WeaponEnchants.imbues(sp);
    }

    /** Why the companion cannot use {@code sp}, 0 when it can. It is in the place of a pet, so it has none itself. */
    static int refusal(World world, Player snap, SpellEngine.SpellInfo sp) {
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
    static void apply(World world, Player snap, Creature body, Unit ally, SpellEngine.SpellInfo sp) {
        world.spells.bindEffectMap(world.mapOf(body));
        if (!world.spells.rules.enchants.imbue(world.spells, snap, sp, world.nowMs())) {
            world.spells.apply(body, ally, sp, world.nowMs());
        }
    }

    /** An enchant came or wore off: the blows of the body follow. */
    static void refresh(World world, Player snap, Creature body) {
        WeaponEnchants.expire(snap, world.nowMs());
        if (!snap.gearStale) {
            return;
        }
        float[] before = new float[WEAPON_DAMAGE.length];
        for (int i = 0; i < before.length; i++) {
            before[i] = snap.getFloat(WEAPON_DAMAGE[i]);
        }
        int power = snap.getInt(UpdateFields.UNIT_FIELD_ATTACK_POWER);
        world.objectMgr.applyEquippedMelee(snap);
        for (int i = 0; i < before.length; i++) {
            body.setFloat(WEAPON_DAMAGE[i], body.getFloat(WEAPON_DAMAGE[i]) + snap.getFloat(WEAPON_DAMAGE[i]) - before[i]);
        }
        body.setInt(UpdateFields.UNIT_FIELD_ATTACK_POWER, body.getInt(UpdateFields.UNIT_FIELD_ATTACK_POWER)
                + snap.getInt(UpdateFields.UNIT_FIELD_ATTACK_POWER) - power);
    }
}
