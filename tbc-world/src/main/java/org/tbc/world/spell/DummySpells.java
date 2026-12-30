package org.tbc.world.spell;

import org.tbc.common.WowBuffer;
import org.tbc.world.combat.Reactives;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.script.ClassScripts;
import org.tbc.world.spell.effects.ItemEffects;
import org.tbc.world.spell.effects.ThreatEffects;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiConsumer;
import java.util.function.IntPredicate;

/**
 * Player spells that do their work in a script: the database only says dummy (effect 3) or script (77), and the server
 * knows what they do (CMaNGOS Spell::EffectDummy and the class scripts). For players: the scripts read rage, bags and
 * cooldowns. What a companion can do of it is in {@code CompanionScripts}.
 *
 * <p>Changes when: a spell of this kind is added or corrected.
 * <p>Works with: {@link ClassScripts} (amounts of the class spells), {@link ItemUses} and {@link ItemTricks} (spells
 * of items), {@link MeleeAbility} (spells that are a blow), {@link CastWire} (packets that have to wait),
 * {@code CompanionActionSelector} (asks what such a spell is good for).
 */
public final class DummySpells {
    static final int SPELL_FAILED_CASTER_AURASTATE = 0x14;
    static final int SPELL_FAILED_FIZZLE = 0x1F;
    static final int SPELL_FAILED_NO_PET = 0x4F;
    static final int SPELL_FAILED_TARGET_AFFECTING_COMBAT = 0x69;
    static final int SPELL_FAILED_TARGET_AURASTATE = 0x6A;
    static final int SPELL_FAILED_TOO_MANY_OF_ITEM = 0x7B;
    static final int SPELL_FAILED_NO_EDIBLE_CORPSES = 0x8B;

    private static final Set<Integer> LIFE_TAP = Set.of(1454, 1455, 1456, 11687, 11688, 11689, 27222);
    private static final int LIFE_TAP_ENERGIZE = 31818;
    /** Improved Life Tap ranks: +10% / +20% mana. */
    private static final Map<Integer, Integer> IMPROVED_LIFE_TAP = Map.of(18182, 10, 18183, 20);
    private static final Set<Integer> CHARGE = Set.of(100, 6178, 11578);
    private static final int CHARGE_ENERGIZE = 34846;
    /** Holy Shock rank to {damage spell, heal spell}. */
    private static final Map<Integer, int[]> HOLY_SHOCK = Map.of(
            20473, new int[] {25912, 25914},
            20929, new int[] {25911, 25913},
            20930, new int[] {25902, 25903},
            27174, new int[] {27176, 27175},
            33072, new int[] {33073, 33074});
    /** Create Healthstone rank to item by Improved Healthstone rank 0, 1, 2. */
    private static final Map<Integer, int[]> HEALTHSTONE = Map.of(
            6201, new int[] {5512, 19004, 19005},
            6202, new int[] {5511, 19006, 19007},
            5699, new int[] {5509, 19008, 19009},
            11729, new int[] {5510, 19010, 19011},
            11730, new int[] {9421, 19012, 19013},
            27230, new int[] {22103, 22104, 22105});
    private static final int IMPROVED_HEALTHSTONE_1 = 18692;
    private static final int IMPROVED_HEALTHSTONE_2 = 18693;
    private static final int LAST_STAND = 12975;
    static final int LAST_STAND_AURA = 12976;
    private static final int CANNIBALIZE = 20577;
    private static final int CANNIBALIZE_AURA = 20578;
    private static final float CANNIBALIZE_RANGE = 5f;
    private static final int CREATURE_TYPE_UNDEAD = 6;
    private static final int CREATURE_TYPE_HUMANOID = 7;
    private static final int SOULSHATTER = 29858;
    private static final float SOULSHATTER_RANGE = 50f;
    private static final int RIGHTEOUS_DEFENSE = 31789;
    private static final int RIGHTEOUS_DEFENSE_TAUNT = 31790;
    private static final int RIGHTEOUS_DEFENSE_TARGETS = 3;
    private static final int SHIV = 5938;
    private static final int SHIV_HIT = 5940;
    /** It takes no player. */
    private static final Set<Integer> CURSE_OF_DOOM = Set.of(603, 30910);
    private static final int KILL_COMMAND = 34026;
    private static final int KILL_COMMAND_HIT = 34027;
    private static final int COLD_SNAP = 11958;
    private static final int READINESS = 23989;
    private static final int PREPARATION = 14185;
    private static final int SOUL_LINK = TalentAuras.SOUL_LINK;
    /** Of the bear: its first effect is rage over time, and the script takes armor. */
    private static final int ENRAGE = 5229;
    /** Of the troll with mana, energy and rage. */
    private static final Set<Integer> BERSERKING = Set.of(20554, 26296, 26297);
    private static final long PREPARATION_FLAGS = 0x0000026000000860L;
    private static final int FAMILY_MAGE = 3;
    private static final int FAMILY_ROGUE = 8;
    private static final int FAMILY_HUNTER = 9;
    private static final int SCHOOL_MASK_FROST = 16;

