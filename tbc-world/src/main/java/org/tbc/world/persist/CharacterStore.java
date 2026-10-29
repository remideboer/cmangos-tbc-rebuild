package org.tbc.world.persist;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.DbPool;
import org.tbc.world.content.ChrStatic;
import org.tbc.world.content.LevelStats;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Mail;
import org.tbc.world.entity.Player;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Savepoint;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

public final class CharacterStore {
    private static final Logger log = LoggerFactory.getLogger(CharacterStore.class);
    private final DbPool chars;
    private final AtomicInteger nextGuid = new AtomicInteger(1);
    private final AtomicLong nextItem = new AtomicLong(1);
    private final Map<Integer, Player> memory = new ConcurrentHashMap<>();
    private final Map<Integer, List<Player>> byAccount = new ConcurrentHashMap<>();
    private final Map<Integer, Player> inWorld = new ConcurrentHashMap<>();
    private final AccountDataPersist accountData = new AccountDataPersist();
    private final TutorialPersist tutorials = new TutorialPersist();
    private final CharacterSocialMail socialMail;

    public CharacterStore(DbPool chars) {
        this.chars = chars;
        this.socialMail = new CharacterSocialMail(chars);
        if (chars != null) {
            try (Connection c = chars.get(); Statement s = c.createStatement()) {
                ResultSet rs = s.executeQuery("SELECT IFNULL(MAX(guid),0)+1 FROM characters");
                if (rs.next()) {
                    nextGuid.set(rs.getInt(1));
                }
            } catch (Exception e) {
                log.warn("guid max: {}", e.getMessage());
            }
            try (Connection c = chars.get(); Statement s = c.createStatement()) {
                ResultSet rs = s.executeQuery("SELECT IFNULL(MAX(guid),0)+1 FROM item_instance");
                if (rs.next()) {
                    nextItem.set(Math.max(1L, rs.getLong(1)));
                    deleteDanglingItemRefs(nextItem.get());
                }
            } catch (Exception e) {
                log.warn("item guid max: {}", e.getMessage());
            }
            tutorials.ensureSchema(chars);
        }
    }

    /** ObjectMgr::SetHighestGuids — drop refs at or above the next item guid. */
    private void deleteDanglingItemRefs(long next) {
        deleteDangling("DELETE FROM character_inventory WHERE item >= ?", next);
        deleteDangling("DELETE FROM mail_items WHERE item_guid >= ?", next);
        deleteDangling("DELETE FROM auction WHERE itemguid >= ?", next);
        deleteDangling("DELETE FROM guild_bank_item WHERE item_guid >= ?", next);
    }

    private void deleteDangling(String sql, long next) {
        try (Connection c = chars.get(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, next);
            ps.executeUpdate();
        } catch (Exception e) {
            log.warn("dangling item cleanup: {}", e.getMessage());
        }
    }

    public void clearOnline() {
        memory.values().forEach(p -> p.online = false);
        inWorld.values().forEach(p -> p.online = false);
        inWorld.clear();
        if (chars == null) {
            return;
        }
        try (Connection c = chars.get(); Statement s = c.createStatement()) {
            s.executeUpdate("UPDATE characters SET online = 0 WHERE online <> 0");
        } catch (Exception e) {
            log.warn("clearOnline {}", e.getMessage());
        }
    }

    public int storedCount() {
        return memory.size();
    }

    public int storedCount(int accountId) {
        int n = 0;
        for (Player p : memory.values()) {
            if (p.accountId == accountId) {
                n++;
            }
        }
        return n;
    }

    /** Player.cpp DeleteOldCharacters. CharDelete.KeepDays default 30. keepDays 0 is a no-op. */
    public static final int CHARDELETE_KEEP_DAYS = 30;
    public static final long DAY_MS = 24L * 60 * 60_000;

    public void deleteOldCharacters(long nowMs) {
        deleteOldCharacters(nowMs, CHARDELETE_KEEP_DAYS);
    }

