package org.tbc.world.spell;

import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.effects.ItemEffects;

import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * What a shaman puts on a weapon: Windfury Weapon and Flametongue Weapon (Unit::HandleDummyAuraProc,
 * Spell::EffectDummy) and Rockbiter Weapon (RockbiterWeaponSelector). Frostbrand Weapon is an ordinary enchant with a
 * spell.
 *
 * <p>Changes when: one of these enchants works in another way.
 * <p>Works with: {@link WeaponEnchants} (asks it for weapons with such an enchant), {@link TriggeredSpells} (what a
 * hit is worth), {@link ClassTalents} (talents for them), {@link DummySpells} (casts Rockbiter).
 */
final class ShamanWeapons {
    /** The windfury enchants of the shaman, with the spell that says how much attack power each rank adds. */
    private static final Map<Integer, Integer> WINDFURY = Map.of(283, 33757, 284, 33756, 525, 33755, 1669, 33754,
            2636, 33727);
    private static final int WINDFURY_CHANCE = 20;
    private static final int WINDFURY_REST_MS = 3_000;
    private static final int WINDFURY_BLOWS = 2;
    private static final int WINDFURY_MAINHAND = 25504;
    private static final int WINDFURY_OFFHAND = 33750;
    /** The set bonus Increased Windfury Weapon. */
    private static final int MORE_WINDFURY = 34244;
    private static final int FAMILY_SHAMAN = 11;
    private static final long FLAMETONGUE_WEAPON = 0x200000L;
    private static final long FLAMETONGUE_TOTEM = 0x400000000L;
    private static final long WINDFURY_TOTEM = 0x200000000L;
    /** Best rank first. */
    private static final List<Integer> IMPROVED_TOTEMS = List.of(29193, 29192);
    private static final int FLAMETONGUE_ATTACK = 10444;
    private static final int FLAMETONGUE_TOTEM_ATTACK = 16368;

    /**
     * The enchant spells of each rank of Rockbiter Weapon, for zero to three points in Elemental Weapons. CMaNGOS gives
     * rank 7 and 9 without the talent an enchant of the talent; the tooltip of those ranks says 40 and 62.
     */
    private static final Map<Integer, int[]> ROCKBITER = Map.of(
            8017, new int[] {36744, 36494, 36495, 36496},
            8018, new int[] {36753, 36750, 36751, 36752},
            8019, new int[] {36757, 36754, 36755, 36756},
            10399, new int[] {36761, 36758, 36759, 36760},
            16314, new int[] {36765, 36762, 36763, 36764},
            16315, new int[] {36769, 36766, 36767, 36768},
            16316, new int[] {36773, 36770, 36771, 36772},
            25479, new int[] {36777, 36774, 36775, 36776},
            25485, new int[] {36502, 36497, 36498, 36499});
    private static final List<Integer> ELEMENTAL_WEAPONS = List.of(16266, 29079, 29080);

    private ShamanWeapons() {
    }

    static boolean rockbiter(int spellId) {
        return ROCKBITER.containsKey(spellId);
    }

    /** Rockbiter Weapon goes on both weapons at once. */
    static void rockbiter(SpellEngine e, Player p, int spellId, long nowMs, CastWire wire) {
        int points = 0;
        for (int i = 0; i < ELEMENTAL_WEAPONS.size(); i++) {
            points = DummySpells.knows(p, ELEMENTAL_WEAPONS.get(i)) ? i + 1 : points;
        }
        SpellInfo enchant = e.catalog.info(ROCKBITER.get(spellId)[points]);
        for (int slot : new int[] {Player.EQUIPMENT_SLOT_MAINHAND, Player.EQUIPMENT_SLOT_OFFHAND}) {
            Item weapon = p.durability.usable(slot);
            if (enchant != null && weapon != null && weapon.itemClass == Player.ITEM_CLASS_WEAPON) {
                ItemEffects.enchantItemTemporary(p, weapon, enchant.misc());
                WeaponEnchants.started(p, weapon, enchant, nowMs, wire == null ? null : wire::own);
            }
        }
    }

