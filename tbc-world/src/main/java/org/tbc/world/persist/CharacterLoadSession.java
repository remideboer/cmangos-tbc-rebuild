package org.tbc.world.persist;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.content.Content;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.content.ProfessionSpells;
import org.tbc.world.content.SkillRanks;
import org.tbc.world.entity.Player;
import org.tbc.world.training.TrainerLessons;

import java.sql.Connection;
import java.util.List;

/**
 * Builds a character from the database, table by table, when {@link CharacterStore} does not have it in memory any
 * more.
 *
 * <p>Changes when: a character remembers something new that has to come back at login.
 * <p>Works with: {@link CharacterStore} (decides when this is needed), {@link SpellPersist}, {@link InventoryPersist}
 * and {@link ReputationPersist} (each reads its own tables), {@link ObjectMgr} (what every character of this race and
 * class has).
 */
final class CharacterLoadSession {
    private static final Logger log = LoggerFactory.getLogger(CharacterLoadSession.class);

    private CharacterLoadSession() {}

    /** In-memory snapshot load (no SQL): copy, then the same post-load fixes as the SQL path. */
    static Player fromSnapshot(CharacterStore store, Player snap, ObjectMgr mgr) {
        Player copy = PlayerPersist.copy(snap);
        copy.pools.rememberPools();
        // Player::_LoadSkills: MONO -> 1/1, LEVEL max from current level, not the stored max.
        copy.skills.applySkillRangesOnLoad();
        CharacterStore.applyOfflineRest(copy);
        CharacterStore.pauseEnchants(copy);
        if (mgr != null) {
            mgr.grantCreateSecondaries(copy);
            mgr.applyEquippedMelee(copy);
        }
        CharacterStore.relocateIfInvalidPosition(copy);
        store.attachSocial(copy);
        store.attachDeclined(copy);
        return copy;
    }

    static Player fill(CharacterStore store, Connection c, int accountId, int g, ObjectMgr mgr) throws Exception {
        Player p = CharacterLoadPersist.loadRow(c, accountId, g, mgr, true);
        if (p == null) {
            p = CharacterLoadPersist.loadRow(c, accountId, g, mgr, false);
        }
        if (p == null) {
            return null;
        }
        try {
            if (CharacterWritePersist.loadActions(c, p) == 0) {
                CharacterStore.applyCreateActions(p, mgr);
            }
        } catch (Exception e) {
            CharacterStore.applyCreateActions(p, mgr);
            log.warn("load actions {}", e.getMessage());
        }
        try {
            InventoryPersist.load(c, p);
            store.noteItemGuids(p);
        } catch (Exception e) {
            log.warn("load inventory {}", e.getMessage());
        }
        boolean outfitted = store.attachStartItems(p, mgr);
        try {
            store.socialMail().loadSocialSql(c, p);
        } catch (Exception e) {
            log.warn("load social {}", e.getMessage());
        }
        try {
            store.socialMail().loadMailSql(c, p, store::nextItemGuid);
        } catch (Exception e) {
            log.warn("load mail {}", e.getMessage());
        }
        try {
            store.socialMail().loadDeclinedSql(c, p);
        } catch (Exception e) {
            log.warn("load declined {}", e.getMessage());
        }
        try {
            SpellPersist.loadSpellCooldowns(c, p);
        } catch (Exception e) {
            log.warn("load spell cooldowns {}", e.getMessage());
        }
        try {
            AuraPersist.load(c, p);
        } catch (Exception e) {
            log.warn("load auras {}", e.getMessage());
        }
        try {
            if (!SpellPersist.loadSpells(c, p) && mgr != null && p.spells.isEmpty()) {
                List<Integer> sp = mgr.createSpells.get((int) ObjectMgr.key(p.race, p.clazz));
                if (sp != null) {
                    p.spells.addAll(sp);
                }
            }
        } catch (Exception e) {
            log.warn("load spells {}", e.getMessage());
        }
        try {
            if (!SpellPersist.loadSkills(c, p) && mgr != null) {
                mgr.applyCreateSkills(p);
            }
        } catch (Exception e) {
            if (mgr != null) {
                mgr.applyCreateSkills(p);
            }
            log.warn("load skills {}", e.getMessage());
        }
        // Player::_LoadSkills: MONO -> 1/1, LEVEL max = GetSkillMaxForLevel(); stale character_skills.max is ignored.
        p.skills.applySkillRangesOnLoad();
        if (mgr != null) {
            TrainerLessons.catchUp(p, mgr);
            SkillRanks.known(p, mgr.skillLineAbilities);
            ProfessionSpells.grantKnown(p, mgr.skillLineAbilities, null);
        }
        try {
            QuestStatusPersist.load(c, p);
            if (mgr != null) {
                Content.adjustQuestReqItemCounts(p, mgr);
                Content.syncQuestLogFields(p);
            }
        } catch (Exception e) {
            log.warn("load quest status {}", e.getMessage());
        }
        try {
            p.reputationBackfillFromQuests = !ReputationPersist.load(c, p);
        } catch (Exception e) {
            log.warn("load reputation {}", e.getMessage());
        }
        ReputationPersist.begin(p, mgr);
        try {
            HomebindPersist.load(c, p);
        } catch (Exception e) {
            log.warn("load homebind {}", e.getMessage());
        }
        try {
            HeroStatsPersist.load(c, p, mgr);
        } catch (Exception e) {
            log.warn("load hero stats {}", e.getMessage());
        }
        try {
            HeroTrainerTierPersist.load(c, p);
        } catch (Exception e) {
            log.warn("load hero trainer tiers {}", e.getMessage());
        }
        try {
            HonorPersist.load(c, p);
        } catch (Exception e) {
            log.warn("load honor {}", e.getMessage());
        }
        try {
            ExploredPersist.load(c, p);
        } catch (Exception e) {
            log.warn("load explored areas {}", e.getMessage());
        }
        try {
            TaxiPersist.load(c, p);
        } catch (Exception e) {
            log.warn("load flight paths {}", e.getMessage());
        }
        try {
            DailyQuestPersist.load(c, p);
        } catch (Exception e) {
            log.warn("load daily quests {}", e.getMessage());
        }
        try {
            TalentResetPersist.load(c, p);
        } catch (Exception e) {
            log.warn("load talent reset {}", e.getMessage());
        }
        try {
            PetPersist.load(c, p);
        } catch (Exception e) {
            log.warn("load pet {}", e.getMessage());
        }
        if (mgr != null) {
            mgr.grantCreateSecondaries(p);
        }
        CharacterStore.relocateIfInvalidPosition(p);
        store.remember(g, p);
        store.attachSocial(p);
        store.attachDeclined(p);
        if (outfitted) {
            store.save(p);
        }
        return p;
    }
}
