package org.tbc.world.spell;

import org.tbc.common.WowBuffer;
import org.tbc.world.combat.Factions;
import org.tbc.world.combat.GearWear;
import org.tbc.world.combat.Practice;
import org.tbc.world.combat.Reactives;
import org.tbc.world.combat.Relations;
import org.tbc.world.companion.CompanionService;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Entity;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.training.FreeEquipment;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.spell.effects.SummonEffects;

/**
 * The rules around {@link SpellEngine} in one place: one object for each subject, such as immunity, channels or
 * enchants, and the columns of {@code spell_template} that they share, by spell. Also answers what only takes one
 * line.
 *
 * <p>Changes when: a new subject gets a class of its own, or a rule needs another column.
 * <p>Works with: {@link SpellEngine} (asks it at every step of a cast), {@link SpellTemplateLoader} (fills the
 * columns), {@link AuraStacking}, {@link SpellImmunity} and {@link ProcRules} (three of the subjects).
 */
public final class SpellRules {
    private static final Logger log = LoggerFactory.getLogger(SpellRules.class);

    /** {@code multiplier} is DmgMultiplier1; {@code perLevel} is EffectRealPointsPerLevel1. */
    public record Row(int family, long familyFlags, int targetAuraState, float multiplier, float perLevel,
                      int spellLevel, int maxLevel) {
    }

    /**
     * What the hit roll of a melee ability and the reactive buttons read. {@code weaponProcs}: a hit also rolls the
     * enchants on the weapon.
     */
    public record Ability(boolean melee, int attributes, int attributesEx, int attributesEx2, int attributesEx3,
                          int rangeIndex, int casterAuraState, boolean weaponProcs) {
        /** A plain melee ability in combat range. */
        public static Ability plain() {
            return new Ability(true, 0, 0, 0, 0, 2, 0, true);
        }
    }

    /** SPELL_ATTR_ON_NEXT_SWING and SPELL_ATTR_ON_NEXT_SWING_NO_DAMAGE. */
    private static final int ATTR_ON_NEXT_SWING = 0x404;
    /** The first ranks, for an engine without spell_template. */
    private static final java.util.Set<Integer> NEXT_SWING = java.util.Set.of(78, 845, 2973, 6807);
    private static final int DMG_CLASS_MELEE = 2;
    private static final int ATTR_EX4_SUPPRESS_WEAPON_PROCS = 0x00800000;
    private static final Ability NO_ABILITY = new Ability(false, 0, 0, 0, 0, 0, 0, false);
    private static final Row NONE = new Row(0, 0L, 0, 1f, 0f, 0, 0);

