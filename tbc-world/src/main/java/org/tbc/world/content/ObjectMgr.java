package org.tbc.world.content;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.DbPool;
import org.tbc.world.ai.DbScriptStore;
import org.tbc.world.ai.EventAiStore;
import org.tbc.world.combat.Factions;
import org.tbc.world.content.catalog.CreatureCatalog;
import org.tbc.world.content.catalog.GameObjectCatalog;
import org.tbc.world.content.catalog.ItemCatalog;
import org.tbc.world.content.catalog.QuestCatalog;
import org.tbc.world.content.catalog.SpawnCatalog;
import org.tbc.world.combat.MainhandWeaponStats;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Guild;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.DbcFile;
import org.tbc.world.script.ScriptRegistry;
import org.tbc.world.spell.SpellEngine;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.LongSupplier;

/** ObjectMgr: playercreateinfo, creatures, gossip, quests from tbc-db. */
public final class ObjectMgr implements CreatureCatalog, GameObjectCatalog, ItemCatalog, QuestCatalog, SpawnCatalog {
    private static final Logger log = LoggerFactory.getLogger(ObjectMgr.class);
    private static final int GOSSIP_MAX_MENU_ITEMS = 32;
    static final int GOSSIP_OPTION_GOSSIP = 1;
    static final int GOSSIP_OPTION_QUESTGIVER = 2;
    static final int GOSSIP_OPTION_VENDOR = 3;
    static final int GOSSIP_OPTION_TAXIVENDOR = 4;
    static final int GOSSIP_OPTION_TRAINER = 5;
    static final int GOSSIP_OPTION_SPIRITHEALER = 6;
    static final int GOSSIP_OPTION_SPIRITGUIDE = 7;
    static final int GOSSIP_OPTION_INNKEEPER = 8;
    static final int GOSSIP_OPTION_BANKER = 9;
    static final int GOSSIP_OPTION_PETITIONER = 10;
    static final int GOSSIP_OPTION_TABARDDESIGNER = 11;
    static final int GOSSIP_OPTION_BATTLEFIELD = 12;
    static final int GOSSIP_OPTION_AUCTIONEER = 13;
    static final int GOSSIP_OPTION_STABLEPET = 14;
    static final int GOSSIP_OPTION_ARMORER = 15;
    static final int GOSSIP_OPTION_UNLEARNTALENTS = 16;
    static final int GOSSIP_OPTION_UNLEARNPETSKILLS = 17;
    static final int GOSSIP_OPTION_BOT = 99;
    private static final int CLASS_HUNTER = 3;


    /** Prefer {@link PointOfInterest#lionsPrideInn()}. */
    public static PointOfInterest lionsPrideInnPoi() {
        return PointOfInterest.lionsPrideInn();
    }

    public final Map<Long, CreateInfo> createInfo = new HashMap<>();
    public final EventAiStore eventAiStore = new EventAiStore();
    public final DbScriptStore dbScriptStore = new DbScriptStore();
    /** Applies EventAI spawn casts (Permanent Feign Death, etc.) without a live World session. */
    private final SpellEngine eventAiSpells = new SpellEngine();
    /**
     * creature_template MinLevelMana (and seeds). Entry → mana pool before PowerMultiplier.
     * Mana Wyrm 15274 and other caster NPCs need this for the client mana bar / Mana Tap.
     */
    public final Map<Integer, Integer> creatureMana = new HashMap<>();
    public final Map<Integer, List<Integer>> createSpells = new HashMap<>();
    /** player_classlevelstats / player_levelstats (create-self.md "Stats (level 1)"). */
    public final LevelStats levelStats = new LevelStats();
    /** SkillLineAbility.dbc — craft skill-up bands by spell id. */
    public final SkillLineAbility skillLineAbilities = SkillLineAbility.seeded();
    /** Packed like {@code SMSG_ACTION_BUTTONS}: action in low 24 bits, {@code ActionButtonType} in high 8. */
    public final Map<Integer, int[]> createActions = new HashMap<>();
    public final Map<Integer, List<CreateItem>> createItems = new HashMap<>();
    public final List<CreateSkill> createSkills = new ArrayList<>();
    public final Map<Integer, List<Integer>> startOutfit = new HashMap<>();
    public final Map<Integer, CreatureTemplate> creatures = new HashMap<>();
    public Factions factions;
    public final Map<Integer, List<LootRow>> creatureLoot = new HashMap<>();
    /** gameobject_loot_template keyed by chest loot id (gameobject_template.data[1]). */
    public final Map<Integer, List<LootRow>> gameObjectLoot = new HashMap<>();
    public final Map<Integer, Float> modelCombatReach = new HashMap<>();
    public final Map<Integer, QuestTemplate> quests = new HashMap<>();
    public final Map<Integer, ItemTemplate> items = new HashMap<>();

    @Override
    public CreatureTemplate creature(int entry) {
        return creatures.get(entry);
    }

    @Override
    public GameObjectTemplate gameObject(int entry) {
        return gameObjects.get(entry);
    }

    @Override
    public ItemTemplate item(int entry) {
        return items.get(entry);
    }

    @Override
    public QuestTemplate quest(int questId) {
        return quests.get(questId);
    }

