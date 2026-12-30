package org.tbc.world.companion;

import org.tbc.common.WowBuffer;
import org.tbc.world.CrossFaction;
import org.tbc.world.companion.role.CompanionRole;
import org.tbc.world.combat.AutoShot;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.content.CorpseSkin;
import org.tbc.world.content.CreateSecondaries;
import org.tbc.world.content.SpellChainNode;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.persist.CompanionPartyPersist;
import org.tbc.world.persist.CompanionPartyPersist.PartySeat;
import org.tbc.world.session.PetHandler;
import org.tbc.world.session.TradeHandler;
import org.tbc.world.session.WorldSession;
import org.tbc.world.world.StockPets;
import org.tbc.world.world.World;
import org.tbc.world.training.FreeEquipment;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * The companions of all players: who may be summoned, putting them on the map and taking them off, their seat and
 * role, and saving the party. The packets of the pet bar and the add-on come in elsewhere and end here.
 *
 * <p>Changes when: the rules for summoning, dismissing or keeping companions change. How one behaves is in
 * {@link CompanionBehavior}.
 * <p>Works with: {@link Companion} (what it makes), {@link CompanionPartyAddon} (tells the client),
 * {@link PetHandlerBar} (the first bar), {@link CompanionSheet} (prepares the stats), {@link CompanionConfig} (whether
 * and how many).
 */
public final class CompanionService {
    /** Compact roster row for CompanionPartyBar (name + portrait fields). */
    public record SummonableAlt(String name, int race, int clazz, int gender, int level) {
    }

    public static final String ERR_DISABLED = "Companions are disabled.";
    public static final String ERR_USAGE =
            "Usage: .companion summon <Name> | .companion dismiss | .companion trade | .companion role <slot> <tank|healer|dps> | .companion raid <on|off>";
    public static final String ERR_ROLE = "Usage: .companion role <slot> <tank|healer|dps>";
    public static final String OK_ROLE = "Companion role set.";
    public static final String ERR_NOT_FOUND = "Character not found on this account.";
    public static final String ERR_SELF = "You cannot summon your current character.";
    public static final String ERR_ONLINE = "That character is online.";
    public static final String ERR_ALREADY = "You already have the maximum number of companions.";
    public static final String ERR_DUPLICATE = "That companion is already summoned.";
    public static final String ERR_DEAD = "That character is dead.";
    public static final String ERR_NONE = "You have no companion.";
    public static final String ERR_BAD_SLOT = "Invalid companion slot.";
    public static final String OK_SUMMON = "Companion summoned.";
    public static final String OK_DISMISS = "Companion dismissed.";
    public static final String OK_PARTY_SAVED = "Party saved.";
    public static final String ERR_NO_PARTY = "No saved party.";
    public static final String ERR_PARTY_OUT = "Party is already out.";
    public static final String ERR_PARTY_EMPTY = "No companions to save.";
    public static final String OK_RAID = "Raid formed: up to nine companions can come along.";
    public static final String OK_RAID_END = "The raid is over: up to four companions can stay.";
    public static final String ERR_RAID_GROUP = "In a group with other players each brings up to four companions.";
    public static final String OK_TRADE = "Trading with companion.";
    public static final String ERR_TRADE = "Cannot open companion trade.";

    /** Ephemeral creature_template entry base — name resolved via QueryHandler companion path. */
    public static final int COMPANION_ENTRY_BASE = 2_100_000;
    /**
     * Yards from owner to follow slot — CMaNGOS {@code PET_FOLLOW_DIST} (MotionMaster.h).
     * Trailing bias + 2.5 yd put companions off-screen when the player ran.
     */
    public static final float FOLLOW_DIST = 1.0f;
    /**
     * Radians left of owner facing — CMaNGOS {@code PET_FOLLOW_ANGLE} (π/2 flank).
     * Slot 0.
     */
    public static final float FOLLOW_ANGLE = (float) (Math.PI / 2.0);
    /** Radians right of owner facing (mirror of {@link #FOLLOW_ANGLE}). Slot 1. */
    public static final float FOLLOW_ANGLE_RIGHT = -FOLLOW_ANGLE;
    /**
     * Radians the flank is swung toward the rear. At π/4 the slot distance is the
     * hypotenuse of an equal back and side offset, viewed from above.
     */
    public static final float FOLLOW_V_ANGLE = (float) (Math.PI / 4.0);
    /**
     * Minimum center distance between two companion follow slots.
     * Just under the inner-pair chord so {@code separateFollowSlot} leaves the V in place.
     */
    public static final float FOLLOW_MIN_SEPARATION =
            2f * FOLLOW_DIST * (float) Math.cos(FOLLOW_V_ANGLE) - 0.01f;
    /** Companions in the party of the player (two on each flank). */
    public static final int PARTY_SLOTS = 4;
    /** Every other character of a full account, in a raid of ten. */
    public static final int MAX_SLOTS = 9;
    /** Unit.h SHEATH_STATE_MELEE — CMaNGOS Pet::SetSheath so the client draws the weapon. */
    private static final int SHEATH_STATE_MELEE = 1;

    /** ActionButtonType ACTION_BUTTON_SPELL = 0. */
    private static final int ACTION_SPELL = 0;
    /**
     * Spell 6603 (Attack). Melee is driven by COMMAND_ATTACK on the pet bar, so the companion
     * never lists it as a spell (CMaNGOS pets never learn it; IsAutocastable is false).
     */
    public static final int MELEE_ATTACK_SPELL = 6603;
    /**
     * Spell 10679 (Summon White Kitten) — SummonProperties Title = UNITNAME_SUMMON_TITLE_COMPANION
     * so the 8606 client paints "{owner}'s Companion" instead of "{owner}'s Minion".
     */
    public static final int COMPANION_TITLE_SPELL = 10679;

    private final CompanionBars bars = new CompanionBars();
    /** Per-alt companion role (source guid-low → role). */
    private final Map<Long, CompanionRole> savedRoles = new HashMap<>();
    /** Account id → saved party. Slot -1 is the character who was being played. */
    private final Map<Integer, List<PartySeat>> savedParties = new HashMap<>();

