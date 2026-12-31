package org.tbc.world.world;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.Conf;
import org.tbc.common.DbPool;
import org.tbc.world.ai.FactorySelector;
import org.tbc.world.ai.PathFinder;
import org.tbc.world.combat.Factions;
import org.tbc.world.combat.GearWear;
import org.tbc.world.content.Spawn;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.classless.HeroTrainerXp;
import org.tbc.world.entity.Creature;
import org.tbc.world.gamedata.GameData;
import org.tbc.world.gamedata.WorldDbPool;
import org.tbc.world.gm.GmCommands;
import org.tbc.world.map.AreaTable;
import org.tbc.world.map.GraveyardManager;
import org.tbc.world.map.SurfaceQuery;
import org.tbc.world.map.Terrain;
import org.tbc.world.mmap.MMapManager;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellTemplateLoader;
import org.tbc.world.training.FreeEquipment;
import org.tbc.world.training.TravelPony;
import org.tbc.world.vmap.VMapManager;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Fills the world at the start: reads the tables and the client files, and places the first creatures. Keeps that out
 * of {@link World}, which only ties the parts together.
 *
 * <p>Changes when: something else has to be loaded before the first player comes in, or in another order.
 * <p>Works with: {@link World} (its only caller), {@link DbPool} (the tables), {@link Factions}, {@link AreaTable} and
 * {@link GraveyardManager} (read from client files or tables), {@link PathFinder} and {@link SurfaceQuery} (native
 * navigation).
 */
public final class WorldBootstrap {
    private static final Logger log = LoggerFactory.getLogger(WorldBootstrap.class);

    private WorldBootstrap() {}

    /** Immutable boot outputs assigned onto {@link World} finals. */
    public record Assets(
            Terrain terrain,
            SurfaceQuery surfaces,
            PathFinder pathFinder,
            AreaTable areas,
            GraveyardManager graveyards,
            Factions factions,
            GmCommands gm,
            WorldConfig config) {}

    /**
     * Load DataDir terrain/vmaps, ObjectMgr catalogs, spell templates, factions, graveyards, GM overlay config.
     * Ordering matches the former {@link World} constructor body.
     */
    private static GameData gameData(Conf conf, DbPool worldDb) {
        if (conf == null || conf.get(WorldDbPool.CONTENT, "").isBlank()) {
            return GameData.read(worldDb);
        }
        try (WorldDbPool content = new WorldDbPool(conf.db(WorldDbPool.CONTENT), "world-content")) {
            return GameData.read(worldDb, content);
        }
    }

    public static Assets loadCatalogs(Conf conf, DbPool worldDb, ObjectMgr objectMgr, SpellEngine spells) {
        Path dataDir = conf == null ? null : Path.of(conf.get("DataDir", "."));
        Terrain terrain = Terrain.fromDataDir(dataDir);
        VMapManager buildings = VMapManager.fromDataDir(dataDir);
        SurfaceQuery surfaces = SurfaceQuery.combine(terrain.asHeight(), buildings);
        spells.rules.outdoors.places(surfaces.outdoors());
        MMapManager routes = conf == null ? null : routes(conf, dataDir);
        PathFinder pathFinder = routes == null ? PathFinder.straightLine()
                : new PathFinder(routes, routes.enabled() && routes.nativeReady());
        pathFinder = pathFinder.over(surfaces::floorInRange);
        surfaces.readBy((mapId, x, y) -> {
            terrain.read(mapId, x, y);
            buildings.read(mapId, x, y);
            if (routes != null) {
                routes.read(mapId, x, y, surfaces.tiles()::betweenTicks);
            }
        });
        AreaTable areas = AreaTable.seeded();
        areas.loadFromDataDir(dataDir);
        GraveyardManager graveyards = GraveyardManager.seeded();
        if (conf != null) {
            objectMgr.models.armorRate = org.tbc.world.content.CreatureModels.rate(conf.get("Rate.Creature.Armor", "1"));
        }
        if (conf == null) {
            spells.rules.practice.roll(() -> 0.0);
        } else {
            spells.rules.wear.chance(org.tbc.world.content.CreatureModels.rate(
                    conf.get(GearWear.KEY, GearWear.DEFAULT_PERCENT)));
        }
        GameData data = gameData(conf, worldDb);
        org.tbc.world.content.ObjectMgrLoad.load(objectMgr, worldDb, dataDir, data);
        SpellTemplateLoader.load(data, dataDir, spells);
        org.tbc.world.content.FlightPaths.leaveOutSpellFlights(objectMgr, spells.catalog.taxiPaths);
        spells.rules.enchants.load(dataDir);
        spells.rules.gems.load(dataDir);
        spells.rules.locks.load(dataDir);
        spells.rules.forms.load(dataDir, spells.rules.posture);
        spells.rules.summons.load(dataDir);
        spells.rules.pets.load(dataDir);
        spells.rules.petPassives.load(dataDir);
        spells.rules.petCare.load(dataDir);
        spells.rules.sets.load(dataDir);
        Factions factions = Factions.seeded();
        factions.loadFromDataDir(dataDir);
        objectMgr.factions = factions;
        loadReputations(worldDb, factions);
        boolean factionDbc = dataDir != null
                && java.nio.file.Files.isRegularFile(dataDir.resolve("dbc").resolve("FactionTemplate.dbc"));
        org.tbc.world.content.CreatureTemplateCheck.run(objectMgr, factionDbc ? factions : null);
        spells.auras().setFactions(factions);
        spells.auras().displays(entry -> {
            var template = objectMgr.creature(entry);
            return template == null ? 0 : template.display();
        });
        graveyards.load(worldDb);
        GmCommands gm = new GmCommands(conf == null || conf.getBool("GM.LowerSecurity", true));
        WorldConfig config = conf == null ? WorldConfig.inMemory() : WorldConfig.fromConf(conf);
        org.tbc.world.CrossFaction.setEnabled(config.crossFactionNeutral());
        org.tbc.world.HunterBeastControl.setEnabled(config.hunterBeastControlSpells());
        org.tbc.world.session.OutboundPacketTrace.setEnabled(config.outboundOpcodeTrace());
        if (conf != null) {
            TickMetrics.configure(conf.getBool("TickMetrics", false), conf.getInt("TickMetrics.WarnMs", 100),
                    conf.getInt("TickMetrics.ReportSec", 60));
            org.tbc.world.companion.CompanionCalloutConfig.set(
                    org.tbc.world.companion.CompanionCalloutConfig.fromConf(conf));
            HeroTrainerXp.configure(conf);
            log.info("Setting: {} is {}", HeroTrainerXp.ENABLE, conf.getBool(HeroTrainerXp.ENABLE, false) ? "on" : "off");
            org.tbc.world.Deviation.configure(conf);
            CalmPace.configure(conf);
            FreeEquipment.configure(conf);
            // The client tests read this line: their expectation depends on it.
            log.info("Setting: {} is {}", FreeEquipment.ENABLE, conf.getBool(FreeEquipment.ENABLE, false) ? "on" : "off");
            TravelPony.configure(conf);
            log.info("Setting: {} is {}", TravelPony.ENABLE, TravelPony.enabled() ? "on" : "off");
        }
        if (dataDir != null) {
            org.tbc.world.session.CombatPacketAudit.loadSpellDbc(dataDir.resolve("dbc").resolve("Spell.dbc"));
        }
        return new Assets(terrain, surfaces, pathFinder, areas, graveyards, factions, gm, config);
    }

