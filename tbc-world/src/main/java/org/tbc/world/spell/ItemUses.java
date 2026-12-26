package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.spell.SpellEngine.SpellInfo;

import java.util.Map;
import java.util.Set;

/** "Use:" lines of items that only name a script, from CMaNGOS Spell::EffectDummy; and what an Alchemist's Stone adds. */
public final class ItemUses {
    private static final int LIFEGIVING_GEM = 23725;
    private static final int GIFT_OF_LIFE = 23782;
    private static final int NIGH_INVULNERABILITY = 30458;
    private static final int INVULNERABLE = 30456;
    private static final int VULNERABLE = 30457;
    private static final int INVULNERABLE_PERCENT = 86;
    private static final int ROCKET_BOOTS = 51582;
    private static final int ROCKET_BOOTS_ENGAGED = 30452;
    private static final int PRAYERBOOK = 37877;
    /** By class: druid, paladin, priest and shaman. */
    private static final Map<Integer, Integer> PRAYERS = Map.of(11, 37878, 2, 37879, 5, 37880, 7, 37881);
    private static final int SIX_DEMON_BAG = 14537;
    private static final int FIREBALL = 15662;
    private static final int FROSTBOLT = 11538;
    private static final int CHAIN_LIGHTNING = 21179;
    private static final int ENVELOPING_WINDS = 25189;
    private static final int FELHOUND = 14642;
    private static final int POLYMORPH = 14621;
    private static final Set<Integer> IDS = Set.of(LIFEGIVING_GEM, NIGH_INVULNERABILITY, ROCKET_BOOTS, PRAYERBOOK,
            SIX_DEMON_BAG);

    private static final int POTION = 13;
    private static final int ALCHEMISTS_STONE = 17619;
    private static final float STONE = 1.4f;

    private ItemUses() {
    }

    static boolean handles(int spell) {
        return IDS.contains(spell);
    }

    static void run(SpellEngine e, Player p, Unit target, int id, long nowMs, CastWire wire) {
        double roll = id == SIX_DEMON_BAG || id == NIGH_INVULNERABILITY ? e.missRoll.getAsDouble() * 100 : 0;
        switch (id) {
            case LIFEGIVING_GEM -> cast(e, p, p, GIFT_OF_LIFE, nowMs, wire);
            case ROCKET_BOOTS -> cast(e, p, p, ROCKET_BOOTS_ENGAGED, nowMs, wire);
            case NIGH_INVULNERABILITY ->
                    cast(e, p, p, roll < INVULNERABLE_PERCENT ? INVULNERABLE : VULNERABLE, nowMs, wire);
            case PRAYERBOOK -> {
                Player blessed = ThreatModifiers.characterOf(target);
                cast(e, p, target, blessed == null ? 0 : PRAYERS.getOrDefault(blessed.clazz, 0), nowMs, wire);
            }
            default -> {
                int demon = roll < 25 ? FIREBALL : roll < 50 ? FROSTBOLT : roll < 70 ? CHAIN_LIGHTNING
                        : roll < 85 ? ENVELOPING_WINDS : roll < 90 ? FELHOUND : POLYMORPH;
                cast(e, p, demon == FELHOUND || roll >= 97 ? p : target, demon, nowMs, wire);
            }
        }
    }

    private static void cast(SpellEngine e, Player p, Unit target, int spell, long nowMs, CastWire wire) {
        SpellInfo sp = e.info(spell);
        if (sp != null && target != null && target.alive()) {
            e.rules.enchants.spread(e, p, e.effectMap, target, sp, nowMs, wire::toSet);
        }
    }

    /** Healing and mana potions do more for who wears an Alchemist's Stone. */
    public static int potion(SpellEngine e, Unit drinker, SpellInfo sp, int amount) {
        Player p = drinker == null ? null : ThreatModifiers.characterOf(drinker);
        return p != null && e.rules.of(sp.id()).family() == POTION && p.gear.spells.contains(ALCHEMISTS_STONE)
                ? (int) (amount * STONE) : amount;
    }
}
