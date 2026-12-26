package org.tbc.world.spell;

import org.tbc.world.combat.Relations;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;

/**
 * Threat of hitting an enemy. CMaNGOS Unit::HandleDamageDealt: damage times the multiplier of spell_threat;
 * Spell::HandleThreatSpells: the flat threat of spells such as Sunder Armor when they land. Both pass
 * {@link ThreatModifiers}.
 */
public final class DamageThreat {
    private static final int PHYSICAL = 1;

    /** The world puts the threat on the list and turns the creature. */
    public interface Hate {
        /** {@code fights}: false for a damage tick, which raises threat but starts no fight. */
        void raise(Unit dealer, Creature target, float threat, boolean fights);
    }

    private final SpellRules rules;
    private int settled;
    /** Set by the world. */
    public Hate hate = (dealer, target, threat, fights) -> {
    };

    public DamageThreat() {
        this(new SpellRules());
    }

    DamageThreat(SpellRules rules) {
        this.rules = rules;
    }

    /** The ability that takes the place of the next swing of {@code attacker}, 0 for a plain swing. */
    public static int nextSwing(Unit attacker) {
        Player character = ThreatModifiers.characterOf(attacker);
        return character != null && character.hasNextMeleeSpellQueued() ? character.peekNextMeleeSpellId() : 0;
    }

    /** A swing that did damage; {@code spellId} as from {@link #nextSwing}. */
    public float swing(Unit dealer, int damage, int spellId) {
        return of(dealer, damage, spellId, PHYSICAL) + bonus(dealer, spellId, PHYSICAL);
    }

    /** A weapon ability, with its flat threat when it landed. */
    public float ability(Unit dealer, MeleeAbility.Hit hit, SpellEngine.SpellInfo sp) {
        return hit.landed() ? of(dealer, hit.damage(), sp.id(), sp.school()) + bonus(dealer, sp.id(), sp.school()) : 0f;
    }

    /** {@code school} is a mask; {@code spellId} is 0 for damage without a spell. */
    public float of(Unit dealer, int damage, int spellId, int school) {
        return rules.threats.harmless(spellId) ? 0f
                : rules.threatModifiers.scale(dealer, damage * rules.threats.of(spellId).multiplier(), school, spellId);
    }

    /** Extra threat of a spell that landed, with or without damage. */
    public float bonus(Unit dealer, int spellId, int school) {
        SpellThreats.Row row = rules.threats.of(spellId);
        float flat = row.flat() + (row.perAttackPower() == 0f ? 0f
                : row.perAttackPower() * dealer.totalAttackPowerValue());
        return rules.threats.harmless(spellId) ? 0f : rules.threatModifiers.scale(dealer, flat, school, spellId);
    }

    /** Damage of an answer to a blow, which {@link #settled} keeps from counting again with the rest of that blow. */
    void settle(Unit dealer, Unit target, int damage, SpellEngine.SpellInfo sp) {
        hit(dealer, target, damage, sp, true);
        settled += damage;
    }

    /** Runs up by the damage that has had its threat already. */
    public int settled() {
        return settled;
    }

    /** Damage outside the caster's own hit: a proc, a pet spell, a tick. */
    public void hit(Unit dealer, Unit target, int damage, SpellEngine.SpellInfo sp, boolean fights) {
        if (target instanceof Creature c && (dealer instanceof Player || dealer instanceof Creature)) {
            hate.raise(dealer, c, of(dealer, damage, sp.id(), sp.school()), fights);
        }
    }

    /** The bonus of a landed spell: on the enemy it hit, or shared by those that hate the friend it helped. */
    public void landed(Unit caster, Unit target, SpellEngine.SpellInfo sp) {
        if (!(caster instanceof Player) && !(caster instanceof Creature)) {
            return;
        }
        float threat = bonus(caster, sp.id(), sp.school());
        if (threat <= 0f) {
            return;
        }
        if (target instanceof Creature c && Relations.canAttack(caster, c, rules.factions)) {
            hate.raise(caster, c, threat, true);
        } else if (!rules.auraTargets.harmful(sp.id())) {
            rules.healThreat.assist.assist(caster, target, threat);
        }
    }
}
