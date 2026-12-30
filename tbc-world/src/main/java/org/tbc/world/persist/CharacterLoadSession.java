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
import java.sql.SQLException;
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

    private interface Read {
        void run() throws Exception;
    }

    /**
     * A part that the next save writes anew. If it cannot be read the character must not enter the world: that save
     * would replace the rows by nothing. False when the database does not have the table, so nothing can be lost.
     */
    private static boolean part(Player p, String name, Read read) throws SQLException {
        try {
            read.run();
            return true;
        } catch (Exception e) {
            if (!MissingTable.is(e)) {
                throw new SQLException("the " + name + " of " + p.name + " cannot be read: " + e.getMessage(), e);
            }
            log.warn("load {} {}", name, e.getMessage());
            return false;
        }
    }

    /** A part that a save leaves alone. */
    private static void optional(String name, Read read) {
        try {
            read.run();
        } catch (Exception e) {
            log.warn("load {} {}", name, e.getMessage());
        }
    }

    static Player fill(CharacterStore store, Connection c, int accountId, int g, ObjectMgr mgr) throws Exception {
        Player row = CharacterLoadPersist.loadRow(c, accountId, g, mgr, true);
        Player p = row != null ? row : CharacterLoadPersist.loadRow(c, accountId, g, mgr, false);
        if (p == null) {
            return null;
        }
        boolean actions = part(p, "action bars", () -> {
            if (CharacterWritePersist.loadActions(c, p) == 0) {
                CharacterStore.applyCreateActions(p, mgr);
            }
        });
        if (!actions) {
            CharacterStore.applyCreateActions(p, mgr);
        }
        part(p, "inventory", () -> {
            InventoryPersist.load(c, p);
            store.noteItemGuids(p);
        });
        boolean outfitted = store.attachStartItems(p, mgr);
        optional("social", () -> store.socialMail().loadSocialSql(c, p));
        optional("mail", () -> store.socialMail().loadMailSql(c, p, store::nextItemGuid));
        optional("declined", () -> store.socialMail().loadDeclinedSql(c, p));
        part(p, "spell cooldowns", () -> SpellPersist.loadSpellCooldowns(c, p));
        part(p, "auras", () -> AuraPersist.load(c, p));
        part(p, "spells", () -> {
            if (!SpellPersist.loadSpells(c, p) && mgr != null && p.spells.isEmpty()) {
                List<Integer> sp = mgr.createSpells.get((int) ObjectMgr.key(p.race, p.clazz));
                if (sp != null) {
                    p.spells.addAll(sp);
                }
            }
        });
        boolean skills = part(p, "skills", () -> {
            if (!SpellPersist.loadSkills(c, p) && mgr != null) {
                mgr.applyCreateSkills(p);
            }
        });
        if (!skills && mgr != null) {
            mgr.applyCreateSkills(p);
        }
        // Player::_LoadSkills: MONO -> 1/1, LEVEL max = GetSkillMaxForLevel(); stale character_skills.max is ignored.
        p.skills.applySkillRangesOnLoad();
        if (mgr != null) {
            TrainerLessons.catchUp(p, mgr);
            SkillRanks.known(p, mgr.skillLineAbilities);
            ProfessionSpells.grantKnown(p, mgr.skillLineAbilities, null);
        }
        part(p, "quest status", () -> {
            QuestStatusPersist.load(c, p);
            if (mgr != null) {
                Content.adjustQuestReqItemCounts(p, mgr);
                Content.syncQuestLogFields(p);
            }
        });
        part(p, "reputation", () -> p.reputationBackfillFromQuests = !ReputationPersist.load(c, p));
        ReputationPersist.begin(p, mgr);
        part(p, "homebind", () -> HomebindPersist.load(c, p));
        part(p, "hero stats", () -> HeroStatsPersist.load(c, p, mgr));
        part(p, "hero trainer tiers", () -> HeroTrainerTierPersist.load(c, p));
        part(p, "honor", () -> HonorPersist.load(c, p));
        part(p, "explored areas", () -> ExploredPersist.load(c, p));
        part(p, "flight paths", () -> TaxiPersist.load(c, p));
        part(p, "daily quests", () -> DailyQuestPersist.load(c, p));
        part(p, "talent reset", () -> TalentResetPersist.load(c, p));
        part(p, "pet", () -> PetPersist.load(c, p));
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
