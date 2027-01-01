package org.tbc.world.content;

import org.tbc.world.gamedata.Items;

import java.nio.file.Path;

/** Hands the items, what they can roll and the pages of books to {@link ObjectMgr}. */
final class ItemLoader {
    private ItemLoader() {
    }

    static void load(ObjectMgr m, Items items, Path dataDir) {
        m.items.putAll(items.kinds());
        m.pageTexts.putAll(items.pages());
        RandomProperties.load(items.randomLists(), dataDir, m.items.values());
    }
}
