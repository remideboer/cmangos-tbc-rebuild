package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.Conf;
import org.tbc.common.WowBuffer;
import org.tbc.world.combat.AutoShot;
import org.tbc.world.content.Content;
import org.tbc.world.content.CreateSkill;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.content.SpellTrainedSkills;
import org.tbc.world.entity.Creature;
import org.tbc.world.content.TrainerSpell;
import org.tbc.world.entity.Player;
import org.tbc.world.gm.GmCommands;
import org.tbc.world.map.Terrain;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.tester.TestRoster;
import org.tbc.world.spell.Proficiencies;
import org.tbc.world.training.FreeEquipment;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** docs/test-account.md: what the tester sees on the character screen and in the world. */
class TestAccountTest {
    private static final Account TESTER = new Account(7, "TESTER", new byte[40], 0, 1, "Win", "x86");
    private static final Account TESTER2 = new Account(8, "TESTER2", new byte[40], 0, 1, "Win", "x86");
    private static final Account OTHER = new Account(1, "PLAYER", new byte[40], 0, 1, "Win", "x86");
    private static final int HEROIC_STRIKE = 78;
    private static final int SKILL_SWORDS = 43;
    private static final String ROSTER = """
            retired: [Oldname]
            characters:
              - {name: Execute, tests: "2.1", race: human, class: warrior, level: 70, money: 5000, zone: 12,
                 at: {map: 0, x: -8900, y: -110, z: 82, o: 1}, spells: [78], bar: [78],
                 skills: {186: 340}}
              - {name: Turnin, tests: "2.2", race: human, class: warrior, level: 5,
                 near: {npc: 197, distance: 3}, questsActive: [7], questsComplete: [783]}
            """;

    @TempDir
    Path dir;
    private World world;

    @BeforeEach
    void enabledWorld() throws Exception {
        world = world(true, ROSTER);
    }

    @Test
    void worldStartWhenEnabledShouldListCharactersAtTheirLevel() {
        world.testers.refreshAtStart(world);
        assertEquals(Map.of("Execute", 70, "Turnin", 5), characterScreen(client(TESTER)));
    }

    @Test
    void aListedProfessionHasItsValueInTheRankThatHoldsIt() {
        world.testers.refreshAtStart(world);
        Player p = world.characters.enumAccount(client(TESTER).session().account().id(), world.objectMgr).stream()
                .filter(c -> c.name.equals("Execute")).findFirst().orElseThrow();
        assertEquals(340, p.skills.skillValue(186));
        assertEquals(375, p.skills.skillMax(186));
    }

    @Test
    void anActiveQuestIsInTheLogAndStillCountsKills() {
        world.testers.refreshAtStart(world);
        WowClientDouble c = client(TESTER);
        long turnin = world.characters.enumAccount(c.session().account().id(), world.objectMgr).stream()
                .filter(p -> p.name.equals("Turnin")).findFirst().orElseThrow().guid;
        c.login(world, turnin);
        Player p = c.session().player();
        assertEquals(7, p.questLogId[1]);
        Creature kobold = world.objectMgr.spawnCreature(6, p.mapId, p.x, p.y, p.z, 0f, world.scripts);
        world.map(p.mapId, p.instanceId).add(kobold);
        world.onCreatureKilled(p, kobold);
        assertTrue(c.saw(org.tbc.world.net.wow8606.Opcodes.SMSG_QUESTUPDATE_ADD_KILL));
    }

    @Test
    void worldStartWhenNotEnabledShouldCreateNothing() throws Exception {
        World off = world(false, ROSTER);
        off.testers.refreshAtStart(off);
        world = off;
        assertEquals(Map.of(), characterScreen(client(TESTER)));
        WowClientDouble admin = login(new Account(1, "PLAYER", new byte[40], GmCommands.SEC_ADMINISTRATOR, 1,
                "Win", "x86"), "Boss");
        assertTrue(say(admin, ".tester refresh").contains("off"));
    }

