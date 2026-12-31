package org.tbc.world.entity;

import org.tbc.common.WowBuffer;
import org.tbc.world.combat.ThreatManager;
import org.tbc.world.content.CombatRatings;
import org.tbc.world.content.LevelStats;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.WorldSession;
import org.tbc.world.spell.AuraSlots;
import org.tbc.world.spell.SpellMiscPackets;
import org.tbc.world.training.FreeEquipment;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A character in the world: everything that belongs to it and that a creature does not have, such as items, quests,
 * spells, companions and money. Subjects with rules of their own have their own class, such as {@link Skills},
 * {@link Experience} and {@link Recovery}.
 *
 * <p>Changes when: a character can have or remember something new. Saving it is up to {@code CharacterStore}.
 * <p>Works with: {@link WorldSession} (its client; null while it is offline), {@link Unit} (what it shares with
 * creatures), {@code PlayerPersist} (copies it for a save), {@code Companion} (its companions), {@link Group} (its
 * party).
 */
public final class Player extends Unit {
    public final Rage rageGains = new Rage(this);
    public final Drunkenness drunkenness = new Drunkenness(this);
    public final AmmoHaste ammoHaste = new AmmoHaste();
    public final Skills skills = new Skills(this);
    public final Experience experience = new Experience(this);
    public final Rest rest = new Rest(this);
    public final Recovery recovery = new Recovery(this);
    public final WeaponPower weaponPower = new WeaponPower(this);
    public final Duel duel = new Duel(this);
    public final Charms charms = new Charms(this);
    public final ComboPoints combo = new ComboPoints(this);
    public final NextSwing nextSwing = new NextSwing();
    public final LootWindows lootWindows = new LootWindows();
    public final GossipChoices gossip = new GossipChoices();
    public final HeroStats hero = new HeroStats(this);
    public final Pools pools = new Pools(this);
    public final ReputationGains reputationGains = new ReputationGains();
    public final Durability durability = new Durability(this);
    public final Outfit outfit = new Outfit(this);
    public final Armor armor = new Armor(this);
    public final SummonOffer summonOffer = new SummonOffer();
    public static final int TYPEMASK_PLAYER = 0x0019;
    public static final int AT_LOGIN_RENAME = 0x01;
    public static final int AT_LOGIN_FIRST = 0x20;
    public static final int PLAYER_CONTROLLED_DEBUFF_LIMIT = 40;
    /** ItemPrototype.h ItemClass — EquippedItemClass on proficiency spells. */
    public static final int ITEM_CLASS_WEAPON = 2;
    public static final int ITEM_CLASS_ARMOR = 4;
    public static final int EQUIPMENT_SLOT_END = 19;
    static final int INVTYPE_2HWEAPON = 17;
    static final int SUBCLASS_DAGGER = 15;
    public static final int EQUIPMENT_SLOT_MAINHAND = 15;
    public static final int EQUIPMENT_SLOT_OFFHAND = 16;
    public static final int EQUIPMENT_SLOT_RANGED = 17;
    /** Player.h INVENTORY_SLOT_BAG_0 — backpack / paper-doll in CMSG bagIndex. */
    public static final int INVENTORY_SLOT_BAG_0 = 255;
    public static final int INVENTORY_SLOT_BAG_START = 19;
    public static final int INVENTORY_SLOT_BAG_END = 23;
    public static final int INVENTORY_SLOT_ITEM_START = 23;
    public static final int INVENTORY_SLOT_ITEM_END = 39;
    public static final int BANK_SLOT_ITEM_START = 39;
    public static final int BANK_SLOT_ITEM_END = 67;
    /** Player.h BANK_SLOT_BAG_START / BANK_SLOT_BAG_END. */
    public static final int BANK_SLOT_BAG_START = 67;
    public static final int BANK_SLOT_BAG_END = 74;
    public static final int POWER_MANA = 0;
    public static final int POWER_RAGE = 1;
    public static final int POWER_RAGE_MAX = 1000;
    /** SharedDefines.h POWER_ENERGY / POWER_ENERGY_DEFAULT (Unit::GetCreatePowers for players). */
    public static final int POWER_ENERGY = 3;
    public static final int POWER_ENERGY_MAX = 100;
    /** ChrClasses unused TBC id — classless mode when ClasslessConfig.enabled. */
    public static final int CLASS_CLASSLESS = 6;
    /** ChrClasses.dbc. CLASSMASK_WAND_USERS in SharedDefines.h. spec/03-protocol/enums.md */
    public static final int CLASS_WARRIOR = 1;
    public static final int CLASS_PALADIN = 2;
    public static final int CLASS_HUNTER = 3;
    public static final int CLASS_ROGUE = 4;
    public static final int CLASS_PRIEST = 5;
    public static final int CLASS_SHAMAN = 7;
    public static final int CLASS_MAGE = 8;
    public static final int CLASS_WARLOCK = 9;
    public static final int CLASS_DRUID = 11;
    public static final int PLAYER_FLAGS_GHOST = 0x00000010;
    /** Player.h PLAYER_FLAGS_PVP_DESIRED — permanent PvP preference. */
    public static final int PLAYER_FLAGS_PVP_DESIRED = 0x00000200;
    /** Player.h PLAYER_FLAGS_HIDE_HELM. */
    public static final int PLAYER_FLAGS_HIDE_HELM = 0x00000400;
    /** Player.h PLAYER_FLAGS_HIDE_CLOAK. */
    public static final int PLAYER_FLAGS_HIDE_CLOAK = 0x00000800;
    /** Player.h PLAYER_FLAGS_TAXI_BENCHMARK — /timetest. */
    public static final int PLAYER_FLAGS_TAXI_BENCHMARK = 0x00020000;
    /** Player.h PLAYER_FIELD_BYTES_OFFSET_ACTION_BAR_TOGGLES. */
    public static final int PLAYER_FIELD_BYTES_OFFSET_ACTION_BAR_TOGGLES = 2;
    /** Player.h PLAYER_FIELD_BYTES_OFFSET_FLAGS (byte 0). */
    public static final int PLAYER_FIELD_BYTES_OFFSET_FLAGS = 0;
    /** Player.h PLAYER_FIELD_BYTE_CONTROLLING_PET — SetPet / Unsummon. */
    public static final int PLAYER_FIELD_BYTE_CONTROLLING_PET = 0x01;
    /** Player.h PLAYER_FIELD_BYTE_TRACK_STEALTHED — Detect Trap / Track Hidden. */
    public static final int PLAYER_FIELD_BYTE_TRACK_STEALTHED = 0x02;

    public WorldSession session;
    public int accountId;
    /** {@code character_declined_name}, five cases; null if unset. */
    public String[] declinedNames;
    public long selection;
    /** The NPC whose window it opened last, and until when that one waits. */
    public long talkingTo;
    public long talkUntilMs;
    /** Unit guid Auto Shot keeps firing at. Updated from the cast and from {@link #selection}. */
    public long autoShotTarget;
    public final RangedRepeat repeat = new RangedRepeat();
    /** True while Auto Shot has swapped this hunter into a melee swing. */
    public boolean rangedMeleeSwing;
    public long lootGuid;
    /** What the last bobber brought up, while its loot window is open. */
    public org.tbc.world.loot.LootBag caught;
    /** Quest chests whose sparkle was already removed for this player. */
    public final Set<Long> chestSparkleCleared = new HashSet<>();
    public int race;
    public int clazz;
    public int gender;

    /**
     * No {@code character_reputation} rows were stored, so rewarded quests have not been
     * applied to the reputation list yet.
     */
    public boolean reputationBackfillFromQuests;

    /** Reputation with this faction alone; ReputationGains also tells the client and lets others share. */
    public void modifyReputation(int factionId, int amount) {
        if (factionId <= 0 || amount == 0) {
            return;
        }
        reputations.add(factionId, amount);
    }

    public int reputationStanding(int factionId) {
        return reputations.total(factionId);
    }

    /** What the character wears now. */
    public WornKinds worn = WornKinds.NOTHING;

    private int weaponProficiency;
    private int armorProficiency;

    public int weaponProficiency() {
        return weaponProficiency;
    }

    public int armorProficiency() {
        return armorProficiency;
    }

    /** CMaNGOS Player::AddWeaponProficiency. One-Handed Axes 196 mask 1. */
    public void addWeaponProficiency(int mask) {
        weaponProficiency |= mask;
    }