    public String handleCommand(World world, Player owner, String[] parts) {
        if (!CompanionConfig.get().enabled()) {
            return ERR_DISABLED;
        }
        if (parts.length < 2) {
            return ERR_USAGE;
        }
        String sub = parts[1].toLowerCase();
        if ("summon".equals(sub)) {
            if (parts.length < 3) {
                return ERR_USAGE;
            }
            return summon(world, owner, parts[2]);
        }
        if ("dismiss".equals(sub)) {
            return dismiss(world, owner);
        }
        if ("trade".equals(sub)) {
            return openTrade(world, owner);
        }
        if ("role".equals(sub)) {
            if (parts.length < 4) {
                return ERR_ROLE;
            }
            int slot;
            try {
                slot = Integer.parseInt(parts[2]);
            } catch (NumberFormatException e) {
                return ERR_ROLE;
            }
            return setRole(owner, slot, CompanionRole.parse(parts[3]));
        }
        if ("raid".equals(sub)) {
            return setRaid(world, owner, parts.length < 3 ? !owner.companionRaid : "on".equalsIgnoreCase(parts[2]));
        }
        return ERR_USAGE;
    }

    /**
     * Set party role for the companion in {@code slot} (0-based) and persist for that alt.
     */
    public String setRole(Player owner, int slot, CompanionRole role) {
        if (!CompanionConfig.get().enabled()) {
            return ERR_DISABLED;
        }
        Companion c = companionAt(owner, slot);
        if (c == null) {
            return ERR_NONE;
        }
        CompanionRole r = role == null ? CompanionRole.DPS : role;
        c.setRole(r);
        savedRoles.put(c.sourceGuid(), r);
        if (owner != null && owner.session != null) {
            CompanionPartyAddon.pushVitals(owner.session);
            CompanionPartyAddon.pushState(owner.session);
        }
        return OK_ROLE;
    }

    public CompanionRole savedRole(long sourceGuid) {
        return savedRoles.getOrDefault(sourceGuid, CompanionRole.DPS);
    }

    /** Open addon deposit session with the companion snapshot (TP-COMP-010). Slot 0 default. */
    public String openTrade(World world, Player owner) {
        return openTrade(world, owner, 0);
    }

    /** Open deposit with the companion in {@code slot} (0-based). */
    public String openTrade(World world, Player owner, int slot) {
        if (!CompanionConfig.get().enabled()) {
            return ERR_DISABLED;
        }
        if (owner == null || companionAt(owner, slot) == null) {
            return ERR_NONE;
        }
        if (owner.session == null) {
            return ERR_TRADE;
        }
        String msg = TradeHandler.openCompanionTrade(owner.session, world, slot);
        if (msg != null && msg.startsWith("Trading")) {
            return OK_TRADE;
        }
        return msg == null || msg.isEmpty() ? ERR_TRADE : msg;
    }

    /**
     * Same-account alts the owner may summon (not self, not online, not dead/ghost, not already out).
     * Empty when companions are disabled or owner is null.
     */
    public List<SummonableAlt> listSummonable(World world, Player owner) {
        List<SummonableAlt> out = new ArrayList<>();
        if (!CompanionConfig.get().enabled() || world == null || owner == null) {
            return out;
        }
        for (Player listed : world.characters.enumAccount(owner.accountId, world.objectMgr)) {
            if (listed == null || listed.name == null || listed.name.isBlank()) {
                continue;
            }
            if (Guid.low(listed.guid) == Guid.low(owner.guid)) {
                continue;
            }
            if (world.maps.playerByName(listed.name) != null || listed.online) {
                continue;
            }
            if (listed.ghost || !listed.alive()) {
                continue;
            }
            if (slotOfSource(owner, listed.guid) >= 0) {
                continue;
            }
            out.add(new SummonableAlt(listed.name, listed.race, listed.clazz, listed.gender, listed.level));
        }
        return out;
    }

    /** Summon into the first free slot (0 then 1). */
    public String summon(World world, Player owner, String name) {
        int slot = nextFreeSlot(owner);
        if (slot < 0) {
            return CompanionConfig.get().enabled() ? ERR_ALREADY : ERR_DISABLED;
        }
        return summon(world, owner, name, slot);
    }

    /**
     * Summon into a specific 0-based slot. Slot must be empty.
     */
    public String summon(World world, Player owner, String name, int slot) {
        if (!CompanionConfig.get().enabled()) {
            return ERR_DISABLED;
        }
        if (owner == null || name == null || name.isBlank()) {
            return ERR_USAGE;
        }
        if (slot < 0 || slot >= maxSlots(owner)) {
            return ERR_BAD_SLOT;
        }
        if (companionAt(owner, slot) != null) {
            return ERR_ALREADY;
        }
        if (companionCount(owner) >= maxSlots(owner)) {
            return ERR_ALREADY;
        }
        Player listed = findAccountCharacter(world, owner.accountId, name);
        if (listed == null) {
            return ERR_NOT_FOUND;
        }
        if (Guid.low(listed.guid) == Guid.low(owner.guid)) {
            return ERR_SELF;
        }
        if (world.maps.playerByName(listed.name) != null || listed.online) {
            return ERR_ONLINE;
        }
        if (slotOfSource(owner, listed.guid) >= 0) {
            return ERR_DUPLICATE;
        }
        Player snap = world.characters.load(owner.accountId, listed.guid, world.objectMgr);
        if (snap == null) {
            return ERR_NOT_FOUND;
        }
        if (snap.ghost || !snap.alive()) {
            return ERR_DEAD;
        }
        if (!world.characters.refreshCompanionAbilities(snap)) {
            return ERR_NOT_FOUND; // without its spells, its next save would wipe them
        }
        if (FreeEquipment.applies(snap)) {
            // What it never learned to wear counts for less.
            world.spells.rules.proficiencies.login(snap);
            world.objectMgr.applyEquippedMelee(snap);
        }
        if (org.tbc.world.HunterBeastControl.grantIfHunter(snap) > 0) {
            world.characters.save(snap);
        }
        if (snap.clazz == Player.CLASS_HUNTER) {
            AutoShot.equipCarriedAmmo(world, snap);
            world.characters.save(snap);
        }
        snap.session = null;
        CompanionSheet.prepare(world, snap);
        Pet pet = buildPet(snap, world.objectMgr);
        bars.restore(snap.guid, pet);
        Companion companion = new Companion(snap.guid, snap, pet);
        companion.setRole(savedRoles.getOrDefault(snap.guid, CompanionRole.DPS));
        Creature body = spawnWorldBody(world, owner, snap, pet, slot);
        companion.setWorldBody(body);
        pet.bindBody(body);
        snap.rememberSelfSave(world.characters::save);
        CompanionAuraMirror.replay(world, body, snap);
        CompanionAuraMirror.watch(body, snap);
        StockPets.letGo(world, owner);
        setCompanionAt(owner, slot, companion);
        relinkStockPet(owner);
        revealBody(world, owner, body);
        if (owner.pet != null && owner.pet.guid == pet.guid) {
            sendBar(owner);
        }
        CompanionPartyAddon.pushState(owner.session);
        CompanionPartyAddon.pushRoster(owner.session, world);
        owner.rememberCompanionSave(world.characters::save);
        world.content.copyOwnerQuests(owner, world::nextItemGuid, (op, bytes) -> {
            if (owner.session != null) {
                owner.session.send(op, bytes);
            }
        }, world.characters::save);
        return OK_SUMMON;
    }