    private static void loadReputations(DbPool worldDb, Factions factions) {
        if (worldDb == null) {
            return;
        }
        try (Connection c = worldDb.get()) {
            org.tbc.world.content.ReputationLoader.load(factions.reputations, c);
        } catch (Exception e) {
            log.warn("reputation load failed: {}", e.getMessage());
        }
    }

    public static void loadCommandOverlay(DbPool worldDb, GmCommands gm) {
        if (worldDb == null) {
            return;
        }
        try (Connection c = worldDb.get()) {
            PreparedStatement ps = c.prepareStatement("SELECT name, security FROM command");
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                gm.overlay(rs.getString(1), rs.getInt(2));
            }
        } catch (Exception ignored) {
        }
    }

    /** Places every loaded creature and gameobject row for this map onto instance 0 (+ Gruul fallback). */
    public static void seedStarterMobs(World world) {
        org.tbc.world.persist.AuctionPersist.restore(world.objectMgr, world.charsDb);
        world.instances.loadEntrances(world.conf == null ? null : Path.of(world.conf.get("DataDir", ".")));
        world.events.configure(world.conf);
        world.events.load(world.worldDb);
        if (world.objectMgr.creatureSpawns().isEmpty()) {
            world.map(0, 0).add(world.objectMgr.spawnCreature(6, 0, -8900f, -120f, 80f, 0f, world.scripts));
        }
        Set<Integer> mapIds = new LinkedHashSet<>();
        for (Spawn s : world.objectMgr.creatureSpawns()) {
            if (World.placesSpawnOnBoot(world.worldDb != null, s.map())) {
                mapIds.add(s.map());
            }
        }
        for (Spawn s : world.objectMgr.gameObjectSpawns()) {
            if (World.placesSpawnOnBoot(world.worldDb != null, s.map())) {
                mapIds.add(s.map());
            }
        }
        for (int mapId : mapIds) {
            world.ensureMapSpawns(mapId, 0);
        }
        world.habitats.start(world);
        world.guardPosts.start(world);
        if (!world.objectMgr.creatureSpawns().isEmpty()) {
            log.info("instantiated {} creature spawns", world.objectMgr.creatureSpawns().size());
        }
        if (!world.objectMgr.gameObjectSpawns().isEmpty()) {
            log.info("instantiated {} gameobject spawns", world.objectMgr.gameObjectSpawns().size());
        }
        boolean haveGruul = false;
        for (Spawn s : world.objectMgr.creatureSpawns()) {
            if (s.entry() == 19044) {
                haveGruul = true;
                break;
            }
        }
        if (!haveGruul) {
            Creature gruul = world.objectMgr.spawnCreature(19044, 565, 0, 0, 0, 0, world.scripts);
            gruul.scriptName = "boss_gruul";
            FactorySelector.selectAI(gruul, world.scripts);
            world.map(565, 0).add(gruul);
        }
        world.scripts.host.start(world, world.conf);
        world.scripts.reportMissing();
    }

    private static MMapManager routes(Conf conf, Path dataDir) {
        boolean mmapsPresent = dataDir != null && Files.isDirectory(dataDir.resolve("mmaps"));
        boolean enabled = conf.getBool("mmap.enabled", mmapsPresent);
        MMapManager mmap = MMapManager.fromDataDir(dataDir, enabled);
        mmap.logState();
        return mmap;
    }
}