    /** Clear weapon proficiency bits (tests / unlearn paths). */
    public void clearWeaponProficiency(int mask) {
        weaponProficiency &= ~mask;
    }

    /** CMaNGOS Player::AddArmorProficiency. Plate Mail 750 mask 16. */
    public void addArmorProficiency(int mask) {
        armorProficiency |= mask;
    }

    /** Clear armor proficiency bits (tests / unlearn paths). */
    public void clearArmorProficiency(int mask) {
        armorProficiency &= ~mask;
    }
    public int skin, face, hairStyle, hairColor, facialHair;
    public int money;
    /** The own beast or demon that is not out, while a companion has its place in {@link #pet}. */
    public Pet waitingPet;
    /** The stable: how many places are bought, and the beasts in them. */
    public static final int STABLE_SLOTS = 2;
    public int stableSlots;
    public final Pet[] stabled = new Pet[STABLE_SLOTS];

    /** The own beast or demon, out or not, also while companions are out. */
    public Pet ownPet() {
        return petIsCompanion() || pet != null && pet.enslaved ? waitingPet : pet;
    }

    /** What the player commands apart from companions: the own pet, or the creature that a charm holds. */
    public Pet controlledPet() {
        return pet != null && pet.enslaved ? pet : ownPet();
    }

    /** {@code own} takes the place of the own pet. One that is out also takes {@link #pet} from a companion. */
    public void setOwnPet(Pet own) {
        if (petIsCompanion() && (own == null || !own.summoned)) {
            waitingPet = own;
        } else {
            pet = own;
            waitingPet = null;
        }
    }

    /** {@link #pet} stands for a companion: there is no own pet out, or the companion is acting. */
    public boolean petIsCompanion() {
        if (pet == null) {
            return false;
        }
        if (companion != null && companion.pet() == pet) {
            return true;
        }
        for (org.tbc.world.companion.Companion c : companions) {
            if (c != null && c.pet() == pet) {
                return true;
            }
        }
        return false;
    }

    /** What CompanionPartyBar was last told: the own pet is out, so the pet bar is shown. */
    public boolean ownPetTold;

    /** Copper paid for the last talent reset (characters.resettalents_cost) and when, in unix seconds. */
    public int talentResetCost;
    public long talentResetSec;
    /** Assay Ore crafts this session (throughput cap). */
    public int coinFromOreCrafts;
    /** CMaNGOS m_Played_time[PLAYED_TIME_TOTAL / PLAYED_TIME_LEVEL]. */
    public int totalPlayedTime;
    public int levelPlayedTime;
    public int cinematic;
    public int atLogin;
    public int difficulty;
    /** CMaNGOS m_bgData.joinPos — saved when porting into a BG. */
    public int bgEntryMap;
    public float bgEntryX, bgEntryY, bgEntryZ, bgEntryO;
    public boolean hasBgEntry;
    public int guildId;
    /** CMaNGOS m_enteredInstances — account hourly new-instance cap (Player.h). */
    public static final int NEW_INSTANCE_LIMIT_PER_HOUR = 5;
    public final java.util.Map<Integer, Long> enteredInstances = new java.util.HashMap<>();
    public int guildIdInvited;
    /** Guild::GetGuildInviter — who sent the pending invite. */
    public long guildInviterGuid;
    public int guildRank;
    public int guildRankRights;
    public boolean guildLeader;
    public int gmLevel;
    /** .gm on (Player::SetGameMaster): sees INVISIBLE creatures, PLAYER_FLAGS_GM set. */
    public boolean gmMode;
    public int team; // 67 horde / 469 alliance
    public int bindMap, bindZone;
    public float bindX, bindY, bindZ;

    /** CMaNGOS Player::RelocateToHomebind — map + position at the hearth. */
    public void relocateToHomebind() {
        mapId = bindMap;
        zoneId = bindZone;
        relocate(bindX, bindY, bindZ, o);
    }

    /** CMaNGOS Player::SetHomebindToLocation — hearth map/area/xyz. */
    public void setHomebindToLocation(int mapId, int areaId, float x, float y, float z) {
        bindMap = mapId;
        bindZone = areaId;
        bindX = x;
        bindY = y;
        bindZ = z;
        dirty = true;
    }
    public boolean online;
    public boolean ghost;
    /** For the auras that belong to an area: when to look again, and what was so the last time. */
    public long areaLookMs;
    public int areaState;
    /** Buffs that end when the item is taken off. */
    public final java.util.Set<Integer> wornAuras = new java.util.HashSet<>();
    /** The killer has had its kill; it ends with the first health this player gets back. */
    public boolean laidDown;
    /** Alive when the world last looked. */
    public boolean breathed;
    public long ghostTimeMs;
    /** CMaNGOS IsBeingTeleportedFar: SMSG_NEW_WORLD sent, MSG_MOVE_WORLDPORT_ACK not yet received. */
    public boolean teleportPending;
    public final FallHeight fall = new FallHeight();
    public final MirrorTimers bars = new MirrorTimers();
    /** World clock of the next look at what came into view and what left it. */
    public long nextLookMs;
    /** 0 = inactive; else wall clock when KillPlayer timer forces repop. */
    public long deathTimerEndsAtMs;
    public final java.util.Set<Long> afkReporterGuids = new java.util.HashSet<>();
    public long logoutAtMs;
    public boolean logoutRequest;
    public final int[] actionButtons = new int[132];
    public final List<Integer> spells = new ArrayList<>();
    /** Spirit of Redemption: a deadly blow fell in this step, or the priest is a spirit now. */
    public enum Redemption { NONE, STRUCK, SPIRIT }

    public Redemption redemption = Redemption.NONE;
    /** Darkmoon Card: Twisting Nether: whether it was asked for the next death, and what it said. */
    public boolean netherRolled;
    public boolean netherHelps;
    /** Cheat Death and Spirit of Redemption: how much of a deadly blow does not reach the player; null without them. */
    public java.util.function.IntUnaryOperator deathWard;
    /** WorldObject::m_GCDCatMap / m_cooldownMap — not persisted across the in-memory snapshot (GCD is 1.5 s). */
    public final org.tbc.world.spell.SpellCooldowns cooldowns = new org.tbc.world.spell.SpellCooldowns();
    public final int[] tut = new int[8];
    public final Map<Integer, Item> items = new HashMap<>();
    /** ON_EQUIP spells currently applied from paper-doll (Player::ApplyItemEquipSpell). */
    private final Set<Integer> itemEquipSpellIds = new HashSet<>();
    /** CMaNGOS ReputationMgr list-id flags for SMSG_INITIALIZE_FACTIONS. */
    public final ReputationMgr reputations = new ReputationMgr();
    public final List<Integer> knownTitles = new ArrayList<>();
    public int honorPoints;
    public int arenaPoints;
    public int watchedFaction;
    public int powerType;
    public int displayId;
    public boolean dirty;
    public int nextSaveMs;
    public int timeSyncCounter;
    public long nextTimeSyncMs;
    /** CMaNGOS WorldSession order counter — SMSG_FORCE_* orders the client ACKs in sequence (movement.md). */
    private int moveOrderCounter;
    public int zoneClient;
    /** Zone whose living situation this session has entered. Not persisted. */
    public int livingZone;
    public Pet pet;
    /** Every demon a warlock has had, by creature entry: what it learned stays with it. */
    public final Map<Integer, Pet> demons = new java.util.TreeMap<>();
    /** What fights beside it or follows it without obeying: treants, elementals, a small pet. */
    public final List<Pet> guardians = new ArrayList<>();
    /**
     * Offline-character companions (gated by CompanionConfig). Slots 0 and 2 stand on the
     * left-rear ray, 1 and 3 on the right-rear ray, unless {@link #lineupSet} places them
     * by lineup index on that same V.
     * {@link #companion} always mirrors {@code companions[0]}.
     */
    /** The first four are the party of the player; the others only come along in a {@link #companionRaid}. */
    public final org.tbc.world.companion.Companion[] companions = new org.tbc.world.companion.Companion[9];

    public final org.tbc.world.companion.GroupQuestLog groupQuestLog = new org.tbc.world.companion.GroupQuestLog();

