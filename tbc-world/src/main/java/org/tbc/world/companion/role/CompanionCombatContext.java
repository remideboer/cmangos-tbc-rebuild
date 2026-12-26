package org.tbc.world.companion.role;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.World;

import java.util.List;
import java.util.Set;

/** Snapshot of state a role strategy needs to pick the next cast. */
public record CompanionCombatContext(
        World world,
        Player owner,
        Creature body,
        Creature prey,
        CompanionRole role,
        RoleProfile profile,
        int mana,
        boolean inCombat,
        int nearbyHostiles,
        List<Player> groupMembers,
        List<BarSpell> enabledSpells,
        int requestedSpellId,
        long requestedSpellTarget
) {
    /** Enabled pet-bar spell known to the companion. */
    public record BarSpell(int spellId, SpellEngine.SpellInfo spell, Set<AbilityTag> tags) {
        public BarSpell(int spellId, SpellEngine.SpellInfo spell) {
            this(spellId, spell, CompanionAbilityTags.tags(spell));
        }
    }

    CompanionCombatContext withSpells(List<BarSpell> spells) {
        return new CompanionCombatContext(world, owner, body, prey, role, profile, mana, inCombat, nearbyHostiles,
                groupMembers, spells, requestedSpellId, requestedSpellTarget);
    }
}
