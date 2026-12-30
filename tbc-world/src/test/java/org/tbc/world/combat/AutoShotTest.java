package org.tbc.world.combat;

import org.tbc.world.world.Account;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.companion.Companion;
import org.tbc.world.companion.CompanionBehavior;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellCastTargets;
import org.tbc.world.world.World;

/** Auto Shot 75 repeats a ranged swing only with a bow and ammo, from 5 to 35 yards. */
class AutoShotTest {
    private static final int BOW = 2507;
    private static final int ARROW = 2512;

    @Test
    void castWhenAutoShotShouldArmRepeatWithoutDamaging() {
        World world = World.inMemory();
        Player hunter = hunter(world);
        Creature target = prey(world, 20f);
        int before = target.health();
        java.util.List<Integer> opcodes = new java.util.ArrayList<>();
        assertTrue(world.spells.cast(hunter, world.map(0, 0), 0L, AutoShot.SPELL_ID, 1,
                unit(target.guid), (op, bytes) -> opcodes.add(op)));
        assertTrue(world.spells.hasAutoRepeat(hunter.guid));
        assertEquals(before, target.health());
        assertEquals(5, arrow(hunter).count);
        assertEquals(target.guid, hunter.victim);
        assertEquals(target.guid, hunter.getGuid(UpdateFields.UNIT_FIELD_TARGET));
        assertTrue(opcodes.contains(org.tbc.world.net.wow8606.Opcodes.SMSG_SPELL_START));
        assertFalse(opcodes.contains(org.tbc.world.net.wow8606.Opcodes.SMSG_ATTACKSTART));
    }

    @Test
    void castWhenAutoShotShouldMakeCompanionsAttackThatTarget() {
        World world = World.inMemory();
        Player hunter = hunter(world);
        Creature prey = prey(world, 20f);
        Pet pet = new Pet();
        pet.guid = 80;
        pet.alive = true;
        Player snap = new Player();
        snap.guid = 8;
        snap.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        snap.setHealth(100);
        Companion companion = new Companion(snap.guid, snap, pet);
        Creature body = new Creature();
        body.guid = pet.guid;
        body.relocate(hunter.x, hunter.y, hunter.z, hunter.o);
        body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        body.setHealth(100);
        companion.setWorldBody(body);
        pet.bindBody(body);
        hunter.companions[0] = companion;
        hunter.companion = companion;
        hunter.pet = pet;
        world.map(0, 0).add(body);

        assertTrue(world.spells.cast(hunter, world.map(0, 0), 0L, AutoShot.SPELL_ID, 1,
                unit(prey.guid), (op, bytes) -> {}));
        CompanionBehavior.tick(world, hunter, 50);

        assertEquals(prey.guid, hunter.victim);
        assertEquals(prey.guid, pet.victim);
        assertTrue(body.inCombat);
    }

    @Test
    void tickWhenInRangeWithAmmoShouldDamageAndSpendOneArrow() {
        World world = World.inMemory();
        Player hunter = hunter(world);
        Creature target = prey(world, 20f);
        world.spells.armAutoRepeat(hunter.guid);
        int before = target.health();
        assertTrue(AutoShot.tick(world, hunter, hunter, target, hunter, (op, bytes) -> {}));
        assertTrue(target.health() < before);
        assertEquals(4, arrow(hunter).count);
        assertTrue(world.spells.hasAutoRepeat(hunter.guid));
    }

    /** TP-SL34-184: Auto Shot never missed. A level 1 has no chance against a level 70. */
    @Test
    void tickWhenTheShotMissesShouldSaySoSpendTheArrowAndStartTheFight(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir)
            throws Exception {
        java.nio.file.Path conf = java.nio.file.Files.writeString(dir.resolve("world.conf"), "TickMetrics = 0\n");
        World world = new World(org.tbc.common.Conf.load(conf, null), null, null, null);
        Player hunter = hunter(world);
        hunter.level = 1;
        Creature target = prey(world, 20f);
        target.level = 70;
        world.spells.armAutoRepeat(hunter.guid);
        java.util.List<Integer> opcodes = new java.util.ArrayList<>();
        assertTrue(AutoShot.tick(world, hunter, hunter, target, hunter, (op, bytes) -> opcodes.add(op)));
        assertEquals(200, target.health());
        assertTrue(opcodes.contains(org.tbc.world.net.wow8606.Opcodes.SMSG_SPELL_GO));
        assertFalse(opcodes.contains(org.tbc.world.net.wow8606.Opcodes.SMSG_SPELLNONMELEEDAMAGELOG));
        assertEquals(4, arrow(hunter).count);
        assertTrue(target.inCombat);
    }