    public boolean hasCompanions() {
        return java.util.Arrays.stream(companions).anyMatch(java.util.Objects::nonNull);
    }
    /** Custom: a raid of ten for one player. Off after a login. See docs/features/companion-raid.md. */
    public boolean companionRaid;
    /** Place in the left-to-right companion V. Set with {@link #lineupSet}. */
    public int lineupIndex;
    /** When set, follow distance is {@code lineupIndex} relative to the current player on the V. */
    public boolean lineupSet;
    /** Saves a companion character after their quest log is mirrored from the owner. */
    private java.util.function.Consumer<Player> companionProgressSave;

    public void rememberCompanionSave(java.util.function.Consumer<Player> save) {
        companionProgressSave = save;
    }

    public void saveCompanionProgress(Player snap) {
        if (companionProgressSave != null) {
            companionProgressSave.accept(snap);
        }
    }

    /** Saves this character after an aura on their companion body changes. */
    private java.util.function.Consumer<Player> selfSave;

    public void rememberSelfSave(java.util.function.Consumer<Player> save) {
        selfSave = save;
    }

    /** Companion snapshot changed (aura on its body, XP): saved by CompanionSaves.flush, not in the same call. */
    public boolean companionSavePending;
    /** Earliest world time of the next deferred companion save (CompanionSaves.MIN_INTERVAL_MS apart). */
    public long nextCompanionSaveMs;

    public void saveSelf() {
        if (selfSave != null) {
            selfSave.accept(this);
        }
    }
    /** Who of the owner and the summoned companions is next for a quest item. Not persisted. */
    public int questLootTurn;
    /** Slot-0 (left) companion; always equals {@code companions[0]}. */
    public org.tbc.world.companion.Companion companion;
    private Item spellItemTarget;
    public Group group;
    public TradeData trade;
    public final List<Friend> friends = new ArrayList<>();
    public String motdLine = "";
    public final Map<Integer, Item> buyback = new HashMap<>();
    public final int[] questLogId = new int[25];
    public final int[] questLogState = new int[25];
    /** PLAYER_QUEST_LOG_n_3 bytes: four kill/cast counters (SetQuestSlotCounter). */
    public final int[][] questLogCounts = new int[25][4];
    /** QuestStatusData.m_explored, for a quest that also asks for creatures; else the first count keeps it. */
    public final boolean[] questLogEvent = new boolean[25];
    /** QuestStatusData.m_itemcount[0..3] — not packed into PLAYER_QUEST_LOG counters. */
    public final int[][] questLogItemCount = new int[25][4];
    /** {@code character_finished_quest}: quests turned in, no longer in the log. */
    public final Set<Integer> rewardedQuests = new HashSet<>();
    public final Set<Integer> dailyQuestDone = new HashSet<>();
    public final long[] questExpiry = new long[25];
    /** Buttons that react to combat: Revenge, Overpower, Kill Command, Victory Rush. */
    public final org.tbc.world.combat.Reactives reactives = new org.tbc.world.combat.Reactives(this);
    /** What {@link org.tbc.world.combat.SheetChances} last put in the crit, dodge, parry and block fields. */
    public final float[] sheetBase = new float[13];
    /** The part of the dodge, parry and block fields that is defense skill: the hit table counts that skill itself. */
    public float defenseShown;
    public final AttackTimes attackTimes = new AttackTimes(this);
    public final RangedWeapon ranged = new RangedWeapon(this);
    /** Percent of haste rating that is in UNIT_MOD_CAST_SPEED now. */
    private float castHaste;

    public int selectedTitle;
    public boolean pvpFlagged;
    /** Sanctuary zone — HandleTogglePvP ignores (AREA_FLAG_SANCTUARY stand-in until AreaTable). */
    public boolean pvpSanctuary;
    /** The enemy this player got into a fight with last, also when the player does not swing at it. */
    public long engagedGuid;

    /** Whom companions help against: what the player hits, else what the player is in a fight with. */
    public long foeGuid() {
        return victim != 0 ? victim : engagedGuid;
    }
    public Corpse corpse;
    public long deleteDateMs;
    /** Pending resurrect from SMSG_RESURRECT_REQUEST (Player.cpp m_resurrect*). */
    public long resurrectGuid;
    public int resurrectMap;
    public float resurrectX, resurrectY, resurrectZ;
    public int resurrectHealth;
    public int resurrectMana;

    /** CMaNGOS Player::AddResurrectRequest — pending SMSG_RESURRECT_REQUEST data. */
    /** CMaNGOS Player::IsAtGroupRewardDistance — MaxGroupXPDistance 74 yd (mangosd.conf). */
    public static final float GROUP_XP_DISTANCE_YARDS = 74f;

    public boolean isAtGroupRewardDistance(Creature source) {
        if (source == null || mapId != source.mapId) {
            return false;
        }
        float dx = x - source.x;
        float dy = y - source.y;
        float dz = z - source.z;
        return dx * dx + dy * dy + dz * dz <= GROUP_XP_DISTANCE_YARDS * GROUP_XP_DISTANCE_YARDS;
    }

    public void addResurrectRequest(long casterGuid, int mapId, float x, float y, float z, int health, int mana) {
        if (resurrectGuid != 0) {
            return;
        }
        resurrectGuid = casterGuid;
        resurrectMap = mapId;
        resurrectX = x;
        resurrectY = y;
        resurrectZ = z;
        resurrectHealth = health;
        resurrectMana = mana;
    }
    public int taxiPath;
    public TaxiRide taxiRide;
    /** Finds the way while fear or confusion moves this player. It stands on no map. */
    public Creature runner;
    /** Until the runner looks for what came into view. */
    public int revealInMs;
    public final CombatRun combatRun = new CombatRun();
    /** UNIT_FLAG_IN_COMBAT as the clients last got it. */
    public boolean combatShown;
    private int lastPlayMusic;
    private int lastPlaySound;
    private Player recruitingFriend;
    private int lastTotemCreatedSlot;
    private long lastTotemCreatedGuid;
    public final int[] taxiMask = new int[16];
    public boolean mounted;
    public String lfgComment = "";
    public int instanceId;
    public int bgTypeId;
    public String guildName = "";
    public Item guildBankItem;
    public boolean looking;
    /** CMaNGOS LfgInfo.autojoin — CMSG_LFG_SET_AUTOJOIN / CLEAR_AUTOJOIN. */
    public boolean lfgAutoJoin;
    public boolean channeling;
    /** A cast bar runs; see SpellCastBar. */
    public boolean castBar;
    /** The channeled spell while {@link #channeling}. */
    public int channelSpell;
    /** CMaNGOS Unit::GetChannelObject — Tame Beast 13481 TARGET_UNIT_CHANNEL_TARGET. */
    public long channelGuid;

    /** Client guid of the item whose spell is being cast (CMSG_USE_ITEM); 0 otherwise. */
    public long castItemGuid;

    /** CMaNGOS Unit::InterruptSpell — stop current channeled/generic cast. */
    public void interruptCast() {
        channeling = false;
        channelGuid = 0L;
    }
    public int afkReports;
    public int arenaTeam;
    public int arenaTeamId2, arenaTeamId3, arenaTeamId5;
    /** Pending arena invite team id (Player::m_ArenaTeamIdInvited). */
    public int arenaTeamIdInvited;
    public int honorToday;
    public int honorYesterday;
    public int yesterdayContrib;
    public final long[] totems = new long[4];

    /** CMaNGOS Totem::UnSummon on every MAX_TOTEM_SLOT. */
    public void destroyAllTotems() {
        Arrays.fill(totems, 0);
    }
    public float lastAckSpeed;
    /** Last CMSG_MOVE_SPLINE_DONE movementCounter (movement.md). */
    public int lastSplineDoneCounter;

    /** CMaNGOS m_createStats / GetCreateHealth — player_levelstats + player_classlevelstats for the level. */
    final int[] createStats = new int[5];
    LevelStats levelStats;
    /** What worn items and their enchants add. Replaced at every gear change. */
    public GearPower gear = new GearPower();
    /** An enchant on a worn item came or went: the next tick adds everything up again. */
    public boolean gearStale;
    /** CMaNGOS HostileRefManager links — creatures that currently track this player. */
    private final List<ThreatManager> hostileThreatManagers = new ArrayList<>();
    /** CMaNGOS Player::m_spellMods — ADD_FLAT / ADD_PCT modifier lists. */
    private final org.tbc.world.spell.SpellModifiers spellMods = new org.tbc.world.spell.SpellModifiers();

