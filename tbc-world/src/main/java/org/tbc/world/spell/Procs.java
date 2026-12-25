package org.tbc.world.spell;

import org.tbc.world.combat.MeleeTable;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellEngine.SpellInfo;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;

/**
 * Buffs, talents and "Equip:" lines of a player that answer a blow with a spell, such as Lightning Shield, Sword
 * Specialization and most trinkets. Control flow from CMaNGOS Unit::ProcDamageAndSpell.
 */
public final class Procs {
    /** ItemPrototype.h ITEM_SPELLTRIGGER_ON_EQUIP. */
    private static final int ON_EQUIP = 1;
    private static final float PPM_TO_PERCENT = 1 / 600f;
    private static final int CERTAIN = 100;

    /**
     * What happened. {@code spell} is null for a swing. {@code amount} is the damage or healing done, {@code hand} the
     * weapon that struck. {@code second}: another spell caused it, not the player.
     */
    public record Blow(Unit from, Unit to, SpellInfo spell, int deals, int takes, int ex, int amount, int hand,
                       boolean second) {
    }

    private final ProcRules rules;
    /** What a proc does sets off no other. */
    private boolean busy;

    Procs(ProcRules rules) {
        this.rules = rules;
    }

    /** A swing, or a swing that carries {@code spell}, such as Heroic Strike. */
    public static Blow swing(Unit from, Unit to, MeleeTable.Result r, boolean offhand, SpellInfo spell) {
        int hand = offhand ? ProcRules.OFF_HAND : ProcRules.MAIN_HAND;
        int deals = ProcRules.DEAL_SWING | hand | (spell == null ? 0 : ProcRules.DEAL_ABILITY);
        int takes = ProcRules.TAKE_SWING | (spell == null ? 0 : ProcRules.TAKE_ABILITY)
                | (r.damage() > 0 ? ProcRules.TAKE_ANY_DAMAGE : 0);
        int ex = switch (r.outcome()) {
            case MISS -> ProcRules.MISS;
            case DODGE -> ProcRules.DODGE;
            case PARRY -> ProcRules.PARRY;
            case EVADE -> 0;
            case CRIT -> ProcRules.CRIT;
            case BLOCK -> ProcRules.BLOCK | (r.damage() > 0 ? ProcRules.HIT : 0);
            default -> ProcRules.HIT;
        };
        return new Blow(from, to, spell, deals, takes, ex | (r.absorbed() > 0 ? ProcRules.ABSORB : 0), r.damage(),
                offhand ? Unit.OFF_ATTACK : Unit.BASE_ATTACK, false);
    }

    /** A weapon ability or a shot. */
    public static Blow strike(SpellEngine e, Unit from, Unit to, SpellInfo sp, MeleeAbility.Hit hit, boolean second) {
        ProcRules.Cause cause = e.rules.procRules.cause(e, sp.id());
        int ex = switch (hit.missInfo()) {
            case 0 -> hit.crit() ? ProcRules.CRIT : ProcRules.HIT;
            case org.tbc.world.combat.AbilityTable.DODGE -> ProcRules.DODGE;
            case org.tbc.world.combat.AbilityTable.PARRY -> ProcRules.PARRY;
            case org.tbc.world.combat.AbilityTable.BLOCK -> ProcRules.BLOCK;
            case SpellEngine.SPELL_MISS_IMMUNE -> ProcRules.IMMUNE;
            default -> ProcRules.MISS;
        };
        boolean offhand = MeleeAbility.offhand(e, sp);
        boolean melee = (cause.harms() & ProcRules.DEAL_ABILITY) != 0;
        return new Blow(from, to, sp,
                cause.harms() | (!melee ? 0 : offhand ? ProcRules.OFF_HAND : ProcRules.MAIN_HAND),
                cause.harmed() | (hit.damage() > 0 ? ProcRules.TAKE_ANY_DAMAGE : 0),
                ex | (hit.blocked() > 0 ? ProcRules.BLOCK : 0) | (hit.absorbed() > 0 ? ProcRules.ABSORB : 0),
                hit.damage(), melee ? offhand ? Unit.OFF_ATTACK : Unit.BASE_ATTACK : Unit.RANGED_ATTACK,
                second && !cause.notAProc());
    }

    /** A spell that hurts, or does something else to an enemy when {@code damage} is 0. */
    public static Blow harm(SpellEngine e, Unit from, Unit to, SpellInfo sp, int damage, int absorbed, boolean crit,
            boolean second) {
        ProcRules.Cause cause = e.rules.procRules.cause(e, sp.id());
        return new Blow(from, to, sp, cause.harms(), cause.harmed() | (damage > 0 ? ProcRules.TAKE_ANY_DAMAGE : 0),
                (crit ? ProcRules.CRIT : ProcRules.HIT) | (absorbed > 0 ? ProcRules.ABSORB : 0), damage,
                Unit.BASE_ATTACK, second && !cause.notAProc());
    }

