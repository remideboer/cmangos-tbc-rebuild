package org.tbc;

import org.junit.jupiter.api.AfterEach;
import org.tbc.world.Deviation;
import org.tbc.world.companion.CompanionBehavior;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.SpellEngine;

import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;

/** One companion beside the player, with a character of any class behind it and things in its bags. */
abstract class CompanionBagsFixture extends NpcScriptFixture {
    static final int STAMINA = 7;
    static final int STRENGTH = 4;
    static final int INTELLECT = 5;
    static final int CONSUMABLE = 0;
    static final int POTION = 1;
    static final int ELIXIR = 2;
    static final int CHEST = 5;
    static final int CHEST_SLOT = 4;

    Creature body;
    Player snap;
    private int nextItem = 75_000;

    @AfterEach
    void settings() {
        Deviation.reset();
    }

    void summon(int clazz) {
        world.characters.create(client.session().account().id(), "Helper", 1, clazz, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.companions.summon(world, p, "Helper");
        snap = p.companion.snapshot();
        body = p.companion.worldBody();
        snap.items.values().removeIf(it -> true);
        snap.gearStale = true;
        body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 1_000);
        body.setHealth(1_000);
        run(200);
        client.clear();
    }

    /** The companions think in the turn of the session. */
    @Override
    void run(int ms) {
        for (int t = 0; t < ms; t += 100) {
            super.run(100);
            CompanionBehavior.tick(world, p, 100);
        }
    }

    void aura(int spell, int aura, int misc, int amount) {
        world.spells.catalog.putTemplate(spell, SpellEngine.EFFECT_APPLY_AURA, aura, 1, 0, amount, amount, 0f, 0, 0, 0,
                600_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, misc, 0, 0);
    }

    void stat(int spell, int stat, int amount) {
        aura(spell, AuraEngine.SPELL_AURA_MOD_STAT, stat, amount);
    }

    ItemTemplate template(String name, int itemClass, int subClass) {
        ItemTemplate t = new ItemTemplate();
        t.entry = nextItem++;
        t.name = name;
        t.itemClass = itemClass;
        t.subClass = subClass;
        t.quality = 2;
        t.displayId = t.entry + 10_000;
        world.objectMgr.items.put(t.entry, t);
        return t;
    }

    /** Something to use that goes with the use. */
    ItemTemplate usable(String name, int subClass, int spell, int category) {
        ItemTemplate t = template(name, CONSUMABLE, subClass);
        t.stackable = 20;
        t.spellId[0] = spell;
        t.spellCharges[0] = -1;
        t.spellCategory[0] = category;
        t.spellCategoryCooldown[0] = 120_000;
        return t;
    }

    ItemTemplate chest(String name, int stat, int amount) {
        return gear(name, Player.ITEM_CLASS_ARMOR, 1, CHEST, t -> {
            t.statType[0] = stat;
            t.statValue[0] = amount;
        });
    }

    ItemTemplate gear(String name, int itemClass, int subClass, int inventoryType, Consumer<ItemTemplate> more) {
        ItemTemplate t = template(name, itemClass, subClass);
        t.inventoryType = inventoryType;
        more.accept(t);
        return t;
    }

    Item have(Player who, ItemTemplate t, int count) {
        return put(who, t, count, who.firstFreeBagSlot());
    }

    Item put(Player who, ItemTemplate t, int count, int slot) {
        Item it = new Item(world.nextItemGuid(), t.entry);
        it.ownerGuid = Guid.low(who.guid);
        it.slot = slot;
        it.count = count;
        it.itemClass = t.itemClass;
        it.subClass = t.subClass;
        it.inventoryType = t.inventoryType;
        who.items.put(Guid.low(it.guid), it);
        who.setGuid(UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + slot * 2, it.guid);
        who.gearStale = true;
        return it;
    }

    int worn(int slot) {
        Item it = snap.itemAt(0, slot);
        return it == null ? 0 : it.entry;
    }

    static int carried(Player who, ItemTemplate t) {
        return who.items.values().stream().filter(it -> it.entry == t.entry).mapToInt(it -> it.count).sum();
    }

    long told(String text) {
        return packets(Opcodes.SMSG_MESSAGECHAT).stream()
                .filter(b -> new String(b, StandardCharsets.UTF_8).contains(text)).count();
    }
}
