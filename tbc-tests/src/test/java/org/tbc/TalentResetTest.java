package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.GossipMenuItem;
import org.tbc.world.content.SpellChainNode;
import org.tbc.world.content.Talent;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraSlots;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.PetBodies;
import org.tbc.world.spell.ProcRules;
import org.tbc.world.spell.Proficiencies;
import org.tbc.world.spell.SpellEngine;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Talent points follow the level, and a class trainer takes the talents back for gold. */
class TalentResetTest extends NpcScriptFixture {
    private static final int GOLD = 10_000;
    private static final int HEROIC_STRIKE = 124;
    private static final int HEROIC_STRIKE_1 = 12282;
    private static final int HEROIC_STRIKE_2 = 12663;
    /** A talent that gives an ability, which teaches two more and has a second rank at the trainer. */
    private static final int MANGLE = 9_124;
    private static final int MANGLE_TALENT = 60_901;
    private static final int MANGLE_BEAR = 60_902;
    private static final int MANGLE_CAT = 60_903;
    private static final int MANGLE_CAT_2 = 60_904;
    private static final int FLURRY = 60_905;
    private static final int GENERAL = 1;
    private static final int GOSSIP_OPTION_UNLEARNTALENTS = 16;
    private static final int MENU = 4_461;

    private Creature trainer;

    @BeforeEach
    void trainer() {
        p.level = 20;
        p.setMoney(100 * GOLD);
        world.objectMgr.talents.put(MANGLE, new Talent(MANGLE, 161, 0, 1, MANGLE_TALENT, 0, 0, 0, 0, 0, 0, 0));
        world.spells.rules.learnsWith.put(MANGLE_TALENT, MANGLE_BEAR);
        world.spells.rules.learnsWith.put(MANGLE_TALENT, MANGLE_CAT);
        world.objectMgr.spellChain.put(MANGLE_CAT_2, new SpellChainNode(MANGLE_CAT_2, MANGLE_CAT, MANGLE_CAT, 2, 0));
        spell(MANGLE_BEAR, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_RESISTANCE, 50);
        spell(14867, 3, 0, 0);
        world.objectMgr.gossipOptions.put(MENU, List.of(
                new GossipMenuItem(MENU, 0, 0, "Yes. I do.", GOSSIP_OPTION_UNLEARNTALENTS, 16, 0, 0, "", 0)));
        trainer = trainer(GENERAL);
        relog();
    }

    private Creature trainer(int clazz) {
        Creature c = npc(35, 2);
        c.npcFlags = 1 | 16;
        world.objectMgr.trainerClass.put(c.entry, clazz);
        world.objectMgr.trainerTypeByEntry.put(c.entry, 0);
        world.objectMgr.gossipMenuIds.put(c.entry, MENU);
        return c;
    }

    private void relog() {
        long guid = p.guid;
        client.session().logout(world, true);
        client = new WowClientDouble();
        client.connect(ACC);
        client.login(world, guid);
        p = client.session().player();
    }

    private int points() {
        return p.getInt(UpdateFields.PLAYER_CHARACTER_POINTS1);
    }

    @Test
    void levelTwentyShouldHaveElevenPointsAfterLogin() {
        assertEquals(11, points());
    }

    @Test
    void learnedTalentsShouldStayPaidForAfterRelog() {
        client.learnTalent(world, HEROIC_STRIKE, 0);
        client.learnTalent(world, HEROIC_STRIKE, 1);
        assertEquals(9, points());

        relog();

        assertEquals(9, points());
        assertTrue(p.spells.contains(HEROIC_STRIKE_2));
    }

    @Test
    void theNextRankShouldTakeThePlaceOfTheLowerInTheBook() {
        client.learnTalent(world, HEROIC_STRIKE, 0);
        client.clear();

        client.learnTalent(world, HEROIC_STRIKE, 1);

        assertEquals(List.of(HEROIC_STRIKE_1), removed());
        assertEquals(List.of(HEROIC_STRIKE_2), learned());
    }

    @Test
    void aTalentShouldTeachItsAbilities() {
        client.learnTalent(world, MANGLE, 0);

        assertTrue(p.spells.containsAll(List.of(MANGLE_BEAR, MANGLE_CAT)));
        assertTrue(learned().containsAll(List.of(MANGLE_BEAR, MANGLE_CAT)));
    }

