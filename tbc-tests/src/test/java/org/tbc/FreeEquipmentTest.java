package org.tbc;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.Deviation;
import org.tbc.world.classless.ClasslessConfig;
import org.tbc.world.combat.AbilityTable;
import org.tbc.world.combat.MeleeTable;
import org.tbc.world.classless.ClasslessCharacterPolicy;
import org.tbc.world.classless.ClasslessConfig;
import org.tbc.world.content.EquipRules;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.content.TrainerSpell;
import org.tbc.world.content.WeaponSkills;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.Proficiencies;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellInfo;
import org.tbc.world.spell.SpellRules;
import org.tbc.world.training.FreeEquipment;
import org.yaml.snakeyaml.Yaml;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-783 to 790: everyone wears everything, and training makes it work. */
class FreeEquipmentTest extends NpcScriptFixture {
    private static final int ARMOR = Player.ITEM_CLASS_ARMOR;
    private static final int WEAPON = Player.ITEM_CLASS_WEAPON;
    private static final int MAGE = 8;
    private static final int MAGE_FAMILY = 3;
    private static final int MAIN_HAND = Player.EQUIPMENT_SLOT_MAINHAND;
    private static final int OFF_HAND = Player.EQUIPMENT_SLOT_OFFHAND;
    private static final int RANGED = Player.EQUIPMENT_SLOT_RANGED;
    private static final int CHEST = 4;
    private static final int LEGS = 6;
    private static final int BACKPACK = 30;
    private static final int CLOTH = 1;
    private static final int LEATHER = 2;
    private static final int MAIL = 3;
    private static final int PLATE = 4;
    private static final int SHIELD = 6;
    private static final int BOW = 2;
    private static final int MACE = 4;
    private static final int STAFF = 10;

    private static final int STAVES = 227;
    private static final int MACES = 198;
    private static final int POLEARMS = 200;
    private static final int SWORDS = 201;
    /** Axes, maces, polearms, swords, staves, bows, guns, daggers, thrown, wands, crossbows, fist weapons; Shield. */
    private static final Set<Integer> EVERY_WEAPON_AND_SHIELD = new TreeSet<>(List.of(196, 197, 198, 199, 200, 201, 202,
            227, 264, 266, 1180, 2567, 5009, 5011, 15590, 9116));
    private static final int CLOTH_SPELL = 9078;
    private static final int LEATHER_SPELL = 9077;
    /** Every character of 2.4.3 has it: trinkets, rings and necklaces. */
    private static final int GENERIC = 9125;
    private static final int TRINKET = 12;
    private static final int FIREBALL = 71_001;
    private static final int HEAL = 71_002;
    private static final int FIRE = 4;
    private static final int HOLY = 2;
    private static final int SHOOT = 3018;

    private int nextEntry = 71_100;

    @BeforeEach
    void aMageOfTwenty() {
        FreeEquipment.setEnabled(true);
        p.items.clear();
        p.clazz = MAGE;
        level(20);
        teaches(STAVES, WEAPON, STAFF);
        teaches(MACES, WEAPON, MACE);
        teaches(CLOTH_SPELL, ARMOR, CLOTH);
        teaches(LEATHER_SPELL, ARMOR, LEATHER);
        teaches(FreeEquipment.SHIELD, ARMOR, SHIELD);
        p.spells.addAll(List.of(STAVES, CLOTH_SPELL));
        run(200);
        client.clear();
    }

    @AfterEach
    void off() {
        Deviation.reset();
        FreeEquipment.setEnabled(false);
    }

    private void level(int level) {
        p.level = level;
        p.setInt(UpdateFields.UNIT_FIELD_LEVEL, level);
        p.skills.updateSkillsForLevel();
    }

    private void teaches(int spell, int itemClass, int kind) {
        world.spells.rules.proficiencies.put(spell, new Proficiencies.Taught(itemClass, 1 << kind, false));
    }

    private Item wear(int slot, int type, int itemClass, int kind, Consumer<ItemTemplate> change) {
        ItemTemplate t = new ItemTemplate();
        t.entry = nextEntry++;
        t.name = "Item " + t.entry;
        t.inventoryType = type;
        t.itemClass = itemClass;
        t.subClass = kind;
        change.accept(t);
        world.objectMgr.items.put(t.entry, t);
        Item item = new Item(world.nextItemGuid(), t.entry);
        item.slot = BACKPACK;
        p.items.values().removeIf(i -> i.slot == slot);
        p.items.put(Guid.low(item.guid), item);
        client.clear();
        client.handle(world, Opcodes.CMSG_AUTOEQUIP_ITEM, new byte[] {(byte) 255, BACKPACK});
        assertFalse(client.saw(Opcodes.SMSG_INVENTORY_CHANGE_FAILURE), "refused");
        assertEquals(slot, item.slot);
        run(200);
        return item;
    }

