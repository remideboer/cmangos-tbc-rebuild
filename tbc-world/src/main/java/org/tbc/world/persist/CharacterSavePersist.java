package org.tbc.world.persist;

import org.tbc.world.entity.Player;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.Savepoint;

/** SQL writes for {@link CharacterStore#save}, within the transaction of {@link CharacterSaveWriter}. */
final class CharacterSavePersist {
    private static final Logger log = LoggerFactory.getLogger(CharacterSavePersist.class);

    private CharacterSavePersist() {}

    static void writeAll(Connection c, Player p) throws Exception {
        long metric = org.tbc.world.world.TickMetrics.begin();
        try {
            writeAllNow(c, p);
        } finally {
            org.tbc.world.world.TickMetrics.end(p.session == null ? "save.db.offline" : "save.db.online", metric);
        }
    }

    private static void writeAllNow(Connection c, Player p) throws Exception {
        CharacterWritePersist.writeCharactersRow(c, p);
        try {
            CharacterWritePersist.writeActions(c, p);
        } catch (Exception e) {
            log.warn("save actions {}", e.getMessage());
        }
        try {
            SpellPersist.writeSpellCooldowns(c, p);
        } catch (Exception e) {
            log.warn("save spell cooldowns {}", e.getMessage());
        }
        Savepoint auras = c.setSavepoint();
        try {
            AuraPersist.write(c, p);
        } catch (Exception e) {
            c.rollback(auras);
            log.warn("save auras {}", e.getMessage());
        }
        try {
            SpellPersist.writeSpells(c, p);
        } catch (Exception e) {
            log.warn("save spells {}", e.getMessage());
        }
        try {
            SpellPersist.writeSkills(c, p);
        } catch (Exception e) {
            log.warn("save skills {}", e.getMessage());
        }
        Savepoint inv = c.setSavepoint();
        try {
            InventoryPersist.write(c, p);
        } catch (Exception e) {
            c.rollback(inv);
            log.warn("save inventory {}", e.getMessage());
        }
        Savepoint quests = c.setSavepoint();
        try {
            QuestStatusPersist.write(c, p);
        } catch (Exception e) {
            c.rollback(quests);
            log.warn("save quest status {}", e.getMessage());
        }
        try {
            ReputationPersist.write(c, p);
        } catch (Exception e) {
            log.warn("save reputation {}", e.getMessage());
        }
        try {
            HomebindPersist.write(c, p);
        } catch (Exception e) {
            log.warn("save homebind {}", e.getMessage());
        }
        try {
            HeroStatsPersist.write(c, p);
        } catch (Exception e) {
            log.warn("save hero stats {}", e.getMessage());
        }
        try {
            HeroTrainerTierPersist.write(c, p);
        } catch (Exception e) {
            log.warn("save hero trainer tiers {}", e.getMessage());
        }
        try {
            DailyQuestPersist.write(c, p);
        } catch (Exception e) {
            log.warn("save daily quests {}", e.getMessage());
        }
        try {
            PetPersist.write(c, p);
        } catch (Exception e) {
            log.warn("save pet {}", e.getMessage());
        }
    }
}