    /** Passive spells that are in effect: one bit for each weapon they count for, or 0 when they are not about weapons. */
    public final java.util.Map<Integer, Integer> passives = new java.util.HashMap<>();
    /** What they were chosen by. */
    public int passivesState;
    /** The level that their amounts were counted for. */
    public int passivesLevel;
    /** Spells whose cooldown begins in this step, because their aura ended. */
    public final java.util.Set<Integer> endedNow = new java.util.LinkedHashSet<>();

    public org.tbc.world.spell.SpellModifiers spellMods() {
        return spellMods;
    }

    /**
     * CMaNGOS Player::InitStatsForLevel (the level-stats subset): remember the create values, then
     * write BASE_HEALTH/BASE_MANA/STAT0-4, armor = agi * 2, max health from stamina, max mana from
     * intellect, PLAYER_NEXT_LEVEL_XP and the regen rates (UpdateManaRegen); health and mana full.
     */
    public void initStatsForLevel(LevelStats ls) {
        levelStats = ls;
        LevelStats.ClassLevel cl = ls.classLevel(clazz, level);
        LevelStats.Stats st = ls.stats(race, clazz, level);
        pools.createHealth = cl.baseHealth();
        pools.createMana = cl.baseMana();
        experience.nextLevelXp = ls.xpForLevel(level);
        for (int i = 0; i < 5; i++) {
            createStats[i] = st.stat(i);
        }
        // UpdateManaRegen: interrupt = mp5 + spirit×MOD_MANA_REGEN_INTERRUPT%; no Meditation → 0.
        recovery.manaRegenInterruptPerSecond = 0f;
        applyLevelStats();
        setInt(UpdateFields.UNIT_FIELD_HEALTH, maxHealth());
        setInt(UpdateFields.UNIT_FIELD_POWER1, getInt(UpdateFields.UNIT_FIELD_MAXPOWER1));
        setInt(UpdateFields.UNIT_FIELD_POWER4, getInt(UpdateFields.UNIT_FIELD_MAXPOWER4));
    }

    @Override
    public boolean playerControlled() {
        return true;
    }

    /** CMaNGOS addHatedBy — remember creature ThreatManagers that track this player. */
    public void registerHostileThreatManager(ThreatManager tm) {
        if (tm != null && !hostileThreatManagers.contains(tm)) {
            hostileThreatManagers.add(tm);
        }
    }

    /** CMaNGOS HostileRefManager::threatTemporaryFade over all hostile links. {@code self}: this, or its body as a companion. */
    public void threatTemporaryFadeAll(Unit self, float amount, boolean apply) {
        for (ThreatManager tm : hostileThreatManagers) {
            tm.threatTemporaryFade(self, amount, apply);
        }
    }

    /**
     * Classless create stats from {@code ClasslessConfig} HP/mana + race-average abilities.
     * Opens mana + rage + energy pools; wires XP bar ({@code PLAYER_NEXT_LEVEL_XP}) via LevelStats.
     */
    public void applyClasslessCreateStats(int hp, int mana, int str, int agi, int sta, int inte, int spi) {
        applyClasslessCreateStats(LevelStats.defaults(), hp, mana, str, agi, sta, inte, spi);
    }

    public void applyClasslessCreateStats(LevelStats ls, int hp, int mana, int str, int agi, int sta, int inte, int spi) {
        pools.createHealth = hp;
        pools.createMana = mana;
        createStats[0] = str;
        createStats[1] = agi;
        createStats[2] = sta;
        createStats[3] = inte;
        createStats[4] = spi;
        powerType = POWER_MANA;
        if (ls == null) {
            ls = LevelStats.defaults();
        }
        levelStats = ls;
        if (level < 1) {
            level = 1;
        }
        experience.nextLevelXp = ls.xpForLevel(level);
        recovery.manaRegenInterruptPerSecond = 0f;
        applyLevelStats();
        setInt(UpdateFields.UNIT_FIELD_MAXPOWER2, POWER_RAGE_MAX);
        setInt(UpdateFields.UNIT_FIELD_POWER2, 0);
        setInt(UpdateFields.UNIT_FIELD_MAXPOWER4, POWER_ENERGY_MAX);
        setInt(UpdateFields.UNIT_FIELD_POWER4, POWER_ENERGY_MAX);
        setInt(UpdateFields.UNIT_FIELD_HEALTH, maxHealth());
        setInt(UpdateFields.UNIT_FIELD_POWER1, getInt(UpdateFields.UNIT_FIELD_MAXPOWER1));
    }

    /** Re-writes the level-stat fields from the remembered create values (also after a persist copy). */
    private void applyLevelStats() {
        if (pools.createHealth == 0) {
            return;
        }
        setInt(UpdateFields.UNIT_FIELD_BASE_HEALTH, pools.createHealth);
        setInt(UpdateFields.UNIT_FIELD_BASE_MANA, pools.createMana);
        for (int i = 0; i < 5; i++) {
            base(UpdateFields.UNIT_FIELD_STAT0 + i, createStats[i]);
        }
        armor.withoutItems();
        pools.gearHealth = 0;
        pools.gearMana = 0;
        // Unit::UpdateMaxPower(POWER_MANA): create mana + intellect bonus; basemana 0 keeps the bar hidden.
        if (pools.createMana == 0) {
            base(UpdateFields.UNIT_FIELD_MAXPOWER1, 0);
        }
        pools.recalculateMaxHealthFromStamina();
        pools.recalculateMaxManaFromIntellect();
        // InitStatsForLevel SetMaxPower(GetCreatePowers) — only the class's own bar is shown by the client.
        if (powerType == POWER_RAGE) {
            setInt(UpdateFields.UNIT_FIELD_MAXPOWER2, POWER_RAGE_MAX);
        }
        if (powerType == POWER_ENERGY) {
            setInt(UpdateFields.UNIT_FIELD_MAXPOWER4, POWER_ENERGY_MAX);
        }
        if (clazz == CLASS_CLASSLESS) {
            setInt(UpdateFields.UNIT_FIELD_MAXPOWER2, POWER_RAGE_MAX);
            setInt(UpdateFields.UNIT_FIELD_MAXPOWER4, POWER_ENERGY_MAX);
        }
        setInt(UpdateFields.PLAYER_NEXT_LEVEL_XP, experience.nextLevelXp);
        setInt(UpdateFields.PLAYER_XP, experience.xp);
        recovery.updateManaRegen();
        // InitStatsForLevel: zero POS/NEG, PCT=1.00 for MAX_SPELL_SCHOOL (client $SPH / PaperDoll).
        for (int i = 0; i < 7; i++) {
            setInt(UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_POS + i, 0);
            setInt(UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_NEG + i, 0);
            setFloat(UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_PCT + i, 1.0f);
        }
    }

    /**
     * CMaNGOS Player::UpdateSpellDamageBonus — advertised spell damage for client tip tokens
     * ({@code $SPH} = holy = school 1). Combat SoR reads {@link #holySpellPower()}.
     */
    public void updateSpellDamageBonusDone(int holy, int fire, int nature, int frost, int shadow, int arcane) {
        setInt(UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_POS + 1, holy + damageDone.spellDamageBuffs(2));
        setInt(UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_POS + 2, fire + damageDone.spellDamageBuffs(4));
        setInt(UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_POS + 3, nature + damageDone.spellDamageBuffs(8));
        setInt(UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_POS + 4, frost + damageDone.spellDamageBuffs(16));
        setInt(UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_POS + 5, shadow + damageDone.spellDamageBuffs(32));
        setInt(UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_POS + 6, arcane + damageDone.spellDamageBuffs(64));
    }

    /** Player::GetRatingBonusValue: what a rating is worth at this level, in percent or in points of skill. */
    public float ratingBonus(int rating) {
        return CombatRatings.bonusValue(getInt(UpdateFields.PLAYER_FIELD_COMBAT_RATING_1 + rating), rating, level);
    }

    /** Player::ApplyRatingMod(CR_HASTE_SPELL). True when the cast speed changed. */
    public boolean refreshCastHaste() {
        float now = ratingBonus(CombatRatings.CR_HASTE_SPELL);
        if (now == castHaste) {
            return false;
        }
        applyPercentModFloatValue(UpdateFields.UNIT_MOD_CAST_SPEED, castHaste, true);
        applyPercentModFloatValue(UpdateFields.UNIT_MOD_CAST_SPEED, now, false);
        castHaste = now;
        return true;
    }

