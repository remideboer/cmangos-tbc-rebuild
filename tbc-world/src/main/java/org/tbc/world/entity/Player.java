package org.tbc.world.entity;

import org.tbc.common.WowBuffer;
import org.tbc.world.classless.ClasslessCharacterPolicy;
import org.tbc.world.classless.ClasslessPowerAddon;
import org.tbc.world.combat.ThreatManager;
import org.tbc.world.content.CombatRatings;
import org.tbc.world.content.Content;
import org.tbc.world.content.LevelStats;
import org.tbc.world.content.SkillLineAbility;
import org.tbc.world.content.SkillRange;
import org.tbc.world.content.WeaponSkills;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.companion.PetHandlerBar;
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
import java.util.function.DoubleSupplier;
import java.util.function.IntSupplier;

/**
 * A character in the world: everything that belongs to it and that a creature does not have, such as items, quests,
 * skills, spells, reputation, experience, companions and the stats on its character sheet.
 *
 * <p>Changes when: a character can have or remember something new; also when regeneration, stats, skills, experience,
 * duels or control over other units change (docs/split-candidates.md). Saving it is up to {@code CharacterStore}.
 * <p>Works with: {@link WorldSession} (its client; null while it is offline), {@link Unit} (what it shares with
 * creatures), {@code PlayerPersist} (copies it for a save), {@code Companion} (its companions), {@link Group} (its
 * party).
 */
public final class Player extends Unit {
    public static final int TYPEMASK_PLAYER = 0x0019;
    public static final int AT_LOGIN_RENAME = 0x01;
    public static final int AT_LOGIN_FIRST = 0x20;
    /** Player.h RestState — blue XP bar / ZZZ rested. */
    public static final int REST_STATE_RESTED = 0x01;
    public static final int REST_STATE_NORMAL = 0x02;
    /** Player.h RestType. */
    public static final int REST_TYPE_NO = 0;
    public static final int REST_TYPE_IN_TAVERN = 1;
    public static final int REST_TYPE_IN_CITY = 2;
    /** Player.h PLAYER_FLAGS_RESTING — ZZZ flag while in inn/city. */
    public static final int PLAYER_FLAGS_RESTING = 0x00000020;
    /** Leave-inn radius (yards) without AreaTrigger.dbc — approx tavern interior. */
    public static final float INN_LEAVE_RADIUS = 40f;
    public static final int PLAYER_CONTROLLED_DEBUFF_LIMIT = 40;
    /** ItemPrototype.h ItemClass — EquippedItemClass on proficiency spells. */
    public static final int ITEM_CLASS_WEAPON = 2;
    public static final int ITEM_CLASS_ARMOR = 4;
    public static final int EQUIPMENT_SLOT_END = 19;
    private static final int INVTYPE_2HWEAPON = 17;
    private static final int SUBCLASS_DAGGER = 15;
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
    public static final int MAX_VISIBLE_ITEM_OFFSET = 16;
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
    /** character_declinedname five cases; null if unset. */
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
    private int gossipMenuId;
    private int[] gossipOptionIds;
    private int[] gossipActionMenus;
    private int[] gossipActionPois;
    private int[] gossipActionScripts = new int[0];
    public int race;
    public int clazz;
    public int gender;
    /** Whoever is DRUNKEN_DRUNK sees pink elekks. */
    private static final int DRUNK = 12_800;
    private static final int INVISIBILITY_DRUNK = 6;
    private int drunk;
    public long soberAtMs;

    public int drunkValue() {
        return drunk;
    }

    /** CMaNGOS Player::SetDrunkValue — PLAYER_BYTES_3 low 16: gender | (drunk & 0xFFFE). */
    public void setDrunkValue(int newDrunk) {
        if (newDrunk < 0) {
            newDrunk = 0;
        }
        if (newDrunk > 0xFFFF) {
            newDrunk = 0xFFFF;
        }
        drunk = newDrunk;
        concealment.addInvisibilityDetectValue(INVISIBILITY_DRUNK, drunk - concealment.invisibilityDetectValue(INVISIBILITY_DRUNK));
        concealment.setInvisibilityDetectMask(INVISIBILITY_DRUNK, drunk >= DRUNK);
        int bytes = getInt(UpdateFields.PLAYER_BYTES_3);
        int packed = (gender & 0xFF) | (drunk & 0xFFFE);
        setInt(UpdateFields.PLAYER_BYTES_3, (bytes & ~0xFFFF) | packed);
    }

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
    public int xp;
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
    public int restFlags;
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
    private final java.util.Set<Integer> unlearnableSkills = new java.util.HashSet<>();
    private final List<Integer> dirtySkillFields = new ArrayList<>();
    /** CMaNGOS m_fishingSteps — UpdateFishingSkill grace counter. */
    public int fishingSteps;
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
    /** Area-loot round robin across the owner and summoned companions. Not persisted. */
    public int companionLootTurn;
    /** Slot-0 (left) companion; always equals {@code companions[0]}. */
    public org.tbc.world.companion.Companion companion;
    private Item spellItemTarget;
    public Group group;
    public TradeData trade;
    public final List<Friend> friends = new ArrayList<>();
    public String motdLine = "";
    public boolean resting;
    public float restBonus;
    /** REST_TYPE_* — tavern/city rest place while online. */
    public int restType = REST_TYPE_NO;
    /** Area-trigger id that started tavern rest (CMaNGOS inn_trigger_id). */
    public int innTriggerId;
    /** Epoch seconds when the current inn stay started (CMaNGOS time_inn_enter). */
    public long timeInnEnterSec;
    /** Position stamped on inn enter for leave-radius checks (no DBC zone). */
    public float innX;
    public float innY;
    public float innZ;
    /** characters.logout_time (epoch sec) — offline ComputeRest on load. */
    public long logoutTimeSec;
    public final Map<Integer, Item> buyback = new HashMap<>();
    public final int[] questLogId = new int[25];
    public final int[] questLogState = new int[25];
    /** PLAYER_QUEST_LOG_n_3 bytes: four kill/cast counters (SetQuestSlotCounter). */
    public final int[][] questLogCounts = new int[25][4];
    /** QuestStatusData.m_explored, for a quest that also asks for creatures; else the first count keeps it. */
    public final boolean[] questLogEvent = new boolean[25];
    /** QuestStatusData.m_itemcount[0..3] — not packed into PLAYER_QUEST_LOG counters. */
    public final int[][] questLogItemCount = new int[25][4];
    /** character_queststatus.rewarded — quests turned in, no longer in the log. */
    public final Set<Integer> rewardedQuests = new HashSet<>();
    public final Set<Integer> dailyQuestDone = new HashSet<>();
    public final long[] questExpiry = new long[25];

    public int comboPoints;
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
    private long comboTargetGuid;
    /** Unit currently holding this player in its combo-point holder list. */
    private Unit comboTarget;
    /** SPELL_AURA_MOD_RANGED_AMMO_HASTE — Player::m_highestAmmoMod. */
    private int highestAmmoMod;
    private final ArrayList<Integer> rangedAmmoHasteMods = new ArrayList<>();

    public int comboPoints() {
        return comboPoints;
    }

    public long comboTargetGuid() {
        return comboTargetGuid;
    }

    /** CMaNGOS Player::GetHighestAmmoMod. */
    public int highestAmmoMod() {
        return highestAmmoMod;
    }

    public void setHighestAmmoMod(int amount) {
        highestAmmoMod = Math.max(0, amount);
    }

    public void addRangedAmmoHasteMod(int amount) {
        if (amount > 0) {
            rangedAmmoHasteMods.add(amount);
        }
    }

    public void removeRangedAmmoHasteMod(int amount) {
        rangedAmmoHasteMods.remove((Integer) amount);
    }

    /** Max positive remaining ammo-haste amount (0 if none). */
    public int maxRangedAmmoHasteMod() {
        int max = 0;
        for (int amount : rangedAmmoHasteMods) {
            if (amount > max) {
                max = amount;
            }
        }
        return max;
    }

    /**
     * CMaNGOS HandleAuraRetainComboPoints on AURA_REMOVE_BY_EXPIRE —
     * AddComboPoints(comboTarget, -amount) when a combo target is set.
     */
    public void expireRetainComboPoints(int amount) {
        if (amount == 0 || comboTargetGuid == 0) {
            return;
        }
        comboPoints -= amount;
        if (comboPoints < 0) {
            comboPoints = 0;
        }
        sendComboPoints();
    }

    /** CMaNGOS Unit::ClearComboPoints — tell the client 0, then drop the target. */
    public void clearComboPoints() {
        if (comboTargetGuid == 0) {
            return;
        }
        comboPoints = 0;
        sendComboPoints();
        detachComboTarget();
        comboTargetGuid = 0;
    }

    /** CMaNGOS Unit::AddComboPoints — same target accumulates, else reset; clamp 0..5. */
    public void addComboPoints(Unit target, int count) {
        if (target == null || count == 0) {
            return;
        }
        if (target.guid == comboTargetGuid) {
            comboPoints += count;
        } else {
            detachComboTarget();
            comboTarget = target;
            comboTargetGuid = target.guid;
            comboPoints = count;
            target.addComboHolder(this);
        }
        if (comboPoints > 5) {
            comboPoints = 5;
        }
        if (comboPoints < 0) {
            comboPoints = 0;
        }
        sendComboPoints();
    }

    private void detachComboTarget() {
        if (comboTarget != null) {
            comboTarget.removeComboHolder(this);
            comboTarget = null;
        }
    }

    /** Player::SendComboPoints — packed target guid, uint8 points. No-op once the target is gone. */
    private void sendComboPoints() {
        if (session == null || comboTargetGuid == 0) {
            return;
        }
        WowBuffer data = new WowBuffer(16);
        data.putPackedGuid(comboTargetGuid);
        data.putU8(comboPoints);
        session.send(Opcodes.SMSG_UPDATE_COMBO_POINTS, data.array());
    }

    public int selectedTitle;
    public boolean pvpFlagged;
    /** Sanctuary zone — HandleTogglePvP ignores (AREA_FLAG_SANCTUARY stand-in until AreaTable). */
    public boolean pvpSanctuary;
    public Player duelOpponent;
    /** The enemy this player got into a fight with last, also when the player does not swing at it. */
    public long engagedGuid;

    /** Whom companions help against: what the player hits, else what the player is in a fight with. */
    public long foeGuid() {
        return victim != 0 ? victim : engagedGuid;
    }

    /** Raw GO guid from SMSG_DUEL_REQUESTED. 0 when no arbiter is up. */
    public long duelArbiterGuid;
    private GameObject duelFlag;
    public int duelPhase;
    /** DuelHandler startTimer — milliseconds when the countdown began. 0 if not counting. */
    public long duelCountdownStartMs;
    /** Player::UpdateDuelFlag startTime — milliseconds when the duel became active. 0 before that. */
    public long duelStartedAtMs;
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
    /** UNIT_FLAG_IN_COMBAT as the clients last got it. */
    public boolean combatShown;
    private int lastPlayMusic;
    private int lastPlaySound;
    private Player recruitingFriend;
    private int lastTotemCreatedSlot;
    private long lastTotemCreatedGuid;
    private long lastSkinningLootGuid;
    private long lastInsigniaLootGuid;
    private int lastSkinnedRepop;
    private long lastPickpocketLootGuid;
    private long lastDisenchantLootGuid;
    private long lastProspectingLootGuid;
    private long lastOpenLockLootGuid;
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

    public boolean nextMeleeSwingQueued;
    private int nextMeleeBonus;
    /** CURRENT_MELEE_SPELL id while SPELL_ATTR_ON_NEXT_SWING is preparing (Heroic Strike, etc.). */
    private int nextMeleeSpellId;
    private int nextMeleeCastCount;
    /** Camera viewpoint guid; 0 = self (CMSG_FAR_SIGHT / Camera::SetView). */
    private long cameraViewGuid;
    /** Advertised charm (possess / Mind Control) — Unit::GetCharmGuid. */
    private long charmGuid;
    /** The charm is a possession: the client moves that unit instead of this one. */
    private boolean possessing;
    /** The possessed creature that the client named in CMSG_SET_ACTIVE_MOVER; 0 = it moves this player itself. */
    public long possessedMover;
    /** Pending ritual/GM summon (Player::m_summon_*). */
    public long summonerGuid;
    public long summonExpireMs;
    public int summonMapId;
    public float summonX, summonY, summonZ;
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

    /** The worn item, unless it is broken: then the slot counts as empty. */
    public Item usable(int equipmentSlot) {
        Item item = itemAt(0, equipmentSlot);
        return item == null || item.broken() ? null : item;
    }

    /** CMaNGOS Player::DurabilityPointsLoss — floor 0. */
    public void durabilityPointsLoss(Item item, int points) {
        if (item == null || points <= 0) {
            return;
        }
        boolean whole = !item.broken();
        item.durability = Math.max(0, item.durability - points);
        gearStale |= whole && item.broken();
    }

    /** CMaNGOS Player::DurabilityLoss — percent of max durability, at least 1. */
    public void durabilityLoss(Item item, double percent) {
        if (item == null || item.maxDurability <= 0 || percent <= 0) {
            return;
        }
        int loss = (int) (item.maxDurability * percent);
        if (loss < 1) {
            loss = 1;
        }
        durabilityPointsLoss(item, loss);
    }