    public void deleteOldCharacters(long nowMs, int keepDays) {
        if (keepDays <= 0) {
            return;
        }
        long cutoff = nowMs - keepDays * DAY_MS;
        memory.values().removeIf(p -> p.deleteDateMs != 0 && p.deleteDateMs < cutoff);
        inWorld.values().removeIf(p -> p.deleteDateMs != 0 && p.deleteDateMs < cutoff);
        for (List<Player> list : byAccount.values()) {
            list.removeIf(p -> p.deleteDateMs != 0 && p.deleteDateMs < cutoff);
        }
        if (chars == null) {
            return;
        }
        try (Connection c = chars.get();
             PreparedStatement ps = c.prepareStatement(
                     "DELETE FROM characters WHERE deleteDate IS NOT NULL AND deleteDate < ?")) {
            ps.setLong(1, cutoff / 1000);
            ps.executeUpdate();
        } catch (Exception e) {
            log.warn("deleteOldCharacters {}", e.getMessage());
        }
    }

    public void markDeleted(long guid, long deleteDateMs) {
        int g = Guid.low(guid);
        Player snap = memory.get(g);
        if (snap != null) {
            snap.deleteDateMs = deleteDateMs;
        }
        Player live = inWorld.get(g);
        if (live != null) {
            live.deleteDateMs = deleteDateMs;
        }
        for (List<Player> list : byAccount.values()) {
            for (Player p : list) {
                if (Guid.low(p.guid) == g) {
                    p.deleteDateMs = deleteDateMs;
                }
            }
        }
    }

    public int onlineCount() {
        int n = 0;
        for (Player p : memory.values()) {
            if (p.online) {
                n++;
            }
        }
        return n;
    }

    public List<Player> enumAccount(int accountId, ObjectMgr mgr) {
        if (chars == null) {
            List<Player> out = new ArrayList<>();
            for (Player p : memory.values()) {
                if (p.accountId == accountId && p.deleteDateMs == 0) {
                    out.add(p);
                }
            }
            if (!out.isEmpty()) {
                return out;
            }
            return new ArrayList<>(byAccount.getOrDefault(accountId, List.of()));
        }
        List<Player> out = new ArrayList<>();
        try {
            CharacterEnumPersist.fill(this, chars, out, accountId, mgr);
        } catch (Exception e) {
            try {
                CharacterEnumPersist.fill(this, chars, out, accountId, mgr);
            } catch (Exception e2) {
                log.warn("enum {}", e2.getMessage());
            }
        }
        return out;
    }

    Player fromRow(ResultSet rs, int accountId, ObjectMgr mgr) throws Exception {
        return CharacterRowMapper.from(rs, accountId, mgr);
    }

    private static void applyCreateActions(Player p, ObjectMgr mgr) {
        if (mgr == null) {
            return;
        }
        int[] ab = mgr.createActions.get((int) ObjectMgr.key(p.race, p.clazz));
        if (ab != null) {
            System.arraycopy(ab, 0, p.actionButtons, 0, 132);
        }
    }

    /**
     * CMaNGOS LoadFromDB: after InitStatsForLevel, add ComputeRest(now − logout_time, offline,
     * inRestPlace = is_logout_resting).
     */
    static void applyOfflineRest(Player p) {
        if (p == null || p.logoutTimeSec <= 0) {
            return;
        }
        long now = System.currentTimeMillis() / 1000;
        long timeDiff = now - p.logoutTimeSec;
        if (timeDiff <= 0) {
            return;
        }
        p.setRestBonus(p.restBonus + p.computeRest(timeDiff, true, p.resting));
    }