    /** Player::UpdateWeaponHitChances. */
    @Override
    public float weaponHitChance(int attackType) {
        return super.weaponHitChance(attackType) - FreeEquipment.hitPenalty(this)
                + ratingBonus(attackType == RANGED_ATTACK ? CombatRatings.CR_HIT_RANGED : CombatRatings.CR_HIT_MELEE);
    }

    /** Player::UpdateSpellHitChances. */
    @Override
    public float spellHitChance() {
        return super.spellHitChance() + ratingBonus(CombatRatings.CR_HIT_SPELL) - FreeEquipment.hitPenalty(this);
    }

    /** CMaNGOS RestoreOriginalFaction → setFactionForRace(getRace()). */
    @Override
    public void restoreOriginalFaction() {
        int race = getInt(UpdateFields.UNIT_FIELD_BYTES_0) & 0xFF;
        setFaction(org.tbc.world.content.ChrStatic.race(race).faction());
    }

    @Override
    public int spellBaseDamageBonusDone(int schoolMask) {
        return super.spellBaseDamageBonusDone(schoolMask) + gear.spellDamage(schoolMask);
    }

    @Override
    public int spellBaseHealingBonusDone(int schoolMask) {
        return super.spellBaseHealingBonusDone(schoolMask) + gear.healing;
    }

    /** Holy school advertised bonus ({@code $SPH} / SoR coeff). */
    public int holySpellPower() {
        return getInt(UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_POS + 1)
                + getInt(UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_NEG + 1);
    }

    /**
     * CMaNGOS Player::_ApplyItemBonuses (primary stats + armor) then UpdateStats
     * STAT_STAMINA → Unit::UpdateMaxHealth and STAT_INTELLECT → UpdateMaxPower(POWER_MANA).
     * STAT0–4, RESISTANCES, MAXHEALTH, and MAXPOWER1 from create stats plus the equipped-item
     * totals. Idempotent; the caller recomputes the extras. Armor is twice the
     * agility, buffs included, plus item armor. Mana classes only (createMana 0 keeps the bar hidden).
     */
    public void applyGearBonuses(int stamina, int armor, int agility, int strength, int intellect, int spirit) {
        applyGearBonuses(stamina, armor, agility, strength, intellect, spirit, 0, 0);
    }

    /**
     * Same as {@link #applyGearBonuses(int, int, int, int, int, int)} plus ITEM_MOD_HEALTH /
     * ITEM_MOD_MANA ({@code HandleStatModifier(UNIT_MOD_HEALTH/MANA)}).
     */
    public void applyGearBonuses(int stamina, int armor, int agility, int strength, int intellect, int spirit,
            int itemHealth, int itemMana) {
        base(UpdateFields.UNIT_FIELD_STAT0, createStats[0] + strength);
        base(UpdateFields.UNIT_FIELD_STAT1, createStats[1] + agility);
        base(UpdateFields.UNIT_FIELD_STAT2, createStats[2] + stamina);
        base(UpdateFields.UNIT_FIELD_STAT3, createStats[3] + intellect);
        base(UpdateFields.UNIT_FIELD_STAT4, createStats[4] + spirit);
        this.armor.ofItems(armor);
        pools.gearHealth = itemHealth;
        pools.gearMana = itemMana;
        pools.recalculateMaxHealthFromStamina();
        pools.recalculateMaxManaFromIntellect();
    }

    /** What level and gear give a field; the auras on it stay. */
    public void base(int field, int value) {
        applied.scaled.base(this, field, value);
    }

    /**
     * Player::ApplyItemEquipSpell / RemoveAurasDueToItemSpell — apply ON_EQUIP spells
     * that are on the paper-doll and clear those that left it. Does not touch cast auras.
     */
    public void syncItemEquipAuras(Set<Integer> wanted) {
        for (int id : new ArrayList<>(itemEquipSpellIds)) {
            if (!wanted.contains(id)) {
                int slot = AuraSlots.slotOf(this, id);
                if (slot >= 0) {
                    AuraSlots.clearVisible(this, slot);
                }
                itemEquipSpellIds.remove(id);
            }
        }
        for (int id : wanted) {
            itemEquipSpellIds.add(id);
            if (AuraSlots.slotOf(this, id) < 0) {
                AuraSlots.applyVisible(this, id, level, 1);
            }
        }
    }

    /** Persist copy (CharacterStore snapshot) — the create values are not update fields the DB stores. */
    public void copyCreateStatsFrom(Player src) {
        levelStats = src.levelStats;
        pools.createHealth = src.pools.createHealth;
        pools.createMana = src.pools.createMana;
        experience.nextLevelXp = src.experience.nextLevelXp;
        recovery.manaRegenInterruptPerSecond = src.recovery.manaRegenInterruptPerSecond;
        System.arraycopy(src.createStats, 0, createStats, 0, 5);
        hero.heroStats.copyFrom(src.hero.heroStats);
        hero.heroTrainerTiers.replaceWith(src.hero.heroTrainerTiers.all());
    }

