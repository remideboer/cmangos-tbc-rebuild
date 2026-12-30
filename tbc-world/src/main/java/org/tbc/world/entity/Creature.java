package org.tbc.world.entity;

import org.tbc.world.ai.EventAi;
import org.tbc.world.ai.MotionMaster;
import org.tbc.world.ai.NpcScript;
import org.tbc.world.ai.UnitAI;
import org.tbc.world.combat.ThreatManager;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.script.BossScript;

/**
 * Everything alive that is not a player's own character: monsters, townsfolk, totems, and the visible body of a pet or
 * a companion. It holds the state of its spawn, its fight, its loot and its spells.
 *
 * <p>The body of a companion represents a character. That character brings the gear and the talents, the body has the
 * health and the buffs, and both count: see {@link #holder}.
 *
 * <p>Changes when: a creature can remember something new; also when a companion or a totem takes over more from its
 * owner (docs/split-candidates.md). What a creature decides belongs in {@code ai}.
 * <p>Works with: {@link UnitAI} and {@link EventAi} (decide what it does), {@link MotionMaster} (where it walks),
 * {@link ThreatManager} (whom it attacks), {@code CreatureLifecycle} (its death and return).
 */
public final class Creature extends Unit {
    public static final int TYPEMASK_UNIT = 0x0009;
    /** C++ CREATURE_EXTRA_FLAG_GUARD */
    public static final int CREATURE_EXTRA_FLAG_GUARD = 0x00000400;
    /** C++ CREATURE_EXTRA_FLAG_NO_AGGRO_ON_SIGHT */
    public static final int CREATURE_EXTRA_FLAG_NO_AGGRO_ON_SIGHT = 0x00000002;
    /** C++ CREATURE_EXTRA_FLAG_INVISIBLE: never shown to players (trigger creatures). */
    public static final int CREATURE_EXTRA_FLAG_INVISIBLE = 0x00000080;
    /** ExtraFlags INVISIBLE (Creature::m_isInvisible). */
    public boolean invisible;
    public int spawnId;
    public int respawnDelayMs = 300_000;
    public long respawnAtMs;
    /**
     * CMaNGOS m_corpseDelay (ms). Rank defaults from CONFIG_UINT32_CORPSE_DECAY_*; capped to 90% of
     * respawn on spawn load.
     */
    public int corpseDelayMs = 300_000;
    /** CMaNGOS m_corpseExpirationTime — when the corpse leaves client view (RemoveCorpse). */
    public long corpseExpireAtMs;
    /** After RemoveCorpse / DEAD: waiting for respawn, not shown to clients. */
    public boolean corpseRemoved;
    public float spawnX, spawnY, spawnZ, spawnO;
    /** creature_template.InhabitType (SharedDefines INHABIT_*). Default ground|water. */
    public int inhabitType = org.tbc.world.map.CreatureGrounding.DEFAULT_INHABIT;
    public int npcFlags;
    /** SharedDefines CREATURE_TYPE_CRITTER. Beasts do not acquire these as victims. */
    public static final int CREATURE_TYPE_CRITTER = 8;
    /** creature_template.CreatureType. 0 until the spawner copies the template. */
    public int creatureType;
    /** creature_template.Rank (CreatureEliteType). Rares and elites give more kill XP. */
    public int rank;
    /** School mask of its white blows (creature_template.DamageSchool). A Fire Elemental hits with fire. */
    public int swingSchool = 1;

