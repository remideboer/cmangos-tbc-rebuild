package org.tbc.world.spell;

import org.tbc.world.combat.MeleeTable;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Creature;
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
 * Specialization and most trinkets, and the auras of an enemy that do, such as Thrash. Control flow from CMaNGOS
 * Unit::ProcDamageAndSpell.
 *
 * <p>Changes when: it changes on which moments of a fight auras answer, or in which order. What one aura does is in
 * {@link DummyProcs}, {@link ItemProcs} or {@link ProcTriggers}.
 * <p>Works with: {@link ProcRules} (whether an aura answers), {@link ProcTriggers} and {@link DummyProcs} (with what),
 * {@link SpellMods} (chance and charges), {@link MeleeAbility} and {@code AutoShot} (blows that call it).
 */
public final class Procs {
    private static final float PPM_TO_PERCENT = 1 / 600f;
    private static final int CERTAIN = 100;

    /**
     * What happened. {@code spell} is null for a swing. {@code amount} is the damage or healing done, {@code gained}
     * the healing that was still missing, {@code hand} the weapon that struck. {@code second}: another spell caused it, not the player.
     */
    public record Blow(Unit from, Unit to, SpellInfo spell, int deals, int takes, int ex, int amount, int gained,
                       int hand, boolean second) {
    }

