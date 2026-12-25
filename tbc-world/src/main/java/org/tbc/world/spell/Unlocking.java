package org.tbc.world.spell;

import org.tbc.world.dbscript.GoScripts;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.loot.LootBag;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.World;

import java.util.function.BiConsumer;

/** The loot window after an "Opening" spell, a gathering spell, Pick Lock, a key, or a spell of {@link Harvest}. */
public final class Unlocking {
    private Unlocking() {}

    public static void finished(World world, GameMap map, Player p, SpellCastTargets targets, int spellId,
                                BiConsumer<Integer, byte[]> send) {
        SpellEngine.SpellInfo sp = world.spells.info(spellId);
        if (!Locks.opens(sp)) {
            Harvest.finished(world, map, p, targets, sp, send);
            return;
        }
        GameObject go = map.gameObjects.get(targets.gameObjectGuid);
        if (go != null) {
            Gathering.opened(world, p, go, sp, targets.castItemGuid != 0, send);
            GoScripts.unlocked(world, map, p, go);
            return;
        }
        Item box = WeaponEnchants.carried(p, targets.itemGuid);
        if (box != null) {
            var flags = UpdateBuilder.maybeCompress(UpdateBuilder.valuesItem(box, UpdateFields.ITEM_FIELD_FLAGS));
            send.accept(flags.opcode(), flags.payload());
            send.accept(Opcodes.SMSG_LOOT_RESPONSE, LootBag.open(world, p, box));
        }
    }
}