    /** creature_template.EquipmentTemplateId by creature entry. Missing or 0 means no virtual gear. */
    public final Map<Integer, Integer> equipmentByEntry = new HashMap<>();
    /** creature_equip_template.entry → equipentry1..3 item ids. */
    public final Map<Integer, int[]> equipmentItems = new HashMap<>();
    public final Map<Integer, GameObjectTemplate> gameObjects = new HashMap<>();
    public final Map<Integer, PageText> pageTexts = new HashMap<>();
    /** Character DB `item_text` (ObjectMgr::GetItemText). */
    public final Map<Integer, String> itemTexts = new HashMap<>();
    public final Map<Integer, NpcText> npcTexts = new HashMap<>();
    public final List<Spawn> spawns = new ArrayList<>();
    /** Creature guids that were loaded from the world `creature` table (not memory seeds). */
    final Set<Integer> dbCreatureGuids = new HashSet<>();
    public final List<Spawn> goSpawns = new ArrayList<>();
    public final Map<Integer, List<Spawn>> eventCreatures = new HashMap<>();
    public final Map<Integer, List<Spawn>> eventGameObjects = new HashMap<>();
    public final Map<Integer, AreaTrigger> areaTriggers = new HashMap<>();
    /** areatrigger_tavern ids — CMSG_AREATRIGGER enter sets REST_TYPE_IN_TAVERN. */
    public final Set<Integer> tavernAreaTriggers = new HashSet<>();
    public final Map<Integer, List<Integer>> vendorItems = new HashMap<>();
    /** npc_vendor_template keyed by template id (CMaNGOS m_mCacheVendorTemplateItemMap). */
    public final Map<Integer, List<Integer>> vendorTemplateItems = new HashMap<>();
    /** creature_template.VendorTemplateId → npc_vendor_template.entry. */
    public final Map<Integer, Integer> vendorTemplateId = new HashMap<>();
    public final Map<Integer, Integer> gossipMenuIds = new HashMap<>();
    public final Map<Integer, Integer> gossipTextIds = new HashMap<>();
    public final Map<Integer, List<GossipMenuItem>> gossipOptions = new HashMap<>();
    public final Map<Integer, PointOfInterest> pointsOfInterest = new HashMap<>();
    public final Map<Integer, List<Integer>> questGivers = new HashMap<>();
    public final Map<Integer, List<Integer>> questInvolved = new HashMap<>();
    public final Map<Integer, List<Integer>> goQuestGivers = new HashMap<>();
    public final Map<Integer, List<Integer>> goQuestInvolved = new HashMap<>();
    public final Map<Integer, QuestExtras> questExtras = new HashMap<>();
    public final Map<Integer, CreatureHitObjective> questCreatureHits = new HashMap<>();
    public final Map<Integer, EmoteNearNpcObjective> questEmoteNearNpc = new HashMap<>();
    /** quest_template.RewSpell / RewSpellCast. */
    public final Map<Integer, Integer> questRewSpell = new HashMap<>();
    public final Map<Integer, Integer> areaTriggerQuests = new HashMap<>();

    /** TaxiNodes.dbc row used by GetNearestTaxiNode. Mount flags = MountCreatureID != 0. */
    public final Map<Integer, Integer> battleMasterBg = new HashMap<>();
    /** npc_trainer keyed by creature entry (CMaNGOS m_mCacheTrainerSpellMap). */
    public final Map<Integer, List<TrainerSpell>> trainerSpells = new HashMap<>();
    /** npc_trainer_template keyed by template id (CMaNGOS m_mCacheTrainerTemplateSpellMap). */
    public final Map<Integer, List<TrainerSpell>> trainerTemplateSpells = new HashMap<>();
    public final Map<Integer, Integer> trainerClass = new HashMap<>();
    /** creature_template.TrainerType (0 class, 1 mounts, 2 tradeskills, 3 pets). */
    public final Map<Integer, Integer> trainerTypeByEntry = new HashMap<>();
    /** creature_template.TrainerTemplateId → npc_trainer_template.entry. */
    public final Map<Integer, Integer> trainerTemplateId = new HashMap<>();
    /** spell_chain keyed by spell_id (CMaNGOS SpellMgr). */
    public final Map<Integer, SpellChainNode> spellChain = new HashMap<>();
    /** spell_template.BaseLevel — fallback when trainer row reqlevel is 0. */
    public final Map<Integer, Integer> spellBaseLevel = new HashMap<>();
    public final Map<Integer, TaxiNode> taxiNodes = new HashMap<>();
    public final Map<Long, TaxiHop> taxiPaths = new HashMap<>();
    public final Map<Integer, ZoneWeather> weather = new HashMap<>();
    public final AuctionRegistry auctions = new AuctionRegistry();
    public final GuildRegistry guilds = new GuildRegistry();
    public final ArenaTeamRegistry arenaTeams = new ArenaTeamRegistry();
    /** Talent.dbc / TalentTab.dbc. Player.cpp LearnTalent. */
    public final Map<Integer, Talent> talents = new HashMap<>();
    public final Map<Integer, TalentTab> talentTabs = new HashMap<>();
    public final AtomicInteger nextGuildId = new AtomicInteger(1);
    public final AtomicInteger nextCreatureLow = new AtomicInteger(1_000_000);

    public final PetitionRegistry petitions = new PetitionRegistry();


    public void load(DbPool world, ScriptRegistry scripts) {
        load(world, scripts, null);
    }

    public void load(DbPool world, ScriptRegistry scripts, Path dataDir) {
        if (world == null) {
            WorldDefaultsSeed.defaults(this);
            WorldDefaultsSeed.queryDefaults(this);
            loadStartOutfit(dataDir);
            loadTalents(dataDir);
            levelStats.loadGt(dataDir);
            DurabilityCosts.load(dataDir);
            skillLineAbilities.loadFromDataDir(dataDir);
            loadPublishedQuestOverlays();
            return;
        }
        try (Connection c = world.get()) {
            try {
                PlayerCreateLoader.load(this, c);
            } catch (Exception e) {
                log.warn("playercreateinfo load failed: {}", e.getMessage());
            }
            levelStats.load(c);
            CreatureLoader.load(this, c);
            eventAiStore.load(c);
            dbScriptStore.load(c);
            SpawnLoader.load(this, c);
            QuestLoader.load(this, c);
            WorldTableLoader.areaTriggers(this, c);
            ItemLoader.load(this, c);
            VendorLoader.load(this, c);
            try {
                GossipLoader.load(this, c);
            } catch (Exception e) {
                log.debug("gossip load skipped: {}", e.getMessage());
            }
            GameObjectLoader.load(this, c);
            WorldTableLoader.weatherAndBattlemasters(this, c);
            TrainerLoader.load(this, c);
        } catch (Exception e) {
            log.warn("ObjectMgr SQL load failed, using defaults: {}", e.getMessage());
            WorldDefaultsSeed.defaults(this);
        }
        if (createInfo.isEmpty()) {
            WorldDefaultsSeed.defaults(this);
        }
        if (createActions.isEmpty()) {
            CreateActionSeed.seed(this);
        }
        // SQL item rows may lack spell columns until loadItemSpells; always force usable seeds.
        mergeUsableItemSpells(ItemSeed.hearthstone());
        mergeUsableItemSpells(ItemSeed.toughJerky());
        mergeUsableItemSpells(ItemSeed.refreshingSpringWater());
        WorldDefaultsSeed.queryDefaults(this);
        loadStartOutfit(dataDir);
        loadTalents(dataDir);
        levelStats.loadGt(dataDir);
        DurabilityCosts.load(dataDir);
        skillLineAbilities.loadFromDataDir(dataDir);
        loadPublishedQuestOverlays();
    }

    public void loadPublishedQuestOverlays() {
        loadPublishedQuestOverlays(Path.of("content", "quests", "published"));
    }