    /**
     * The played character becomes the center of the V. Each companion's lineup is rewritten
     * to that slot's flank, even when Play had left the old order in place.
     */
    public static void recenter(Player owner) {
        if (owner == null) {
            return;
        }
        owner.lineupIndex = 0;
        owner.lineupSet = true;
        if (owner.companions == null) {
            return;
        }
        for (int slot = 0; slot < owner.companions.length; slot++) {
            Companion c = owner.companions[slot];
            if (c == null || c.snapshot() == null) {
                continue;
            }
            c.snapshot().lineupIndex = flankSteps(slot);
            c.snapshot().lineupSet = true;
            owner.saveCompanionProgress(c.snapshot());
        }
        owner.saveSelf();
    }

    /**
     * Drop every companion's prey and follow. They do not resume the owner's current victim
     * until that victim changes.
     */
    public static void stopAttacking(World world, Player owner) {
        if (world == null || owner == null || owner.companions == null) {
            return;
        }
        long held = owner.foeGuid();
        for (Companion c : owner.companions) {
            if (c == null || c.pet() == null) {
                continue;
            }
            Pet pet = c.pet();
            Creature body = c.worldBody();
            long prey = body != null && body.victim != 0 ? body.victim : pet.victim;
            pet.holdAssistGuid = held;
            pet.commandState = PetHandler.COMMAND_FOLLOW;
            pet.retreating = false;
            pet.victim = 0;
            pet.assistVictim = 0;
            if (body != null) {
                acting(owner, c, () -> CompanionRetreat.leaveCombat(world, owner, body, prey));
            }
        }
    }

    /** {@code act} is about this companion: meanwhile {@code owner.pet} and {@code owner.companion} are its own. */
    public static void acting(Player owner, Companion c, Runnable act) {
        Pet bar = owner.pet;
        Pet waiting = owner.waitingPet;
        Companion first = owner.companion;
        Pet own = owner.ownPet();
        owner.pet = c.pet();
        owner.companion = c;
        owner.waitingPet = own;
        try {
            act.run();
        } finally {
            if (owner.pet == c.pet() && owner.waitingPet == own) {
                owner.pet = bar;
                owner.waitingPet = waiting;
                owner.companion = owner.companions[0] != null ? owner.companions[0] : first;
            } else {
                // The own pet or the companion left on the way.
                relinkStockPet(owner);
            }
        }
    }

    /** After each step: the own pet has the bar as long as it is out, and else the first companion. */
    public static void settle(Player owner) {
        if (owner == null || companionCount(owner) == 0 || owner.pet != null && owner.pet.enslaved) {
            return;
        }
        if (ownPetOut(owner) == owner.petIsCompanion()) {
            relinkStockPet(owner);
        } else if (ownPetOut(owner) != owner.ownPetTold) {
            CompanionPartyAddon.pushState(owner.session);
        }
        owner.ownPetTold = ownPetOut(owner);
    }

    /** {@code c} is after the own pet of {@code owner} or after one of the companions. */
    public static boolean fightsPetOf(Player owner, Creature c) {
        return pets(owner).anyMatch(pet -> pet.guid != 0
                && (c.victim == pet.guid || c.threatManager.threatOf(pet.guid) > 0f));
    }

    /** One of the companions still has a victim. */
    public static boolean companionHasVictim(Player owner) {
        Pet own = owner.controlledPet();
        return pets(owner).anyMatch(pet -> pet != own && pet.victim != 0);
    }

    private static Stream<Pet> pets(Player owner) {
        return Stream.concat(Stream.ofNullable(owner.pet),
                Stream.concat(Stream.ofNullable(owner.controlledPet()),
                        Arrays.stream(owner.companions).filter(c -> c != null && c.pet() != null).map(Companion::pet)));
    }

    static boolean ownPetOut(Player owner) {
        Pet own = owner.controlledPet();
        return own != null && own.summoned;
    }

    /**
     * Remember the played character and each companion who is out.
     * Slot -1 is the center; companion slots keep their flank.
     */
    public String saveParty(World world, Player owner) {
        if (!CompanionConfig.get().enabled()) {
            return ERR_DISABLED;
        }
        if (owner == null || owner.name == null || owner.name.isBlank()) {
            return ERR_USAGE;
        }
        if (companionCount(owner) == 0) {
            return ERR_PARTY_EMPTY;
        }
        List<PartySeat> seats = new ArrayList<>();
        seats.add(new PartySeat(-1, owner.name, savedRole(owner.guid).name()));
        for (int slot = 0; slot < owner.companions.length; slot++) {
            Companion c = owner.companions[slot];
            if (c == null || c.snapshot() == null || c.snapshot().name == null) {
                continue;
            }
            seats.add(new PartySeat(slot, c.snapshot().name, c.role().name()));
        }
        savedParties.put(owner.accountId, seats);
        CompanionPartyPersist.write(world == null ? null : world.charsDb, owner.accountId, seats);
        return OK_PARTY_SAVED;
    }