    public boolean isCritter() {
        return creatureType == CREATURE_TYPE_CRITTER;
    }
    public String aiName = "";
    public UnitAI ai;
    public EventAi eventAi;
    /** From {@code content/bosses} or {@code content/scripts}; null for nearly every creature. */
    public NpcScript npcScript;
    public BossScript script;
    public boolean pet;
    public boolean playerControlledPet;
    /** Offline character this companion body stands in for. World creatures leave this null. */
    public Player representedCharacter;
    /** A companion that shifted by a spell since its character last looked; not one that came back in a form. */
    public boolean justShifted;
    public boolean charmer;
    public boolean temporarySummon;
    /** WorldObject::SetActiveObjectState: it goes on when no player is near. Set it before it enters the map. */
    public boolean active;
    /** Speed of the owner it runs after; 0 = it runs at its own. */
    public float keepsUpWith;
    /** An NPC summoned it to fight beside it. */
    public boolean guardian;
    /** Null until its first step after it came to life. */
    public HelpCall helpCall;
    /** TemporarySpawn::GetSpawnerGuid: the creature whose script called this one. The client is not told. */
    public long spawner;
    /** Where it walked in its formation when the fight began: it goes back there and not to its spawn. */
    public Post post;
    /** Not null while it stands still because a player talks to it. */
    public Talk talk;
    /** UNIT_STAT_NO_FOLLOW_MOVEMENT: its script lets the formation walk on without it. */
    public boolean staysBehind;
    /** UNIT_STAT_AI_ROOT: its script nails it to the ground. */
    public boolean immobilized;

    public record Post(float x, float y, float z, float o) {
    }

    /**
     * What it was doing when a player began to talk to it.
     *
     * @param motion a MotionMaster type
     * @param path   its walk, by identity: another one means that a script sent it on
     * @param back   heading to turn back to, NaN when it was walking
     */
    public record Talk(int motion, Object path, float back) {
    }
    public boolean totem;
    /** The shaman whose totem this is, whose spell power, hit and crit it has; null for anything else. */
    public Unit totemOf;
    /** Spell the totem pulses (CMaNGOS Totem::GetSpell). 0 = no pulse. */
    public int totemSpell;
    public int extraFlags;
    public boolean neutralToAll;
    /** CMaNGOS Creature m_detectionRange default / GetDetectionRange. */
    public float detectionRange = 18f;
    public boolean evading;
    /** CMaNGOS CombatManager m_evadeTimer — unreachable target, not HOME. */
    public int evadeTimerMs;
    /** Pathing failed (mmap); Z-gap is checked separately. */
    public boolean chaseUnreachable;
    /** creature_template.Leash yards from combat-start; 0 = off. */
    public float leashYards;
    /** creature_template.Pursuit ms; 0 = Combat.PURSUIT_MS. */
    public int pursuitMs;
    public float lastRefreshX;
    public float lastRefreshY;
    public float combatStartX;
    public float combatStartY;
    public long evadeHomeAtMs;
    public long taggedBy;
    public boolean lootable;
    /** What a rogue finds on it; null until someone looks. */
    public org.tbc.world.loot.LootBag pockets;
    /** When the last thing went out of them; 0 is never. */
    public long pocketsEmptyAtMs;
    /** Set when skinning loot has been opened. The corpse despawns once that loot is taken. */
    public boolean skinned;
    public int lootGold;
    public final java.util.List<org.tbc.world.loot.LootSlot> lootItems = new java.util.ArrayList<>();
    /** Set when a group killed it. */
    public org.tbc.world.loot.SharedLoot shared;

    public void clearLoot() {
        lootGold = 0;
        lootItems.clear();
        shared = null;
    }
    public long combatStartMs;
    public long lastHitMs;
    public int meleeCooldownMs;
    /** The same for the second weapon of a companion. */
    public int offhandCooldownMs;
    public final MotionMaster motion = new MotionMaster();
    public final ThreatManager threatManager = new ThreatManager();
    /** DETAUNT target guids that this creature has detaunted (HasAuraTypeWithCaster). */
    private final java.util.LinkedHashSet<Long> detauntTargets = new java.util.LinkedHashSet<>();
    /** MOD_TAUNT caster guids oldest-first (CMaNGOS GetAurasByType order). */
    private final java.util.ArrayList<Long> tauntCasters = new java.util.ArrayList<>();
    public boolean combatMovement = true;
    /** UnitAI::IsMeleeEnabled: off = it stays in the fight but never swings, and clients get no attack start. */
    public boolean meleeEnabled = true;
    /** StaticFlags1 NO_LOOT: the corpse never opens. */
    public boolean noLoot;
    /**
     * StaticFlags1 UNKILLABLE, or switched by EventAI: a lethal hit leaves one health and sets
     * {@link #deathPrevented}.
     */
    public boolean unkillable;
    /** It lies down as if it were dead and nobody goes on hitting it. See PlayDead. */
    public boolean playsDead;
    /** A dummy to practise on: full health again after a lethal hit or when left alone. */
    public boolean practiceTarget;
    /** Set by a lethal hit on an unkillable creature; a practice target recovers on the next tick. */
    public boolean deathPrevented;
    /** Victim whose GUID the clients last got as UNIT_FIELD_TARGET; 0 out of combat. */
    public long shownVictim;
    /** World clock at which a panic of its own ends; 0 when not in panic. */
    public long panicUntilMs;
    /** The stun and confusion flags the clients last got. */
    public int shownHold;
    /** World clock of the last look at {@link #takeDamageSinceTick}. */
    public long damageCheckedMs;
    private int damageSinceTick;
    /** No mana comes back while this runs; set by every spell that costs mana. */
    public int manaPauseMs;
    public int manaRegenMs;
    /** Gossip menu a script gave it; 0 = the one of its template. */
    public int gossipMenu;

