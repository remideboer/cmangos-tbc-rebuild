package org.tbc.world.spell;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.spell.SpellEngine.SpellInfo;

import java.util.Map;
import java.util.Set;

/**
 * Items whose spell does nothing by itself: the script behind it picks another spell, by chance, gender, race or
 * place, or takes the creature away. From CMaNGOS Spell::EffectDummy and Spell::EffectScriptEffect.
 *
 * <p>Changes when: an item of this kind is added or corrected.
 * <p>Works with: {@link DummySpells} (its only caller), {@link TriggeredSpells} (casts the spell that was chosen).
 */
final class ItemTricks {
    private static final int EXPEDITION_FLARE = 32027;
    private static final int FUMPING_HEROIC = 39246;

    /** On the one who uses the item. Every entry is as likely as the next. */
    private static final Map<Integer, int[]> ON_SELF = Map.ofEntries(
            Map.entry(8063, new int[] {8064, 8065, 8066, 8067, 8068}),              // Deviate Fish
            Map.entry(8856, new int[] {8854, 8855, 8855, 8855, 8855}),              // Dragonmaw Shinbone
            Map.entry(16589, new int[] {16595, 16593, 16591}),                      // Noggenfogger Elixir
            Map.entry(17271, new int[] {17269, 17270}),                             // Mystic Crystal
            Map.entry(23133, new int[] {13166}),                                    // Gnomish Battle Chicken
            Map.entry(23453, new int[] {23446, 23441, 23441, 23441, 23441, 23441}), // Ultrasafe Transporter
            Map.entry(24930, new int[] {24924, 24925, 24926, 24927}),               // Hallow's End Pumpkin Treat
            Map.entry(26678, new int[] {26668, 26670, 26671, 26672, 26673, 26674, 26675, 26676}), // Bag of Candies
            Map.entry(29200, new int[] {29277, 29278}),                             // Purification Mixture
            Map.entry(EXPEDITION_FLARE, new int[] {32029, 32030}),
            Map.entry(33060, new int[] {33053, 33057, 33059, 33062, 33064}),        // Mr. Pinchy
            Map.entry(39238, new int[] {39241, 39240}),                             // Fumper
            Map.entry(45030, new int[] {45088}),                                    // Shattered Sun Banner
            Map.entry(46203, new int[] {46740, 46739, 46738, 46736}));              // Goblin Weather Machine

    /** On the target of the item. */
    private static final Map<Integer, int[]> ON_TARGET = Map.of(
            8344, new int[] {8345, 8346, 8347},                                     // Gnomish Universal Remote
            30507, new int[] {30501, 30501, 30501, 30501, 30504});                  // Gnomish Poultryizer

    private static final int[] PIRATE = {24708, 24709};
    private static final int[] NINJA = {24711, 24710};
    private static final int[] LEPER_GNOME = {24712, 24713};
    private static final int[] GHOST = {24735, 24736};
    /** Looks, for a man and for a woman. */
    private static final Map<Integer, int[][]> COSTUMES = Map.of(
            8213, new int[][] {{8219, 8220}, {8221, 8222}},                         // Savory Deviate Delight
            24717, new int[][] {PIRATE},
            24718, new int[][] {NINJA},
            24719, new int[][] {LEPER_GNOME},
            24737, new int[][] {GHOST},
            24720, new int[][] {PIRATE, NINJA, LEPER_GNOME, GHOST, {24723, 24723}, {24732, 24732}, {24740, 24740}});

    /** Uther's and Grom's Tribute by race. */
    private static final Map<Integer, Map<Integer, Integer>> TRIBUTES = Map.of(
            24194, Map.of(1, 24105, 3, 24107, 4, 24108, 7, 24106, 11, 24108),
            24195, Map.of(2, 24104, 5, 24103, 6, 24102, 8, 24101, 10, 24101));

    private static final int SHRINK_RAY = 13006;
    private static final int SHRINK = 13003;
    private static final int GROW_ALL = 13004;
    private static final int SHRINK_ALL = 13010;
    private static final int NET_O_MATIC = 13120;
    private static final int NET_ON_SELF = 16566;
    private static final int NET_AND_CHARGE = 13119;
    private static final int NET = 13099;
    private static final int MIND_CONTROL_CAP = 13180;
    private static final int MIND_CONTROL = 13181;
    private static final int SALVAGE_KIT = 42287;
    private static final int MIREFIN_BURROWER = 42289;
    private static final int SALVAGED_LOCKBOX = 42288;
    private static final int HOURGLASS_SAND = 23645;
    private static final int BRONZE_AFFLICTION = 23170;
    private static final int SOCRETHARS_STONE = 35745;
    /** By area: Invasion Point: Overlord and Socrethar's Seat. */
    private static final Map<Integer, Integer> SOCRETHAR_PORTALS = Map.of(3900, 35743, 3742, 35744);
    private static final int ELUNES_CANDLE = 26374;
    private static final int OMEN = 15467;
    private static final int CANDLE = 26636;
    private static final int[] CANDLES_FOR_OMEN = {26622, 26623, 26624, 26625, 26649};
    private static final int PRAYER_BEADS = 39371;
    /** By creature: Anchorite Barada is healed, the spirits around him burn. */
    private static final Map<Integer, Integer> PRAYERS = Map.of(22431, 39322, 22506, 39323, 22507, 39323);
    private static final int OOZE_BUSTER = 42489;
    private static final int ENERGIZED = 42490;
    private static final int OOZE_CHANNEL = 42483;
    private static final int BOOTERANG = 40742;
    private static final int SOUL_MIRROR = 34063;
    private static final int SOUL_SPLIT = 34064;
    private static final int QUIET_SUICIDE = 3617;

