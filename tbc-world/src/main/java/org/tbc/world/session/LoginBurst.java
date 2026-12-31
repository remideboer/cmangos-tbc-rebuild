package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.dbscript.QuestGifts;
import org.tbc.world.content.ChrStatic;
import org.tbc.world.content.SpellBook;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.ReputationMgr;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.Forms;
import org.tbc.world.spell.Judgement;
import org.tbc.world.spell.PersistedAuraRestore;
import org.tbc.world.spell.WeaponEnchants;
import org.tbc.world.world.World;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * What the client gets when a character enters the world, from the time and the action bars to the player itself with
 * bags, quests and reputation. The order is normative: spec/03-protocol/packets/login-burst.md
 *
 * <p>Changes when: the client needs something else, or in another order, before it shows the world.
 * <p>Works with: {@link WorldSession} (the player, and the way out), {@link UpdateBuilder} (the player and the items
 * as objects), {@link SpellBook} (known spells), {@link ReputationMgr} (standing with the factions),
 * {@link QueryHandler} (names of worn items, sent ahead).
 */
public final class LoginBurst {
    public static final int[] ORDER = {
            Opcodes.MSG_SET_DUNGEON_DIFFICULTY,
            Opcodes.SMSG_LOGIN_VERIFY_WORLD,
            Opcodes.SMSG_ACCOUNT_DATA_TIMES,
            Opcodes.SMSG_FEATURE_SYSTEM_STATUS,
            Opcodes.SMSG_EXPECTED_SPAM_RECORDS,
            Opcodes.SMSG_MOTD,
            Opcodes.SMSG_MESSAGECHAT,
            Opcodes.SMSG_SET_REST_START,
            Opcodes.SMSG_BINDPOINTUPDATE,
            Opcodes.SMSG_TUTORIAL_FLAGS,
            Opcodes.SMSG_INSTANCE_DIFFICULTY,
            Opcodes.SMSG_INITIAL_SPELLS,
            Opcodes.SMSG_SEND_UNLEARN_SPELLS,
            Opcodes.SMSG_ACTION_BUTTONS,
            Opcodes.SMSG_INITIALIZE_FACTIONS,
            Opcodes.SMSG_LOGIN_SETTIMESPEED,
            Opcodes.SMSG_UPDATE_OBJECT,
            Opcodes.SMSG_CONTACT_LIST,
            Opcodes.SMSG_INIT_WORLD_STATES,
            Opcodes.SMSG_TIME_SYNC_REQ,
            Opcodes.SMSG_LFG_DISABLED
    };

    /** The kind of a button: 0 is a spell, 0x4 a macro, 0x8 an item. */
    private static final int BUTTON_KIND = 0xF0000000;
    /** A macro with an id that the client never gives out: it draws an empty button, and a drag onto it works. */
    private static final int EMPTIED_BUTTON = 0x4FFFFFFF;

    private LoginBurst() {}

    /**
     * The client leaves its own button in place for a 0 and for a spell that the character does not know. After the
     * character screen its bars are empty, but after a change to a companion they still hold the other character.
     */
    private static boolean skippedByClient(int button, Collection<Integer> known) {
        return (button & BUTTON_KIND) == 0 && !known.contains(button);
    }

    public static List<Integer> send(WorldSession s, Player p, World world) {
        long metric = org.tbc.world.world.TickMetrics.begin();
        try {
            return sendNow(s, p, world);
        } finally {
            org.tbc.world.world.TickMetrics.end("session.loginBurst", metric);
        }
    }