    /**
     * CMaNGOS Player::DurabilityLossAll. Equipped always; backpack (and bags) when inventory.
     */
    public void durabilityLossAll(double percent, boolean inventory) {
        for (int s = 0; s < EQUIPMENT_SLOT_END; s++) {
            Item it = itemAt(0, s);
            if (it != null) {
                durabilityLoss(it, percent);
            }
        }
        if (!inventory) {
            return;
        }
        for (int s = INVENTORY_SLOT_ITEM_START; s < INVENTORY_SLOT_ITEM_END; s++) {
            Item it = itemAt(0, s);
            if (it != null) {
                durabilityLoss(it, percent);
            }
        }
    }

    /**
     * CMaNGOS DurabilityPointsLossAll. Equipped always; backpack (and bags) when inventory.
     */
    public void durabilityPointsLossAll(int points, boolean inventory) {
        for (int s = 0; s < EQUIPMENT_SLOT_END; s++) {
            Item it = itemAt(0, s);
            if (it != null) {
                durabilityPointsLoss(it, points);
            }
        }
        if (!inventory) {
            return;
        }
        for (int s = INVENTORY_SLOT_ITEM_START; s < INVENTORY_SLOT_ITEM_END; s++) {
            Item it = itemAt(0, s);
            if (it != null) {
                durabilityPointsLoss(it, points);
            }
        }
    }
    public float lastAckSpeed;
    /** Last CMSG_MOVE_SPLINE_DONE movementCounter (movement.md). */
    public int lastSplineDoneCounter;

    /** Hero ability-point wallet; empty for ordinary classes. */
    public final org.tbc.world.classless.HeroStatAllocation heroStats =
            new org.tbc.world.classless.HeroStatAllocation();
    /** Trainer tiers a Hero bought; empty for ordinary classes. */
    public final org.tbc.world.classless.HeroTrainerTiers heroTrainerTiers =
            new org.tbc.world.classless.HeroTrainerTiers();

    /** CMaNGOS m_createStats / GetCreateHealth — player_levelstats + player_classlevelstats for the level. */
    private final int[] createStats = new int[5];
    /** ITEM_MOD_HEALTH and ITEM_MOD_MANA of the equipment. */
    private int gearHealth;
    private int gearMana;
    private LevelStats levelStats;
    private int createHealth;
    private int createMana;
    private int nextLevelXp;
    /**
     * PLAYER_FIELD_MOD_MANA_REGEN_INTERRUPT — spirit×Meditation% + mp5 (0 without Meditation).
     * Used in the five seconds after mana was spent, in combat and out of it.
     */
    private float manaRegenInterruptPerSecond;
    /** SPELL_AURA_MOD_EXPERTISE (240) item-neutral total for UpdateExpertise. */
    private int expertiseAuraMod;
    /** Weapon-gated MOD_EXPERTISE — [amount, equippedItemClass, subClassMask]. */
    private final java.util.ArrayList<int[]> weaponExpertiseAuras = new java.util.ArrayList<>();
    /** CMaNGOS base weapon damage kept separately from AP-derived UNIT_FIELD damage. */
    private float baseMainhandMinDamage = 1.0f;
    private float baseMainhandMaxDamage = 3.0f;
    private float mainhandDamageMultiplier = 1.0f;
    private float baseOffhandMinDamage;
    private float baseOffhandMaxDamage;
    /** Unit::Unit: UNIT_MOD_DAMAGE_OFFHAND starts at half. */
    private float offhandDamageMultiplier = 0.5f;
    private int mainhandDamageFlat;
    private int equippedAttackPowerBonus;
    /** What worn items and their enchants add. Replaced at every gear change. */
    public GearPower gear = new GearPower();
    /** An enchant on a worn item came or went: the next tick adds everything up again. */
    public boolean gearStale;
    private int attackPowerAuraBonus;
    /** CMaNGOS Unit::m_regenTimer / m_lastManaUseTimer (five-second rule). */
    private int regenTimerMs;
    /** CMaNGOS HostileRefManager links — creatures that currently track this player. */
    private final List<ThreatManager> hostileThreatManagers = new ArrayList<>();
    /** CMaNGOS Player::m_spellMods — ADD_FLAT / ADD_PCT modifier lists. */
    private final org.tbc.world.spell.SpellModifiers spellMods = new org.tbc.world.spell.SpellModifiers();
    private int lastManaUseTimerMs;
    /** What the character sheet says about it. */
    private static final int[] MANA_REGEN = {UpdateFields.PLAYER_FIELD_MOD_MANA_REGEN,
        UpdateFields.PLAYER_FIELD_MOD_MANA_REGEN_INTERRUPT};
    private final float[] shownManaRegen = new float[MANA_REGEN.length];
    private static final int INTELLECT = 3;
    private static final int SPIRIT = 4;

    /** Passive spells that are in effect: one bit for each weapon they count for, or 0 when they are not about weapons. */
    public final java.util.Map<Integer, Integer> passives = new java.util.HashMap<>();
    private int savedHealth;
    private int savedMana;
    /** What they were chosen by. */
    public int passivesState;
    /** The level that their amounts were counted for. */
    public int passivesLevel;
    /** Spells whose cooldown begins in this step, because their aura ended. */
    public final java.util.Set<Integer> endedNow = new java.util.LinkedHashSet<>();

    public org.tbc.world.spell.SpellModifiers spellMods() {
        return spellMods;
    }

    public static final int REGEN_TIME_FULL = 2000;
    private static final int LAST_MANA_USE_MS = 5000;

    /**
     * CMaNGOS Player::InitStatsForLevel (the level-stats subset): remember the create values, then
     * write BASE_HEALTH/BASE_MANA/STAT0-4, armor = agi * 2, max health from stamina, max mana from
     * intellect, PLAYER_NEXT_LEVEL_XP and the regen rates (UpdateManaRegen); health and mana full.
     */
    public void initStatsForLevel(LevelStats ls) {
        levelStats = ls;
        LevelStats.ClassLevel cl = ls.classLevel(clazz, level);
        LevelStats.Stats st = ls.stats(race, clazz, level);
        createHealth = cl.baseHealth();
        createMana = cl.baseMana();
        nextLevelXp = ls.xpForLevel(level);
        for (int i = 0; i < 5; i++) {
            createStats[i] = st.stat(i);
        }
        // UpdateManaRegen: interrupt = mp5 + spirit×MOD_MANA_REGEN_INTERRUPT%; no Meditation → 0.
        manaRegenInterruptPerSecond = 0f;
        applyLevelStats();
        setInt(UpdateFields.UNIT_FIELD_HEALTH, maxHealth());
        setInt(UpdateFields.UNIT_FIELD_POWER1, getInt(UpdateFields.UNIT_FIELD_MAXPOWER1));
        setInt(UpdateFields.UNIT_FIELD_POWER4, getInt(UpdateFields.UNIT_FIELD_MAXPOWER4));
    }

    /**
     * CMaNGOS Player::GiveXP: SendLogXPGain, add rested bonus (kills only), GiveLevel while the total
     * passes PLAYER_NEXT_LEVEL_XP. Returns the update fields that changed so the caller can send VALUES.
     */
    public int[] giveXp(int amount, Creature victim) {
        return giveXp(amount, victim, 1.0f);
    }

    /**
     * CMaNGOS Player::GiveXP: SendLogXPGain, add rested bonus (kills only), GiveLevel while the total
     * passes PLAYER_NEXT_LEVEL_XP. Returns the update fields that changed so the caller can send VALUES.
     */
    public int[] giveXp(int amount, Creature victim, float groupRate) {
        if (amount < 1 || !alive() || level >= MAX_LEVEL || levelStats == null) {
            return new int[0];
        }
        int rest = 0;
        List<Integer> changed = new ArrayList<>();
        if (victim != null) {
            rest = getXpRestBonus(amount);
            addUnique(changed, UpdateFields.PLAYER_BYTES_2);
            addUnique(changed, UpdateFields.PLAYER_REST_STATE_EXPERIENCE);
        }
        sendLogXpGain(amount, victim, rest, groupRate);
        changed.add(UpdateFields.PLAYER_XP);
        int newXp = xp + amount + rest;
        while (nextLevelXp > 0 && newXp >= nextLevelXp && level < MAX_LEVEL) {
            newXp -= nextLevelXp;
            giveLevel(level + 1, changed);
        }
        xp = newXp;
        setInt(UpdateFields.PLAYER_XP, xp);
        return changed.stream().mapToInt(Integer::intValue).toArray();
    }

    /**
     * CMaNGOS Player::SetRestBonus — clamp pool, publish PLAYER_BYTES_2 rest byte and
     * PLAYER_REST_STATE_EXPERIENCE (blue XP segment). Returns changed update fields.
     */
    public int[] setRestBonus(float restBonusNew) {
        if (level >= MAX_LEVEL) {
            restBonusNew = 0f;
        }
        if (restBonusNew < 0f) {
            restBonusNew = 0f;
        }
        float restBonusMax = getInt(UpdateFields.PLAYER_NEXT_LEVEL_XP) * 1.5f / 2.0f;
        // Cap only when NEXT_LEVEL_XP is live (bare persist copies may call applyCreateFields first).
        restBonus = restBonusMax > 0f && restBonusNew > restBonusMax ? restBonusMax : restBonusNew;
        int pb2 = getInt(UpdateFields.PLAYER_BYTES_2);
        int restByte = (pb2 >>> 24) & 0xFF;
        if (restBonus > 10f) {
            restByte = REST_STATE_RESTED;
        } else if (restBonus <= 1f) {
            restByte = REST_STATE_NORMAL;
        }
        setInt(UpdateFields.PLAYER_BYTES_2, (pb2 & 0x00FFFFFF) | (restByte << 24));
        setInt(UpdateFields.PLAYER_REST_STATE_EXPERIENCE, (int) restBonus);
        return new int[] {UpdateFields.PLAYER_BYTES_2, UpdateFields.PLAYER_REST_STATE_EXPERIENCE};
    }

    /**
     * CMaNGOS Player::ComputeRest — seconds × (NEXT_LEVEL_XP / 1_152_000). Rates default 1.0;
     * offline wilderness is /4 when not in a rest place.
     */
    public float computeRest(long timePassedSec, boolean offline, boolean inRestPlace) {
        float bonus = timePassedSec * (getInt(UpdateFields.PLAYER_NEXT_LEVEL_XP) / 1_152_000f);
        if (!offline) {
            return bonus;
        }
        if (inRestPlace) {
            return bonus;
        }
        return bonus / 4.0f;
    }

    /**
     * CMaNGOS Player::GetXPRestBonus — consume up to {@code xp} from the pool (kill path only).
     */
    public int getXpRestBonus(int xp) {
        int rested = (int) restBonus;
        if (rested > xp) {
            rested = xp;
        }
        setRestBonus(restBonus - rested);
        return rested;
    }

    /**
     * CMaNGOS Player::SetRestType — inn/city sets PLAYER_FLAGS_RESTING; leave clears it.
     */
    public void setRestType(int type, int areaTriggerId) {
        restType = type;
        if (type == REST_TYPE_NO) {
            resting = false;
            timeInnEnterSec = 0;
            innTriggerId = 0;
            int flags = getInt(UpdateFields.PLAYER_FLAGS) & ~PLAYER_FLAGS_RESTING;
            setInt(UpdateFields.PLAYER_FLAGS, flags);
            return;
        }
        resting = true;
        innTriggerId = areaTriggerId;
        timeInnEnterSec = System.currentTimeMillis() / 1000;
        innX = x;
        innY = y;
        innZ = z;
        setInt(UpdateFields.PLAYER_FLAGS, getInt(UpdateFields.PLAYER_FLAGS) | PLAYER_FLAGS_RESTING);
    }

    /**
     * While resting: every ≥10 s add ComputeRest(dt) and stamp time_inn_enter.
     * Returns changed update fields (empty when no tick).
     */
    public int[] updateRestBonus(long nowEpochSec) {
        if ((getInt(UpdateFields.PLAYER_FLAGS) & PLAYER_FLAGS_RESTING) == 0 || timeInnEnterSec <= 0) {
            return new int[0];
        }
        long timeInn = nowEpochSec - timeInnEnterSec;
        if (timeInn < 10) {
            return new int[0];
        }
        int[] changed = setRestBonus(restBonus + computeRest(timeInn, false, false));
        timeInnEnterSec = nowEpochSec;
        return changed;
    }

    /**
     * CMaNGOS CheckAreaExploreAndOutdoor leave-inn: outdoor and outside leave radius → clear tavern rest.
     * @return true when RESTING was cleared
     */
    public boolean leaveTavernIfOutside(boolean outdoor) {
        if (!outdoor || restType != REST_TYPE_IN_TAVERN) {
            return false;
        }
        float dx = x - innX;
        float dy = y - innY;
        float dz = z - innZ;
        if (dx * dx + dy * dy + dz * dz <= INN_LEAVE_RADIUS * INN_LEAVE_RADIUS) {
            return false;
        }
        setRestType(REST_TYPE_NO, 0);
        return true;
    }