    private final Map<Integer, Row> rows = new HashMap<>();
    private final Map<Integer, Ability> abilities = new HashMap<>();
    /** SpellDuration.dbc row with duration -1. */
    private static final int UNTIL_CANCELLED = 21;
    /** Travel Donkey is not in spell_template, which fills the rest. */
    private final java.util.Set<Integer> lasting = new java.util.HashSet<>(java.util.Set.of(org.tbc.world.training.TravelDonkey.SPELL));
    private final java.util.Set<Integer> channeled = new java.util.HashSet<>();
    public final SpellScriptTargets scriptTargets = new SpellScriptTargets();
    public final SpellDestinations destinations = new SpellDestinations();
    public final Leaps leaps = new Leaps();
    public final Shots shots = new Shots();
    public final Practice practice = new Practice();
    public final GearWear wear = new GearWear();
    public final NpcSpellRules npc = new NpcSpellRules();
    public final SpellImmunity immunity = new SpellImmunity();
    public final SpellResists resists = new SpellResists();
    public final Reflection reflection = new Reflection();
    public final AuraBreaks breaks = new AuraBreaks();
    public final Mounts mounts = new Mounts();
    public final AuraEndings endings = new AuraEndings();
    public final SpellInterrupts interrupts = new SpellInterrupts();
    public final SpellThreats threats = new SpellThreats();
    public final ThreatModifiers threatModifiers = new ThreatModifiers(this);
    public final HealThreat healThreat = new HealThreat(this);
    public final DamageThreat damageThreat = new DamageThreat(this);
    public final AuraTargets auraTargets = new AuraTargets();
    public final AreaTargets area = new AreaTargets();
    public final TargetLimits targets = new TargetLimits();
    public final Exhaustion exhaustion = new Exhaustion();
    public final TriggeredSpells triggered = new TriggeredSpells();
    public final EquipSpells equip = new EquipSpells();
    public final WeaponEnchants enchants = new WeaponEnchants();
    public final Locks locks = new Locks();
    public final Fishing fishing = new Fishing();
    public final Gems gems = new Gems();
    public final LearnsWith learnsWith = new LearnsWith();
    public final ItemSets sets = new ItemSets();
    public final ChanceOnHit chanceOnHit = new ChanceOnHit();
    public final ProcRules procRules = new ProcRules();
    public final Procs procs = new Procs(procRules);
    public final SpellTraits traits = new SpellTraits();
    public final ConsumedAuras consumed = new ConsumedAuras(this);
    public final SpellMods mods = new SpellMods(this);
    public final SpellGrowth growth = new SpellGrowth(this);
    public final SpellWatchers watchers = new SpellWatchers(this);
    public final Passives passives = new Passives();
    public final Proficiencies proficiencies = new Proficiencies();
    public final OneTarget oneTarget = new OneTarget();
    public final Drains drains = new Drains();
    public final Diminishing diminishing = new Diminishing();
    public final AuraStacking stacking = new AuraStacking(auraTargets);
    public final Forms forms = new Forms();
    public final CastPosture posture = new CastPosture();
    public final CastSight sight = new CastSight();
    public final SummonProperties summons = new SummonProperties();
    public final PetStats pets = new PetStats();
    public final Totems totems = new Totems();
    public final PetSpells petSpells = new PetSpells();
    public final PetPassives petPassives = new PetPassives();
    public final PetCare petCare = new PetCare();
    public final TalentAuras talentAuras = new TalentAuras();
    public final SpellAreas areas = new SpellAreas();
    /** TaxiPath.dbc rows that a spell flies (SPELL_EFFECT_SEND_TAXI). */
    public final java.util.Set<Integer> taxiPaths = new java.util.HashSet<>();
    /** Set by the world. Null in domain tests: every creature is then an enemy. */
    public Factions factions;

    /** dbscripts_on_spell and dbscripts_on_event; the world sets it. */
    public interface ScriptStart {
        void spell(Unit caster, Unit target, int spellId);

        void event(Unit caster, Unit target, int eventId);

        /** The hunter's pet strikes its own target with {@code spellId}. */
        default void petStrike(Player owner, int spellId) {
        }

        /** Unit::CombatStop: whoever fights {@code unit} forgets it, and goes home when nobody else is left. */
        default void leaveFight(Player unit) {
        }

        default void teleport(Unit who, SpellDestinations.Place to) {
        }

        /** Null when the unit is on no map. */
        default GameMap mapOf(Unit u) {
            return null;
        }

        /** Where a jump of {@code yards} in the direction {@code angle} ends; null when the unit stays. */
        default SpellDestinations.Place leapEnd(Unit who, float angle, float yards) {
            return null;
        }

        /** What an aura of a creature answers a blow with: a cast of its own at {@code target}. */
        default void answer(GameMap map, Creature owner, Unit target, int spellId) {
        }

        /** An aura of {@code killer} did it, without a cast. */
        default void felled(GameMap map, Creature killer, Unit victim) {
        }

        /** Player::RewardPlayerAndGroupAtCast: a quest may ask for this spell on this creature or object. */
        default void questCast(Player caster, GameMap map, Entity target, int spellId) {
        }

        /** Player::RewardPlayerAndGroupAtEventCredit: as if {@code who} and the group killed one {@code creature}. */
        default void questKill(Player who, int creature) {
        }

        /** Creature::ForcedDespawn: gone after {@code delayMs}, back after its respawn time. */
        default void despawn(GameMap map, Creature c, int delayMs) {
        }