    /** A blow with {@code weapon} landed. */
    static void hit(SpellEngine e, Unit p, GameMap map, Unit victim, Item weapon, boolean offhand, long nowMs,
            BiConsumer<Integer, byte[]> send) {
        Integer rank = WINDFURY.get(weapon.tempEnchant);
        if (rank != null) {
            windfury(e, p, map, victim, offhand, rank, nowMs, send);
            return;
        }
        SpellInfo burns = burning(e, weapon);
        if (burns != null && victim.alive()) {
            e.rules.enchants.land(e, p, map, victim, fire(e, p, weapon, burns, FLAMETONGUE_ATTACK), nowMs, send);
        }
    }

    private static void windfury(SpellEngine e, Unit p, GameMap map, Unit victim, boolean offhand, int rank,
            long nowMs, BiConsumer<Integer, byte[]> send) {
        SpellInfo blow = e.catalog.info(offhand ? WINDFURY_OFFHAND : WINDFURY_MAINHAND);
        SpellInfo worth = e.catalog.info(rank);
        if (blow == null || worth == null || p.procReadyAt.getOrDefault(blow.id(), 0L) > nowMs
                || e.missRoll.getAsDouble() * 100 >= WINDFURY_CHANCE) {
            return;
        }
        p.procReadyAt.put(blow.id(), nowMs + WINDFURY_REST_MS);
        int power = SpellMods.value(p, rank, 0, TriggeredSpells.worth(worth))
                + (p.hasAura(MORE_WINDFURY) ? TriggeredSpells.worth(e.catalog.info(MORE_WINDFURY)) : 0);
        int speed = p.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME + (offhand ? 1 : 0));
        SpellInfo strike = TriggeredSpells.exactly(blow, (int) (power / 14f * speed / 1000 / (offhand ? 2 : 1)));
        for (int i = 0; i < WINDFURY_BLOWS && victim.alive(); i++) {
            e.rules.enchants.land(e, p, map, victim, strike, nowMs, send);
        }
    }

    /** The passive spell of Flametongue Weapon on {@code weapon}, or null. */
    private static SpellInfo burning(SpellEngine e, Item weapon) {
        for (int spell : e.rules.enchants.equipSpells(weapon.tempEnchant)) {
            if (is(e, spell, FLAMETONGUE_WEAPON)) {
                return e.catalog.info(spell);
            }
        }
        return null;
    }

    /** Improved Weapon Totems of the {@code shaman}: percent more attack power from Windfury, or damage from Flametongue. */
    static int totemBonus(SpellEngine e, Player shaman, int enchant) {
        return shaman == null ? 0 : ClassTalents.effect(e, shaman, IMPROVED_TOTEMS,
                e.rules.enchants.of(enchant).stream().anyMatch(proc -> is(e, proc.spellId(), FLAMETONGUE_TOTEM)) ? 1 : 0);
    }

    /** The enchant of a Flametongue Totem hits through another spell; {@code sp} itself when it is something else. */
    static SpellInfo blow(SpellEngine e, Unit p, Item weapon, SpellInfo sp) {
        SpellInfo blow = is(e, sp.id(), FLAMETONGUE_TOTEM) ? fire(e, p, weapon, sp, FLAMETONGUE_TOTEM_ATTACK) : sp;
        return weapon.totemBonus == 0 || blow == sp && !is(e, sp.id(), WINDFURY_TOTEM) ? blow
                : TriggeredSpells.exactly(blow, TriggeredSpells.worth(blow) * (100 + weapon.totemBonus) / 100);
    }

    /** A slow weapon burns more: the number of the spell is a hundredth of the damage for each second. */
    private static SpellInfo fire(SpellEngine e, Unit p, Item weapon, SpellInfo by, int with) {
        SpellInfo fire = e.catalog.info(with);
        return fire == null ? by
                : TriggeredSpells.exactly(fire, (int) (e.rules.amount(p, by) * 0.01f * weapon.delay / 1000f));
    }

    private static boolean is(SpellEngine e, int spell, long flag) {
        SpellRules.Row row = e.rules.of(spell);
        return row.family() == FAMILY_SHAMAN && (row.familyFlags() & flag) != 0;
    }
}