    public void loadPublishedQuestOverlays(Path dir) {
        if (dir == null || !Files.isDirectory(dir)) {
            return;
        }
        try (java.util.stream.Stream<Path> stream = Files.list(dir)) {
            List<Path> files = stream
                    .filter(p -> {
                        String n = p.getFileName().toString().toLowerCase();
                        return Files.isRegularFile(p) && (n.endsWith(".yaml") || n.endsWith(".yml"));
                    })
                    .sorted()
                    .toList();
            for (Path file : files) {
                try {
                    applyQuestOverlay(QuestOverlayYaml.read(file));
                } catch (Exception e) {
                    log.warn("quest overlay {}: {}", file, e.getMessage());
                }
            }
        } catch (Exception e) {
            log.debug("quest overlay dir skipped: {}", e.getMessage());
        }
    }

    void applyQuestOverlay(QuestOverlayYaml.Overlay o) {
        if (o == null || o.id <= 0) {
            return;
        }
        quests.put(o.id, new QuestTemplate(
                o.id, o.title, o.minLevel, o.type, o.rewMoney, o.details, o.objectives,
                o.reqCreatureId[0], o.reqCreatureCount[0], o.reqItemId[0], o.reqItemCount[0],
                o.questLevel, 0, o.rewItemId, o.rewItemCount, 0, 0, 0, 0,
                o.reqCreatureId[1], o.reqCreatureCount[1],
                o.reqCreatureId[2], o.reqCreatureCount[2],
                o.reqCreatureId[3], o.reqCreatureCount[3],
                o.reqItemId[1], o.reqItemCount[1], o.reqItemId[2], o.reqItemCount[2],
                o.reqItemId[3], o.reqItemCount[3], o.prevQuestId, o.requiredRaces, o.zoneOrSort));
        if (o.giverNpc != 0) {
            addQuestRelation(questGivers, o.giverNpc, o.id);
        }
        if (o.turnInNpc != 0) {
            addQuestRelation(questInvolved, o.turnInNpc, o.id);
        }
        if (o.rewSpell != 0) {
            questRewSpell.put(o.id, o.rewSpell);
        }
        for (QuestOverlayYaml.CreatureOverlay c : o.creatures) {
            creatures.put(c.entry(), new CreatureTemplate(c.entry(), c.name(), c.display(), c.faction(),
                    100, 1, c.npcFlags(), "", "", 0));
        }
        for (QuestOverlayYaml.SpawnOverlay s : o.spawns) {
            boolean present = false;
            for (Spawn existing : spawns) {
                if (existing.guid() == s.guid()) {
                    present = true;
                    break;
                }
            }
            if (!present) {
                spawns.add(new Spawn(s.guid(), s.entry(), s.map(), s.x(), s.y(), s.z(), s.o(),
                        0f, s.movementType()));
            }
        }
    }

    /**
     * CMaNGOS SendTrainerList — npc_trainer rows for the entry plus npc_trainer_template via TrainerTemplateId.
     */
    public List<TrainerSpell> spellsForTrainer(int entry) {
        List<TrainerSpell> direct = trainerSpells.getOrDefault(entry, List.of());
        int tmpl = trainerTemplateId.getOrDefault(entry, 0);
        List<TrainerSpell> fromTemplate = tmpl == 0
                ? List.of()
                : trainerTemplateSpells.getOrDefault(tmpl, List.of());
        if (direct.isEmpty()) {
            return fromTemplate;
        }
        if (fromTemplate.isEmpty()) {
            return direct;
        }
        List<TrainerSpell> merged = new ArrayList<>(direct.size() + fromTemplate.size());
        merged.addAll(direct);
        merged.addAll(fromTemplate);
        return merged;
    }

    public int trainerType(int entry) {
        Integer fromMeta = trainerTypeByEntry.get(entry);
        if (fromMeta != null) {
            return fromMeta;
        }
        CreatureTemplate t = creatures.get(entry);
        return t == null ? 0 : t.trainerType();
    }

    /**
     * CMaNGOS SendListInventory — npc_vendor for the entry plus npc_vendor_template via VendorTemplateId.
     */
    public List<Integer> itemsForVendor(int entry) {
        List<Integer> direct = vendorItems.getOrDefault(entry, List.of());
        int tmpl = vendorTemplateId.getOrDefault(entry, 0);
        List<Integer> fromTemplate = tmpl == 0
                ? List.of()
                : vendorTemplateItems.getOrDefault(tmpl, List.of());
        if (direct.isEmpty()) {
            return fromTemplate;
        }
        if (fromTemplate.isEmpty()) {
            return direct;
        }
        List<Integer> merged = new ArrayList<>(direct.size() + fromTemplate.size());
        for (int item : direct) {
            if (!merged.contains(item)) {
                merged.add(item);
            }
        }
        for (int item : fromTemplate) {
            if (!merged.contains(item)) {
                merged.add(item);
            }
        }
        return merged;
    }

    public boolean hasVendorStock(Creature c) {
        return c != null && !itemsForVendor(c.entry).isEmpty();
    }

    public boolean dbCreature(int guid) {
        return dbCreatureGuids.contains(guid);
    }

    public void markDbCreature(int guid) {
        if (guid != 0) {
            dbCreatureGuids.add(guid);
        }
    }

    public Spawn creatureSpawn(int guid) {
        for (Spawn s : spawns) {
            if (s.guid() == guid) {
                return s;
            }
        }
        return null;
    }

    static void addQuestRelation(Map<Integer, List<Integer>> dest, int entry, int questId) {
        List<Integer> list = dest.computeIfAbsent(entry, k -> new ArrayList<>());
        if (!list.contains(questId)) {
            list.add(questId);
        }
    }

    void mergeUsableItemSpells(ItemTemplate seed) {
        ItemTemplate t = items.get(seed.entry);
        if (t == null) {
            items.put(seed.entry, seed);
            return;
        }
        for (int i = 0; i < 5; i++) {
            if (seed.spellId[i] != 0) {
                t.spellId[i] = seed.spellId[i];
                t.spellTrigger[i] = seed.spellTrigger[i];
                t.spellCharges[i] = seed.spellCharges[i];
            }
        }
    }

    /** MapDataContainer::GetBattleMasterBG — 0 if the entry is not a battlemaster. */
    public int battleMasterBgType(int creatureEntry) {
        return battleMasterBg.getOrDefault(creatureEntry, 0);
    }