    /**
     * Summon the saved party except the character being played.
     * Saved slots are kept when free. The saved center takes the first free slot.
     */
    public String summonParty(World world, Player owner) {
        if (!CompanionConfig.get().enabled()) {
            return ERR_DISABLED;
        }
        if (owner == null) {
            return ERR_USAGE;
        }
        List<PartySeat> seats = savedParty(world, owner.accountId);
        if (seats == null || seats.isEmpty()) {
            return ERR_NO_PARTY;
        }
        rememberSavedRoles(world, owner, seats);
        List<PartySeat> order = new ArrayList<>();
        PartySeat center = null;
        for (PartySeat seat : seats) {
            if (seat == null || seat.name() == null || seat.name().isBlank()) {
                continue;
            }
            if (seat.slot() < 0) {
                center = seat;
            } else {
                order.add(seat);
            }
        }
        if (center != null) {
            order.add(center);
        }
        if (owner.group == null && order.stream().anyMatch(seat -> seat.slot() >= PARTY_SLOTS)) {
            owner.companionRaid = true;
        }
        List<String> summoned = new ArrayList<>();
        for (PartySeat seat : order) {
            if (seat.name().equalsIgnoreCase(owner.name) || namedOut(owner, seat.name())) {
                continue;
            }
            int slot = seat.slot();
            if (slot < 0 || companionAt(owner, slot) != null) {
                slot = nextFreeSlot(owner);
            }
            if (slot < 0) {
                break;
            }
            if (OK_SUMMON.equals(summon(world, owner, seat.name(), slot))) {
                summoned.add(seat.name());
            }
        }
        if (summoned.isEmpty()) {
            return ERR_PARTY_OUT;
        }
        return "Summoned " + String.join(", ", summoned) + ".";
    }

    private List<PartySeat> savedParty(World world, int accountId) {
        List<PartySeat> seats = savedParties.get(accountId);
        if (seats != null || world == null) {
            return seats;
        }
        seats = CompanionPartyPersist.load(world.charsDb, accountId);
        if (seats != null) {
            savedParties.put(accountId, seats);
        }
        return seats;
    }

    /** Put saved tank / healer / DPS back on each alt before summonParty brings them out. */
    private void rememberSavedRoles(World world, Player owner, List<PartySeat> seats) {
        if (world == null || owner == null || seats == null) {
            return;
        }
        for (PartySeat seat : seats) {
            if (seat == null || seat.name() == null || seat.name().isBlank()) {
                continue;
            }
            Player listed = findAccountCharacter(world, owner.accountId, seat.name());
            if (listed == null) {
                continue;
            }
            savedRoles.put(listed.guid, CompanionRole.parse(seat.role()));
        }
    }

    private static boolean namedOut(Player owner, String name) {
        if (owner.companions == null || name == null) {
            return false;
        }
        for (Companion c : owner.companions) {
            if (c != null && c.snapshot() != null && name.equalsIgnoreCase(c.snapshot().name)) {
                return true;
            }
        }
        return false;
    }

    /** Dismiss every active companion (GM / stock dismiss-all). */
    public String dismiss(World world, Player owner) {
        if (!CompanionConfig.get().enabled()) {
            return ERR_DISABLED;
        }
        if (owner == null || companionCount(owner) == 0) {
            return ERR_NONE;
        }
        for (int slot = MAX_SLOTS - 1; slot >= 0; slot--) {
            if (companionAt(owner, slot) != null) {
                saveAndClearSlot(world, owner, slot);
            }
        }
        CompanionPartyAddon.pushRoster(owner.session, world);
        return OK_DISMISS;
    }

    /** Dismiss one 0-based slot. */
    public String dismiss(World world, Player owner, int slot) {
        if (!CompanionConfig.get().enabled()) {
            return ERR_DISABLED;
        }
        if (owner == null || slot < 0 || slot >= MAX_SLOTS) {
            return ERR_BAD_SLOT;
        }
        if (companionAt(owner, slot) == null) {
            return ERR_NONE;
        }
        saveAndClearSlot(world, owner, slot);
        CompanionPartyAddon.pushRoster(owner.session, world);
        return OK_DISMISS;
    }

    /** Logout / map transfer / death — clears whoever does not travel along ({@link CompanionTravel}). */
    public void desummonQuiet(World world, Player owner) {
        if (owner == null || companionCount(owner) == 0) {
            return;
        }
        for (int slot = MAX_SLOTS - 1; slot >= 0; slot--) {
            Companion c = companionAt(owner, slot);
            if (c != null && !c.leaving) {
                saveAndClearSlot(world, owner, slot);
            }
        }
    }

    public static int maxSlots(Player owner) {
        return owner != null && owner.companionRaid ? MAX_SLOTS
                : Math.min(PARTY_SLOTS, CompanionConfig.get().maxCompanions());
    }

    /** Custom, docs/features/companion-raid.md: a player alone may lead a raid of ten. Whoever has no place after it goes home. */
    public String setRaid(World world, Player owner, boolean on) {
        if (!CompanionConfig.get().enabled()) {
            return ERR_DISABLED;
        }
        if (on && owner.group != null) {
            return ERR_RAID_GROUP;
        }
        owner.companionRaid = on;
        for (int slot = MAX_SLOTS - 1; slot >= maxSlots(owner); slot--) {
            saveAndClearSlot(world, owner, slot);
        }
        CompanionPartyAddon.pushState(owner.session);
        CompanionPartyAddon.pushRoster(owner.session, world);
        return on ? OK_RAID : OK_RAID_END;
    }

    /** Other players join: the raid with companions makes place for a group of players. */
    public void joinedGroup(World world, Player owner) {
        if (owner.companionRaid) {
            setRaid(world, owner, false);
            CompanionPartyAddon.system(owner.session, ERR_RAID_GROUP);
        }
    }

    /** The companions from the fifth on are the second party of the raid. */
    public static boolean inSecondParty(Player owner, Unit unit) {
        for (int slot = PARTY_SLOTS; slot < MAX_SLOTS; slot++) {
            if (owner.companions[slot] != null && owner.companions[slot].worldBody() == unit) {
                return true;
            }
        }
        return false;
    }

    public static Companion companionAt(Player owner, int slot) {
        if (owner == null || owner.companions == null || slot < 0 || slot >= owner.companions.length) {
            return null;
        }
        return owner.companions[slot];
    }