    private static List<Integer> sendNow(WorldSession s, Player p, World world) {
        Judgement.replaceTrainerSpell(p);
        org.tbc.world.training.PrimaryProfessions.refresh(p);
        if (world != null) {
            org.tbc.world.persist.ReputationPersist.grantRewardedQuestReputation(p, world.objectMgr);
            if (org.tbc.world.HunterBeastControl.grantIfHunter(p) > 0) {
                world.characters.save(p);
            }
        }
        List<Integer> sent = new ArrayList<>();
        s.send(Opcodes.MSG_SET_DUNGEON_DIFFICULTY, u32(p.difficulty, 1, 0));
        sent.add(Opcodes.MSG_SET_DUNGEON_DIFFICULTY);
        WowBuffer vw = new WowBuffer(20);
        vw.putU32(p.mapId);
        vw.putFloat(p.x);
        vw.putFloat(p.y);
        vw.putFloat(p.z);
        vw.putFloat(p.o);
        s.send(Opcodes.SMSG_LOGIN_VERIFY_WORLD, vw.array());
        sent.add(Opcodes.SMSG_LOGIN_VERIFY_WORLD);
        s.send(Opcodes.SMSG_ACCOUNT_DATA_TIMES, s.accountData.timesDigest());
        sent.add(Opcodes.SMSG_ACCOUNT_DATA_TIMES);
        s.send(Opcodes.SMSG_FEATURE_SYSTEM_STATUS, new byte[]{2, 0});
        sent.add(Opcodes.SMSG_FEATURE_SYSTEM_STATUS);
        s.send(Opcodes.SMSG_EXPECTED_SPAM_RECORDS, u32(0));
        sent.add(Opcodes.SMSG_EXPECTED_SPAM_RECORDS);
        WowBuffer motd = new WowBuffer(64);
        String[] lines = world.config.motd().split("@");
        motd.putU32(lines.length);
        for (String line : lines) {
            motd.putCString(line);
        }
        s.send(Opcodes.SMSG_MOTD, motd.array());
        sent.add(Opcodes.SMSG_MOTD);
        s.send(Opcodes.SMSG_MESSAGECHAT, ChatHandler.chatPacket(0, 0, 0, 0,
                org.tbc.world.BuildInfo.current().line(), 0));
        sent.add(Opcodes.SMSG_MESSAGECHAT);
        s.send(Opcodes.SMSG_SET_REST_START, u32(0));
        sent.add(Opcodes.SMSG_SET_REST_START);
        WowBuffer bind = new WowBuffer(20);
        bind.putFloat(p.bindX);
        bind.putFloat(p.bindY);
        bind.putFloat(p.bindZ);
        bind.putU32(p.bindMap);
        bind.putU32(p.bindZone);
        s.send(Opcodes.SMSG_BINDPOINTUPDATE, bind.array());
        sent.add(Opcodes.SMSG_BINDPOINTUPDATE);
        WowBuffer tut = new WowBuffer(32);
        for (int t : p.tut) {
            tut.putU32(t);
        }
        s.send(Opcodes.SMSG_TUTORIAL_FLAGS, tut.array());
        sent.add(Opcodes.SMSG_TUTORIAL_FLAGS);
        s.send(Opcodes.SMSG_INSTANCE_DIFFICULTY, u32(world.map(p.mapId, p.instanceId).difficulty, 0));
        sent.add(Opcodes.SMSG_INSTANCE_DIFFICULTY);
        p.applyCreateFields();
        TalentReset.restore(world, p);
        QuestGifts.missed(world, p);
        var remaining = p.cooldowns.remainingSpells(world.nowMs());
        var book = SpellBook.active(p, world.objectMgr.skillLineAbilities);
        SpellBook.upgradeButtons(p, world.objectMgr.skillLineAbilities);
        WowBuffer spells = new WowBuffer(8 + book.size() * 4 + remaining.size() * 14);
        spells.putU8(0);
        spells.putU16(book.size());
        for (int id : book) {
            spells.putU16(id);
            spells.putU16(0);
        }
        spells.putU16(remaining.size());
        for (var cd : remaining) {
            spells.putU16(cd.spellId());
            spells.putU16(cd.itemId());
            spells.putU16(cd.category());
            spells.putU32(cd.remainMs());
            spells.putU32(cd.catRemainMs());
        }
        s.send(Opcodes.SMSG_INITIAL_SPELLS, spells.array());
        sent.add(Opcodes.SMSG_INITIAL_SPELLS);
        world.spells.rules.proficiencies.login(p);
        s.send(Opcodes.SMSG_SEND_UNLEARN_SPELLS, u32(0));
        sent.add(Opcodes.SMSG_SEND_UNLEARN_SPELLS);
        sendActionButtons(s, p, book);
        sent.add(Opcodes.SMSG_ACTION_BUTTONS);
        WowBuffer fac = new WowBuffer(4 + ReputationMgr.SLOTS * 5);
        p.reputations.writeInitial(fac);
        s.send(Opcodes.SMSG_INITIALIZE_FACTIONS, fac.array());
        sent.add(Opcodes.SMSG_INITIALIZE_FACTIONS);
        WowBuffer time = new WowBuffer(8);
        time.putU32(packedTime());
        time.putFloat(0.01666667f);
        s.send(Opcodes.SMSG_LOGIN_SETTIMESPEED, time.array());
        sent.add(Opcodes.SMSG_LOGIN_SETTIMESPEED);
        if (p.cinematic == 0) {
            p.cinematic = 1;
            int cine = org.tbc.world.content.ChrStatic.race(p.race).cinematic();
            s.send(Opcodes.SMSG_TRIGGER_CINEMATIC, u32(cine));
        }
        p.applyCreateFields();
        DeathHandler.restoreGhostOnLogin(s);
        // Weapon / gear UNIT_FIELD before aura restore (gear bonuses overwrite RESISTANCES).
        world.objectMgr.applyEquippedMelee(p);
        PersistedAuraRestore.restore(world.spells, p, world.nowMs());
        Forms.startInBattleStance(world.spells, p);
        world.spells.rules.passives.refresh(world.spells, p);
        p.pools.restorePools();
        sendInventory(s, p, world);
        var upd = UpdateBuilder.maybeCompress(UpdateBuilder.createUnit(p, true, (int) world.nowMs()));
        s.send(upd.opcode(), upd.payload());
        sent.add(Opcodes.SMSG_UPDATE_OBJECT);
        // SendAuraDuration after create-self so the buff bar shows remaining time (not 0s).
        PersistedAuraRestore.sendDurations(p, world.nowMs(), s::send);
        WeaponEnchants.sendDurations(p, world.nowMs(), s::send);
        DeathHandler.castGhostAfterCreateSelf(s, world);
        // Explicit VALUES so OWNER_ONLY damage fields are not lost if create mask was sparse.
        var atk = UpdateBuilder.maybeCompress(UpdateBuilder.values(p,
                UpdateFields.UNIT_FIELD_MINDAMAGE, UpdateFields.UNIT_FIELD_MAXDAMAGE,
                UpdateFields.UNIT_FIELD_BASEATTACKTIME));
        s.send(atk.opcode(), atk.payload());
        sent.add(Opcodes.SMSG_UPDATE_OBJECT);
        sendKnownLanguages(s, p);
        SocialHandler.contactList(s, world);
        sent.add(Opcodes.SMSG_CONTACT_LIST);
        WowBuffer ws = new WowBuffer(16);
        ws.putU32(p.mapId);
        ws.putU32(p.zoneId);
        ws.putU32(p.zoneId);
        ws.putU16(1);
        ws.putU32(0xC77);
        ws.putU32(0);
        s.send(Opcodes.SMSG_INIT_WORLD_STATES, ws.array());
        sent.add(Opcodes.SMSG_INIT_WORLD_STATES);
        s.send(Opcodes.SMSG_TIME_SYNC_REQ, u32(p.timeSyncCounter));
        sent.add(Opcodes.SMSG_TIME_SYNC_REQ);
        s.send(Opcodes.SMSG_LFG_DISABLED, new byte[0]);
        sent.add(Opcodes.SMSG_LFG_DISABLED);
        p.setInt(UpdateFields.OBJECT_FIELD_GUID, (int) p.guid);
        return sent;
    }

