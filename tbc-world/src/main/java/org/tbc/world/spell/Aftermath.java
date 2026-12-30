package org.tbc.world.spell;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.spell.SpellEngine.SpellInfo;
import org.tbc.world.spell.effects.ThreatEffects;

import java.util.List;
import java.util.function.BiConsumer;

/**
 * What a spell of a player or companion does once it has landed and that no effect of its template mentions: OnHit,
 * OnAfterHit and OnEffectExecute of the class scripts of CMaNGOS.
 *
 * <p>Changes when: a class script of this kind is added or corrected.
 * <p>Works with: {@link SpellCastFinish} (calls it after a landing), {@code CompanionBehavior} (the same for a
 * companion), {@link ScriptedAmounts} (spells it recognizes), {@link ComboPoints} (points that come afterwards),
 * {@link OneTarget} (what ends elsewhere).
 */
public final class Aftermath {
    static final int SPELL_FAILED_NOTHING_TO_DISPEL = 0x51;
    static final int SPELL_FAILED_NOT_ON_MOUNTED = 0x9A;

    private static final int MAGE = 3;
    private static final int PRIEST = 6;
    private static final int DRUID = 7;
    private static final int ROGUE = 8;
    private static final int HUNTER = 9;
    private static final long ARCANE_BLAST = 0x20000000L;
    private static final long HEMORRHAGE = 0x2000000L;
    private static final int ARCANE_BLAST_STACK = 36032;
    private static final int CONSUME_MAGIC = 32676;
    private static final int POWER_INFUSION = 10060;
    private static final int ARCANE_POWER = 12042;
    private static final int MISDIRECTION = 34477;
    private static final int MISDIRECTED = 35079;
    private static final int PAIN_SUPPRESSION = 33206;
    private static final int PAIN_SUPPRESSION_THREAT = -5;
    /** The second half of Vanish has the flags of the first. */
    private static final int VANISH_TRIGGERED = 26888;
    /** Raid sets and items that answer one spell of their wearer: what is worn, the spell, and what follows. */
    private static final List<Encore> ENCORES = List.of(
            new Encore(23582, ROGUE, 0x800L, 23583),              // Nightslayer: Vanish heals
            new Encore(37483, HUNTER, 0x80000000000L, 37482),     // Beast Lord: Kill Command, armor ignored
            new Encore(37447, MAGE, 0x10000000000L, 37445));      // Serpent-Coil Braid: a mana gem, spell damage
    /** Best rank first. */
    private static final List<Integer> SUNDER_ARMOR = List.of(25225, 11597, 11596, 8380, 7405, 7386);
    private static final float THREAT_PER_SUNDER = 14f;

    private Aftermath() {
    }

    private record Encore(int worn, int family, long flags, int spell) {
    }

    /** SpellScript::OnCheckCast. 0 when the cast may go on. */
    static int castError(SpellEngine e, Player p, Unit target, int spell) {
        if (spell == CONSUME_MAGIC && ownBuff(e, p) == 0) {
            return SPELL_FAILED_NOTHING_TO_DISPEL;
        }
        if (target == null) {
            return 0;
        }
        if (spell == POWER_INFUSION && target.hasAura(ARCANE_POWER)
                || spell == MISDIRECTION && target.hasAura(MISDIRECTED)) {
            return AuraStacking.SPELL_FAILED_AURA_BOUNCED;
        }
        return spell == MISDIRECTION && target instanceof Player t && t.mounted ? SPELL_FAILED_NOT_ON_MOUNTED : 0;
    }

    /** {@code sp} landed on {@code target}. */
    public static void landed(SpellEngine e, Unit caster, GameMap map, Unit target, SpellInfo sp, long nowMs,
            BiConsumer<Integer, byte[]> send) {
        int id = sp.id();
        if (caster instanceof Player p && map != null && id != VANISH_TRIGGERED) {
            ENCORES.stream().filter(x -> p.gear.spells.contains(x.worn) && ScriptedAmounts.is(e, id, x.family, x.flags))
                    .forEach(x -> e.rules.castOnSelf(e, p, map, x.spell, nowMs));
        }
        if (ScriptedAmounts.is(e, id, MAGE, ARCANE_BLAST)) {
            e.rules.enchants.land(e, caster, map, caster, e.info(ARCANE_BLAST_STACK), nowMs, send);
        } else if (ScriptedAmounts.is(e, id, DRUID, ScriptedAmounts.MANGLE_CAT)
                || ScriptedAmounts.is(e, id, ROGUE, HEMORRHAGE)) {
            ComboPoints.add(caster, target, 1);
        } else if (ScriptedAmounts.devastate(id)) {
            sunder(e, caster, map, target, nowMs, send);
        } else if (id == ScriptedAmounts.VESSEL_OF_THE_NAARU) {
            OneTarget.drop(e, caster, ScriptedAmounts.HOLY_ENERGY);
        } else if (id == CONSUME_MAGIC) {
            int buff = ownBuff(e, caster);
            if (buff != 0) {
                OneTarget.drop(e, caster, buff);
            }
        } else if (id == PAIN_SUPPRESSION && map != null) {
            for (Creature c : map.creatures.values()) {
                if (c.threatManager.contains(target.guid)) {
                    ThreatEffects.modifyThreatPercent(target, c, PAIN_SUPPRESSION_THREAT);
                }
            }
        }
    }

    /** Devastate leaves the best Sunder Armor of the warrior, without a roll of its own. */
    private static void sunder(SpellEngine e, Unit caster, GameMap map, Unit target, long nowMs,
            BiConsumer<Integer, byte[]> send) {
        int before = target.auras.stream().filter(a -> SUNDER_ARMOR.contains(a.spellId()))
                .mapToInt(a -> Math.max(1, a.stacks())).max().orElse(0);
        Player warrior = Procs.character(caster);
        SUNDER_ARMOR.stream().filter(warrior.spells::contains).findFirst().map(e::info).ifPresent(best -> {
            e.rules.enchants.certain(e, caster, map, target, best, nowMs, send);
            if (before < ScriptedAmounts.MOST_SUNDERS) {
                e.rules.damageThreat.landed(caster, target, best);
            }
        });
        if (before > 0 && target instanceof Creature c) {
            e.rules.damageThreat.hate.raise(caster, c,
                    THREAT_PER_SUNDER * Math.min(ScriptedAmounts.MOST_SUNDERS, before + 1), true);
        }
    }

    /** A priest spell on {@code priest} that Consume Magic can take, 0 without one. */
    private static int ownBuff(SpellEngine e, Unit priest) {
        return priest.auras.stream().map(Unit.Aura::spellId)
                .filter(id -> e.rules.of(id).family() == PRIEST && e.rules.auraTargets.positive(id)
                        && !e.rules.stacking.passive(id)).findFirst().orElse(0);
    }
}
