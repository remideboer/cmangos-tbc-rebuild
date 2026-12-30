package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.classless.CasterArmorPolicy;
import org.tbc.world.combat.RangedGear;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.spell.SpellEngine.SpellInfo;
import org.tbc.world.training.FreeEquipment;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;

/**
 * The shots and throws of a player: what they need, what they use up, and Steady Shot.
 *
 * <p>Changes when: a shot needs, costs or does something else.
 * <p>Works with: {@link MeleeAbility} (rolls and adds it up), {@link RangedGear} (weapon and ammunition),
 * {@link WandShot} (the shot of a wand), {@link SpellRules} (asks it at a cast).
 */
public final class Shots {
    private static final Logger log = LoggerFactory.getLogger(Shots.class);
    private static final int FAMILY_HUNTER = 9;
    private static final long FLAG_STEADY_SHOT = 0x100000000L;

    private final Set<Integer> dazes = new HashSet<>();

    /** What one shot of an enemy does, from creature_template. */
    public record Bow(float min, float max) {
    }

    private final Map<Integer, Bow> bows = new HashMap<>();

    public void putBow(int creatureEntry, Bow bow) {
        bows.put(creatureEntry, bow);
    }

    /** Null for a creature without ranged damage of its own. */
    Bow bowOf(int creatureEntry) {
        return bows.get(creatureEntry);
    }

    /** A slow that Steady Shot and Heroic Strike count as Dazed. */
    public void putDaze(int spellId) {
        dazes.add(spellId);
    }

    void load(Connection c) {
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT Id FROM spell_template WHERE SpellIconID = 15 AND Dispel = 0 AND "
                     + AuraEngine.SPELL_AURA_MOD_DECREASE_SPEED
                     + " IN (EffectApplyAuraName1, EffectApplyAuraName2, EffectApplyAuraName3)")) {
            while (rs.next()) {
                putDaze(rs.getInt(1));
            }
        } catch (Exception e) {
            log.warn("spell_template daze effects not loaded, Steady Shot never gets its bonus: {}", e.getMessage());
        }
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT Entry, MinRangedDmg, MaxRangedDmg FROM creature_template "
                     + "WHERE MaxRangedDmg > 0")) {
            while (rs.next()) {
                putBow(rs.getInt(1), new Bow(rs.getFloat(2), Math.max(rs.getFloat(2), rs.getFloat(3))));
            }
        } catch (Exception e) {
            log.warn("creature_template ranged damage not loaded, enemies shoot as hard as they hit: {}", e.getMessage());
        }
    }

    /** Spell::CheckCast asks for a weapon and ammunition only for the plain weapon shots. */
    int castError(SpellEngine e, Player caster, SpellInfo sp) {
        boolean plain = sp.effect() == SpellEngine.EFFECT_WEAPON_DAMAGE
                || sp.effect() == SpellEngine.EFFECT_WEAPON_DAMAGE_NOSCHOOL;
        return plain && (fromRangedSlot(e, sp) || sp.id() == WandShot.SPELL_ID) ? RangedGear.castError(e.objectMgr(), caster, sp.id() == WandShot.SPELL_ID) : 0;
    }

    /** Unit::SetCurrentCastedSpell: a cast ends the wand, but Auto Shot goes on after it. */
    void interruptWand(SpellEngine e, Player caster, BiConsumer<Integer, byte[]> send) {
        if (e.hasAutoRepeat(caster.guid) && caster.repeat.spell() == WandShot.SPELL_ID) {
            e.interruptAutoRepeat(caster.guid);
            send.accept(Opcodes.SMSG_CANCEL_AUTO_REPEAT, new byte[0]);
        }
    }

    /** The projectile the client has to draw. */
    void aim(SpellEngine e, Player caster, SpellInfo sp, SpellCastTargets targets) {
        if (fromRangedSlot(e, sp)) {
            targets.ammo = RangedGear.ammoVisual(e.objectMgr(), caster);
        }
    }

    /** Spell::TakeAmmo. */
    void spend(SpellEngine e, Player caster, SpellInfo sp, BiConsumer<Integer, byte[]> send) {
        if (fromRangedSlot(e, sp)) {
            RangedGear.spend(e.objectMgr(), caster, send);
        }
    }

    private static boolean fromRangedSlot(SpellEngine e, SpellInfo sp) {
        return e.rules.traits.ranged(sp.id()) && e.rules.traits.usesRangedSlot(sp.id());
    }

    /** EffectSchoolDMG: Steady Shot adds the weapon without ammunition, and more against a dazed target. */
    int steady(SpellEngine e, Unit caster, Unit target, SpellInfo sp) {
        SpellRules.Row row = e.rules.of(sp.id());
        if (row.family() != FAMILY_HUNTER || (row.familyFlags() & FLAG_STEADY_SHOT) == 0) {
            return 0;
        }
        int bonus = caster instanceof Player player ? player.ranged.averagedWeapon(e.missRoll.getAsDouble()) : 0;
        List<SpellInfo> extras = e.extraEffectsOf(sp.id());
        if (extras != null && dazed(target)) {
            // The second effect carries the amount of the tooltip.
            bonus += extras.stream().mapToInt(extra -> (extra.minDmg() + extra.maxDmg()) / 2).sum();
        }
        return bonus;
    }

    boolean dazed(Unit target) {
        return target.auras.stream().anyMatch(aura -> dazes.contains(aura.spellId()));
    }

    /** A shot of a magic school falls under the armor rule of the Hero, as a spell does. */
    int scaled(SpellEngine e, Unit caster, SpellInfo sp, int amount) {
        return caster instanceof Player player && e.rules.traits.ranged(sp.id())
                ? FreeEquipment.spell(player, sp, CasterArmorPolicy.scaleCasterAmount(player, amount, sp, e.objectMgr()))
                : amount;
    }
}