    /** They work with the bags or the pet of whoever casts them, which a companion has not. */
    private static final IntPredicate ONLY_PLAYERS = id -> id == KILL_COMMAND || id == SOUL_LINK
            || HEALTHSTONE.containsKey(id) || ShamanWeapons.rockbiter(id) || ItemUses.handles(id)
            || ItemTricks.handles(id);

    private DummySpells() {
    }

    static boolean isScripted(int spellId) {
        return ClassScripts.isExecute(spellId) || LIFE_TAP.contains(spellId) || CHARGE.contains(spellId)
                || ChargeMove.OTHER_CHARGES.contains(spellId)
                || HOLY_SHOCK.containsKey(spellId) || HEALTHSTONE.containsKey(spellId) || ShamanWeapons.rockbiter(spellId)
                || ItemUses.handles(spellId) || ItemTricks.handles(spellId) || BERSERKING.contains(spellId) || switch (spellId) {
                    case LAST_STAND, CANNIBALIZE, SOULSHATTER, RIGHTEOUS_DEFENSE, SHIV, KILL_COMMAND, COLD_SNAP, READINESS,
                            PREPARATION, SOUL_LINK, ENRAGE -> true;
                    default -> false;
                };
    }

    /** What only the script of {@code sp} does; the spell of a companion has nothing else then. */
    public static boolean only(SpellInfo sp) {
        return sp.effect() == SpellEngine.EFFECT_DUMMY && isScripted(sp.id());
    }

    /** Scripts that harm an enemy and that a companion uses by itself. */
    public static boolean attacks(int spellId) {
        return ClassScripts.isExecute(spellId) || HOLY_SHOCK.containsKey(spellId);
    }

    /** Righteous Defense: cast on a friend, it taunts whoever attacks that friend. */
    public static boolean drawsAttackers(int spellId) {
        return spellId == RIGHTEOUS_DEFENSE;
    }

    /** The spell that a rank of Holy Shock heals with, 0 for any other spell. */
    public static int healOf(int spellId) {
        int[] ranks = HOLY_SHOCK.get(spellId);
        return ranks == null ? 0 : ranks[1];
    }

    /** A companion casts {@code sp}, which is {@link #only} a script. Everyone near sees the packets. */
    public static void byCompanion(SpellEngine e, Creature body, org.tbc.world.map.GameMap map, Unit target,
            SpellInfo sp, long nowMs, BiConsumer<Integer, byte[]> send) {
        CastWire before = e.scriptWire;
        org.tbc.world.map.GameMap mapBefore = e.effectMap;
        CastWire wire = new CastWire();
        e.scriptWire = wire;
        e.effectMap = map;
        try {
            run(e, body, target, sp, nowMs);
        } finally {
            e.scriptWire = before;
            e.effectMap = mapBefore;
        }
        wire.flush(send, send);
    }