        /** Spell::EffectActivateObject; {@code action} is one of the GameObjectActions. */
        default void activate(GameMap map, Unit caster, GameObject go, int action) {
        }

        /** SpellMgr::GetSpellAllowedInLocationError. */
        default boolean worksHere(Player caster, int spellId) {
            return true;
        }

        /** The event of a quest happened, or went wrong. */
        default void questEvent(Player who, int quest, boolean ok) {
        }

        /** An area spell of {@code caster} landed on {@code target}, which had {@code before} health. */
        default void struck(Unit caster, Creature target, int before, int spellId) {
        }

        /**
         * Soul Link, Blessing of Sacrifice: {@code bearer} takes {@code damage} that was meant for {@code victim}. False
         * when it is not there to take it.
         */
        default boolean shared(Unit victim, Unit bearer, int spellId, int damage, int schoolMask) {
            bearer.setHealth(bearer.health() - damage);
            return true;
        }
    }

    public ScriptStart scripts = new ScriptStart() {
        @Override
        public void spell(Unit caster, Unit target, int spellId) {
        }

        @Override
        public void event(Unit caster, Unit target, int eventId) {
        }
    };

    /** Unit::CasterHitTargetWithSpell: a harmful spell counts as an attack, unless its attributes say it goes unnoticed. */
    public boolean startsFight(int spell, boolean landed) {
        return auraTargets.harmful(spell) && threats.noticed(spell, landed);
    }

    private Unit aimedAt;
    private int healthThen;

    /** The cast bar is full and the spell is about to do its work on {@code target}. */
    void landsOn(Unit target) {
        aimedAt = target;
        healthThen = target == null ? 0 : target.health();
    }

    /**
     * The health {@code target} had just before the last spell of a player did its work, or {@code atStart} when that
     * went another way: what others did to it during the cast is not damage of that spell.
     */
    public int healthBefore(Unit target, int atStart) {
        int before = target != null && target == aimedAt ? healthThen : atStart;
        aimedAt = null;
        return before;
    }

    public final Channels channels = new Channels();
    final SheetUpdates sheets = new SheetUpdates();
    public final GroundAreas ground = new GroundAreas();
    private final Teleports teleports = new Teleports();
    public final SummonedObjects objects = new SummonedObjects();
    public final Traps traps = new Traps();
    public final Rituals rituals = new Rituals();

    public void teleport(SpellEngine engine, Unit target, SpellEngine.SpellInfo sp) {
        teleports.send(engine, target, sp);
    }

    /** Spell::EffectLeapForward. */
    public void leap(Unit unit, SpellEngine.SpellInfo sp) {
        teleports.leap(this, unit, sp);
    }

    /** Spell::EffectTransmitted: the object stands as long as the spell lasts, or for good without a duration. */
    public void place(SpellEngine engine, Unit caster, SpellEngine.SpellInfo sp, long nowMs) {
        if (caster instanceof Player p && fishing.cast(engine, p, sp, nowMs) || rituals.begin(engine, caster, sp, nowMs)) {
            return;
        }
        SummonEffects.transmitted(engine, caster, Rituals.objectFor(caster, sp.misc()));
        if (caster != null && engine.effectMap != null && sp.durationMs() > 0
                && caster.lastTransmittedObject() != null) {
            objects.keep(caster.lastTransmittedObject(), engine.effectMap, nowMs + sp.durationMs());
        }
    }

    /**
     * A spell of an object, such as a portal: {@code user} casts it on itself, free and at once. False when it makes an item
     * for which there is no room.
     */
    public boolean castOnSelf(SpellEngine engine, Player user, GameMap map, int spell, long nowMs) {
        SpellEngine.SpellInfo sp = engine.info(spell);
        if (sp == null) {
            return false;
        }
        boolean fits = sp.effect() != SpellEngine.EFFECT_CREATE_ITEM
                || SpellCreateItem.refusal(user, sp.misc(), SpellCreateItem.amount(sp), engine.objectMgr()) == 0;
        SpellCastFinish.triggered(engine, user, map, user, sp, SpellCastTargets.unit(user.guid), nowMs);
        return fits;
    }