    @Test
    void aCharacterFromBeforeShouldGetTheAbilitiesAtLogin() {
        p.spells.add(MANGLE_TALENT);

        relog();

        assertTrue(p.spells.contains(MANGLE_BEAR));
    }

    @Test
    void theTrainerShouldAskOneGoldTheFirstTime() {
        client.learnTalent(world, HEROIC_STRIKE, 0);

        assertEquals(GOLD, ask());
        assertTrue(client.saw(Opcodes.SMSG_GOSSIP_COMPLETE));
        assertTrue(p.spells.contains(HEROIC_STRIKE_1), "only asked");
    }

    @Test
    void acceptingShouldTakeTalentsAbilitiesAndTrainedRanksAndGiveThePointsBack() {
        client.learnTalent(world, HEROIC_STRIKE, 0);
        client.learnTalent(world, MANGLE, 0);
        p.spells.add(MANGLE_CAT_2);
        client.clear();

        accept(trainer);

        assertEquals(List.of(), p.spells.stream()
                .filter(List.of(HEROIC_STRIKE_1, MANGLE_TALENT, MANGLE_BEAR, MANGLE_CAT, MANGLE_CAT_2)::contains).toList());
        assertTrue(removed().containsAll(List.of(HEROIC_STRIKE_1, MANGLE_TALENT, MANGLE_BEAR, MANGLE_CAT, MANGLE_CAT_2)));
        assertEquals(11, points());
        assertEquals(99 * GOLD, p.money);
        assertTrue(client.saw(Opcodes.SMSG_SPELL_GO), "the visual of the trainer");
    }

    @Test
    void theBuffOfALostAbilityShouldEnd() {
        client.learnTalent(world, MANGLE, 0);
        client.castSpell(world, MANGLE_BEAR, 1, p.guid);
        run(100);
        assertTrue(p.hasAura(MANGLE_BEAR));

        accept(trainer);

        assertFalse(p.hasAura(MANGLE_BEAR));
    }

    /** TP-SL34-657: Flurry the talent casts Flurry the haste, a spell of its own. */
    @Test
    void theBuffThatALostTalentCastShouldEnd() {
        spell(FLURRY, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_RESISTANCE, 50);
        world.spells.rules.auraTargets.put(FLURRY, new AuraTargets.Row(0, 0, 0,
                new int[] {SpellEngine.EFFECT_APPLY_AURA, 0, 0}, new int[] {1, 0, 0}, new int[3]));
        world.spells.rules.procRules.put(new ProcRules.Rule(HEROIC_STRIKE_1, "Flurry", 1, true, ProcRules.DEAL_SWING, 100f, 0,
                0, -1, 0, List.of(new ProcRules.Effect(SpellEngine.SPELL_AURA_PROC_TRIGGER_SPELL, FLURRY, 0, 0L)),
                ProcRules.Event.NONE));
        client.learnTalent(world, HEROIC_STRIKE, 0);
        fight();
        run(5_000);
        assertTrue(p.hasAura(FLURRY));
        int icon = UpdateFields.UNIT_FIELD_AURA + AuraSlots.slotOf(p, FLURRY);
        assertEquals(FLURRY, p.getInt(icon));
        client.clear();

        accept(trainer);

        assertFalse(p.hasAura(FLURRY));
        assertEquals(0, client.valuesField(p.guid, icon));
    }

    /** TP-SL34-657 */
    @Test
    void theSameBuffFromSomeoneElseShouldStay() {
        client.learnTalent(world, MANGLE, 0);
        world.spells.apply(trainer, p, world.spells.catalog.info(MANGLE_BEAR), world.nowMs());

        accept(trainer);

        assertTrue(p.hasAura(MANGLE_BEAR));
    }

    /** TP-SL34-658 */
    @Test
    void theOffHandShouldRestOnceDualWieldIsLost() {
        world.spells.rules.proficiencies.put(MANGLE_BEAR, new Proficiencies.Taught(-1, 0, true));
        client.learnTalent(world, MANGLE, 0);
        Item off = new Item(0x4000000000000999L, 1);
        off.itemClass = Player.ITEM_CLASS_WEAPON;
        off.slot = Player.EQUIPMENT_SLOT_OFFHAND;
        off.durability = off.maxDurability = 50;
        p.items.put(999, off);
        fight();
        client.clear();
        run(5_000);
        assertTrue(offHandSwings() > 0);

        accept(trainer);
        run(200);
        client.clear();
        run(5_000);

        assertEquals(0, offHandSwings());
        assertTrue(client.saw(Opcodes.SMSG_ATTACKERSTATEUPDATE), "the main hand goes on");
    }