    public static int companionCount(Player owner) {
        if (owner == null || owner.companions == null) {
            return 0;
        }
        int n = 0;
        for (Companion c : owner.companions) {
            if (c != null) {
                n++;
            }
        }
        return n;
    }

    public static int nextFreeSlot(Player owner) {
        if (owner == null) {
            return -1;
        }
        int max = maxSlots(owner);
        for (int i = 0; i < max && i < owner.companions.length; i++) {
            if (owner.companions[i] == null) {
                return i;
            }
        }
        return -1;
    }

    public static int slotOf(Player owner, Companion c) {
        if (owner == null || c == null || owner.companions == null) {
            return -1;
        }
        for (int i = 0; i < owner.companions.length; i++) {
            if (owner.companions[i] == c) {
                return i;
            }
        }
        return -1;
    }

    public static int slotOfSource(Player owner, long sourceGuid) {
        if (owner == null || owner.companions == null) {
            return -1;
        }
        for (int i = 0; i < owner.companions.length; i++) {
            Companion c = owner.companions[i];
            if (c != null && c.sourceGuid() == sourceGuid) {
                return i;
            }
        }
        return -1;
    }

    public static int slotOfPetGuid(Player owner, long petGuid) {
        if (owner == null || petGuid == 0 || owner.companions == null) {
            return -1;
        }
        for (int i = 0; i < owner.companions.length; i++) {
            Companion c = owner.companions[i];
            if (c != null && c.pet() != null && c.pet().guid == petGuid) {
                return i;
            }
        }
        return -1;
    }

    public static int slotOfBody(Player owner, Creature body) {
        if (owner == null || body == null || owner.companions == null) {
            return -1;
        }
        for (int i = 0; i < owner.companions.length; i++) {
            Companion c = owner.companions[i];
            if (c != null && c.worldBody() == body) {
                return i;
            }
        }
        return -1;
    }

    /** Companion whose pet GUID matches, or null. */
    public static Companion companionByPetGuid(Player owner, long petGuid) {
        int slot = slotOfPetGuid(owner, petGuid);
        return slot < 0 ? null : companionAt(owner, slot);
    }

    static void setCompanionAt(Player owner, int slot, Companion c) {
        if (owner == null || slot < 0 || slot >= owner.companions.length) {
            return;
        }
        owner.companions[slot] = c;
        owner.companion = owner.companions[0];
    }

    /**
     * Bind {@code owner.pet} / UNIT_FIELD_SUMMON to the own pet while it is out, else to slot 0 if filled, else to the
     * first occupied slot. A companion never counts as a pet under control, and it leaves UNIT_FIELD_SUMMON empty when a
     * dismissed beast has to be able to come.
     */
    public static void relinkStockPet(Player owner) {
        if (owner == null) {
            return;
        }
        Pet own = owner.ownPet();
        boolean out = own != null && own.summoned;
        Companion link = out ? null : companionAt(owner, 0);
        if (link == null && !out) {
            for (int i = 1; i < owner.companions.length; i++) {
                if (owner.companions[i] != null) {
                    link = owner.companions[i];
                    break;
                }
            }
        }
        owner.companion = owner.companions[0];
        if (link == null || link.pet() == null) {
            owner.pet = own;
            owner.waitingPet = null;
            if (out) {
                if (owner.getGuid(UpdateFields.UNIT_FIELD_SUMMON) != own.guid) {
                    owner.setGuid(UpdateFields.UNIT_FIELD_SUMMON, own.guid);
                    owner.setControllingPet(true);
                    sendSummonLink(owner);
                    sendBar(owner);
                }
                CompanionPartyAddon.pushState(owner.session);
                return;
            }
            owner.setGuid(UpdateFields.UNIT_FIELD_SUMMON, 0);
            owner.setControllingPet(false);
            sendSummonLink(owner);
            WorldSession s = owner.session;
            if (s != null) {
                WowBuffer hide = new WowBuffer(8);
                hide.putU64(0);
                s.send(Opcodes.SMSG_PET_SPELLS, hide.array());
            }
            CompanionPartyAddon.pushState(s);
            return;
        }
        owner.waitingPet = own;
        owner.pet = link.pet();
        // Client 8606 itself refuses Call Pet as long as there is any summon, so it stays empty for a beast that waits.
        boolean beastWaits = own != null && owner.clazz == Player.CLASS_HUNTER;
        owner.setGuid(UpdateFields.UNIT_FIELD_SUMMON, beastWaits ? 0 : link.pet().guid);
        // The client itself refuses Tame Beast while this is on: it is for an own pet only.
        owner.setControllingPet(false);
        sendSummonLink(owner);
        sendBar(owner);
        CompanionPartyAddon.pushState(owner.session);
    }

    /**
     * After Unit::Kill on a creature: fill corpse loot for world NPCs; for pets skip loot and mark
     * the owner's pet dead (CMaNGOS Unit::Kill isPet early-return).
     */
    public void afterCreatureKilled(World world, Creature c, Player tapper) {
        if (c == null) {
            return;
        }
        if (c.pet || c.playerControlledPet) {
            onWorldBodyDied(world, c);
            return;
        }
        org.tbc.world.loot.SharedLoot.fill(world, c, tapper);
        CorpseSkin.markIfNothingToLoot(c, world.objectMgr);
        leaveCompanionCombatIfFighting(world, tapper, c.guid);
    }

    /** Owner/tapper kill — companion OOC anim to nearby without waiting for the next PetAI tick. */
    static void leaveCompanionCombatIfFighting(World world, Player owner, long preyGuid) {
        if (world == null || owner == null || preyGuid == 0 || owner.companions == null) {
            return;
        }
        for (Companion c : owner.companions) {
            if (c == null) {
                continue;
            }
            Creature body = c.worldBody();
            if (body == null) {
                continue;
            }
            Pet pet = c.pet();
            boolean fighting = body.inCombat || body.victim == preyGuid
                    || (pet != null && pet.victim == preyGuid)
                    || (body.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_IN_COMBAT) != 0;
            if (!fighting) {
                continue;
            }
            CompanionRetreat.leaveCombat(world, owner, body, preyGuid);
        }
    }