    /** Pack one playercreateinfo_action row into the 132-slot bar of (race, class). */
    void putCreateAction(int race, int clazz, int button, int action, int type) {
        int[] buttons = createActions.computeIfAbsent((int) key(race, clazz), x -> new int[132]);
        if (button >= 0 && button < 132) {
            buttons[button] = (action & 0xFFFFFF) | ((type & 0xFF) << 24);
        }
    }

    /** Append Hero Battlecaster ranks when SQL loaded the trainer without them. */
    void ensureBattlecasterOnTrainer(int entry) {
        List<TrainerSpell> list = trainerSpells.computeIfAbsent(entry, e -> new ArrayList<>());
        appendBattlecasterIfMissing(list, org.tbc.world.classless.CasterArmorPolicy.SPELL_BATTLECASTER_LEATHER,
                org.tbc.world.classless.CasterArmorPolicy.REQ_LEVEL_BATTLECASTER_LEATHER);
        appendBattlecasterIfMissing(list, org.tbc.world.classless.CasterArmorPolicy.SPELL_BATTLECASTER_MAIL,
                org.tbc.world.classless.CasterArmorPolicy.REQ_LEVEL_BATTLECASTER_MAIL);
        appendBattlecasterIfMissing(list, org.tbc.world.classless.CasterArmorPolicy.SPELL_BATTLECASTER_PLATE,
                org.tbc.world.classless.CasterArmorPolicy.REQ_LEVEL_BATTLECASTER_PLATE);
    }

    private static void appendBattlecasterIfMissing(List<TrainerSpell> list, int spell, int reqLevel) {
        for (TrainerSpell t : list) {
            if (t.spell() == spell) {
                return;
            }
        }
        list.add(new TrainerSpell(spell, org.tbc.world.classless.CasterArmorPolicy.TRAINER_COST_BATTLECASTER, reqLevel));
    }

    void addSpawnIfMissing(int guid, int entry, int map, float x, float y, float z, float o) {
        if (spawns.stream().noneMatch(s -> s.guid() == guid)) {
            spawns.add(new Spawn(guid, entry, map, x, y, z, o));
        }
    }

    /** Editor pose edit: replace position/orientation of creature spawn {@code guid}, keep the rest. */
    public void moveSpawn(int guid, float x, float y, float z, float o) {
        spawns.replaceAll(s -> s.guid() == guid ? s.withPose(x, y, z, o) : s);
    }

    @Override
    public List<Spawn> creatureSpawns() {
        return java.util.Collections.unmodifiableList(spawns);
    }

    @Override
    public List<Spawn> gameObjectSpawns() {
        return java.util.Collections.unmodifiableList(goSpawns);
    }

    public static long taxiKey(int from, int to) {
        return ((long) from << 32) | (to & 0xFFFFFFFFL);
    }

    /** ObjectMgr.h GetItemText miss. */
    public static final String MISSING_ITEM_TEXT = "There is no info for this item";

    public String itemText(int id) {
        String text = itemTexts.get(id);
        return text != null ? text : MISSING_ITEM_TEXT;
    }

    /** ObjectMgr.cpp GetNearestTaxiNode. Alliance team 469 uses MountCreatureID[1]. */
    public int nearestTaxiNode(float x, float y, float z, int mapId, int team) {
        boolean alliance = team == 469;
        int id = 0;
        float best = Float.MAX_VALUE;
        boolean found = false;
        for (TaxiNode n : taxiNodes.values()) {
            if (n.mapId() != mapId) {
                continue;
            }
            if (alliance ? !n.alliance() : !n.horde()) {
                continue;
            }
            float dx = n.x() - x;
            float dy = n.y() - y;
            float dz = n.z() - z;
            float dist2 = dx * dx + dy * dy + dz * dz;
            if (!found || dist2 < best) {
                found = true;
                best = dist2;
                id = n.id();
            }
        }
        return id;
    }

    public int gossipMenuId(int entry) {
        return gossipMenuIds.getOrDefault(entry, 0);
    }

    public int gossipTextId(int menuId) {
        if (menuId == 0) {
            return Content.DEFAULT_GOSSIP_MESSAGE;
        }
        return gossipTextIds.getOrDefault(menuId, Content.DEFAULT_GOSSIP_MESSAGE);
    }

    public List<GossipMenuItem> gossipOptionsFor(Player p, Creature c) {
        if (c == null) {
            return List.of();
        }
        return gossipOptionsFor(p, c, gossipMenuId(c.entry));
    }

    public List<GossipMenuItem> gossipOptionsFor(Player p, Creature c, int menuId) {
        if (c == null) {
            return List.of();
        }
        List<GossipMenuItem> rows = gossipOptions.getOrDefault(menuId, List.of());
        List<GossipMenuItem> out = new ArrayList<>();
        for (GossipMenuItem it : rows) {
            if (includeGossipOption(p, c, it)) {
                out.add(it);
                if (out.size() == GOSSIP_MAX_MENU_ITEMS) {
                    break;
                }
            }
        }
        return out;
    }

    private boolean includeGossipOption(Player p, Creature c, GossipMenuItem it) {
        if (it.conditionId() != 0) {
            // Hero (classless): waive SQL classmask/level gates on Train only; isTrainerOf still applies.
            boolean classlessTrainer = it.optionId() == GOSSIP_OPTION_TRAINER
                    && org.tbc.world.classless.ClasslessCharacterPolicy.isClassless(p);
            if (!classlessTrainer) {
                return false;
            }
        }
        if ((it.npcFlag() & c.npcFlags) == 0) {
            return false;
        }
        return switch (it.optionId()) {
            case GOSSIP_OPTION_GOSSIP -> true;
            case GOSSIP_OPTION_QUESTGIVER, GOSSIP_OPTION_ARMORER, GOSSIP_OPTION_BOT,
                    GOSSIP_OPTION_UNLEARNTALENTS, GOSSIP_OPTION_UNLEARNPETSKILLS,
                    GOSSIP_OPTION_BATTLEFIELD -> false;
            case GOSSIP_OPTION_VENDOR -> hasVendorStock(c);
            case GOSSIP_OPTION_TRAINER -> isTrainerOf(p, c);
            case GOSSIP_OPTION_SPIRITHEALER -> p != null && (p.ghost || !p.alive());
            case GOSSIP_OPTION_STABLEPET -> p != null && p.clazz == CLASS_HUNTER;
            case GOSSIP_OPTION_TAXIVENDOR, GOSSIP_OPTION_SPIRITGUIDE, GOSSIP_OPTION_INNKEEPER,
                    GOSSIP_OPTION_BANKER, GOSSIP_OPTION_PETITIONER, GOSSIP_OPTION_TABARDDESIGNER,
                    GOSSIP_OPTION_AUCTIONEER -> true;
            default -> false;
        };
    }