    private void mace() {
        wear(MAIN_HAND, 21, WEAPON, MACE, this::blunt);
    }

    private void blunt(ItemTemplate t) {
        t.delay = 2_000;
        t.dmgMin[0] = 10;
        t.dmgMax[0] = 10;
    }

    private void chest(int kind) {
        wear(CHEST, 5, ARMOR, kind, t -> { });
    }

    private void shield() {
        wear(OFF_HAND, 14, ARMOR, SHIELD, t -> {
            t.armor = 300;
            t.block = 12;
        });
    }

    private Creature foe() {
        Creature c = npc(MONSTER, 3);
        c.level = p.level;
        return c;
    }

    private float sheet(int field) {
        return p.getFloat(field);
    }

    private void crit(float percent) {
        int[] fields = {UpdateFields.PLAYER_CRIT_PERCENTAGE, UpdateFields.PLAYER_SPELL_CRIT_PERCENTAGE1 + 2};
        for (int field : fields) {
            p.setFloat(field, p.getFloat(field) + percent);
        }
        run(100);
    }

    /** TP-SL34-783 */
    @Test
    void classRaceLevelAndSkillNoLongerMatter() {
        Consumer<ItemTemplate> forbidden = t -> {
            t.allowableClass = 1;
            t.allowableRace = 1 << 4;
            t.requiredLevel = 60;
        };
        wear(CHEST, 5, ARMOR, PLATE, forbidden);
        wear(MAIN_HAND, 21, WEAPON, MACE, forbidden);

        FreeEquipment.setEnabled(false);
        ItemTemplate plate = world.objectMgr.item(p.itemAt(0, CHEST).entry);
        assertEquals(EquipRules.NEVER, EquipRules.click(p, plate));
        plate.allowableClass = -1;
        plate.allowableRace = -1;
        assertEquals(EquipRules.LEVEL, EquipRules.click(p, plate));
        plate.requiredLevel = 0;
        assertEquals(EquipRules.PROFICIENCY, EquipRules.click(p, plate));
    }

    /** TP-SL34-783 */
    @Test
    void aProfessionAndAPotionStillAskForWhatTheyNeed() {
        ItemTemplate goggles = new ItemTemplate();
        goggles.inventoryType = 1;
        goggles.itemClass = ARMOR;
        goggles.requiredSkill = 202;
        goggles.requiredSkillRank = 300;
        assertEquals(EquipRules.PROFICIENCY, EquipRules.click(p, goggles));
        ItemTemplate potion = new ItemTemplate();
        potion.requiredLevel = 60;
        assertEquals(EquipRules.LEVEL, EquipRules.click(p, potion));
    }

    /** What the client heard last about this class of item. */
    private int told(int itemClass) {
        client.clear();
        world.spells.rules.proficiencies.login(p);
        int kinds = 0;
        for (byte[] packet : packets(Opcodes.SMSG_SET_PROFICIENCY)) {
            WowBuffer b = new WowBuffer(packet);
            kinds = b.getU8() == itemClass ? b.getU32() : kinds;
        }
        return kinds;
    }

    /** Wow.exe 005e49b0: who has no bit for the kind of an item cannot use it. Without any bit the client asks nothing. */
    private boolean clientLetsUse(int itemClass, int kind) {
        int kinds = told(itemClass);
        return kinds == 0 || (kinds & 1 << kind) != 0;
    }

    /** TP-SL34-783 and 1326: the client shows nothing in red, and lets a trinket (0), an idol (8) and a torch (14) be used. */
    @Test
    void theClientHearsThatEveryKindIsFine() {
        for (int kind = 0; kind <= 9; kind++) {
            assertTrue(clientLetsUse(ARMOR, kind), "armor " + kind);
        }
        for (int kind = 0; kind <= 20; kind++) {
            assertTrue(clientLetsUse(WEAPON, kind), "weapon " + kind);
        }
    }