    /** Companion / pet body reached 0 HP — stop pet commands; snapshot HP for logout persist. */
    public void onWorldBodyDied(World world, Creature body) {
        if (body == null || (!body.pet && !body.playerControlledPet)) {
            return;
        }
        long ownerGuid = body.getGuid(UpdateFields.UNIT_FIELD_SUMMONEDBY);
        if (ownerGuid == 0 || world == null) {
            return;
        }
        Player owner = world.maps.playerByGuid(ownerGuid);
        if (owner == null) {
            return;
        }
        Companion c = companionByPetGuid(owner, body.guid);
        if (c == null || c.pet() == null) {
            return;
        }
        c.pet().alive = false;
        if (c.snapshot() != null) {
            c.snapshot().setHealth(0);
        }
    }

    public void onPetBarChanged(Player owner) {
        if (owner == null || owner.companions == null) {
            return;
        }
        for (Companion c : owner.companions) {
            if (c == null || c.pet() == null) {
                continue;
            }
            bars.remember(c);
        }
        CompanionPartyAddon.pushState(owner.session);
    }

    public void awardXp(World world, Player owner, int xp) {
        if (owner == null || xp <= 0 || companionCount(owner) == 0) {
            return;
        }
        for (Companion c : owner.companions) {
            if (c == null || c.snapshot() == null) {
                continue;
            }
            c.snapshot().experience.giveXp(xp, null, 1f);
            c.snapshot().companionSavePending = true;
        }
    }

    /** Award XP to one companion snapshot (group share split). */
    public void awardXp(World world, Player owner, Companion c, int xp) {
        if (owner == null || c == null || c.snapshot() == null || xp <= 0) {
            return;
        }
        c.snapshot().experience.giveXp(xp, null, 1f);
        c.snapshot().companionSavePending = true;
        if (owner.session != null && owner.session.companionPartyAddonEnabled()) {
            CompanionPartyAddon.pushVitals(owner.session);
        }
    }

    private void saveAndClearSlot(World world, Player owner, int slot) {
        Companion c = companionAt(owner, slot);
        if (c == null) {
            return;
        }
        if (owner.trade != null && owner.trade.companionTrade
                && owner.trade.partner == c.snapshot()) {
            TradeHandler.cancelCompanionTrade(owner);
        }
        bars.remember(c);
        CompanionChannel.stop(world, c.worldBody());
        writeWorldStateToSnapshot(c, owner);
        world.characters.save(c.snapshot());
        despawnWorldBody(world, owner, c.worldBody());
        Pet own = owner.ownPet();
        setCompanionAt(owner, slot, null);
        if (owner.pet == c.pet()) {
            owner.pet = own;
            owner.waitingPet = null;
        }
        relinkStockPet(owner);
    }

