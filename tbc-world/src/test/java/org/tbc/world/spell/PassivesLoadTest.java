package org.tbc.world.spell;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** TP-SL34-216: which passive spells the database has, and what they ask for. */
class PassivesLoadTest {
    private static final int SWORD_SPECIALIZATION = 20597;
    private static final int MIND_MASTERY = 31584;
    private static final int SWORDS = 1 << 7;
    private static final int INTELLECT = 3;

    private final SpellEngine engine = new SpellEngine();
    private final Player player = new Player();
    private Connection db;

    @BeforeEach
    void tables() throws SQLException {
        db = DriverManager.getConnection("jdbc:h2:mem:passives;DATABASE_TO_UPPER=FALSE;CASE_INSENSITIVE_IDENTIFIERS=TRUE");
        run("CREATE TABLE spell_template (Id INT, SpellName VARCHAR(64), Rank1 VARCHAR(16), SpellFamilyName INT DEFAULT 0, "
                + "Attributes INT DEFAULT 64, Stances BIGINT DEFAULT 0, EquippedItemClass INT DEFAULT -1, "
                + "EquippedItemSubClassMask INT DEFAULT 0, EffectApplyAuraName1 INT, EffectApplyAuraName2 INT DEFAULT 0, "
                + "EffectApplyAuraName3 INT DEFAULT 0, EffectMiscValueB1 INT DEFAULT 0, EffectMiscValueB2 INT DEFAULT 0, "
                + "EffectMiscValueB3 INT DEFAULT 0, SpellLevel INT DEFAULT 0, MaxLevel INT DEFAULT 0, "
                + "EffectRealPointsPerLevel1 FLOAT DEFAULT 0, EffectRealPointsPerLevel2 FLOAT DEFAULT 0, "
                + "EffectRealPointsPerLevel3 FLOAT DEFAULT 0)");
        player.setHealth(100);
    }

    @AfterEach
    void close() throws SQLException {
        db.close();
    }

    @Test
    void expertiseOfAHumanNeedsASword() throws SQLException {
        spell(SWORD_SPECIALIZATION, AuraEngine.SPELL_AURA_MOD_EXPERTISE, 5, 0, 2);
        run("INSERT INTO spell_template (Id, SpellName, Rank1, EquippedItemClass, EquippedItemSubClassMask, "
                + "EffectApplyAuraName1) VALUES (20597, 'Sword Specialization', 'Racial Passive', 2, " + SWORDS + ", 240)");
        engine.rules.passives.load(db);
        player.spells.add(SWORD_SPECIALIZATION);
        engine.rules.passives.refresh(engine, player);
        assertEquals(0, player.getInt(UpdateFields.PLAYER_EXPERTISE));
        Item sword = new Item(1, 25);
        sword.slot = Player.EQUIPMENT_SLOT_MAINHAND;
        sword.itemClass = Player.ITEM_CLASS_WEAPON;
        sword.subClass = 7;
        player.items.put(1, sword);
        engine.rules.passives.refresh(engine, player);
        assertEquals(5, player.getInt(UpdateFields.PLAYER_EXPERTISE));
        assertEquals(0, player.getInt(UpdateFields.PLAYER_OFFHAND_EXPERTISE));
    }

    @Test
    void mindMasteryCountsIntellectAndAnOrdinaryBuffIsNotPassive() throws SQLException {
        spell(MIND_MASTERY, AuraEngine.SPELL_AURA_MOD_SPELL_DAMAGE_OF_STAT_PERCENT, 50, 126, 0);
        spell(500, AuraEngine.SPELL_AURA_MOD_DODGE_PERCENT, 50, 0, 0);
        run("INSERT INTO spell_template (Id, SpellName, Rank1, EffectApplyAuraName1, EffectMiscValueB1) "
                + "VALUES (31584, 'Mind Mastery', 'Rank 1', 174, 3)");
        run("INSERT INTO spell_template (Id, SpellName, Rank1, Attributes, EffectApplyAuraName1) "
                + "VALUES (500, 'Evasion', '', 0, 49)");
        engine.rules.passives.load(db);
        player.setInt(UpdateFields.UNIT_FIELD_STAT0 + INTELLECT, 80);
        player.spells.add(MIND_MASTERY);
        player.spells.add(500);
        engine.rules.passives.refresh(engine, player);
        assertEquals(40, player.spellBaseDamageBonusDone(4));
        assertEquals(Set.of(MIND_MASTERY), player.passives.keySet());
    }

    private void spell(int id, int aura, int amount, int misc, int itemClass) {
        engine.catalog.putTemplate(new SpellTemplateRow(id, SpellEngine.EFFECT_APPLY_AURA, aura, 1, 0, amount, amount, 0f,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, misc, 0, 0, 0, 0, 0, -1,
                0f, 0f, 0f, 0f, 0f, 0f, 0, 0, itemClass));
    }

    private void run(String sql) throws SQLException {
        try (Statement st = db.createStatement()) {
            st.execute(sql);
        }
    }
}