    /**
     * CMaNGOS Creature::IsTrainerOf — non-empty spell list (entry or template) and type/class rules.
     * Used for gossip TRAINER option and CMSG_TRAINER_LIST / BUY.
     */
    public boolean isTrainerOf(Player p, Creature c) {
        if (p == null || c == null) {
            return false;
        }
        List<TrainerSpell> spells = spellsForTrainer(c.entry);
        if (spells.isEmpty()) {
            return false;
        }
        if (org.tbc.world.classless.ClasslessTrainerPolicy.isTrainerOf(p, c, this)) {
            return true;
        }
        int type = trainerType(c.entry);
        int reqClass = trainerClass.getOrDefault(c.entry, 0);
        return switch (type) {
            // Creature.cpp IsTrainerOf TRAINER_TYPE_CLASS — exact TrainerClass match.
            case org.tbc.world.session.TrainerHandler.TRAINER_TYPE_CLASS -> p.clazz == reqClass;
            case org.tbc.world.session.TrainerHandler.TRAINER_TYPE_TRADESKILLS -> true;
            case org.tbc.world.session.TrainerHandler.TRAINER_TYPE_PETS -> p.clazz == CLASS_HUNTER;
            // Mount race/exalted gating deferred; empty list already refused above.
            case org.tbc.world.session.TrainerHandler.TRAINER_TYPE_MOUNTS -> true;
            default -> false;
        };
    }

    public static long key(int race, int clazz) {
        return ((long) race << 8) | clazz;
    }

    void loadStartOutfit(Path dataDir) {
        if (dataDir == null) {
            return;
        }
        Path file = dataDir.resolve("dbc").resolve("CharStartOutfit.dbc");
        if (!Files.isRegularFile(file)) {
            log.debug("CharStartOutfit.dbc not at {}", file);
            return;
        }
        try {
            DbcFile dbc = DbcFile.load(file);
            int n = 0;
            for (int[] row : dbc.records) {
                if (row.length < 14) {
                    continue;
                }
                int rcg = row[1] & 0x00FFFFFF;
                List<Integer> ids = new ArrayList<>();
                for (int i = 2; i <= 13; i++) {
                    if (row[i] > 0) {
                        ids.add(row[i]);
                    }
                }
                if (!ids.isEmpty()) {
                    startOutfit.put(rcg, ids);
                    n++;
                }
            }
            log.info("CharStartOutfit {} race-class-gender rows from {}", n, file);
        } catch (Exception e) {
            log.warn("CharStartOutfit load failed: {}", e.getMessage());
        }
    }

    /** Talent.dbc / TalentTab.dbc. In-memory seed is Improved Heroic Strike 124 when DataDir is absent. */
    void loadTalents(Path dataDir) {
        if (dataDir == null) {
            return;
        }
        Path talentFile = dataDir.resolve("dbc").resolve("Talent.dbc");
        if (Files.isRegularFile(talentFile)) {
            try {
                DbcFile dbc = DbcFile.load(talentFile);
                for (int[] row : dbc.records) {
                    if (row.length < 21 || row[0] == 0) {
                        continue;
                    }
                    talents.put(row[0], new Talent(row[0], row[1], row[2], row[3],
                            row[4], row[5], row[6], row[7], row[8],
                            row[13], row[16], row[20]));
                }
            } catch (Exception e) {
                log.warn("Talent.dbc load failed: {}", e.getMessage());
            }
        }
        Path tabFile = dataDir.resolve("dbc").resolve("TalentTab.dbc");
        if (Files.isRegularFile(tabFile)) {
            try {
                DbcFile dbc = DbcFile.load(tabFile);
                for (int[] row : dbc.records) {
                    if (row.length < 21 || row[0] == 0) {
                        continue;
                    }
                    talentTabs.put(row[0], new TalentTab(row[0], row[20]));
                }
            } catch (Exception e) {
                log.warn("TalentTab.dbc load failed: {}", e.getMessage());
            }
        }
    }

    public void fillItemVisuals(Player p) {
        if (p == null) {
            return;
        }
        for (Item it : p.items.values()) {
            ItemTemplate t = items.get(it.entry);
            if (t == null) {
                continue;
            }
            it.displayId = t.displayId > 0 && t.displayId != it.entry ? t.displayId : 0;
            it.quality = t.quality;
            applyWeaponProto(it, t);
            if (it.durability <= 0) {
                it.durability = t.maxDurability;
            }
        }
    }

    /** CMaNGOS LearnDefaultSkills from playercreateinfo_skills. Languages are 300/300. */
    public void applyCreateSkills(Player p) {
        if (p == null) {
            return;
        }
        if (!createSkills.isEmpty()) {
            int raceBit = p.race <= 0 ? 0 : 1 << (p.race - 1);
            int classBit = p.clazz <= 0 ? 0 : 1 << (p.clazz - 1);
            for (CreateSkill cs : createSkills) {
                if (cs.skill() == 0) {
                    continue;
                }
                if (cs.raceMask() != 0 && (cs.raceMask() & raceBit) == 0) {
                    continue;
                }
                if (cs.classMask() != 0 && (cs.classMask() & classBit) == 0) {
                    continue;
                }
                if (ChrStatic.isLanguageSkill(cs.skill())) {
                    p.learnSkill(cs.skill(), 300, 300, cs.step());
                } else {
                    p.learnSkill(cs.skill(), 1, Math.max(1, p.level * 5), cs.step());
                }
            }
        }
        if (p.clazz == 3 && p.skillValue(Content.SKILL_SKINNING) < 1) {
            p.learnSkill(Content.SKILL_SKINNING, 1, Math.max(1, p.level * 5), 0);
        }
    }

    /** Cooking / First Aid / Fishing / Riding skills + apprentice spells (every class / Hero). */
    public void grantCreateSecondaries(Player p) {
        CreateSecondaries.grant(p);
    }