    /** TP-SL34-1327: a Hero, who has rules of its own, can use a trinket too; what it cannot use stays refused. */
    @Test
    void aHeroCanUseATrinket() {
        p.clazz = ClasslessConfig.CLASS_CLASSLESS;
        ClasslessCharacterPolicy.ensureStartingProficiencies(p);
        assertTrue(clientLetsUse(ARMOR, 0));
        assertTrue(clientLetsUse(WEAPON, 14));
        assertTrue(clientLetsUse(ARMOR, PLATE));
        assertFalse(clientLetsUse(WEAPON, 20), "a fishing pole asks for the skill");
    }

    /** TP-SL34-1328: with the setting off the client hears only what the spells of the character give. */
    @Test
    void withTheSettingOffTheSpellbookDecides() {
        FreeEquipment.setEnabled(false);
        assertEquals(1 << CLOTH, told(ARMOR));
        assertEquals(1 << STAFF, told(WEAPON));
        teaches(GENERIC, ARMOR, 0);
        p.spells.add(GENERIC);
        assertEquals(1 << CLOTH | 1, told(ARMOR));
        assertTrue(clientLetsUse(ARMOR, 0));
        assertFalse(clientLetsUse(ARMOR, PLATE));
    }

    /** TP-SL34-1328: a trinket and a torch count as no untrained gear. */
    @Test
    void whatAsksForNoSkillHasNoPenalty() {
        wear(TRINKET, 12, ARMOR, 0, t -> { });
        assertEquals(0f, FreeEquipment.hitPenalty(p));
        assertFalse(FreeEquipment.untrainedKind(p, 14));
        assertFalse(FreeEquipment.untrainedKind(p, 20));
        assertTrue(FreeEquipment.untrainedKind(p, MACE));
    }

    /** TP-SL34-784 */
    @Test
    void anUntrainedWeaponShowsAndStopsAtFive() {
        mace();
        assertEquals(1, p.skills.skillValue(WeaponSkills.SKILL_MACES));
        assertEquals(5, p.skills.skillMax(WeaponSkills.SKILL_MACES));
        for (int i = 0; i < 20; i++) {
            p.skills.updateCombatSkills(false, Unit.BASE_ATTACK, () -> 0);
        }
        assertEquals(5, p.skills.skillValue(WeaponSkills.SKILL_MACES));
        level(30);
        assertEquals(5, p.skills.skillMax(WeaponSkills.SKILL_MACES));

        client.clear();
        p.spells.add(MACES);
        run(200);
        assertEquals(150, p.skills.skillMax(WeaponSkills.SKILL_MACES), "trained");
        assertEquals(150 << 16 | 5, client.valuesField(p.guid, p.skills.skillFields(WeaponSkills.SKILL_MACES).get(1)));
    }

    /** TP-SL34-784 */
    @Test
    void anUntrainedWeaponIsLearnedAtAFifthOfThePace() {
        mace();
        // At level 20 a new weapon always learns: 7/100 + 0.352 * ln(104/12) = 0.83.
        assertFalse(p.skills.updateCombatSkills(false, Unit.BASE_ATTACK, () -> 0.17));
        assertTrue(p.skills.updateCombatSkills(false, Unit.BASE_ATTACK, () -> 0.16));
        p.spells.add(MACES);
        run(200);
        assertTrue(p.skills.updateCombatSkills(false, Unit.BASE_ATTACK, () -> 0.80));
    }

    /** TP-SL34-785 */
    @Test
    void anUntrainedWeaponMissesMoreAndNeverCrits() {
        mace();
        crit(40);
        Creature foe = foe();
        assertEquals(0.15, MeleeTable.missChance(p, foe, false), 0.0001);
        assertEquals(0, AbilityTable.critChance(p, foe, false), 0.0001);
        assertEquals(0, sheet(UpdateFields.PLAYER_CRIT_PERCENTAGE), 0.01, "and the sheet says so");

        p.spells.add(MACES);
        run(200);
        p.skills.learnSkill(WeaponSkills.SKILL_MACES, 100, 100, 0);
        assertEquals(0.05, MeleeTable.missChance(p, foe, false), 0.0001);
        assertTrue(AbilityTable.critChance(p, foe, false) >= 0.4);
        assertTrue(sheet(UpdateFields.PLAYER_CRIT_PERCENTAGE) >= 40);
    }

