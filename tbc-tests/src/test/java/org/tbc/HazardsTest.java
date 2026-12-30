package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.Conf;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.gm.GmMode;
import org.tbc.world.net.wow8606.MovementInfo;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.DeathHandler;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.effects.ItemEffects;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-321..329: falls, breath, fatigue and lava, over the wire and with water from a maps/*.map file. */
class HazardsTest {
    private static final Account ACC = new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    private static final Account OTHER = new Account(2, "OTHER", new byte[40], 0, 1, "Win", "x86");
    private static final int HEALTH = 10_000;
    private static final int EXHAUSTED = 0;
    private static final int DROWNING = 1;
    private static final int FALL = 2;
    private static final int LAVA = 3;
    private static final int FATIGUE_BAR = 0;
    private static final int BREATH_BAR = 1;
    private static final int FEIGN_BAR = 2;
    private static final int SWIMS = MovementInfo.MOVEFLAG_SWIMMING;
    private static final int AURA = 99_301;
    /** Worn Shortsword. */
    private static final int SWORD = 25;

    /** One tile of flat ground at 0 with the surface at 20: lake, deep sea and lava, side by side along y. */
    private static final float GROUND = 0f;
    private static final float SURFACE = 20f;
    private static final float X = -100f;
    private static final float LAKE = -10f;
    private static final float DEEP_SEA = -210f;
    private static final float LAVA_POOL = -340f;
    private static final float DRY = -470f;

    @TempDir
    static Path data;
    private World world;
    private WowClientDouble client;
    private Player p;

    @BeforeEach
    void login() throws Exception {
        Files.createDirectories(data.resolve("maps"));
        Files.write(data.resolve("maps/0003232.map"), tile());
        Path conf = data.resolve("world.conf");
        Files.writeString(conf, "DataDir = " + data + "\n");
        world = new World(Conf.load(conf, null), null, null, null);
        client = enter(ACC, "Diver");
        p = client.session().player();
        at(DRY, GROUND, 0);
        client.clear();
    }