    /** Why a companion cannot run the script of {@code sp} now, 0 when it can. */
    public static int companionError(SpellEngine e, Creature body, org.tbc.world.map.GameMap map, Unit target,
            SpellInfo sp) {
        int id = sp.id();
        if (LIFE_TAP.contains(id) && lifeTapCost(e, body, body.representedCharacter, sp) >= body.health()) {
            return SPELL_FAILED_FIZZLE;
        }
        if (id == CANNIBALIZE && !corpseNearby(e, map, body)) {
            return SPELL_FAILED_NO_EDIBLE_CORPSES;
        }
        return id == RIGHTEOUS_DEFENSE && attackersOf(map, target).isEmpty() ? SPELL_FAILED_TARGET_AFFECTING_COMBAT : 0;
    }

    /** SpellScript::OnCheckCast. 0 when the cast may go on. */
    static int castError(SpellEngine e, Player p, org.tbc.world.map.GameMap map, Unit target, SpellInfo sp) {
        int id = sp.id();
        int points = e.combo.castError(p, target, sp);
        if (points != 0) {
            return points;
        }
        int alive = Rebirth.castError(target, sp);
        if (alive != 0) {
            return alive;
        }
        int notThisTarget = e.rules.targets.castError(target, id);
        if (notThisTarget != 0) {
            return notThisTarget;
        }
        int unwilling = e.rules.petSpells.castError(e, p, id);
        if (unwilling != 0) {
            return unwilling;
        }
        int notMine = Enslaving.castError(e, p, target, sp);
        if (notMine != 0) {
            return notMine;
        }
        int taken = PlayerSummons.castError(e, p, sp);
        if (taken != 0) {
            return taken;
        }
        int wornOut = e.rules.exhaustion.castError(p, target, id);
        if (wornOut != 0) {
            return wornOut;
        }
        int refused = Aftermath.castError(e, p, target, id);
        if (refused != 0) {
            return refused;
        }
        int bounced = e.rules.stacking.castError(e, p, target, id);
        if (bounced != 0) {
            return bounced;
        }
        if (e.rules.targetStateMissing(p, target, id)) {
            return SPELL_FAILED_TARGET_AURASTATE;
        }
        if (e.rules.casterStateMissing(p, id)) {
            return SPELL_FAILED_CASTER_AURASTATE;
        }
        if (id == KILL_COMMAND && p.controlledPet() == null) {
            return SPELL_FAILED_NO_PET;
        }
        // CMaNGOS lets a cost equal to the current health through, which would leave a dead caster standing.
        if (LIFE_TAP.contains(id) && lifeTapCost(e, p, p, sp) >= p.health()) {
            return SPELL_FAILED_FIZZLE;
        }
        if (HEALTHSTONE.containsKey(id)
                && p.items.values().stream().anyMatch(i -> i.entry == healthstoneItem(p, id))) {
            return SPELL_FAILED_TOO_MANY_OF_ITEM;
        }
        if (id == CANNIBALIZE && !corpseNearby(e, map, p)) {
            return SPELL_FAILED_NO_EDIBLE_CORPSES;
        }
        if (id == RIGHTEOUS_DEFENSE && !e.rules.friendly(p, target)
                || CURSE_OF_DOOM.contains(id) && target instanceof Player) {
            return SpellEngine.SPELL_FAILED_BAD_TARGETS;
        }
        if (id == RIGHTEOUS_DEFENSE && attackersOf(map, target).isEmpty()) {
            return SPELL_FAILED_TARGET_AFFECTING_COMBAT;
        }
        return ChargeMove.castError(p, sp);
    }