    public int gossipMenu(int ofTemplate) {
        return gossipMenu != 0 ? gossipMenu : ofTemplate;
    }

    /** A spell behind a cast bar: {@code target} 0 = the spell finds its own. */
    public record Casting(int spell, long target, long untilMs) {}

    /** See NpcCastBar; null = no cast bar. */
    public Casting casting;
    /** The time of the cast bar of a companion, which blows set back; null for everyone else. */
    public CastClock castClock;
    /** How often a blow shortened the channel. */
    public int channelBlows;
    /** Something ended the cast or the channel; the next update tells the clients. */
    public boolean castInterrupted;

    @Override
    public Player holder() {
        return totem ? null : representedCharacter;
    }

    /** The spell it casts or, in a fight, channels for a limited time; 0 = none. */
    public int castingSpell() {
        if (casting != null) {
            return casting.spell();
        }
        return channelUntilMs != 0 && channelUntilMs != Long.MAX_VALUE ? getInt(UpdateFields.UNIT_CHANNEL_SPELL) : 0;
    }

    /** Unit::IsNonMeleeSpellCasted: no second spell and no melee swing. */
    @Override
    public boolean busyCasting() {
        return castingSpell() != 0;
    }

    /** ReactStates. Passive: it never answers an attack. Defensive: it does not start one. */
    public static final int REACT_PASSIVE = 0;
    public static final int REACT_AGGRESSIVE = 2;
    public int react = REACT_AGGRESSIVE;
    /** In combat without a victim: it was passive when the fight began, and a passive creature keeps to that. */
    public boolean holdsBack;

    /** UnitAI::AttackStart at the start of a fight or on a next blow; a passive creature that fights already goes on. */
    public boolean refusesAttack() {
        holdsBack = react == REACT_PASSIVE && (holdsBack || !inCombat);
        return holdsBack;
    }

    /** It walks up to its victim. */
    public boolean chases() {
        return combatMovement && !holdsBack;
    }

    /** It swings at its victim. */
    public boolean strikes() {
        return meleeEnabled && !holdsBack;
    }

    /** UnitAI::EnterEvadeMode sends only a creature home that is not passive. */
    public void arriveHome() {
        if (react != REACT_PASSIVE) {
            relocate(homeX(), homeY(), homeZ(), homeO());
        }
    }

    /** How far it has to walk after the fight. */
    public double awayFromHome() {
        return react == REACT_PASSIVE ? 0 : Math.hypot(x - homeX(), y - homeY());
    }

    /** Its row of creature_addon or creature_template_addon; null without one. */
    public org.tbc.world.content.CreatureAddon addon;
    /** Spells its EventAI rows cast on itself as it spawns; the lasting auras among them come with those of {@link #addon}. */
    public final java.util.Set<Integer> spawnCasts = new java.util.LinkedHashSet<>();
    /** The auras of {@link #addon} and {@link #spawnCasts} have to be cast (again, where they are gone). */
    public boolean addonAurasDue;
    /** It is dead, and what it had on it when it died is gone. */
    public boolean aurasEnded;
    /** While it sneaks: when the players around it look for it again. */
    public long stealthLookMs;

