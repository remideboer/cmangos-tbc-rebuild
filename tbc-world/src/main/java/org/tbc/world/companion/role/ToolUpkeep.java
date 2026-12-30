package org.tbc.world.companion.role;

import org.tbc.world.ai.MotionMaster;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellInfo;
import org.tbc.world.spell.Totems;
import org.tbc.world.spell.WeaponEnchants;
import org.tbc.world.world.World;

import java.util.Optional;

/** Which totem, trap or weapon enchant of its bar a companion should renew by itself. */
final class ToolUpkeep {
    /** How far most totems reach. */
    private static final float TOTEM_YARDS = 20f;
    private static final float TRAP_YARDS = 5f;
    private static final float FIGHT_YARDS = 30f;
    private static final float MELEE_YARDS = 8f;

    private ToolUpkeep() {
    }

    static Optional<SpellInfo> decide(CompanionCombatContext ctx) {
        return ctx.enabledSpells().stream().map(CompanionCombatContext.BarSpell::spell)
                .filter(sp -> sp.recoveryMs() < CompanionAbilityTags.LONG_COOLDOWN_MS && missing(ctx, sp)).findFirst();
    }

    private static boolean missing(CompanionCombatContext ctx, SpellInfo sp) {
        World world = ctx.world();
        Player character = ctx.owner().companion.snapshot();
        if (WeaponEnchants.imbues(sp)) {
            var weapon = world.spells.rules.enchants.toImbue(world.spells, character, sp);
            return weapon != null && weapon.tempEnchant == 0;
        }
        float distance = toEnemy(ctx);
        if (Totems.element(world.spells, sp) != 0) {
            boolean arrived = ctx.body().motion.type() != MotionMaster.CHASE || distance <= MELEE_YARDS;
            return arrived && distance <= FIGHT_YARDS
                    && !world.spells.rules.totems.stands(world.spells, ctx.body(), sp, TOTEM_YARDS);
        }
        return sp.effect() == SpellEngine.EFFECT_SUMMON_OBJECT_SLOT1 && distance <= TRAP_YARDS;
    }

    /** Yards to the enemy it fights; endless without one. */
    private static float toEnemy(CompanionCombatContext ctx) {
        Creature foe = !ctx.body().inCombat ? null
                : ctx.world().mapOf(ctx.body()).creatures.get(ctx.owner().pet.victim);
        return foe == null || !foe.alive() ? Float.MAX_VALUE : (float) ctx.body().distance2d(foe);
    }
}