    /** SPELL_ATTR_EX_IS_CHANNELED and SPELL_ATTR_EX_IS_SELF_CHANNELED. */
    public void noteChannel(int spell, int attributesEx) {
        if ((attributesEx & 0x44) != 0) {
            channeled.add(spell);
        }
    }

    /** World step after the auras ticked. */
    public void update(SpellEngine engine, long nowMs) {
        fishing.update(engine, nowMs);
        channels.update(engine, nowMs);
        ground.update(engine, nowMs);
        teleports.update(engine);
        sheets.send(scripts);
        objects.update(nowMs);
        rituals.update(engine, nowMs);
        traps.update(engine, nowMs);
        totems.update(engine, nowMs);
        endings.stepped(nowMs);
        diminishing.stepped(nowMs);
    }

    /** A blow of a weapon reached {@code victim}: see {@link Pushback}. Spells report theirs themselves. */
    public void struck(SpellEngine engine, Unit from, Unit victim, int damage) {
        Pushback.hit(engine, from, victim, damage, 0);
    }

    public boolean channeled(int spell) {
        return channeled.contains(spell);
    }

    /** Spell.dbc DurationIndex. */
    public void noteDuration(int spell, int durationIndex) {
        if (durationIndex == UNTIL_CANCELLED) {
            lasting.add(spell);
        }
    }

    boolean lasts(int spell) {
        return lasting.contains(spell);
    }

    /**
     * A stance, form, aspect or paladin aura of a player or companion stays until it is cancelled or replaced, and so
     * does what a creature casts on itself or another creature: that ends when it dies or gives up the fight. On a
     * player it keeps its fallback duration.
     */
    boolean permanent(Unit caster, Unit holder, SpellEngine.SpellInfo sp) {
        return SpellEngine.areaAuraPermanent(sp)
                || lasting.contains(sp.id()) && sp.durationMs() <= 0 && (npc(caster) && npc(holder)
                || ThreatModifiers.characterOf(caster) != null && auraTargets.positive(sp.id()));
    }

    private static boolean npc(Unit u) {
        return u instanceof Creature c && !c.playerControlledPet;
    }

    SpellRules() {
        // Execute Rank 1, for an engine without spell_template.
        put(5308, new Row(4, 0x20000000L, Unit.AURA_STATE_HEALTHLESS_20_PERCENT, 0.3f, 0f, 24, 0));
    }

    public void put(int spellId, Row row) {
        rows.put(spellId, row);
    }

    public void putAbility(int spellId, Ability ability) {
        abilities.put(spellId, ability);
    }

    /** Spell::IsNextMeleeSwingSpell: Heroic Strike, Cleave, Maul and Raptor Strike wait for the next swing. */
    public boolean nextSwing(int spellId) {
        return NEXT_SWING.contains(spellId) || (ability(spellId).attributes() & ATTR_ON_NEXT_SWING) != 0;
    }

    /** SPELL_ATTR_EX_INITIATES_COMBAT_ENABLES_AUTO_ATTACK. */
    public boolean enablesAutoAttack(int spellId) {
        return (ability(spellId).attributesEx() & 0x200) != 0;
    }

    Ability ability(int spellId) {
        return abilities.getOrDefault(spellId, NO_ABILITY);
    }

    Row of(int spellId) {
        return rows.getOrDefault(spellId, NONE);
    }

    /** Unit::CalculateSpellEffectValue for effect 1, for a spell without a range: base plus the per-level part. */
    int amount(Unit caster, SpellEngine.SpellInfo sp) {
        return growth.grown(caster, sp.id(), 0, (sp.minDmg() + sp.maxDmg()) / 2);
    }

    int perLevel(Unit caster, int spell) {
        Row row = of(spell);
        int level = row.maxLevel() > 0 ? Math.min(caster.level, row.maxLevel()) : caster.level;
        return (int) (Math.max(0, level - row.spellLevel()) * row.perLevel());
    }

