package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.ai.EventAi;
import org.tbc.world.ai.EventAi.Action;
import org.tbc.world.ai.EventAi.Script;
import org.tbc.world.combat.FactionTemplate;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.util.List;
import java.util.stream.IntStream;

/** One player on an empty map, and creatures that run EventAI rows next to it. */
abstract class NpcScriptFixture {
    static final Account ACC = new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    static final int MONSTER = 14;
    /** Hostile to players, friends among themselves, and they come when one calls. */
    static final int PACK = 9_014;
    static final int BOLT = 99_101;
    static final int BUFF = 99_102;
    static final int HEALTH = 10_000;
    private static final int FIRST_ENTRY = 60_100;

    World world;
    WowClientDouble client;
    Player p;
    GameMap map;
    private int nextEntry = FIRST_ENTRY;

    @BeforeEach
    void login() {
        world = create();
        client = enter(ACC, "Hero", 1);
        p = client.session().player();
        map = world.map(p.mapId, p.instanceId);
        map.creatures.values().stream().toList().forEach(map::remove);
        world.factions.add(new FactionTemplate(new FactionTemplate.Identity(PACK, PACK, 1),
                new FactionTemplate.GroupMasks(FactionTemplate.GROUP_MONSTER, 0, FactionTemplate.GROUP_PLAYER),
                new FactionTemplate.FactionLists(new int[4], new int[] {PACK, 0, 0, 0})));
        spell(BOLT, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 20);
        spell(BUFF, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_RESISTANCE, 50);
    }

    /** Nothing misses in this one. */
    World create() {
        return World.inMemory();
    }

    WowClientDouble enter(Account account, String name, int race) {
        WowClientDouble c = new WowClientDouble();
        c.connect(account);
        c.login(world, world.characters.create(account.id(), name, race, 1, 0, 1, 1, 1, 1, 0, world.objectMgr).guid);
        Player who = c.session().player();
        who.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 500_000);
        who.setHealth(500_000);
        return c;
    }

    void spell(int id, int effect, int aura, int amount) {
        spell(id, effect, aura, amount, 0);
    }

    void spell(int id, int effect, int aura, int amount, int castMs) {
        world.spells.catalog.putTemplate(id, effect, aura, 1, 0, amount, amount, 100f, castMs, 0, 0, 60_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    /** A creature {@code away} yards east of the player that looks at the player. */
    Creature npc(int faction, float away, Script... rows) {
        int entry = nextEntry++;
        world.objectMgr.creatures.put(entry, new CreatureTemplate(entry, "Actor " + entry, 1, faction, HEALTH, 1, 0,
                "EventAI", "", 0));
        world.objectMgr.eventAiStore.put(entry, rows);
        return place(entry, away);
    }

    Creature place(int entry, float away) {
        Creature c = world.objectMgr.spawnCreature(entry, p.mapId, p.x + away, p.y, p.z, (float) Math.PI, world.scripts);
        c.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, HEALTH);
        c.setHealth(HEALTH);
        map.add(c);
        client.heartbeat(world, p.x, p.y, p.z, p.o);
        client.session().revealCreature(c, 0);
        client.clear();
        return c;
    }

    static Script row(int event, int flags, int p1, int p2, int p3, int p4, Action... actions) {
        return new Script(event, 0, 100, flags, p1, p2, p3, p4,
                actions.length > 0 ? actions[0] : Action.none(), actions.length > 1 ? actions[1] : Action.none(),
                actions.length > 2 ? actions[2] : Action.none());
    }

    static Action act(int type, int p1, int p2, int p3) {
        return new Action(type, p1, p2, p3);
    }

    static Action act(int type, int p1) {
        return act(type, p1, 0, 0);
    }

    void run(int ms) {
        for (int t = 0; t < ms; t += 100) {
            world.advanceMs(100);
            world.tick(100);
            client.session().tick(world, 100);
        }
    }

    List<byte[]> packets(int opcode) {
        return IntStream.range(0, client.opcodes.size()).filter(i -> client.opcodes.get(i) == opcode)
                .mapToObj(client.payloads::get).toList();
    }

    /** Casts of {@code spell} the client saw this creature finish. */
    long casts(Creature c, int spell) {
        return packets(Opcodes.SMSG_SPELL_GO).stream().map(WowBuffer::new).filter(b -> {
            b.getPackedGuid();
            return b.getPackedGuid() == c.guid && b.getU32() == spell;
        }).count();
    }

    List<Integer> gestures(long guid) {
        return packets(Opcodes.SMSG_EMOTE).stream().filter(b -> WowClientDouble.u32le(b, 4) == (int) guid
                && WowClientDouble.u32le(b, 8) == (int) (guid >>> 32)).map(b -> WowClientDouble.u32le(b, 0)).toList();
    }

    void hit(Creature c) {
        client.attackSwing(world, c.guid);
    }

    static final int REPEAT = EventAi.EFLAG_REPEATABLE;
    static final int TACTIC = EventAi.EFLAG_REPEATABLE | EventAi.EFLAG_COMBAT_ACTION;
}