    private static final int CAPTURE_WORG_PUP = 15998;
    private static final int CAPTURE_KALIRI = 29435;
    private static final int POLLY_EATS = 9976;
    private static final int POLLY_JR = 9998;
    private static final int CONVERTING_SENTRY = 44997;
    private static final int SENTRY_CREDIT = 45009;
    private static final int LIQUID_FIRE = 32146;
    private static final int SHATARI_TORCH = 39189;
    private static final int FLAMES = 39199;
    private static final int FLAMES_MS = 10_000;
    private static final int THROW_BOMB = 40160;
    private static final int SHIP_BOMB = 45115;
    private static final int[] FUMPED = {39248, 39245, 39247};

    private static final int MAGIC_BROOM = 47977;
    private static final int HORSEMANS_MOUNT = 48025;
    /** By riding skill 75, 150, 225 and 300. */
    private static final Map<Integer, int[]> MOUNTS = Map.of(
            MAGIC_BROOM, new int[] {42680, 42683, 42667, 42668},
            HORSEMANS_MOUNT, new int[] {51621, 48024, 51617, 48023});
    private static final int REINDEER = 25860;

    private static final Set<Integer> OTHERS = Set.of(SHRINK_RAY, NET_O_MATIC, MIND_CONTROL_CAP, SALVAGE_KIT,
            HOURGLASS_SAND, SOCRETHARS_STONE, ELUNES_CANDLE, PRAYER_BEADS, OOZE_BUSTER, BOOTERANG, SOUL_MIRROR,
            CAPTURE_WORG_PUP, CAPTURE_KALIRI, POLLY_EATS, CONVERTING_SENTRY, LIQUID_FIRE, SHATARI_TORCH, THROW_BOMB,
            SHIP_BOMB, FUMPING_HEROIC, REINDEER);

    private ItemTricks() {
    }

    static boolean handles(int spell) {
        return ON_SELF.containsKey(spell) || ON_TARGET.containsKey(spell) || COSTUMES.containsKey(spell)
                || TRIBUTES.containsKey(spell) || MOUNTS.containsKey(spell) || OTHERS.contains(spell);
    }

    static void run(SpellEngine e, Player p, Unit target, SpellInfo sp, long nowMs) {
        int id = sp.id();
        if (id == EXPEDITION_FLARE && sp.effect() != SpellEngine.EFFECT_DUMMY) {
            return;
        }
        if (ON_SELF.containsKey(id)) {
            cast(e, p, p, any(e, ON_SELF.get(id)), nowMs);
        } else if (ON_TARGET.containsKey(id)) {
            cast(e, p, target, any(e, ON_TARGET.get(id)), nowMs);
        } else if (COSTUMES.containsKey(id)) {
            dress(e, p, target, COSTUMES.get(id), nowMs);
        } else if (TRIBUTES.containsKey(id)) {
            cast(e, p, p, TRIBUTES.get(id).getOrDefault(p.race, 0), nowMs);
        } else if (MOUNTS.containsKey(id)) {
            cast(e, p, p, e.rules.mounts.bySkill(e, p, MOUNTS.get(id)), nowMs);
        } else if (target instanceof Creature c) {
            onCreature(e, p, c, sp, nowMs);
        } else {
            onPlayer(e, p, target, id, nowMs);
        }
    }

    private static void onPlayer(SpellEngine e, Player p, Unit target, int id, long nowMs) {
        switch (id) {
            case SHRINK_RAY, NET_O_MATIC, MIND_CONTROL_CAP -> gadget(e, p, target, id, nowMs);
            case SALVAGE_KIT -> cast(e, p, p, roll(e) < 66 ? MIREFIN_BURROWER : SALVAGED_LOCKBOX, nowMs);
            case HOURGLASS_SAND -> AuraRemoval.drop(e, p, BRONZE_AFFLICTION, e.effectSend);
            case SOCRETHARS_STONE -> cast(e, p, p, SOCRETHAR_PORTALS.getOrDefault(p.areaId, 0), nowMs);
            case ELUNES_CANDLE -> cast(e, p, target, CANDLE, nowMs);
            case REINDEER -> {
                int reindeer = e.rules.mounts.reindeer(e, p);
                if (reindeer != 0) {
                    e.rules.mounts.dismount(e, p);
                    cast(e, p, p, reindeer, nowMs);
                }
            }
            default -> {
            }
        }
    }

