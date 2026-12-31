package org.tbc.world.companion;

import org.tbc.common.WowBuffer;
import org.tbc.world.combat.ThreatManager;
import org.tbc.world.companion.role.CompanionRole;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.ChatHandler;
import org.tbc.world.session.CompanionGift;
import org.tbc.world.session.PetHandler;
import org.tbc.world.session.TradeHandler;
import org.tbc.world.session.WorldSession;
import org.tbc.world.map.GameMap;
import org.tbc.world.world.World;

import java.util.List;

/**
 * The conversation with our own add-on that shows the companion party: reads its commands from hidden chat messages,
 * and sends it roster, health, mana, threat and trade. The add-on is a part of this project, not of the original
 * client.
 *
 * <p>Changes when: the add-on gets a new command or shows something new. Both sides have to change together.
 * <p>Works with: {@code ChatHandler} (passes on the messages), {@link CompanionService} (carries out most commands),
 * {@link TradeHandler} (trade with a companion), {@link CompanionIdentityTransfer} (play as another companion),
 * {@link ThreatManager} (the threat it shows).
 */
public final class CompanionPartyAddon {
    /** TBC SendAddonMessage limits wire prefixes to 16 characters. */
    public static final String PREFIX = "CompanionBar";
    public static final int LANG_ADDON = 0xFFFFFFFF;
    private static final int CHAT_MSG_WHISPER = 0x07;
    private static final int CHAT_MSG_SYSTEM = 0x00;

    private CompanionPartyAddon() {
    }

    public static boolean handleInbound(WorldSession session, World world, String message) {
        if (session == null || message == null) {
            return false;
        }
        int tab = message.indexOf('\t');
        if (tab <= 0 || !PREFIX.equals(message.substring(0, tab))) {
            return false;
        }
        String body = message.substring(tab + 1);
        if ("enable".equals(body)) {
            session.setCompanionPartyAddonEnabled(true);
            if (session.player() != null) {
                session.player().groupQuestLog.forget();
            }
            pushState(session);
            pushRoster(session, world);
        } else if ("Roster".equals(body)) {
            pushRoster(session, world);
        } else if (body.startsWith("Summon;")) {
            summon(session, world, body);
        } else if (body.startsWith("PlayAs;")) {
            playAs(session, world, body);
        } else if ("DismissAll".equals(body)) {
            dismissAll(session, world);
        } else if ("Dismiss".equals(body) || body.startsWith("Dismiss;")) {
            dismiss(session, world, body);
        } else if ("Center".equals(body)) {
            center(session, ownerOf(session));
        } else if ("StopAttack".equals(body)) {
            stopAttack(session, world);
        } else if (body.startsWith("Raid;")) {
            raid(session, world, body.endsWith(";1"));
        } else if ("SaveParty".equals(body)) {
            saveParty(session, world);
        } else if ("SummonParty".equals(body)) {
            summonParty(session, world);
        } else if ("Trade".equals(body) || body.startsWith("Trade;")) {
            tradeOpen(session, world, body);
        } else if (body.startsWith("Give;")) {
            give(session, world, body);
        } else if (body.startsWith("GiveItem;")) {
            giveItem(session, body);
        } else if (body.startsWith("GiveClear;")) {
            giveClear(session, body);
        } else if (body.startsWith("GiveGold;")) {
            giveGold(session, body);
        } else if ("TradeAccept".equals(body)) {
            tradeAccept(session, world);
        } else if ("TradeCancel".equals(body)) {
            // Allowed without enable so .companion trade sessions can cancel from the UI.
            TradeHandler.cancelTrade(session);
        } else if (body.startsWith("TradeOffer;")) {
            tradeOffer(session, body);
        } else if (body.startsWith("TradeGold;")) {
            tradeGold(session, body);
        } else if (body.startsWith("TradeClear;")) {
            tradeClear(session, body);
        } else if (body.startsWith("Action;")) {
            action(session, world, body);
        } else if (body.startsWith("Autocast;")) {
            autocast(session, world, body);
        } else if (body.startsWith("WearUpgrades;")) {
            wearUpgrades(session, world, body);
        } else if (body.startsWith("Role;")) {
            setRole(session, world, body);
        }
        return true;
    }