    public void giveStartItems(Player p, LongSupplier nextGuid) {
        if (p == null || nextGuid == null) {
            return;
        }
        int rcg = (p.race & 0xFF) | ((p.clazz & 0xFF) << 8) | ((p.gender & 0xFF) << 16);
        List<Integer> outfit = startOutfit.get(rcg);
        if (outfit != null) {
            for (int itemId : outfit) {
                storeCreateItem(p, itemId, 1, nextGuid);
            }
        }
        List<CreateItem> extra = createItems.get((int) key(p.race, p.clazz));
        if (extra != null) {
            for (CreateItem ci : extra) {
                storeCreateItem(p, ci.itemId(), ci.amount(), nextGuid);
            }
        }
        if (p.clazz == 3) {
            storeCreateItem(p, Content.ITEM_SKINNING_KNIFE, 1, nextGuid);
        }
        applyEquippedMelee(p);
    }

    /** Classless / custom start kits — equip or backpack listed item ids then recalc melee. */
    public void giveNamedStartItems(Player p, int[] itemIds, LongSupplier nextGuid) {
        if (p == null || nextGuid == null || itemIds == null) {
            return;
        }
        for (int itemId : itemIds) {
            storeCreateItem(p, itemId, 1, nextGuid);
        }
        applyEquippedMelee(p);
    }

    /**
     * CMaNGOS CanStoreNewItem / StoreNewItem: fill existing stacks up to {@code stackable}, then
     * new backpack slots. Returns each touched stack (merged or created). Missing templates are
     * treated as non-stackable (loot rows may reference entries before a seed exists).
     */
    public List<StoredItem> storeNewItem(Player p, int itemId, int count, LongSupplier nextGuid) {
        List<StoredItem> out = new ArrayList<>();
        if (p == null || nextGuid == null || count <= 0) {
            return out;
        }
        ItemTemplate t = items.get(itemId);
        int left = count;
        int maxStack = t == null ? 1 : Math.max(1, t.stackable);
        if (maxStack > 1) {
            for (int slot = Player.INVENTORY_SLOT_ITEM_START; slot < Player.INVENTORY_SLOT_ITEM_END && left > 0; slot++) {
                Item existing = p.itemAt(0, slot);
                if (existing == null || existing.entry != itemId || existing.count >= maxStack) {
                    continue;
                }
                int room = maxStack - existing.count;
                int add = Math.min(room, left);
                existing.count += add;
                left -= add;
                out.add(new StoredItem(existing, add, false));
            }
        }
        while (left > 0) {
            int bagSlot = firstFreeBackpack(p);
            if (bagSlot < 0) {
                break;
            }
            int stack = Math.min(left, maxStack);
            Item it = new Item(nextGuid.getAsLong(), itemId);
            it.ownerGuid = Guid.low(p.guid);
            it.bag = 0;
            it.slot = bagSlot;
            it.count = stack;
            if (t != null) {
                it.displayId = t.displayId;
                it.quality = t.quality;
                applyWeaponProto(it, t);
                it.durability = t.maxDurability;
            }
            p.items.put(Guid.low(it.guid), it);
            p.setGuid(org.tbc.world.net.wow8606.UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + bagSlot * 2,
                    Guid.HIGH_ITEM | (Guid.low(it.guid) & 0xFFFFFFFFL));
            out.add(new StoredItem(it, stack, true));
            left -= stack;
        }
        if (!out.isEmpty()) {
            p.dirty = true;
        }
        return out;
    }

    void ensureStackable(int entry, int minStack) {
        ItemTemplate t = items.get(entry);
        if (t != null && t.stackable < minStack) {
            t.stackable = minStack;
        }
    }

    private void storeCreateItem(Player p, int itemId, int amount, LongSupplier nextGuid) {
        ItemTemplate t = items.get(itemId);
        if (t == null || amount <= 0) {
            return;
        }
        int left = amount;
        while (left > 0) {
            int slot = firstFreeEquipSlot(p, t.inventoryType);
            if (slot < 0) {
                break;
            }
            addCreateItem(p, t, 1, slot, nextGuid);
            left--;
        }
        if (left > 0) {
            storeNewItem(p, itemId, left, nextGuid);
        }
    }

    /** First free viable equipment slot, else the first viable slot (swap). */
    public int destEquipSlot(Player p, int inventoryType) {
        int free = firstFreeEquipSlot(p, inventoryType);
        if (free >= 0) {
            return free;
        }
        int[] slots = equipSlots(inventoryType);
        return slots.length == 0 ? -1 : slots[0];
    }

    private static void addCreateItem(Player p, ItemTemplate t, int count, int slot, LongSupplier nextGuid) {
        Item it = new Item(nextGuid.getAsLong(), t.entry);
        it.ownerGuid = Guid.low(p.guid);
        it.bag = 0;
        it.slot = slot;
        it.count = Math.max(1, count);
        it.displayId = t.displayId;
        it.quality = t.quality;
        applyWeaponProto(it, t);
        it.durability = t.maxDurability;
        p.items.put(Guid.low(it.guid), it);
    }

    private static int firstFreeEquipSlot(Player p, int inventoryType) {
        for (int slot : equipSlots(inventoryType)) {
            if (p.itemAt(0, slot) == null) {
                return slot;
            }
        }
        return -1;
    }

    private static int firstFreeBackpack(Player p) {
        for (int slot = Player.INVENTORY_SLOT_ITEM_START; slot < Player.INVENTORY_SLOT_ITEM_END; slot++) {
            if (p.itemAt(0, slot) == null) {
                return slot;
            }
        }
        return -1;
    }

    /** InventoryType → equipment/bag slots. Player.cpp ViableEquipSlots; no dual-wield at create. */
    private static int[] equipSlots(int inventoryType) {
        return switch (inventoryType) {
            case 1 -> new int[]{0};
            case 2 -> new int[]{1};
            case 3 -> new int[]{2};
            case 4 -> new int[]{3};
            case 5, 20 -> new int[]{4};
            case 6 -> new int[]{5};
            case 7 -> new int[]{6};
            case 8 -> new int[]{7};
            case 9 -> new int[]{8};
            case 10 -> new int[]{9};
            case 11 -> new int[]{10, 11};
            case 12 -> new int[]{12, 13};
            case 13, 17, 21 -> new int[]{15};
            case 14, 22, 23 -> new int[]{16};
            case 15, 25, 26, 28 -> new int[]{17};
            case 16 -> new int[]{14};
            case 18 -> new int[]{19, 20, 21, 22};
            case 19 -> new int[]{18};
            default -> new int[0];
        };
    }

    public AreaTrigger areaTrigger(int id) {
        return areaTriggers.get(id);
    }

    /** ObjectMgr::IsTavernAreaTrigger — inn rest place. */
    public boolean isTavernAreaTrigger(int id) {
        return tavernAreaTriggers.contains(id);
    }