    /** The scripted effect of {@code sp}. Damage and packets are reported under the spell the script casts. */
    public static void run(SpellEngine e, Unit caster, Unit target, SpellInfo sp, long nowMs) {
        if (!isScripted(sp.id())) {
            e.rules.scripts.spell(caster, target, sp.id());
            return;
        }
        Player p = ThreatModifiers.characterOf(caster);
        if (p == null || p != caster && ONLY_PLAYERS.test(sp.id())) {
            return;
        }
        int id = sp.id();
        if (id == KILL_COMMAND) {
            // Effects 3 and 77 both come here; CMaNGOS acts on the second.
            if (sp.effect() == SpellEngine.EFFECT_SCRIPT) {
                p.reactives.spend(Reactives.HUNTER_CRIT);
                e.rules.scripts.petStrike(p, KILL_COMMAND_HIT);
            }
            return;
        }
        CastWire wire = e.scriptWire != null ? e.scriptWire : new CastWire();
        if (ClassScripts.isExecute(id)) {
            execute(e, caster, p, target, sp, nowMs, wire);
        } else if (LIFE_TAP.contains(id)) {
            lifeTap(e, caster, p, sp, wire);
        } else if (CHARGE.contains(id)) {
            p.rageGains.setRage(p.rageGains.rage() + (sp.minDmg() + sp.maxDmg()) / 2);
            energized(caster, p, CHARGE_ENERGIZE, Player.POWER_RAGE, (sp.minDmg() + sp.maxDmg()) / 2, wire);
        } else if (HOLY_SHOCK.containsKey(id)) {
            int[] pair = HOLY_SHOCK.get(id);
            if (e.rules.friendly(caster, target)) {
                heal(e, caster, target, e.catalog.info(pair[1]), wire);
            } else {
                hit(e, caster, target, e.catalog.info(pair[0]), nowMs, wire);
            }
        } else if (HEALTHSTONE.containsKey(id)) {
            ItemEffects.createItem(e, p, healthstoneItem(p, id), 1, 0L, wire::own);
        } else if (ShamanWeapons.rockbiter(id)) {
            ShamanWeapons.rockbiter(e, p, id, nowMs, wire);
        } else if (ItemUses.handles(id)) {
            ItemUses.run(e, p, target, id, nowMs, wire);
        } else if (ItemTricks.handles(id)) {
            ItemTricks.run(e, p, target, sp, nowMs);
        } else if (BERSERKING.contains(id)) {
            e.rules.enchants.land(e, caster, e.effectMap, caster, e.catalog.info(ScriptedAmounts.BERSERKING_HASTE), nowMs, wire::toSet);
        } else {
            runSingle(e, caster, p, target, id, nowMs, wire);
        }
    }

    private static void runSingle(SpellEngine e, Unit body, Player p, Unit target, int id, long nowMs, CastWire wire) {
        switch (id) {
            case LAST_STAND -> lastStand(e, body, nowMs, wire);
            case SOUL_LINK -> p.controlledPet().soulLinked = true;
            case CANNIBALIZE -> cannibalize(e, body, p, nowMs, wire);
            case SOULSHATTER -> soulshatter(e, body);
            case ENRAGE -> e.rules.enchants.land(e, body, e.effectMap, body, e.catalog.info(ScriptedAmounts.ENRAGE_ARMOR), nowMs,
                    wire::toSet);
            case RIGHTEOUS_DEFENSE -> righteousDefense(e, body, target, nowMs, wire);
            case SHIV -> shiv(e, body, p, target, nowMs, wire);
            case COLD_SNAP -> clearCooldowns(body, p, wire, s -> s != COLD_SNAP && family(e, s, FAMILY_MAGE)
                    && e.catalog.info(s) != null && (e.catalog.info(s).school() & SCHOOL_MASK_FROST) != 0);
            case READINESS -> clearCooldowns(body, p, wire, s -> s != READINESS && family(e, s, FAMILY_HUNTER));
            case PREPARATION -> clearCooldowns(body, p, wire, s -> family(e, s, FAMILY_ROGUE)
                    && (e.rules.of(s).familyFlags() & PREPARATION_FLAGS) != 0);
            default -> {
            }
        }
    }

    /** Scripts that strike with a weapon: they can miss, and a miss still angers the target. */
    static boolean strikes(int spellId) {
        return spellId == SHIV || ClassScripts.isExecute(spellId);
    }

    /** WarriorExecute::OnCast, then WarriorExecuteDamage::OnHit empties the rage bar. A miss keeps the rage. */
    private static void execute(SpellEngine e, Unit body, Player p, Unit target, SpellInfo sp, long nowMs, CastWire wire) {
        int damage = ClassScripts.executeDamage(e.rules.amount(p, e.catalog.info(sp.id())), p.rageGains.rage(), e.rules.of(sp.id()).multiplier());
        MeleeAbility.Hit hit = strike(e, body, p, target, new SpellInfo(ClassScripts.SPELL_EXECUTE_DAMAGE,
                SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 1, 0, damage, damage, 0f), nowMs, wire);
        if (hit == null) {
            return;
        }
        if (hit.landed()) {
            p.rageGains.setRage(0);
            sendPower(body, p, Player.POWER_RAGE, wire);
        } else {
            MeleeAbility.refund(e, p, sp, body == p ? wire::own
                    : (opcode, payload) -> sendPower(body, p, Player.POWER_RAGE, wire));
        }
    }