    @Test
    void tickWhenSelectionHasNoMeleeVictimShouldHitSpendAmmoAndPull() {
        World world = World.inMemory();
        Player hunter = hunter(world);
        Creature target = prey(world, 20f);
        hunter.victim = 0;
        hunter.selection = target.guid;
        world.spells.armAutoRepeat(hunter.guid);
        java.util.List<Integer> opcodes = new java.util.ArrayList<>();
        assertTrue(AutoShot.tick(world, hunter, hunter, null, hunter, (op, bytes) -> opcodes.add(op)));
        assertTrue(target.health() < 200);
        assertEquals(4, arrow(hunter).count);
        assertTrue(target.inCombat);
        assertEquals(hunter.guid, target.victim);
        assertEquals(target.guid, hunter.foeGuid());
        assertTrue(opcodes.contains(org.tbc.world.net.wow8606.Opcodes.SMSG_SPELLNONMELEEDAMAGELOG));
        assertTrue(opcodes.contains(org.tbc.world.net.wow8606.Opcodes.SMSG_UPDATE_OBJECT)
                || opcodes.contains(org.tbc.world.net.wow8606.Opcodes.SMSG_COMPRESSED_UPDATE_OBJECT));
    }

    @Test
    void tickWhenTimerElapsesShouldShootAgainAndSpendAnotherArrow() {
        World world = World.inMemory();
        Player hunter = hunter(world);
        Creature target = prey(world, 20f);
        hunter.selection = target.guid;
        world.spells.armAutoRepeat(hunter.guid);
        assertTrue(AutoShot.tick(world, hunter, hunter, null, hunter, (op, bytes) -> {}));
        int afterFirst = target.health();
        assertEquals(4, arrow(hunter).count);
        assertFalse(AutoShot.tick(world, hunter, hunter, null, hunter, (op, bytes) -> {}));
        world.advanceMs(2000);
        assertTrue(AutoShot.tick(world, hunter, hunter, null, hunter, (op, bytes) -> {}));
        assertTrue(target.health() < afterFirst);
        assertEquals(3, arrow(hunter).count);
        assertTrue(world.spells.hasAutoRepeat(hunter.guid));
    }

