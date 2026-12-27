package org.tbc.world.scripting;

/** A unit as a script holds it: by guid, so it can outlive the unit. {@code by} says on which map to look. */
public record UnitRef(ScriptedNpc by, long guid) {
}