    /** Inbound: {@code WearUpgrades;<wireSlot>} (1-based). */
    private static void wearUpgrades(WorldSession session, World world, String body) {
        Player owner = session.player();
        if (!session.companionPartyAddonEnabled() || world == null || owner == null) {
            return;
        }
        int slot;
        try {
            slot = Integer.parseInt(body.substring(body.indexOf(';') + 1)) - 1;
        } catch (NumberFormatException e) {
            return;
        }
        Companion companion = CompanionService.companionAt(owner, slot);
        String answer = companion == null ? null : CompanionUpgrades.wearAll(world, owner, companion);
        if (answer != null) {
            system(session, answer);
        }
    }

    /** Inbound: {@code Role;<wireSlot>;TANK|HEALER|DPS} (wireSlot 1-based). */
    private static void setRole(WorldSession session, World world, String body) {
        if (!session.companionPartyAddonEnabled() || world == null) {
            return;
        }
        String[] fields = body.split(";", -1);
        if (fields.length < 3) {
            return;
        }
        int wireSlot;
        try {
            wireSlot = Integer.parseInt(fields[1]);
        } catch (NumberFormatException e) {
            return;
        }
        int slot = wireSlot - 1;
        CompanionRole role = CompanionRole.parse(fields[2]);
        Player owner = session.player();
        if (owner == null) {
            return;
        }
        if (CompanionService.OK_ROLE.equals(world.companions.setRole(owner, slot, role))) {
            pushRole(session, wireSlot, role);
        }
    }

    static void pushRole(WorldSession session, int wireSlot, CompanionRole role) {
        if (session == null || role == null) {
            return;
        }
        send(session, "Role;" + wireSlot + ';' + role.name());
    }

    private static void summon(WorldSession session, World world, String body) {
        if (!session.companionPartyAddonEnabled() || world == null) {
            return;
        }
        String[] fields = body.split(";", -1);
        Player owner = session.player();
        if (owner == null) {
            return;
        }
        String result;
        // Summon;<slot>;<Name> (1-based slot) or legacy Summon;<Name>
        if (fields.length == 3 && !fields[2].isBlank()) {
            int slot;
            try {
                slot = Integer.parseInt(fields[1]) - 1;
            } catch (NumberFormatException e) {
                return;
            }
            result = world.companions.summon(world, owner, fields[2], slot);
        } else if (fields.length == 2 && !fields[1].isBlank()) {
            result = world.companions.summon(world, owner, fields[1]);
        } else {
            return;
        }
        system(session, result);
        pushState(session);
        pushRoster(session, world);
    }

    /** Inbound: {@code PlayAs;<wireSlot>} (1-based). Loading-screen identity handoff. */
    private static void playAs(WorldSession session, World world, String body) {
        if (!session.companionPartyAddonEnabled() || world == null) {
            return;
        }
        String[] fields = body.split(";", -1);
        if (fields.length < 2 || fields[1].isBlank()) {
            return;
        }
        int slot;
        try {
            slot = Integer.parseInt(fields[1]) - 1;
        } catch (NumberFormatException e) {
            return;
        }
        system(session, CompanionIdentityTransfer.begin(world, session, slot));
    }

    private static void dismissAll(WorldSession session, World world) {
        if (!session.companionPartyAddonEnabled() || world == null) {
            return;
        }
        Player owner = session.player();
        if (owner == null) {
            return;
        }
        system(session, world.companions.dismiss(world, owner));
        pushState(session);
        pushRoster(session, world);
    }

    private static void center(WorldSession session, Player owner) {
        if (!session.companionPartyAddonEnabled() || owner == null) {
            return;
        }
        CompanionService.recenter(owner);
        system(session, "Companions centered on you.");
    }

    /** Inbound: {@code Raid;1} or {@code Raid;0}. */
    private static void raid(WorldSession session, World world, boolean on) {
        Player owner = session.player();
        if (session.companionPartyAddonEnabled() && world != null && owner != null) {
            system(session, world.companions.setRaid(world, owner, on));
        }
    }