    /** TP-SL34-321: 0.018 of the full health per yard, less 0.2426. */
    @Test
    void aDeepFallHurtsByAShareOfTheFullHealth() {
        WowClientDouble witness = enter(OTHER, "Witness");
        witness.heartbeat(world, X, DRY + 5, GROUND, 0f);
        witness.clear();
        fall(30f);

        assertEquals(List.of(new Hurt(FALL, 2_973, 0)), hurts(client));
        assertEquals(HEALTH - 2_973, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_HEALTH));
        assertEquals(hurts(client), hurts(witness), "others see it in their log");
        assertEquals(HEALTH - 2_973, witness.valuesField(p.guid, UpdateFields.UNIT_FIELD_HEALTH));
        assertFalse(p.inCombat);
    }

    /** TP-SL34-321 */
    @Test
    void aSmallFallIsHarmless() {
        fall(14.5f);
        assertTrue(hurts(client).isEmpty());
        fall(16f);
        assertEquals(1, hurts(client).size());
    }

    /** TP-SL34-321: the way down a hill is no fall, however deep the valley. */
    @Test
    void walkingDownAndThenJumpingCountsOnlyTheJump() {
        for (int z = 100; z >= 10; z -= 5) {
            at(DRY, z, 0);
        }
        move(Opcodes.MSG_MOVE_JUMP, DRY, 11f, 0, 0);
        move(Opcodes.MSG_MOVE_HEARTBEAT, DRY, 12f, MovementInfo.MOVEFLAG_FALLING, 300);
        move(Opcodes.MSG_MOVE_FALL_LAND, DRY, 0f, 0, 1_100);
        assertTrue(hurts(client).isEmpty());
    }

    /** TP-SL34-321: a teleport far down is no fall either. */
    @Test
    void aTeleportStartsANewFall() {
        at(DRY, 300f, 0);
        p.relocate(X, DRY, 5f, 0f);
        move(Opcodes.MSG_MOVE_FALL_LAND, DRY, GROUND, 0, 700);
        assertTrue(hurts(client).isEmpty());
    }

    /** TP-SL34-322 */
    @Test
    void aFallFromTheSkyKillsAndCostsDurability() {
        ItemEffects.createItem(world.spells, p, SWORD, 1, 0L, client.session()::send);
        Item sword = p.items.values().stream().filter(i -> i.entry == SWORD).findFirst().orElseThrow();
        client.handle(world, Opcodes.CMSG_AUTOEQUIP_ITEM, new byte[] {(byte) 255, (byte) sword.slot});
        sword.maxDurability = 100;
        sword.durability = 100;
        fall(80f);
        assertEquals(List.of(new Hurt(FALL, HEALTH, 0)), hurts(client));
        assertFalse(p.alive());
        assertEquals(90, sword.durability);
        assertTrue(client.saw(Opcodes.SMSG_DURABILITY_DAMAGE_DEATH));
        client.handle(world, Opcodes.CMSG_REPOP_REQUEST, new byte[0]);
        assertTrue(p.ghost);
    }

    /** TP-SL34-323 */
    @Test
    void slowFallHoverAndPhysicalImmunitySaveTheLanding() {
        for (int aura : new int[] {AuraEngine.SPELL_AURA_FEATHER_FALL, AuraEngine.SPELL_AURA_HOVER}) {
            wear(aura, 0, 0);
            fall(40f);
            assertTrue(hurts(client).isEmpty(), "aura " + aura);
            WowBuffer off = new WowBuffer(4);
            off.putU32(AURA);
            client.handle(world, Opcodes.CMSG_CANCEL_AURA, off.array());
            fall(40f);
            assertEquals(1, hurts(client).size(), "without it again");
        }
        wear(AuraEngine.SPELL_AURA_SCHOOL_IMMUNITY, 0, 1);
        fall(40f);
        assertTrue(hurts(client).isEmpty(), "Blessing of Protection");
    }

    /** TP-SL34-323: Safe Fall takes yards off the height. */
    @Test
    void safeFallTakesYardsOff() {
        wear(AuraEngine.SPELL_AURA_SAFE_FALL, 17, 0);
        fall(30f);
        assertTrue(hurts(client).isEmpty());
        fall(40f);
        assertEquals(List.of(new Hurt(FALL, 1_713, 0)), hurts(client));
    }

    /** TP-SL34-324: the bar runs a minute, bites at once and then every two seconds. */
    @Test
    void whoStaysUnderWaterDrowns() {
        at(LAKE, 5f, SWIMS);
        run(1_000);
        assertEquals(List.of(new Bar(BREATH_BAR, 60_000, 60_000, -1)), bars());
        run(58_000);
        assertTrue(hurts(client).isEmpty());
        run(2_000);
        assertEquals(1, hurts(client).size());
        Hurt first = hurts(client).get(0);
        assertEquals(DROWNING, first.type);
        assertTrue(first.damage >= HEALTH / 5 && first.damage < HEALTH / 5 + p.level, "a fifth: " + first.damage);
        run(4_000);
        assertEquals(3, hurts(client).size());
        run(8_000);
        assertFalse(p.alive());
        assertTrue(stops().contains(BREATH_BAR));
        assertFalse(client.saw(Opcodes.SMSG_DURABILITY_DAMAGE_DEATH), "only a fall wears the gear");
    }

    /** TP-SL34-325 */
    @Test
    void theHeadAboveWaterFillsTheBarTenTimesAsFast() {
        at(LAKE, 5f, SWIMS);
        run(30_100);
        client.clear();
        at(LAKE, SURFACE - 1.5f, SWIMS);
        run(100);
        Bar refill = bars().get(0);
        assertEquals(10, refill.scale);
        assertEquals(31_000, refill.remaining, 300);
        run(2_000);
        assertTrue(stops().isEmpty());
        run(1_200);
        assertEquals(List.of(BREATH_BAR), stops());
        assertTrue(hurts(client).isEmpty());
    }

    /** TP-SL34-325: ashore the bar is gone at once. */
    @Test
    void ashoreTheBarIsGone() {
        at(LAKE, 5f, SWIMS);
        run(20_000);
        at(DRY, GROUND, 0);
        run(100);
        assertEquals(List.of(BREATH_BAR), stops());
    }

    /** TP-SL34-326: Unending Breath, and a longer breath. */
    @Test
    void waterBreathingKeepsTheBarAway() {
        p.setWaterBreathingIntervalMultiplier(0f);
        at(LAKE, 5f, SWIMS);
        run(70_000);
        assertTrue(bars().isEmpty());
        assertTrue(hurts(client).isEmpty());
        p.setWaterBreathingIntervalMultiplier(3f);
        run(200);
        assertEquals(List.of(new Bar(BREATH_BAR, 180_000, 180_000, -1)), bars());
    }

    /** TP-SL34-326: a dry hall under the lake, and a cave below the ground of it. */
    @Test
    void whoDoesNotSwimBreathes() {
        at(LAKE, 5f, 0);
        run(2_000);
        at(LAKE, GROUND - 30f, SWIMS);
        run(2_000);
        assertTrue(bars().isEmpty());
    }

    /** TP-SL34-327 */
    @Test
    void theDeepSeaTiresWhoIsNotOnABoat() {
        at(DEEP_SEA, SURFACE - 1f, SWIMS);
        run(61_000);
        assertEquals(List.of(new Bar(FATIGUE_BAR, 60_000, 60_000, -1)), bars());
        assertEquals(EXHAUSTED, hurts(client).get(0).type);
        client.clear();
        at(LAKE, SURFACE - 1f, SWIMS);
        run(200);
        assertEquals(10, bars().get(0).scale);
        assertTrue(hurts(client).isEmpty());
    }

    /** TP-SL34-327: a ghost far out at sea comes back to the graveyard. */
    @Test
    void aTiredGhostIsBroughtToTheGraveyard() {
        DeathHandler.killPlayer(client.session(), world);
        client.handle(world, Opcodes.CMSG_REPOP_REQUEST, new byte[0]);
        at(DEEP_SEA, SURFACE, 0);
        client.clear();
        run(61_000);
        assertTrue(client.saw(Opcodes.SMSG_DEATH_RELEASE_LOC));
        assertTrue(p.y != DEEP_SEA);
        assertTrue(hurts(client).isEmpty());
    }

    /** TP-SL34-747: a ghost has one health, so it would even die again. */
    @Test
    void aGhostFallsAndWalksThroughLavaUnharmed() {
        DeathHandler.killPlayer(client.session(), world);
        client.handle(world, Opcodes.CMSG_REPOP_REQUEST, new byte[0]);
        client.clear();
        fall(40f);
        at(LAVA_POOL, SURFACE + 0.5f, 0);
        run(5_300);
        assertTrue(hurts(client).isEmpty());
        assertTrue(p.ghost);
    }

    /** TP-SL34-328: once a second has passed, and then every two; the client has no bar for it. */
    @Test
    void lavaBurnsAlsoWhoStandsJustAboveIt() {
        at(LAVA_POOL, SURFACE + 0.5f, 0);
        run(5_300);
        assertEquals(3, hurts(client).size());
        for (Hurt h : hurts(client)) {
            assertEquals(LAVA, h.type);
            assertTrue(h.damage >= 605 && h.damage <= 610, "" + h.damage);
        }
        assertTrue(bars().isEmpty());
        client.clear();
        at(LAVA_POOL, SURFACE + 3f, 0);
        run(5_000);
        assertTrue(hurts(client).isEmpty());
    }

    /** TP-SL34-328 */
    @Test
    void fireShieldsHelpAgainstLava() {
        p.shields.addSchoolAbsorb(AURA, 1_000, 4);
        at(LAVA_POOL, 10f, SWIMS);
        run(1_200);
        Hurt first = hurts(client).get(0);
        assertEquals(0, first.damage);
        assertTrue(first.absorbed >= 605);
        assertEquals(HEALTH, p.health());
        wear(AuraEngine.SPELL_AURA_SCHOOL_IMMUNITY, 0, 4);
        client.clear();
        run(10_000);
        assertTrue(hurts(client).isEmpty(), "immune to fire");
    }

    /** TP-SL34-338 */
    @Test
    void fireResistanceHelpsAgainstLava() {
        p.level = 70;
        p.setInt(UpdateFields.UNIT_FIELD_RESISTANCES + 2, 350);
        at(LAVA_POOL, 10f, SWIMS);
        run(1_200);
        Hurt first = hurts(client).get(0);
        int full = first.damage + first.resisted;
        assertTrue(full >= 605 && full <= 610, "" + full);
        assertTrue(first.resisted >= full / 5, "a fifth at least: " + first.resisted);
        assertEquals(HEALTH - first.damage, p.health());
    }

    /** TP-SL34-329 */
    @Test
    void aGameMasterFearsNothing() {
        GmMode.set(world, p, true);
        client.clear();
        fall(100f);
        at(LAVA_POOL, 5f, SWIMS);
        run(5_000);
        assertTrue(hurts(client).isEmpty());
        assertTrue(bars().isEmpty());
    }

    /** TP-SL34-329: the buff itself says how long, the bar only shows it. */
    @Test
    void feignDeathShowsItsOwnBar() {
        p.setFeignDeath(true);
        p.auras.add(new org.tbc.world.entity.Unit.Aura(SpellEngine.FEIGN_DEATH, 360_000, 1, 0,
                world.nowMs() + 360_000));
        run(100);
        Bar bar = bars().get(0);
        assertEquals(FEIGN_BAR, bar.type);
        assertEquals(360_000, bar.duration);
        p.setFeignDeath(false);
        run(100);
        assertEquals(List.of(FEIGN_BAR), stops());
    }

    private record Hurt(int type, int damage, int absorbed, int resisted) {
        private Hurt(int type, int damage, int absorbed) {
            this(type, damage, absorbed, 0);
        }
    }

    private record Bar(int type, int remaining, int duration, int scale) {
    }

    private List<Hurt> hurts(WowClientDouble c) {
        return packets(c, Opcodes.SMSG_ENVIRONMENTALDAMAGELOG).stream().map(WowBuffer::new).map(b -> {
            assertEquals(p.guid, b.getU64());
            Hurt h = new Hurt(b.getU8(), b.getU32(), b.getU32(), b.getU32());
            assertEquals(0, b.remaining());
            return h;
        }).toList();
    }

    private List<Bar> bars() {
        return packets(client, Opcodes.SMSG_START_MIRROR_TIMER).stream().map(WowBuffer::new).map(b -> {
            Bar bar = new Bar(b.getU32(), b.getU32(), b.getU32(), b.getU32());
            assertEquals(0, b.getU8(), "not paused");
            b.getU32();
            assertEquals(0, b.remaining());
            return bar;
        }).toList();
    }

    private List<Integer> stops() {
        return packets(client, Opcodes.SMSG_STOP_MIRROR_TIMER).stream().map(b -> WowClientDouble.u32le(b, 0)).toList();
    }

    private static List<byte[]> packets(WowClientDouble c, int opcode) {
        return IntStream.range(0, c.opcodes.size()).filter(i -> c.opcodes.get(i) == opcode)
                .mapToObj(c.payloads::get).toList();
    }

    /** From a ledge straight down to the dry ground. */
    private void fall(float yards) {
        p.setHealth(HEALTH);
        at(DRY, GROUND + yards, 0);
        client.clear();
        move(Opcodes.MSG_MOVE_HEARTBEAT, DRY, GROUND + yards / 2, MovementInfo.MOVEFLAG_FALLING, 900);
        move(Opcodes.MSG_MOVE_FALL_LAND, DRY, GROUND, 0, 1_400);
    }

    private void at(float y, float z, int flags) {
        move(Opcodes.MSG_MOVE_HEARTBEAT, y, z, flags, 0);
    }

    private void move(int opcode, float y, float z, int flags, int fallTime) {
        MovementInfo m = new MovementInfo();
        m.moveFlags = flags;
        m.x = X;
        m.y = y;
        m.z = z;
        m.fallTime = fallTime;
        WowBuffer b = new WowBuffer(64);
        m.write(b, false, p.guid, 0);
        client.handle(world, opcode, b.array());
    }

    private void wear(int aura, int amount, int misc) {
        world.spells.catalog.putTemplate(AURA, SpellEngine.EFFECT_APPLY_AURA, aura, 1, 0, amount, amount, 100f, 0, 0, 0, 600_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, misc, 0, 0);
        p.spells.add(AURA);
        client.castSpell(world, AURA, 1, 0L);
        assertTrue(p.hasAura(AURA));
        client.clear();
    }

    private void run(int ms) {
        for (int t = 0; t < ms; t += 100) {
            world.advanceMs(100);
            world.tick(100);
            client.session().tick(world, 100);
        }
    }

    private WowClientDouble enter(Account account, String name) {
        WowClientDouble c = new WowClientDouble();
        c.connect(account);
        c.login(world, world.characters.create(account.id(), name, 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr).guid);
        Player who = c.session().player();
        who.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, HEALTH);
        who.setHealth(HEALTH);
        return c;
    }

    /** GridMapFileHeader, flat MHGT, MLIQ with one kind per 33 yards and one level. */
    private static byte[] tile() {
        ByteBuffer b = ByteBuffer.allocate(56 + 16 + 512 + 256).order(ByteOrder.LITTLE_ENDIAN);
        b.put("MAPS".getBytes()).put("s1.4".getBytes());
        b.putInt(0).putInt(0).putInt(40).putInt(16).putInt(56).putInt(784).putInt(0).putInt(0);
        b.put("MHGT".getBytes()).putInt(1).putFloat(GROUND).putFloat(GROUND);
        b.put("MLIQ".getBytes()).put((byte) 2).put((byte) 0).putShort((short) 0);
        b.put((byte) 0).put((byte) 0).put((byte) 128).put((byte) 128).putFloat(SURFACE);
        b.position(b.position() + 512);
        for (int i = 0; i < 256; i++) {
            int column = i % 16;
            b.put((byte) (column < 4 ? 8 : column < 8 ? 2 | 16 : column < 12 ? 1 : 0));
        }
        return b.array();
    }
}