    /**
     * What goes before the player itself after a teleport to another map: the buttons again, and the items. The client
     * then copies the last list of buttons to its bars, so without this it goes back to those of the login.
     */
    static void sendButtonsAndInventory(WorldSession s, Player p, World world) {
        SpellBook.upgradeButtons(p, world.objectMgr.skillLineAbilities);
        sendActionButtons(s, p, SpellBook.active(p, world.objectMgr.skillLineAbilities));
        sendInventory(s, p, world);
    }

    private static void sendActionButtons(WorldSession s, Player p, Collection<Integer> known) {
        WowBuffer ab = new WowBuffer(132 * 4);
        for (int b : p.actionButtons) {
            ab.putU32(s.identityTransferPending() && skippedByClient(b, known) ? EMPTIED_BUTTON : b);
        }
        s.send(Opcodes.SMSG_ACTION_BUTTONS, ab.array());
    }

    /**
     * ChatFrame.lua builds the language menu on PLAYER_ENTERING_WORLD / LANGUAGE_LIST_CHANGED.
     * Create-self skills can arrive after that event; SMSG_LEARNED_SPELL (0x12B, uint32 id) is the
     * in-world learn opcode and refreshes GetNumLanguages().
     */
    static void sendKnownLanguages(WorldSession s, Player p) {
        int[] fields = languageSkillFields(p);
        if (fields.length > 0) {
            s.send(Opcodes.SMSG_UPDATE_OBJECT, UpdateBuilder.values(p, fields));
        }
        for (int spell : ChrStatic.languageSpells(p.race)) {
            WowBuffer learned = new WowBuffer(4);
            learned.putU32(spell);
            s.send(Opcodes.SMSG_LEARNED_SPELL, learned.array());
        }
    }