    @Test
    void aCriticalShotShouldDoubleAndLightKillCommand() {
        World world = World.inMemory();
        Player hunter = hunter(world);
        hunter.clazz = Player.CLASS_HUNTER;
        Creature target = prey(world, 20f);
        target.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 10_000);
        target.setHealth(10_000);
        world.spells.armAutoRepeat(hunter.guid);
        assertTrue(AutoShot.tick(world, hunter, hunter, target, hunter, (op, bytes) -> {}));
        int plain = 10_000 - target.health();
        assertFalse(hunter.states.hasAuraState(Reactives.HUNTER_CRIT));
        hunter.setFloat(UpdateFields.PLAYER_RANGED_CRIT_PERCENTAGE, 200f);
        world.advanceMs(2000);
        assertTrue(AutoShot.tick(world, hunter, hunter, target, hunter, (op, bytes) -> {}));
        assertTrue(10_000 - target.health() - plain > plain * 3 / 2);
        assertTrue(hunter.states.hasAuraState(Reactives.HUNTER_CRIT));
    }

    @Test
    void tickWhenInsideMinimumRangeShouldSpendNothing() {
        World world = World.inMemory();
        Player hunter = hunter(world);
        Creature target = prey(world, 2f);
        world.spells.armAutoRepeat(hunter.guid);
        int before = target.health();
        assertFalse(AutoShot.tick(world, hunter, hunter, target, hunter, (op, bytes) -> {}));
        assertEquals(before, target.health());
        assertEquals(5, arrow(hunter).count);
        assertTrue(world.spells.hasAutoRepeat(hunter.guid));
    }

    @Test
    void tickWhenAmmoIsGoneShouldClearTheRepeat() {
        World world = World.inMemory();
        Player hunter = hunter(world);
        arrow(hunter).count = 0;
        Creature target = prey(world, 20f);
        world.spells.armAutoRepeat(hunter.guid);
        int before = target.health();
        assertFalse(AutoShot.tick(world, hunter, hunter, target, hunter, (op, bytes) -> {}));
        assertEquals(before, target.health());
        assertFalse(world.spells.hasAutoRepeat(hunter.guid));
    }

    @Test
    void tickWhenBeyondMaximumRangeShouldSpendNothing() {
        World world = World.inMemory();
        Player hunter = hunter(world);
        Creature target = prey(world, 40f);
        world.spells.armAutoRepeat(hunter.guid);
        assertFalse(AutoShot.tick(world, hunter, hunter, target, hunter, (op, bytes) -> {}));
        assertEquals(200, target.health());
        assertEquals(5, arrow(hunter).count);
        assertTrue(world.spells.hasAutoRepeat(hunter.guid));
    }

    @Test
    void tickWhenNoRangedWeaponShouldClearTheRepeat() {
        World world = World.inMemory();
        Player hunter = hunter(world);
        hunter.items.remove(11);
        Creature target = prey(world, 20f);
        world.spells.armAutoRepeat(hunter.guid);
        assertFalse(AutoShot.tick(world, hunter, hunter, target, hunter, (op, bytes) -> {}));
        assertEquals(200, target.health());
        assertEquals(5, arrow(hunter).count);
        assertFalse(world.spells.hasAutoRepeat(hunter.guid));
    }

    @Test
    void tickWhenCompanionHasAmmoShouldShootWithoutClosingToMelee() {
        World world = World.inMemory();
        Player owner = new Player();
        owner.guid = 1;
        owner.relocate(20f, 0f, 0f, 0f);
        world.map(0, 0).add(owner);
        Player snap = hunter(world);
        snap.guid = 8;
        Pet pet = new Pet();
        pet.guid = 80;
        pet.alive = true;
        Companion companion = new Companion(snap.guid, snap, pet);
        Creature body = new Creature();
        body.guid = pet.guid;
        body.relocate(20f, 0f, 0f, 0f);
        body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        body.setHealth(100);
        companion.setWorldBody(body);
        pet.bindBody(body);
        owner.companions[0] = companion;
        owner.companion = companion;
        owner.pet = pet;
        world.map(0, 0).add(body);
        Creature prey = prey(world, 0f);
        owner.victim = prey.guid;
        int before = prey.health();
        double start = body.distance2d(prey);

        CompanionBehavior.tick(world, owner, 50);

        assertTrue(prey.health() < before, "autoshot should hit from range");
        assertTrue(body.distance2d(prey) > AutoShot.MIN_RANGE);
        assertEquals(start, body.distance2d(prey), 0.5);
        assertEquals(4, arrow(snap).count);
        assertTrue(prey.inCombat, "the shot must pull the creature");
        assertEquals(body.guid, prey.victim);
        assertTrue(prey.threatManager.threatOf(body) > 0f);
    }

    @Test
    void tickWhenCompanionBarHasAutoShotAndRaptorStrikeShouldShootFromRange() {
        World world = World.inMemory();
        Player owner = new Player();
        owner.guid = 1;
        owner.relocate(20f, 0f, 0f, 0f);
        world.map(0, 0).add(owner);
        Player snap = hunter(world);
        snap.guid = 8;
        snap.clazz = Player.CLASS_HUNTER;
        snap.setInt(UpdateFields.UNIT_FIELD_POWER1, 100);
        snap.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 100);
        Pet pet = new Pet();
        pet.guid = 80;
        pet.alive = true;
        pet.spells.add(2973);
        pet.spells.add(AutoShot.SPELL_ID);
        pet.actionBar[3] = 2973 | (org.tbc.world.session.PetHandler.ACT_ENABLED << 24);
        pet.actionBar[4] = AutoShot.SPELL_ID | (org.tbc.world.session.PetHandler.ACT_ENABLED << 24);
        Companion companion = new Companion(snap.guid, snap, pet);
        Creature body = new Creature();
        body.guid = pet.guid;
        body.relocate(20f, 0f, 0f, 0f);
        body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        body.setHealth(100);
        companion.setWorldBody(body);
        pet.bindBody(body);
        owner.companions[0] = companion;
        owner.companion = companion;
        owner.pet = pet;
        world.map(0, 0).add(body);
        Creature prey = prey(world, 0f);
        owner.victim = prey.guid;
        int before = prey.health();
        double start = body.distance2d(prey);

        CompanionBehavior.tick(world, owner, 50);

        assertTrue(prey.health() < before, "hunter companion with Auto Shot on the bar must shoot");
        assertEquals(4, arrow(snap).count);
        assertTrue(body.distance2d(prey) > AutoShot.MIN_RANGE);
        assertEquals(start, body.distance2d(prey), 0.5);
    }

    @Test
    void sessionTickWhenHunterCastsAutoShotShouldShootThenMeleeWhenPreyCloses() {
        World world = World.inMemory();
        org.tbc.world.session.PacketSink sink = new org.tbc.world.session.PacketSink() {
            @Override
            public void send(int opcode, byte[] payload) {
            }

            @Override
            public void close() {
            }
        };
        org.tbc.world.session.WorldSession session = new org.tbc.world.session.WorldSession(sink, 1);
        Account acc = new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
        session.injectAccount(acc);
        Player created = world.characters.create(acc.id(), "Barlan", 3, Player.CLASS_HUNTER, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        WowBuffer login = new WowBuffer(8);
        login.putU64(created.guid);
        session.handle(world, org.tbc.world.net.wow8606.Opcodes.CMSG_PLAYER_LOGIN, login.array());
        Player hunter = session.player();
        hunter.spells.add(AutoShot.SPELL_ID);
        hunter.items.clear();
        Item bow = new Item(11, BOW);
        bow.bag = 0;
        bow.slot = Player.EQUIPMENT_SLOT_RANGED;
        bow.itemClass = Player.ITEM_CLASS_WEAPON;
        bow.subClass = AutoShot.SUBCLASS_BOW;
        bow.dmgMin = 10f;
        bow.dmgMax = 10f;
        bow.delay = 2000;
        hunter.items.put(11, bow);
        Item arrows = new Item(12, ARROW);
        arrows.bag = 0;
        arrows.slot = 23;
        arrows.itemClass = AutoShot.ITEM_CLASS_PROJECTILE;
        arrows.subClass = AutoShot.SUBCLASS_ARROW;
        arrows.count = 5;
        hunter.items.put(12, arrows);
        hunter.setInt(UpdateFields.PLAYER_AMMO_ID, ARROW);
        hunter.setInt(UpdateFields.UNIT_FIELD_RANGEDATTACKTIME, 2000);
        hunter.setFloat(UpdateFields.UNIT_FIELD_MINDAMAGE, 9f);
        hunter.setFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE, 9f);
        Creature prey = prey(world, hunter.x + 20f);
        prey.relocate(hunter.x + 20f, hunter.y, hunter.z, 0f);
        WowBuffer select = new WowBuffer(8);
        select.putU64(prey.guid);
        session.handle(world, org.tbc.world.net.wow8606.Opcodes.CMSG_SET_SELECTION, select.array());
        WowBuffer cast = new WowBuffer(16);
        cast.putU32(AutoShot.SPELL_ID);
        cast.putU8(1);
        cast.putU32(SpellCastTargets.UNIT);
        cast.putPackedGuid(prey.guid);
        session.handle(world, org.tbc.world.net.wow8606.Opcodes.CMSG_CAST_SPELL, cast.array());
        int before = prey.health();

        session.tick(world, 50);
        assertEquals(before, prey.health(), "the bow is not up yet");
        world.advanceMs(500);
        session.tick(world, 500);

        assertTrue(prey.health() < before, "played hunter Auto Shot must damage from 20 yards");
        assertEquals(4, hunter.items.get(12).count);
        int afterShot = prey.health();

        prey.relocate(hunter.x + 2f, hunter.y, hunter.z, 0f);
        session.tick(world, 2000);

        assertTrue(prey.health() < afterShot, "played hunter must melee when the prey closes");
        assertEquals(4, hunter.items.get(12).count, "melee must not spend an arrow");
    }

    @Test
    void tickWhenCompanionIsInMeleeShouldSwingAndStillPull() {
        World world = World.inMemory();
        Player owner = new Player();
        owner.guid = 1;
        owner.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        owner.setHealth(100);
        owner.relocate(0f, 0f, 0f, 0f);
        world.map(0, 0).add(owner);
        Player snap = hunter(world);
        snap.guid = 8;
        Pet pet = new Pet();
        pet.guid = 80;
        pet.alive = true;
        Companion companion = new Companion(snap.guid, snap, pet);
        Creature body = new Creature();
        body.guid = pet.guid;
        body.relocate(0f, 0f, 0f, 0f);
        body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        body.setHealth(100);
        body.setFloat(UpdateFields.UNIT_FIELD_MINDAMAGE, 9f);
        body.setFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE, 9f);
        companion.setWorldBody(body);
        pet.bindBody(body);
        owner.companions[0] = companion;
        owner.companion = companion;
        owner.pet = pet;
        world.map(0, 0).add(body);
        Creature prey = prey(world, 2f);
        owner.victim = prey.guid;

        CompanionBehavior.tick(world, owner, 50);

        assertEquals(5, arrow(snap).count, "melee does not spend a shot");
        assertTrue(prey.health() < 200);
        assertTrue(prey.inCombat);
        assertEquals(body.guid, prey.victim);
        assertTrue(prey.threatManager.threatOf(body) > 0f);
    }

    @Test
    void switchRangeWhenCreatureClosesShouldMeleeAndResumeAutoShotWhenItLeaves() {
        World world = World.inMemory();
        Player hunter = hunter(world);
        Creature prey = prey(world, 2f);
        hunter.selection = prey.guid;
        world.spells.armAutoRepeat(hunter.guid);
        java.util.List<Integer> opcodes = new java.util.ArrayList<>();
        assertEquals(AutoShot.RANGE_MELEE, AutoShot.switchRange(world, hunter, (op, bytes) -> opcodes.add(op)));
        assertEquals(prey.guid, hunter.victim);
        assertEquals(5, arrow(hunter).count);
        assertTrue(opcodes.contains(org.tbc.world.net.wow8606.Opcodes.SMSG_ATTACKSTART));

        prey.relocate(20f, 0f, 0f, 0f);
        assertEquals(AutoShot.RANGE_SHOT, AutoShot.switchRange(world, hunter, (op, bytes) -> opcodes.add(op)));
        assertEquals(prey.guid, hunter.victim);
        assertEquals(prey.guid, hunter.getGuid(UpdateFields.UNIT_FIELD_TARGET));
        assertTrue(opcodes.contains(org.tbc.world.net.wow8606.Opcodes.SMSG_ATTACKSTOP));
        assertTrue(AutoShot.tick(world, hunter, hunter, null, hunter, (op, bytes) -> {}));
        assertEquals(4, arrow(hunter).count);
        assertTrue(prey.health() < 200);
    }

    @Test
    void tickWhenCompanionHasNoAmmoShouldChaseIntoMelee() {
        World world = World.inMemory();
        Player owner = new Player();
        owner.guid = 1;
        owner.relocate(20f, 0f, 0f, 0f);
        world.map(0, 0).add(owner);
        Player snap = hunter(world);
        snap.guid = 8;
        snap.setInt(UpdateFields.PLAYER_AMMO_ID, 0);
        Pet pet = new Pet();
        pet.guid = 80;
        pet.alive = true;
        Companion companion = new Companion(snap.guid, snap, pet);
        Creature body = new Creature();
        body.guid = pet.guid;
        body.relocate(20f, 0f, 0f, 0f);
        body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        body.setHealth(100);
        companion.setWorldBody(body);
        pet.bindBody(body);
        owner.companions[0] = companion;
        owner.companion = companion;
        owner.pet = pet;
        world.map(0, 0).add(body);
        Creature prey = prey(world, 0f);
        owner.victim = prey.guid;

        CompanionBehavior.tick(world, owner, 50);

        assertEquals(org.tbc.world.ai.MotionMaster.CHASE, body.motion.type());
        assertTrue(body.motion.chaseDistance() < AutoShot.MIN_RANGE);
    }

    @Test
    void equipCarriedAmmoWhenBowAndArrowsInBagShouldSetTheAmmoId() {
        World world = World.inMemory();
        Player hunter = hunter(world);
        hunter.clazz = Player.CLASS_HUNTER;
        hunter.setInt(UpdateFields.PLAYER_AMMO_ID, 0);

        AutoShot.equipCarriedAmmo(world, hunter);

        assertEquals(ARROW, hunter.getInt(UpdateFields.PLAYER_AMMO_ID));
        assertTrue(AutoShot.canShoot(world, hunter));
    }

    @Test
    void ammoCountShouldSumEveryFittingStackWhateverTheAmmoId() {
        World world = World.inMemory();
        Player hunter = hunter(world);
        Item more = new Item(13, ARROW + 1);
        more.bag = 0;
        more.slot = 24;
        more.itemClass = AutoShot.ITEM_CLASS_PROJECTILE;
        more.subClass = AutoShot.SUBCLASS_ARROW;
        more.count = 200;
        hunter.items.put(13, more);
        Item bullets = new Item(14, ARROW + 2);
        bullets.itemClass = AutoShot.ITEM_CLASS_PROJECTILE;
        bullets.subClass = AutoShot.SUBCLASS_BULLET;
        bullets.count = 1000;
        hunter.items.put(14, bullets);

        assertEquals(205, AutoShot.ammoCount(world, hunter));
        hunter.setInt(UpdateFields.PLAYER_AMMO_ID, 0);
        assertEquals(205, AutoShot.ammoCount(world, hunter), "unset ammo id is not 'empty'");
        hunter.items.remove(11);
        assertEquals(-1, AutoShot.ammoCount(world, hunter), "no ranged weapon");
    }

    @Test
    void equipCarriedAmmoWhenOnlyBulletsForABowShouldLeaveTheSlotEmpty() {
        World world = World.inMemory();
        Player hunter = hunter(world);
        hunter.setInt(UpdateFields.PLAYER_AMMO_ID, 0);
        for (Item it : hunter.items.values()) {
            if (it.entry == ARROW) {
                it.subClass = AutoShot.SUBCLASS_BULLET;
            }
        }

        AutoShot.equipCarriedAmmo(world, hunter);

        assertEquals(0, hunter.getInt(UpdateFields.PLAYER_AMMO_ID));
        assertFalse(AutoShot.canShoot(world, hunter));
    }

    @Test
    void castWhenAutoShotShouldSheathRangedAndStartWithAmmoWithoutMeleeAttack() {
        World world = World.inMemory();
        Player hunter = hunter(world);
        Creature target = prey(world, 20f);
        java.util.List<Integer> opcodes = new java.util.ArrayList<>();
        java.util.Map<Integer, byte[]> last = new java.util.LinkedHashMap<>();
        assertTrue(world.spells.cast(hunter, world.map(0, 0), 0L, AutoShot.SPELL_ID, 1,
                unit(target.guid), (op, bytes) -> {
                    opcodes.add(op);
                    last.put(op, bytes);
                }));
        assertEquals(2, hunter.getInt(UpdateFields.UNIT_FIELD_BYTES_2) & 0xFF,
                "Auto Shot start must draw the ranged weapon");
        assertTrue(opcodes.contains(org.tbc.world.net.wow8606.Opcodes.SMSG_SPELL_START));
        assertFalse(opcodes.contains(org.tbc.world.net.wow8606.Opcodes.SMSG_ATTACKSTART),
                "Auto Shot must not start a melee swing");
        assertAmmoStart(last.get(org.tbc.world.net.wow8606.Opcodes.SMSG_SPELL_START), hunter.guid, target.guid);
        assertEquals(target.guid, hunter.victim);
    }

    @Test
    void tickWhenAutoShotShouldSendStartAndGoWithAmmo() {
        World world = World.inMemory();
        Player hunter = hunter(world);
        Creature target = prey(world, 20f);
        hunter.selection = target.guid;
        world.spells.armAutoRepeat(hunter.guid);
        java.util.List<Integer> opcodes = new java.util.ArrayList<>();
        java.util.Map<Integer, byte[]> last = new java.util.LinkedHashMap<>();
        assertTrue(AutoShot.tick(world, hunter, hunter, target, hunter, (op, bytes) -> {
            opcodes.add(op);
            last.put(op, bytes);
        }));
        assertTrue(opcodes.contains(org.tbc.world.net.wow8606.Opcodes.SMSG_SPELL_START));
        assertTrue(opcodes.contains(org.tbc.world.net.wow8606.Opcodes.SMSG_SPELL_GO));
        assertAmmoStart(last.get(org.tbc.world.net.wow8606.Opcodes.SMSG_SPELL_START), hunter.guid, target.guid);
        assertAmmoGo(last.get(org.tbc.world.net.wow8606.Opcodes.SMSG_SPELL_GO), hunter.guid, target.guid);
        assertEquals(2, hunter.getInt(UpdateFields.UNIT_FIELD_BYTES_2) & 0xFF);
    }

    @Test
    void nearbyPlayerWhenHunterAutoShotsShouldSeeStartGoAndRangedSheath() {
        World world = World.inMemory();
        Player hunter = hunter(world);
        Creature target = prey(world, 20f);
        Player observer = new Player();
        observer.guid = 5;
        observer.relocate(2f, 0f, 0f, 0f);
        observer.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        observer.setHealth(100);
        java.util.List<Integer> seen = new java.util.ArrayList<>();
        observer.session = new org.tbc.world.session.WorldSession(new org.tbc.world.session.PacketSink() {
            @Override
            public void send(int opcode, byte[] payload) {
                seen.add(opcode);
            }

            @Override
            public void close() {
            }
        }, 2);
        world.map(0, 0).add(observer);
        hunter.selection = target.guid;
        assertTrue(world.spells.cast(hunter, world.map(0, 0), 0L, AutoShot.SPELL_ID, 1,
                unit(target.guid), (op, bytes) -> {}));
        assertTrue(AutoShot.tick(world, hunter, hunter, target, hunter, (op, bytes) -> {}));
        assertTrue(seen.contains(org.tbc.world.net.wow8606.Opcodes.SMSG_SPELL_START),
                "nearby player must see Auto Shot START");
        assertTrue(seen.contains(org.tbc.world.net.wow8606.Opcodes.SMSG_SPELL_GO),
                "nearby player must see Auto Shot GO");
        assertTrue(seen.contains(org.tbc.world.net.wow8606.Opcodes.SMSG_UPDATE_OBJECT)
                || seen.contains(org.tbc.world.net.wow8606.Opcodes.SMSG_COMPRESSED_UPDATE_OBJECT),
                "nearby player must see ranged sheath VALUES");
    }

    @Test
    void tickWhenCompanionHunterShootsShouldSheathRangedAndSendAmmoStart() {
        World world = World.inMemory();
        Player owner = new Player();
        owner.guid = 1;
        owner.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        owner.setHealth(100);
        owner.relocate(20f, 0f, 0f, 0f);
        world.map(0, 0).add(owner);
        Player snap = hunter(world);
        snap.guid = 8;
        snap.clazz = Player.CLASS_HUNTER;
        Pet pet = new Pet();
        pet.guid = 80;
        pet.alive = true;
        pet.spells.add(AutoShot.SPELL_ID);
        pet.actionBar[4] = AutoShot.SPELL_ID | (org.tbc.world.session.PetHandler.ACT_ENABLED << 24);
        Companion companion = new Companion(snap.guid, snap, pet);
        Creature body = new Creature();
        body.guid = pet.guid;
        body.relocate(20f, 0f, 0f, 0f);
        body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        body.setHealth(100);
        body.setInt(UpdateFields.UNIT_FIELD_BYTES_2, 1);
        companion.setWorldBody(body);
        pet.bindBody(body);
        owner.companions[0] = companion;
        owner.companion = companion;
        owner.pet = pet;
        world.map(0, 0).add(body);
        Creature prey = prey(world, 0f);
        owner.victim = prey.guid;
        java.util.List<Integer> opcodes = new java.util.ArrayList<>();
        owner.session = new org.tbc.world.session.WorldSession(new org.tbc.world.session.PacketSink() {
            @Override
            public void send(int opcode, byte[] payload) {
                opcodes.add(opcode);
            }

            @Override
            public void close() {
            }
        }, 1);

        CompanionBehavior.tick(world, owner, 50);

        assertEquals(2, body.getInt(UpdateFields.UNIT_FIELD_BYTES_2) & 0xFF,
                "companion hunter Auto Shot must draw the ranged weapon");
        assertTrue(opcodes.contains(org.tbc.world.net.wow8606.Opcodes.SMSG_SPELL_START));
        assertTrue(opcodes.contains(org.tbc.world.net.wow8606.Opcodes.SMSG_SPELL_GO));
    }

    @Test
    void cancelWhenAutoShotArmedShouldRestoreUnarmedSheath() {
        World world = World.inMemory();
        org.tbc.world.session.WorldSession session = new org.tbc.world.session.WorldSession(
                new org.tbc.world.session.PacketSink() {
                    @Override
                    public void send(int opcode, byte[] payload) {
                    }

                    @Override
                    public void close() {
                    }
                }, 1);
        Account acc = new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
        session.injectAccount(acc);
        Player created = world.characters.create(acc.id(), "Barlan", 3, Player.CLASS_HUNTER, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        WowBuffer login = new WowBuffer(8);
        login.putU64(created.guid);
        session.handle(world, org.tbc.world.net.wow8606.Opcodes.CMSG_PLAYER_LOGIN, login.array());
        Player hunter = session.player();
        hunter.spells.add(AutoShot.SPELL_ID);
        hunter.items.clear();
        Item bow = new Item(11, BOW);
        bow.bag = 0;
        bow.slot = Player.EQUIPMENT_SLOT_RANGED;
        bow.itemClass = Player.ITEM_CLASS_WEAPON;
        bow.subClass = AutoShot.SUBCLASS_BOW;
        hunter.items.put(11, bow);
        Item arrows = new Item(12, ARROW);
        arrows.bag = 0;
        arrows.slot = 23;
        arrows.itemClass = AutoShot.ITEM_CLASS_PROJECTILE;
        arrows.subClass = AutoShot.SUBCLASS_ARROW;
        arrows.count = 5;
        hunter.items.put(12, arrows);
        hunter.setInt(UpdateFields.PLAYER_AMMO_ID, ARROW);
        hunter.setInt(UpdateFields.UNIT_FIELD_RANGEDATTACKTIME, 2000);
        Creature prey = prey(world, hunter.x + 20f);
        prey.relocate(hunter.x + 20f, hunter.y, hunter.z, 0f);
        WowBuffer select = new WowBuffer(8);
        select.putU64(prey.guid);
        session.handle(world, org.tbc.world.net.wow8606.Opcodes.CMSG_SET_SELECTION, select.array());
        WowBuffer cast = new WowBuffer(16);
        cast.putU32(AutoShot.SPELL_ID);
        cast.putU8(1);
        cast.putU32(SpellCastTargets.UNIT);
        cast.putPackedGuid(prey.guid);
        session.handle(world, org.tbc.world.net.wow8606.Opcodes.CMSG_CAST_SPELL, cast.array());
        assertTrue(world.spells.hasAutoRepeat(hunter.guid), "session cast must arm Auto Shot");
        assertEquals(2, hunter.getInt(UpdateFields.UNIT_FIELD_BYTES_2) & 0xFF);
        session.handle(world, org.tbc.world.net.wow8606.Opcodes.CMSG_CANCEL_AUTO_REPEAT_SPELL, new byte[0]);
        assertFalse(world.spells.hasAutoRepeat(hunter.guid));
        assertEquals(0, hunter.getInt(UpdateFields.UNIT_FIELD_BYTES_2) & 0xFF,
                "stopping Auto Shot must sheathe weapons");
    }

    private static void assertAmmoStart(byte[] payload, long caster, long target) {
        WowBuffer b = new WowBuffer(payload);
        assertEquals(caster, b.getPackedGuid());
        assertEquals(caster, b.getPackedGuid());
        assertEquals(AutoShot.SPELL_ID, b.getU32());
        b.getU8();
        assertEquals(0x22, b.getU16(), "START flags UNKNOWN2|AMMO");
        b.getU32();
        assertEquals(SpellCastTargets.UNIT, b.getU32());
        assertEquals(target, b.getPackedGuid());
        assertEquals(5996, b.getU32());
        assertEquals(24, b.getU32());
    }

    private static void assertAmmoGo(byte[] payload, long caster, long target) {
        WowBuffer b = new WowBuffer(payload);
        assertEquals(caster, b.getPackedGuid());
        assertEquals(caster, b.getPackedGuid());
        assertEquals(AutoShot.SPELL_ID, b.getU32());
        assertEquals(0x120, b.getU16(), "GO flags UNKNOWN9|AMMO");
        b.getU32();
        assertEquals(1, b.getU8());
        assertEquals(target, b.getU64());
        assertEquals(0, b.getU8());
        assertEquals(SpellCastTargets.UNIT, b.getU32());
        assertEquals(target, b.getPackedGuid());
        assertEquals(5996, b.getU32());
        assertEquals(24, b.getU32());
    }

    private static Player hunter(World world) {
        Player p = new Player();
        p.guid = 4;
        p.spells.add(AutoShot.SPELL_ID);
        p.relocate(0f, 0f, 0f, 0f);
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        p.setHealth(100);
        p.setInt(UpdateFields.UNIT_FIELD_RANGEDATTACKTIME, 2000);
        Item bow = new Item(11, BOW);
        bow.bag = 0;
        bow.slot = Player.EQUIPMENT_SLOT_RANGED;
        bow.itemClass = Player.ITEM_CLASS_WEAPON;
        bow.subClass = AutoShot.SUBCLASS_BOW;
        bow.dmgMin = 10f;
        bow.dmgMax = 10f;
        bow.delay = 2000;
        p.items.put(11, bow);
        Item arrows = new Item(12, ARROW);
        arrows.bag = 0;
        arrows.slot = 23;
        arrows.itemClass = AutoShot.ITEM_CLASS_PROJECTILE;
        arrows.subClass = AutoShot.SUBCLASS_ARROW;
        arrows.count = 5;
        p.items.put(12, arrows);
        p.setInt(UpdateFields.PLAYER_AMMO_ID, ARROW);
        world.map(0, 0).add(p);
        return p;
    }

    private static Creature prey(World world, float x) {
        Creature c = new Creature();
        c.guid = 90;
        c.relocate(x, 0f, 0f, 0f);
        c.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        c.setHealth(200);
        world.map(0, 0).add(c);
        return c;
    }

    private static Item arrow(Player hunter) {
        return hunter.items.get(12);
    }

    private static WowBuffer unit(long guid) {
        WowBuffer b = new WowBuffer(16);
        b.putU32(SpellCastTargets.UNIT);
        b.putPackedGuid(guid);
        return b;
    }
}