    private final ProcRules rules;
    /** What a proc does sets off no other. */
    private boolean busy;
    private final List<Blow> ticks = new java.util.ArrayList<>();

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
            case IMMUNE -> ProcRules.IMMUNE;
            case CRIT -> ProcRules.CRIT;
            case BLOCK -> ProcRules.BLOCK | (r.damage() > 0 ? ProcRules.HIT : 0);
            default -> ProcRules.HIT;
        };
        return new Blow(from, to, spell, deals, takes, ex | (r.absorbed() > 0 ? ProcRules.ABSORB : 0), r.damage(), 0,
                offhand ? Unit.OFF_ATTACK : Unit.BASE_ATTACK, false);
    }

    /** One of the others whom a swing with {@code sp} reaches, such as Cleave. */
    static Blow cleft(SpellEngine e, Unit from, Unit to, SpellInfo sp, MeleeAbility.Hit hit) {
        Blow blow = strike(e, from, to, sp, hit, false);
        return new Blow(from, to, sp, blow.deals() | ProcRules.DEAL_SWING, blow.takes() | ProcRules.TAKE_SWING,
                blow.ex(), blow.amount(), 0, blow.hand(), false);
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
            case SpellEngine.SPELL_MISS_RESIST -> ProcRules.RESIST;
            default -> ProcRules.MISS;
        };
        boolean offhand = MeleeAbility.offhand(e, sp);
        boolean melee = (cause.harms() & ProcRules.DEAL_ABILITY) != 0;
        return new Blow(from, to, sp,
                cause.harms() | (!melee ? 0 : offhand ? ProcRules.OFF_HAND : ProcRules.MAIN_HAND),
                cause.harmed() | (hit.damage() > 0 ? ProcRules.TAKE_ANY_DAMAGE : 0),
                ex | (hit.blocked() > 0 ? ProcRules.BLOCK : 0) | (hit.absorbed() > 0 ? ProcRules.ABSORB : 0),
                hit.damage(), 0, melee ? offhand ? Unit.OFF_ATTACK : Unit.BASE_ATTACK : Unit.RANGED_ATTACK,
                second && !cause.notAProc());
    }

    /** A spell that hurts, or does something else to an enemy when {@code damage} is 0. */
    public static Blow harm(SpellEngine e, Unit from, Unit to, SpellInfo sp, int damage, int absorbed, boolean crit,
            boolean second) {
        ProcRules.Cause cause = e.rules.procRules.cause(e, sp.id());
        return new Blow(from, to, sp, cause.harms(), cause.harmed() | (damage > 0 ? ProcRules.TAKE_ANY_DAMAGE : 0),
                (crit ? ProcRules.CRIT : ProcRules.HIT) | (absorbed > 0 ? ProcRules.ABSORB : 0), damage,
                0, Unit.BASE_ATTACK, second && !cause.notAProc());
    }

    /** {@code gained}: {@code healed} without the part that was too much. */
    public static Blow help(SpellEngine e, Unit from, Unit to, SpellInfo sp, int healed, int gained, boolean crit,
            boolean second) {
        ProcRules.Cause cause = e.rules.procRules.cause(e, sp.id());
        return new Blow(from, to, sp, cause.helps(), cause.helped(), crit ? ProcRules.CRIT : ProcRules.HIT,
                healed, gained, Unit.BASE_ATTACK, second && !cause.notAProc());
    }

    /** A tick of damage. It answers once all auras of {@code to} have ticked, see {@link #fireTicks}. */
    void ticked(Unit from, Unit to, SpellInfo sp, int damage, int absorbed) {
        ticks.add(new Blow(from, to, sp, ProcRules.DEAL_PERIODIC,
                ProcRules.TAKE_PERIODIC | (damage > 0 ? ProcRules.TAKE_ANY_DAMAGE : 0),
                ProcRules.HIT | (absorbed > 0 ? ProcRules.ABSORB : 0), damage, 0, Unit.BASE_ATTACK, false));
    }

    void healingTicked(Unit from, Unit to, SpellInfo sp, int healed, int gained) {
        ticks.add(new Blow(from, to, sp, ProcRules.DEAL_PERIODIC, ProcRules.TAKE_PERIODIC,
                ProcRules.HIT | ProcRules.HEALING_TICK, healed, gained, Unit.BASE_ATTACK, false));
    }

    public void fireTicks(SpellEngine e, GameMap map, long nowMs) {
        List<Blow> now = List.copyOf(ticks);
        ticks.clear();
        now.forEach(blow -> fire(e, map, blow, nowMs));
    }

    public static Blow kill(Player killer, Unit dead) {
        return new Blow(killer, dead, null, ProcRules.KILL, 0, 0, 0, 0, Unit.BASE_ATTACK, false);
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
                VampiricBonds.answer(e, map, blow, nowMs);
                JudgementAuras.answer(e, map, blow, nowMs);
                HuntersMarks.answer(e, blow);
                e.rules.watchers.shielded(e, map, blow, nowMs);
            }
        } finally {
            busy = false;
        }
    }

    private void side(SpellEngine e, GameMap map, Blow blow, Unit owner, Unit other, int flags, long nowMs) {
        if (flags == 0) {
            return;
        }
        Player character = character(owner);
        List<ProcRules.Rule> held = (character != null || enemy(owner)) && owner.alive()
                ? held(owner, character, nowMs) : List.of();
        spend(e, map, blow, owner, flags, nowMs);
        for (ProcRules.Rule rule : held) {
            answer(e, map, blow, rule, owner, other, flags, nowMs);
        }
    }

    /** Whose talents and items answer: the player, or the character that a companion stands for. A totem has none. */
    static Player character(Unit unit) {
        return unit instanceof org.tbc.world.entity.Creature c && c.totemOf != null ? null : ThreatModifiers.characterOf(unit);
    }

    /** A creature of the world: only its auras answer. */
    static boolean enemy(Unit unit) {
        return unit instanceof Creature c && !c.playerControlledPet && !c.totem;
    }

    /** Auras first, then the best rank of each talent, then the worn items; the same item twice counts twice. */
    private List<ProcRules.Rule> held(Unit owner, Player character, long nowMs) {
        List<ProcRules.Rule> all = new java.util.ArrayList<>();
        Set<Integer> worn = new HashSet<>();
        for (Unit.Aura aura : owner.auras) {
            ProcRules.Rule rule = rules.of(aura.spellId());
            if (rule != null && !over(aura, nowMs) && !SpellMeleeProcs.isSealOfRighteousness(rule.id()) && worn.add(rule.id())) {
                all.add(rule);
            }
        }
        if (character == null) {
            all.removeIf(rule -> DummyProcs.handles(rule.id()));
            return all;
        }
        Map<String, ProcRules.Rule> talents = new java.util.TreeMap<>();
        for (int spell : character.spells) {
            ProcRules.Rule rule = rules.of(spell);
            if (rule != null && rule.passive() && !worn.contains(spell)) {
                talents.merge(rule.line(), rule, (a, b) -> a.rank() > b.rank() ? a : b);
            }
        }
        all.addAll(talents.values());
        for (int spell : character.gear.spells) {
            if (rules.of(spell) != null) {
                all.add(rules.of(spell));
            }
        }
        return all;
    }

    private void answer(SpellEngine e, GameMap map, Blow blow, ProcRules.Rule rule, Unit owner, Unit other,
            int flags, long nowMs) {
        boolean strikes = owner == blow.from();
        if (blow.second() && !rule.answersProcs() || blow.spell() != null && blow.spell().id() == rule.id()
                || owner.procReadyAt.getOrDefault(rule.id(), 0L) > nowMs
                || (strikes || rule.passive())
                        && !armed(e, character(owner), rule, strikes ? blow.hand() : Unit.BASE_ATTACK)) {
            return;
        }
        SpellRules.Row spell = blow.spell() == null ? null : e.rules.of(blow.spell().id());
        List<Integer> set = new java.util.ArrayList<>();
        for (int i = 0; i < rule.effects().size(); i++) {
            if ((rule.effects().get(i).casts() || rule.effects().get(i).hurts() || i == 0 && DummyProcs.handles(rule.id()))
                    && ProcRules.answers(rule, i, blow, flags, spell)) {
                set.add(i);
            }
        }
        if (set.isEmpty() || !lucky(e, rule, owner, blow.hand(), strikes)) {
            return;
        }
        boolean acted = false;
        for (int index : set) {
            ProcRules.Effect effect = rule.effects().get(index);
            if (effect.hurts()) {
                acted |= ProcDamage.strike(e, map, rule, index, owner, other);
                continue;
            }
            for (ProcTriggers.Cast cast : DummyProcs.handles(rule.id())
                    ? DummyProcs.of(e, map, rule, owner, other, blow)
                    : ProcTriggers.of(e, rule, effect, owner, other, blow)) {
                acted |= cast(e, map, cast, owner, other, nowMs);
            }
        }
        boolean pays = DummyProcs.countsItself(rule.id()) ? DummyProcs.pays(rule.id(), blow)
                : rules.spent(rule.id()) != null && !rule.certain();
        if (acted && pays) {
            for (int i = 0; i < owner.auras.size(); i++) {
                if (owner.auras.get(i).spellId() == rule.id()) {
                    spendCharge(owner, i, rule.charges(), nowMs);
                }
            }
        }
        if (acted && rule.event().cooldownMs() > 0) {
            owner.procReadyAt.put(rule.id(), nowMs + rule.event().cooldownMs());
        }
    }

    /** Sword Specialization asks for a sword in the hand that struck, Redoubt for a shield. */
    private static boolean armed(SpellEngine e, Player owner, ProcRules.Rule rule, int hand) {
        if (owner == null || rule.itemClass() != Player.ITEM_CLASS_WEAPON && rule.itemClass() != Player.ITEM_CLASS_ARMOR) {
            return true;
        }
        boolean shield = rule.itemClass() == Player.ITEM_CLASS_ARMOR;
        Item item = owner.usable(shield || hand == Unit.OFF_ATTACK ? Player.EQUIPMENT_SLOT_OFFHAND
                : hand == Unit.RANGED_ATTACK ? Player.EQUIPMENT_SLOT_RANGED : Player.EQUIPMENT_SLOT_MAINHAND);
        ItemTemplate t = item == null || e.objectMgr() == null ? null : e.objectMgr().item(item.entry);
        return t != null && t.itemClass == rule.itemClass() && (1 << t.subClass & rule.subClasses()) != 0;
    }

    private static boolean lucky(SpellEngine e, ProcRules.Rule rule, Unit owner, int hand, boolean strikes) {
        ProcRules.Event event = rule.event();
        float chance = rule.odds();
        if (strikes && event.perMinute() > 0) {
            chance = owner.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME + hand) * event.perMinute() * PPM_TO_PERCENT;
        }
        chance = (float) SpellMods.apply(owner, rule.id(), SpellModifiers.SPELLMOD_CHANCE_OF_SUCCESS, chance);
        return chance >= CERTAIN || e.missRoll.getAsDouble() * 100 < chance;
    }

    static boolean cast(SpellEngine e, GameMap map, ProcTriggers.Cast cast, Unit owner, Unit other,
            long nowMs) {
        SpellInfo sp = e.info(cast.spell());
        if (sp == null || owner.extraAttacks() > 0 && ChanceOnHit.givesAttacks(e, sp)) {
            return false;
        }
        Unit target = cast.at() != null ? cast.at() : cast.self() == null ? target(e, sp, owner, other) : cast.self() ? owner : other;
        if (target == null || !target.alive()) {
            return false;
        }
        if (enemy(owner)) {
            e.rules.scripts.answer(map, (Creature) owner, target, sp.id());
            return true;
        }
        int before = target.health();
        SpellInfo worth = TriggeredSpells.worth(sp, cast.value());
        if (cast.at() != null) {
            e.rules.enchants.land(e, owner, map, target, worth, nowMs, wire(owner));
        } else {
            e.rules.enchants.spread(e, owner, map, target, worth, nowMs, wire(owner));
        }
        if (sp.id() == DummyProcs.SEAL_OF_BLOOD) {
            Judgement.recoil(e, owner, DummyProcs.SEAL_OF_BLOOD_COSTS,
                    (before - target.health()) * DummyProcs.SEAL_OF_BLOOD_PERCENT / 100, map, nowMs);
        }
        if (cast.at() instanceof org.tbc.world.entity.Creature c && !e.rules.friendly(owner, c)) {
            // Who struck the blow only follows up on the one it was aimed at.
            e.rules.scripts.struck(owner, c, before, sp.id());
        }
        return true;
    }

    /** Without a client of its own, as a companion, only those who see it hear of it. */
    static BiConsumer<Integer, byte[]> wire(Unit owner) {
        return owner instanceof Player p && p.session != null ? p.session::send : (op, payload) -> { };
    }

    /** What helps lands on the owner, or on the one it healed; what harms never lands on a friend. */
    private static Unit target(SpellEngine e, SpellInfo sp, Unit owner, Unit other) {
        boolean friend = e.rules.friendly(owner, other);
        if (WeaponEnchants.helps(e, sp.id())) {
            return friend ? other : owner;
        }
        return friend ? null : other;
    }

    /** Its last charge is spent or its time is up; the next tick takes it away. */
    static boolean over(Unit.Aura aura, long nowMs) {
        return aura.expireAtMs() > 0 && aura.expireAtMs() <= nowMs;
    }

    /** Flurry ends after three swings, Lightning Shield after three blows. */
    private void spend(SpellEngine e, GameMap map, Blow blow, Unit owner, int flags, long nowMs) {
        SpellRules.Row spell = blow.spell() == null ? null : e.rules.of(blow.spell().id());
        Unit.Aura shield = null;
        for (int i = 0; i < owner.auras.size(); i++) {
            Unit.Aura aura = owner.auras.get(i);
            ProcRules.Rule rule = rules.spent(aura.spellId());
            if (rule == null || over(aura, nowMs) || blow.second() || blow.spell() != null && blow.spell().id() == rule.id()
                    || owner.procReadyAt.getOrDefault(rule.id(), 0L) > nowMs
                    || !spends(e, rule, blow, flags, spell)) {
                continue;
            }
            spendCharge(owner, i, rule.charges(), nowMs);
            if (EarthShields.is(rule.id())) {
                owner.procReadyAt.put(rule.id(), nowMs + rule.event().cooldownMs());
                shield = aura;
            }
        }
        if (shield != null) {
            EarthShields.heal(e, map, owner, shield, nowMs);
        }
    }

    /** HandleMechanicImmuneResistanceAuraProc: Fear Ward goes by the fear it stopped, not by any other spell. */
    private boolean spends(SpellEngine e, ProcRules.Rule rule, Blow blow, int flags, SpellRules.Row spell) {
        if (Reflection.sendsBack(e, rule.id()) || DummyProcs.countsItself(rule.id())) {
            // It counts what it sends back, see Reflection, or what it answered.
            return false;
        }
        if (!rule.certain() && rules.of(rule.id()) != null) {
            // Only a blow that it answers costs a charge.
            return false;
        }
        SpellInfo first = e.info(rule.id());
        if (first == null || first.aura() != AuraEngine.SPELL_AURA_MECHANIC_IMMUNITY) {
            return ProcRules.answers(rule, 0, blow, flags, spell);
        }
        return blow.spell() != null && (flags & rule.when()) != 0
                && e.rules.immunity.mechanicOf(blow.spell().id()) == first.misc();
    }

    private static int left(Unit owner, Unit.Aura aura, int full) {
        Unit.Charges left = owner.charges.get(aura.spellId());
        return left == null || left.expireAtMs() != aura.expireAtMs()
                ? SpellMods.apply(owner, aura.spellId(), SpellModifiers.SPELLMOD_CHARGES, full) : left.count();
    }

    /** SpellAuraHolder::UpdateAuraApplication: the icon of Inner Fire or Lightning Shield counts down its charges. */
    static void showCharges(SpellEngine e, Unit owner, int spell) {
        ProcRules.Rule rule = e.rules.procRules.spent(spell);
        int full = rule != null ? rule.charges() : e.rules.mods.charges(spell);
        if (full == 0) {
            return;
        }
        for (Unit.Aura aura : owner.auras) {
            if (aura.spellId() == spell) {
                AuraSlots.setApplications(owner, spell, left(owner, aura, full));
            }
        }
    }

    /** The spell is cast anew. */
    static void recharge(SpellEngine e, Unit owner, int spell) {
        owner.charges.remove(spell);
        showCharges(e, owner, spell);
    }

    /** One charge of the aura at place {@code at}, which began with {@code full}. */
    static void spendCharge(Unit owner, int at, int full, long nowMs) {
        Unit.Aura aura = owner.auras.get(at);
        int before = left(owner, aura, full);
        owner.charges.put(aura.spellId(), new Unit.Charges(aura.expireAtMs(), before - 1));
        AuraSlots.setApplications(owner, aura.spellId(), before - 1);
        owner.chargesStale = true;
        if (before <= 1) {
            owner.charges.remove(aura.spellId());
            owner.auras.set(at, new Unit.Aura(aura.spellId(), aura.durationMs(), aura.stacks(), aura.mechanic(),
                    Math.max(1, nowMs), aura.amplitudeMs(), aura.nextTickAtMs(), aura.casterGuid()));
        }
    }
}
