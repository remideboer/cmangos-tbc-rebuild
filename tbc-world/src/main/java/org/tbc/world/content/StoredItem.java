package org.tbc.world.content;

import org.tbc.world.entity.Item;

/** Result of storing an item into inventory (created or stacked). */
public record StoredItem(Item item, int added, boolean created) {}
