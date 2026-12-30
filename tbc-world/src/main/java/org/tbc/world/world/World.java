package org.tbc.world.world;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.Conf;
import org.tbc.common.DbPool;
import org.tbc.world.ai.EventAi;
import org.tbc.world.combat.Combat;
import org.tbc.world.combat.Factions;
import org.tbc.world.combat.MeleeTable;
import org.tbc.world.content.Content;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Corpse;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.gm.GmCommands;
import org.tbc.world.map.AreaTable;
import org.tbc.world.map.GameMap;
import org.tbc.world.map.GraveyardManager;
import org.tbc.world.map.SurfaceQuery;
import org.tbc.world.map.Terrain;
import org.tbc.world.persist.CharacterStore;
import org.tbc.world.pvp.AbBattlefield;
import org.tbc.world.pvp.AvBattlefield;
import org.tbc.world.pvp.EyBattlefield;
import org.tbc.world.pvp.OutdoorPvp;
import org.tbc.world.script.ScriptRegistry;
import org.tbc.world.session.AuctionHandler;
import org.tbc.world.session.DeathHandler;
import org.tbc.world.session.GroupHandler;
import org.tbc.world.session.WeatherHandler;
import org.tbc.world.session.WorldSession;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellWiring;
import org.tbc.world.events.GameEventMgr;