    private static void saveParty(WorldSession session, World world) {
        if (!session.companionPartyAddonEnabled() || world == null) {
            return;
        }
        Player owner = session.player();
        if (owner == null) {
            return;
        }
        system(session, world.companions.saveParty(world, owner));
        pushState(session);
        pushRoster(session, world);
    }

    private static void summonParty(WorldSession session, World world) {
        if (!session.companionPartyAddonEnabled() || world == null) {
            return;
        }
        Player owner = session.player();
        if (owner == null) {
            return;
        }
        long metric = org.tbc.world.world.TickMetrics.begin();
        system(session, world.companions.summonParty(world, owner));
        org.tbc.world.world.TickMetrics.end("companion.summonParty", metric);
        pushState(session);
        pushRoster(session, world);
    }

    private static void stopAttack(WorldSession session, World world) {
        if (!session.companionPartyAddonEnabled() || world == null) {
            return;
        }
        Player owner = session.player();
        if (owner == null) {
            return;
        }
        CompanionService.stopAttacking(world, owner);
        system(session, "Companions stopped attacking.");
    }

    private static Player ownerOf(WorldSession session) {
        return session == null ? null : session.player();
    }

    private static void dismiss(WorldSession session, World world, String body) {
        if (!session.companionPartyAddonEnabled() || world == null) {
            return;
        }
        Player owner = session.player();
        if (owner == null) {
            return;
        }
        String[] fields = body.split(";", -1);
        String result;
        if (fields.length >= 2 && !fields[1].isBlank()) {
            try {
                int slot = Integer.parseInt(fields[1]) - 1;
                result = world.companions.dismiss(world, owner, slot);
            } catch (NumberFormatException e) {
                return;
            }
        } else {
            result = world.companions.dismiss(world, owner);
        }
        system(session, result);
        pushState(session);
        pushRoster(session, world);
    }

    private static void tradeOpen(WorldSession session, World world, String body) {
        if (!session.companionPartyAddonEnabled()) {
            return;
        }
        String[] fields = body.split(";", -1);
        if (fields.length >= 2 && !fields[1].isBlank()) {
            try {
                int slot = Integer.parseInt(fields[1]) - 1;
                TradeHandler.openCompanionTrade(session, world, slot);
                return;
            } catch (NumberFormatException ignored) {
                return;
            }
        }
        TradeHandler.openCompanionTrade(session, world);
    }

    /** Outbound: {@code TradeUI;<companionMoney>;<freeBagSlots>}. */
    public static void pushTradeUi(WorldSession session, Player snap) {
        if (session == null || snap == null) {
            return;
        }
        send(session, "TradeUI;" + snap.money + ";" + TradeHandler.freeBagSlots(snap));
    }

    /** Outbound: {@code TradeDone;1} success or {@code TradeDone;0} cancel/fail. */
    public static void pushTradeDone(WorldSession session, boolean ok) {
        if (session == null) {
            return;
        }
        send(session, "TradeDone;" + (ok ? "1" : "0"));
    }

    /** Outbound: {@code Given;<bag>;<slot>;<count>}, the item of a {@code Give} has gone to the companion. */
    public static void pushGiven(WorldSession session, int bag, int slot, int count) {
        send(session, "Given;" + bag + ";" + slot + ";" + count);
    }

    /** Outbound: {@code TradeSlot;<tradeSlot>;<entry>;<count>} — entry 0 clears the UI slot. */
    public static void pushTradeSlot(WorldSession session, int tradeSlot, int entry, int count) {
        if (session == null) {
            return;
        }
        send(session, "TradeSlot;" + tradeSlot + ";" + entry + ";" + count);
    }