    /** Write companion map position and combat state onto the character snapshot before save. */
    static void writeWorldStateToSnapshot(Companion c, Player owner) {
        if (c == null) {
            return;
        }
        Player snap = c.snapshot();
        Creature body = c.worldBody();
        if (snap == null || body == null) {
            return;
        }
        snap.mapId = body.mapId;
        snap.instanceId = owner != null ? owner.instanceId : snap.instanceId;
        if (owner != null && owner.zoneId != 0) {
            snap.zoneId = owner.zoneId;
        }
        snap.relocate(body.x, body.y, body.z, body.o);
        snap.setHealth(body.health());
        if (body.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1) > 0) {
            snap.setInt(UpdateFields.UNIT_FIELD_POWER1, body.getInt(UpdateFields.UNIT_FIELD_POWER1));
        }
        if (body.getInt(UpdateFields.UNIT_FIELD_MAXPOWER2) > 0) {
            snap.setInt(UpdateFields.UNIT_FIELD_MAXPOWER2, body.getInt(UpdateFields.UNIT_FIELD_MAXPOWER2));
            snap.setInt(UpdateFields.UNIT_FIELD_POWER2, body.getInt(UpdateFields.UNIT_FIELD_POWER2));
        }
        if (body.getInt(UpdateFields.UNIT_FIELD_MAXPOWER4) > 0) {
            snap.setInt(UpdateFields.UNIT_FIELD_MAXPOWER4, body.getInt(UpdateFields.UNIT_FIELD_MAXPOWER4));
            snap.setInt(UpdateFields.UNIT_FIELD_POWER4, body.getInt(UpdateFields.UNIT_FIELD_POWER4));
        }
        if (snap.health() <= 0) {
            snap.setGhost(false);
        }
    }

    static Creature spawnWorldBody(World world, Player owner, Player snap, Pet pet) {
        return spawnWorldBody(world, owner, snap, pet, 0);
    }

    static Creature spawnWorldBody(World world, Player owner, Player snap, Pet pet, int slot) {
        Creature c = new Creature();
        float[] pos = CompanionTravel.spot(world, owner, snap, slot, c.inhabitType);
        c.guid = pet.guid;
        c.entry = COMPANION_ENTRY_BASE + (Guid.low(snap.guid) & 0xFFFF);
        c.name = snap.name == null ? "Companion" : snap.name;
        c.mapId = owner.mapId;
        c.relocate(pos[0], pos[1], pos[2], owner.o);
        c.spawnX = c.x;
        c.spawnY = c.y;
        c.spawnZ = c.z;
        c.spawnO = c.o;
        c.pet = true;
        c.playerControlledPet = true;
        c.temporarySummon = true;
        int display = snap.displayId > 0 ? snap.displayId : 49;
        int maxHp = Math.max(1, snap.maxHealth() > 0 ? snap.maxHealth() : 100);
        int faction = CrossFaction.enabled() && snap.faction != 0
                ? snap.faction
                : (owner.faction != 0 ? owner.faction : snap.faction);
        c.applyTemplate(c.entry, c.name, display, faction, maxHp, Math.max(1, snap.level));
        int curHp = snap.health();
        if (curHp > 0 && curHp < maxHp) {
            c.setHealth(curHp);
        }
        int maxMana = snap.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1);
        if (maxMana > 0) {
            c.applyMana(maxMana);
            int curMana = snap.getInt(UpdateFields.UNIT_FIELD_POWER1);
            c.setInt(UpdateFields.UNIT_FIELD_POWER1, Math.max(0, Math.min(curMana, maxMana)));
        }
        int maxRage = snap.getInt(UpdateFields.UNIT_FIELD_MAXPOWER2);
        if (maxRage > 0) {
            c.setInt(UpdateFields.UNIT_FIELD_MAXPOWER2, maxRage);
            c.setInt(UpdateFields.UNIT_FIELD_POWER2,
                    Math.max(0, Math.min(snap.getInt(UpdateFields.UNIT_FIELD_POWER2), maxRage)));
        }
        int maxEnergy = snap.getInt(UpdateFields.UNIT_FIELD_MAXPOWER4);
        if (maxEnergy > 0) {
            c.setInt(UpdateFields.UNIT_FIELD_MAXPOWER4, maxEnergy);
            c.setInt(UpdateFields.UNIT_FIELD_POWER4,
                    Math.max(0, Math.min(snap.getInt(UpdateFields.UNIT_FIELD_POWER4), maxEnergy)));
        }
        c.setGuid(UpdateFields.UNIT_FIELD_SUMMONEDBY, owner.guid);
        c.setGuid(UpdateFields.UNIT_FIELD_CREATEDBY, owner.guid);
        c.setInt(UpdateFields.UNIT_CREATED_BY_SPELL, COMPANION_TITLE_SPELL);
        c.setInt(UpdateFields.UNIT_FIELD_PETNUMBER, Guid.low(snap.guid));
        int nameTimestamp = (int) (System.currentTimeMillis() / 1000L);
        pet.nameTimestamp = nameTimestamp;
        c.setInt(UpdateFields.UNIT_FIELD_PET_NAME_TIMESTAMP, nameTimestamp);
        c.setInt(UpdateFields.UNIT_FIELD_FLAGS, Unit.UNIT_FLAG_PLAYER_CONTROLLED);
        int bytes2 = (pet.unitBytes2() | (Player.PLAYER_CONTROLLED_DEBUFF_LIMIT << 8)) | SHEATH_STATE_MELEE;
        c.setInt(UpdateFields.UNIT_FIELD_BYTES_2, bytes2);
        CompanionAppearance.applyOnSpawn(c, snap, world.objectMgr);
        world.map(owner.mapId, owner.instanceId).add(c);
        return c;
    }

    static float[] followPosition(Player owner) {
        return followPosition(owner, 0);
    }

    /**
     * Follow offset on a trailing V. The slot distance is the top-down hypotenuse.
     * Slot 0 is one yard left-rear, slot 1 one yard right-rear.
     * Slots 2 and 3 sit on those same rays at three yards, two yards beyond the inner pair, and so on for a raid.
     */
    static float[] followPosition(Player owner, int slot) {
        return followPositionSteps(owner, flankSteps(slot));
    }

    /** Signed flank steps at {@link #FOLLOW_DIST} yards each. */
    static int flankSteps(int slot) {
        return switch (slot) {
            case 1 -> 1;
            case 2 -> -3;
            case 3 -> 3;
            case 4 -> -5;
            case 5 -> 5;
            case 6 -> -7;
            case 7 -> 7;
            case 8 -> -9;
            default -> -1;
        };
    }

    /**
     * Steps along a trailing V. Negative is left of facing, positive is right.
     * One step is {@link #FOLLOW_DIST} along the hypotenuse, swung back by {@link #FOLLOW_V_ANGLE}.
     */
    public static float[] followPositionSteps(Player owner, int stepsRight) {
        int steps = stepsRight == 0 ? -1 : stepsRight;
        float angle = owner.o + (steps > 0
                ? FOLLOW_ANGLE_RIGHT - FOLLOW_V_ANGLE
                : FOLLOW_ANGLE + FOLLOW_V_ANGLE);
        float dist = FOLLOW_DIST * Math.abs(steps);
        float x = owner.x + dist * (float) Math.cos(angle);
        float y = owner.y + dist * (float) Math.sin(angle);
        return new float[]{x, y, owner.z};
    }

    /** {@link Integer#MIN_VALUE} when this pair still uses the slot flank. */
    public static int stepsRight(Player owner, Player snap) {
        if (owner == null || snap == null || !owner.lineupSet || !snap.lineupSet) {
            return Integer.MIN_VALUE;
        }
        return snap.lineupIndex - owner.lineupIndex;
    }

    static float[] spawnFollow(Player owner, Player snap, int slot) {
        return followPositionSteps(owner, followSteps(owner, snap, slot));
    }

    /**
     * Lineup order when each companion has a distinct index. A shared index, or no lineup,
     * uses the slot flank so two bodies cannot stand on one point.
     */
    static int followSteps(Player owner, Player snap, int slot) {
        int lineup = stepsRight(owner, snap);
        if (lineup == Integer.MIN_VALUE || lineup == 0 || lineupShared(owner, lineup)) {
            return flankSteps(slot);
        }
        return lineup;
    }

    private static boolean lineupShared(Player owner, int lineup) {
        if (owner == null || owner.companions == null) {
            return false;
        }
        int matches = 0;
        for (Companion c : owner.companions) {
            if (c == null) {
                continue;
            }
            if (stepsRight(owner, c.snapshot()) == lineup) {
                matches++;
            }
        }
        return matches > 1;
    }

    /** Move a live companion onto another player without despawning the body. */
    static void giveCompanion(Player from, Player to, int fromSlot, int toSlot) {
        Companion c = companionAt(from, fromSlot);
        if (c == null || to == null) {
            return;
        }
        Pet own = from.ownPet();
        setCompanionAt(from, fromSlot, null);
        if (from.pet == c.pet()) {
            from.pet = own;
            from.waitingPet = null;
        }
        setCompanionAt(to, toSlot, c);
        Creature body = c.worldBody();
        if (body != null) {
            body.setGuid(UpdateFields.UNIT_FIELD_SUMMONEDBY, to.guid);
            body.setGuid(UpdateFields.UNIT_FIELD_CREATEDBY, to.guid);
        }
        relinkStockPet(from);
        relinkStockPet(to);
    }

    /**
     * Push {@code pos} away from the other companion's follow slot when closer than
     * {@link #FOLLOW_MIN_SEPARATION}.
     */
    static float[] separateFollowSlot(Player owner, int slot, float[] pos) {
        if (owner == null || owner.companions == null || pos == null || pos.length < 3) {
            return pos;
        }
        float[] out = pos;
        for (int other = 0; other < owner.companions.length; other++) {
            if (other == slot || owner.companions[other] == null) {
                continue;
            }
            out = pushApart(out, followPosition(owner, other));
        }
        return out;
    }

    private static float[] pushApart(float[] pos, float[] otherPos) {
        float dx = pos[0] - otherPos[0];
        float dy = pos[1] - otherPos[1];
        float dist = (float) Math.hypot(dx, dy);
        if (dist >= FOLLOW_MIN_SEPARATION || dist < 1e-3f) {
            return pos;
        }
        float push = (FOLLOW_MIN_SEPARATION - dist) * 0.5f;
        float nx = dx / dist;
        float ny = dy / dist;
        return new float[]{pos[0] + nx * push, pos[1] + ny * push, pos[2]};
    }

    private static void despawnWorldBody(World world, Player owner, Creature body) {
        if (body == null) {
            return;
        }
        CompanionAuraMirror.unwatch(body);
        takeOffMap(world, owner, body);
    }

    /** Out of the world and out of sight of everyone, with all it has. */
    static void takeOffMap(World world, Player owner, Creature body) {
        int instanceId = owner != null ? owner.instanceId : 0;
        GameMap map = world.map(body.mapId, instanceId);
        WowBuffer destroy = new WowBuffer(8);
        destroy.putU64(body.guid);
        byte[] payload = destroy.array();
        for (Player pl : map.nearbyPlayers(body, GameMap.VISIBILITY)) {
            WorldSession s = pl.session;
            if (s != null && s.hasSeen(body.guid)) {
                s.destroyObject(body.guid, payload);
            }
        }
        if (owner != null && owner.session != null && owner.session.hasSeen(body.guid)) {
            owner.session.destroyObject(body.guid, payload);
        }
        map.remove(body);
    }

    static void revealBody(World world, Player owner, Creature body) {
        WorldSession s = owner.session;
        if (s == null) {
            return;
        }
        s.revealCreature(body, (int) world.nowMs());
        for (Player pl : world.map(owner.mapId, owner.instanceId).nearbyPlayers(body, GameMap.VISIBILITY)) {
            if (pl == owner || pl.session == null) {
                continue;
            }
            pl.session.revealCreature(body, (int) world.nowMs());
        }
    }

    private static void sendSummonLink(Player owner) {
        WorldSession s = owner.session;
        if (s == null) {
            return;
        }
        var pkt = UpdateBuilder.maybeCompress(UpdateBuilder.values(owner,
                UpdateFields.UNIT_FIELD_SUMMON, UpdateFields.UNIT_FIELD_SUMMON + 1,
                UpdateFields.PLAYER_FIELD_BYTES));
        s.send(pkt.opcode(), pkt.payload());
    }

    private static Player findAccountCharacter(World world, int accountId, String name) {
        for (Player p : world.characters.enumAccount(accountId, world.objectMgr)) {
            if (p.name != null && p.name.equalsIgnoreCase(name)) {
                return p;
            }
        }
        return null;
    }

    static Pet buildPet(Player snap, ObjectMgr objectMgr) {
        Pet pet = new Pet();
        // Pet::Create -> Object::_Create(guidlow, guidlow, pet_number, HIGHGUID_PET): the pet number sits in
        // GUID bits 24-47 and equals UNIT_FIELD_PETNUMBER. With 0 there the 8606 combat log cannot resolve
        // the companion and stops releasing events (context pack combatlog-companion-block).
        int petNumber = Guid.low(snap.guid);
        pet.guid = Guid.pet(petNumber, petNumber);
        pet.name = snap.name == null ? "Companion" : snap.name;
        pet.level = snap.level;
        pet.petType = Pet.SUMMON_PET;
        pet.summoned = true;
        pet.alive = true;
        pet.entry = COMPANION_ENTRY_BASE + (Guid.low(snap.guid) & 0xFFFF);
        pet.spells.clear();
        for (int spellId : snap.spells) {
            if (spellId != MELEE_ATTACK_SPELL
                    && knownAtLevel(spellId, snap.level, objectMgr)
                    && hasCompleteRankChain(spellId, snap, objectMgr)) {
                pet.spells.add(spellId);
            }
        }
        PetHandlerBar.seedDefaults(pet.actionBar);
        int slot = PetHandlerBar.SPELL_SLOT_START;
        for (int i = 0; i < snap.actionButtons.length && slot < PetHandlerBar.SPELL_SLOT_END; i++) {
            int packed = snap.actionButtons[i];
            if (packed == 0) {
                continue;
            }
            int type = (packed >>> 24) & 0xFF;
            int action = packed & 0xFFFFFF;
            if (type != ACTION_SPELL || action == 0) {
                continue;
            }
            if (!pet.spells.contains(action)) {
                continue;
            }
            // Create-granted cooking/first aid/campfire occupy later action-bar pages and
            // would crowd class buffs off the four pet slots.
            if (CreateSecondaries.isCreateSecondarySpell(action)) {
                continue;
            }
            pet.actionBar[slot] = action | (PetHandlerBar.ACT_ENABLED << 24);
            slot++;
        }
        return pet;
    }

    private static boolean knownAtLevel(int spellId, int level, ObjectMgr objectMgr) {
        int baseLevel = objectMgr == null ? 0 : objectMgr.spellBaseLevel.getOrDefault(spellId, 0);
        return baseLevel <= 0 || baseLevel <= level;
    }

    private static boolean hasCompleteRankChain(int spellId, Player snap, ObjectMgr objectMgr) {
        if (objectMgr == null) {
            return true;
        }
        int current = spellId;
        int remaining = objectMgr.spellChain.size() + 1;
        while (remaining-- > 0) {
            SpellChainNode node = objectMgr.spellChain.get(current);
            if (node == null || node.prev() == 0) {
                return true;
            }
            if (!snap.spells.contains(node.prev())) {
                return false;
            }
            current = node.prev();
        }
        return false;
    }

    private static void sendBar(Player owner) {
        WorldSession s = owner.session;
        if (s == null || owner.pet == null) {
            return;
        }
        s.send(Opcodes.SMSG_PET_SPELLS, PetHandler.encodeBarPublic(owner.pet));
    }
}
