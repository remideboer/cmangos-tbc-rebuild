package org.tbc.world.companion.role;

import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellEngine;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DpsRoleStrategyTest {
    private static final SpellEngine.SpellInfo HEAL =
            new SpellEngine.SpellInfo(635, SpellEngine.EFFECT_HEAL, 0, 2, 35, 42, 51, 40f);
    private static final SpellEngine.SpellInfo FIREBALL =
            new SpellEngine.SpellInfo(133, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 4, 30, 8, 12, 30f);

    @Test
    void decideHealWhenOwnerInjuredShouldNotHealAlly() {
        Creature body = unit(1L, 1000, 1000);
        Player owner = player(2L, 1000, 400);
        var ctx = new CompanionCombatContext(null, owner, body, null, CompanionRole.DPS,
                RoleProfile.defaults(CompanionRole.DPS), 200, true, 1, List.of(),
                List.of(new CompanionCombatContext.BarSpell(635, HEAL)), 0, 0);
        assertTrue(RoleStrategies.DPS.decideHeal(ctx).isEmpty());
    }

    @Test
    void decideDamageShouldPreferSchoolDamage() {
        Creature body = unit(1L, 1000, 1000);
        Player owner = player(2L, 1000, 1000);
        Creature prey = unit(9L, 100, 100);
        var ctx = new CompanionCombatContext(null, owner, body, prey, CompanionRole.DPS,
                RoleProfile.defaults(CompanionRole.DPS), 200, true, 0, List.of(),
                List.of(new CompanionCombatContext.BarSpell(133, FIREBALL)), 0, 0);
        var act = RoleStrategies.DPS.decideDamage(ctx);
        assertTrue(act.isPresent());
        assertEquals(133, act.get().spellId());
    }

    private static Creature unit(long guid, int maxHp, int hp) {
        Creature c = new Creature();
        c.guid = guid;
        c.mapId = 0;
        c.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, maxHp);
        c.setHealth(hp);
        return c;
    }

    private static Player player(long guid, int maxHp, int hp) {
        Player p = new Player();
        p.guid = guid;
        p.mapId = 0;
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, maxHp);
        p.setHealth(hp);
        return p;
    }
}
