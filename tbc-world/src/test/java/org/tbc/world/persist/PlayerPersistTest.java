package org.tbc.world.persist;

import org.tbc.world.entity.Item;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.ReputationMgr;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerPersistTest {
    @Test
    void copyEmptyItemsAndBuybackExcluded() {
        Player src = new Player();
        src.guid = 7;
        src.accountId = 1;
        src.name = "Copy";
        src.money = 9;
        src.rest.resting = true;
        src.rest.restBonus = 12.5f;
        src.deleteDateMs = 99;
        src.actionButtons[3] = 78;
        Item back = new Item(99, 25);
        src.buyback.put(99, back);
        Player d = PlayerPersist.copy(src);
        assertNotSame(src, d);
        assertEquals(9, d.money);
        assertEquals(12.5f, d.rest.restBonus);
        assertTrue(d.rest.resting);
        assertEquals(99, d.deleteDateMs);
        assertEquals(78, d.actionButtons[3]);
        assertTrue(d.items.isEmpty());
        assertTrue(d.buyback.isEmpty());
        src.money = 1;
        assertEquals(9, d.money);
    }

    @Test
    void copyClonesItems() {
        Player src = new Player();
        src.guid = 8;
        Item it = new Item(5, 25);
        it.count = 3;
        it.bag = 0;
        it.slot = 23;
        it.durability = 5;
        it.maxDurability = 20;
        src.items.put(5, it);
        Player d = PlayerPersist.copy(src);
        assertEquals(1, d.items.size());
        Item c = d.items.get(5);
        assertNotSame(it, c);
        assertEquals(25, c.entry);
        assertEquals(3, c.count);
        assertEquals(23, c.slot);
        assertEquals(5, c.durability);
        assertEquals(20, c.maxDurability);
        it.count = 9;
        assertEquals(3, c.count);
    }

    @Test
    void copyWhenSpellCooldownSetShouldCloneExpireTime() {
        Player src = new Player();
        src.guid = 9;
        src.cooldowns.addSpell(122, 25_000, 1_000);
        Player d = PlayerPersist.copy(src);
        assertFalse(d.cooldowns.isSpellReady(122, 25_999));
        assertTrue(d.cooldowns.isSpellReady(122, 26_000));
        src.cooldowns.addSpell(122, 1, 1_000);
        assertFalse(d.cooldowns.isSpellReady(122, 25_999), "clone is independent");
    }

    @Test
    void copyWhenFactionInactiveShouldKeepFlags() {
        Player src = new Player();
        src.guid = 10;
        src.reputations.seedCreateDefaults(ReputationMgr.TEAM_ALLIANCE);
        src.reputations.setInactive(ReputationMgr.LIST_STORMWIND, true);
        Player d = PlayerPersist.copy(src);
        assertEquals(ReputationMgr.FLAG_INACTIVE,
                d.reputations.flags(ReputationMgr.LIST_STORMWIND) & ReputationMgr.FLAG_INACTIVE);
        src.reputations.setInactive(ReputationMgr.LIST_STORMWIND, false);
        assertEquals(ReputationMgr.FLAG_INACTIVE,
                d.reputations.flags(ReputationMgr.LIST_STORMWIND) & ReputationMgr.FLAG_INACTIVE);
    }

    @Test
    void copyWhenGhostShouldKeepGhostFlagAndHealth() {
        Player src = new Player();
        src.guid = 11;
        src.setInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_MAXHEALTH, 60);
        src.setHealth(1);
        src.setGhost(true);
        Player d = PlayerPersist.copy(src);
        assertTrue(d.ghost);
        assertEquals(Player.PLAYER_FLAGS_GHOST, d.getInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_FLAGS)
                & Player.PLAYER_FLAGS_GHOST);
        assertEquals(1, d.health());
    }

    @Test
    void copyWhenCorpseHealthZeroShouldKeepZero() {
        Player src = new Player();
        src.guid = 12;
        src.setInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_MAXHEALTH, 60);
        src.setHealth(0);
        Player d = PlayerPersist.copy(src);
        assertFalse(d.ghost);
        assertEquals(0, d.health());
    }

    @Test
    void copyWhenAliveShouldKeepPositiveHealth() {
        Player src = new Player();
        src.guid = 13;
        src.setInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_MAXHEALTH, 60);
        src.setHealth(40);
        Player d = PlayerPersist.copy(src);
        assertFalse(d.ghost);
        assertEquals(40, d.health());
    }

    @Test
    void copyWhenQuestLogFilledShouldMirrorUpdateFields() {
        Player src = new Player();
        src.guid = 14;
        src.questLogId[0] = 783;
        src.questLogState[0] = 1;
        src.questLogCounts[0][0] = 2;
        Player d = PlayerPersist.copy(src);
        assertEquals(783, d.getInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_QUEST_LOG_1_1));
        assertEquals(1, d.getInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_QUEST_LOG_1_1 + 1));
        assertEquals(2, d.getInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_QUEST_LOG_1_1 + 2) & 0xFF);
    }

    @Test
    void copyWhenSkillLearnedShouldMirrorSkillInfo() {
        Player src = new Player();
        src.guid = 15;
        src.skills.learnSkill(164, 1, 75, 1);
        Player d = PlayerPersist.copy(src);
        assertTrue(d.skills.hasSkill(164));
        assertEquals(1, d.skills.skillValue(164));
        assertEquals(75, d.skills.skillMax(164));
        assertEquals(1, d.skills.skillStep(164));
        src.skills.learnSkill(164, 50, 75, 1);
        assertEquals(1, d.skills.skillValue(164), "clone is independent");
    }

    @Test
    void copyWhenAmmoEquippedShouldKeepPlayerAmmoId() {
        Player src = new Player();
        src.guid = 20;
        src.setInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_AMMO_ID, 2512);
        Player d = PlayerPersist.copy(src);
        assertEquals(2512, d.getInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_AMMO_ID));
        src.setInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_AMMO_ID, 0);
        assertEquals(2512, d.getInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_AMMO_ID), "clone is independent");
    }

    @Test
    void copyWhenActionBarTogglesSetShouldKeepByte() {
        Player src = new Player();
        src.guid = 16;
        int shift = Player.PLAYER_FIELD_BYTES_OFFSET_ACTION_BAR_TOGGLES * 8;
        src.setInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_FIELD_BYTES, 0x07 << shift);
        Player d = PlayerPersist.copy(src);
        assertEquals(0x07, (d.getInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_FIELD_BYTES) >>> 16) & 0xFF);
    }

    @Test
    void copyWhenExploredZonesSetShouldKeepFogBits() {
        Player src = new Player();
        src.guid = 17;
        src.applyCreateFields();
        int field = src.exploreAreaFlag(44);
        assertTrue(field >= 0);
        Player d = PlayerPersist.copy(src);
        assertEquals(src.getInt(field), d.getInt(field));
    }

    @Test
    void copyWhenAuraActiveShouldCloneHolderAndExpire() {
        Player src = new Player();
        src.guid = 18;
        src.auras.add(new org.tbc.world.entity.Unit.Aura(168, 1_800_000, 1, 0, 50_000L, 0, 0, src.guid));
        Player d = PlayerPersist.copy(src);
        assertEquals(1, d.auras.size());
        assertEquals(168, d.auras.get(0).spellId());
        assertEquals(50_000L, d.auras.get(0).expireAtMs());
        assertEquals(src.guid, d.auras.get(0).casterGuid());
        src.auras.clear();
        assertEquals(1, d.auras.size(), "clone is independent");
    }

    @Test
    void copyWhenHeroStatsSpentShouldCloneWallet() {
        Player src = new Player();
        src.guid = 19;
        src.clazz = org.tbc.world.classless.ClasslessConfig.CLASS_CLASSLESS;
        src.hero.heroStats.awardGain(org.tbc.world.content.LevelStats.defaults(), 1, 1, 2);
        assertTrue(src.hero.heroStats.spend(0, 1));
        Player d = PlayerPersist.copy(src);
        assertEquals(src.hero.heroStats.unspent(), d.hero.heroStats.unspent());
        assertEquals(1, d.hero.heroStats.spent(0));
        assertEquals(src.hero.heroStats.resetCount(), d.hero.heroStats.resetCount());
        src.hero.heroStats.spend(0, 1);
        assertEquals(1, d.hero.heroStats.spent(0), "clone is independent");
    }

    @Test
    void copyWhenNoPetShouldLeavePetNull() {
        Player src = new Player();
        src.guid = 20;
        Player d = PlayerPersist.copy(src);
        assertNull(d.pet);
    }

    @Test
    void copyWhenHunterPetSavedShouldClonePetWithoutLiveBody() {
        Player src = new Player();
        src.guid = 21;
        src.pet = new Pet();
        src.pet.guid = 99;
        src.pet.entry = 90001;
        src.pet.name = "Wolf";
        src.pet.level = 4;
        src.pet.petType = Pet.HUNTER_PET;
        src.pet.summoned = false;
        src.pet.canRename = true;
        Player d = PlayerPersist.copy(src);
        assertNotSame(src.pet, d.pet);
        assertEquals(99, d.pet.guid);
        assertEquals(90001, d.pet.entry);
        assertEquals("Wolf", d.pet.name);
        assertEquals(4, d.pet.level);
        assertEquals(Pet.HUNTER_PET, d.pet.petType);
        assertFalse(d.pet.summoned);
        assertTrue(d.pet.canRename);
        src.pet.entry = 1;
        assertEquals(90001, d.pet.entry, "clone is independent");
    }
}
