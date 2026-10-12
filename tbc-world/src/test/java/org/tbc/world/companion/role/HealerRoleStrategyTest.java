package org.tbc.world.companion.role;

import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellEngine;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HealerRoleStrategyTest {
    private static final SpellEngine.SpellInfo HEAL =
            new SpellEngine.SpellInfo(635, SpellEngine.EFFECT_HEAL, 0, 2, 35, 42, 51, 40f);
    private static final SpellEngine.SpellInfo FIREBALL =
            new SpellEngine.SpellInfo(133, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 4, 30, 8, 12, 30f);

    @Test
    void decideHealWhenOwnerHalfMissingShouldPickHealOnOwner() {
        Creature body = unit(1L, 1000, 1000);
        Player owner = player(2L, 1000, 500);
        CompanionCombatContext ctx = ctx(CompanionRole.HEALER, body, owner, null,
                List.of(new CompanionCombatContext.BarSpell(635, HEAL),
                        new CompanionCombatContext.BarSpell(133, FIREBALL)));
        Optional<CompanionAction> act = RoleStrategies.HEALER.decideHeal(ctx);
        assertTrue(act.isPresent());
        assertEquals(CompanionAction.Kind.HEAL, act.get().kind());
        assertEquals(635, act.get().spellId());
        assertEquals(owner.guid, act.get().targetGuid());
    }

    @Test
    void decideHealWhenChipDamageShouldSkip() {
        Creature body = unit(1L, 1000, 1000);
        Player owner = player(2L, 1000, 940);
        CompanionCombatContext ctx = ctx(CompanionRole.HEALER, body, owner, null,
                List.of(new CompanionCombatContext.BarSpell(635, HEAL)));
        assertTrue(RoleStrategies.HEALER.decideHeal(ctx).isEmpty());
    }

    @Test
    void decideDamageWhenIdleAllowedShouldReturnFireball() {
        Creature body = unit(1L, 1000, 1000);
        Player owner = player(2L, 1000, 1000);
        Creature prey = unit(9L, 100, 100);
        CompanionCombatContext ctx = ctx(CompanionRole.HEALER, body, owner, prey,
                List.of(new CompanionCombatContext.BarSpell(133, FIREBALL)));
        Optional<CompanionAction> act = RoleStrategies.HEALER.decideDamage(ctx);
        assertTrue(act.isPresent());
        assertEquals(133, act.get().spellId());
    }

    private static CompanionCombatContext ctx(CompanionRole role, Creature body, Player owner,
                                               Creature prey, List<CompanionCombatContext.BarSpell> spells) {
        RoleProfile profile = RoleProfile.defaults(role);
        return new CompanionCombatContext(null, owner, body, prey, role, profile, 200, true, 1,
                List.of(), spells, 0, 0);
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
        p.x = 1f;
        return p;
    }
}