    public Player create(int accountId, String name, int race, int clazz, int gender,
                         int skin, int face, int hair, int hairColor, int facial, ObjectMgr mgr) {
        if (!ChrStatic.playable(race, clazz)) {
            return null;
        }
        if (nameInUse(name)) {
            return null;
        }
        boolean classless = org.tbc.world.classless.ClasslessCharacterPolicy.isClasslessClass(clazz);
        Player p = new Player();
        p.guid = Guid.player(nextGuid.getAndIncrement());
        p.accountId = accountId;
        p.name = name;
        p.race = race;
        p.clazz = clazz;
        p.gender = gender;
        p.skin = skin;
        p.face = face;
        p.hairStyle = hair;
        p.hairColor = hairColor;
        p.facialHair = facial;
        p.level = 1;
        p.atLogin = Player.AT_LOGIN_FIRST;
        p.cinematic = 0;
        fillRace(p);
        p.reputations.seedCreateDefaults(p.team);
        if (classless) {
            org.tbc.world.classless.ClasslessCharacterPolicy.applyCreate(p, mgr, this::nextItemGuid);
            if (mgr != null) {
                mgr.applyCreateSkills(p);
            }
        } else {
            var ci = mgr.create(race, clazz);
            p.mapId = ci.map();
            p.zoneId = ci.zone();
            p.relocate(ci.x(), ci.y(), ci.z(), ci.o());
            p.bindMap = ci.map();
            p.bindZone = ci.zone();
            p.bindX = ci.x();
            p.bindY = ci.y();
            p.bindZ = ci.z();
            List<Integer> sp = mgr.createSpells.get((int) ObjectMgr.key(race, clazz));
            if (sp != null) {
                p.spells.addAll(sp);
            }
            applyCreateActions(p, mgr);
            if (mgr != null) {
                mgr.giveStartItems(p, this::nextItemGuid);
                mgr.applyCreateSkills(p);
            }
            initStatsForLevel(p, mgr);
        }
        p.applyCreateFields();
        if (mgr != null) {
            mgr.grantCreateSecondaries(p);
        }
        if (classless) {
            org.tbc.world.classless.ClasslessCharacterPolicy.applyPowers(p);
        }
        persistNew(p);
        byAccount.computeIfAbsent(accountId, a -> new ArrayList<>()).add(p);
        return p;
    }

    /** CMaNGOS Player::Create / LoadFromDB → InitStatsForLevel; a null ObjectMgr uses the level-1 seed rows. */
    static void initStatsForLevel(Player p, ObjectMgr mgr) {
        p.initStatsForLevel(mgr != null ? mgr.levelStats : LevelStats.defaults());
    }

    static void fillRace(Player p) {
        var r = ChrStatic.race(p.race);
        p.faction = r.faction();
        p.displayId = p.gender == 1 ? r.modelF() : r.modelM();
        p.team = ChrStatic.team(p.race);
        p.powerType = ChrStatic.powerType(p.clazz);
    }