import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * The running game world: every map, every connected player and every service that the game rules share. One thread
 * runs it and carries out {@link #tick} step by step, in the order of CMaNGOS World::Update. The game state belongs to
 * that thread; the network only puts packets in a queue.
 *
 * <p>Changes when: the world gets a new service or a new step in its tick. A game rule belongs in the service that owns
 * it, not here; the short methods below only lead to that service.
 * <p>Works with: {@link WorldTicker} (the steps and their order), {@link WorldBootstrap} (loads the content at the
 * start), {@link Maps} (who is where), {@link WorldSession} (one per connection), {@link CharacterStore} (saves).
 */
public final class World implements Runnable {
    private static final Logger log = LoggerFactory.getLogger(World.class);
    public static final int TICK_MS = 50;
    public final Conf conf;
    public final DbPool login;
    public final DbPool worldDb;
    public final DbPool charsDb;
    public final CharacterStore characters;
    public final ObjectMgr objectMgr = new ObjectMgr();
    public final Content content = new Content(objectMgr);
    public final org.tbc.world.profession.CoinFromOre coinFromOre = new org.tbc.world.profession.CoinFromOre();
    public final ScriptRegistry scripts = new ScriptRegistry();
    public final SpellEngine spells;
    public final Combat combat;
    public final Factions factions;
    public final GmCommands gm;
    public final org.tbc.world.companion.CompanionService companions =
            new org.tbc.world.companion.CompanionService();
    public final org.tbc.world.tester.TestAccountService testers = new org.tbc.world.tester.TestAccountService();
    public final AbBattlefield ab = new AbBattlefield();
    public final AvBattlefield av = new AvBattlefield();
    public final EyBattlefield ey = new EyBattlefield();
    public final OutdoorPvp outdoorPvp = new OutdoorPvp();
    public final org.tbc.world.instance.Instances instances = new org.tbc.world.instance.Instances(this);
    public final GameEventMgr events = new GameEventMgr();
    public final org.tbc.world.living.SituationBoard living = new org.tbc.world.living.SituationBoard();
    public final org.tbc.world.ecology.HabitatService habitats = new org.tbc.world.ecology.HabitatService();
    public final org.tbc.world.routine.GuardPostService guardPosts = new org.tbc.world.routine.GuardPostService();
    public final WorldTimers timers = new WorldTimers();
    private final WorldTicker ticker;
    public final Map<Long, Corpse> corpses = new ConcurrentHashMap<>();
    public final ChannelRegistry channels = new ChannelRegistry();
    public final Terrain terrain;
    private final SurfaceQuery surfaces;
    public final Arrivals arrivals;
    private org.tbc.world.ai.PathFinder pathFinder;
    public final AreaTable areas;
    public final GraveyardManager graveyards;
    /** mangosd.conf tunables (motd, realm id, logout, ping, chat range, save interval, opcode trace). */
    public final WorldConfig config;
    /** World.cpp MinPetitionSigns default 9. */
    public int minPetitionSigns = 9;
    public final Maps maps = new Maps();
    public final Accounts accounts;

    private final Map<Long, WorldSession> sessions = new ConcurrentHashMap<>();
    private final Queue<WorldSession> addQueue = new ConcurrentLinkedQueue<>();
    public final WorldClock clock = new WorldClock();
    private volatile boolean running = true;

    public World(Conf conf, DbPool login, DbPool worldDb, DbPool charsDb) {
        this.conf = conf;
        // In-memory: always-hit melee + skill chance always succeeds (deterministic skill-ups in tests).
        this.combat = conf == null
                ? new Combat(MeleeTable.alwaysHit(), () -> 0.0)
                : new Combat();
        SpellWiring wiring = SpellWiring.defaults().withVisibilityUpdater(this::updateObjectVisibility)
                .withSkillLineAbilities(objectMgr.skillLineAbilities).withObjectMgr(objectMgr).withNextItemGuid(this::nextItemGuid);
        this.spells = conf == null ? SpellEngine.alwaysHit(wiring) : new SpellEngine(wiring.withRandomAmounts());
        this.login = login;
        this.accounts = new Accounts(login);
        this.worldDb = worldDb;
        this.charsDb = charsDb;
        this.characters = new CharacterStore(charsDb);
        this.characters.clearOnline();
        this.ticker = buildTicker();
        WorldBootstrap.Assets boot = WorldBootstrap.loadCatalogs(conf, worldDb, objectMgr, scripts, spells);
        this.terrain = boot.terrain();
        this.surfaces = boot.surfaces();
        this.arrivals = new Arrivals(surfaces.tiles());
        this.pathFinder = boot.pathFinder();
        this.spells.chargePaths = this::pathFinder;
        this.areas = boot.areas();
        this.graveyards = boot.graveyards();
        this.factions = boot.factions();
        spells.rules.factions = factions.knowing(maps::playerByGuid);
        content.npcs.judgeBy(factions::reaction, spells.rules.forms::talks);
        spells.rules.scripts = new org.tbc.world.dbscript.SpellScripts(this);
        ThreatPullService.wire(this);
        objectMgr.loot.activeEvent = events::isActive;
        this.gm = boot.gm();
        this.config = boot.config();
        WorldBootstrap.loadCommandOverlay(worldDb, gm);
        WorldBootstrap.seedStarterMobs(this);
        RealmStatus.set(login, config.realmId(), false);
    }

    public static World inMemory() {
        return new World(null, null, null, null);
    }

    /** Every loaded map is placed. Grid unload stays later. */
    public static boolean placesSpawnOnBoot(boolean databaseConnected, int mapId) {
        return mapId >= 0 || databaseConnected;
    }

    public long nowMs() {
        return clock.now();
    }

    /** Test / domain clock advance (logout delay, BG capture timers). */
    public void advanceMs(long deltaMs) {
        clock.advance(deltaMs);
        DeathHandler.tickDeathTimers(this);
    }

    /** Copy this map's loaded creature and gameobject rows onto an instance. Once per map. */
    public void ensureMapSpawns(int mapId, int instanceId) {
        GameMap dest = map(mapId, instanceId);
        if (dest.spawnsPlaced) {
            return;
        }
        dest.spawnsPlaced = true;
        MapSpawns.place(this, dest, mapId);
    }

    public GameMap map(int mapId, int instanceId) {
        return maps.map(mapId, instanceId);
    }

    /** The map a unit stands on: a player's own copy, or the one that holds the creature. */
    public GameMap mapOf(Unit u) {
        return maps.mapOf(u);
    }

    public void addSession(WorldSession s) {
        addQueue.add(s);
    }

    public void queuePacket(WorldSession s, int opcode, byte[] payload) {
        s.queue(opcode, payload);
    }

    public long nextItemGuid() {
        return characters.nextItemGuid();
    }

    public void meleeHit(Player p, Creature c) {
        MeleeHitService.applyPlayerVsCreature(this, p, c, false);
    }

    public void meleeHitOffhand(Player p, Creature c) {
        MeleeHitService.applyPlayerVsCreature(this, p, c, true);
    }

    /**
     * Player auto-attack vs a player (duel). Unit::DealDamage clamps to 1 HP and DuelComplete(DUEL_WON).
     */
    public void playerMeleeHit(Player p, Player victim) {
        MeleeHitService.applyPlayerVsPlayer(this, p, victim);
    }

    /** HandleDuelCancelledOpcode after startTime: Beg 7267 then the canceller forfeits. */
    public void forfeitDuel(Player forfeiter) {
        DuelService.forfeit(this, forfeiter);
    }

    /** Unit::Kill (creature victim) after the health hit 0: rewards, corpse loot, creature_death scripts, AV. */
    public void onCreatureKilled(Player p, Creature c) {
        KillRewardService.onCreatureKilled(this, p, c);
    }

    /** A spell (or other non-melee damage) killed the creature: Combat death bookkeeping, then the kill rewards. */
    public void onCreatureKilledBySpell(Player p, Creature c) {
        KillRewardService.onCreatureKilledBySpell(this, p, c);
    }

    /**
     * Companion pet assist swing — gated by range/facing/timer; threat on the companion body
     * (CMaNGOS pet threat), not credited to the owner unless the owner also hit.
     */
    public void companionAssistMelee(Player owner, Creature body, Creature prey) {
        ThreatPullService.companionAssistMelee(this, owner, body, prey);
    }

    /**
     * Hostile damage from a companion body or player: tag loot to the owner, threat to the dealer,
     * and AttackStart the current highest-threat living unit.
     */
    public void pullOrRetarget(Unit attacker, Creature prey, Player tapper) {
        ThreatPullService.pullOrRetarget(this, attacker, prey, tapper);
    }

    /** CMaNGOS AttackStart + SMSG_ATTACKSTART to nearby (combat-log.md). */
    public void engage(Creature c, Player p) {
        EngageService.creatureVsPlayer(this, c, p);
    }

    /** Guard / faction NPC DetectOrAttack a hostile creature (CMaNGOS AttackStart). */
    public void engage(Creature attacker, Creature victim) {
        EngageService.creatureVsCreature(this, attacker, victim);
    }

    /**
     * Unit::AttackedBy + HandleDamageDealt threat after a hostile spell lands.
     * Misses (no HP lost while still alive) do not pull; a killing blow still tags via onCreatureKilledBySpell.
     */
    public void onCreatureAttackedBySpell(Player p, Creature c, int damage, int spellId) {
        ThreatPullService.onCreatureAttackedBySpell(this, p, c, damage, spellId);
    }

    /** CMaNGOS UnitAI::EnterEvadeMode → CombatStop / SendMeleeAttackStop + full health VALUES. */
    public void enterEvadeMode(GameMap m, Creature c, EventAi.SpellCast sink) {
        EvadeService.enterEvadeMode(this, m, c, sink);
    }

    public void creatureMeleeHit(Creature c, Player p) {
        MeleeHitService.applyCreatureVsPlayer(this, c, p);
    }

    /** Guard / faction NPC melee vs another creature. */
    public void creatureMeleeHit(Creature c, Creature foe) {
        MeleeHitService.applyCreatureVsCreature(this, c, foe);
    }

    /** Creature::Kill without a player tapper — StopMoving + corpse VALUES, no XP. */
    void onCreatureKilledByNpc(Creature killer, Creature victim, GameMap m) {
        KillRewardService.onCreatureKilledByNpc(this, killer, victim, m);
    }

    void creatureMeleeIfReady(Creature c, Unit victim, int diff) {
        MeleeHitService.creatureMeleeIfReady(this, c, victim, diff);
    }

    /**
     * Drop a dead player's threat and keep fighting a living companion (or other unit) still on
     * the list. Evade only when nothing living remains to hate.
     */
    void retargetOrEvadeAfterLostUnit(GameMap m, Creature c, Unit lost, EventAi.SpellCast sink) {
        EvadeService.retargetOrEvadeAfterLostUnit(this, m, c, lost, sink);
    }

    /** Companion PetAI movement uses the same mmap/vmap path and surface policy as creature chase. */
    public byte[] advanceCompanionMotion(Player owner, Creature body, int diff) {
        if (owner == null || body == null) {
            return null;
        }
        float oldX = body.x;
        float oldY = body.y;
        body.motion.bindNavigation(pathFinder, surfaces.lineOfSight());
        byte[] spline = body.motion.update(body, diff, surfaces);
        map(owner.mapId, owner.instanceId).reindex(body, oldX, oldY);
        return spline;
    }

    /** CMaNGOS World::Update order. Spell updates finish cast bars in this step. */
    private WorldTicker buildTicker() {
        return new WorldTicker()
                .every(timers, WorldTimers.AUCTIONS, "auctions", () -> AuctionHandler.expire(this))
                .step("sessions", this::tickSessions)
                .step("interrupts", d -> CastInterrupts.tick(this))
                .step("spells", d -> spells.update(d, nowMs()))
                .step("periodicAuras", this::tickPeriodicAuras)
                .step("expireAuras", this::expirePlayerAuras)
                .step("channels", d -> spells.rules.update(spells, nowMs()))
                .step("partyAreaAuras", this::updatePartyAreaAuras)
                .every(timers::weatherPassed, timers::resetWeather, "weather", () -> WeatherHandler.onTimer(this))
                .step("taxi", d -> maps.all().forEach(m -> { TaxiFlight.tick(this, m, d); Fright.tick(this, m, d); }))
                .step("creatures", this::tickCreatures)
                .step("habitats", d -> habitats.tick(this, d))
                .step("guardPosts", d -> guardPosts.tick(this, d))
                .step("instances", d -> instances.tick())
                .step("dropCombat", this::dropPlayerCombatWithoutHostiles)
                .every(timers, WorldTimers.GROUPS, "groups", () -> GroupHandler.updateOfflineLeaders(this))
                .every(timers, WorldTimers.DELETECHARS, "deleteChars", () -> characters.deleteOldCharacters(nowMs()))
                .every(timers, WorldTimers.CORPSES, "corpses", () -> DeathHandler.removeOldCorpses(this))
                .everyWithNextInterval(timers, WorldTimers.EVENTS, "events", () -> events.update(this, nowMs()))
                .step("quests", this::tickQuests);
    }

    public void tick(int diff) {
        clock.tick();
        maps.all().forEach(GameMap::invalidateCreaturesNearPlayers);
        timers.advance(diff);
        surfaces.tiles().duringTick(() -> ticker.tick(diff));
        org.tbc.world.HunterBeastControl.tickLive(this);
    }

    private void tickSessions(int diff) {
        WorldSession add;
        while ((add = addQueue.poll()) != null) {
            sessions.put(add.id(), add);
        }
        SessionTicks.run(this, sessions.values(), diff);
    }

    private void tickCreatures(int diff) {
        for (GameMap m : maps.all()) {
            // CMaNGOS Map::Update → VisitNearbyCellsOf(player), not every continent spawn.
            for (Creature c : m.creaturesNearPlayers(GameMap.VISIBILITY, nowMs())) {
                DeathAuras.tick(this, m, c);
                if (CreatureLifecycle.tickDead(m, c, nowMs(), combat, objectMgr, scripts,
                        (map, gone) -> CreatureSight.gone(this, map, gone), (map, back) -> CreatureSight.back(this, map, back),
                        CreatureSight::health)) {
                    continue;
                }
                CreatureTickService.tickAlive(this, m, c, diff);
            }
            CreatureTickService.processMapScripts(this, m, diff);
        }
    }

    public org.tbc.world.ai.PathFinder pathFinder() {
        return pathFinder;
    }

    public void pathFinder(org.tbc.world.ai.PathFinder next) { if (next != null) pathFinder = next; }

    public org.tbc.world.map.SurfaceQuery surfaces() {
        return surfaces;
    }

    private final QuestTickService questTicks = new QuestTickService();

    private void tickQuests() {
        questTicks.tick(nowMs(), maps.all(), content);
    }

    /**
     * CMaNGOS CombatManager: player IN_COMBAT with empty HostileRefManager → HandleExitCombat → CombatStop.
     * Walks map players (not World.sessions) so in-process doubles without AUTH_SESSION still drop.
     */
    private void dropPlayerCombatWithoutHostiles() {
        CombatLeaveService.dropWithoutHostiles(this, maps.all(), combat);
    }

    /** Unit::_UpdateSpells — periodic ticks before expiry so the last Amplitude is not lost. */
    private void tickPeriodicAuras() {
        AuraPulseService.tickMaps(maps.all(), spells, this::nowMs, this::map, this);
    }

    /** Pulse auras on companion bodies and their victims so far-owner combat still ticks DoTs. */
    public void pulseCompanionCombatAuras(Player owner) {
        AuraPulseService.pulseCompanions(owner, nowMs(), spells, this::map, this);
    }

    /** Unit::_UpdateSpells — expire timed holders on in-map units (AURA_REMOVE_BY_EXPIRE). */
    private void expirePlayerAuras() {
        AuraExpireService.expireMaps(maps.all(), spells, this::nowMs);
    }

    /** AreaAura::Update — party copies of Devotion Aura 465 (CMaNGOS AREA_AURA_PARTY). */
    private void updatePartyAreaAuras() {
        PartyAreaAuraService.update(maps.all(), spells);
    }

    /**
     * CMaNGOS WorldObject::UpdateVisibilityAndView — hide/show {@code u} for nearby players
     * after stealth/invis visibility group changes.
     */
    public void updateObjectVisibility(Unit u) {
        if (u == null) {
            return;
        }
        GameMap m = mapOf(u);
        VisibilityService.updateObject(u, m, (int) nowMs(), objectMgr);
    }

    @Override
    public void run() {
        long last = System.currentTimeMillis();
        while (running) {
            long start = System.currentTimeMillis();
            int diff = (int) Math.max(1, start - last);
            last = start;
            try {
                tick(diff);
            } catch (Exception e) {
                log.error("tick", e);
            }
            long spent = System.currentTimeMillis() - start;
            if (spent < TICK_MS) {
                try {
                    Thread.sleep(TICK_MS - spent);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
    }

    /** NPC casts on a unit (trainer Rally shout, EventAI). */
    public void creatureCast(Creature caster, Unit target, int spellId) {
        if (caster == null || spellId == 0) {
            return;
        }
        sendEventAiCast(mapOf(caster), caster, target, spellId);
    }

    /** A unit casts without cost, range or cast time: EventAI and database scripts. */
    public void sendEventAiCast(GameMap m, Unit cr, Unit t, int spell) {
        CreatureCasts.send(this, m, cr, t, spell);
    }

    /** A flight ends at its destination, companions go home (saving their snapshots), and the character is saved. */
    public void saveForExit(Player p) {
        TaxiFlight.leaveWorld(this, p);
        companions.desummonQuiet(this, p);
        CombatLeaveService.leaveWorld(this, p);
        characters.save(p);
    }

    public void stop() {
        running = false;
        for (WorldSession s : sessions.values()) {
            if (s.player() != null) {
                saveForExit(s.player());
                characters.setOnline(s.player(), false);
            }
        }
        characters.flushSaves();
        habitats.stop(this);
        RealmStatus.set(login, config.realmId(), true);
    }
}