    /** TP-SL34-785 */
    @Test
    void itsBonusesCountForHalf() {
        int stamina = p.getInt(UpdateFields.UNIT_FIELD_STAT0 + 2);
        wear(MAIN_HAND, 21, WEAPON, MACE, t -> {
            blunt(t);
            t.statType[0] = 7;
            t.statValue[0] = 10;
        });
        assertEquals(stamina + 5, p.getInt(UpdateFields.UNIT_FIELD_STAT0 + 2));
        float damage = sheet(UpdateFields.UNIT_FIELD_MINDAMAGE);
        p.spells.add(MACES);
        run(300);
        assertEquals(stamina + 10, p.getInt(UpdateFields.UNIT_FIELD_STAT0 + 2));
        assertEquals(damage, sheet(UpdateFields.UNIT_FIELD_MINDAMAGE), 0.01, "the damage was full");
    }

    /** TP-SL34-785 */
    @Test
    void aBowComesWithTheButtonThatShootsIt() {
        wear(RANGED, 15, WEAPON, BOW, this::blunt);
        assertTrue(p.spells.contains(SHOOT));
        assertEquals(5, p.skills.skillMax(WeaponSkills.SKILL_BOWS));
    }

    /** TP-SL34-786 */
    @Test
    void anUntrainedShieldGivesItsArmorAndBlocksAFifth() {
        int armor = p.getInt(UpdateFields.UNIT_FIELD_RESISTANCES);
        shield();
        assertEquals(armor + 300, p.getInt(UpdateFields.UNIT_FIELD_RESISTANCES));
        assertEquals(12, p.getInt(UpdateFields.PLAYER_SHIELD_BLOCK));
        assertEquals(1, sheet(UpdateFields.PLAYER_BLOCK_PERCENTAGE), 0.01);
        p.spells.add(FreeEquipment.SHIELD);
        run(200);
        assertEquals(5, sheet(UpdateFields.PLAYER_BLOCK_PERCENTAGE), 0.01);
    }

    /** TP-SL34-787 */
    @Test
    void aMageCastsWithAShieldAfterWarCaster() {
        magic(FIREBALL, SpellEngine.EFFECT_SCHOOL_DAMAGE, FIRE, 100);
        Creature foe = foe();
        assertTrue(casts(foe), "without a shield");
        shield();
        assertFalse(casts(foe));
        assertTrue(client.saw(Opcodes.SMSG_NOTIFICATION), "and hears why");
        float hit = p.spellHitChance();
        p.spells.add(FreeEquipment.WAR_CASTER);
        assertTrue(casts(foe));
        p.items.values().removeIf(i -> i.slot == OFF_HAND);
        world.objectMgr.applyEquippedMelee(p);
        assertEquals(hit + 10, p.spellHitChance(), 0.01, "with ten points less to hit");
    }

    private boolean casts(Creature foe) {
        run(3_000);
        client.clear();
        client.castSpell(world, FIREBALL, 1, foe.guid);
        return client.saw(Opcodes.SMSG_SPELL_GO);
    }