    static Blow help(SpellEngine e, Unit from, Unit to, SpellInfo sp, int healed, boolean crit, boolean second) {
        ProcRules.Cause cause = e.rules.procRules.cause(e, sp.id());
        return new Blow(from, to, sp, cause.helps(), 0, crit ? ProcRules.CRIT : ProcRules.HIT, healed,
                Unit.BASE_ATTACK, second && !cause.notAProc());
    }

    public static Blow kill(Player killer, Unit dead) {
        return new Blow(killer, dead, null, ProcRules.KILL, 0, 0, 0, Unit.BASE_ATTACK, false);
    }

    /** The one who struck answers first, then the one who was struck. */
    public void fire(SpellEngine e, GameMap map, Blow blow, long nowMs) {
        if (busy) {
            return;
        }
        busy = true;
        try {
            side(e, map, blow, blow.from(), blow.to(), blow.deals(), nowMs);
            if (blow.to() != blow.from() && blow.to().alive()) {
                side(e, map, blow, blow.to(), blow.from(), blow.takes(), nowMs);
            }
        } finally {
            busy = false;
        }
    }

    private void side(SpellEngine e, GameMap map, Blow blow, Unit owner, Unit other, int flags, long nowMs) {
        if (flags == 0) {
            return;
        }
        List<ProcRules.Rule> held = owner instanceof Player p && p.alive() ? held(e, p, nowMs) : List.of();
        spend(e, blow, owner, flags, nowMs);
        if (owner instanceof Player p) {
            for (ProcRules.Rule rule : held) {
                answer(e, map, blow, rule, p, other, flags, nowMs);
            }
        }
    }

    /** Auras first, then the best rank of each talent, then the worn items; the same item twice counts twice. */
    private List<ProcRules.Rule> held(SpellEngine e, Player p, long nowMs) {
        List<ProcRules.Rule> all = new java.util.ArrayList<>();
        Set<Integer> worn = new HashSet<>();
        for (Unit.Aura aura : p.auras) {
            ProcRules.Rule rule = rules.of(aura.spellId());
            if (rule != null && !over(aura, nowMs) && !SpellMeleeProcs.isSealOfRighteousness(rule.id()) && worn.add(rule.id())) {
                all.add(rule);
            }
        }
        Map<String, ProcRules.Rule> talents = new java.util.TreeMap<>();
        for (int spell : p.spells) {
            ProcRules.Rule rule = rules.of(spell);
            if (rule != null && rule.passive() && !worn.contains(spell)) {
                talents.merge(rule.line(), rule, (a, b) -> a.rank() > b.rank() ? a : b);
            }
        }
        all.addAll(talents.values());
        for (int slot = 0; e.objectMgr() != null && slot < Player.EQUIPMENT_SLOT_END; slot++) {
            Item item = p.usable(slot);
            ItemTemplate t = item == null ? null : e.objectMgr().item(item.entry);
            for (int i = 0; t != null && i < t.spellId.length; i++) {
                if (t.spellTrigger[i] == ON_EQUIP && rules.of(t.spellId[i]) != null) {
                    all.add(rules.of(t.spellId[i]));
                }
            }
        }
        return all;
    }

    private void answer(SpellEngine e, GameMap map, Blow blow, ProcRules.Rule rule, Player owner, Unit other,
            int flags, long nowMs) {
        boolean strikes = owner == blow.from();
        if (blow.second() && !rule.answersProcs() || blow.spell() != null && blow.spell().id() == rule.id()
                || owner.procReadyAt.getOrDefault(rule.id(), 0L) > nowMs
                || (strikes || rule.passive())
                        && !armed(e, owner, rule, strikes ? blow.hand() : Unit.BASE_ATTACK)) {
            return;
        }
        SpellRules.Row spell = blow.spell() == null ? null : e.rules.of(blow.spell().id());
        List<ProcRules.Effect> set = new java.util.ArrayList<>();
        for (int i = 0; i < rule.effects().size(); i++) {
            if (rule.effects().get(i).casts() && ProcRules.answers(rule, i, blow, flags, spell)) {
                set.add(rule.effects().get(i));
            }
        }
        if (set.isEmpty() || !lucky(e, rule, owner, blow.hand(), strikes)) {
            return;
        }
        boolean acted = false;
        for (ProcRules.Effect effect : set) {
            for (ProcTriggers.Cast cast : ProcTriggers.of(e, rule, effect, owner, other, blow)) {
                acted |= cast(e, map, cast, owner, other, nowMs);
            }
        }
        if (acted && rule.event().cooldownMs() > 0) {
            owner.procReadyAt.put(rule.id(), nowMs + rule.event().cooldownMs());
        }
    }