    private static void onCreature(SpellEngine e, Player p, Creature target, SpellInfo sp, long nowMs) {
        GameMap map = e.effectMap;
        if (map == null || target.corpseRemoved || !map.creatures.containsKey(target.guid)) {
            return;
        }
        switch (sp.id()) {
            case SHRINK_RAY, NET_O_MATIC, MIND_CONTROL_CAP -> gadget(e, p, target, sp.id(), nowMs);
            case ELUNES_CANDLE -> cast(e, p, target, target.entry == OMEN ? any(e, CANDLES_FOR_OMEN) : CANDLE, nowMs);
            case PRAYER_BEADS -> cast(e, p, target, PRAYERS.getOrDefault(target.entry, 0), nowMs);
            case OOZE_BUSTER -> {
                if (p.auras.stream().anyMatch(a -> a.spellId() == ENERGIZED)) {
                    cast(e, p, target, OOZE_CHANNEL, nowMs);
                }
            }
            case BOOTERANG -> {
                if (sp.effect() == SpellEngine.EFFECT_SCRIPT) {
                    e.rules.scripts.answer(map, target, p, TriggeredSpells.worth(sp));
                }
            }
            case SOUL_MIRROR -> {
                e.rules.scripts.answer(map, target, target, SOUL_SPLIT);
                e.rules.scripts.answer(map, target, target, QUIET_SUICIDE);
            }
            default -> takeAway(e, map, p, target, sp.id(), nowMs);
        }
    }

    /** The creature burns, is caught or blows up, and is gone afterwards. */
    private static void takeAway(SpellEngine e, GameMap map, Player p, Creature target, int id, long nowMs) {
        switch (id) {
            case CAPTURE_WORG_PUP, CAPTURE_KALIRI, SHIP_BOMB -> e.rules.scripts.despawn(map, target, 0);
            case POLLY_EATS -> {
                e.rules.scripts.answer(map, target, target, POLLY_JR);
                e.rules.scripts.despawn(map, target, 100);
            }
            case CONVERTING_SENTRY -> {
                e.rules.scripts.despawn(map, target, 0);
                cast(e, p, p, SENTRY_CREDIT, nowMs);
            }
            case LIQUID_FIRE, THROW_BOMB -> {
                e.rules.scripts.questKill(p, target.entry);
                e.rules.scripts.despawn(map, target, 0);
            }
            case SHATARI_TORCH -> {
                if (target.auras.stream().noneMatch(a -> a.spellId() == FLAMES)) {
                    e.rules.scripts.answer(map, target, target, FLAMES);
                    e.rules.scripts.questKill(p, target.entry);
                    e.rules.scripts.despawn(map, target, FLAMES_MS);
                }
            }
            case FUMPING_HEROIC -> {
                cast(e, p, target, any(e, FUMPED), nowMs);
                e.rules.scripts.despawn(map, target, 0);
            }
            default -> {
            }
        }
    }

    /** Gnomish gadgets that may backfire, with the chances of CMaNGOS. */
    private static void gadget(SpellEngine e, Player p, Unit target, int id, long nowMs) {
        double roll = roll(e);
        switch (id) {
            case SHRINK_RAY -> {
                if (roll < 6) {
                    cast(e, p, p, roll < 3 ? GROW_ALL : SHRINK_ALL, nowMs);
                } else if (roll < 12) {
                    cast(e, p, target, roll < 9 ? GROW_ALL : SHRINK_ALL, nowMs);
                } else {
                    cast(e, p, roll < 24 ? p : target, SHRINK, nowMs);
                }
            }
            case NET_O_MATIC -> cast(e, p, roll < 2 ? p : target,
                    roll < 2 ? NET_ON_SELF : roll < 4 ? NET_AND_CHARGE : NET, nowMs);
            default -> {
                if (roll >= 10 && roll < 20 && target instanceof Player victim) {
                    e.rules.triggered.cast(e, victim, p, e.info(MIND_CONTROL), nowMs);
                } else if (roll >= 10) {
                    cast(e, p, target, MIND_CONTROL, nowMs);
                }
            }
        }
    }

    private static void dress(SpellEngine e, Player p, Unit target, int[][] looks, long nowMs) {
        Player wearer = ThreatModifiers.characterOf(target);
        if (wearer != null) {
            cast(e, p, target, looks[pick(e, looks.length)][wearer.gender == 0 ? 0 : 1], nowMs);
        }
    }

    private static double roll(SpellEngine e) {
        return e.missRoll.getAsDouble() * 100;
    }

    private static int any(SpellEngine e, int[] spells) {
        return spells[pick(e, spells.length)];
    }

    private static int pick(SpellEngine e, int size) {
        return Math.min(size - 1, (int) (e.missRoll.getAsDouble() * size));
    }

    /** The client gets it after the spell of the item. */
    private static void cast(SpellEngine e, Player p, Unit target, int spell, long nowMs) {
        SpellInfo sp = e.info(spell);
        if (sp != null && target != null) {
            e.rules.triggered.cast(e, p, target, sp, nowMs);
        }
    }
}