    /** An aura without a duration that belongs to this creature: it stays as long as the creature lives. */
    public boolean wears(int spell) {
        return spawnCasts.contains(spell) || addon != null && addon.auras().contains(spell);
    }

    /** It came back to life: its auras start again and the client hears how it stands. */
    public boolean addonRenew;
    /** It got up to fight and has not been home since. */
    public boolean outOfPose;

    /** End of a channel, see NpcChannel; 0 = not channeling. */
    public long channelUntilMs;
    public boolean channelInCombat;
    /** Its time is up; it ends in the next update, after the last tick of its auras. */
    public boolean channelOver;
    /** What its spawn event wants from the world, done in its first update: at spawn it has no map yet. */
    public java.util.List<java.util.function.Consumer<org.tbc.world.ai.EventAi.SpellCast>> afterSpawn =
            java.util.List.of();
    /** Entry of the spawn row; a script may change {@link #entry} until the next respawn. */
    public int spawnEntry;
    public int movementType;
    public float spawnDist;
    /**
     * Companion hunter body in Auto Shot range (no melee swing). Player hunters use the auto-repeat
     * state for the same rule: no SMSG_ATTACKSTART for the shooter (EngageService).
     */
    public boolean rangedAutoShot;
    /** creature_movement / creature_movement_template path for MovementType 2; empty when none. */
    public java.util.List<org.tbc.world.ai.WaypointNode> waypointPath = java.util.List.of();
    /** CMaNGOS Unit::UpdateNextUpdateTime idle 500ms / random 250ms (min of urand). */
    public static final int IDLE_UPDATE_MS = 500;
    public static final int RANDOM_UPDATE_MS = 250;
    public int nextUpdateMs;
    /** Time its AI did not get yet, because an idle creature skips updates. */
    public int skippedMs;
    /** Caster guid when SPELL_AURA_MIRROR_IMAGE is active (spell.md CMSG_GET_MIRRORIMAGE_DATA). */
    public long mirrorImageCasterGuid;
    /** creature_template.Faction — RestoreOriginalFaction after FACTION_OVERRIDE. */
    public int templateFaction;
    /** creature_template.UnitClass, 0 when unknown. The client always gets one: see {@link #takeClass}. */
    public int unitClass;

    /** UNIT_BYTE2_CREATURE_DEBUFF_LIMIT: the first aura slot of a creature that holds debuffs. */
    public static final int CREATURE_DEBUFF_LIMIT = 16;

    public Creature() {
        super(UpdateFields.UNIT_END, TYPEID_UNIT);
        setInt(UpdateFields.OBJECT_FIELD_TYPE, TYPEMASK_UNIT);
        setFloat(UpdateFields.OBJECT_FIELD_SCALE_X, 1.0f);
        setInt(UpdateFields.UNIT_FIELD_BYTES_2, CREATURE_DEBUFF_LIMIT << 8);
        showClass(CLASS_WARRIOR);
    }

    /**
     * Creature::InitEntry. The pet window of client 8606 looks up tables at class - 1 and crashes on class 0
     * (0060B750), so an unknown class leaves what is there.
     */
    public void takeClass(int unitClass) {
        if (unitClass > 0) {
            this.unitClass = unitClass;
            showClass(unitClass);
        }
    }

    private void showClass(int shown) {
        setInt(UpdateFields.UNIT_FIELD_BYTES_0,
                getInt(UpdateFields.UNIT_FIELD_BYTES_0) & ~0xFF00 | (shown & 0xFF) << 8);
    }

