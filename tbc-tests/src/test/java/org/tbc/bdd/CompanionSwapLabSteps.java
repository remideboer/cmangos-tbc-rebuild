package org.tbc.bdd;

import io.cucumber.java.After;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import org.tbc.common.Conf;
import org.tbc.common.DbPool;
import org.tbc.common.WowBuffer;
import org.tbc.world.companion.CompanionService;
import org.tbc.world.content.Content;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.CompanionSwapLab;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.nio.file.Path;
import java.util.HashMap;

import static org.junit.jupiter.api.Assertions.*;

/** Checks the candidate server traffic only. No simulated 8606 acknowledgment. */
public class CompanionSwapLabSteps {
    private final WowClientDouble client = new WowClientDouble();
    private World world;
    private CompanionSwapLab lab;
    private long warrior;
    private long mage;
    private long warriorItem;
    /** Entered through the loading screen of Play, not through the character screen. */
    private boolean playedOn;
    private long pet;
    private byte[] companionPose;
    private float berylX;
    private float berylY;

    @Given("an isolated warrior with a summoned mage and distinct wallets")
    public void enterLab() {
        world = World.inMemory();
        lab = new CompanionSwapLab(world, 1);
        loginAndSummon();
    }

    @Given("the original offline wire replay with a warrior and summoned mage")
    public void enterReplay() {
        world = World.inMemory();
        lab = CompanionSwapLab.wireReplay(world, 1);
        loginAndSummon();
    }

    @Given("Alder has summoned Beryl on the login-backed lab")
    public void enterLoginBackedLab() throws Exception {
        var config = getClass().getResource("/companion-swap-lab.conf");
        var conf = Conf.load(Path.of(config.toURI()), null);
        world = new World(conf, new DbPool("jdbc:h2:mem:swap_guard", "sa", "", "swap-guard"), null, null);
        lab = new CompanionSwapLab(world, 1);
        loginAndSummon();
    }

    @After("@tp-comp-swap-003 or @tp-comp-swap-004")
    public void closeLabLogin() {
        world.login.close();
    }

    @When("the one-way replay is requested on the interactive lab")
    public void requestInteractiveReplay() {
        client.clear();
        var refusal = assertThrows(IllegalStateException.class, lab::presentMage);
        assertTrue(refusal.getMessage().contains("offline"), refusal.getMessage());
    }

    @Then("the lab refuses without sending packets")
    public void noSwapTraffic() {
        assertTrue(client.opcodes.isEmpty(), "refusal must precede dismissal and player changes");
    }

    @Then("Alder can still dismiss the original summoned Beryl")
    public void dismissOriginalCompanion() {
        assertEquals(CompanionService.OK_DISMISS, world.companions.dismiss(world, client.session().player()));
        assertEquals(pet, new WowBuffer(client.payload(Opcodes.SMSG_DESTROY_OBJECT)).getU64());
    }

