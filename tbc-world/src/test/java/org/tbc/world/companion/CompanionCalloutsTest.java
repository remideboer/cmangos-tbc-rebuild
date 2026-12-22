package org.tbc.world.companion;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.companion.CompanionCallouts.Reading;
import org.tbc.world.companion.CompanionCallouts.State;
import org.tbc.world.companion.CompanionCallouts.Trigger;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PacketSink;
import org.tbc.world.session.WorldSession;
import org.tbc.world.world.World;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Low mana / health / ammo warnings: thresholds, hysteresis, cooldown, recipients and packets. */
class CompanionCalloutsTest {
    private static final World.Account ACC = new World.Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    private static final CompanionCalloutConfig CFG = CompanionCalloutConfig.defaults();

    @AfterEach
    void reset() {
        CompanionCalloutConfig.reset();
        CompanionConfig.reset();
    }

    private static Reading mana(int pct) {
        return new Reading(pct, false, -1, false, -1);
    }

    @Test
    void manaLowShouldFireOnceThenWaitForThresholdPlusMarginAndTheCooldown() {
        State st = new State();
        assertEquals(List.of(), CompanionCallouts.decide(st, CFG, mana(50), 1_000));
        assertEquals(List.of(Trigger.MANA_LOW), CompanionCallouts.decide(st, CFG, mana(15), 2_000));
        assertEquals(List.of(), CompanionCallouts.decide(st, CFG, mana(12), 3_000), "no repeat while low");
        assertEquals(List.of(), CompanionCallouts.decide(st, CFG, mana(25), 4_000), "25 < 20 + 10: not re-armed");
        assertEquals(List.of(), CompanionCallouts.decide(st, CFG, mana(15), 5_000));
        assertEquals(List.of(), CompanionCallouts.decide(st, CFG, mana(35), 6_000), "re-armed");
        assertEquals(List.of(), CompanionCallouts.decide(st, CFG, mana(15), 7_000), "re-armed but within 30 s");
        assertEquals(List.of(Trigger.MANA_LOW), CompanionCallouts.decide(st, CFG, mana(15), 32_001));
    }

    @Test
    void manaOutShouldWinOverLowAndFireWhenACostCannotBePaid() {
        State st = new State();
        assertEquals(List.of(Trigger.MANA_OUT), CompanionCallouts.decide(st, CFG, mana(0), 1_000));
        assertEquals(List.of(), CompanionCallouts.decide(st, CFG, mana(10), 2_000), "no 'almost out' after 'out'");
        State st2 = new State();
        assertEquals(List.of(Trigger.MANA_OUT),
                CompanionCallouts.decide(st2, CFG, new Reading(40, true, -1, false, -1), 1_000));
    }

    @Test
    void healthLowShouldFireOnlyInCombat() {
        State st = new State();
        assertEquals(List.of(), CompanionCallouts.decide(st, CFG, new Reading(-1, false, 20, false, -1), 1_000));
        assertEquals(List.of(Trigger.HEALTH_LOW),
                CompanionCallouts.decide(st, CFG, new Reading(-1, false, 20, true, -1), 2_000));
    }

    @Test
    void ammoShouldWarnLowThenOutAndNothingWithoutARangedWeapon() {
        State st = new State();
        assertEquals(List.of(), CompanionCallouts.decide(st, CFG, new Reading(-1, false, -1, false, 400), 1_000));
        assertEquals(List.of(Trigger.AMMO_LOW),
                CompanionCallouts.decide(st, CFG, new Reading(-1, false, -1, false, 80), 2_000));
        assertEquals(List.of(Trigger.AMMO_OUT),
                CompanionCallouts.decide(st, CFG, new Reading(-1, false, -1, false, 0), 3_000));
        assertEquals(List.of(), CompanionCallouts.decide(new State(), CFG, new Reading(-1, false, -1, true, -1), 1));
    }

