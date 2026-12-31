package org.tbc.world.content;

import java.nio.file.Path;
import java.sql.Connection;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.DbPool;
import org.tbc.world.gamedata.GameData;

/**
 * The order in which {@link ObjectMgr} is filled from the database, and the switch to the built-in rows where a table
 * is missing. Its log lines carry the name {@code ObjectMgr}.
 */
public final class ObjectMgrLoad {
    private static final Logger log = LoggerFactory.getLogger(ObjectMgr.class);

    private ObjectMgrLoad() {
    }

    public static void load(ObjectMgr mgr, DbPool world, Path dataDir, GameData data) {
        if (world == null) {
            WorldDefaultsSeed.defaults(mgr);
            WorldDefaultsSeed.queryDefaults(mgr);
            mgr.loadStartOutfit(dataDir);
            mgr.loadTalents(dataDir);
            mgr.levelStats.loadGt(dataDir);
            DurabilityCosts.load(dataDir);
            mgr.taxiRoutes.load(dataDir, mgr.taxiNodes);
            mgr.skillLineAbilities.loadFromDataDir(dataDir);
            mgr.loadPublishedQuestOverlays();
            return;
        }
        try (Connection c = world.get()) {
            try {
                PlayerCreateLoader.load(mgr, c);
            } catch (Exception e) {
                log.warn("playercreateinfo load failed: {}", e.getMessage());
            }
            mgr.levelStats.load(c);
            CreatureLoader.load(mgr, c);
            LootLoader.load(mgr, c, data.loot());
            mgr.eventAiStore.load(c);
            mgr.dbScriptStore.load(c);
            mgr.dbScriptData.load(c, dataDir);
            mgr.waypoints.load(c);
            SpawnLoader.load(mgr, c);
            QuestLoader.load(mgr, c);
            WorldTableLoader.areaTriggers(mgr, c);
            ItemLoader.load(mgr, c);
            RandomProperties.load(c, dataDir, mgr.items.values());
            VendorLoader.load(mgr, c);
            try {
                GossipLoader.load(mgr, c);
            } catch (Exception e) {
                log.debug("gossip load skipped: {}", e.getMessage());
            }
            GameObjectLoader.load(mgr, c);
            SpawnLoader.resolveGameObjectEntries(mgr, c);
            WorldTableLoader.weatherAndBattlemasters(mgr, c);
            TrainerLoader.load(mgr, c, data);
            CreatureDisplayCheck.run(mgr, dataDir);
        } catch (Exception e) {
            log.warn("ObjectMgr SQL load failed, using defaults: {}", e.getMessage());
            WorldDefaultsSeed.defaults(mgr);
        }
        if (mgr.createInfo.isEmpty()) {
            WorldDefaultsSeed.defaults(mgr);
        }
        if (mgr.createActions.isEmpty()) {
            CreateActionSeed.seed(mgr);
        }
        // SQL item rows may lack spell columns until loadItemSpells; always force usable seeds.
        mgr.mergeUsableItemSpells(ItemSeed.hearthstone());
        mgr.mergeUsableItemSpells(ItemSeed.toughJerky());
        mgr.mergeUsableItemSpells(ItemSeed.refreshingSpringWater());
        WorldDefaultsSeed.queryDefaults(mgr);
        mgr.loadStartOutfit(dataDir);
        mgr.loadTalents(dataDir);
        mgr.levelStats.loadGt(dataDir);
        DurabilityCosts.load(dataDir);
        mgr.taxiRoutes.load(dataDir, mgr.taxiNodes);
        mgr.skillLineAbilities.loadFromDataDir(dataDir);
        mgr.loadPublishedQuestOverlays();
    }
}