    public Player() {
        super(UpdateFields.PLAYER_END, TYPEID_PLAYER);
        setInt(UpdateFields.OBJECT_FIELD_TYPE, TYPEMASK_PLAYER);
        setFloat(UpdateFields.OBJECT_FIELD_SCALE_X, 1.0f);
        setFloat(UpdateFields.UNIT_MOD_CAST_SPEED, 1.0f);
        setInt(UpdateFields.UNIT_FIELD_FLAGS, UNIT_FLAG_PLAYER_CONTROLLED);
        setInt(UpdateFields.PLAYER_FIELD_WATCHED_FACTION_INDEX, -1);
        setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME, 2000);
        setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME + 1, 2000);
        setInt(UpdateFields.UNIT_FIELD_RANGEDATTACKTIME, 2000);
    }

    public void applyCreateFields() {
        applied.scaled.forget();
        setGuid(UpdateFields.OBJECT_FIELD_GUID, guid);
        setInt(UpdateFields.OBJECT_FIELD_TYPE, TYPEMASK_PLAYER);
        setFloat(UpdateFields.OBJECT_FIELD_SCALE_X, 1.0f);
        int bytes0 = (race & 0xFF) | ((clazz & 0xFF) << 8) | ((gender & 0xFF) << 16) | ((powerType & 0xFF) << 24);
        setInt(UpdateFields.UNIT_FIELD_BYTES_0, bytes0);
        int pb = (skin & 0xFF) | ((face & 0xFF) << 8) | ((hairStyle & 0xFF) << 16) | ((hairColor & 0xFF) << 24);
        setInt(UpdateFields.PLAYER_BYTES, pb);
        int pb2 = (facialHair & 0xFF) | (Rest.REST_STATE_NORMAL << 24);
        setInt(UpdateFields.PLAYER_BYTES_2, pb2);
        setInt(UpdateFields.PLAYER_BYTES_3, gender & 0xFF);
        // SHEATH_STATE_UNARMED (0): client draws equipped weapons/shield on back/hip until CMSG_SETSHEATHED.
        int shapeshift = shapeshiftForm();
        setInt(UpdateFields.UNIT_FIELD_BYTES_2,
                (PLAYER_CONTROLLED_DEBUFF_LIMIT << 8) | (shapeshift << 24));
        setInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE, faction);
        setInt(UpdateFields.UNIT_FIELD_DISPLAYID, displayId);
        setInt(UpdateFields.UNIT_FIELD_NATIVEDISPLAYID, displayId);
        setInt(UpdateFields.UNIT_FIELD_FLAGS, UNIT_FLAG_PLAYER_CONTROLLED);
        setFloat(UpdateFields.UNIT_MOD_CAST_SPEED, 1.0f);
        castHaste = 0f;
        setInt(UpdateFields.UNIT_FIELD_LEVEL, level);
        setInt(UpdateFields.PLAYER_FIELD_COINAGE, money);
        setInt(UpdateFields.PLAYER_FIELD_WATCHED_FACTION_INDEX, watchedFaction);
        applyLevelStats();
        // After NEXT_LEVEL_XP is live — publish rest byte + PLAYER_REST_STATE_EXPERIENCE.
        rest.setRestBonus(rest.restBonus);
        skills.applyLanguageSkills();
        movement.x = x;
        movement.y = y;
        movement.z = z;
        movement.o = o;
        outfit.applyEquippedVisuals();
    }

    public static final int PLAYER_EXPLORED_ZONES_SIZE = 128;

    /**
     * CMaNGOS Player::CheckAreaExploreAndOutdoor — set PLAYER_EXPLORED_ZONES bit for the map area
     * exploreFlag so the client fog-of-war uncovers.
     *
     * @return field index that changed, or -1 if already known / invalid
     */
    public int exploreAreaFlag(int areaFlag) {
        if (areaFlag == 0 || areaFlag == 0xFFFF) {
            return -1;
        }
        int offset = areaFlag / 32;
        if (offset >= PLAYER_EXPLORED_ZONES_SIZE) {
            return -1;
        }
        int bit = 1 << (areaFlag % 32);
        int field = UpdateFields.PLAYER_EXPLORED_ZONES_1 + offset;
        int curr = getInt(field);
        if ((curr & bit) != 0) {
            return -1;
        }
        setInt(field, curr | bit);
        return field;
    }

    /** A released spirit has one health and is still dead (DEAD in CMaNGOS). */
    @Override
    public boolean alive() {
        return !ghost && super.alive();
    }

    public void setGhost(boolean g) {
        ghost = g;
        int flags = getInt(UpdateFields.PLAYER_FLAGS);
        if (g) {
            flags |= PLAYER_FLAGS_GHOST;
        } else {
            flags &= ~PLAYER_FLAGS_GHOST;
        }
        setInt(UpdateFields.PLAYER_FLAGS, flags);
    }

    /** Unit::SetPowerType: the bar of a form starts empty. The mana of a druid stays underneath it. */
    public void usePower(int type) {
        for (int bar : new int[] {POWER_RAGE, POWER_ENERGY}) {
            setInt(UpdateFields.UNIT_FIELD_POWER1 + bar, 0);
            setInt(UpdateFields.UNIT_FIELD_MAXPOWER1 + bar, bar != type ? 0
                    : bar == POWER_RAGE ? POWER_RAGE_MAX : POWER_ENERGY_MAX);
        }
        powerType = type;
        setInt(UpdateFields.UNIT_FIELD_BYTES_0, getInt(UpdateFields.UNIT_FIELD_BYTES_0) & 0xFFFFFF | type << 24);
    }

    /** ModifyPower(POWER_MANA), also under the rage or energy of a form. */
    public void gainMana(int amount) {
        int mana = getInt(UpdateFields.UNIT_FIELD_POWER1) + amount;
        setInt(UpdateFields.UNIT_FIELD_POWER1, Math.min(mana, getInt(UpdateFields.UNIT_FIELD_MAXPOWER1)));
    }

    @Override
    public int power() {
        return getInt(UpdateFields.UNIT_FIELD_POWER1 + powerType);
    }

    @Override
    public int maxPower() {
        return getInt(UpdateFields.UNIT_FIELD_MAXPOWER1 + powerType);
    }

    @Override
    public void setPower(int v) {
        int max = maxPower();
        setInt(UpdateFields.UNIT_FIELD_POWER1 + powerType, Math.max(0, Math.min(v, max == 0 ? v : max)));
    }

    public Item itemAt(int bag, int slot) {
        if (bag == INVENTORY_SLOT_BAG_0) {
            bag = 0;
        }
        for (Item it : items.values()) {
            if (it.bag == bag && it.slot == slot) {
                return it;
            }
        }
        return null;
    }

    public int firstFreeBagSlot() {
        for (int s = INVENTORY_SLOT_ITEM_START; s < INVENTORY_SLOT_ITEM_END; s++) {
            if (itemAt(0, s) == null) {
                return s;
            }
        }
        return -1;
    }

    public int firstFreeBankSlot() {
        for (int s = BANK_SLOT_ITEM_START; s < BANK_SLOT_ITEM_END; s++) {
            if (itemAt(0, s) == null) {
                return s;
            }
        }
        return -1;
    }

    public static final class Friend {
        public long guid;
        public int flags = 1;
        public String note = "";
    }

    public static final class TradeData {
        public Player partner;
        public boolean accepted;
        public int gold;
        /** Sized for companion deposit (10); live P2P only uses the first 7. */
        public final Item[] slots = new Item[10];
        /** Partner is the owner's companion snapshot (no WorldSession). */
        public boolean companionTrade;
    }

    public boolean isWandUser() {
        return clazz == CLASS_PRIEST || clazz == CLASS_MAGE || clazz == CLASS_WARLOCK;
    }

    @Override
    public boolean busyCasting() {
        return castBar || channeling;
    }

    @Override
    public Player holder() {
        return this;
    }

    /** The body that this character fights with as a companion, null for a played one. */
    public Creature standIn;

    @Override
    public int statWorth(int stat) {
        return super.statWorth(stat) + (standIn == null ? 0 : standIn.getInt(UpdateFields.UNIT_FIELD_STAT0 + stat));
    }

    @Override
    protected float powerWorth() {
        return standIn == null ? super.powerWorth() : standIn.totalAttackPowerValue();
    }

    /**
     * CMaNGOS Player::GetWeaponForAttack(OFF_ATTACK) — only ITEM_CLASS_WEAPON.
     * Shields/holdables in the offhand slot must not drive auto-attack LEFTSWING.
     */
    private boolean offHandIdle;

    /** A lost Dual Wield leaves the weapon in the off hand, where it does nothing. */
    public void setOffHandIdle(boolean idle) {
        offHandIdle = idle;
    }

    /** CMaNGOS Unit::haveOffhandWeapon: a weapon that also strikes. */
    public boolean hasOffhandWeapon() {
        if (offHandIdle) {
            return false;
        }
        for (Item it : items.values()) {
            if (it.bag == 0 && it.slot == EQUIPMENT_SLOT_OFFHAND) {
                return it.itemClass == ITEM_CLASS_WEAPON && !it.broken();
            }
        }
        return false;
    }

    public void setMoney(int copper) {
        money = Math.max(0, copper);
        setInt(UpdateFields.PLAYER_FIELD_COINAGE, money);
    }

    /** CMaNGOS Player::SetPet — PLAYER_FIELD_BYTE_CONTROLLING_PET on byte 0 of PLAYER_FIELD_BYTES. */
    public void setControllingPet(boolean on) {
        int bytes = getInt(UpdateFields.PLAYER_FIELD_BYTES);
        int shift = PLAYER_FIELD_BYTES_OFFSET_FLAGS * 8;
        int mask = PLAYER_FIELD_BYTE_CONTROLLING_PET << shift;
        setInt(UpdateFields.PLAYER_FIELD_BYTES, on ? bytes | mask : bytes & ~mask);
    }

    /** CMaNGOS HandleAuraTrackStealthed — PLAYER_FIELD_BYTE_TRACK_STEALTHED on byte 0. */
    public void setTrackingStealthed(boolean on) {
        int bytes = getInt(UpdateFields.PLAYER_FIELD_BYTES);
        int shift = PLAYER_FIELD_BYTES_OFFSET_FLAGS * 8;
        int mask = PLAYER_FIELD_BYTE_TRACK_STEALTHED << shift;
        setInt(UpdateFields.PLAYER_FIELD_BYTES, on ? bytes | mask : bytes & ~mask);
    }

    public boolean isTrackingStealthed() {
        int bytes = getInt(UpdateFields.PLAYER_FIELD_BYTES);
        int shift = PLAYER_FIELD_BYTES_OFFSET_FLAGS * 8;
        return ((bytes >>> shift) & PLAYER_FIELD_BYTE_TRACK_STEALTHED) != 0;
    }

    public boolean isControllingPet() {
        int bytes = getInt(UpdateFields.PLAYER_FIELD_BYTES);
        int shift = PLAYER_FIELD_BYTES_OFFSET_FLAGS * 8;
        return ((bytes >>> shift) & PLAYER_FIELD_BYTE_CONTROLLING_PET) != 0;
    }

    /** PLAYER_BYTES_2 byte 2. CMaNGOS GetBankBagSlotCount. */
    public int bankBagSlotCount() {
        return (getInt(UpdateFields.PLAYER_BYTES_2) >> 16) & 0xFF;
    }

    /** PLAYER_BYTES_2 byte 2. CMaNGOS SetBankBagSlotCount. */
    public void setBankBagSlotCount(int count) {
        int pb2 = getInt(UpdateFields.PLAYER_BYTES_2);
        pb2 = (pb2 & ~(0xFF << 16)) | ((count & 0xFF) << 16);
        setInt(UpdateFields.PLAYER_BYTES_2, pb2);
    }

    /**
     * CMaNGOS HandleModStealth → SetByteFlag/RemoveByteFlag(PLAYER_FIELD_BYTES2, 1, PLAYER_FIELD_BYTE2_STEALTH).
     * Player.h PLAYER_FIELD_BYTE2_STEALTH = 0x20.
     */
    public void setStealthByte(boolean apply) {
        int bytes = getInt(UpdateFields.PLAYER_FIELD_BYTES2);
        int mask = PLAYER_FIELD_BYTE2_STEALTH << 8;
        setInt(UpdateFields.PLAYER_FIELD_BYTES2, apply ? bytes | mask : bytes & ~mask);
    }

    /**
     * CMaNGOS HandleInvisibility → SetByteFlag/RemoveByteFlag(PLAYER_FIELD_BYTES2, 1, PLAYER_FIELD_BYTE2_INVISIBILITY_GLOW).
     * Player.h PLAYER_FIELD_BYTE2_INVISIBILITY_GLOW = 0x40.
     */
    public void setInvisibilityGlow(boolean apply) {
        int bytes = getInt(UpdateFields.PLAYER_FIELD_BYTES2);
        int mask = PLAYER_FIELD_BYTE2_INVISIBILITY_GLOW << 8;
        setInt(UpdateFields.PLAYER_FIELD_BYTES2, apply ? bytes | mask : bytes & ~mask);
    }

    public static final int PLAYER_FIELD_BYTE2_STEALTH = 0x20;
    public static final int PLAYER_FIELD_BYTE2_INVISIBILITY_GLOW = 0x40;

    /**
     * CMaNGOS HandleDetectAmore → ApplyModByteFlag(PLAYER_FIELD_BYTES2, 1,
     * convertEnumToFlag(misc)) where convertEnumToFlag = 1 << (misc - 1).
     */
    public void applyDetectAmoreByte(int misc, boolean apply) {
        if (misc <= 0) {
            return;
        }
        int flag = 1 << (misc - 1);
        int mask = flag << 8;
        int bytes = getInt(UpdateFields.PLAYER_FIELD_BYTES2);
        setInt(UpdateFields.PLAYER_FIELD_BYTES2, apply ? bytes | mask : bytes & ~mask);
    }

    public boolean hasDetectAmoreByte(int misc) {
        if (misc <= 0) {
            return false;
        }
        int flag = 1 << (misc - 1);
        return (getInt(UpdateFields.PLAYER_FIELD_BYTES2) & (flag << 8)) != 0;
    }

    /**
     * CMaNGOS Player::m_environmentBreathingMultiplier — 0 = infinite breath (WATER_BREATHING),
     * 1 = normal; MOD_WATER_BREATHING scales later.
     */
    private float waterBreathingIntervalMultiplier = 1.0f;
    /** SPELL_AURA_MOD_WATER_BREATHING amounts — product (100+amount)/100. */
    private final ArrayList<Integer> modWaterBreathingPctMods = new ArrayList<>();

    public void setWaterBreathingIntervalMultiplier(float multiplier) {
        this.waterBreathingIntervalMultiplier = multiplier;
    }

    public float waterBreathingIntervalMultiplier() {
        return waterBreathingIntervalMultiplier;
    }

    /**
     * CMaNGOS HandleModWaterBreathing — GetTotalAuraMultiplier(SPELL_AURA_MOD_WATER_BREATHING).
     */
    public void applyModWaterBreathingPct(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        if (apply) {
            modWaterBreathingPctMods.add(amount);
        } else {
            modWaterBreathingPctMods.remove((Integer) amount);
        }
        float mult = 1.0f;
        for (int pct : modWaterBreathingPctMods) {
            mult *= (100.0f + pct) / 100.0f;
        }
        waterBreathingIntervalMultiplier = mult;
    }

    /**
     * CMaNGOS Player::ApplyRatingMod — for each rating bit in mask, add/sub amount
     * on PLAYER_FIELD_COMBAT_RATING_1 + rating.
     */
    public void applyRatingMod(int ratingMask, int amount, boolean apply) {
        if (ratingMask == 0 || amount == 0) {
            return;
        }
        int delta = apply ? amount : -amount;
        for (int rating = 0; rating < org.tbc.world.spell.AuraEngine.MAX_COMBAT_RATING; rating++) {
            if ((ratingMask & (1 << rating)) != 0) {
                int field = UpdateFields.PLAYER_FIELD_COMBAT_RATING_1 + rating;
                setInt(field, getInt(field) + delta);
            }
        }
    }

    /** SPELL_AURA_NO_PVP_CREDIT holders — HasAuraType in RewardHonor. */
    private int noPvpCreditCount;

    public void applyNoPvpCredit(boolean apply) {
        if (apply) {
            noPvpCreditCount++;
            return;
        }
        if (noPvpCreditCount > 0) {
            noPvpCreditCount--;
        }
    }

    public boolean hasNoPvpCredit() {
        return noPvpCreditCount > 0;
    }

    public int createSelfFlags() {
        return PLAYER_CREATE_FLAGS;
    }

    public int observerFlags() {
        return UPDATEFLAG_HIGHGUID | UPDATEFLAG_LIVING | UPDATEFLAG_HAS_POSITION;
    }

    /**
     * CMaNGOS Unit::SendMoveRoot for a client-controlled unit: SMSG_FORCE_MOVE_ROOT / UNROOT
     * = packed guid + uint32 order counter, sent only to the controlling session (movement.md).
     * Does not set UNIT_STAT_ROOT — that is SetImmobilizedState / AuraEngine.immobilize
     * (KillPlayer force-root alone must not block BuildPlayerRepop unroot).
     */
    @Override
    public void sendMoveRoot(boolean root) {
        if (session == null) {
            return;
        }
        WowBuffer b = new WowBuffer(12);
        b.putPackedGuid(guid);
        b.putU32(moveOrderCounter++);
        session.send(root ? Opcodes.SMSG_FORCE_MOVE_ROOT : Opcodes.SMSG_FORCE_MOVE_UNROOT, b.array());
    }

    /**
     * CMaNGOS Unit::SetWaterWalk for client-controlled: SMSG_MOVE_WATER_WALK / LAND_WALK
     * = packed guid + uint32 order counter (Unit.cpp).
     */
    @Override
    public void sendWaterWalk(boolean enable) {
        if (session == null) {
            return;
        }
        WowBuffer b = new WowBuffer(12);
        b.putPackedGuid(guid);
        b.putU32(moveOrderCounter++);
        session.send(enable ? Opcodes.SMSG_MOVE_WATER_WALK : Opcodes.SMSG_MOVE_LAND_WALK, b.array());
    }

    /** CMaNGOS Player::SendFeignDeathResisted — empty payload. */
    @Override
    public void sendFeignDeathResisted() {
        if (session == null) {
            return;
        }
        session.send(Opcodes.SMSG_FEIGN_DEATH_RESISTED, new byte[0]);
    }

    /**
     * CMaNGOS Unit::SetFeatherFall for client-controlled: SMSG_MOVE_FEATHER_FALL / NORMAL_FALL
     * = packed guid + uint32 order counter (Unit.cpp).
     */
    @Override
    public void sendFeatherFall(boolean enable) {
        if (session == null) {
            return;
        }
        WowBuffer b = new WowBuffer(12);
        b.putPackedGuid(guid);
        b.putU32(moveOrderCounter++);
        session.send(enable ? Opcodes.SMSG_MOVE_FEATHER_FALL : Opcodes.SMSG_MOVE_NORMAL_FALL, b.array());
    }

    /**
     * CMaNGOS Unit::SetHover for client-controlled: SMSG_MOVE_SET_HOVER / UNSET_HOVER
     * = packed guid + uint32 order counter (Unit.cpp).
     */
    @Override
    public void sendHover(boolean enable) {
        if (session == null) {
            return;
        }
        WowBuffer b = new WowBuffer(12);
        b.putPackedGuid(guid);
        b.putU32(moveOrderCounter++);
        session.send(enable ? Opcodes.SMSG_MOVE_SET_HOVER : Opcodes.SMSG_MOVE_UNSET_HOVER, b.array());
    }

    /**
     * CMaNGOS Unit::SetCanFly for client-controlled: SMSG_MOVE_SET_CAN_FLY / UNSET_CAN_FLY
     * = packed guid + uint32 order counter (Unit.cpp).
     */
    @Override
    public void sendCanFly(boolean enable) {
        if (session == null) {
            return;
        }
        WowBuffer b = new WowBuffer(12);
        b.putPackedGuid(guid);
        b.putU32(moveOrderCounter++);
        session.send(enable ? Opcodes.SMSG_MOVE_SET_CAN_FLY : Opcodes.SMSG_MOVE_UNSET_CAN_FLY, b.array());
    }

    /**
     * CMaNGOS SetSpeedRate MOVE_RUN for client-controlled: SMSG_FORCE_RUN_SPEED_CHANGE
     * = packed guid + order counter + u8(0) + float GetSpeed (Unit.cpp).
     */
    @Override
    protected void sendRunSpeedChange() {
        if (session == null) {
            return;
        }
        WowBuffer b = new WowBuffer(18);
        b.putPackedGuid(guid);
        b.putU32(moveOrderCounter++);
        b.putU8(0);
        b.putFloat(runSpeed());
        session.send(Opcodes.SMSG_FORCE_RUN_SPEED_CHANGE, b.array());
    }

    /** CMaNGOS SetSpeedRate MOVE_WALK for client-controlled: like the swimming speed, without the u8 of a run. */
    @Override
    protected void sendWalkSpeedChange() {
        if (session == null) {
            return;
        }
        WowBuffer b = new WowBuffer(17);
        b.putPackedGuid(guid);
        b.putU32(moveOrderCounter++);
        b.putFloat(speeds.walkSpeed());
        session.send(Opcodes.SMSG_FORCE_WALK_SPEED_CHANGE, b.array());
    }

    /**
     * CMaNGOS SetSpeedRate MOVE_SWIM for client-controlled: SMSG_FORCE_SWIM_SPEED_CHANGE
     * = packed guid + order counter + float GetSpeed (no u8 tracking byte; Unit.cpp).
     */
    @Override
    protected void sendSwimSpeedChange() {
        if (session == null) {
            return;
        }
        WowBuffer b = new WowBuffer(17);
        b.putPackedGuid(guid);
        b.putU32(moveOrderCounter++);
        b.putFloat(speeds.swimSpeed());
        session.send(Opcodes.SMSG_FORCE_SWIM_SPEED_CHANGE, b.array());
    }

    /**
     * CMaNGOS SetSpeedRate MOVE_FLIGHT for client-controlled: SMSG_FORCE_FLIGHT_SPEED_CHANGE
     * = packed guid + order counter + float GetSpeed (no u8 tracking byte; Unit.cpp).
     */
    @Override
    protected void sendFlightSpeedChange() {
        if (session == null) {
            return;
        }
        WowBuffer b = new WowBuffer(17);
        b.putPackedGuid(guid);
        b.putU32(moveOrderCounter++);
        b.putFloat(speeds.flightSpeed());
        session.send(Opcodes.SMSG_FORCE_FLIGHT_SPEED_CHANGE, b.array());
    }

    /** CMaNGOS Player::removeSpell — SPELL_EFFECT_UNLEARN_SPECIALIZATION. */
    public void removeSpell(int spellId) {
        if (spellId <= 0) {
            return;
        }
        spells.remove((Integer) spellId);
    }

    /** Domain setup: taxi flight in progress (logout.md InstantLogout). */
    public void startTaxiFlight(int pathId) {
        taxiPath = pathId;
    }

    public void clearTaxiFlight() {
        taxiPath = 0;
    }

    @Override
    public void setHealth(int h) {
        super.setHealth(h);
        laidDown &= health() == 0;
    }

    /** WorldSession::SendKnockBack: the client flies on its own and tells where it lands. */
    @Override
    public void knockBackWithAngle(float angle, float horiz, float vert) {
        super.knockBackWithAngle(angle, horiz, vert);
        if (session != null) {
            session.send(Opcodes.SMSG_MOVE_KNOCK_BACK, SpellMiscPackets.encodeMoveKnockBack(this, moveOrderCounter++));
        }
    }

    /**
     * CMaNGOS WorldObject::PlayMusic — SMSG_PLAY_MUSIC uint32 SoundEntries id.
     * Ribbon Pole Music 46852 is sound 12319.
     */
    public void playMusic(int soundId) {
        if (soundId <= 0) {
            return;
        }
        lastPlayMusic = soundId;
    }

    public int lastPlayMusic() {
        return lastPlayMusic;
    }

    /**
     * CMaNGOS WorldObject::PlayDirectSound — SMSG_PLAY_SOUND uint32 SoundEntries id.
     * BOTM Jungle Madness Music 49963 is sound 7294.
     */
    public void playSound(int soundId) {
        if (soundId <= 0) {
            return;
        }
        lastPlaySound = soundId;
    }

    public int lastPlaySound() {
        return lastPlaySound;
    }

    /** CMaNGOS GetRecruitingFriendId session player — Refer-a-Friend summon target. */
    public void setRecruitingFriend(Player friend) {
        recruitingFriend = friend;
    }

    public Player recruitingFriend() {
        return recruitingFriend;
    }

    /**
     * CMaNGOS SMSG_TOTEM_CREATED after EffectSummonObject slot &lt; MAX_TOTEM_SLOT.
     */
    public void setLastTotemCreated(int slot, long guid) {
        lastTotemCreatedSlot = slot;
        lastTotemCreatedGuid = guid;
    }

    public int lastTotemCreatedSlot() {
        return lastTotemCreatedSlot;
    }

    public long lastTotemCreatedGuid() {
        return lastTotemCreatedGuid;
    }

    /**
     * CMaNGOS Spell::itemTarget — food for Feed Pet 6991.
     */
    public void setSpellItemTarget(Item item) {
        spellItemTarget = item;
    }

    public Item spellItemTarget() {
        return spellItemTarget;
    }

    /**
     * Board an MO transport (movement.md type 15). Sets MOVEFLAG_ONTRANSPORT + t_guid.
     * In-memory worlds must seed the GO; DB {@code transports.period} is not loaded here.
     */
    public void boardMoTransport(GameObject transport) {
        if (!org.tbc.world.spell.GameObjectUse.isMoTransport(transport)) {
            return;
        }
        movement.moveFlags |= org.tbc.world.net.wow8606.MovementInfo.MOVEFLAG_ONTRANSPORT;
        movement.transportGuid = transport.guid;
        movement.tx = 0;
        movement.ty = 0;
        movement.tz = 0;
        movement.to = 0;
        movement.tTime = transport.pathProgress;
    }

    public void leaveMoTransport() {
        movement.moveFlags &= ~org.tbc.world.net.wow8606.MovementInfo.MOVEFLAG_ONTRANSPORT;
        movement.transportGuid = 0;
        movement.tTime = 0;
    }

    public boolean taxiKnown(int node) {
        if (node < 1) {
            return false;
        }
        int field = (node - 1) / 32;
        int bit = 1 << ((node - 1) % 32);
        return field < taxiMask.length && (taxiMask[field] & bit) == bit;
    }

    public void learnTaxi(int node) {
        if (node < 1) {
            return;
        }
        int field = (node - 1) / 32;
        if (field < taxiMask.length) {
            taxiMask[field] |= 1 << ((node - 1) % 32);
        }
    }

    /** CMaNGOS Player::CanEnterNewInstance — GM skip; re-enter same id free; else size < 5/hour. */
    public boolean canEnterNewInstance(int instanceId) {
        if (gmLevel > 0) {
            return true;
        }
        long now = System.currentTimeMillis();
        enteredInstances.entrySet().removeIf(e -> e.getValue() < now);
        if (enteredInstances.containsKey(instanceId)) {
            return true;
        }
        return enteredInstances.size() < NEW_INSTANCE_LIMIT_PER_HOUR;
    }

    /** CMaNGOS Player::AddNewInstanceId — records id for one hour. */
    public void addNewInstanceId(int instanceId) {
        if (!enteredInstances.containsKey(instanceId)) {
            enteredInstances.put(instanceId, System.currentTimeMillis() + 3_600_000L);
        }
    }
}