    private void fight() {
        Creature foe = npc(MONSTER, 2);
        foe.setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME, 60_000);
        p.relocate(p.x, p.y, p.z, (float) Math.atan2(foe.y - p.y, foe.x - p.x));
        hit(foe);
    }

    private long offHandSwings() {
        return packets(Opcodes.SMSG_ATTACKERSTATEUPDATE).stream().filter(b -> (WowClientDouble.u32le(b, 0) & 0x4) != 0)
                .count();
    }

    /** A felguard or water elemental belongs to a talent. */
    @Test
    void theSummonedPetShouldLeaveTheWorld() {
        Pet pet = new Pet();
        pet.summoned = true;
        p.pet = pet;
        PetBodies.placeControlled(world, p, pet);
        assertTrue(map.creatures.containsKey(pet.guid));

        accept(trainer);

        assertNull(p.pet);
        assertFalse(map.creatures.containsKey(pet.guid));
    }

    @Test
    void thePriceShouldRiseAndSurviveARelog() {
        for (int gold : new int[] {1, 5, 10, 15}) {
            client.learnTalent(world, HEROIC_STRIKE, 0);
            assertEquals(gold * GOLD, ask());
            accept(trainer);
            relog();
        }

        assertEquals(20 * GOLD, ask());
        assertEquals((100 - 31) * GOLD, p.money);
    }

    @Test
    void tooLittleMoneyShouldKeepTheTalents() {
        client.learnTalent(world, HEROIC_STRIKE, 0);
        p.setMoney(GOLD - 1);
        client.clear();

        accept(trainer);

        assertTrue(p.spells.contains(HEROIC_STRIKE_1));
        assertEquals(GOLD - 1, p.money);
        assertTrue(client.saw(Opcodes.SMSG_BUY_FAILED));
        assertEquals(0, new WowBuffer(client.payload(Opcodes.MSG_TALENT_WIPE_CONFIRM)).getU64());
    }

    @Test
    void withoutTalentsItShouldBeFree() {
        accept(trainer);

        assertEquals(100 * GOLD, p.money);
        assertEquals(0, p.talentResetCost);
    }

    @Test
    void theTrainerOfAnotherClassShouldNotOfferOrDoIt() {
        client.learnTalent(world, HEROIC_STRIKE, 0);
        Creature mage = trainer(Player.CLASS_MAGE);

        accept(mage);

        assertTrue(p.spells.contains(HEROIC_STRIKE_1));
        client.clear();
        client.gossipHello(world, mage.guid);
        client.gossipSelect(world, mage.guid, MENU, 0);
        assertFalse(client.saw(Opcodes.MSG_TALENT_WIPE_CONFIRM));
    }

    @Test
    void levelNineShouldNotReset() {
        p.level = 9;
        client.clear();

        client.gossipHello(world, trainer.guid);
        client.gossipSelect(world, trainer.guid, MENU, 0);

        assertFalse(client.saw(Opcodes.MSG_TALENT_WIPE_CONFIRM));
    }

    @Test
    void outOfReachShouldNotReset() {
        client.learnTalent(world, HEROIC_STRIKE, 0);
        trainer.relocate(p.x + 40, p.y, p.z, 0);

        accept(trainer);

        assertTrue(p.spells.contains(HEROIC_STRIKE_1));
    }

    /** Chooses "Yes. I do." and returns the price in the popup. */
    private int ask() {
        client.clear();
        client.gossipHello(world, trainer.guid);
        client.gossipSelect(world, trainer.guid, MENU, 0);
        WowBuffer b = new WowBuffer(client.payload(Opcodes.MSG_TALENT_WIPE_CONFIRM));
        assertEquals(trainer.guid, b.getU64());
        return b.getU32();
    }

    private void accept(Creature at) {
        WowBuffer b = new WowBuffer(8);
        b.putU64(at.guid);
        client.handle(world, Opcodes.MSG_TALENT_WIPE_CONFIRM, b.array());
    }

    private List<Integer> removed() {
        return packets(Opcodes.SMSG_REMOVED_SPELL).stream().map(b -> new WowBuffer(b).getU16()).toList();
    }

    private List<Integer> learned() {
        return packets(Opcodes.SMSG_LEARNED_SPELL).stream().map(b -> new WowBuffer(b).getU32()).toList();
    }
}