    public static int[] languageSkillFields(Player p) {
        int[] tmp = new int[32];
        int n = 0;
        for (int slot = 0; slot < 127; slot++) {
            int base = UpdateFields.PLAYER_SKILL_INFO_1_1 + slot * 3;
            int id = p.getInt(base) & 0xFFFF;
            if (id != 0 && ChrStatic.isLanguageSkill(id)) {
                tmp[n++] = base;
                tmp[n++] = base + 1;
            }
        }
        return Arrays.copyOf(tmp, n);
    }

    public static void sendInventory(WorldSession s, Player p) {
        sendInventory(s, p, null);
    }

    /**
     * Create-item blocks for bag contents, then {@code SMSG_ITEM_QUERY_SINGLE_RESPONSE} for each
     * unique entry so client item tips use live item_template — not a stale WDB row or empty proto.
     */
    public static void sendInventory(WorldSession s, Player p, World world) {
        Collection<Item> carried = p.items.values();
        for (Item it : carried) {
            if (it.bag != 0) {
                continue;
            }
            var pkt = UpdateBuilder.maybeCompress(UpdateBuilder.createItem(it, p.guid, carried));
            s.send(pkt.opcode(), pkt.payload());
        }
        for (Item it : carried) {
            if (it.bag == 0) {
                continue;
            }
            var pkt = UpdateBuilder.maybeCompress(UpdateBuilder.createItem(it, p.guid, carried));
            s.send(pkt.opcode(), pkt.payload());
        }
        pushItemQueries(s, p, world);
    }

    /**
     * Re-sync UNIT_FIELD weapon line and MH/OH item query (melee display / item tips).
     * SoR buff text is plain (no $MW formula); combat log remains authority — see
     * {@code content/sor-tip-combat-align.md}.
     */
    public static void pushWeaponClientStats(WorldSession s, Player p, World world) {
        if (s == null || p == null || world == null || world.objectMgr == null) {
            return;
        }
        world.objectMgr.applyEquippedMelee(p);
        Item mh = p.itemAt(0, Player.EQUIPMENT_SLOT_MAINHAND);
        if (mh != null) {
            QueryHandler.sendItemQuery(s, world, world.objectMgr.item(mh.entry));
        }
        Item oh = p.itemAt(0, Player.EQUIPMENT_SLOT_OFFHAND);
        if (oh != null) {
            QueryHandler.sendItemQuery(s, world, world.objectMgr.item(oh.entry));
        }
        var atk = UpdateBuilder.maybeCompress(UpdateBuilder.values(p,
                UpdateFields.UNIT_FIELD_MINDAMAGE, UpdateFields.UNIT_FIELD_MAXDAMAGE,
                UpdateFields.UNIT_FIELD_BASEATTACKTIME,
                UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_POS + 1,
                UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_POS + 2,
                UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_POS + 3,
                UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_POS + 4,
                UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_POS + 5,
                UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_POS + 6,
                UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_NEG + 1,
                UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_NEG + 2,
                UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_NEG + 3,
                UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_NEG + 4,
                UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_NEG + 5,
                UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_NEG + 6));
        s.send(atk.opcode(), atk.payload());
    }

    private static void pushItemQueries(WorldSession s, Player p, World world) {
        if (world == null || world.objectMgr == null) {
            return;
        }
        LinkedHashSet<Integer> entries = new LinkedHashSet<>();
        for (Item it : p.items.values()) {
            entries.add(it.entry);
        }
        for (int entry : entries) {
            QueryHandler.sendItemQuery(s, world, world.objectMgr.item(entry));
        }
    }

    public static int packedTime() {
        LocalDateTime t = LocalDateTime.now();
        int year = t.getYear() - 1900;
        int month = t.getMonthValue() - 1;
        int mday = t.getDayOfMonth();
        int wday = t.getDayOfWeek().getValue() % 7;
        return ((year - 100) << 24) | (month << 20) | ((mday - 1) << 14) | (wday << 11) | (t.getHour() << 6) | t.getMinute();
    }

    private static byte[] u32(int... v) {
        WowBuffer b = new WowBuffer(v.length * 4);
        for (int x : v) {
            b.putU32(x);
        }
        return b.array();
    }
}
