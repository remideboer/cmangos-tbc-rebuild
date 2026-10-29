package org.tbc.world.content.catalog;

import org.tbc.world.content.GameObjectTemplate;

/** Read-only gameobject_template view; the narrow interface handlers depend on. */
public interface GameObjectCatalog {
    /** Template for {@code entry}, or {@code null} when unknown. */
    GameObjectTemplate gameObject(int entry);
}