    public CreateInfo create(int race, int clazz) {
        CreateInfo i = createInfo.get(key(race, clazz));
        if (i == null) {
            i = createInfo.get(key(1, 1));
        }
        return i;
    }

    /**
     * Race starter from {@code playercreateinfo}: prefer warrior (class 1), else any row for the race,
     * else human warrior. Used by classless spawn (BE has no warrior row).
     */
    public CreateInfo createForRace(int race) {
        CreateInfo warrior = createInfo.get(key(race, 1));
        if (warrior != null) {
            return warrior;
        }
        for (var e : createInfo.entrySet()) {
            if ((int) (e.getKey() >> 8) == race) {
                return e.getValue();
            }
        }
        return createInfo.get(key(1, 1));
    }

    public Creature spawnCreature(int entry, int map, float x, float y, float z, float o, ScriptRegistry scripts) {
        return spawnCreature(entry, 0, map, x, y, z, o, scripts);
    }

    public Creature spawnCreature(Spawn s, ScriptRegistry scripts) {
        Creature c = spawnCreature(s.entry(), s.guid(), s.map(), s.x(), s.y(), s.z(), s.o(), scripts);
        if (s.guid() > 0) {
            c.guid = Guid.HIGH_CREATURE | (s.guid() & 0xFFFFFFFFL);
            c.setGuid(org.tbc.world.net.wow8606.UpdateFields.OBJECT_FIELD_GUID, c.guid);
        }
        c.spawnDist = s.spawnDist();
        c.movementType = s.movementType();
        c.respawnDelayMs = s.randomRespawnSecs() * 1000;
        c.corpseDelayMs = Math.min(c.respawnDelayMs * 9 / 10,
                org.tbc.world.combat.Combat.corpseDelayForRank(c.rank));
        c.startOocMotion();
        return c;
    }

    public GameObject spawnGameObject(Spawn s) {
        GameObject go = new GameObject();
        go.guid = Guid.HIGH_GAMEOBJECT | (s.guid() & 0xFFFFFFFFL);
        go.entry = s.entry();
        go.mapId = s.map();
        go.relocate(s.x(), s.y(), s.z(), s.o());
        go.setGuid(org.tbc.world.net.wow8606.UpdateFields.OBJECT_FIELD_GUID, go.guid);
        GameObjectTemplate t = gameObjects.get(s.entry());
        if (t != null) {
            go.type = t.type;
            go.displayId = t.displayId;
            go.name = t.name;
            go.spellFocusId = t.data[0];
            go.spellFocusDist = t.data[1];
        }
        return go;
    }

