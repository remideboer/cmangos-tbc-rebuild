package org.tbc.world.content.catalog;

import org.tbc.world.content.CreatureTemplate;

/** Read-only creature_template view; the narrow interface handlers depend on. */
public interface CreatureCatalog {
    /** Template for {@code entry}, or {@code null} when unknown. */
    CreatureTemplate creature(int entry);
}