    /** Inbound: {@code Give;<wireSlot>;<bag>;<slot>;<count>}, an item dropped on a companion; count 0 is the whole stack. */
    private static void give(WorldSession session, World world, String body) {
        Player owner = ownerOf(session);
        String[] fields = body.split(";", -1);
        if (!session.companionPartyAddonEnabled() || world == null || owner == null || fields.length != 5) {
            return;
        }
        try {
            Companion c = CompanionService.companionAt(owner, Integer.parseInt(fields[1]) - 1);
            if (c != null) {
                CompanionGift.drop(session, world, c, Integer.parseInt(fields[2]), Integer.parseInt(fields[3]),
                        Integer.parseInt(fields[4]));
            }
        } catch (NumberFormatException ignored) {
            // malformed addon payload
        }
    }

    private static void giveItem(WorldSession session, String body) {
        String[] fields = body.split(";", -1);
        if (fields.length != 4) {
            return;
        }
        try {
            int bag = Integer.parseInt(fields[1]);
            int slot = Integer.parseInt(fields[2]);
            int tradeSlot = Integer.parseInt(fields[3]);
            TradeHandler.setOwnerTradeItem(session, bag, slot, tradeSlot);
        } catch (NumberFormatException ignored) {
            // malformed addon payload
        }
    }

    private static void giveClear(WorldSession session, String body) {
        String[] fields = body.split(";", -1);
        if (fields.length != 2) {
            return;
        }
        try {
            TradeHandler.clearOwnerTradeItem(session, Integer.parseInt(fields[1]));
        } catch (NumberFormatException ignored) {
            // malformed addon payload
        }
    }

    private static void giveGold(WorldSession session, String body) {
        String[] fields = body.split(";", -1);
        if (fields.length != 2) {
            return;
        }
        try {
            TradeHandler.setOwnerTradeGold(session, Integer.parseInt(fields[1]));
        } catch (NumberFormatException ignored) {
            // malformed addon payload
        }
    }

    private static void tradeAccept(WorldSession session, World world) {
        TradeHandler.acceptTrade(session, world, new WowBuffer(0));
    }

    private static void tradeOffer(WorldSession session, String body) {
        if (!session.companionPartyAddonEnabled()) {
            return;
        }
        String[] fields = body.split(";", -1);
        if (fields.length != 4) {
            return;
        }
        try {
            int bag = Integer.parseInt(fields[1]);
            int slot = Integer.parseInt(fields[2]);
            int tradeSlot = Integer.parseInt(fields[3]);
            TradeHandler.setCompanionTradeItem(session, bag, slot, tradeSlot);
        } catch (NumberFormatException ignored) {
            // malformed addon payload
        }
    }

    private static void tradeGold(WorldSession session, String body) {
        if (!session.companionPartyAddonEnabled()) {
            return;
        }
        String[] fields = body.split(";", -1);
        if (fields.length != 2) {
            return;
        }
        try {
            TradeHandler.setCompanionTradeGold(session, Integer.parseInt(fields[1]));
        } catch (NumberFormatException ignored) {
            // malformed addon payload
        }
    }

    private static void tradeClear(WorldSession session, String body) {
        if (!session.companionPartyAddonEnabled()) {
            return;
        }
        String[] fields = body.split(";", -1);
        if (fields.length != 2) {
            return;
        }
        try {
            TradeHandler.clearCompanionTradeItem(session, Integer.parseInt(fields[1]));
        } catch (NumberFormatException ignored) {
            // malformed addon payload
        }
    }