    private void magic(int id, int effect, int school, int amount) {
        world.spells.catalog.putTemplate(id, effect, 0, school, 0, amount, amount, 100f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.rules.put(id, new SpellRules.Row(MAGE_FAMILY, 0L, 0, 1f, 0f, 0, 0));
        p.spells.add(id);
    }

    /** TP-SL34-788 */
    @Test
    void heavierArmorCostsHitCritAndMagic() {
        magic(FIREBALL, SpellEngine.EFFECT_SCHOOL_DAMAGE, FIRE, 100);
        magic(HEAL, SpellEngine.EFFECT_HEAL, HOLY, 200);
        crit(30);
        float crit = sheet(UpdateFields.PLAYER_SPELL_CRIT_PERCENTAGE1 + 2);
        int[] kinds = {CLOTH, LEATHER, MAIL, PLATE};
        int[] factors = {0, 2, 3, 5};
        for (int i = 0; i < kinds.length; i++) {
            chest(kinds[i]);
            int factor = factors[i];
            assertEquals(-5f * factor, p.spellHitChance(), 0.01);
            assertEquals(-5f * factor, p.weaponHitChance(Unit.BASE_ATTACK), 0.01);
            assertEquals(crit / Math.max(1, factor), sheet(UpdateFields.PLAYER_SPELL_CRIT_PERCENTAGE1 + 2), 0.01);
            assertEquals(100 - 5 * factor, FreeEquipment.spell(p, world.spells.catalog.info(FIREBALL), 100));
            Creature foe = foe();
            world.spells.apply(p, foe, world.spells.catalog.info(FIREBALL), world.nowMs());
            assertEquals(HEALTH - (100 - 5 * factor), foe.health());
            map.remove(foe);
            p.inCombat = false;
        }
        wear(LEGS, 7, ARMOR, CLOTH, t -> { });
        assertEquals(-25, p.spellHitChance(), 0.01, "the heaviest piece decides");
        p.spells.add(LEATHER_SPELL);
        run(200);
        assertEquals(-15, p.spellHitChance(), 0.01, "one step less above the standard");
    }

    /** TP-SL34-788 */
    @Test
    void theSheetDoesNotKeepSending() {
        crit(30);
        chest(PLATE);
        mace();
        shield();
        client.clear();
        float before = sheet(UpdateFields.PLAYER_SPELL_CRIT_PERCENTAGE1 + 2);
        run(2_000);
        assertEquals(before, sheet(UpdateFields.PLAYER_SPELL_CRIT_PERCENTAGE1 + 2));
    }

    /** TP-SL34-789 */
    @Test
    void theWeaponMasterTeachesEveryoneFromLevelOne() {
        level(1);
        Creature master = trainer(2, new TrainerSpell(POLEARMS, 1_000, 20), new TrainerSpell(MACES, 1_000, 0));
        world.objectMgr.skillLineAbilities.put(MACES, WeaponSkills.SKILL_MACES, 0, 0, 1, 0);
        world.objectMgr.skillLineAbilities.put(POLEARMS, WeaponSkills.SKILL_POLEARMS, 0, 0, 1, 0);
        assertEquals(EVERY_WEAPON_AND_SHIELD, new TreeSet<>(offered(master)));
        assertEquals(EVERY_WEAPON_AND_SHIELD.size(), offered(master).size(), "nothing twice");
        p.setMoney(5_000);
        buy(master, MACES);
        buy(master, FreeEquipment.SHIELD);
        assertTrue(p.spells.containsAll(List.of(MACES, FreeEquipment.SHIELD)));
        assertEquals(3_000, p.money);

        FreeEquipment.setEnabled(false);
        Deviation.WEAPON_MASTERS.set(false);
        assertEquals(List.of(), offered(master), "not for a mage");
    }

    /** TP-SL34-789 */
    @Test
    void aMasterTeachesWhatItsOwnListLacks() {
        level(1);
        Creature master = trainer(2, new TrainerSpell(MACES, 1_000, 0));
        p.setMoney(12_000);
        buy(master, SWORDS);
        assertTrue(p.spells.contains(SWORDS));
        assertEquals(11_000, p.money);
        buy(master, POLEARMS);
        assertTrue(p.spells.contains(POLEARMS));
        assertEquals(1_000, p.money, "polearms cost 1 gold");

        Creature cook = trainer(2, new TrainerSpell(FIREBALL, 10, 0));
        assertEquals(List.of(FIREBALL), offered(cook), "only a weapon master");
    }

    /** TP-SL34-789 */
    @Test
    void theClassTrainerTeachesWarCasterAtForty() {
        Creature trainer = trainer(0, new TrainerSpell(FIREBALL, 10, 1));
        world.objectMgr.trainerClass.put(trainer.entry, MAGE);
        assertEquals(List.of(FIREBALL, FreeEquipment.WAR_CASTER), offered(trainer));
        p.setMoney(20_000);
        level(39);
        buy(trainer, FreeEquipment.WAR_CASTER);
        assertFalse(p.spells.contains(FreeEquipment.WAR_CASTER));
        level(40);
        buy(trainer, FreeEquipment.WAR_CASTER);
        assertTrue(p.spells.contains(FreeEquipment.WAR_CASTER));
        assertEquals(10_000, p.money);

        p.clazz = 1;
        world.objectMgr.trainerClass.put(trainer.entry, 1);
        assertEquals(List.of(FIREBALL), offered(trainer), "a warrior has no use for it");
    }

    /** TP-SL34-1153, D-91: what the server adds to a class trainer has a row for that class in the client patch, or nobody sees it. */
    @Test
    void theClientCanShowWhatIsAddedToAClassTrainer() throws Exception {
        int added = 0;
        for (int clazz : List.of(1, 2, 3, 4, 5, 7, 8, 9, 11)) {
            p.clazz = clazz;
            for (TrainerSpell row : FreeEquipment.offers(p, true, List.of())) {
                Object classes = skillLineRow(row.spell()).get("ClassMask");
                assertTrue(classes instanceof Integer mask && (mask & 1 << clazz - 1) != 0,
                        "spell " + row.spell() + " for class " + clazz + ": " + classes);
                added++;
            }
        }
        assertEquals(4, added);
    }

    private static Map<?, ?> skillLineRow(int spell) throws Exception {
        try (Stream<Path> files = Files.list(Path.of(System.getProperty("user.dir")).resolve("../content/spells"))) {
            for (Path file : files.filter(f -> f.toString().endsWith(".yaml")).toList()) {
                for (Object doc : new Yaml().loadAll(Files.readString(file))) {
                    if (doc instanceof Map<?, ?> delta && Integer.valueOf(spell).equals(delta.get("id"))
                            && delta.get("client") instanceof Map<?, ?> client
                            && client.get("SkillLineAbility") instanceof Map<?, ?> row) {
                        return row;
                    }
                }
            }
        }
        return Map.of();
    }

    private Creature trainer(int type, TrainerSpell... rows) {
        Creature c = npc(35, 2);
        c.npcFlags |= 0x10;
        world.objectMgr.trainerSpells.put(c.entry, new ArrayList<>(List.of(rows)));
        world.objectMgr.trainerTypeByEntry.put(c.entry, type);
        return c;
    }

    private List<Integer> offered(Creature trainer) {
        client.clear();
        client.handle(world, Opcodes.CMSG_TRAINER_LIST, guid(trainer));
        WowBuffer b = new WowBuffer(client.payload(Opcodes.SMSG_TRAINER_LIST));
        b.getU64();
        b.getU32();
        int count = b.getU32();
        List<Integer> spells = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            spells.add(b.getU32());
            b.skip(34);
        }
        return spells;
    }