    private static void addUnique(List<Integer> fields, int field) {
        if (!fields.contains(field)) {
            fields.add(field);
        }
    }

    /** Player::SendLogXPGain: victim guid, total xp, type (0 kill / 1 other), [xp without rest, group rate], RaF. */
    private void sendLogXpGain(int amount, Creature victim, int rest, float groupRate) {
        if (session == null) {
            return;
        }
        WowBuffer b = new WowBuffer(22);
        b.putU64(victim != null ? victim.guid : 0);
        b.putU32(amount + rest);
        b.putU8(victim != null ? 0 : 1);
        if (victim != null) {
            b.putU32(amount);
            b.putFloat(groupRate);
        }
        b.putU8(0);
        session.send(Opcodes.SMSG_LOG_XPGAIN, b.array());
    }

    /**
     * Player::GiveLevel: SMSG_LEVELUP_INFO with the deltas to the new create values, then level, stats,
     * PLAYER_NEXT_LEVEL_XP, full health/mana (InitStatsForLevel) and InitTalentForLevel (+1 from level 10).
     */
    private void giveLevel(int newLevel, List<Integer> changed) {
        LevelStats.ClassLevel cl = levelStats.classLevel(clazz, newLevel);
        LevelStats.Stats st = levelStats.stats(race, clazz, newLevel);
        boolean hero = ClasslessCharacterPolicy.isClassless(this);
        if (session != null) {
            WowBuffer b = new WowBuffer(48);
            b.putU32(newLevel);
            if (hero) {
                for (int i = 0; i < 11; i++) {
                    b.putU32(0);
                }
            } else {
                b.putU32(cl.baseHealth() - createHealth);
                b.putU32(cl.baseMana() - createMana);
                for (int i = 1; i < 5; i++) {
                    b.putU32(0);
                }
                for (int i = 0; i < 5; i++) {
                    b.putU32(st.stat(i) - createStats[i]);
                }
            }
            session.send(Opcodes.SMSG_LEVELUP_INFO, b.array());
        }
        int fromLevel = level;
        int[] skillWordsBefore = skillInfoWords();
        level = newLevel;
        setInt(UpdateFields.UNIT_FIELD_LEVEL, level);
        if (hero) {
            heroStats.awardGain(levelStats, race, fromLevel, newLevel);
            ClasslessCharacterPolicy.applyStartingStats(this, levelStats);
            ClasslessCharacterPolicy.refreshCombatSkillMax(this);
            // Immediate StatUpdate so the character-pane addon shows new unspent without relog.
            ClasslessPowerAddon.pushStats(session);
        } else {
            initStatsForLevel(levelStats);
        }
        // GiveLevel → SetLevel → UpdateSkillsForLevel (Player.cpp). Hero refresh above may also add lines.
        updateSkillsForLevel();
        addChangedSkillFields(skillWordsBefore, changed);
        if (level >= TALENT_START_LEVEL) {
            setInt(UpdateFields.PLAYER_CHARACTER_POINTS1, getInt(UpdateFields.PLAYER_CHARACTER_POINTS1) + 1);
        }
        for (int f : LEVEL_UP_FIELDS) {
            if (!changed.contains(f)) {
                changed.add(f);
            }
        }
    }

    public static final int MAX_LEVEL = 70;
    /** CalculateTalentsPoints: talents start at level 10, one per level. */
    private static final int TALENT_START_LEVEL = 10;
    private static final int[] LEVEL_UP_FIELDS = {
        UpdateFields.UNIT_FIELD_LEVEL, UpdateFields.PLAYER_NEXT_LEVEL_XP,
        UpdateFields.UNIT_FIELD_BASE_HEALTH, UpdateFields.UNIT_FIELD_BASE_MANA,
        UpdateFields.UNIT_FIELD_STAT0, UpdateFields.UNIT_FIELD_STAT1, UpdateFields.UNIT_FIELD_STAT2,
        UpdateFields.UNIT_FIELD_STAT3, UpdateFields.UNIT_FIELD_STAT4, UpdateFields.UNIT_FIELD_RESISTANCES,
        UpdateFields.UNIT_FIELD_MAXHEALTH, UpdateFields.UNIT_FIELD_HEALTH,
        UpdateFields.UNIT_FIELD_MAXPOWER1, UpdateFields.UNIT_FIELD_POWER1,
        UpdateFields.UNIT_FIELD_MAXPOWER2, UpdateFields.UNIT_FIELD_POWER2,
        UpdateFields.UNIT_FIELD_MAXPOWER4, UpdateFields.UNIT_FIELD_POWER4,
        UpdateFields.PLAYER_FIELD_MOD_MANA_REGEN, UpdateFields.PLAYER_CHARACTER_POINTS1,
    };

    @Override
    public boolean playerControlled() {
        return true;
    }

    /** Spell::TakePower → SetLastManaUse: spirit-based mana regen pauses for 5 s (MOD_MANA_REGEN_INTERRUPT). */
    public void noteManaUse() {
        lastManaUseTimerMs = LAST_MANA_USE_MS;
    }

    /** CMaNGOS addHatedBy — remember creature ThreatManagers that track this player. */
    public void registerHostileThreatManager(ThreatManager tm) {
        if (tm != null && !hostileThreatManagers.contains(tm)) {
            hostileThreatManagers.add(tm);
        }
    }

    /** CMaNGOS HostileRefManager::threatTemporaryFade over all hostile links. */
    public void threatTemporaryFadeAll(float amount, boolean apply) {
        for (ThreatManager tm : hostileThreatManagers) {
            tm.threatTemporaryFade(this, amount, apply);
        }
    }

    /**
     * CMaNGOS Player::Update → RegenerateAll every REGEN_TIME_FULL: health and rage decay only out of
     * combat; mana uses MOD_MANA_REGEN, and MOD_MANA_REGEN_INTERRUPT under the five-second
     * rule. Returns the unit fields that changed. Ghosts/corpses skip regen.
     */
    public int[] regenerateAll(int diff) {
        if (ghost || !alive()) {
            return new int[0];
        }
        lastManaUseTimerMs = Math.max(0, lastManaUseTimerMs - diff);
        regenTimerMs += diff;
        if (regenTimerMs < REGEN_TIME_FULL) {
            return new int[0];
        }
        int d = regenTimerMs / 100 * 100;
        regenTimerMs -= d;
        List<Integer> changed = new ArrayList<>();
        // CMaNGOS: !combat || MOD_REGEN_DURING_COMBAT → RegenerateHealth; rage decay OOC only.
        if (!inCombat || regeneration.hasRegenDuringCombat() || healthPer5() != 0) {
            if (regenerateHealth(d)) {
                changed.add(UpdateFields.UNIT_FIELD_HEALTH);
            }
        }
        if (!inCombat) {
            // INTERRUPT_REGEN: skip OOC rage decay (Player::RegenerateAll).
            if (!regeneration.interruptRegen() && regenerateRage(d)) {
                changed.add(UpdateFields.UNIT_FIELD_POWER2);
            }
        }
        if (regenerateEnergy(d)) {
            changed.add(UpdateFields.UNIT_FIELD_POWER4);
        }
        if (regenerateMana(d)) {
            changed.add(UpdateFields.UNIT_FIELD_POWER1);
        }
        for (int i = 0; i < MANA_REGEN.length && session != null; i++) {
            float now = getFloat(MANA_REGEN[i]);
            if (now != shownManaRegen[i]) {
                shownManaRegen[i] = now;
                changed.add(MANA_REGEN[i]);
            }
        }
        return changed.stream().mapToInt(Integer::intValue).toArray();
    }

    /** Player::Regenerate(POWER_ENERGY): uint32(diff / 100) * Rate × MOD_POWER_REGEN_PERCENT. */
    private boolean regenerateEnergy(int diff) {
        int cur = getInt(UpdateFields.UNIT_FIELD_POWER4);
        int max = getInt(UpdateFields.UNIT_FIELD_MAXPOWER4);
        if (cur >= max) {
            return false;
        }
        int gain = (int) ((diff / 100) * regeneration.powerRegenPctMultiplier(3));
        if (gain == 0) {
            return false;
        }
        setInt(UpdateFields.UNIT_FIELD_POWER4, Math.min(max, cur + gain));
        return true;
    }

    /** SPELL_AURA_MOD_HEALTH_REGEN_IN_COMBAT of buffs and gear. */
    private int healthPer5() {
        return regeneration.healthRegenInCombatBonus() + gear.hp5;
    }

    private float healthPer5Rest;

    /**
     * Player::RegenerateHealth: OCTRegenHPPerSpirit * (OOC MOD_HEALTH_REGEN_PERCENT or in-combat
     * MOD_REGEN_DURING_COMBAT / 100) * diff / 1000 (×1.5 while sitting).
     */
    private boolean regenerateHealth(int diff) {
        int cur = health();
        if (cur >= maxHealth()) {
            return false;
        }
        float add = levelStats == null ? 0f : levelStats.hpRegenPerSpirit(clazz, level, statWorth(SPIRIT));
        if (!inCombat) {
            add *= regeneration.healthRegenPctMultiplier();
        } else if (regeneration.hasRegenDuringCombat()) {
            add *= regeneration.regenDuringCombatBonus() / 100.0f;
        } else {
            add = 0f;
        }
        if (!posture.isStanding()) {
            add *= 1.5f;
        }
        // The tooltip says every 5 seconds; a small amount would round away in every step without the rest.
        healthPer5Rest += healthPer5() * diff / 5000f;
        int bonus = (int) healthPer5Rest;
        healthPer5Rest -= bonus;
        int gain = (int) (add * diff / 1000f) + bonus;
        if (gain == 0) {
            return false;
        }
        setHealth(cur + gain);
        return true;
    }

    /**
     * Player::Regenerate(POWER_MANA): MOD_MANA_REGEN; MOD_MANA_REGEN_INTERRUPT under the five-second
     * rule (TakePower / noteManaUse). A fight makes no difference.
     */
    private boolean regenerateMana(int diff) {
        updateManaRegen();
        if (getInt(UpdateFields.UNIT_FIELD_POWER1) >= getInt(UpdateFields.UNIT_FIELD_MAXPOWER1)) {
            return false;
        }
        boolean interrupted = lastManaUseTimerMs > 0;
        float fromStat = manaRegenFromStatPerSecond();
        float percent = regeneration.powerRegenPctMultiplier(0) * (standIn == null ? 1f : standIn.regeneration.powerRegenPctMultiplier(0));
        // Spirit × MOD_POWER_REGEN_PERCENT; from-stat mp5 is additive (CMaNGOS UpdateManaRegen).
        float rate = interrupted
                ? fromStat + (manaRegenInterruptPerSecond - fromStat) * percent
                : spiritMana() * percent + fromStat;
        int gain = (int) (rate * (diff / 1000));
        if (gain == 0) {
            return false;
        }
        gainMana(gain);
        return true;
    }

    /** Player::Regenerate(POWER_RAGE): uint32(diff / 200) * 2.5 stored rage lost per tick, floor 0. */
    private boolean regenerateRage(int diff) {
        int cur = rage();
        if (cur == 0) {
            return false;
        }
        float loss = (diff / 200) * 2.5f * regeneration.powerRegenPctMultiplier(1);
        setRage(Math.max(0, cur - (int) loss));
        return true;
    }

    /** UNIT_FIELD_POWER2 in tenths (client shows rage / 10). */
    public int rage() {
        return getInt(UpdateFields.UNIT_FIELD_POWER2);
    }

    public void setRage(int rage10) {
        setInt(UpdateFields.UNIT_FIELD_POWER2, Math.max(0, Math.min(rage10, POWER_RAGE_MAX)));
    }

    /**
     * Classless create stats from {@code ClasslessConfig} HP/mana + race-average abilities.
     * Opens mana + rage + energy pools; wires XP bar ({@code PLAYER_NEXT_LEVEL_XP}) via LevelStats.
     */
    public void applyClasslessCreateStats(int hp, int mana, int str, int agi, int sta, int inte, int spi) {
        applyClasslessCreateStats(LevelStats.defaults(), hp, mana, str, agi, sta, inte, spi);
    }

    public void applyClasslessCreateStats(LevelStats ls, int hp, int mana, int str, int agi, int sta, int inte, int spi) {
        createHealth = hp;
        createMana = mana;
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
        nextLevelXp = ls.xpForLevel(level);
        manaRegenInterruptPerSecond = 0f;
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
        if (createHealth == 0) {
            return;
        }
        setInt(UpdateFields.UNIT_FIELD_BASE_HEALTH, createHealth);
        setInt(UpdateFields.UNIT_FIELD_BASE_MANA, createMana);
        for (int i = 0; i < 5; i++) {
            base(UpdateFields.UNIT_FIELD_STAT0 + i, createStats[i]);
        }
        armorOfAgility = agilityArmor();
        base(UpdateFields.UNIT_FIELD_RESISTANCES, armorOfAgility);
        gearHealth = 0;
        gearMana = 0;
        // Unit::UpdateMaxPower(POWER_MANA): create mana + intellect bonus; basemana 0 keeps the bar hidden.
        if (createMana == 0) {
            base(UpdateFields.UNIT_FIELD_MAXPOWER1, 0);
        }
        recalculateMaxHealthFromStamina();
        recalculateMaxManaFromIntellect();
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
        setInt(UpdateFields.PLAYER_NEXT_LEVEL_XP, nextLevelXp);
        setInt(UpdateFields.PLAYER_XP, xp);
        updateManaRegen();
        // InitStatsForLevel: zero POS/NEG, PCT=1.00 for MAX_SPELL_SCHOOL (client $SPH / PaperDoll).
        for (int i = 0; i < 7; i++) {
            setInt(UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_POS + i, 0);
            setInt(UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_NEG + i, 0);
            setFloat(UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_PCT + i, 1.0f);
        }
    }