    @Test
    void loginWhenRefreshedShouldHaveSpellOnTheBarAndMaxedWeaponSkill() {
        world.objectMgr.skillLineAbilities.put(HEROIC_STRIKE, SKILL_SWORDS, 0, 0, 0, 0,
                SpellTrainedSkills.LEARN_ON_GET_RACE_OR_CLASS);
        world.testers.refreshAtStart(world);
        WowClientDouble client = client(TESTER);
        client.login(world, guid("Execute"));
        assertTrue(client.saw(Opcodes.SMSG_INITIAL_SPELLS));
        byte[] bar = client.payload(Opcodes.SMSG_ACTION_BUTTONS);
        assertEquals(HEROIC_STRIKE, WowClientDouble.u32le(bar, 0));
        assertEquals(HEROIC_STRIKE, WowClientDouble.u32le(bar, 72 * 4), "battle stance bar");
        assertEquals(HEROIC_STRIKE, WowClientDouble.u32le(bar, 84 * 4), "defensive stance bar");
        Player p = client.session().player();
        assertEquals(350, p.skills.skillValue(SKILL_SWORDS));
        assertEquals(5000, p.getInt(UpdateFields.PLAYER_FIELD_COINAGE));
        assertEquals(p.maxHealth(), p.health());
        assertEquals(-8900f, p.x, 0.01f);
    }