    /** Sword Specialization asks for a sword in the hand that struck, Redoubt for a shield. */
    private static boolean armed(SpellEngine e, Player owner, ProcRules.Rule rule, int hand) {
        if (rule.itemClass() != Player.ITEM_CLASS_WEAPON && rule.itemClass() != Player.ITEM_CLASS_ARMOR) {
            return true;
        }
        boolean shield = rule.itemClass() == Player.ITEM_CLASS_ARMOR;
        Item item = owner.usable(shield || hand == Unit.OFF_ATTACK ? Player.EQUIPMENT_SLOT_OFFHAND
                : hand == Unit.RANGED_ATTACK ? Player.EQUIPMENT_SLOT_RANGED : Player.EQUIPMENT_SLOT_MAINHAND);
        ItemTemplate t = item == null || e.objectMgr() == null ? null : e.objectMgr().item(item.entry);
        return t != null && t.itemClass == rule.itemClass() && (1 << t.subClass & rule.subClasses()) != 0;
    }

    private static boolean lucky(SpellEngine e, ProcRules.Rule rule, Player owner, int hand, boolean strikes) {
        ProcRules.Event event = rule.event();
        float chance = event.chance() > 0 ? event.chance() : rule.chance();
        if (strikes && event.perMinute() > 0) {
            chance = owner.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME + hand) * event.perMinute() * PPM_TO_PERCENT;
        }
        return chance >= CERTAIN || e.missRoll.getAsDouble() * 100 < chance;
    }

    private static boolean cast(SpellEngine e, GameMap map, ProcTriggers.Cast cast, Player owner, Unit other,
            long nowMs) {
        SpellInfo sp = e.info(cast.spell());
        if (sp == null || modifies(e, sp) || owner.extraAttacks() > 0 && ChanceOnHit.givesAttacks(e, sp)) {
            return false;
        }
        Unit target = cast.self() == null ? target(e, sp, owner, other) : cast.self() ? owner : other;
        if (target == null || !target.alive()) {
            return false;
        }
        BiConsumer<Integer, byte[]> send = owner.session == null ? (op, payload) -> { } : owner.session::send;
        e.rules.enchants.land(e, owner, map, target, TriggeredSpells.worth(sp, cast.value()), nowMs, send);
        return true;
    }

    /** What helps lands on the owner, or on the one it healed; what harms never lands on a friend. */
    private static Unit target(SpellEngine e, SpellInfo sp, Player owner, Unit other) {
        boolean friend = e.rules.friendly(owner, other);
        if (WeaponEnchants.helps(e, sp.id())) {
            return friend ? other : owner;
        }
        return friend ? null : other;
    }

    /**
     * Clearcasting and the like change one coming spell. Which spells they cover, and that the first one ends them, is
     * not known here, so they would make every spell free for as long as they last.
     */
    private static boolean modifies(SpellEngine e, SpellInfo sp) {
        List<SpellInfo> extras = e.extraEffectsOf(sp.id());
        return modifies(sp) || extras != null && extras.stream().anyMatch(Procs::modifies);
    }

    private static boolean modifies(SpellInfo sp) {
        return sp.aura() == SpellModifiers.SPELLMOD_FLAT || sp.aura() == SpellModifiers.SPELLMOD_PCT;
    }

    /** Its last charge is spent or its time is up; the next tick takes it away. */
    private static boolean over(Unit.Aura aura, long nowMs) {
        return aura.expireAtMs() > 0 && aura.expireAtMs() <= nowMs;
    }

    /** Flurry ends after three swings, Lightning Shield after three blows. */
    private void spend(SpellEngine e, Blow blow, Unit owner, int flags, long nowMs) {
        SpellRules.Row spell = blow.spell() == null ? null : e.rules.of(blow.spell().id());
        for (int i = 0; i < owner.auras.size(); i++) {
            Unit.Aura aura = owner.auras.get(i);
            ProcRules.Rule rule = rules.spent(aura.spellId());
            if (rule == null || over(aura, nowMs) || blow.second() || blow.spell() != null && blow.spell().id() == rule.id()
                    || owner.procReadyAt.getOrDefault(rule.id(), 0L) > nowMs
                    || !ProcRules.answers(rule, 0, blow, flags, spell)) {
                continue;
            }
            Unit.Charges left = owner.charges.get(rule.id());
            int before = left == null || left.expireAtMs() != aura.expireAtMs() ? rule.charges() : left.count();
            owner.charges.put(rule.id(), new Unit.Charges(aura.expireAtMs(), before - 1));
            if (before <= 1) {
                owner.charges.remove(rule.id());
                owner.auras.set(i, new Unit.Aura(aura.spellId(), aura.durationMs(), aura.stacks(), aura.mechanic(),
                        Math.max(1, nowMs), aura.amplitudeMs(), aura.nextTickAtMs(), aura.casterGuid()));
            }
        }
    }
}