    private Creature spawnCreature(int entry, int spawnId, int map, float x, float y, float z, float o,
            ScriptRegistry scripts) {
        CreatureTemplate t = creatures.get(entry);
        if (t == null) {
            t = new CreatureTemplate(entry, "Creature", 10045, 7, 100, 1, 0, "", "", 0);
        }
        Creature c = new Creature();
        c.guid = Guid.HIGH_CREATURE | (nextCreatureLow.getAndIncrement() & 0xFFFFFFL);
        c.mapId = map;
        c.spawnId = Math.max(0, spawnId);
        c.relocate(x, y, z, o);
        c.spawnX = x;
        c.spawnY = y;
        c.spawnZ = z;
        c.spawnO = o;
        c.scriptName = t.scriptName();
        c.aiName = t.aiName() == null ? "" : t.aiName();
        c.extraFlags = t.extraFlags();
        c.inhabitType = t.inhabitType() > 0 ? t.inhabitType() : org.tbc.world.map.CreatureGrounding.DEFAULT_INHABIT;
        c.applyTemplate(entry, t.name(), t.display(), t.faction(), t.hp(), t.level());
        applyEquipment(c, entry);
        applyHeroWarriorTrainerVirtualItems(c, entry);
        c.applyCombatStats(t.minMeleeDmg(), t.maxMeleeDmg(), t.meleeAttackTime(), combatReach(t));
        applyCreatureMana(c, t);
        c.npcFlags = t.npcFlags();
        c.rank = t.rank();
        c.corpseDelayMs = Math.min(c.respawnDelayMs * 9 / 10,
                org.tbc.world.combat.Combat.corpseDelayForRank(c.rank));
        c.setInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_NPC_FLAGS, t.npcFlags());
        if (factions != null) {
            org.tbc.world.combat.FactionTemplate ft = factions.template(c);
            c.neutralToAll = ft != null && ft.isNeutralToAll();
        }
        org.tbc.world.ai.FactorySelector.selectAI(c, scripts);
        java.util.List<org.tbc.world.ai.EventAi.Script> rows = eventAiStore.scriptsFor(entry, c.spawnId);
        if (!rows.isEmpty()) {
            if (c.eventAi == null) {
                c.eventAi = new org.tbc.world.ai.EventAi();
            }
            c.eventAi.load(rows);
        } else if (entry == 103) {
            if (c.eventAi == null) {
                c.eventAi = new org.tbc.world.ai.EventAi();
            }
            c.eventAi.load(java.util.List.of(org.tbc.world.ai.EventAi.Script.aggroCast(7164)));
        } else if (entry == 17849) {
            // ACID Slain Outrunner — Permanent Feign Death on spawn (in-memory / missing SQL row).
            if (c.eventAi == null) {
                c.eventAi = new org.tbc.world.ai.EventAi();
            }
            c.eventAi.load(java.util.List.of(org.tbc.world.ai.EventAi.Script.spawnedCast(
                    SpellEngine.PERMANENT_FEIGN_DEATH,
                    org.tbc.world.ai.EventAi.CAST_FORCE_TARGET_SELF
                            | org.tbc.world.ai.EventAi.CAST_AURA_NOT_PRESENT)));
        }
        fireEventAiSpawned(c);
        return c;
    }

    /**
     * CMaNGOS Creature::LoadEquipment from the template's EquipmentTemplateId.
     * A missing item id leaves the slot empty. The hero-trainer override still runs after this.
     */
    private void applyEquipment(Creature c, int entry) {
        Integer set = equipmentByEntry.get(entry);
        if (set == null || set <= 0) {
            return;
        }
        int[] slots = equipmentItems.get(set);
        if (slots == null) {
            return;
        }
        for (int i = 0; i < 3 && i < slots.length; i++) {
            int itemId = slots[i];
            if (itemId <= 0) {
                c.clearVirtualItem(i);
                continue;
            }
            ItemTemplate item = items.get(itemId);
            if (item == null || item.displayId <= 0 || item.displayId == itemId) {
                continue;
            }
            c.setVirtualItem(i, item.displayId, item.itemClass, item.subClass, item.unk, item.material,
                    item.inventoryType, item.sheath);
        }
    }

    private static void applyHeroWarriorTrainerVirtualItems(Creature c, int entry) {
        if (entry != org.tbc.world.classless.HeroClassUnlock.NPC_HERO_WARRIOR_TRAINER) {
            return;
        }
        c.setInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_VIRTUAL_ITEM_SLOT_DISPLAY,
                org.tbc.world.classless.HeroClassUnlock.VIRTUAL_ITEM_SWORD_DISPLAY);
        c.setInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_VIRTUAL_ITEM_SLOT_DISPLAY + 1,
                org.tbc.world.classless.HeroClassUnlock.VIRTUAL_ITEM_SHIELD_DISPLAY);
    }

    /** CreatureEventAI EVENT_T_SPAWNED — must run before the first CREATE so corpse flags are on the wire. */
    public void fireEventAiSpawned(Creature c) {
        if (c == null || c.eventAi == null) {
            return;
        }
        c.eventAi.onSpawned(c, (cr, t, spellId) -> {
            SpellEngine.SpellInfo info = eventAiSpells.info(spellId);
            if (info != null) {
                eventAiSpells.apply(cr, t == null ? cr : t, info, 0L);
            }
        });
    }

    /**
     * CMaNGOS SelectLevel mana: MinLevelMana × PowerMultiplier, UnitClass mage → POWER_MANA.
     */
    void applyCreatureMana(Creature c, CreatureTemplate t) {
        if (c == null) {
            return;
        }
        int mana = creatureMana.getOrDefault(c.entry, 0);
        if (mana <= 0) {
            return;
        }
        float mult = t == null ? 1f : t.powerMultiplier();
        if (mult > 0f && mult != 1f) {
            mana = Math.max(1, Math.round(mana * mult));
        }
        c.applyMana(mana);
    }

    private float combatReach(CreatureTemplate t) {
        if (t.combatReach() > 0f) {
            return t.combatReach();
        }
        Float fromModel = modelCombatReach.get(t.display());
        if (fromModel != null && fromModel > 0f) {
            return fromModel;
        }
        return 1.5f;
    }

    /**
     * CMaNGOS Loot::FillLoot for a corpse. Negative ChanceOrQuestChance rows are quest-only
     * (LootStoreItem::needs_quest) and require {@link #hasQuestForItem}.
     */
    public void fillCorpseLoot(Creature c) {
        fillCorpseLoot(c, null);
    }

    public void fillCorpseLoot(Creature c, Player lootOwner) {
        if (c == null) {
            return;
        }
        c.lootGold = 0;
        c.lootItems.clear();
        CreatureTemplate t = creatures.get(c.entry);
        int lootId = c.entry;
        int minG = 0;
        int maxG = 0;
        if (t != null) {
            if (t.lootId() != 0) {
                lootId = t.lootId();
            }
            minG = t.minLootGold();
            maxG = t.maxLootGold();
        }
        if (maxG < minG) {
            maxG = minG;
        }
        if (maxG > 0) {
            c.lootGold = minG + java.util.concurrent.ThreadLocalRandom.current().nextInt(maxG - minG + 1);
        }
        fillLootSlots(creatureLoot.get(lootId), lootOwner, c.lootItems);
    }

    private void fillLootSlots(List<LootRow> rows, Player lootOwner,
                               List<org.tbc.world.loot.LootSlot> into) {
        if (rows == null) {
            return;
        }
        int slot = 0;
        for (LootRow row : rows) {
            if (row.minCount() < 0) {
                continue;
            }
            if (row.needsQuest()) {
                if (lootOwner == null || !hasQuestForItem(lootOwner, row.item())) {
                    continue;
                }
            }
            if (row.chance() < 100f
                    && java.util.concurrent.ThreadLocalRandom.current().nextFloat() * 100f >= row.chance()) {
                continue;
            }
            int count = row.minCount();
            if (row.maxCount() > row.minCount()) {
                count += java.util.concurrent.ThreadLocalRandom.current().nextInt(row.maxCount() - row.minCount() + 1);
            }
            ItemTemplate it = items.get(row.item());
            int display = it != null ? it.displayId : 0;
            into.add(new org.tbc.world.loot.LootSlot(slot, row.item(), Math.max(1, count), display));
            slot++;
        }
    }

    /**
     * CMaNGOS Player::HasQuestForItem — incomplete quest still needs this ReqItemId.
     */
    public boolean hasQuestForItem(Player p, int itemId) {
        if (p == null || itemId <= 0) {
            return false;
        }
        for (int slot = 0; slot < p.questLogId.length; slot++) {
            int questId = p.questLogId[slot];
            if (questId == 0 || p.questLogState[slot] == Content.QUEST_STATE_COMPLETE) {
                continue;
            }
            QuestTemplate q = quests.get(questId);
            if (q == null) {
                continue;
            }
            for (int i = 0; i < 4; i++) {
                if (q.reqItemId(i) == itemId && p.questLogItemCount[slot][i] < q.reqItemCount(i)) {
                    return true;
                }
            }
        }
        return false;
    }


    private final EquippedItemBonuses equippedBonuses = new EquippedItemBonuses(items);

    /** UNIT_FIELD_MIN/MAXDAMAGE + BASEATTACKTIME from weapons; STAT2 / RESISTANCES from _ApplyItemBonuses. */
    public void applyEquippedMelee(Player p) {
        equippedBonuses.apply(p);
    }

    /** Test / content hook — register flat school bonus for an ON_EQUIP spell. */
    public void registerOnEquipSpellDamageDone(int spellId, int school, int amount) {
        equippedBonuses.registerOnEquipSpellDamageDone(spellId, school, amount);
    }

    /**
     * Heal mainhand Item weapon line from template and push UNIT_FIELD attack speed/damage.
     * Cheap enough to call before seal procs so SoR handedness matches the client buff tooltip.
     */
    public void syncEquippedWeaponAttack(Player p) {
        equippedBonuses.syncWeaponAttack(p);
    }

    /**
     * Copy subclass / inventoryType / delay / dmg from template. Normalizes InventoryType to
     * {@link SpellEngine#INVTYPE_2HWEAPON} when subclass is a 2H weapon (client $HND / SoR).
     */
    public static void applyWeaponProto(Item it, ItemTemplate t) {
        EquippedItemBonuses.applyWeaponProto(it, t);
    }


}