    /** ObjectMgr::GetPlayerNameByGUID — in-world first, then snapshot, then SQL. */
    public String nameByGuid(long guid) {
        int g = Guid.low(guid);
        Player live = inWorld.get(g);
        if (live != null) {
            return live.name;
        }
        Player snap = memory.get(g);
        if (snap != null) {
            return snap.name;
        }
        if (chars == null) {
            return null;
        }
        try (Connection c = chars.get()) {
            PreparedStatement ps = c.prepareStatement("SELECT name FROM characters WHERE guid = ?");
            ps.setInt(1, g);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                return rs.getString(1);
            }
            return null;
        } catch (Exception e) {
            log.warn("nameByGuid {}", e.getMessage());
            return null;
        }
    }

    public boolean nameInUse(String name) {
        if (chars == null) {
            return memory.values().stream().anyMatch(p -> p.name.equalsIgnoreCase(name));
        }
        try (Connection c = chars.get()) {
            PreparedStatement ps = c.prepareStatement("SELECT 1 FROM characters WHERE name = ? AND deleteDate IS NULL");
            ps.setString(1, name);
            return ps.executeQuery().next();
        } catch (Exception e) {
            return memory.values().stream().anyMatch(p -> p.name.equalsIgnoreCase(name));
        }
    }

    /**
     * HandleCharRenameOpcode: guid belongs to this account, {@link Player#AT_LOGIN_RENAME} set, name free.
     * C++ empty query → CHAR_CREATE_ERROR (not CHAR_CREATE_NAME_IN_USE).
     */
    public boolean renameAtLogin(int accountId, long guid, String newName) {
        if (newName == null || nameExistsForRename(newName)) {
            return false;
        }
        int g = Guid.low(guid);
        Player snap = memory.get(g);
        if (snap != null) {
            if (snap.accountId != accountId || (snap.atLogin & Player.AT_LOGIN_RENAME) == 0) {
                return false;
            }
            applyRename(snap, newName);
            return true;
        }
        if (chars == null) {
            return false;
        }
        try (Connection c = chars.get()) {
            PreparedStatement ps = c.prepareStatement(
                    "SELECT guid FROM characters WHERE guid = ? AND account = ? AND (at_login & ?) = ?");
            ps.setInt(1, g);
            ps.setInt(2, accountId);
            ps.setInt(3, Player.AT_LOGIN_RENAME);
            ps.setInt(4, Player.AT_LOGIN_RENAME);
            if (!ps.executeQuery().next()) {
                return false;
            }
            PreparedStatement up = c.prepareStatement(
                    "UPDATE characters SET name = ?, at_login = at_login & ~ ? WHERE guid = ?");
            up.setString(1, newName);
            up.setInt(2, Player.AT_LOGIN_RENAME);
            up.setInt(3, g);
            up.executeUpdate();
            return true;
        } catch (Exception e) {
            log.warn("renameAtLogin {}", e.getMessage());
            return false;
        }
    }

    private boolean nameExistsForRename(String name) {
        if (chars == null) {
            return memory.values().stream().anyMatch(p -> p.name.equalsIgnoreCase(name));
        }
        try (Connection c = chars.get()) {
            PreparedStatement ps = c.prepareStatement("SELECT 1 FROM characters WHERE name = ?");
            ps.setString(1, name);
            return ps.executeQuery().next();
        } catch (Exception e) {
            return memory.values().stream().anyMatch(p -> p.name.equalsIgnoreCase(name));
        }
    }

    private void applyRename(Player snap, String newName) {
        snap.name = newName;
        snap.atLogin &= ~Player.AT_LOGIN_RENAME;
        save(snap);
        List<Player> list = byAccount.get(snap.accountId);
        if (list == null) {
            return;
        }
        int g = Guid.low(snap.guid);
        for (Player p : list) {
            if (Guid.low(p.guid) == g) {
                p.name = newName;
                p.atLogin = snap.atLogin;
            }
        }
    }

    public boolean delete(int accountId, long guid) {
        int g = Guid.low(guid);
        Player live = memory.get(g);
        if (live != null && live.guildLeader) {
            return false;
        }
        if (chars != null) {
            try (Connection c = chars.get()) {
                PreparedStatement gl = c.prepareStatement("SELECT 1 FROM guild WHERE leaderGuid = ?");
                gl.setInt(1, g);
                if (gl.executeQuery().next()) {
                    return false;
                }
            } catch (Exception ignored) {
            }
            try (Connection c = chars.get()) {
                PreparedStatement ps = c.prepareStatement("DELETE FROM characters WHERE guid = ? AND account = ?");
                ps.setInt(1, g);
                ps.setInt(2, accountId);
                ps.executeUpdate();
            } catch (Exception e) {
                log.warn("delete {}", e.getMessage());
            }
        }
        inWorld.remove(g);
        Player p = memory.remove(g);
        if (p != null) {
            // byAccount is only filled on create in this process; SQL load puts memory only.
            // Never removeIf on List.of() (UnsupportedOperationException).
            List<Player> list = byAccount.get(accountId);
            if (list != null) {
                list.removeIf(x -> Guid.low(x.guid) == g);
            }
        }
        return true;
    }

    public Player load(int accountId, long guid, ObjectMgr mgr) {
        int g = Guid.low(guid);
        Player live = inWorld.get(g);
        if (live != null) {
            return live.accountId == accountId ? live : null;
        }
        Player snap = memory.get(g);
        if (snap != null) {
            if (snap.accountId != accountId) {
                return null;
            }
            Player copy = PlayerPersist.copy(snap);
            applyOfflineRest(copy);
            if (mgr != null) {
                mgr.grantCreateSecondaries(copy);
            }
            relocateIfInvalidPosition(copy);
            attachSocial(copy);
            attachDeclined(copy);
            return copy;
        }
        if (chars == null) {
            return null;
        }
        try (Connection c = chars.get()) {
            Player p = CharacterLoadPersist.loadRow(c, accountId, g, mgr, true);
            if (p == null) {
                p = CharacterLoadPersist.loadRow(c, accountId, g, mgr, false);
            }
            if (p == null) {
                return null;
            }
            try {
                if (CharacterWritePersist.loadActions(c, p) == 0) {
                    applyCreateActions(p, mgr);
                }
            } catch (Exception e) {
                applyCreateActions(p, mgr);
                log.warn("load actions {}", e.getMessage());
            }
            try {
                InventoryPersist.load(c, p);
                noteItemGuids(p);
            } catch (Exception e) {
                log.warn("load inventory {}", e.getMessage());
            }
            attachStartItems(p, mgr);
            try {
                socialMail.loadSocialSql(c, p);
            } catch (Exception e) {
                log.warn("load social {}", e.getMessage());
            }
            try {
                socialMail.loadDeclinedSql(c, p);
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
            try {
                QuestStatusPersist.load(c, p);
            } catch (Exception e) {
                log.warn("load quest status {}", e.getMessage());
            }
            try {
                HeroStatsPersist.load(c, p, mgr);
            } catch (Exception e) {
                log.warn("load hero stats {}", e.getMessage());
            }
            if (mgr != null) {
                mgr.grantCreateSecondaries(p);
            }
            relocateIfInvalidPosition(p);
            memory.put(g, PlayerPersist.copy(p));
            attachSocial(p);
            attachDeclined(p);
            return p;
        } catch (Exception e) {
            log.warn("load {}", e.getMessage());
            return null;
        }
    }

    /**
     * Refreshes the two persisted surfaces used to build a companion's abilities.
     * The in-memory store is already authoritative; SQL-backed stores must bypass
     * the character cache so a stale snapshot cannot grant an unavailable spell.
     */
    public boolean refreshCompanionAbilities(Player player) {
        if (player == null) {
            return false;
        }
        if (chars == null) {
            return true;
        }
        Player loaded = new Player();
        loaded.guid = player.guid;
        try (Connection c = chars.get()) {
            SpellPersist.loadSpells(c, loaded);
            CharacterWritePersist.loadActions(c, loaded);
            player.spells.clear();
            player.spells.addAll(loaded.spells);
            java.util.Arrays.fill(player.actionButtons, 0);
            System.arraycopy(loaded.actionButtons, 0, player.actionButtons, 0, player.actionButtons.length);
            return true;
        } catch (Exception e) {
            player.spells.clear();
            java.util.Arrays.fill(player.actionButtons, 0);
            log.warn("refresh companion abilities {}", e.getMessage());
            return false;
        }
    }

    /** Player::LoadFromDB: !IsValidMapCoord → RelocateToHomebind (character saved in the void). */
    private static void relocateIfInvalidPosition(Player p) {
        if (!org.tbc.world.map.MapCoords.valid(p.x, p.y, p.z, p.o)) {
            log.warn("{} has invalid coordinates ({}, {}, {}); relocating to homebind", p.name, p.x, p.y, p.z);
            p.relocateToHomebind();
        }
    }

    void attachStartItems(Player p, ObjectMgr mgr) {
        if (p == null || mgr == null) {
            return;
        }
        mgr.fillItemVisuals(p);
        if (p.items.isEmpty()) {
            mgr.giveStartItems(p, this::nextItemGuid);
            mgr.fillItemVisuals(p);
            if (!p.items.isEmpty()) {
                save(p);
            }
        }
        // Create/level fields first, then weapon UNIT_FIELD so action-bar SoR sees real avg/speed.
        p.applyCreateFields();
        mgr.applyEquippedMelee(p);
    }

    public void save(Player p) {
        p.dirty = false;
        int g = Guid.low(p.guid);
        boolean logoutResting = p.resting
                || (p.getInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_FLAGS) & Player.PLAYER_FLAGS_RESTING) != 0;
        p.resting = logoutResting;
        p.logoutTimeSec = System.currentTimeMillis() / 1000;
        memory.put(g, PlayerPersist.copy(p));
        if (chars == null) {
            return;
        }
        try (Connection c = chars.get()) {
            boolean auto = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                CharacterSavePersist.writeAll(c, p);
            } catch (Exception e) {
                try {
                    c.rollback();
                } catch (Exception ignored) {
                }
                log.warn("save {}", e.getMessage());
            } finally {
                try {
                    c.setAutoCommit(auto);
                } catch (Exception ignored) {
                }
            }
        } catch (Exception e) {
            log.warn("save {}", e.getMessage());
        }
    }

    private void persistNew(Player p) {
        save(p);
    }

    public void setOnline(Player p, boolean on) {
        p.online = on;
        int g = Guid.low(p.guid);
        Player snap = memory.get(g);
        if (snap != null) {
            snap.online = on;
        }
        if (on) {
            inWorld.put(g, p);
        } else {
            inWorld.remove(g);
        }
        if (chars == null) {
            return;
        }
        try (Connection c = chars.get()) {
            PreparedStatement ps = c.prepareStatement("UPDATE characters SET online = ? WHERE guid = ?");
            ps.setInt(1, on ? 1 : 0);
            ps.setInt(2, g);
            ps.executeUpdate();
        } catch (Exception e) {
            log.warn("online {}", e.getMessage());
        }
    }

    public long nextItemGuid() {
        return nextItem.getAndIncrement();
    }

    private void noteItemGuids(Player p) {
        for (Item it : p.items.values()) {
            nextItem.updateAndGet(v -> Math.max(v, it.guid + 1));
        }
    }

    public Player storedByName(String name) {
        if (name == null || name.isEmpty()) {
            return null;
        }
        for (Player p : memory.values()) {
            if (p.name.equalsIgnoreCase(name)) {
                return p;
            }
        }
        return null;
    }

    public void attachSocial(Player p) {
        socialMail.attachSocial(p);
    }

    public void setDeclinedNames(long guid, String[] cases) {
        socialMail.setDeclinedNames(guid, cases);
    }

    private void attachDeclined(Player p) {
        socialMail.attachDeclined(p);
    }

    public void addFriend(int guid, Player.Friend row) {
        socialMail.addFriend(guid, row);
    }

    public void setFriendNote(int guid, long friendGuid, String note) {
        socialMail.setFriendNote(guid, friendGuid, note);
    }

    public void removeFriend(int guid, long friendGuid) {
        socialMail.removeFriend(guid, friendGuid);
    }

    public int nextMailId() {
        return socialMail.nextMailId();
    }

    public void storeMail(Mail m) {
        socialMail.storeMail(m);
    }

    public Mail mail(int id) {
        return socialMail.mail(id);
    }

    public List<Mail> inbox(int receiver, long nowUnix) {
        return socialMail.inbox(receiver, nowUnix);
    }

    /**
     * WorldSession::SetAccountData — DELETE+INSERT into account_data (global)
     * or character_account_data (per-character). ownerId is account id or guid-low.
     */
    public void saveAccountData(boolean global, int ownerId, int type, long time, String data) {
        accountData.save(chars, global, ownerId, type, time, data);
    }

    /** Rows for LoadAccountData — type, time, data. */
    public List<AccountDataRow> loadAccountData(boolean global, int ownerId) {
        return accountData.load(chars, global, ownerId);
    }

    /** CMaNGOS LoadTutorialsData — account-scoped tut0..tut7 (zeros if missing). */
    public int[] loadTutorials(int accountId) {
        return tutorials.load(chars, accountId);
    }

    /** CMaNGOS SaveTutorialsData — INSERT or UPDATE character_tutorial. */
    public void saveTutorials(int accountId, int[] tut) {
        tutorials.save(chars, accountId, tut);
    }

    public record AccountDataRow(int type, long time, String data) {}
}
