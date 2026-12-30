package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.world.World;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Opcode → {@link PacketOperation} for the STATUS_LOGGEDIN switch in {@link WorldSession#handle}.
 * Each handler family registers itself ({@code XxxHandler.register(table)}); the session consults
 * the table before its remaining switch cases. Duplicate registration is a programming error.
 */
public final class OpcodeTable {
    private final Map<Integer, PacketOperation> ops = new HashMap<>();

    public OpcodeTable register(int opcode, PacketOperation op) {
        if (ops.putIfAbsent(opcode, op) != null) {
            throw new IllegalStateException("opcode already registered: 0x" + Integer.toHexString(opcode));
        }
        return this;
    }

    /** @return true when an operation handled the opcode; false leaves it to the caller. */
    public boolean dispatch(WorldSession session, World world, int opcode, WowBuffer in) {
        PacketOperation op = ops.get(opcode);
        if (op == null) {
            return false;
        }
        Interactions.begin(session, world, opcode, in);
        op.handle(session, world, in);
        return true;
    }

    public Set<Integer> opcodes() {
        return Collections.unmodifiableSet(ops.keySet());
    }

    /** The table {@link WorldSession} uses for logged-in opcodes. */
    public static OpcodeTable loggedIn() {
        OpcodeTable t = new OpcodeTable();
        QueryHandler.register(t);
        SocialHandler.register(t);
        MailHandler.register(t);
        TradeHandler.register(t);
        PartyHandler.register(t);
        InventoryHandler.register(t);
        ItemUseHandler.register(t);
        BankHandler.register(t);
        VendorHandler.register(t);
        BinderHandler.register(t);
        TrainerHandler.register(t);
        ChannelHandler.register(t);
        LootHandler.register(t);
        GroupHandler.register(t);
        GuildHandler.register(t);
        GuildBankHandler.register(t);
        PetitionHandler.register(t);
        ArenaTeamHandler.register(t);
        AuctionHandler.register(t);
        LfgHandler.register(t);
        PetHandler.register(t);
        TalentHandler.register(t);
        DeathHandler.register(t);
        TaxiHandler.register(t);
        InstanceHandler.register(t);
        BattlegroundHandler.register(t);
        GmTicketHandler.register(t);
        SpellCancelHandler.register(t);
        MountHandler.register(t);
        QuestShareHandler.register(t);
        QuestHandler.register(t);
        CombatHandler.register(t);
        PlayerPrefsHandler.register(t);
        ChatHandler.register(t);
        MiscHandler.register(t);
        AccountDataHandler.register(t);
        TutorialHandler.register(t);
        InteractionHandler.register(t);
        LogoutHandler.register(t);
        AreaTriggerHandler.register(t);
        return t;
    }
}