    private static int lifeTapCost(SpellEngine e, Unit body, Player p, SpellInfo sp) {
        int cost = SpellMods.apply(p, sp.id(), SpellModifiers.SPELLMOD_COST,
                e.rules.amount(p, e.catalog.info(sp.id())));
        return Math.max(0, cost + SpellBonusScaling.damageBonus(e, body, null, sp));
    }

    private static void lifeTap(SpellEngine e, Unit body, Player p, SpellInfo sp, CastWire wire) {
        int cost = lifeTapCost(e, body, p, sp);
        int mana = cost;
        for (Map.Entry<Integer, Integer> talent : IMPROVED_LIFE_TAP.entrySet()) {
            if (knows(p, talent.getKey())) {
                mana = cost * (100 + talent.getValue()) / 100;
            }
        }
        body.payHealth(cost);
        health(body, wire);
        p.setInt(UpdateFields.UNIT_FIELD_POWER1,
                Math.min(p.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1), p.getInt(UpdateFields.UNIT_FIELD_POWER1) + mana));
        energized(body, p, LIFE_TAP_ENERGIZE, Player.POWER_MANA, mana, wire);
        ClassTalents.feed(e, body, sp, mana, ClassTalents.FED_BY_TAP, wire::toSet);
    }

    private static void lastStand(SpellEngine e, Unit body, long nowMs, CastWire wire) {
        SpellInfo aura = e.catalog.info(LAST_STAND_AURA);
        if (aura == null || body.scriptedAuraAmounts.containsKey(LAST_STAND_AURA)) {
            return;
        }
        int bonus = (int) (body.maxHealth() * 0.3);
        body.scriptedAuraAmounts.put(LAST_STAND_AURA, bonus);
        selfAura(e, body, withAmount(aura, bonus), nowMs, wire);
        body.setHealth(body.health() + bonus);
        health(body, wire);
    }

    /** The aura row {@code spellId} was applied with; the catalog row when no script chose its amount. */
    static SpellInfo appliedRow(Unit target, SpellInfo catalog) {
        Integer amount = target.scriptedAuraAmounts.remove(catalog.id());
        return amount == null ? catalog : withAmount(catalog, amount);
    }

    private static SpellInfo withAmount(SpellInfo sp, int amount) {
        return new SpellInfo(sp.id(), sp.effect(), sp.aura(), sp.school(), sp.mana(), amount, amount, sp.maxRange(),
                sp.misc(), sp.equippedItemClass()).withDuration(sp.durationMs()).withAmplitude(sp.amplitudeMs());
    }

    private static void selfAura(SpellEngine e, Unit body, SpellInfo aura, long nowMs, CastWire wire) {
        if (aura == null) {
            return;
        }
        AuraLanding.land(e, body, body, aura, nowMs);
        AuraSlots.sendApply(body, body, aura.id(), aura.durationMs(), aura.durationMs(), wire::own);
        AuraStatPackets.send(body, aura, wire::own);
    }

    /** Spell::EffectDummy casts the second spell as any other, and that one is a channel. */
    private static void cannibalize(SpellEngine e, Unit body, Player p, long nowMs, CastWire wire) {
        SpellInfo feast = e.catalog.info(CANNIBALIZE_AURA);
        if (body != p) {
            // CompanionScripts starts the channel of a companion.
            selfAura(e, body, feast, nowMs, wire);
        } else if (feast != null) {
            e.rules.triggered.cast(e, p, p, feast, nowMs);
        }
    }

    /** The channel that the script of {@code spell} starts on its caster, 0 for none. */
    public static int channelOf(int spell) {
        return spell == CANNIBALIZE ? CANNIBALIZE_AURA : 0;
    }

    private static void soulshatter(SpellEngine e, Unit body) {
        if (e.effectMap == null) {
            return;
        }
        for (Creature c : e.effectMap.creatures.values()) {
            if (c.alive() && body.distance2d(c) <= SOULSHATTER_RANGE && c.threatManager.contains(body.guid)) {
                ThreatEffects.modifyThreatPercent(body, c, -50);
            }
        }
    }

    private static List<Creature> attackersOf(org.tbc.world.map.GameMap map, Unit friend) {
        List<Creature> out = new ArrayList<>();
        if (map != null && friend != null) {
            for (Creature c : map.creatures.values()) {
                if (c.alive() && c.victim == friend.guid) {
                    out.add(c);
                }
            }
        }
        return out;
    }

    private static void righteousDefense(SpellEngine e, Unit body, Unit friend, long nowMs, CastWire wire) {
        List<Creature> attackers = attackersOf(e.effectMap, friend);
        Collections.shuffle(attackers, ThreadLocalRandom.current());
        SpellInfo taunt = e.catalog.info(RIGHTEOUS_DEFENSE_TAUNT);
        for (Creature c : attackers.subList(0, Math.min(RIGHTEOUS_DEFENSE_TARGETS, attackers.size()))) {
            boolean resisted = e.rules.resists.whole(e, body, c, taunt);
            wire.toSet(Opcodes.SMSG_SPELL_GO,
                    SpellCastPackets.encodeGo(body.guid, c.guid, RIGHTEOUS_DEFENSE_TAUNT, nowMs, SpellCastTargets.unit(c.guid),
                            resisted ? SpellEngine.SPELL_MISS_RESIST : 0));
            if (resisted) {
                continue;
            }
            e.apply(body, c, taunt, nowMs);
            List<SpellInfo> extras = e.catalog.extraEffectsOf(RIGHTEOUS_DEFENSE_TAUNT);
            if (extras != null) {
                extras.forEach(x -> e.apply(body, c, x, nowMs));
            }
        }
    }

    /** The offhand poison always lands, also when the hit after it misses. That hit carries the combo point. */
    private static void shiv(SpellEngine e, Unit body, Player p, Unit target, long nowMs, CastWire wire) {
        if (p.getFloat(UpdateFields.UNIT_FIELD_MAXOFFHANDDAMAGE) <= 0f) {
            return;
        }
        if (target != null) {
            e.rules.enchants.shiv(e, body, null, target, nowMs, wire::toSet);
        }
        strike(e, body, p, target, e.catalog.info(SHIV_HIT), nowMs, wire);
    }

    /** A weapon hit cast by a script. Null when there was nothing to hit. */
    private static MeleeAbility.Hit strike(SpellEngine e, Unit body, Player p, Unit target, SpellInfo nested,
            long nowMs, CastWire wire) {
        if (nested == null || target == null || !target.alive()) {
            return null;
        }
        MeleeAbility.Hit hit = MeleeAbility.strike(e, body, target, nested, nowMs);
        if (!hit.landed()) {
            wire.toSet(Opcodes.SMSG_SPELL_GO, MeleeAbility.encodeGo(body.guid, target.guid, nested.id(), nowMs,
                    SpellCastTargets.unit(target.guid), hit));
        }
        MeleeAbility.publish(body.guid, target, nested, hit, wire::toSet);
        MeleeAbility.react(p, target, hit, nowMs);
        return hit;
    }

    private static boolean family(SpellEngine e, int spellId, int family) {
        return e.rules.of(spellId).family() == family;
    }

    /** Player::RemoveSomeCooldown. SMSG_CLEAR_COOLDOWN: spell id, raw guid of the player or the companion. */
    private static void clearCooldowns(Unit body, Player p, CastWire wire, IntPredicate which) {
        for (int spellId : p.cooldowns.clearIf(which)) {
            WowBuffer b = new WowBuffer(12);
            b.putU32(spellId);
            b.putU64(body.guid);
            wire.own(Opcodes.SMSG_CLEAR_COOLDOWN, b.array());
        }
    }

    private static int healthstoneItem(Player p, int spellId) {
        return HEALTHSTONE.get(spellId)[healthstoneRank(p)];
    }

    /** Points in Improved Healthstone. */
    static int healthstoneRank(Player p) {
        return knows(p, IMPROVED_HEALTHSTONE_2) ? 2 : knows(p, IMPROVED_HEALTHSTONE_1) ? 1 : 0;
    }

    /** A passive talent: learned, or its aura is up. */
    static boolean knows(Player p, int spellId) {
        return p.spells.contains(spellId) || p.auras.stream().anyMatch(a -> a.spellId() == spellId);
    }

    private static boolean corpseNearby(SpellEngine e, org.tbc.world.map.GameMap map, Unit body) {
        if (map == null || e.wiring().objectMgr() == null) {
            return false;
        }
        for (Creature c : map.creatures.values()) {
            if (c.alive() || body.distance2d(c) > CANNIBALIZE_RANGE) {
                continue;
            }
            CreatureTemplate t = e.wiring().objectMgr().creature(c.entry);
            if (t != null && (t.type() == CREATURE_TYPE_HUMANOID || t.type() == CREATURE_TYPE_UNDEAD)) {
                return true;
            }
        }
        return false;
    }

    private static void hit(SpellEngine e, Unit body, Unit target, SpellInfo nested, long nowMs, CastWire wire) {
        if (nested == null || target == null || !target.alive()) {
            return;
        }
        int outerAbsorb = e.lastAbsorb;
        e.lastAbsorb = 0;
        boolean outerCrit = e.rules.traits.takeCrit();
        int dealt = e.rules.resists.whole(e, body, target, nested) ? 0 : DirectDamage.deal(e, body, target, nested);
        int absorbed = e.lastAbsorb;
        e.lastAbsorb = outerAbsorb;
        boolean crit = e.rules.traits.takeCrit();
        e.rules.traits.keepCrit(outerCrit);
        if (dealt == 0 && absorbed == 0) {
            wire.toSet(Opcodes.SMSG_SPELL_GO, SpellCastPackets.encodeGo(body.guid, target.guid, nested.id(), nowMs,
                    SpellCastTargets.unit(target.guid), SpellEngine.SPELL_MISS_RESIST));
            return;
        }
        wire.toSet(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG,
                SpellCastPackets.encodeDamageLog(target.guid, body.guid, nested, dealt, absorbed, e.rules.resists.last(), 0, crit));
        health(target, wire);
    }

    private static void heal(SpellEngine e, Unit body, Unit target, SpellInfo nested, CastWire wire) {
        if (nested == null) {
            return;
        }
        var before = target.heals.mark();
        DirectHeal.heal(e, body, target, nested);
        wire.toSet(Opcodes.SMSG_SPELLHEALLOG,
                SpellCastPackets.encodeHealLog(target.guid, body.guid, nested.id(), target.heals.since(before),
                        target.heals.critSince(before)));
        health(target, wire);
    }

    private static void health(Unit u, CastWire wire) {
        var hp = UpdateBuilder.maybeCompress(UpdateBuilder.values(u, UpdateFields.UNIT_FIELD_HEALTH));
        wire.toSet(hp.opcode(), hp.payload());
    }

    private static void energized(Unit body, Player p, int spellId, int powerType, int amount, CastWire wire) {
        wire.toSet(Opcodes.SMSG_SPELLENERGIZELOG,
                SpellCastPackets.encodeEnergizeLog(body.guid, body.guid, spellId, powerType, amount));
        sendPower(body, p, powerType, wire);
    }

    /** A companion shows the power of its character on its own bar. */
    private static void sendPower(Unit body, Player p, int powerType, CastWire wire) {
        if (body == p) {
            SpellPowerCost.sendPower(p, UpdateFields.UNIT_FIELD_POWER1 + powerType, wire::own);
            return;
        }
        body.setInt(UpdateFields.UNIT_FIELD_POWER1 + powerType, p.getInt(UpdateFields.UNIT_FIELD_POWER1 + powerType));
        var power = UpdateBuilder.maybeCompress(UpdateBuilder.values(body, UpdateFields.UNIT_FIELD_POWER1 + powerType));
        wire.toSet(power.opcode(), power.payload());
    }
}