    private void loginAndSummon() {
        world.addSession(client.connect(new Account(1, "LAB", new byte[40], 0, 1, "Win", "x86")));
        warrior = guid("Alder");
        mage = guid("Beryl");
        client.login(world, warrior);
        assertModel(1, 1, 0, 49);
        assertFirstButton(SpellEngine.HEROIC_STRIKE);
        assertEquals(0, WowClientDouble.u32le(client.payload(Opcodes.SMSG_ACTION_BUTTONS), 5 * Integer.BYTES));
        warriorItem = backpackItem();
        client.clear();
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, client.session().player(), "Beryl"));
        pet = new WowBuffer(client.payload(Opcodes.SMSG_PET_SPELLS)).getU64();
        assertNotEquals(0, pet);
        assertNotEquals(warrior, pet);
        assertNotEquals(mage, pet);
    }

    private long guid(String name) {
        return world.characters.enumAccount(1, world.objectMgr).stream()
                .filter(p -> p.name.equals(name)).findFirst().orElseThrow().guid;
    }

    @When("the lab presents the mage as the new player")
    public void presentMage() {
        client.clear();
        lab.presentMage();
    }

    @Given("an isolated warrior with a summoned mage on the left and a priest on the right")
    public void lineupOfThree() {
        enterLab();
        Player owner = client.session().player();
        world.characters.create(1, "Cade", 1, Player.CLASS_PRIEST, 0, 1, 1, 1, 1, 0, world.objectMgr);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Cade", 1));
        var beryl = CompanionService.companionAt(owner, 0).worldBody();
        berylX = beryl.x;
        berylY = beryl.y;
    }

    @Then("the client is told Beryl's name after her action bar")
    public void playedNameAfterButtons() {
        int buttons = client.opcodes.indexOf(Opcodes.SMSG_ACTION_BUTTONS);
        int played = -1;
        for (int i = 0; i < client.opcodes.size(); i++) {
            if (client.opcodes.get(i) != Opcodes.SMSG_MESSAGECHAT) {
                continue;
            }
            WowBuffer packet = new WowBuffer(client.payloads.get(i));
            packet.getU8();
            packet.getU32();
            packet.getU64();
            packet.getU32();
            packet.getU64();
            packet.getU32();
            if ("CompanionBar\tPlayed;Beryl".equals(packet.getCString())) {
                played = i;
                break;
            }
        }
        assertTrue(buttons >= 0, "action bar packet");
        assertTrue(played > buttons, "name repaint follows the new action bar");
    }

    @Then("Beryl stands where she was, Alder is on her right, and the priest is still right of Alder")
    public void lineupHeld() {
        for (int i = 0; i < 20; i++) {
            world.tick(50);
        }
        Player beryl = client.session().player();
        assertEquals(mage, beryl.guid);
        assertEquals(berylX, beryl.x, 0.2f);
        assertEquals(berylY, beryl.y, 0.2f);
        var alder = companionNamed(beryl, "Alder").worldBody();
        var cade = companionNamed(beryl, "Cade").worldBody();
        assertNearRightRear(beryl, alder.x, alder.y, CompanionService.FOLLOW_DIST, "Alder");
        assertNearRightRear(beryl, cade.x, cade.y, 2f * CompanionService.FOLLOW_DIST, "priest");
        assertTrue(rightward(beryl, cade.x, cade.y) > rightward(beryl, alder.x, alder.y),
                "priest stays right of Alder");
    }

    /** Within follow arrival of the trailing-V slot {@code yards} on the owner's right. */
    private static void assertNearRightRear(Player owner, float x, float y, float yards, String who) {
        float[] slot = rightRear(owner, yards);
        float miss = (float) Math.hypot(x - slot[0], y - slot[1]);
        assertTrue(miss <= 0.8f, who + " stands on the right-rear ray, miss=" + miss);
        assertTrue(rightward(owner, x, y) > 0f, who + " is on the right");
    }

    private static float[] rightRear(Player owner, float yards) {
        float facing = owner.o;
        float back = (float) Math.sin(CompanionService.FOLLOW_V_ANGLE);
        float side = (float) Math.cos(CompanionService.FOLLOW_V_ANGLE);
        float fx = (float) Math.cos(facing);
        float fy = (float) Math.sin(facing);
        float rx = (float) Math.sin(facing);
        float ry = -(float) Math.cos(facing);
        return new float[] {
                owner.x + yards * (-fx * back + rx * side),
                owner.y + yards * (-fy * back + ry * side)
        };
    }

    private static float rightward(Player owner, float x, float y) {
        float facing = owner.o;
        float rx = (float) Math.sin(facing);
        float ry = -(float) Math.cos(facing);
        return (x - owner.x) * rx + (y - owner.y) * ry;
    }

    private org.tbc.world.companion.Companion companionNamed(Player owner, String name) {
        for (int slot = 0; slot < 2; slot++) {
            var c = CompanionService.companionAt(owner, slot);
            if (c != null && c.snapshot() != null && name.equals(c.snapshot().name)) {
                return c;
            }
        }
        return fail("missing companion " + name);
    }

    @When("the lab begins a loading transfer into the mage")
    public void beginLoadingTransfer() {
        companionPose = summonedPose();
        client.clear();
        lab.transferPlayIntoMage();
    }

    @Then("the client receives transfer pending and new world without logout")
    public void transferWithoutLogout() {
        assertTrue(client.saw(Opcodes.SMSG_TRANSFER_PENDING));
        assertTrue(client.saw(Opcodes.SMSG_NEW_WORLD));
        assertTrue(client.opcodes.indexOf(Opcodes.SMSG_TRANSFER_PENDING)
                < client.opcodes.indexOf(Opcodes.SMSG_NEW_WORLD));
        var nw = new WowBuffer(client.payload(Opcodes.SMSG_NEW_WORLD));
        nw.getU32(); // map
        assertArrayEquals(companionPose, nw.getBytes(4 * Float.BYTES));
        assertFalse(client.saw(Opcodes.SMSG_LOGOUT_COMPLETE));
        assertFalse(client.saw(Opcodes.SMSG_CHAR_ENUM));
        assertFalse(client.saw(Opcodes.SMSG_LOGIN_VERIFY_WORLD));
        assertTrue(client.selfCreateValues().isEmpty());
    }

    @When("the client acknowledges the worldport")
    public void acknowledgeWorldport() {
        playedOn = true;
        client.clear();
        client.worldportAck(world);
    }

    @Then("the client learns Beryl's name before any unit is created")
    public void nameBeforeUnits() {
        int nameAt = -1;
        for (int i = 0; i < client.opcodes.size(); i++) {
            if (client.opcodes.get(i) != Opcodes.SMSG_NAME_QUERY_RESPONSE) {
                continue;
            }
            WowBuffer packet = new WowBuffer(client.payloads.get(i));
            if (packet.getU64() == mage && "Beryl".equals(packet.getCString())) {
                nameAt = i;
                break;
            }
        }
        assertTrue(nameAt >= 0, "name cache packet for Beryl");
        int created = client.opcodes.indexOf(Opcodes.SMSG_UPDATE_OBJECT);
        assertTrue(created < 0 || nameAt < created, "name arrives before units are created");
    }

    @Then("Beryl is the local player with her bags and spellbook at the companion position")
    public void berylAfterTransfer() {
        var location = new WowBuffer(client.payload(Opcodes.SMSG_LOGIN_VERIFY_WORLD));
        location.getU32(); // map
        assertArrayEquals(companionPose, location.getBytes(4 * Float.BYTES));
        assertLogin(mage, 202, SpellEngine.FIREBALL);
        assertNotEquals(warriorItem, backpackItem());
        assertEquals(Content.QUEST_A_THREAT_WITHIN, client.selfCreateValues().get(UpdateFields.PLAYER_QUEST_LOG_1_1));
        assertEquals(mage, client.session().player().guid);
    }

    @Then("Alder is summoned as a companion")
    public void alderSummonedCompanion() {
        assertTrue(client.saw(Opcodes.SMSG_PET_SPELLS));
        long body = new WowBuffer(client.payload(Opcodes.SMSG_PET_SPELLS)).getU64();
        assertNotEquals(0L, body);
        assertNotEquals(warrior, body);
        assertNotEquals(mage, body);
        var companion = CompanionService.companionAt(client.session().player(), 0);
        assertNotNull(companion);
        assertEquals(warrior, companion.sourceGuid());
        assertEquals(1, CompanionService.companionCount(client.session().player()));
    }

    @When("Alder logs out to the character list with Beryl still summoned")
    public void logoutWithCompanion() {
        companionPose = summonedPose();
        logoutToSelection();
    }

    private byte[] summonedPose() {
        for (int i = 0; i < client.opcodes.size(); i++) {
            byte[] update = WowClientDouble.inflateUpdate(client.opcodes.get(i), client.payloads.get(i));
            if (!Long.valueOf(pet).equals(WowClientDouble.decodeCreateObjectGuid(update))) continue;
            var in = new WowBuffer(update);
            in.rpos(6); // update-object.md: block count, transport flag, create type
            in.getPackedGuid();
            assertEquals(3, in.getU8(), "companion unit");
            assertTrue((in.getU8() & 0x20) != 0, "living movement block");
            in.getBytes(4 + 1 + 4); // movement flags, extra flags, server time
            return in.getBytes(4 * Float.BYTES); // x, y, z, orientation
        }
        return fail("missing summoned Beryl CREATE");
    }

    private void logoutToSelection() {
        client.clear();
        client.logout(world);
        assertArrayEquals(new byte[]{0, 0, 0, 0, 1}, client.payload(Opcodes.SMSG_LOGOUT_RESPONSE),
                "regular lab player should return to selection without the 20 second wait");
        assertTrue(client.saw(Opcodes.SMSG_LOGOUT_COMPLETE));
        assertEquals(0, client.payload(Opcodes.SMSG_LOGOUT_COMPLETE).length);
        assertTrue(client.opcodes.indexOf(Opcodes.SMSG_LOGOUT_RESPONSE)
                < client.opcodes.indexOf(Opcodes.SMSG_LOGOUT_COMPLETE));
        assertFalse(client.saw(Opcodes.SMSG_LOGIN_VERIFY_WORLD), "wait for the player's choice");
        assertTrue(client.selfCreateValues().isEmpty());
    }

    @Then("the summoned body is removed before logout completes")
    public void petRemovedAtLogout() {
        assertEquals(1, client.opcodes.stream().filter(op -> op == Opcodes.SMSG_DESTROY_OBJECT).count());
        assertEquals(pet, new WowBuffer(client.payload(Opcodes.SMSG_DESTROY_OBJECT)).getU64());
        assertTrue(client.opcodes.lastIndexOf(Opcodes.SMSG_DESTROY_OBJECT)
                < client.opcodes.indexOf(Opcodes.SMSG_LOGOUT_COMPLETE));
        assertArrayEquals(new byte[8], client.payload(Opcodes.SMSG_PET_SPELLS));
    }

    @When("I select {word} from the character list")
    public void selectCharacter(String name) {
        client.handle(world, Opcodes.CMSG_CHAR_ENUM, new byte[0]);
        var list = new WowBuffer(client.payload(Opcodes.SMSG_CHAR_ENUM));
        assertEquals(2, list.getU8());
        var roster = new HashMap<String, Long>();
        for (int i = 0; i < 2; i++) {
            long guid = list.getU64();
            roster.put(list.getCString(), guid);
            // character.md: appearance through level, location, guild, flags, first login, pet and gear
            list.getBytes(9 + 7 * Integer.BYTES + 1 + 3 * Integer.BYTES + 20 * 9);
        }
        assertEquals(0, list.remaining());
        assertEquals(warrior, roster.get("Alder"));
        assertEquals(mage, roster.get("Beryl"));
        assertFalse(client.saw(Opcodes.SMSG_LOGIN_VERIFY_WORLD));
        assertTrue(client.selfCreateValues().isEmpty());
        client.clear();
        long selected = roster.get(name);
        client.login(world, selected);
        assertEquals(20, client.payload(Opcodes.SMSG_LOGIN_VERIFY_WORLD).length);
        assertFalse(client.sawCreateObject(selected == mage ? warrior : mage), "former player must be offline");
        assertFalse(client.sawCreateObject(pet), "old summoned body must not reappear");
    }

    @Then("Beryl loads at her companion position with her own bags and spellbook")
    public void berylLogin() {
        var location = new WowBuffer(client.payload(Opcodes.SMSG_LOGIN_VERIFY_WORLD));
        location.getU32(); // map
        assertArrayEquals(companionPose, location.getBytes(4 * Float.BYTES));
        assertLogin(mage, 202, SpellEngine.FIREBALL);
        assertNotEquals(warriorItem, backpackItem());
        assertEquals(Content.QUEST_A_THREAT_WITHIN, client.selfCreateValues().get(UpdateFields.PLAYER_QUEST_LOG_1_1));
    }

    @When("Beryl adds Fireball to slot one and logs out")
    public void editBerylAndLogout() {
        client.setActionButton(world, 0, SpellEngine.FIREBALL);
        logoutToSelection();
    }

    @Then("Alder loads with his own bags and original buttons")
    public void alderLogin() {
        assertLogin(warrior, 101, SpellEngine.HEROIC_STRIKE);
        assertModel(1, 1, 0, 49);
        assertFirstButton(SpellEngine.HEROIC_STRIKE);
        assertEquals(warriorItem, backpackItem());
        assertEquals(0, client.selfCreateValues().getOrDefault(UpdateFields.PLAYER_QUEST_LOG_1_1, 0));
    }

    @Then("only Beryl has the extra Fireball button on a subsequent login")
    public void berylSavedButton() {
        logoutToSelection();
        selectCharacter("Beryl");
        assertLogin(mage, 202, SpellEngine.FIREBALL);
        assertFirstButton(SpellEngine.FIREBALL);
    }

    @Then("the only object destroyed is the summoned pet and the mage becomes self")
    public void onlyPetRetired() {
        world.tick(World.TICK_MS);
        int destroys = 0;
        for (int i = 0; i < client.opcodes.size(); i++) {
            if (client.opcodes.get(i) == Opcodes.SMSG_DESTROY_OBJECT) {
                byte[] payload = client.payloads.get(i);
                assertEquals(Long.BYTES, payload.length);
                assertEquals(pet, new WowBuffer(payload).getU64(), "only the summoned pet may be destroyed");
                destroys++;
            }
        }
        assertEquals(1, destroys);
        assertSelf(mage, pet, 202, SpellEngine.FIREBALL);
        assertNotEquals(warriorItem, backpackItem());
    }

    @Then("the human warrior is replaced by a female gnome with Fireball only in slot six")
    public void distinguishPortraitAndBar() {
        assertModel(7, 8, 1, 1564);
        byte[] bar = client.payload(Opcodes.SMSG_ACTION_BUTTONS);
        assertEquals(132 * Integer.BYTES, bar.length);
        // D-107: without a character screen the client keeps its own button for a 0, so an empty one is a missing macro.
        int empty = playedOn ? 0x4FFFFFFF : 0;
        for (int i = 0; i < 12; i++) {
            assertEquals(i == 5 ? SpellEngine.FIREBALL : empty, WowClientDouble.u32le(bar, i * Integer.BYTES),
                    "main bar slot " + (i + 1));
        }
    }

    private void assertModel(int race, int clazz, int gender, int model) {
        var fields = client.selfCreateValues();
        int bytes = fields.get(UpdateFields.UNIT_FIELD_BYTES_0);
        assertEquals(race, bytes & 0xFF, "race");
        assertEquals(clazz, (bytes >>> 8) & 0xFF, "class");
        assertEquals(gender, (bytes >>> 16) & 0xFF, "gender");
        assertEquals(model, fields.get(UpdateFields.UNIT_FIELD_DISPLAYID));
        assertEquals(model, fields.get(UpdateFields.UNIT_FIELD_NATIVEDISPLAYID));
    }

    @Then("the lab refuses a return to the retained warrior without sending packets")
    public void refuseCachedReturn() {
        client.clear();
        assertThrows(IllegalStateException.class, lab::returnToWarrior);
        assertTrue(client.opcodes.isEmpty());
    }

    @Then("the client receives the mage's private fields and spell bar without leaving the map")
    public void mageTraffic() {
        assertSelf(mage, warrior, 202, SpellEngine.FIREBALL);
        assertFirstButton(SpellEngine.FIREBALL);
        assertNotEquals(warriorItem, backpackItem());
        assertEquals(Content.QUEST_A_THREAT_WITHIN, client.selfCreateValues().get(UpdateFields.PLAYER_QUEST_LOG_1_1));
    }

    @When("the mage clears the first action button and the lab returns to the warrior")
    public void clearAndReturn() {
        client.clear();
        client.setActionButton(world, 0, 0);
        lab.returnToWarrior();
    }

    @Then("the client receives the warrior's private fields and original action bar")
    public void warriorTraffic() {
        assertSelf(warrior, mage, 101, SpellEngine.HEROIC_STRIKE);
        assertFirstButton(SpellEngine.HEROIC_STRIKE);
        assertEquals(warriorItem, backpackItem());
        assertEquals(0, client.selfCreateValues().getOrDefault(UpdateFields.PLAYER_QUEST_LOG_1_1, 0));
    }

    private long backpackItem() {
        var fields = client.selfCreateValues();
        int first = UpdateFields.PLAYER_FIELD_PACK_SLOT_1;
        long guid = Integer.toUnsignedLong(fields.getOrDefault(first, 0))
                | ((long) fields.getOrDefault(first + 1, 0) << 32);
        assertNotEquals(0L, guid, "expected a recognizable item in the first backpack slot");
        assertTrue(client.sawCreateObject(guid), "missing backpack item's CREATE");
        return guid;
    }

    private void assertSelf(long incoming, long lastDestroyed, int money, int spell) {
        assertEquals(lastDestroyed, new WowBuffer(client.payload(Opcodes.SMSG_DESTROY_OBJECT)).getU64());
        assertLogin(incoming, money, spell);
    }

    private void assertLogin(long incoming, int money, int spell) {
        assertFalse(client.saw(Opcodes.SMSG_NEW_WORLD));
        assertFalse(client.saw(Opcodes.SMSG_LOGOUT_COMPLETE));
        assertFalse(client.saw(Opcodes.SMSG_TRIGGER_CINEMATIC));
        assertTrue(client.sawCreateObject(incoming), "missing incoming player CREATE");
        var fields = client.selfCreateValues();
        assertEquals((int) incoming, fields.get(UpdateFields.OBJECT_FIELD_GUID));
        assertEquals(money, fields.get(UpdateFields.PLAYER_FIELD_COINAGE));
        var spells = new WowBuffer(client.payload(Opcodes.SMSG_INITIAL_SPELLS));
        assertEquals(0, spells.getU8());
        boolean found = false;
        for (int remaining = spells.getU16(); remaining > 0; remaining--) {
            found |= spells.getU16() == spell;
            assertEquals(0, spells.getU16());
        }
        assertTrue(found, "missing class spell");
    }

    @Then("only the mage saved the cleared button")
    public void verifyOnFreshLogins() {
        // End the measured interval before using normal logout/login to verify persistence.
        client.session().logout(world, true);
        client.clear();
        client.login(world, mage);
        assertFirstButton(0);
        client.session().logout(world, true);
        client.clear();
        client.login(world, warrior);
        assertFirstButton(SpellEngine.HEROIC_STRIKE);
    }

    private void assertFirstButton(int expected) {
        byte[] bar = client.payload(Opcodes.SMSG_ACTION_BUTTONS);
        assertEquals(132 * Integer.BYTES, bar.length);
        assertEquals(expected, WowClientDouble.u32le(bar, 0));
    }
}