    /**
     * TargetAuraState: the two that {@link Unit#setHealth} maintains, and those of {@link ConsumedAuras}. Of the last
     * ones the caster can be its own target, for a Swiftmend.
     */
    boolean targetStateMissing(Unit caster, Unit target, int spellId) {
        int state = of(spellId).targetAuraState();
        if (ConsumedAuras.tracks(state)) {
            return consumed.missing(caster, target, state);
        }
        if (target == caster || (state != Unit.AURA_STATE_HEALTHLESS_20_PERCENT
                && state != Unit.AURA_STATE_HEALTHLESS_35_PERCENT)) {
            return false;
        }
        return !target.hasAuraState(state);
    }

    /** CasterAuraState of a button that reacts to combat. Judgement checks its own seal state. */
    boolean casterStateMissing(Player caster, int spellId) {
        int state = ability(spellId).casterAuraState();
        return Reactives.tracks(state) && !caster.hasAuraState(state);
    }

    /**
     * What keeps a companion from a spell: Execute on a healthy enemy, Revenge without a block, a finishing move without
     * points, Backstab from the front, Ambush at all (it cannot hide). 0 when it can be used. Its stance is left out,
     * because it cannot change that.
     */
    public int stateError(SpellEngine e, Unit body, Player companion, Unit target, SpellEngine.SpellInfo sp) {
        if (targetStateMissing(body, target, sp.id())) {
            return DummySpells.SPELL_FAILED_TARGET_AURASTATE;
        }
        int kind = targets.castError(target, sp.id());
        if (kind != 0) {
            return kind;
        }
        int side = posture.stealthOnly(sp.id()) ? CastPosture.SPELL_FAILED_ONLY_STEALTHED
                : posture.sideError(body, target, sp.id());
        if (side != 0) {
            return side;
        }
        return casterStateMissing(companion, sp.id()) ? DummySpells.SPELL_FAILED_CASTER_AURASTATE
                : e.combo.castError(companion, target, sp);
    }

    /** Execute and Hammer of Wrath: for an enemy with little health left. */
    public boolean onlyOnTheWeak(int spell) {
        return of(spell).targetAuraState() == Unit.AURA_STATE_HEALTHLESS_20_PERCENT;
    }

    /** A mage, warlock, priest or druid with a shield, where everyone may carry one. */
    public boolean shieldStops(Player p, SpellEngine.SpellInfo sp) {
        return FreeEquipment.shieldStops(p, sp, of(sp.id()).family());
    }

    public static final int SPELL_FAILED_EQUIPPED_ITEM = 0x1A;

    /** Sight, form, stealth and side of the target, and what is in the off hand. An item casts whatever its owner holds. */
    int stanceError(Player p, Unit target, SpellEngine.SpellInfo sp, SpellCastTargets targets, boolean fromItem,
            BiConsumer<Integer, byte[]> send) {
        int error = sight.castError(p, target, sp, targets);
        error = error != 0 ? error : posture.castError(p, target, sp.id());
        return error != 0 || fromItem ? error : shieldError(p, sp, send);
    }

    /** The client has no words of its own for this, so it hears them. */
    private int shieldError(Player p, SpellEngine.SpellInfo sp, BiConsumer<Integer, byte[]> send) {
        if (!shieldStops(p, sp)) {
            return 0;
        }
        WowBuffer text = new WowBuffer(64);
        text.putCString("You cannot cast with a shield before you learn War Caster.");
        send.accept(Opcodes.SMSG_NOTIFICATION, text.array());
        return SPELL_FAILED_EQUIPPED_ITEM;
    }

    public boolean finishes(SpellEngine e, int spell) {
        return e.combo.finishes(spell);
    }

    /** A finishing move of a companion uses up its points; a missed one keeps them. */
    public void finished(SpellEngine e, Player companion, SpellEngine.SpellInfo sp, boolean missed) {
        e.combo.consume(companion, sp, missed);
    }

    /** For whoever answers a blow: a companion is on the side of its character. */
    boolean friendly(Unit caster, Unit target) {
        if (caster instanceof Player p) {
            return friendly(p, target);
        }
        return target == caster || (factions == null ? target.playerControlled()
                : !Relations.canAttack(caster, target, factions));
    }