    public void applyTemplate(int entry, String name, int display, int faction, int hp, int level) {
        this.entry = entry;
        this.name = name;
        this.level = level;
        this.templateFaction = faction;
        setFaction(faction);
        setGuid(UpdateFields.OBJECT_FIELD_GUID, guid);
        setInt(UpdateFields.OBJECT_FIELD_ENTRY, entry);
        setInt(UpdateFields.UNIT_FIELD_DISPLAYID, display);
        setInt(UpdateFields.UNIT_FIELD_NATIVEDISPLAYID, display);
        setInt(UpdateFields.UNIT_FIELD_LEVEL, level);
        setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, hp);
        setInt(UpdateFields.UNIT_FIELD_HEALTH, hp);
        applyCombatStats(1f, 3f, 2000, 1.5f);
    }

    @Override
    public int spellBaseDamageBonusDone(int schoolMask) {
        if (totemOf != null) {
            return totemOf.spellBaseDamageBonusDone(schoolMask);
        }
        // The weapon damage of a companion has the physical part of its gear already.
        int magic = schoolMask & ~1;
        return super.spellBaseDamageBonusDone(schoolMask)
                + (holder() == null || magic == 0 ? 0 : holder().spellBaseDamageBonusDone(magic));
    }

    @Override
    public int spellBaseHealingBonusDone(int schoolMask) {
        if (totemOf != null) {
            return totemOf.spellBaseHealingBonusDone(schoolMask);
        }
        return super.spellBaseHealingBonusDone(schoolMask)
                + (holder() == null ? 0 : holder().spellBaseHealingBonusDone(schoolMask));
    }

    @Override
    public float spellHitChance() {
        if (totemOf != null) {
            return totemOf.spellHitChance();
        }
        return super.spellHitChance() + (holder() == null ? 0f : holder().spellHitChance());
    }

    @Override
    public float weaponHitChance(int attackType) {
        return super.weaponHitChance(attackType) + (holder() == null ? 0f : holder().weaponHitChance(attackType));
    }

    @Override
    public float healingDonePctMultiplier() {
        return totemOf != null ? totemOf.healingDonePctMultiplier()
                : super.healingDonePctMultiplier() * (holder() == null ? 1f : holder().healingDonePctMultiplier());
    }

    @Override
    public int statWorth(int stat) {
        return super.statWorth(stat) + (holder() == null ? 0 : holder().getInt(UpdateFields.UNIT_FIELD_STAT0 + stat));
    }

    // Talents and racial traits of a companion are on its character; the buffs are on the body.

    @Override
    public int critDamageBonus() {
        return super.critDamageBonus() + (holder() == null ? 0 : holder().critDamageBonus());
    }

    @Override
    public int damageDoneVersusBonus(int creatureTypeMask) {
        return super.damageDoneVersusBonus(creatureTypeMask) + (holder() == null ? 0 : holder().damageDoneVersusBonus(creatureTypeMask));
    }

    @Override
    public int critPercentVersusBonus(int creatureTypeMask) {
        return super.critPercentVersusBonus(creatureTypeMask) + (holder() == null ? 0 : holder().critPercentVersusBonus(creatureTypeMask));
    }

    @Override
    public int attackerMeleeHitChanceBonus() {
        return super.attackerMeleeHitChanceBonus() + (holder() == null ? 0 : holder().attackerMeleeHitChanceBonus());
    }

    @Override
    public int attackerRangedHitChanceBonus() {
        return super.attackerRangedHitChanceBonus() + (holder() == null ? 0 : holder().attackerRangedHitChanceBonus());
    }

    @Override
    public int attackerSpellHitChanceBonus(int schoolMask) {
        return super.attackerSpellHitChanceBonus(schoolMask) + (holder() == null ? 0 : holder().attackerSpellHitChanceBonus(schoolMask));
    }

    @Override
    public int attackerMeleeCritChanceBonus() {
        return super.attackerMeleeCritChanceBonus() + (holder() == null ? 0 : holder().attackerMeleeCritChanceBonus());
    }

    @Override
    public int attackerRangedCritChanceBonus() {
        return super.attackerRangedCritChanceBonus() + (holder() == null ? 0 : holder().attackerRangedCritChanceBonus());
    }

    @Override
    public int attackerSpellCritChanceBonus(int schoolMask) {
        return super.attackerSpellCritChanceBonus(schoolMask) + (holder() == null ? 0 : holder().attackerSpellCritChanceBonus(schoolMask));
    }

    @Override
    public int attackerMeleeCritDamageBonus() {
        return super.attackerMeleeCritDamageBonus() + (holder() == null ? 0 : holder().attackerMeleeCritDamageBonus());
    }

    @Override
    public int attackerRangedCritDamageBonus() {
        return super.attackerRangedCritDamageBonus() + (holder() == null ? 0 : holder().attackerRangedCritDamageBonus());
    }

    @Override
    public int increasesSpellPctToHitBonus(int schoolMask) {
        return super.increasesSpellPctToHitBonus(schoolMask) + (holder() == null ? 0 : holder().increasesSpellPctToHitBonus(schoolMask));
    }

    @Override
    public int debuffResistanceBonus(int dispelType) {
        return super.debuffResistanceBonus(dispelType) + (holder() == null ? 0 : holder().debuffResistanceBonus(dispelType));
    }

    @Override
    public int mechanicResistanceBonus(int mechanic) {
        return super.mechanicResistanceBonus(mechanic) + (holder() == null ? 0 : holder().mechanicResistanceBonus(mechanic));
    }

    @Override
    public int mechanicDurationMod(int mechanic) {
        return super.mechanicDurationMod(mechanic) + (holder() == null ? 0 : holder().mechanicDurationMod(mechanic));
    }

    @Override
    public int aoeAvoidanceBonus() {
        return super.aoeAvoidanceBonus() + (holder() == null ? 0 : holder().aoeAvoidanceBonus());
    }

    @Override
    public int combatResultChanceBonus(int victimState) {
        return super.combatResultChanceBonus(victimState) + (holder() == null ? 0 : holder().combatResultChanceBonus(victimState));
    }

    @Override
    public float damageTakenPctMultiplier(int schoolMask) {
        return super.damageTakenPctMultiplier(schoolMask) * (holder() == null ? 1f : holder().damageTakenPctMultiplier(schoolMask));
    }

    @Override
    public float healingTakenPctMultiplier() {
        return super.healingTakenPctMultiplier() * (holder() == null ? 1f : holder().healingTakenPctMultiplier());
    }

    @Override
    public int mechanicDurationModNotStack(int mechanic) {
        int own = super.mechanicDurationModNotStack(mechanic);
        return holder() == null ? own : Math.min(own, holder().mechanicDurationModNotStack(mechanic));
    }

    /** The weapon damage of a companion has the physical part of its character already. */
    @Override
    public float damageDonePctMultiplier(int schoolMask) {
        int magic = schoolMask & ~1;
        return super.damageDonePctMultiplier(schoolMask)
                * (holder() == null || magic == 0 ? 1f : holder().damageDonePctMultiplier(magic));
    }

    @Override
    public float runSpeed() {
        return Math.max(super.runSpeed(), keepsUpWith);
    }

    /** CMaNGOS RestoreOriginalFaction for non-pet creature → creature_template.Faction. */
    @Override
    public void restoreOriginalFaction() {
        setFaction(templateFaction);
    }

    /**
     * CMaNGOS HandleAuraMirrorImage — creature becomes a clone of caster (BYTES_0, CLONED, display).
     */
    public void applyMirrorImage(Unit caster) {
        if (caster == null) {
            return;
        }
        setInt(UpdateFields.UNIT_FIELD_BYTES_0, caster.getInt(UpdateFields.UNIT_FIELD_BYTES_0));
        int f2 = getInt(UpdateFields.UNIT_FIELD_FLAGS_2);
        setInt(UpdateFields.UNIT_FIELD_FLAGS_2, f2 | Unit.UNIT_FLAG2_CLONED);
        int nativeDisplay = caster.getInt(UpdateFields.UNIT_FIELD_NATIVEDISPLAYID);
        if (nativeDisplay == 0) {
            nativeDisplay = caster.getInt(UpdateFields.UNIT_FIELD_DISPLAYID);
        }
        setInt(UpdateFields.UNIT_FIELD_DISPLAYID, nativeDisplay);
        mirrorImageCasterGuid = caster.guid;
    }

    /** CMaNGOS HandleAuraMirrorImage(false) — restore template class bytes and native display. */
    public void clearMirrorImage() {
        setInt(UpdateFields.UNIT_FIELD_BYTES_0, 0);
        showClass(unitClass > 0 ? unitClass : CLASS_WARRIOR);
        int f2 = getInt(UpdateFields.UNIT_FIELD_FLAGS_2);
        setInt(UpdateFields.UNIT_FIELD_FLAGS_2, f2 & ~Unit.UNIT_FLAG2_CLONED);
        setInt(UpdateFields.UNIT_FIELD_DISPLAYID, getInt(UpdateFields.UNIT_FIELD_NATIVEDISPLAYID));
        mirrorImageCasterGuid = 0;
    }

    /** CMaNGOS Creature::SetVirtualItem — display id plus class/subclass/material and inventory/sheath bytes. */
    public void setVirtualItem(int slot, int displayId, int itemClass, int subClass, int unk0, int material,
                               int inventoryType, int sheath) {
        setInt(UpdateFields.UNIT_VIRTUAL_ITEM_SLOT_DISPLAY + slot, displayId);
        setInt(UpdateFields.UNIT_VIRTUAL_ITEM_INFO + slot * 2,
                b(itemClass) | (b(subClass) << 8) | (b(unk0) << 16) | (b(material) << 24));
        setInt(UpdateFields.UNIT_VIRTUAL_ITEM_INFO + slot * 2 + 1, b(inventoryType) | (b(sheath) << 8));
    }

    public void clearVirtualItem(int slot) {
        setInt(UpdateFields.UNIT_VIRTUAL_ITEM_SLOT_DISPLAY + slot, 0);
        setInt(UpdateFields.UNIT_VIRTUAL_ITEM_INFO + slot * 2, 0);
        setInt(UpdateFields.UNIT_VIRTUAL_ITEM_INFO + slot * 2 + 1, 0);
    }

    private static int b(int v) {
        return v & 0xFF;
    }

    public void applyCombatStats(float minDmg, float maxDmg, int attackTime, float reach) {
        if (minDmg <= 0f && maxDmg <= 0f) {
            minDmg = 1f;
            maxDmg = 3f;
        } else if (maxDmg < minDmg) {
            maxDmg = minDmg;
        }
        if (attackTime <= 0) {
            attackTime = 2000;
        }
        if (reach <= 0f) {
            reach = 1.5f;
        }
        setFloat(UpdateFields.UNIT_FIELD_MINDAMAGE, minDmg);
        setFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE, maxDmg);
        setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME, attackTime);
        setFloat(UpdateFields.UNIT_FIELD_COMBATREACH, reach);
    }

    /**
     * CMaNGOS Creature::SelectLevel mana + UnitClass CLASS_MAGE/PALADIN → SetPowerType(POWER_MANA). Without a known
     * class it counts as a mage.
     * Exposes UNIT_FIELD_MAXPOWER1 so the client draws a mana bar (Mana Wyrm, etc.).
     */
    public void applyMana(int mana) {
        if (mana <= 0) {
            return;
        }
        showClass(unitClass > 0 ? unitClass : CLASS_MAGE);
        setInt(UpdateFields.UNIT_FIELD_BYTES_0,
                getInt(UpdateFields.UNIT_FIELD_BYTES_0) & 0x00FFFFFF | (Unit.POWER_MANA & 0xFF) << 24);
        setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, mana);
        setInt(UpdateFields.UNIT_FIELD_POWER1, mana);
    }

    public double spawnDistance2d(float px, float py) {
        double dx = px - spawnX;
        double dy = py - spawnY;
        return Math.sqrt(dx * dx + dy * dy);
    }

    /** Out-of-combat motion a script gave this creature until it respawns; the spawn row's own is kept. */
    public void scriptedMotion(int type, float dist, java.util.List<org.tbc.world.ai.WaypointNode> path) {
        if (spawnMotion == null) {
            spawnMotion = new SpawnMotion(movementType, spawnDist, waypointPath);
        }
        movementType = type;
        spawnDist = dist;
        waypointPath = path;
    }

    /** A script changed the faction; the respawn sets it back. */
    public boolean scriptedFaction;

    /** Respawn: back to the motion of the spawn row, the faction of the template and its own look, on its feet. */
    public void restoreAfterScripts() {
        skinned = false;
        clearSkinnableFlag();
        pockets = null;
        pocketsEmptyAtMs = 0;
        setInt(UpdateFields.UNIT_FIELD_DISPLAYID, getInt(UpdateFields.UNIT_FIELD_NATIVEDISPLAYID));
        setInt(UpdateFields.UNIT_NPC_EMOTESTATE, 0);
        applyStandState(0);
        mount(0, false);
        if (scriptedFaction) {
            scriptedFaction = false;
            restoreOriginalFaction();
        }
        if (spawnMotion != null) {
            movementType = spawnMotion.type();
            spawnDist = spawnMotion.dist();
            waypointPath = spawnMotion.path();
            spawnMotion = null;
        }
    }

    private record SpawnMotion(int type, float dist, java.util.List<org.tbc.world.ai.WaypointNode> path) {}

    private SpawnMotion spawnMotion;

    public void startOocMotion() {
        if (movementType == MotionMaster.WAYPOINT && !waypointPath.isEmpty()) {
            motion.moveWaypoint(waypointPath);
        } else if (movementType == MotionMaster.RANDOM && spawnDist > 0) {
            motion.moveRandom(spawnDist);
        }
    }

    @Override
    public boolean rooted() {
        return immobilized || super.rooted();
    }

    /** Evade target: the place in the formation, the waypoint reset point (CMaNGOS GetResetPosition) or the spawn. */
    public float homeX() {
        return post != null ? post.x() : motion.hasWaypointReset() ? motion.waypointResetX() : spawnX;
    }

    public float homeY() {
        return post != null ? post.y() : motion.hasWaypointReset() ? motion.waypointResetY() : spawnY;
    }

    public float homeZ() {
        return post != null ? post.z() : motion.hasWaypointReset() ? motion.waypointResetZ() : spawnZ;
    }

    public float homeO() {
        return post != null ? post.o() : motion.hasWaypointReset() ? motion.waypointResetO() : spawnO;
    }

    /** CMaNGOS HandleModTaunt apply — record caster and TauntUpdate. */
    public void addTauntCaster(long casterGuid) {
        tauntCasters.add(casterGuid);
        refreshTauntUpdate();
    }

    /** CMaNGOS HandleModTaunt unapply — drop one matching caster and TauntUpdate. */
    public void removeTauntCaster(long casterGuid) {
        tauntCasters.remove(Long.valueOf(casterGuid));
        refreshTauntUpdate();
    }

    /** CMaNGOS HandleAuraDetaunt apply — target STATE_DETAUNTED for this caster. */
    public void addDetauntTarget(long targetGuid) {
        detauntTargets.add(targetGuid);
        refreshTauntUpdate();
    }

    /** CMaNGOS HandleAuraDetaunt unapply. */
    public void removeDetauntTarget(long targetGuid) {
        detauntTargets.remove(targetGuid);
        refreshTauntUpdate();
    }

    @Override
    public void setHealth(int h) {
        damageSinceTick += Math.max(0, health() - Math.max(0, h));
        if (unkillable && h <= 0 && alive()) {
            deathPrevented = true;
            super.setHealth(1);
            return;
        }
        super.setHealth(h);
    }

    /** CMaNGOS CanReactInCombat, without the fear that Fleeing handles. */
    public boolean stunnedOrConfused() {
        return (getInt(UpdateFields.UNIT_FIELD_FLAGS) & (UNIT_FLAG_STUNNED | UNIT_FLAG_CONFUSED)) != 0;
    }

    /** Health lost since the last call. */
    public int takeDamageSinceTick() {
        int damage = damageSinceTick;
        damageSinceTick = 0;
        return damage;
    }

    /** Whether the corpse opens for loot. A pet leaves none. */
    /** A pet or a companion, which is gone when it dies. An enslaved demon is not: it is still a creature of the world. */
    public boolean diesAsPet() {
        return pet || playerControlledPet && getGuid(UpdateFields.UNIT_FIELD_CHARMEDBY) == 0L;
    }

    public boolean leavesLoot(boolean petVictim) {
        return !petVictim && !noLoot;
    }

    /** CMaNGOS ThreatManager::TauntUpdate with MOD_TAUNT + DETAUNT. */
    public void refreshTauntUpdate() {
        threatManager.tauntUpdate(java.util.List.copyOf(tauntCasters), java.util.Set.copyOf(detauntTargets));
    }
}