    /**
     * Outbound per slot (1-based): {@code State;<slot>;0} or
     * {@code State;<slot>;1;<name>;10× action,type;<commandState>;<reactState>;<race>;<gender>}.
     * Command and react match {@code SMSG_PET_SPELLS} (Stay 0, Follow 1, Attack 2;
     * Passive 0, Defensive 1, Aggressive 2). Active slots also get {@link #pushVitals}.
     */
    public static void pushState(WorldSession session) {
        if (session == null || !session.companionPartyAddonEnabled()) {
            return;
        }
        Player owner = session.player();
        if (owner == null) {
            return;
        }
        int max = CompanionService.maxSlots(owner);
        // An AddOn from before the raid knows four places and passes this by.
        send(session, "Slots;" + max + ';' + (owner.companionRaid ? 1 : 0));
        for (int i = 0; i < CompanionService.MAX_SLOTS; i++) {
            Companion c = CompanionService.companionAt(owner, i);
            int wireSlot = i + 1;
            if (c == null || c.pet() == null) {
                send(session, "State;" + wireSlot + ";0");
                continue;
            }
            StringBuilder body = new StringBuilder("State;").append(wireSlot).append(";1;")
                    .append(c.pet().name);
            for (int packed : c.pet().actionBar) {
                body.append(';').append(packed & 0xFFFFFF)
                        .append(',').append((packed >>> 24) & 0xFF);
            }
            body.append(';').append(c.pet().commandState)
                    .append(';').append(c.pet().reactState);
            Player snap = c.snapshot();
            int race = snap == null ? 1 : snap.race;
            int gender = snap == null ? 0 : snap.gender;
            body.append(';').append(race).append(';').append(gender);
            send(session, body.toString());
            pushVitalsFor(session, c, wireSlot, null);
        }
        // The stock pet bar and pet frame are for the own pet; without one the AddOn keeps them hidden.
        send(session, "OwnPet;" + (CompanionService.ownPetOut(owner) ? 1 : 0));
    }

    /**
     * Outbound: {@code Vitals;<slot>;hp;maxHp;mana;maxMana;rage;maxRage;focus;maxFocus;level;xp;nextXp}.
     * Called from {@link #pushState} for each active companion. Threat requires {@link #pushVitals(WorldSession, World)}.
     */
    public static void pushVitals(WorldSession session) {
        pushVitals(session, null);
    }

    /** Vitals plus {@code Threat;<slot>;<pct>;<status>} when {@code world} is non-null. */
    public static void pushVitals(WorldSession session, World world) {
        if (session == null || !session.companionPartyAddonEnabled()) {
            return;
        }
        Player owner = session.player();
        if (owner == null) {
            return;
        }
        int max = CompanionService.maxSlots(owner);
        for (int i = 0; i < max; i++) {
            Companion c = CompanionService.companionAt(owner, i);
            if (c == null || c.pet() == null) {
                continue;
            }
            pushVitalsFor(session, c, i + 1, world);
        }
    }