    @Test
    void tickShouldSendPartyChatAndHealmeToOwnerAndGroupThrottledPerCompanion() {
        World world = World.inMemory();
        List<byte[]> ownerChat = new ArrayList<>();
        List<byte[]> ownerEmote = new ArrayList<>();
        WorldSession s = login(world, "Owner", ownerChat, ownerEmote);
        Player owner = s.player();
        List<byte[]> mateChat = new ArrayList<>();
        List<Named> mateNames = new ArrayList<>();
        WorldSession mateSession = login(world, "Mate", mateChat, new ArrayList<>(), mateNames);
        org.tbc.world.entity.Group g = new org.tbc.world.entity.Group();
        g.members.add(owner);
        g.members.add(mateSession.player());
        owner.group = g;
        mateSession.player().group = g;
        Player alt = world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.characters.save(alt);
        world.companions.summon(world, owner, "Alt");
        Companion c = owner.companion;
        Creature body = c.worldBody();
        body.setHealth(Math.max(1, body.maxHealth() / 5));
        body.inCombat = true;
        ownerChat.clear();
        ownerEmote.clear();
        mateChat.clear(); // login MOTD

        CompanionCallouts.tick(world, owner, c, 10_000);
        assertEquals(1, ownerChat.size());
        assertEquals(1, mateChat.size(), "group member gets it too");
        ByteBuffer chat = ByteBuffer.wrap(ownerChat.get(0)).order(ByteOrder.LITTLE_ENDIAN);
        assertEquals(0x02, chat.get(0), "party chat");
        assertEquals(c.snapshot().guid, chat.getLong(5), "sender = the companion's character");
        assertTrue(new String(ownerChat.get(0), java.nio.charset.StandardCharsets.UTF_8).contains("I need healing!"));
        ByteBuffer emote = ByteBuffer.wrap(ownerEmote.get(0)).order(ByteOrder.LITTLE_ENDIAN);
        assertEquals(body.guid, emote.getLong(0));
        assertEquals(CompanionCallouts.TEXT_EMOTE_HEALME, emote.getInt(8));
        assertFalse(g.members.contains(alt) || g.members.stream().anyMatch(m -> m.guid == c.snapshot().guid),
                "the companion is not put into the group");

        assertTrue(mateNames.stream().anyMatch(n -> n.getLong(0) == c.snapshot().guid && n.name.equals("Alt")),
                "chat sender named for a group mate");
        assertTrue(mateNames.stream().anyMatch(n -> n.getLong(0) == body.guid && n.name.equals("Alt")),
                "emote sender (body) named as the companion");
        assertEquals("Alt", org.tbc.world.session.ChatHandler.companionCharacter(mateSession.player(), body.guid).name,
                "a later name query for the body answers the companion name");

        CompanionCallouts.tick(world, owner, c, 10_500);
        CompanionCallouts.tick(world, owner, c, 12_000);
        assertEquals(1, ownerChat.size(), "throttled, then disarmed");
    }

    /** SMSG_NAME_QUERY_RESPONSE: guid + name. */
    private record Named(long guid, String name) {
        long getLong(int ignored) {
            return guid;
        }
    }

    private static WorldSession login(World world, String name, List<byte[]> chat, List<byte[]> emote) {
        return login(world, name, chat, emote, new ArrayList<>());
    }

    private static WorldSession login(World world, String name, List<byte[]> chat, List<byte[]> emote,
            List<Named> names) {
        WorldSession s = new WorldSession(new PacketSink() {
            @Override
            public void send(int opcode, byte[] payload) {
                if (opcode == Opcodes.SMSG_NAME_QUERY_RESPONSE) {
                    ByteBuffer b = ByteBuffer.wrap(payload).order(ByteOrder.LITTLE_ENDIAN);
                    long guid = b.getLong();
                    int end = 8;
                    while (end < payload.length && payload[end] != 0) {
                        end++;
                    }
                    names.add(new Named(guid, new String(payload, 8, end - 8, java.nio.charset.StandardCharsets.UTF_8)));
                } else if (opcode == Opcodes.SMSG_MESSAGECHAT) {
                    chat.add(payload);
                } else if (opcode == Opcodes.SMSG_TEXT_EMOTE) {
                    emote.add(payload);
                }
            }

            @Override
            public void close() {
            }
        }, 1);
        s.injectAccount(ACC);
        Player created = world.characters.create(ACC.id(), name, 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        WowBuffer g = new WowBuffer(8);
        g.putU64(created.guid);
        s.handle(world, Opcodes.CMSG_PLAYER_LOGIN, g.array());
        return s;
    }
}