    private static byte[] guid(Creature c) {
        WowBuffer b = new WowBuffer(8);
        b.putU64(c.guid);
        return b.array();
    }

    private void buy(Creature trainer, int spell) {
        WowBuffer b = new WowBuffer(12);
        b.putU64(trainer.guid);
        b.putU32(spell);
        client.handle(world, Opcodes.CMSG_TRAINER_BUY_SPELL, b.array());
        run(200);
    }

    /** TP-SL34-790 */
    @Test
    void aCompanionFollowsTheSameRules() {
        Player alt = world.characters.create(client.session().account().id(), "Helper", 1, MAGE, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        alt.items.clear();
        alt.spells.addAll(List.of(STAVES, CLOTH_SPELL));
        for (int slot : new int[] {CHEST, MAIN_HAND}) {
            ItemTemplate t = new ItemTemplate();
            t.entry = nextEntry++;
            t.name = "Item " + t.entry;
            t.itemClass = slot == CHEST ? ARMOR : WEAPON;
            t.inventoryType = slot == CHEST ? 5 : 21;
            t.subClass = slot == CHEST ? PLATE : MACE;
            world.objectMgr.items.put(t.entry, t);
            Item item = new Item(world.nextItemGuid(), t.entry);
            item.slot = slot;
            alt.items.put(Guid.low(item.guid), item);
        }
        world.characters.save(alt);
        world.companions.summon(world, p, "Helper");
        Creature body = p.companion.worldBody();
        Creature foe = foe();
        foe.level = body.level;
        assertEquals(-25, body.spellHitChance(), 0.01);
        assertEquals(0, AbilityTable.critChance(body, foe, false), 0.0001);
        assertEquals(75, FreeEquipment.spell(body, new SpellInfo(1, 2, 0, FIRE, 0, 1, 1, 30f), 100));
    }

    /** TP-SL34-790 */
    @Test
    void aHeroKeepsItsOwnRules() {
        p.clazz = ClasslessConfig.CLASS_CLASSLESS;
        chest(PLATE);
        shield();
        assertEquals(0, FreeEquipment.hitPenalty(p));
        assertEquals(1, FreeEquipment.crit(p));
        assertEquals(1, FreeEquipment.block(p));
        assertFalse(FreeEquipment.untrained(p, Unit.BASE_ATTACK));
    }

    /** TP-SL34-790 */
    @Test
    void withTheSettingOffNothingChanges() {
        mace();
        chest(PLATE);
        shield();
        FreeEquipment.setEnabled(false);
        run(200);
        assertEquals(0, p.spellHitChance(), 0.01);
        assertEquals(1, FreeEquipment.crit(p, Unit.BASE_ATTACK));
        assertEquals(100, FreeEquipment.spell(p, new SpellInfo(1, 2, 0, FIRE, 0, 1, 1, 30f), 100));
        assertEquals(100, FreeEquipment.skillMax(p, WeaponSkills.SKILL_MACES));
    }
}