    /** Unit::CanAssistSpell, reduced to what a targeted spell can meet. */
    boolean friendly(Player caster, Unit target) {
        if (target == caster) {
            return true;
        }
        if (target instanceof Creature && factions == null) {
            return caster.controlledPet() != null && target.guid == caster.controlledPet().guid
                    || CompanionService.companionByPetGuid(caster, target.guid) != null
                    || caster.pet != null && target.guid == caster.pet.guid;
        }
        return target != caster.duelOpponent && !Relations.canAttack(caster, target, factions);
    }

    /** Own query, so an export without these columns still loads every spell. */
    void load(Connection c) {
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT Id, SpellFamilyName, SpellFamilyFlags, TargetAuraState, "
                     + "DmgMultiplier1, EffectRealPointsPerLevel1, SpellLevel, MaxLevel FROM spell_template"
                     + " WHERE SpellFamilyName <> 0 OR TargetAuraState <> 0")) {
            while (rs.next()) {
                put(rs.getInt("Id"), new Row(rs.getInt("SpellFamilyName"), rs.getBigDecimal("SpellFamilyFlags").longValue(),
                        rs.getInt("TargetAuraState"), rs.getFloat("DmgMultiplier1"),
                        rs.getFloat("EffectRealPointsPerLevel1"), rs.getInt("SpellLevel"), rs.getInt("MaxLevel")));
            }
        } catch (Exception e) {
            log.warn("spell_template script columns not loaded: {}", e.getMessage());
        }
        loadAbilities(c);
        traits.load(c);
        chanceOnHit.load(c);
        mods.load(c);
        growth.load(c);
        passives.load(c);
        proficiencies.load(c);
        oneTarget.load(c);
        stacking.load(c);
        diminishing.load(c);
        drains.load(c);
        forms.load(c);
        posture.load(c);
        summons.load(c);
        totems.load(c);
        pets.load(c);
        petSpells.load(c);
        petPassives.load(c);
        petCare.load(c);
        talentAuras.load(c);
        learnsWith.load(c);
        procRules.load(c, mods);
        shots.load(c);
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT Id, StackAmount FROM spell_template WHERE StackAmount > 1")) {
            while (rs.next()) {
                enchants.putStackLimit(rs.getInt("Id"), rs.getInt("StackAmount"));
            }
        } catch (Exception e) {
            log.warn("spell_template StackAmount not loaded: {}", e.getMessage());
        }
    }

    private void loadAbilities(Connection c) {
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT Id, DmgClass, Attributes, AttributesEx, AttributesEx2, "
                     + "AttributesEx3, AttributesEx4, EquippedItemClass, RangeIndex, CasterAuraState FROM spell_template WHERE DmgClass = "
                     + DMG_CLASS_MELEE + " OR DmgClass = " + SpellTraits.RANGED + " OR CasterAuraState <> 0")) {
            while (rs.next()) {
                putAbility(rs.getInt("Id"), new Ability(rs.getInt("DmgClass") == DMG_CLASS_MELEE,
                        SpellTemplateLoader.sqlInt(rs, "Attributes"), SpellTemplateLoader.sqlInt(rs, "AttributesEx"),
                        SpellTemplateLoader.sqlInt(rs, "AttributesEx2"),
                        SpellTemplateLoader.sqlInt(rs, "AttributesEx3"), rs.getInt("RangeIndex"),
                        rs.getInt("CasterAuraState"), rs.getInt("DmgClass") == DMG_CLASS_MELEE
                        && rs.getInt("EquippedItemClass") == Player.ITEM_CLASS_WEAPON
                        && (SpellTemplateLoader.sqlInt(rs, "AttributesEx4") & ATTR_EX4_SUPPRESS_WEAPON_PROCS) == 0));
            }
        } catch (Exception e) {
            log.warn("spell_template melee columns not loaded, abilities always hit: {}", e.getMessage());
        }
    }
}