    /** CMaNGOS SPELL_AURA_MOD_MANA_REGEN_INTERRUPT apply/unapply → UpdateManaRegen. */
    public void applyManaRegenInterruptMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        manaAuras.whileCasting(amount, apply);
        updateManaRegen();
    }

    /** CMaNGOS GetTotalAuraModifier(SPELL_AURA_MOD_MANA_REGEN_INTERRUPT). */
    public int manaRegenInterruptBonus() {
        return manaAuras.whileCasting();
    }

    /**
     * CMaNGOS SPELL_AURA_MOD_MANA_REGEN_FROM_STAT apply/unapply → UpdateManaRegen
     * ({@code GetStat(stat) * amount / 500} into mp5).
     */
    public void applyManaRegenFromStatMod(int stat, int amount, boolean apply) {
        if (amount == 0 || stat < 0 || stat > 4) {
            return;
        }
        manaAuras.fromStat(stat, amount, apply);
        updateManaRegen();
    }

    /** Mana per second of gear, plus {@code GetStat * amount / 500} from MOD_MANA_REGEN_FROM_STAT auras. */
    public float manaRegenFromStatPerSecond() {
        return gear.mp5 / 5.0f + manaAuras.perSecond(this) + (standIn == null ? 0f : standIn.manaAuras.perSecond(this));
    }

    /** OCTRegenMPPerSpirit: with the gear, the talents and the buffs of now. */
    private float spiritMana() {
        return levelStats == null ? 0f : (float) Math.sqrt(Math.max(0, statWorth(INTELLECT)))
                * levelStats.manaRegenPerSpirit(clazz, level, statWorth(SPIRIT));
    }

    /**
     * CMaNGOS Player::UpdateManaRegen — spirit base + from-stat mp5 into
     * {@code PLAYER_FIELD_MOD_MANA_REGEN}; interrupt = mp5 + spirit×Meditation%.
     */
    public void updateManaRegen() {
        float fromStat = manaRegenFromStatPerSecond();
        float spirit = spiritMana();
        setFloat(UpdateFields.PLAYER_FIELD_MOD_MANA_REGEN, spirit + fromStat);
        int pct = Math.min(100, manaAuras.whileCasting() + (standIn == null ? 0 : standIn.manaAuras.whileCasting()));
        manaRegenInterruptPerSecond = fromStat + spirit * pct / 100.0f;
        setFloat(UpdateFields.PLAYER_FIELD_MOD_MANA_REGEN_INTERRUPT, manaRegenInterruptPerSecond);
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

    /**
     * CMaNGOS SetBaseWeaponDamage + UpdateDamagePhysical(BASE_ATTACK).
     * Weapon damage remains fixed while AP contributes {@code AP / 14 * attack time}.
     */
    public void setBaseMainhandWeapon(float minDamage, float maxDamage, int attackTimeMs) {
        baseMainhandMinDamage = minDamage;
        baseMainhandMaxDamage = maxDamage;
        attackTimes.arm(BASE_ATTACK, attackTimeMs);
        updateMainhandDamage();
    }

    /** A shield or an empty hand is 0 to 0 and strikes for nothing. */
    public void setBaseOffhandWeapon(float minDamage, float maxDamage, int attackTimeMs) {
        baseOffhandMinDamage = minDamage;
        baseOffhandMaxDamage = maxDamage;
        attackTimes.arm(OFF_ATTACK, attackTimeMs);
        updateOffhandDamage();
    }

    /** UNIT_MOD_DAMAGE_OFFHAND TOTAL_PCT. */
    public void modifyOffhandDamagePercent(float amount, boolean apply) {
        float factor = (100.0f + amount) / 100.0f;
        offhandDamageMultiplier *= apply ? factor : 1.0f / factor;
        updateOffhandDamage();
    }

    /** What the main-hand weapon, or the claws of a form, does without attack power and auras. */
    public float baseMainhandMinDamage() {
        return attackTimes.claws() ? clawDamage(0.85f) : baseMainhandMinDamage;
    }

    public float baseMainhandMaxDamage() {
        return attackTimes.claws() ? clawDamage(1.25f) : baseMainhandMaxDamage;
    }

    /** Player::CalculateMinMaxDamage: claws grow until level 60. */
    private float clawDamage(float share) {
        return Math.min(level, 60) * share * attackTimes.weapon(BASE_ATTACK) / 1000.0f;
    }

    /** Both hands and the ranged weapon, after attack power changed. */
    public void updateWeaponDamage() {
        updateMainhandDamage();
        updateOffhandDamage();
        ranged.show();
    }

    private void updateOffhandDamage() {
        float power = baseOffhandMaxDamage <= 0f ? 0f : totalAttackPowerValue() / 14.0f * attackTimes.weapon(OFF_ATTACK) / 1000.0f
                + gear.weaponDamage(EQUIPMENT_SLOT_OFFHAND) + mainhandDamageFlat;
        setFloat(UpdateFields.UNIT_FIELD_MINOFFHANDDAMAGE, Math.max(0f, baseOffhandMinDamage + power) * offhandDamageMultiplier);
        setFloat(UpdateFields.UNIT_FIELD_MAXOFFHANDDAMAGE, Math.max(0f, baseOffhandMaxDamage + power) * offhandDamageMultiplier);
    }

    /** UNIT_MOD_DAMAGE_MAINHAND TOTAL_PCT, retained across AP and equipment refreshes. */
    public void modifyMainhandDamagePercent(float amount, boolean apply) {
        float factor = (100.0f + amount) / 100.0f;
        mainhandDamageMultiplier *= apply ? factor : 1.0f / factor;
        updateMainhandDamage();
    }

    public static final int EVERY_WEAPON = 7;

    /** An aura on the physical school: every weapon. */
    public void modifyWeaponDamagePercent(float amount, boolean apply) {
        modifyWeaponDamagePercent(amount, apply, EVERY_WEAPON);
    }

    /** {@code weapons} has a bit for each attack type. */
    public void modifyWeaponDamagePercent(float amount, boolean apply, int weapons) {
        if ((weapons & 1 << BASE_ATTACK) != 0) {
            modifyMainhandDamagePercent(amount, apply);
        }
        if ((weapons & 1 << OFF_ATTACK) != 0) {
            modifyOffhandDamagePercent(amount, apply);
        }
        if ((weapons & 1 << RANGED_ATTACK) != 0) {
            float factor = (100.0f + amount) / 100.0f;
            ranged.scale(apply ? factor : 1.0f / factor);
        }
    }

    /** What {@link #modifyWeaponDamagePercent} made of a weapon, in the off hand half of it. */
    public float weaponDamagePercent(int hand) {
        return hand == RANGED_ATTACK ? ranged.percent() : hand == OFF_ATTACK ? offhandDamageMultiplier
                : mainhandDamageMultiplier;
    }

    /** UNIT_MOD_DAMAGE_MAINHAND and UNIT_MOD_DAMAGE_RANGED TOTAL_VALUE. */
    public void modifyMainhandDamageFlat(int delta) {
        mainhandDamageFlat += delta;
        ranged.addFlat(delta);
        updateWeaponDamage();
    }

    /** Keep ON_EQUIP AP separate so an equipment refresh cannot erase active AP auras. */
    public void setEquippedAttackPowerBonus(int amount) {
        equippedAttackPowerBonus = amount;
        updateAttackPowerMods();
    }

    public int equippedAttackPowerBonus() {
        return equippedAttackPowerBonus;
    }

    /** CMaNGOS HandleAuraModAttackPower → TOTAL_VALUE followed by physical damage refresh. */
    public void modifyAttackPowerAuraBonus(int delta) {
        attackPowerAuraBonus += delta;
        updateAttackPowerMods();
    }

    /** Rebuild the published main-hand range consumed by white melee and the 8606 character sheet. */
    public void updateMainhandDamage() {
        float attackTimeSeconds = attackTimes.weapon(BASE_ATTACK) / 1000.0f;
        float attackPowerDamage = totalAttackPowerValue() / 14.0f * attackTimeSeconds
                + (attackTimes.claws() ? 0f : gear.weaponDamage(EQUIPMENT_SLOT_MAINHAND));
        setFloat(UpdateFields.UNIT_FIELD_MINDAMAGE,
                Math.max(0f, baseMainhandMinDamage() + attackPowerDamage + mainhandDamageFlat) * mainhandDamageMultiplier);
        setFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE,
                Math.max(0f, baseMainhandMaxDamage() + attackPowerDamage + mainhandDamageFlat) * mainhandDamageMultiplier);
    }

    /**
     * Unit::GetAPMultiplier: an instant attack counts a weapon as fast as the average of its kind. This is what that
     * adds to, or takes from, the damage on the sheet.
     */
    public float normalizedDamage(boolean offhand) {
        int hand = offhand ? OFF_ATTACK : BASE_ATTACK;
        return totalAttackPowerValue() / 14.0f * (weaponSeconds(hand, true) - weaponSeconds(hand, false))
                * (offhand ? offhandDamageMultiplier : mainhandDamageMultiplier);
    }

    /** The speed that attack power counts for: of the weapon itself, or the average of its kind. */
    public float weaponSeconds(int hand, boolean normalized) {
        if (!normalized) {
            return attackTimes.weapon(hand) / 1000.0f;
        }
        if (hand == RANGED_ATTACK) {
            return RangedWeapon.NORMALIZED_SECONDS;
        }
        Item weapon = usable(EQUIPMENT_SLOT_MAINHAND + hand);
        return weapon == null ? 2.4f : weapon.inventoryType == INVTYPE_2HWEAPON ? 3.3f
                : weapon.subClass == SUBCLASS_DAGGER ? 1.7f : 2.4f;
    }

    private void updateAttackPowerMods() {
        setInt(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS,
                equippedAttackPowerBonus + attackPowerAuraBonus);
        updateWeaponDamage();
    }

    /**
     * CMaNGOS HandleAuraModExpertise → UpdateExpertise(BASE_ATTACK) + UpdateExpertise(OFF_ATTACK).
     * Item-neutral ({@code EquippedItemClass == -1}) amounts.
     */
    public void applyExpertiseMod(int amount, boolean apply) {
        expertiseAuraMod += apply ? amount : -amount;
        updateExpertise();
    }

    /**
     * CMaNGOS UpdateExpertise weapon-dependent auras — tracked until equip changes;
     * {@link #updateExpertise()} applies only when the hand weapon fits.
     */
    public void applyWeaponExpertiseMod(int amount, int equippedItemClass, int subClassMask, boolean apply) {
        if (amount == 0) {
            return;
        }
        if (apply) {
            weaponExpertiseAuras.add(new int[]{amount, equippedItemClass, subClassMask});
        } else {
            for (int i = 0; i < weaponExpertiseAuras.size(); i++) {
                int[] row = weaponExpertiseAuras.get(i);
                if (row[0] == amount && row[1] == equippedItemClass && row[2] == subClassMask) {
                    weaponExpertiseAuras.remove(i);
                    break;
                }
            }
        }
        updateExpertise();
    }

    /**
     * CMaNGOS Player::UpdateExpertise — rating + item-neutral + per-hand weapon-fit auras; clamp ≥ 0.
     */
    public void updateExpertise() {
        int base = (int) ratingBonus(CombatRatings.CR_EXPERTISE) + expertiseAuraMod;
        setInt(UpdateFields.PLAYER_EXPERTISE, Math.max(0, base + weaponExpertiseForHand(false)));
        setInt(UpdateFields.PLAYER_OFFHAND_EXPERTISE, Math.max(0, base + weaponExpertiseForHand(true)));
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

    private int weaponExpertiseForHand(boolean offhand) {
        Item weapon = itemAt(0, offhand ? EQUIPMENT_SLOT_OFFHAND : EQUIPMENT_SLOT_MAINHAND);
        if (weapon == null || (offhand && weapon.itemClass != ITEM_CLASS_WEAPON)) {
            return 0;
        }
        int sum = 0;
        for (int[] row : weaponExpertiseAuras) {
            if (weapon.isFitToSpellRequirements(row[1], row[2])) {
                sum += row[0];
            }
        }
        return sum;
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
        armorOfAgility = agilityArmor();
        armorOfItems = armor;
        updateArmor();
        gearHealth = itemHealth;
        gearMana = itemMana;
        recalculateMaxHealthFromStamina();
        recalculateMaxManaFromIntellect();
    }

    private int agilityArmor() {
        return Math.max(0, getInt(UpdateFields.UNIT_FIELD_STAT1)) * 2;
    }

    /** Player::UpdateArmor after a buff or a curse on agility. True when the armor changed. */
    public boolean refreshArmor() {
        int now = agilityArmor();
        if (createHealth == 0 || now == armorOfAgility) {
            return false;
        }
        armorOfAgility = now;
        updateArmor();
        return true;
    }

    private int armorOfAgility;
    private int armorOfItems;
    private float itemArmorFactor = 1f;

    /** UNIT_MOD_ARMOR BASE_PCT: Toughness and the hide of a bear multiply the armor of items, not of agility. */
    public void modifyItemArmorPercent(int amount, boolean apply) {
        float factor = (100f + amount) / 100f;
        itemArmorFactor *= apply ? factor : 1f / factor;
        updateArmor();
    }

    private void updateArmor() {
        base(UpdateFields.UNIT_FIELD_RESISTANCES, armorOfAgility + Math.round(armorOfItems * itemArmorFactor));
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

    /**
     * Max health for a stamina total using this character's create health.
     * Returns 0 when create health was never set.
     */
    public int healthPoolForStamina(int stamina) {
        if (createHealth == 0) {
            return 0;
        }
        int max = createHealth + healthBonusFromStamina(Math.max(0, stamina));
        return Math.max(1, max);
    }

    /**
     * Max mana for an intellect total using this character's create mana.
     * Returns 0 when create mana was never set.
     */
    public int manaPoolForIntellect(int intellect) {
        if (createMana == 0) {
            return 0;
        }
        return Math.max(0, createMana + manaBonusFromIntellect(Math.max(0, intellect)));
    }

    /** CMaNGOS Unit::UpdateMaxHealth after stamina mods (create HP + bonus from current STAT_STAMINA). */
    public void recalculateMaxHealthFromStamina() {
        if (createHealth == 0) {
            return;
        }
        base(UpdateFields.UNIT_FIELD_MAXHEALTH, Math.max(1,
                createHealth + healthBonusFromStamina(getInt(UpdateFields.UNIT_FIELD_STAT2)) + gearHealth));
        if (health() > maxHealth()) {
            setHealth(maxHealth());
        }
    }

    /** CMaNGOS UpdateMaxPower(POWER_MANA) after intellect mods. */
    public void recalculateMaxManaFromIntellect() {
        if (createMana == 0) {
            return;
        }
        base(UpdateFields.UNIT_FIELD_MAXPOWER1, Math.max(0,
                createMana + manaBonusFromIntellect(getInt(UpdateFields.UNIT_FIELD_STAT3)) + gearMana));
        int max = getInt(UpdateFields.UNIT_FIELD_MAXPOWER1);
        if (getInt(UpdateFields.UNIT_FIELD_POWER1) > max) {
            setInt(UpdateFields.UNIT_FIELD_POWER1, max);
        }
    }

    /** CMaNGOS Unit::GetHealthBonusFromStamina: first 20 stamina 1 hp each, then 10 hp per point. */
    static int healthBonusFromStamina(int stamina) {
        int base = Math.min(stamina, 20);
        return base + (stamina - base) * 10;
    }

    /** CMaNGOS Unit::GetManaBonusFromIntellect: first 20 intellect 1 mana each, then 15 per point. */
    static int manaBonusFromIntellect(int intellect) {
        int base = Math.min(intellect, 20);
        return base + (intellect - base) * 15;
    }

    /**
     * Spend Hero unspent points into a base stat (0=str .. 4=spi). Refuses ordinary classes
     * and invalid amounts. Preserves current HP and mana percentages.
     */
    public boolean spendHeroStat(int stat, int amount) {
        if (!ClasslessCharacterPolicy.isClassless(this)) {
            return false;
        }
        int oldHp = health();
        int oldMaxHp = maxHealth();
        int oldMana = getInt(UpdateFields.UNIT_FIELD_POWER1);
        int oldMaxMana = getInt(UpdateFields.UNIT_FIELD_MAXPOWER1);
        if (!heroStats.spend(stat, amount)) {
            return false;
        }
        ClasslessCharacterPolicy.applyStartingStats(this, levelStats);
        restoreResourcePercent(oldHp, oldMaxHp, oldMana, oldMaxMana);
        return true;
    }

    /**
     * Commit absolute Hero spent totals from a draft Apply. Refuses ordinary classes
     * and over-budget allocations. Preserves current HP and mana percentages.
     */
    public boolean applyHeroStats(int[] spent) {
        if (!ClasslessCharacterPolicy.isClassless(this)) {
            return false;
        }
        int oldHp = health();
        int oldMaxHp = maxHealth();
        int oldMana = getInt(UpdateFields.UNIT_FIELD_POWER1);
        int oldMaxMana = getInt(UpdateFields.UNIT_FIELD_MAXPOWER1);
        if (!heroStats.applyAbsolute(spent)) {
            return false;
        }
        ClasslessCharacterPolicy.applyStartingStats(this, levelStats);
        restoreResourcePercent(oldHp, oldMaxHp, oldMana, oldMaxMana);
        return true;
    }

    /**
     * Refund all committed spent points to unspent. First reset is free; later resets
     * cost {@link org.tbc.world.classless.HeroStatResetCost#nextCopperCost(int)}.
     */
    public boolean resetHeroStats() {
        if (!ClasslessCharacterPolicy.isClassless(this)) {
            return false;
        }
        if (heroStats.totalBudget() - heroStats.unspent() <= 0) {
            return false;
        }
        int cost = org.tbc.world.classless.HeroStatResetCost.nextCopperCost(heroStats.resetCount());
        if (cost > money) {
            return false;
        }
        int oldHp = health();
        int oldMaxHp = maxHealth();
        int oldMana = getInt(UpdateFields.UNIT_FIELD_POWER1);
        int oldMaxMana = getInt(UpdateFields.UNIT_FIELD_MAXPOWER1);
        if (cost > 0) {
            setMoney(money - cost);
        }
        heroStats.resetSpent();
        heroStats.setResetCount(heroStats.resetCount() + 1);
        ClasslessCharacterPolicy.applyStartingStats(this, levelStats);
        restoreResourcePercent(oldHp, oldMaxHp, oldMana, oldMaxMana);
        return true;
    }

    public void restoreResourcePercent(int oldHp, int oldMaxHp, int oldMana, int oldMaxMana) {
        if (oldMaxHp > 0) {
            setHealth(Math.max(1, Math.round(oldHp * (float) maxHealth() / oldMaxHp)));
        }
        int newMaxMana = getInt(UpdateFields.UNIT_FIELD_MAXPOWER1);
        if (oldMaxMana > 0 && newMaxMana > 0) {
            setInt(UpdateFields.UNIT_FIELD_POWER1,
                    Math.min(newMaxMana, Math.round(oldMana * (float) newMaxMana / oldMaxMana)));
        }
    }

    /** Persist copy (CharacterStore snapshot) — the create values are not update fields the DB stores. */
    public void copyCreateStatsFrom(Player src) {
        levelStats = src.levelStats;
        createHealth = src.createHealth;
        createMana = src.createMana;
        nextLevelXp = src.nextLevelXp;
        manaRegenInterruptPerSecond = src.manaRegenInterruptPerSecond;
        System.arraycopy(src.createStats, 0, createStats, 0, 5);
        heroStats.copyFrom(src.heroStats);
        heroTrainerTiers.replaceWith(src.heroTrainerTiers.all());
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
        int pb2 = (facialHair & 0xFF) | (REST_STATE_NORMAL << 24);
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
        setRestBonus(restBonus);
        applyLanguageSkills();
        movement.x = x;
        movement.y = y;
        movement.z = z;
        movement.o = o;
        applyEquippedVisuals();
    }

    /**
     * Before {@link #applyCreateFields}, which cuts health and mana down to what the level alone gives. What was
     * remembered while loading stands: it has been cut down since.
     */
    public void rememberPools() {
        if (savedHealth == 0) {
            rememberPools(health(), getInt(UpdateFields.UNIT_FIELD_POWER1));
        }
    }

    /** What the character had when it was saved, until {@link #restorePools}. */
    public void rememberPools(int health, int mana) {
        savedHealth = health;
        savedMana = mana;
    }

    /** A copy made between loading and logging in still has to get them back. */
    public void rememberPoolsOf(Player other) {
        rememberPools(other.savedHealth, other.savedMana);
    }

    /** Gear, auras and talents have raised the maximum again. */
    public void restorePools() {
        if (savedHealth > 0 && alive()) {
            setHealth(Math.min(savedHealth, maxHealth()));
            setInt(UpdateFields.UNIT_FIELD_POWER1, Math.min(savedMana, getInt(UpdateFields.UNIT_FIELD_MAXPOWER1)));
        }
        savedHealth = 0;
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

    /** The damage that is worth 7.5 rage to the one who deals it, at this level. */
    public static float rageConversion(int level) {
        return 0.0091107836f * level * level + 3.225598133f * level + 4.2652911f;
    }

    /** CMaNGOS Player::RewardRage; stored rage is display×10 (max 1000). */
    public void rewardRageFromHit(int damage, boolean crit) {
        rewardRageFromHit(damage, crit, false);
    }

    /** A blow with the off hand counts its own speed, and half as much. */
    public void rewardRageFromHit(int damage, boolean crit, boolean offhand) {
        boolean classless = org.tbc.world.classless.ClasslessCharacterPolicy.isClassless(this);
        if ((!classless && powerType != POWER_RAGE) || damage <= 0) {
            return;
        }
        float conv = rageConversion(level);
        float speed = getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME + (offhand ? 1 : 0)) / 1000.0f;
        float hitFactor = (int) (speed * (crit ? 7f : 3.5f) / (offhand ? 2 : 1));
        float addRage = (damage / conv * 7.5f + hitFactor) / 2.0f * (1f + rageFromDamageDealtBonus / 100f);
        int add = (int) (addRage * 10);
        if (classless) {
            setRage(rage() + add);
        } else {
            setPower(power() + add);
        }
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

    public void queueNextMeleeSwing() {
        queueNextMeleeSwing(0);
    }

    public void queueNextMeleeSwing(int bonusDamage) {
        nextMeleeSwingQueued = true;
        nextMeleeBonus = bonusDamage;
    }

    /**
     * Spell::prepare for ON_NEXT_SWING — queue CURRENT_MELEE_SPELL; cast() lands on the next mainhand swing.
     */
    public void queueNextMeleeSpell(int spellId, int castCount, int bonusDamage) {
        nextMeleeSwingQueued = true;
        nextMeleeSpellId = spellId;
        nextMeleeCastCount = castCount;
        nextMeleeBonus = bonusDamage;
    }

    public boolean hasNextMeleeSwingQueued() {
        return nextMeleeSwingQueued;
    }

    public boolean hasNextMeleeSpellQueued() {
        return nextMeleeSwingQueued && nextMeleeSpellId != 0;
    }

    public int peekNextMeleeSpellId() {
        return nextMeleeSpellId;
    }

    public int peekNextMeleeCastCount() {
        return nextMeleeCastCount;
    }

    public int consumeNextMeleeSwing() {
        int bonus = nextMeleeBonus;
        nextMeleeSwingQueued = false;
        nextMeleeBonus = 0;
        nextMeleeSpellId = 0;
        nextMeleeCastCount = 0;
        return bonus;
    }

    public int queuedNextMeleeBonus() {
        return nextMeleeSwingQueued ? nextMeleeBonus : 0;
    }

    public void applyEquippedVisuals() {
        for (int slot = 0; slot < EQUIPMENT_SLOT_END; slot++) {
            setVisibleItemSlot(slot, null);
        }
        for (Item it : items.values()) {
            if (it.bag != 0 || it.slot < 0) {
                continue;
            }
            setGuid(UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + it.slot * 2,
                    Guid.HIGH_ITEM | (Guid.low(it.guid) & 0xFFFFFFFFL));
            if (it.slot < EQUIPMENT_SLOT_END) {
                setVisibleItemSlot(it.slot, it);
            }
        }
        refreshSheath();
    }

    /**
     * CMaNGOS Player::SetVisibleItemSlot — paper-doll / 3D model entry for an equipment slot.
     * Clears creator, enchantment columns, and properties (stale values corrupt client gear draw).
     * Pass {@code null} to clear (unequip).
     */
    public void setVisibleItemSlot(int slot, Item item) {
        if (slot < 0 || slot >= EQUIPMENT_SLOT_END) {
            return;
        }
        int creator = UpdateFields.PLAYER_VISIBLE_ITEM_1_CREATOR + slot * MAX_VISIBLE_ITEM_OFFSET;
        setGuid(creator, 0);
        int base = UpdateFields.PLAYER_VISIBLE_ITEM_1_0 + slot * MAX_VISIBLE_ITEM_OFFSET;
        // VisibleBase+0 = entry; +1..+11 = inspected enchantments (CMaNGOS zeros all).
        for (int i = 0; i < 12; i++) {
            setInt(base + i, 0);
        }
        if (item != null) {
            setInt(base, item.entry);
            setInt(base + 1, item.enchant);
            setInt(base + 2, item.tempEnchant);
            for (int i = Item.FIRST_SOCKET; i < Item.ENCHANT_SLOTS; i++) {
                setInt(base + 1 + i, item.enchantIn(i));
            }
        }
        int props = UpdateFields.PLAYER_VISIBLE_ITEM_1_PROPERTIES + slot * MAX_VISIBLE_ITEM_OFFSET;
        // The id is the low half of its field: a suffix is negative and would fill the other half.
        setInt(props, item == null ? 0 : item.randomProperty & 0xFFFF);
        setInt(props + 1, item == null ? 0 : item.propertySeed);
    }

    /**
     * UNIT_FIELD_BYTES_2 sheath byte after equip change.
     * Do not auto-draw (SHEATH_STATE_MELEE): CMaNGOS leaves UNARMED until CMSG_SETSHEATHED.
     * Clear to UNARMED when no weapon slots are equipped.
     */
    public void refreshSheath() {
        int sheath = getInt(UpdateFields.UNIT_FIELD_BYTES_2) & 0xFF;
        if (itemAt(0, EQUIPMENT_SLOT_MAINHAND) == null
                && itemAt(0, EQUIPMENT_SLOT_OFFHAND) == null
                && itemAt(0, EQUIPMENT_SLOT_RANGED) == null) {
            sheath = 0;
        }
        int shapeshift = shapeshiftForm();
        setInt(UpdateFields.UNIT_FIELD_BYTES_2,
                sheath | (PLAYER_CONTROLLED_DEBUFF_LIMIT << 8) | (shapeshift << 24));
    }

    public static int visibleItemEntryField(int slot) {
        return UpdateFields.PLAYER_VISIBLE_ITEM_1_0 + slot * MAX_VISIBLE_ITEM_OFFSET;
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

    /** PLAYER_FARSIGHT — set by SPELL_EFFECT_ADD_FARSIGHT; CMSG_FAR_SIGHT reads it. */
    public long farSightGuid() {
        return getGuid(UpdateFields.PLAYER_FARSIGHT);
    }

    /** The client moves its camera when this field changes. */
    public void setFarSightGuid(long guid) {
        setGuid(UpdateFields.PLAYER_FARSIGHT, guid);
        if (session != null) {
            var values = UpdateBuilder.maybeCompress(UpdateBuilder.values(this, UpdateFields.PLAYER_FARSIGHT,
                    UpdateFields.PLAYER_FARSIGHT + 1));
            session.send(values.opcode(), values.payload());
        }
    }

    /** This player moves the unit with this guid, by Mind Control or Eyes of the Beast. */
    public boolean steers(long guid) {
        return possessing && charmGuid == guid;
    }

    public long cameraViewGuid() {
        return cameraViewGuid;
    }

    /** Camera::SetView / ResetView with update_far_sight_field=false (CMSG_FAR_SIGHT). */
    public void setCameraViewGuid(long guid) {
        cameraViewGuid = guid;
    }

    /** CMaNGOS GetCharmGuid — possessed / charmed unit under client control. */
    public long charmGuid() {
        return charmGuid;
    }

    /**
     * CMaNGOS Unit::TakePossessOf — FLAG_POSSESSED + PLAYER_CONTROLLED, camera,
     * {@code SMSG_CLIENT_CONTROL_UPDATE} enable, empty possess {@code SMSG_PET_SPELLS}.
     */
    public boolean takePossessOf(Unit possessed) {
        if (possessed == null || !possessed.alive() || possessed.guid == guid) {
            return false;
        }
        if (charmGuid != 0) {
            return false;
        }
        int flags = possessed.getInt(UpdateFields.UNIT_FIELD_FLAGS);
        flags |= UNIT_FLAG_POSSESSED;
        if ((getInt(UpdateFields.UNIT_FIELD_FLAGS) & UNIT_FLAG_PLAYER_CONTROLLED) != 0) {
            flags |= UNIT_FLAG_PLAYER_CONTROLLED;
        }
        possessed.setInt(UpdateFields.UNIT_FIELD_FLAGS, flags);
        charmGuid = possessed.guid;
        possessing = true;
        // The client takes the unit that its camera follows as the one it moves.
        setFarSightGuid(possessed.guid);
        setCameraViewGuid(possessed.guid);
        updateClientControl(possessed, true);
        // CMaNGOS: PossessSpellInitialize only when not possessing own pet.
        boolean ownPet = possessed instanceof Creature c && c.pet
                && pet != null && pet.guid == possessed.guid;
        if (!ownPet) {
            possessSpellInitialize(possessed);
        }
        return true;
    }

    /**
     * CMaNGOS Unit::TakeCharmOf (advertised) — charmGuid + CharmSpellInitialize pet bar;
     * no UNIT_FLAG_POSSESSED / no client-control handoff.
     */
    public boolean takeCharmOf(Unit charmed) {
        if (charmed == null || !charmed.alive() || charmed.guid == guid) {
            return false;
        }
        if (charmGuid != 0) {
            return false;
        }
        int flags = charmed.getInt(UpdateFields.UNIT_FIELD_FLAGS);
        if ((getInt(UpdateFields.UNIT_FIELD_FLAGS) & UNIT_FLAG_PLAYER_CONTROLLED) != 0) {
            flags |= UNIT_FLAG_PLAYER_CONTROLLED;
        } else {
            flags &= ~UNIT_FLAG_PLAYER_CONTROLLED;
        }
        charmed.setInt(UpdateFields.UNIT_FIELD_FLAGS, flags);
        charmGuid = charmed.guid;
        charmSpellInitialize(charmed);
        return true;
    }

    /** CMaNGOS Unit::Uncharm for possess/charm — clear flags, revoke control, hide pet bar. */
    public void uncharm(Unit target) {
        if (target == null || charmGuid == 0 || charmGuid != target.guid) {
            return;
        }
        int flags = target.getInt(UpdateFields.UNIT_FIELD_FLAGS);
        flags &= ~UNIT_FLAG_POSSESSED;
        boolean ownPet = pet != null && pet.guid == target.guid && !pet.enslaved;
        if (!ownPet && !(target instanceof Player)) {
            flags &= ~UNIT_FLAG_PLAYER_CONTROLLED;
        }
        target.setInt(UpdateFields.UNIT_FIELD_FLAGS, flags);
        charmGuid = 0;
        if (possessing) {
            setFarSightGuid(0);
        }
        possessing = false;
        setCameraViewGuid(0);
        updateClientControl(target, false);
        hidePetActionBar();
    }

    /** CMaNGOS Player::UpdateClientControl → SMSG_CLIENT_CONTROL_UPDATE. */
    public void updateClientControl(Unit target, boolean enabled) {
        if (session == null || target == null) {
            return;
        }
        WowBuffer b = new WowBuffer(16);
        b.putPackedGuid(target.guid);
        b.putU8(enabled ? 1 : 0);
        session.send(Opcodes.SMSG_CLIENT_CONTROL_UPDATE, b.array());
    }

    /**
     * CMaNGOS Player::PossessSpellInitialize — pet bar for possessed unit
     * (react/command packed 0, empty action bar, spellCount 0).
     */
    public void possessSpellInitialize(Unit charm) {
        if (session == null || charm == null) {
            return;
        }
        WowBuffer b = new WowBuffer(8 + 4 + 4 + 40 + 2);
        b.putU64(charm.guid);
        b.putU32(0);
        b.putU32(0);
        for (int i = 0; i < 10; i++) {
            b.putU32(0);
        }
        b.putU8(0);
        b.putU8(0);
        session.send(Opcodes.SMSG_PET_SPELLS, b.array());
    }

    /**
     * CMaNGOS Player::CharmSpellInitialize — pet bar with DEFENSIVE/FOLLOW + InitPetActionBar.
     */
    public void charmSpellInitialize(Unit charm) {
        if (session == null || charm == null) {
            return;
        }
        int[] bar = new int[PetHandlerBar.MAX];
        PetHandlerBar.seedDefaults(bar);
        WowBuffer b = new WowBuffer(8 + 4 + 4 + 40 + 2);
        b.putU64(charm.guid);
        b.putU32(0);
        // Unit.h ReactStates DEFENSIVE / CommandStates FOLLOW (PetHandler constants).
        b.putU8(1);
        b.putU8(1);
        b.putU16(0);
        for (int i = 0; i < 10; i++) {
            b.putU32(bar[i]);
        }
        b.putU8(0);
        b.putU8(0);
        session.send(Opcodes.SMSG_PET_SPELLS, b.array());
    }

    /** CMaNGOS RemovePetActionBar — SMSG_PET_SPELLS guid 0. */
    public void hidePetActionBar() {
        if (session == null) {
            return;
        }
        WowBuffer b = new WowBuffer(8);
        b.putU64(0);
        session.send(Opcodes.SMSG_PET_SPELLS, b.array());
    }

    /** Offer a summon destination (SMSG_SUMMON_REQUEST path). */
    public void offerSummon(long summoner, int mapId, float x, float y, float z, long expireAtMs) {
        summonerGuid = summoner;
        summonMapId = mapId;
        summonX = x;
        summonY = y;
        summonZ = z;
        summonExpireMs = expireAtMs;
    }

    /**
     * CMSG_SUMMON_RESPONSE — CMaNGOS SummonIfPossible. Returns true when teleport should run.
     */
    public boolean summonIfPossible(boolean agree, long summoner, long nowMs) {
        if (summoner != summonerGuid) {
            return false;
        }
        if (!agree) {
            summonExpireMs = 0;
            return false;
        }
        if (summonExpireMs < nowMs) {
            return false;
        }
        summonExpireMs = 0;
        summonerGuid = 0;
        return true;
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

    /** SPELL_AURA_MOD_REPUTATION_GAIN — GetTotalAuraModifier in CalculateReputationGain. */
    private int reputationGainBonus;
    /** SPELL_AURA_MOD_XP_PCT — summed percent for GiveXP (single-aura product). */
    private int xpPctBonus;
    /** SPELL_AURA_MOD_RAGE_FROM_DAMAGE_DEALT — GetTotalAuraModifier in RewardRage. */
    private int rageFromDamageDealtBonus;
    /** SPELL_AURA_MOD_RANGED_ATTACK_POWER_OF_STAT_PERCENT — [stat, amount, appliedBonus]. */
    private final java.util.ArrayList<int[]> rangedApOfStatPercentMods = new java.util.ArrayList<>();

    public void applyReputationGainMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        reputationGainBonus += apply ? amount : -amount;
    }

    public int reputationGainBonus() {
        return reputationGainBonus;
    }

    /** CMaNGOS SPELL_AURA_MOD_XP_PCT apply/unapply for GiveXP. */
    public void applyXpPctMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        xpPctBonus += apply ? amount : -amount;
    }

    public int xpPctBonus() {
        return xpPctBonus;
    }

    /** CMaNGOS SPELL_AURA_MOD_RAGE_FROM_DAMAGE_DEALT apply/unapply for RewardRage. */
    public void applyRageFromDamageDealtMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        rageFromDamageDealtBonus += apply ? amount : -amount;
    }

    public int rageFromDamageDealtBonus() {
        return rageFromDamageDealtBonus;
    }

    /**
     * CMaNGOS UpdateAttackPowerAndDamage(true) RAP-of-stat portion:
     * GetStat(misc) * amount / 100 into UNIT_FIELD_RANGED_ATTACK_POWER_MODS.
     */
    public void applyRangedAttackPowerOfStatPercentMod(int stat, int amount, boolean apply) {
        if (amount == 0 || stat < 0 || stat > 4 || isWandUser()) {
            return;
        }
        if (apply) {
            int bonus = (int) (getInt(UpdateFields.UNIT_FIELD_STAT0 + stat) * amount / 100.0f);
            rangedApOfStatPercentMods.add(new int[]{stat, amount, bonus});
            setInt(UpdateFields.UNIT_FIELD_RANGED_ATTACK_POWER_MODS,
                    getInt(UpdateFields.UNIT_FIELD_RANGED_ATTACK_POWER_MODS) + bonus);
            ranged.show();
            return;
        }
        for (int i = 0; i < rangedApOfStatPercentMods.size(); i++) {
            int[] m = rangedApOfStatPercentMods.get(i);
            if (m[0] == stat && m[1] == amount) {
                setInt(UpdateFields.UNIT_FIELD_RANGED_ATTACK_POWER_MODS,
                        getInt(UpdateFields.UNIT_FIELD_RANGED_ATTACK_POWER_MODS) - m[2]);
                rangedApOfStatPercentMods.remove(i);
                ranged.show();
                return;
            }
        }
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

    /** SPELL_AURA_MOD_FACTION_REPUTATION_GAIN — [factionId, amount]. */
    private final java.util.ArrayList<int[]> factionReputationGainMods = new java.util.ArrayList<>();

    /** CMaNGOS SPELL_AURA_MOD_FACTION_REPUTATION_GAIN apply/unapply. */
    public void applyFactionReputationGainMod(int factionId, int amount, boolean apply) {
        if (factionId == 0 || amount == 0) {
            return;
        }
        if (apply) {
            factionReputationGainMods.add(new int[]{factionId, amount});
            return;
        }
        for (int i = 0; i < factionReputationGainMods.size(); i++) {
            int[] m = factionReputationGainMods.get(i);
            if (m[0] == factionId && m[1] == amount) {
                factionReputationGainMods.remove(i);
                return;
            }
        }
    }

    /** CMaNGOS GetTotalAuraModifierByMiscValue(SPELL_AURA_MOD_FACTION_REPUTATION_GAIN, faction). */
    public int factionReputationGainBonus(int factionId) {
        if (factionId == 0) {
            return 0;
        }
        int sum = 0;
        for (int[] m : factionReputationGainMods) {
            if (m[0] == factionId) {
                sum += m[1];
            }
        }
        return sum;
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

    /** CMaNGOS PLAYER_SKILL_INDEX / MAKE_PAIR32(id, step) / MAKE_SKILL_VALUE. */
    public void setSkill(int slot, int skillId, int value, int max) {
        setSkill(slot, skillId, value, max, 0);
    }

    public void setSkill(int slot, int skillId, int value, int max, int step) {
        if (slot < 0 || slot >= 127) {
            return;
        }
        int base = UpdateFields.PLAYER_SKILL_INFO_1_1 + slot * 3;
        setInt(base, (skillId & 0xFFFF) | ((step & 0xFFFF) << 16));
        setInt(base + 1, (value & 0xFFFF) | ((max & 0xFFFF) << 16));
    }

    public boolean hasSkill(int skillId) {
        int want = skillId & 0xFFFF;
        for (int slot = 0; slot < 127; slot++) {
            if ((getInt(UpdateFields.PLAYER_SKILL_INFO_1_1 + slot * 3) & 0xFFFF) == want) {
                return true;
            }
        }
        return false;
    }

    /**
     * CMaNGOS Player::ModifySkillBonus — temp bonus in low 16 of skill slot word+2;
     * permanent (talent) in high 16. No-op if skill not learned.
     */
    public boolean modifySkillBonus(int skillId, int diff, boolean permanent) {
        if (skillId == 0 || diff == 0) {
            return false;
        }
        int want = skillId & 0xFFFF;
        for (int slot = 0; slot < 127; slot++) {
            int base = UpdateFields.PLAYER_SKILL_INFO_1_1 + slot * 3;
            if ((getInt(base) & 0xFFFF) != want) {
                continue;
            }
            int bonus = getInt(base + 2);
            int temp = (short) (bonus & 0xFFFF);
            int perm = (short) ((bonus >>> 16) & 0xFFFF);
            if (permanent) {
                perm += diff;
            } else {
                temp += diff;
            }
            setInt(base + 2, (temp & 0xFFFF) | ((perm & 0xFFFF) << 16));
            return true;
        }
        return false;
    }

    /** CMaNGOS GetSkillBonus(false) — temporary/item bonus. */
    public int skillTempBonus(int skillId) {
        return skillBonus(skillId, false);
    }

    /** CMaNGOS GetSkillBonus(true) — permanent/talent bonus. */
    public int skillPermBonus(int skillId) {
        return skillBonus(skillId, true);
    }

    private int skillBonus(int skillId, boolean permanent) {
        int want = skillId & 0xFFFF;
        for (int slot = 0; slot < 127; slot++) {
            int base = UpdateFields.PLAYER_SKILL_INFO_1_1 + slot * 3;
            if ((getInt(base) & 0xFFFF) != want) {
                continue;
            }
            int bonus = getInt(base + 2);
            return permanent ? (short) ((bonus >>> 16) & 0xFFFF) : (short) (bonus & 0xFFFF);
        }
        return 0;
    }

    /** CMaNGOS GetSkillValueBase — low 16 of PLAYER_SKILL_INFO value word. */
    public int skillValue(int skillId) {
        int want = skillId & 0xFFFF;
        for (int slot = 0; slot < 127; slot++) {
            int base = UpdateFields.PLAYER_SKILL_INFO_1_1 + slot * 3;
            if ((getInt(base) & 0xFFFF) == want) {
                return getInt(base + 1) & 0xFFFF;
            }
        }
        return 0;
    }

    /** CMaNGOS GetSkillValue: with the bonus of talents, gear and lures. */
    public int skillTotal(int skillId) {
        int pure = skillValue(skillId);
        return pure == 0 ? 0 : Math.max(0, pure + skillTempBonus(skillId) + skillPermBonus(skillId));
    }

    /** High 16 of PLAYER_SKILL_INFO value word. */
    public int skillMax(int skillId) {
        int want = skillId & 0xFFFF;
        for (int slot = 0; slot < 127; slot++) {
            int base = UpdateFields.PLAYER_SKILL_INFO_1_1 + slot * 3;
            if ((getInt(base) & 0xFFFF) == want) {
                return (getInt(base + 1) >>> 16) & 0xFFFF;
            }
        }
        return 0;
    }

    /** The PLAYER_SKILL_INFO fields of one skill; empty when the player does not have it. */
    public List<Integer> skillFields(int skillId) {
        for (int slot = 0; slot < 127; slot++) {
            int base = UpdateFields.PLAYER_SKILL_INFO_1_1 + slot * 3;
            if ((getInt(base) & 0xFFFF) == skillId) {
                return List.of(base, base + 1);
            }
        }
        return List.of();
    }

    /** CMaNGOS GetSkillStep — PAIR32 high part of PLAYER_SKILL_INFO. */
    public int skillStep(int skillId) {
        int want = skillId & 0xFFFF;
        for (int slot = 0; slot < 127; slot++) {
            int packed = getInt(UpdateFields.PLAYER_SKILL_INFO_1_1 + slot * 3);
            if ((packed & 0xFFFF) == want) {
                return (packed >>> 16) & 0xFFFF;
            }
        }
        return 0;
    }

    public void learnSkill(int skillId, int value, int max, int step) {
        learnSkill(skillId, value, max, step, false);
    }

    /**
     * CMaNGOS Player::UpdateSkill — add {@code diff} toward max; marks dirty skill fields for VALUES.
     * @return true when value changed
     */
    public boolean updateSkill(int skillId, int diff) {
        if (skillId == 0 || diff == 0) {
            return false;
        }
        int want = skillId & 0xFFFF;
        for (int slot = 0; slot < 127; slot++) {
            int base = UpdateFields.PLAYER_SKILL_INFO_1_1 + slot * 3;
            if ((getInt(base) & 0xFFFF) != want) {
                continue;
            }
            int packed = getInt(base + 1);
            int value = packed & 0xFFFF;
            int max = (packed >>> 16) & 0xFFFF;
            if (max == 0 || value == 0 || value >= max) {
                return false;
            }
            int next = value + diff;
            if (next > max) {
                next = max;
            }
            int step = (getInt(base) >>> 16) & 0xFFFF;
            setSkill(slot, skillId, next, max, step);
            // The character of a companion has no client that takes them.
            if (!dirtySkillFields.contains(base)) {
                dirtySkillFields.add(base);
                dirtySkillFields.add(base + 1);
            }
            return true;
        }
        return false;
    }

    /**
     * CMaNGOS Player::UpdateSkillsForLevel (SKILL_RANGE_LEVEL lines): max ← min(level×5, 375);
     * current value unchanged; a line with max 1 is skipped. SKILL_FLAG_MAXIMIZED needs
     * SkillRaceClassInfo.dbc, which is not loaded yet, so no line is maximized.
     * Also run after load: _LoadSkills recomputes the same max from the character's level.
     * @return PLAYER_SKILL_INFO value-word fields whose max changed
     */
    public List<Integer> updateSkillsForLevel() {
        List<Integer> out = new ArrayList<>();
        for (int slot = 0; slot < 127; slot++) {
            int base = UpdateFields.PLAYER_SKILL_INFO_1_1 + slot * 3;
            int skillId = getInt(base) & 0xFFFF;
            if (skillId == 0 || !SkillRange.isLevelRange(skillId)) {
                continue;
            }
            int packed = getInt(base + 1);
            int value = packed & 0xFFFF;
            int max = (packed >>> 16) & 0xFFFF;
            int maxNew = FreeEquipment.skillMax(this, skillId);
            if (max == 1 || max == maxNew) {
                continue;
            }
            setInt(base + 1, (value & 0xFFFF) | ((maxNew & 0xFFFF) << 16));
            out.add(base + 1);
        }
        return out;
    }

    /**
     * CMaNGOS Player::_LoadSkills fixed ranges: SKILL_RANGE_MONO -> 1/1, SKILL_RANGE_LEVEL -> max from
     * the current level (stored max ignored). Value is kept for LEVEL lines.
     */
    public void applySkillRangesOnLoad() {
        for (int slot = 0; slot < 127; slot++) {
            int base = UpdateFields.PLAYER_SKILL_INFO_1_1 + slot * 3;
            int skillId = getInt(base) & 0xFFFF;
            if (skillId == 0) {
                continue;
            }
            int value = getInt(base + 1) & 0xFFFF;
            if (SkillRange.isMonoRange(skillId)) {
                setInt(base + 1, 1 | (1 << 16));
            } else if (SkillRange.isLevelRange(skillId)) {
                setInt(base + 1, (value & 0xFFFF) | ((FreeEquipment.skillMax(this, skillId) & 0xFFFF) << 16));
            }
        }
    }

    private int[] skillInfoWords() {
        int[] words = new int[127 * 3];
        for (int i = 0; i < words.length; i++) {
            words[i] = getInt(UpdateFields.PLAYER_SKILL_INFO_1_1 + i);
        }
        return words;
    }

    /** Level-up VALUES must carry every PLAYER_SKILL_INFO word that changed (new max, new line). */
    private void addChangedSkillFields(int[] before, List<Integer> changed) {
        for (int i = 0; i < before.length; i++) {
            int field = UpdateFields.PLAYER_SKILL_INFO_1_1 + i;
            if (getInt(field) != before[i] && !changed.contains(field)) {
                changed.add(field);
            }
        }
    }

    /** Fields to push in SMSG_UPDATE_OBJECT VALUES after skill gain; cleared on take. */
    public List<Integer> takeDirtySkillFields() {
        if (dirtySkillFields.isEmpty()) {
            return List.of();
        }
        List<Integer> out = new ArrayList<>(dirtySkillFields);
        dirtySkillFields.clear();
        return out;
    }

    /**
     * CMaNGOS GetWeaponSkillIdForAttack — mainhand/offhand item GetSkill, else UNARMED on BASE.
     */
    public int weaponSkillIdForAttack(int hand) {
        Item weapon = usable(EQUIPMENT_SLOT_MAINHAND + hand);
        if (weapon != null) {
            int skill = WeaponSkills.skillForWeaponSubclass(weapon.subClass);
            if (skill != 0) {
                return skill;
            }
        }
        return hand == BASE_ATTACK ? WeaponSkills.SKILL_UNARMED : 0;
    }

    /**
     * CMaNGOS UpdateCombatSkills — chance from room-to-cap curve; on success UpdateWeaponSkill / UpdateDefense.
     * {@code chanceRoll} is unit [0,1); success when {@code chanceRoll * 100 < finalChancePct}.
     */
    public boolean updateCombatSkills(boolean defence, int hand, DoubleSupplier chanceRoll) {
        int skillId = defence ? WeaponSkills.SKILL_DEFENSE : weaponSkillIdForAttack(hand);
        if (skillId == 0) {
            return false;
        }
        int skill = skillValue(skillId);
        int skillMax = skillMax(skillId);
        boolean untrained = !defence && FreeEquipment.untrained(this, hand);
        // The curve of a trained weapon, although an untrained one stops much earlier.
        int reach = untrained ? SkillRange.maxForLevel(level) : skillMax;
        int room = reach - skill;
        if (skillMax == 0 || level == 0 || skill >= skillMax) {
            return false;
        }
        double skillGapLogGrowth = 0.22 * (1.0 + (12.0 / level));
        double levelCapScale = 1.0;
        double baseChance;
        if (room >= 7) {
            baseChance = (7.0 / reach) * levelCapScale
                    + skillGapLogGrowth * Math.log((room + 5.0) / 12.0);
        } else {
            baseChance = (room * room) / (7.0 * reach) * levelCapScale;
        }
        if (baseChance < 0) {
            baseChance = 0;
        }
        if (baseChance > 1) {
            baseChance = 1;
        }
        double finalChance = baseChance * 100.0 * (untrained ? FreeEquipment.learning() : 1f);
        if (chanceRoll.getAsDouble() * 100.0 >= finalChance) {
            return false;
        }
        if (defence) {
            return updateSkill(WeaponSkills.SKILL_DEFENSE, WeaponSkills.SKILL_GAIN_DEFENSE);
        }
        return updateWeaponSkill(hand);
    }

    /** CMaNGOS UpdateWeaponSkill — gain on equipped weapon skill or unarmed. */
    public boolean updateWeaponSkill(int hand) {
        if (attackTimes.claws()) {
            return false;
        }
        Item weapon = usable(EQUIPMENT_SLOT_MAINHAND + hand);
        if (weapon != null) {
            if (weapon.subClass == WeaponSkills.ITEM_SUBCLASS_WEAPON_FISHING_POLE) {
                return false;
            }
            int skill = WeaponSkills.skillForWeaponSubclass(weapon.subClass);
            if (skill != 0) {
                return updateSkill(skill, WeaponSkills.SKILL_GAIN_WEAPON);
            }
            return false;
        }
        if (hand == BASE_ATTACK) {
            return updateSkill(WeaponSkills.SKILL_UNARMED, WeaponSkills.SKILL_GAIN_WEAPON);
        }
        return false;
    }

    /** CMaNGOS SkillChance.* defaults ×10 (UpdateSkillPro Chance tenths of a percent). */
    public static final int SKILL_CHANCE_ORANGE = 100;
    public static final int SKILL_CHANCE_YELLOW = 75;
    public static final int SKILL_CHANCE_GREEN = 25;
    public static final int SKILL_CHANCE_GREY = 0;
    public static final int SKILL_GAIN_CRAFTING = 1;
    public static final int SKILL_GAIN_GATHERING = 1;

    /** CMaNGOS SkillGainChance — orange/yellow/green/grey band as tenths (1000 = 100%). */
    public static int skillGainChanceTenths(int skillValue, int grayLevel, int greenLevel, int yellowLevel) {
        if (skillValue >= grayLevel) {
            return SKILL_CHANCE_GREY * 10;
        }
        if (skillValue >= greenLevel) {
            return SKILL_CHANCE_GREEN * 10;
        }
        if (skillValue >= yellowLevel) {
            return SKILL_CHANCE_YELLOW * 10;
        }
        return SKILL_CHANCE_ORANGE * 10;
    }

    /**
     * CMaNGOS UpdateSkillPro — {@code roll1to1000} is irand(1,1000); success when roll ≤ chanceTenths.
     */
    public boolean updateSkillPro(int skillId, int chanceTenths, int diff, IntSupplier roll1to1000) {
        if (skillId == 0 || chanceTenths <= 0 || diff == 0) {
            return false;
        }
        if (skillMax(skillId) == 0 || skillValue(skillId) == 0 || skillValue(skillId) >= skillMax(skillId)) {
            return false;
        }
        int roll = roll1to1000.getAsInt();
        if (roll > chanceTenths) {
            return false;
        }
        return updateSkill(skillId, diff);
    }

    /**
     * CMaNGOS UpdateCraftSkill — SkillLineAbility band + UpdateSkillPro (no alchemy discovery).
     */
    public boolean updateCraftSkill(int spellId, SkillLineAbility catalog, IntSupplier roll1to1000) {
        if (catalog == null || spellId == 0) {
            return false;
        }
        SkillLineAbility.Entry e = catalog.bySpell(spellId);
        if (e == null || e.skillId() == 0) {
            return false;
        }
        int value = skillValue(e.skillId());
        int green = (e.maxValue() + e.minValue()) / 2;
        int chance = skillGainChanceTenths(value, e.maxValue(), green, e.minValue());
        return updateSkillPro(e.skillId(), chance, SKILL_GAIN_CRAFTING, roll1to1000);
    }

    /**
     * CMaNGOS UpdateGatherSkill — herbalism/mining/skinning/lockpicking/jewelcrafting bands.
     * Skinning/mining step-down uses CONFIG defaults 75 when steps &gt; 0.
     */
    public boolean updateGatherSkill(int skillId, int skillValue, int redLevel, int multiplicator,
                                     IntSupplier roll1to1000) {
        int red = redLevel == 1 ? 5 : redLevel;
        int chance = skillGainChanceTenths(skillValue, red + 100, red + 50, red + 25) * Math.max(1, multiplicator);
        return switch (skillId) {
            case Content.SKILL_HERBALISM, Content.SKILL_LOCKPICKING, Content.SKILL_JEWELCRAFTING ->
                    updateSkillPro(skillId, chance, SKILL_GAIN_GATHERING, roll1to1000);
            case Content.SKILL_SKINNING -> {
                int steps = 75;
                yield updateSkillPro(skillId, chance >> (skillValue / steps), SKILL_GAIN_GATHERING, roll1to1000);
            }
            case Content.SKILL_MINING -> {
                int steps = 75;
                yield updateSkillPro(skillId, chance >> (skillValue / steps), SKILL_GAIN_GATHERING, roll1to1000);
            }
            default -> false;
        };
    }

    /**
     * CMaNGOS UpdateFishingSkill — grace steps then UpdateSkillPro(1000, 1).
     * {@code fishingSteps} accumulates; on threshold, skill +1 and steps reduce.
     */
    public boolean updateFishingSkill(IntSupplier roll0InclusiveSteps) {
        int value = skillValue(Content.SKILL_FISHING);
        if (value >= skillMax(Content.SKILL_FISHING) || skillMax(Content.SKILL_FISHING) == 0) {
            return false;
        }
        int stepsNeeded = fishingStepsNeededToLevelUp(value);
        fishingSteps++;
        if (roll0InclusiveSteps.getAsInt() == 0) {
            fishingSteps++;
        }
        if (fishingSteps < stepsNeeded) {
            return false;
        }
        fishingSteps -= stepsNeeded;
        return updateSkillPro(Content.SKILL_FISHING, 1000, 1, () -> 1);
    }

    /** CMaNGOS GetFishingStepsNeededToLevelUp. */
    public static int fishingStepsNeededToLevelUp(int skillValue) {
        if (skillValue < 75) {
            return 1;
        }
        if (skillValue <= 300) {
            return skillValue / 44;
        }
        return skillValue / 31;
    }

    /** When canUnlearn, CMSG_UNLEARN_SKILL may clear the skill (SkillRaceClassInfo SKILL_FLAG_CAN_UNLEARN). */
    public void learnSkill(int skillId, int value, int max, int step, boolean canUnlearn) {
        int free = -1;
        int want = skillId & 0xFFFF;
        for (int slot = 0; slot < 127; slot++) {
            int id = getInt(UpdateFields.PLAYER_SKILL_INFO_1_1 + slot * 3) & 0xFFFF;
            if (id == want) {
                setSkill(slot, skillId, value, max, step);
                if (canUnlearn) {
                    unlearnableSkills.add(want);
                }
                return;
            }
            if (free < 0 && id == 0) {
                free = slot;
            }
        }
        if (free >= 0) {
            setSkill(free, skillId, value, max, step);
            if (canUnlearn) {
                unlearnableSkills.add(want);
            }
        }
    }

    /** SetSkillStep(id, 0) — clear skill when SKILL_FLAG_CAN_UNLEARN. */
    public boolean unlearnSkill(int skillId) {
        int want = skillId & 0xFFFF;
        if (!unlearnableSkills.contains(want)) {
            return false;
        }
        for (int slot = 0; slot < 127; slot++) {
            int base = UpdateFields.PLAYER_SKILL_INFO_1_1 + slot * 3;
            if ((getInt(base) & 0xFFFF) == want) {
                setSkill(slot, 0, 0, 0, 0);
                unlearnableSkills.remove(want);
                return true;
            }
        }
        return false;
    }

    void applyLanguageSkills() {
        for (int skill : org.tbc.world.content.ChrStatic.languageSkills(race)) {
            learnSkill(skill, 300, 300, 0);
        }
        for (int spell : org.tbc.world.content.ChrStatic.languageSpells(race)) {
            if (!spells.contains(spell)) {
                spells.add(spell);
            }
        }
    }

    /** CMaNGOS Player::removeSpell — SPELL_EFFECT_UNLEARN_SPECIALIZATION. */
    public void removeSpell(int spellId) {
        if (spellId <= 0) {
            return;
        }
        spells.remove((Integer) spellId);
    }

    /** Domain setup: both players are in an active duel (logout.md cantLogout). */
    public void engageDuel(Player other) {
        if (other == null) {
            return;
        }
        duelOpponent = other;
        other.duelOpponent = this;
        duelPhase = 1;
        other.duelPhase = 1;
    }

    /** Player::UpdateDuelFlag — countdown of 3 seconds, then startTime is set. */
    public void promoteDuel(long nowMs) {
        if (duelCountdownStartMs == 0 || nowMs < duelCountdownStartMs + 3000) {
            return;
        }
        duelCountdownStartMs = 0;
        duelStartedAtMs = nowMs;
        if (duelOpponent != null) {
            duelOpponent.duelCountdownStartMs = 0;
            duelOpponent.duelStartedAtMs = nowMs;
        }
    }

    /** Player::DuelComplete — clear arbiter pairing on both sides and destroy the flag GO. */
    public void completeDuel() {
        long arbiter = duelArbiterGuid;
        Player other = duelOpponent;
        duelOpponent = null;
        duelPhase = 0;
        duelCountdownStartMs = 0;
        duelStartedAtMs = 0;
        duelArbiterGuid = 0;
        setDuelFlag(null);
        victim = 0;
        if (other != null) {
            other.duelOpponent = null;
            other.duelPhase = 0;
            other.duelCountdownStartMs = 0;
            other.duelStartedAtMs = 0;
            other.duelArbiterGuid = 0;
            other.setDuelFlag(null);
            other.victim = 0;
        }
        if (arbiter == 0) {
            return;
        }
        WowBuffer d = new WowBuffer(8);
        d.putU64(arbiter);
        byte[] pkt = d.array();
        if (session != null) {
            session.send(Opcodes.SMSG_DESTROY_OBJECT, pkt);
        }
        if (other != null && other.session != null && other.session != session) {
            other.session.send(Opcodes.SMSG_DESTROY_OBJECT, pkt);
        }
    }

    public GameObject duelFlag() {
        return duelFlag;
    }

    public void setDuelFlag(GameObject flag) {
        duelFlag = flag;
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
     * CMaNGOS Loot::ShowContentTo after EffectSkinning — SMSG_LOOT_RESPONSE pickpocketing.
     */
    public void showSkinningLoot(long guid) {
        lastSkinningLootGuid = guid;
    }

    public long lastSkinningLootGuid() {
        return lastSkinningLootGuid;
    }

    /**
     * CMaNGOS Loot::ShowContentTo after RemovedInsignia — SMSG_LOOT_RESPONSE corpse.
     */
    public void showInsigniaLoot(long guid) {
        lastInsigniaLootGuid = guid;
    }

    public long lastInsigniaLootGuid() {
        return lastInsigniaLootGuid;
    }

    /** CMaNGOS SMSG_PLAYER_SKINNED uint8 — 1 when death timer forced repop. */
    public void setLastSkinnedRepop(int repop) {
        lastSkinnedRepop = repop;
    }

    public int lastSkinnedRepop() {
        return lastSkinnedRepop;
    }

    /**
     * CMaNGOS Loot::ShowContentTo after EffectPickPocket — SMSG_LOOT_RESPONSE pickpocketing.
     */
    public void showPickpocketLoot(long guid) {
        lastPickpocketLootGuid = guid;
    }

    public long lastPickpocketLootGuid() {
        return lastPickpocketLootGuid;
    }

    /**
     * CMaNGOS Loot::ShowContentTo after EffectDisEnchant — item loot pickpocketing.
     */
    public void showDisenchantLoot(long guid) {
        lastDisenchantLootGuid = guid;
    }

    public long lastDisenchantLootGuid() {
        return lastDisenchantLootGuid;
    }

    /**
     * CMaNGOS Loot::ShowContentTo after EffectProspecting — item loot pickpocketing.
     */
    public void showProspectingLoot(long guid) {
        lastProspectingLootGuid = guid;
    }

    public long lastProspectingLootGuid() {
        return lastProspectingLootGuid;
    }

    /**
     * CMaNGOS SendLoot after EffectOpenLock — item loot pickpocketing.
     */
    public void showOpenLockLoot(long guid) {
        lastOpenLockLootGuid = guid;
    }

    public long lastOpenLockLootGuid() {
        return lastOpenLockLootGuid;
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

    public void prepareGossipMenu(int menuId, int[] optionIds) {
        prepareGossipMenu(menuId, optionIds, null, null);
    }

    public void prepareGossipMenu(int menuId, int[] optionIds, int[] actionMenus) {
        prepareGossipMenu(menuId, optionIds, actionMenus, null);
    }

    public void prepareGossipMenu(int menuId, int[] optionIds, int[] actionMenus, int[] actionPois) {
        gossipMenuId = menuId;
        gossipOptionIds = optionIds == null ? new int[0] : optionIds.clone();
        gossipActionMenus = actionMenus == null ? new int[gossipOptionIds.length] : actionMenus.clone();
        gossipActionPois = actionPois == null ? new int[gossipOptionIds.length] : actionPois.clone();
    }

    public boolean hasGossipOption(int menuId, int listId) {
        return gossipOptionIds != null && menuId == gossipMenuId
                && listId >= 0 && listId < gossipOptionIds.length;
    }

    public int gossipOptionId(int listId) {
        return gossipOptionIds[listId];
    }

    public int gossipActionMenu(int listId) {
        return gossipActionMenus[listId];
    }

    /** action_script_id per option of the menu that {@link #prepareGossipMenu} set. */
    public void gossipActionScripts(int[] scripts) {
        gossipActionScripts = scripts;
    }

    public int gossipActionScript(int listId) {
        return listId < gossipActionScripts.length ? gossipActionScripts[listId] : 0;
    }

    public int gossipActionPoi(int listId) {
        return gossipActionPois[listId];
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
