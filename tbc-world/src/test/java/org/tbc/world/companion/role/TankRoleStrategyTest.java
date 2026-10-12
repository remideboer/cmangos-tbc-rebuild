package org.tbc.world.companion.role;

import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellEngine;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TankRoleStrategyTest {
    private static final SpellEngine.SpellInfo TAUNT =
            new SpellEngine.SpellInfo(355, SpellEngine.EFFECT_ATTACK_ME, 0, 0, 0, 0, 0, 30f);
    private static final SpellEngine.SpellInfo HS =
            new SpellEngine.SpellInfo(78, SpellEngine.EFFECT_WEAPON_DAMAGE, 0, 0, 150, 1, 3, 5f);

    @Test
    void decideDamageShouldPreferTauntOverWeapon() {
        Creature body = unit(1L, 1000, 1000);
        Player owner = player(2L, 1000, 1000);
        Creature prey = unit(9L, 100, 100);
        var ctx = new CompanionCombatContext(null, owner, body, prey, CompanionRole.TANK,
                RoleProfile.defaults(CompanionRole.TANK), 200, true, 1, List.of(),
                List.of(new CompanionCombatContext.BarSpell(78, HS),
                        new CompanionCombatContext.BarSpell(355, TAUNT)), 0, 0);
        var act = RoleStrategies.TANK.decideDamage(ctx);
        assertTrue(act.isPresent());
        assertEquals(355, act.get().spellId());
    }

    @Test
    void decideHealWhenFullShouldSkip() {
        Creature body = unit(1L, 1000, 1000);
        Player owner = player(2L, 1000, 200);
        var ctx = new CompanionCombatContext(null, owner, body, null, CompanionRole.TANK,
                RoleProfile.defaults(CompanionRole.TANK), 200, true, 1, List.of(),
                List.of(new CompanionCombatContext.BarSpell(635,
                        new SpellEngine.SpellInfo(635, SpellEngine.EFFECT_HEAL, 0, 2, 35, 42, 51, 40f))), 0, 0);
        assertTrue(RoleStrategies.TANK.decideHeal(ctx).isEmpty());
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