    @Test
    void everyWeaponOfTheClassIsLearnedAndNoOther() {
        int maces = 198;
        int wands = 5009;
        for (int spell : new int[] {maces, wands}) {
            world.spells.catalog.putTemplate(spell, 60, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
            world.spells.rules.proficiencies.put(spell, new Proficiencies.Taught(2, spell == maces ? 1 << 4 : 1 << 19, false));
        }
        world.objectMgr.skillLineAbilities.put(maces, 54, 0, 0, 1115, 0);
        world.objectMgr.skillLineAbilities.put(wands, 228, 0, 0, 400, 0);
        world.testers.refreshAtStart(world);
        WowClientDouble client = client(TESTER);
        client.login(world, guid("Execute"));
        Player p = client.session().player();
        assertTrue(p.spells.contains(maces));
        assertFalse(p.spells.contains(wands), "a warrior shoots no wand");
        assertTrue(client.saw(Opcodes.SMSG_SET_PROFICIENCY));
    }

    /** TP-SL34-1054 */
    @Test
    void anUntaughtCharacterStillHasItsTrainerToVisit() throws Exception {
        String classSpells = "classSpells: {warrior: [355]}\n";
        world = world(true, classSpells + ROSTER.replace("bar: [78],", "bar: [78], untaught: true,"));
        TrainerSpell shout = new TrainerSpell(6673, 10, 1);
        world.objectMgr.trainerClass.put(911, 1);
        world.objectMgr.trainerTypeByEntry.put(911, 0);
        world.objectMgr.trainerSpells.put(911, java.util.List.of(shout));
        world.spells.catalog.putTemplate(355, 6, 11, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.testers.refreshAtStart(world);
        WowClientDouble client = client(TESTER);
        client.login(world, guid("Turnin"));
        Player taught = client.session().player();
        assertTrue(taught.spells.contains(6673) && taught.spells.contains(355));
        client = client(TESTER);
        client.login(world, guid("Execute"));
        Player p = client.session().player();
        assertTrue(p.spells.contains(HEROIC_STRIKE), "listed in the roster");
        assertFalse(p.spells.contains(6673) || p.spells.contains(355));
    }

    /** TP-SL34-797 */
    @Test
    void anUntrainedCharacterKnowsNoWeaponOfTheMaster() throws Exception {
        int maces = 198;
        world = world(true, ROSTER.replace("bar: [78],", "bar: [78], untrained: true,").replace("spells: [78]", "spells: [78, 60001]"));
        world.spells.rules.proficiencies.put(maces, new Proficiencies.Taught(2, 1 << 4, false));
        world.objectMgr.skillLineAbilities.put(maces, 54, 0, 0, 1115, 0);
        world.testers.refreshAtStart(world);
        WowClientDouble client = client(TESTER);
        client.login(world, guid("Execute"));
        Player p = client.session().player();
        assertFalse(p.spells.contains(maces));
        assertTrue(p.spells.contains(60001), "War Caster has no data on the server");
    }

    @Test
    void withFreeEquipmentAWeaponThatNobodyTaughtBeginsAtOneOfFive() throws Exception {
        int maces = 198;
        world = world(true, ROSTER.replace("bar: [78],", "bar: [78], untrained: true,").replace("spells: [78]", "spells: [78, 198]")
                .replace("level: 5", "level: 1, untrained: true, spells: [198]"));
        world.spells.catalog.putTemplate(maces, 60, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.rules.proficiencies.put(maces, new Proficiencies.Taught(2, 1 << 4, false));
        world.objectMgr.createSkills.add(new CreateSkill(0, 0, SKILL_SWORDS, 0));
        world.objectMgr.createSkills.add(new CreateSkill(0, 0, 54, 0));
        FreeEquipment.setEnabled(true);
        try {
            world.testers.refreshAtStart(world);
            WowClientDouble client = client(TESTER);
            client.login(world, guid("Execute"));
            Player p = client.session().player();
            assertEquals(1, p.skills.skillValue(SKILL_SWORDS));
            assertEquals(5, p.skills.skillMax(SKILL_SWORDS));
            assertEquals(350, p.skills.skillValue(54), "maces are trained");
            client = client(TESTER);
            client.login(world, guid("Turnin"));
            assertEquals(1, client.session().player().skills.skillValue(SKILL_SWORDS), "5 is the maximum of a low level too");
        } finally {
            FreeEquipment.setEnabled(false);
        }
    }

    @Test
    void turnInWhenQuestIsPreparedShouldCompleteAtTheNpcInFront() {
        world.testers.refreshAtStart(world);
        WowClientDouble client = client(TESTER);
        client.login(world, guid("Turnin"));
        Player p = client.session().player();
        Creature mcbride = world.map(p.mapId, p.instanceId).creatures.values().stream()
                .filter(c -> c.entry == Content.NPC_MARSHAL_MCBRIDE).findFirst().orElseThrow();
        assertEquals(3.0, p.distance2d(mcbride), 0.1);
        client.clear();
        WowBuffer choose = new WowBuffer(16);
        choose.putU64(mcbride.guid);
        choose.putU32(Content.QUEST_A_THREAT_WITHIN);
        choose.putU32(0);
        client.handle(world, Opcodes.CMSG_QUESTGIVER_CHOOSE_REWARD, choose.array());
        assertTrue(client.saw(Opcodes.SMSG_QUESTGIVER_QUEST_COMPLETE));
    }

    /** TP-SL35-077: the place in front of the npc is on the hill, 15 yards above it. */
    @Test
    void loginOnASlopeShouldStandOnTheHillAndNotUnderIt() throws Exception {
        Path maps = Files.createDirectories(dir.resolve("data").resolve("maps"));
        float npcX = -8908f; // Marshal McBride, looks north
        float npcZ = 80f;
        ByteBuffer map = ByteBuffer.allocate(40 + 16 + 4 * (129 * 129 + 128 * 128)).order(ByteOrder.LITTLE_ENDIAN);
        map.put("MAPSs1.4".getBytes());
        map.putInt(0).putInt(0).putInt(40).putInt(0).putInt(0).putInt(0).putInt(0).putInt(0);
        map.put("MHGT".getBytes());
        map.putInt(0).putFloat(0f).putFloat(0f);
        int gridX = (int) (32 - npcX / Terrain.SIZE_OF_GRIDS);
        int gridY = (int) (32 + 130f / Terrain.SIZE_OF_GRIDS);
        for (int corner = 1; corner >= 0; corner--) {
            for (int row = 0; row < 128 + corner; row++) {
                float x = (32 - gridX - (row + (1 - corner) * 0.5f) / 128f) * Terrain.SIZE_OF_GRIDS;
                for (int column = 0; column < 128 + corner; column++) {
                    map.putFloat(npcZ + (x - npcX) * 0.75f);
                }
            }
        }
        Files.write(maps.resolve(String.format("000%02d%02d.map", gridX, gridY)), map.array());
        World hills = world(true, ROSTER.replace("distance: 3", "distance: 20"), dir.resolve("data"));
        hills.testers.refreshAtStart(hills);
        world = hills;
        WowClientDouble client = client(TESTER);
        client.login(world, guid("Turnin"));
        byte[] verify = client.payload(Opcodes.SMSG_LOGIN_VERIFY_WORLD);
        assertEquals(npcX + 20, WowClientDouble.floatle(verify, 4), 0.1f);
        assertEquals(npcZ + 15, WowClientDouble.floatle(verify, 12), 0.2f);
        client.logout(world);
        world.advanceMs(30_000);
        world.map(0, 0).players.clear();

        // Execute starts at 82, where the hill is 86 high.
        WowClientDouble boss = admin();
        assertTrue(say(boss, ".tester refresh").contains(", 1 problems"));
        Files.writeString(dir.resolve("roster.yaml"), ROSTER.replace("distance: 3", "distance: 20")
                .replace("z: 82", "z: 86.1"));
        assertTrue(say(boss, ".tester refresh").contains("are ready."));
    }

    private WowClientDouble admin() throws Exception {
        return login(new Account(1, "PLAYER", new byte[40], GmCommands.SEC_ADMINISTRATOR, 1, "Win", "x86"),
                "Boss");
    }

    /** TP-SL35-076 */
    @Test
    void characterScreenShouldKeepTheOrderOfTheRosterAlsoAfterLoggingOut() throws Exception {
        StringBuilder roster = new StringBuilder("characters:\n");
        List<String> names = List.of("Zeta", "Alpha", "Mike", "Kilo", "Yankee", "Bravo", "Oscar", "Lima", "Xray", "Delta");
        names.forEach(n -> roster.append("  - {name: ").append(n).append(", race: human, class: warrior, level: 2}\n"));
        world = world(true, roster.toString());
        world.testers.refreshAtStart(world);
        assertEquals(names, List.copyOf(characterScreen(client(TESTER)).keySet()));
        WowClientDouble client = client(TESTER);
        client.login(world, guid("Mike"));
        client.logout(world);
        world.advanceMs(30_000);
        assertEquals(names, List.copyOf(characterScreen(client(TESTER)).keySet()));
    }

    @Test
    void refreshWhileInWorldShouldResetAtTheCharacterScreenAndLeaveOthersAlone() {
        world.testers.refreshAtStart(world);
        create(TESTER, "Mine", 3000);
        create(TESTER, "Oldname", 1);
        create(OTHER, "Someone", 4000);
        WowClientDouble client = client(TESTER);
        client.login(world, guid("Execute"));
        long before = client.session().player().guid;
        client.session().player().setMoney(1);

        assertTrue(say(client, ".tester refresh").contains("character screen"));
        assertEquals(before, guid("Execute"), "nothing changes under a player who is in the world");
        client.logout(world);
        world.advanceMs(30_000);
        world.map(0, 0).players.clear();
        characterScreen(client(OTHER));
        assertEquals(before, guid("Execute"), "only the tester's own character screen resets");

        assertEquals(Map.of("Execute", 70, "Turnin", 5, "Mine", 1), characterScreen(client(TESTER)));
        client = client(TESTER);
        client.login(world, guid("Execute"));
        assertEquals(5000, client.session().player().money);
        assertEquals(3000, stored(TESTER, "Mine").money);
        assertEquals(4000, stored(OTHER, "Someone").money);
    }

    @Test
    void refreshWhenNameBelongsToAnotherAccountShouldLeaveThatCharacter() {
        create(OTHER, "Execute", 4000);
        world.testers.refreshAtStart(world);
        assertEquals(Map.of("Turnin", 5), characterScreen(client(TESTER)));
        assertEquals(4000, stored(OTHER, "Execute").money);
    }

    @Test
    void refreshCommandWhenOrdinaryPlayerShouldBeRefused() {
        assertTrue(say(login(OTHER, "Someone"), ".tester refresh").contains("do not have access"));
        assertEquals(Map.of(), characterScreen(client(TESTER)));
    }

    @Test
    void rosterWhenEntryIsWrongShouldKeepTheOthers() throws Exception {
        Files.writeString(dir.resolve("roster.yaml"), """
                characters:
                  - {name: "Test2", race: human, class: warrior}
                  - {name: Aaab, race: human, class: warrior}
                  - {name: Panda, race: pandaren, class: mage}
                  - {name: Toohigh, race: human, class: mage, level: 71}
                  - {name: Good, race: human, class: mage}
                """);
        assertEquals(List.of("Good"), TestRoster.read(dir).characters().stream().map(c -> c.name()).toList());
    }

    /** The client shows ten characters per account, so a file can put its characters on another login. */
    @Test
    void worldStartWhenFileNamesSecondAccountShouldListItsCharactersThere() throws Exception {
        world.accounts.testAccounts.put("TESTER2", TESTER2);
        Files.writeString(dir.resolve("second.yaml"), """
                account: tester2
                characters:
                  - {name: Overflow, race: human, class: mage, level: 4}
                """);
        world.testers.refreshAtStart(world);
        world.testers.refreshAtStart(world);
        assertEquals(Map.of("Execute", 70, "Turnin", 5), characterScreen(client(TESTER)));
        assertEquals(Map.of("Overflow", 4), characterScreen(client(TESTER2)));
        WowClientDouble second = client(TESTER2);
        second.login(world, stored(TESTER2, "Overflow").guid);
        assertTrue(say(second, ".tester refresh").contains("character screen"), "the second login may refresh too");
    }

    @Test
    void loginAsHeroShouldHaveXpInTheBarAndOnlyTheListedSpells() throws Exception {
        Files.writeString(dir.resolve("hero.yaml"), """
                characters:
                  - {name: Learner, race: human, class: hero, level: 18, xp: 350, spells: [6673], questsRewarded: [90001]}
                """);
        world.testers.refreshAtStart(world);
        WowClientDouble client = client(TESTER);
        client.login(world, guid("Learner"));
        Player p = client.session().player();
        assertEquals(350, p.getInt(UpdateFields.PLAYER_XP));
        assertTrue(p.spells.contains(Content.SPELL_BATTLE_SHOUT));
        assertFalse(p.spells.contains(Content.SPELL_BATTLE_SHOUT_RANK2), "the Hero still has to buy this one");
        assertTrue(p.hero.heroStats.unspent() > 0);
    }

    /** TC-4.1 on c5d0cfce: the arrows were in the bag and the client answered every shot with "Ammo needs to be in the paper doll". */
    @Test
    void loginAsHunterShouldHaveTheArrowsInTheAmmoSlot() throws Exception {
        item(2504, 2, 2, 15, 1);
        item(2512, 6, 2, 24, 200);
        Files.writeString(dir.resolve("hunters.yaml"), """
                characters:
                  - {name: Archer, race: nightelf, class: hunter, level: 13, items: [2504, {id: 2512, count: 200}]}
                  - {name: Emptybow, race: nightelf, class: hunter, level: 13, items: [2504]}
                  - {name: Wrongammo, race: nightelf, class: hunter, level: 13, items: [2504], ammo: 2512}
                """);
        world.testers.refreshAtStart(world);
        WowClientDouble client = client(TESTER);
        client.login(world, guid("Archer"));
        Player archer = client.session().player();
        assertEquals(2512, archer.getInt(UpdateFields.PLAYER_AMMO_ID));
        assertTrue(AutoShot.canShoot(world, archer));
        client.logout(world);
        world.advanceMs(30_000);
        world.map(archer.mapId, 0).players.clear();

        String answer = say(admin(), ".tester refresh");
        assertTrue(answer.contains(", 2 problems"), "a bow without ammunition is a mistake in the roster: " + answer);
    }

    /** TC-6.61: a character with nothing listed shows what the creation of a character does, not what this roster repairs. */
    @Test
    void loginWhenNothingIsListedShouldKeepTheAmmunitionOfTheCreation() throws Exception {
        item(2504, 2, 2, 15, 1);
        item(2512, 6, 2, 24, 200);
        item(2515, 6, 2, 24, 200);
        // The creation puts the last arrows in the slot; the repair for listed items would take the first.
        world.objectMgr.startOutfit.put(4 | (3 << 8), List.of(2504, 2515, 2512));
        Files.writeString(dir.resolve("newcomer.yaml"), """
                characters:
                  - {name: Firstbow, race: nightelf, class: hunter}
                """);
        world.testers.refreshAtStart(world);
        WowClientDouble client = client(TESTER);
        client.login(world, guid("Firstbow"));
        assertEquals(2512, client.session().player().getInt(UpdateFields.PLAYER_AMMO_ID));
    }

    /** TC-6.125 on dfefc3c5: the trousers of the creation stayed on, so four of the five pieces of a set were worn. */
    @Test
    void listedArmorShouldReplaceTheStartClothesInItsPlace() throws Exception {
        item(38, 4, 0, 4, 1);
        item(39, 4, 0, 7, 1);
        item(24547, 4, 4, 7, 1);
        world.objectMgr.startOutfit.put(1 | (1 << 8), List.of(38, 39));
        Files.writeString(dir.resolve("dressed.yaml"), """
                characters:
                  - {name: Dressed, race: human, class: warrior, level: 70, items: [24547]}
                """);
        world.testers.refreshAtStart(world);
        WowClientDouble client = client(TESTER);
        client.login(world, guid("Dressed"));
        Player p = client.session().player();
        assertEquals(24547, p.itemAt(0, 6).entry, "legs");
        assertEquals(38, p.itemAt(0, 3).entry, "the shirt stays");
        assertTrue(p.items.values().stream().noneMatch(i -> i.entry == 39));
    }

    private void item(int entry, int itemClass, int subClass, int inventoryType, int stackable) {
        ItemTemplate t = new ItemTemplate();
        t.entry = entry;
        t.name = "Item " + entry;
        t.itemClass = itemClass;
        t.subClass = subClass;
        t.inventoryType = inventoryType;
        t.stackable = stackable;
        world.objectMgr.items.put(entry, t);
    }

    @Test
    void rosterWhenAccountIsNotATestLoginShouldSkipTheFile() throws Exception {
        Files.writeString(dir.resolve("second.yaml"), """
                account: player
                characters:
                  - {name: Overflow, race: human, class: mage}
                """);
        TestRoster roster = TestRoster.read(dir);
        assertEquals(List.of("TESTER"), roster.logins());
        assertEquals(List.of("Execute", "Turnin"), roster.characters().stream().map(c -> c.name()).toList());
    }

    @Test
    void rosterWhenAccountHasTwoDigitsShouldUseThatLogin() throws Exception {
        Files.writeString(dir.resolve("tenth.yaml"), """
                account: tester10
                characters:
                  - {name: Overflow, race: human, class: mage}
                """);
        assertEquals(List.of("TESTER", "TESTER10"), TestRoster.read(dir).logins());
    }

    /** A mistake in the shipped roster is only a warning at run time, so it has to fail here. */
    @Test
    void shippedRosterShouldHaveNoRejectedCharacter() throws Exception {
        Path shipped = Path.of("..", "content", "testers");
        int listed = 0;
        try (var files = Files.list(shipped)) {
            for (Path file : files.toList()) {
                listed += (int) Pattern.compile("^ {2}- name:", Pattern.MULTILINE)
                        .matcher(Files.readString(file)).results().count();
            }
        }
        assertTrue(listed > 0);
        assertEquals(listed, TestRoster.read(shipped).characters().size());
    }

    /** TP-SL34-844: whoever a scenario or a client script logs in with is in the shipped roster, on that login. */
    @Test
    void everyCharacterOfTheClientTestsShouldBeInTheShippedRoster() throws Exception {
        List<String> known = TestRoster.read(Path.of("..", "content", "testers")).characters().stream()
                .map(c -> c.login().toLowerCase(Locale.ROOT) + " " + c.name()).toList();
        List<String> scenarios = named(Path.of("..", "spec", "07-rebuild", "client-e2e", "features"),
                "\"(?<name>[A-Z][a-z]+)\" op (?<login>tester\\d*)");
        List<String> scripts = named(Path.of("..", "tools", "client-e2e", "tests"),
                "Account = '(?<login>tester\\d*)'; *\\S*Character = '(?<name>[A-Z][a-z]+)'");
        assertFalse(scenarios.isEmpty());
        assertFalse(scripts.isEmpty());
        assertEquals(List.of(), Stream.concat(scenarios.stream(), scripts.stream())
                .filter(use -> !known.contains(use.substring(use.indexOf(' ') + 1))).toList());
    }

    /** "file login name" for each character that the files in {@code dir} name. */
    private static List<String> named(Path dir, String pattern) throws Exception {
        List<String> found = new ArrayList<>();
        try (var files = Files.list(dir)) {
            for (Path file : files.filter(Files::isRegularFile).sorted().toList()) {
                Pattern.compile(pattern).matcher(Files.readString(file)).results()
                        .map(m -> file.getFileName() + " " + m.group("login") + " " + m.group("name"))
                        .distinct().forEach(found::add);
            }
        }
        return found;
    }

    private World world(boolean enabled, String roster) throws Exception {
        return world(enabled, roster, dir.resolve("none"));
    }

    private World world(boolean enabled, String roster, Path data) throws Exception {
        Files.writeString(dir.resolve("roster.yaml"), roster);
        Path conf = dir.resolve("world.conf");
        Files.writeString(conf, "TestAccount.Enable = " + (enabled ? 1 : 0) + "\nTestAccount.RosterDir = " + dir + "\nDataDir = " + data + "\n");
        World w = new World(Conf.load(conf, null), null, null, null);
        w.accounts.testAccounts.put("TESTER", TESTER);
        return w;
    }

    private WowClientDouble client(Account account) {
        WowClientDouble client = new WowClientDouble();
        client.connect(account);
        return client;
    }

    private WowClientDouble login(Account account, String name) {
        WowClientDouble client = client(account);
        client.login(world, create(account, name, 0).guid);
        return client;
    }

    private Player create(Account account, String name, int money) {
        Player p = world.characters.create(account.id(), name, 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        p.setMoney(money);
        world.characters.save(p);
        return p;
    }

    private Player stored(Account account, String name) {
        Player p = world.characters.enumAccount(account.id(), world.objectMgr).stream()
                .filter(c -> c.name.equals(name)).findFirst().orElse(null);
        assertNotNull(p, name);
        return p;
    }

    private long guid(String name) {
        return stored(TESTER, name).guid;
    }

    private String say(WowClientDouble client, String line) {
        client.clear();
        client.say(world, line);
        return new String(client.payload(Opcodes.SMSG_MESSAGECHAT), java.nio.charset.StandardCharsets.UTF_8);
    }

    /** Name and level from SMSG_CHAR_ENUM. */
    private Map<String, Integer> characterScreen(WowClientDouble client) {
        client.clear();
        client.handle(world, Opcodes.CMSG_CHAR_ENUM, new byte[0]);
        WowBuffer in = new WowBuffer(client.payload(Opcodes.SMSG_CHAR_ENUM));
        Map<String, Integer> out = new LinkedHashMap<>();
        int count = in.getU8();
        for (int i = 0; i < count; i++) {
            in.getU64();
            String name = in.getCString();
            in.skip(8);
            assertFalse(out.containsKey(name));
            out.put(name, in.getU8());
            in.skip(4 + 4 + 12 + 4 + 4 + 1 + 12 + 20 * 9);
        }
        return out;
    }
}