    private static void pushVitalsFor(WorldSession session, Companion c, int wireSlot, World world) {
        Unit src = c.worldBody();
        if (src == null) {
            src = c.snapshot();
        }
        if (src == null) {
            return;
        }
        Player snap = c.snapshot();
        int hp = Math.max(0, src.health());
        int maxHp = src.getInt(UpdateFields.UNIT_FIELD_MAXHEALTH);
        if (maxHp <= 0) {
            maxHp = Math.max(hp, 1);
        }
        int mana = Math.max(0, src.getInt(UpdateFields.UNIT_FIELD_POWER1));
        int maxMana = Math.max(0, src.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1));
        int rage = Math.max(0, src.getInt(UpdateFields.UNIT_FIELD_POWER2));
        int maxRage = Math.max(0, src.getInt(UpdateFields.UNIT_FIELD_MAXPOWER2));
        // Prefer snapshot rage/energy when the Creature body has not been seeded yet.
        if (maxRage <= 0 && snap != null) {
            maxRage = Math.max(0, snap.getInt(UpdateFields.UNIT_FIELD_MAXPOWER2));
            rage = Math.max(0, snap.getInt(UpdateFields.UNIT_FIELD_POWER2));
        }
        // Match HeroPowerBars / client display: stored rage is tenths (max 1000 → 100).
        rage = rage / 10;
        maxRage = maxRage / 10;
        int focus = Math.max(0, src.getInt(UpdateFields.UNIT_FIELD_POWER3));
        int maxFocus = Math.max(0, src.getInt(UpdateFields.UNIT_FIELD_MAXPOWER3));
        // Player alts use energy (POWER4), not hunter-pet focus — map into the focus vitals slot.
        if (maxFocus <= 0) {
            int maxEnergy = src.getInt(UpdateFields.UNIT_FIELD_MAXPOWER4);
            int energy = src.getInt(UpdateFields.UNIT_FIELD_POWER4);
            if (maxEnergy <= 0 && snap != null) {
                maxEnergy = snap.getInt(UpdateFields.UNIT_FIELD_MAXPOWER4);
                energy = snap.getInt(UpdateFields.UNIT_FIELD_POWER4);
            }
            if (maxEnergy > 0) {
                maxFocus = maxEnergy;
                focus = Math.max(0, energy);
            }
        }
        int level = snap != null ? snap.level : 0;
        int xp = snap != null ? Math.max(0, snap.experience.xp) : 0;
        int nextXp = snap != null ? Math.max(0, snap.getInt(UpdateFields.PLAYER_NEXT_LEVEL_XP)) : 0;
        send(session, "Vitals;" + wireSlot + ';'
                + hp + ';' + maxHp + ';'
                + mana + ';' + maxMana + ';'
                + rage + ';' + maxRage + ';'
                + focus + ';' + maxFocus + ';'
                + level + ';' + xp + ';' + nextXp);
        pushRole(session, wireSlot, c.role());
        pushThreatFor(session, c, wireSlot, world);
    }

    /**
     * Outbound: {@code Threat;<slot>;<pct>;<status>}.
     * pct = floor(100 * bodyThreat / highestThreat); status 3 tanking / 2 ≥90 / 1 ≥50 / 0 else.
     */
    static void pushThreatFor(WorldSession session, Companion c, int wireSlot, World world) {
        if (session == null || c == null) {
            return;
        }
        int pct = 0;
        int status = 0;
        Creature body = c.worldBody();
        if (world != null && body != null) {
            long preyGuid = body.victim != 0 ? body.victim : body.getGuid(UpdateFields.UNIT_FIELD_TARGET);
            if (preyGuid == 0 && c.pet() != null) {
                preyGuid = c.pet().victim;
            }
            if (preyGuid != 0) {
                Player owner = session.player();
                int instanceId = owner != null ? owner.instanceId : 0;
                GameMap map = world.map(body.mapId, instanceId);
                Creature prey = map != null ? map.creatures.get(preyGuid) : null;
                if (prey != null && prey.alive()) {
                    ThreatManager tm = prey.threatManager;
                    float mine = tm.threatOf(body);
                    float top = tm.highestThreat();
                    if (top > 0f && mine > 0f) {
                        pct = Math.min(100, (int) Math.floor(100.0 * mine / top));
                    }
                    long highest = tm.highestGuid();
                    if (highest == body.guid) {
                        status = 3;
                        pct = Math.max(pct, 100);
                    } else if (pct >= 90) {
                        status = 2;
                    } else if (pct >= 50) {
                        status = 1;
                    }
                }
            }
        }
        send(session, "Threat;" + wireSlot + ';' + pct + ';' + status);
    }

    /** Outbound roster: {@code Roster;n;name,race,class,gender,level;...}. */
    public static void pushRoster(WorldSession session, World world) {
        if (session == null || !session.companionPartyAddonEnabled() || world == null) {
            return;
        }
        Player owner = session.player();
        if (owner == null) {
            return;
        }
        List<CompanionService.SummonableAlt> alts = world.companions.listSummonable(world, owner);
        StringBuilder body = new StringBuilder("Roster;").append(alts.size());
        for (CompanionService.SummonableAlt alt : alts) {
            body.append(';').append(alt.name()).append(',')
                    .append(alt.race()).append(',')
                    .append(alt.clazz()).append(',')
                    .append(alt.gender()).append(',')
                    .append(alt.level());
        }
        send(session, body.toString());
    }

    /**
     * {@code Action;<companionSlot>;<barSlot>;<targetGuid>} (1-based companion + bar)
     * or legacy {@code Action;<barSlot>;<targetGuid>} (companion slot 1).
     */
    private static void action(WorldSession session, World world, String body) {
        Player owner = session.player();
        if (!session.companionPartyAddonEnabled() || owner == null) {
            return;
        }
        String[] fields = body.split(";", -1);
        int companionSlot;
        int barSlot;
        long target;
        try {
            if (fields.length == 4) {
                companionSlot = Integer.parseInt(fields[1]) - 1;
                barSlot = Integer.parseInt(fields[2]);
                target = parseGuid(fields[3]);
            } else if (fields.length == 3) {
                companionSlot = 0;
                barSlot = Integer.parseInt(fields[1]);
                target = parseGuid(fields[2]);
            } else {
                return;
            }
        } catch (NumberFormatException e) {
            return;
        }
        Companion c = CompanionService.companionAt(owner, companionSlot);
        if (c == null || c.pet() == null) {
            return;
        }
        if (barSlot < 1 || barSlot > c.pet().actionBar.length) {
            return;
        }
        int packed = c.pet().actionBar[barSlot - 1];
        WowBuffer packet = new WowBuffer(20);
        packet.putU64(c.pet().guid);
        packet.putU32(packed);
        packet.putU64(target);
        PetHandler.action(session, world, packet);
        pushState(session);
    }

    /**
     * {@code Autocast;<companionSlot>;<barSlot>} or legacy {@code Autocast;<barSlot>}.
     */
    private static void autocast(WorldSession session, World world, String body) {
        Player owner = session.player();
        if (!session.companionPartyAddonEnabled() || owner == null) {
            return;
        }
        String[] fields = body.split(";", -1);
        int companionSlot;
        int barSlot;
        try {
            if (fields.length == 3) {
                companionSlot = Integer.parseInt(fields[1]) - 1;
                barSlot = Integer.parseInt(fields[2]);
            } else if (fields.length == 2) {
                companionSlot = 0;
                barSlot = Integer.parseInt(fields[1]);
            } else {
                return;
            }
        } catch (NumberFormatException e) {
            return;
        }
        Companion c = CompanionService.companionAt(owner, companionSlot);
        if (c == null || c.pet() == null) {
            return;
        }
        if (barSlot < 1 || barSlot > c.pet().actionBar.length) {
            return;
        }
        int packed = c.pet().actionBar[barSlot - 1];
        int act = (packed >>> 24) & 0xFF;
        int spellId = packed & 0xFFFFFF;
        if (spellId == 0 || (act != PetHandler.ACT_ENABLED && act != PetHandler.ACT_DISABLED)) {
            return;
        }
        WowBuffer packet = new WowBuffer(13);
        packet.putU64(c.pet().guid);
        packet.putU32(spellId);
        packet.putU8(act == PetHandler.ACT_DISABLED ? 1 : 0);
        PetHandler.spellAutocast(session, packet);
        world.companions.onPetBarChanged(owner);
        pushState(session);
    }

    private static long parseGuid(String value) {
        if (value.startsWith("0x") || value.startsWith("0X")) {
            return Long.parseUnsignedLong(value.substring(2), 16);
        }
        return Long.parseUnsignedLong(value);
    }

    /** After a loading-screen swap, the stock client keeps the character-screen name and bar icons. */
    static void pushPlayed(WorldSession session) {
        if (session == null || session.player() == null || session.player().name == null) {
            return;
        }
        send(session, "Played;" + session.player().name);
    }

    static void system(WorldSession session, String msg) {
        if (session == null || msg == null || msg.isEmpty()) {
            return;
        }
        session.send(Opcodes.SMSG_MESSAGECHAT,
                ChatHandler.chatPacket(CHAT_MSG_SYSTEM, 0, 0, 0, msg, 0));
    }

    /**
     * Outbound: {@code GroupQuest;<quest>;<done 0 or 1>;<have>;<item name>...}, or {@code GroupQuest;<quest>;} when only the
     * bags of the player count again. The name comes last, as it is the only field with text.
     */
    static void pushGroupQuest(WorldSession session, int questId, String line) {
        send(session, "GroupQuest;" + questId + ";" + line);
    }

    private static void send(WorldSession session, String body) {
        Player player = session.player();
        if (player == null) {
            return;
        }
        String message = PREFIX + "\t" + body;
        session.send(Opcodes.SMSG_MESSAGECHAT,
                ChatHandler.chatPacket(CHAT_MSG_WHISPER, LANG_ADDON,
                        player.guid, player.guid, message, 0));
    }
}
