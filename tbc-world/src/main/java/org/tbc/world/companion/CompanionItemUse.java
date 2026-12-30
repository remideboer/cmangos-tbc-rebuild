package org.tbc.world.companion;

import org.tbc.world.content.EquipRules;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraSlots;
import org.tbc.world.spell.AuraStatPackets;
import org.tbc.world.spell.SpellCastPackets;
import org.tbc.world.spell.SpellCastTargets;
import org.tbc.world.spell.SpellInfo;
import org.tbc.world.world.World;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * A companion uses something from its own bags on itself: whether it may, under the rules of a player, and what everybody
 * sees of it. Which item, and when, is up to {@link CompanionConsumables}.
 *
 * <p>Changes when: using an item asks for something else, or shows something else.
 * <p>Works with: {@link CompanionBags} (finds it and takes one), {@link EquipRules} (level and profession),
 * {@code SpellCategories} (the cooldown that potions share), {@code SpellEngine} (does what the item does).
 */
final class CompanionItemUse {
    private static final int ON_USE = 0;

    /** An item in the bags with the spell that it casts. */
    record Usable(Item item, ItemTemplate template, int index, SpellInfo spell) {
    }

    private CompanionItemUse() {
    }

    /** What the bags hold of {@code wanted} that it may use now and that goes with the use. */
    static List<Usable> ready(World world, Player snap, Predicate<Usable> wanted) {
        return CompanionBags.items(snap).stream().flatMap(it -> uses(world, it)).filter(wanted)
                .filter(u -> EquipRules.click(snap, u.template) == EquipRules.OK && snap.cooldowns.isSpellReady(u.spell.id(),
                        world.spells.categories.categoryForItem(u.template, u.spell.id()), world.nowMs())).toList();
    }

    private static Stream<Usable> uses(World world, Item it) {
        ItemTemplate t = world.objectMgr.item(it.entry);
        Stream.Builder<Usable> all = Stream.builder();
        for (int i = 0; t != null && i < t.spellId.length; i++) {
            SpellInfo sp = t.spellId[i] == 0 || t.spellTrigger[i] != ON_USE || t.spellCharges[i] >= 0 ? null
                    : world.spells.catalog.info(t.spellId[i]);
            if (sp != null) {
                all.add(new Usable(it, t, i, sp));
            }
        }
        return all.build();
    }

    static Stream<SpellInfo> effects(World world, SpellInfo sp) {
        List<SpellInfo> extras = world.spells.catalog.extraEffectsOf(sp.id());
        return extras == null ? Stream.of(sp) : Stream.concat(Stream.of(sp), extras.stream());
    }

    static void use(World world, Player owner, Companion companion, Usable what) {
        Creature body = companion.worldBody();
        Player snap = companion.snapshot();
        SpellInfo sp = what.spell;
        long now = world.nowMs();
        BiConsumer<Integer, byte[]> send = (op, payload) -> CompanionViewers.sendToViewers(world, owner, body, op, payload);
        var heals = body.heals.mark();
        List<SpellInfo> effects = effects(world, sp).toList();
        effects.forEach(effect -> world.spells.apply(body, body, effect, now));
        snap.cooldowns.add(world.spells.categories.forItem(what.template, sp.id(), sp.recoveryMs()), now);
        CompanionBags.useUp(snap, what.item, what.template, what.index);

        send.accept(Opcodes.SMSG_SPELL_GO,
                SpellCastPackets.encodeGo(body.guid, body.guid, sp.id(), now, SpellCastTargets.unit(body.guid)));
        int healed = body.heals.since(heals);
        if (healed > 0) {
            send.accept(Opcodes.SMSG_SPELLHEALLOG, SpellCastPackets.encodeHealLog(body.guid, body.guid, sp.id(), healed,
                    body.heals.critSince(heals)));
        }
        var pools = UpdateBuilder.maybeCompress(UpdateBuilder.values(body, UpdateFields.UNIT_FIELD_HEALTH,
                UpdateFields.UNIT_FIELD_POWER1));
        send.accept(pools.opcode(), pools.payload());
        if (body.hasAura(sp.id())) {
            AuraSlots.sendApply(body, body, sp.id(), sp.durationMs(), sp.durationMs(), send);
            effects.forEach(effect -> AuraStatPackets.send(body, effect, send));
        }
    }
}
